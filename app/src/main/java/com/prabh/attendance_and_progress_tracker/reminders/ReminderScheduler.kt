package com.prabh.attendance_and_progress_tracker.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDatabase
import com.prabh.attendance_and_progress_tracker.ui.screens.formatSingleTime12Hour
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object ReminderContract {
    const val ACTION_MORNING_CHECK_IN = "com.prabh.attendance.ACTION_MORNING_CHECK_IN"
    const val ACTION_CHECK_IN_TIMEOUT = "com.prabh.attendance.ACTION_CHECK_IN_TIMEOUT"
    const val ACTION_CHECK_IN_ATTENDING = "com.prabh.attendance.ACTION_CHECK_IN_ATTENDING"
    const val ACTION_CHECK_IN_ABSENT_ALL = "com.prabh.attendance.ACTION_CHECK_IN_ABSENT_ALL"
    const val ACTION_PRE_CLASS = "com.prabh.attendance.ACTION_PRE_CLASS"
    const val ACTION_POST_CLASS = "com.prabh.attendance.ACTION_POST_CLASS"
    const val ACTION_MST_EVE = "com.prabh.attendance.ACTION_MST_EVE"
    const val ACTION_LAB_EVE = "com.prabh.attendance.ACTION_LAB_EVE"
    const val ACTION_ASSIGNMENT_DUE = "com.prabh.attendance.ACTION_ASSIGNMENT_DUE"
    const val ACTION_MARK_PRESENT = "com.prabh.attendance.ACTION_MARK_PRESENT"
    const val ACTION_MARK_ABSENT = "com.prabh.attendance.ACTION_MARK_ABSENT"
    const val ACTION_MARK_CANCELLED = "com.prabh.attendance.ACTION_MARK_CANCELLED"

    const val EXTRA_MODE = "extra_mode"
    const val MODE_CHECK_IN = "mode_check_in"
    const val MODE_PRE_CLASS = "mode_pre_class"
    const val MODE_POST_CLASS = "mode_post_class"

    const val EXTRA_SUBJECT_ID = "extra_subject_id"
    const val EXTRA_SUBJECT_NAME = "extra_subject_name"
    const val EXTRA_ROOM = "extra_room"
    const val EXTRA_TIME_LABEL = "extra_time_label"
    const val EXTRA_EPOCH_DAY = "extra_epoch_day"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_TIMEOUT_MINUTES = "extra_timeout_minutes"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
}

object ReminderScheduler {
    private const val PREFS_NAME = "reminder_scheduler_prefs"
    private const val KEY_REQUEST_CODES = "scheduled_request_codes"
    private const val CHECK_IN_TIMEOUT_REQUEST_CODE = 900_999

    fun scheduleAllAsync(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            scheduleAll(appContext)
        }
    }

    suspend fun scheduleAll(context: Context) {
        NotificationHelper.ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = AppPreferences(context)
        val db = AttendanceDatabase.getInstance(context)

        cancelPreviouslyScheduled(context, alarmManager)

        val subjects = db.attendanceDao().getAllSubjects().associateBy { it.id }
        val slots = db.attendanceDao().getAllSlots()
        val exams = db.attendanceDao().getAllMstExams()
        val holidays = db.holidayDao().getAll().map { it.epochDay }.toSet()
        val assignments = db.assignmentDao().getAll()

        val examEpochDays = exams.map { it.examEpochDay }.toSet()
        val nowMillis = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val use12Hour = prefs.isUse12HourClock()

        val newRequestCodes = mutableSetOf<String>()
        var nextReqCode = 10_000

        fun schedule(triggerMillis: Long, intent: Intent) {
            if (triggerMillis <= nowMillis) return
            val reqCode = nextReqCode++
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
            newRequestCodes.add(reqCode.toString())
        }

        fun toMillis(date: LocalDate, minutesOfDay: Int): Long {
            val clamped = minutesOfDay.coerceIn(0, 1439)
            return date.atTime(LocalTime.of(clamped / 60, clamped % 60))
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        }

        // Next 7 days: Morning Check-In, Pre-class (-5m), Post-class (+30m), Lab Eve
        val labEveMinutes = prefs.getLabReminderTimeMinutes()
        val checkInMinutes = prefs.getCheckInTimeMinutes()
        val checkInTimeout = prefs.getCheckInTimeoutMinutes()

        for (dayOffset in 0..7) {
            val date = today.plusDays(dayOffset.toLong())
            val epochDay = date.toEpochDay()
            val dow = date.dayOfWeek.value
            if (dow !in 1..5) continue
            if (epochDay in holidays || epochDay in examEpochDays) continue

            val daySlots = slots.filter { it.dayOfWeek == dow }
            if (daySlots.isEmpty()) continue

            // #4 Morning Check-In
            if (prefs.isCheckInEnabled() && prefs.getLastCheckInDismissedEpochDay() != epochDay) {
                val trigger = toMillis(date, checkInMinutes)
                val summary = "${daySlots.size} class(es) scheduled today"
                schedule(
                    trigger,
                    Intent(context, ReminderReceiver::class.java).apply {
                        action = ReminderContract.ACTION_MORNING_CHECK_IN
                        putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
                        putExtra(ReminderContract.EXTRA_TIMEOUT_MINUTES, checkInTimeout)
                        putExtra(ReminderContract.EXTRA_BODY, summary)
                        putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, 2000 + dayOffset * 10)
                    }
                )
            }

            // #5 Pre-class (-5m) and #6 Post-class (+30m, silent) — aborted during MSTs (#9) & holidays (#22)
            if (prefs.isClassRemindersEnabled()) {
                daySlots.forEachIndexed { idx, slot ->
                    val subject = subjects[slot.subjectId] ?: return@forEachIndexed
                    val room = slot.roomLocation.ifBlank { subject.roomLocation }
                    val timeLabel = formatSingleTime12Hour(slot.startMinutesOfDay, use12Hour)
                    val preTrigger = toMillis(date, (slot.startMinutesOfDay - 5).coerceAtLeast(0))
                    val postTrigger = toMillis(date, (slot.startMinutesOfDay + 30).coerceAtMost(1439))

                    schedule(
                        preTrigger,
                        Intent(context, ReminderReceiver::class.java).apply {
                            action = ReminderContract.ACTION_PRE_CLASS
                            putExtra(ReminderContract.EXTRA_SUBJECT_ID, subject.id)
                            putExtra(ReminderContract.EXTRA_SUBJECT_NAME, subject.name)
                            putExtra(ReminderContract.EXTRA_ROOM, room)
                            putExtra(ReminderContract.EXTRA_TIME_LABEL, timeLabel)
                            putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, 3000 + dayOffset * 100 + idx * 5)
                        }
                    )

                    schedule(
                        postTrigger,
                        Intent(context, ReminderReceiver::class.java).apply {
                            action = ReminderContract.ACTION_POST_CLASS
                            putExtra(ReminderContract.EXTRA_SUBJECT_ID, subject.id)
                            putExtra(ReminderContract.EXTRA_SUBJECT_NAME, subject.name)
                            putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
                            putExtra(ReminderContract.EXTRA_TIME_LABEL, timeLabel)
                            putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, 4000 + dayOffset * 100 + idx * 5)
                        }
                    )
                }
            }

            // #15 Lab Eve reminder (1 day before any lab to bring practical file)
            if (prefs.isLabRemindersEnabled()) {
                val labNames = daySlots
                    .mapNotNull { subjects[it.subjectId] }
                    .filter { it.isLab }
                    .map { it.name }
                    .distinct()
                if (labNames.isNotEmpty()) {
                    val eveDate = date.minusDays(1)
                    schedule(
                        toMillis(eveDate, labEveMinutes),
                        Intent(context, ReminderReceiver::class.java).apply {
                            action = ReminderContract.ACTION_LAB_EVE
                            putExtra(ReminderContract.EXTRA_TITLE, "Lab Practical File Reminder")
                            putExtra(
                                ReminderContract.EXTRA_BODY,
                                "Tomorrow's lab: ${labNames.joinToString(", ")}. Remember to bring your practical file!"
                            )
                            putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, 5000 + dayOffset)
                        }
                    )
                }
            }
        }

        // #11 MST Eve reminder (1 day before scheduled MST)
        if (prefs.isMstRemindersEnabled()) {
            val mstTimeMinutes = prefs.getMstReminderTimeMinutes()
            exams.forEachIndexed { idx, exam ->
                val examDate = LocalDate.ofEpochDay(exam.examEpochDay)
                val eveDate = examDate.minusDays(1)
                val subjectName = subjects[exam.subjectId]?.name ?: "Subject"
                val slotText = if (exam.timeSlotLabel.isNotBlank()) " (${exam.timeSlotLabel})" else ""
                schedule(
                    toMillis(eveDate, mstTimeMinutes),
                    Intent(context, ReminderReceiver::class.java).apply {
                        action = ReminderContract.ACTION_MST_EVE
                        putExtra(ReminderContract.EXTRA_TITLE, "MST ${exam.mstNumber} Tomorrow: $subjectName")
                        putExtra(ReminderContract.EXTRA_BODY, "Exam on $examDate$slotText. Best of luck!")
                        putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, 6000 + idx)
                    }
                )
            }
        }

        // #16 Assignment Deadline Reminders (default 3 days & 1 day before, customizable)
        if (prefs.isAssignmentRemindersEnabled()) {
            val reminderTime = prefs.getAssignmentReminderTimeMinutes()
            val leadDays = listOf(
                prefs.getAssignmentLeadDaysFirst(),
                prefs.getAssignmentLeadDaysSecond()
            ).distinct()

            assignments
                .filter { !it.isSubmitted && it.dueEpochDay != null }
                .forEachIndexed { idx, assignment ->
                    val dueDate = LocalDate.ofEpochDay(assignment.dueEpochDay!!)
                    val subjectName = subjects[assignment.subjectId]?.name ?: "Subject"
                    val label = assignment.title.ifBlank { "Assignment ${assignment.assignmentNumber}" }

                    leadDays.forEachIndexed { leadIdx, daysBefore ->
                        val notifyDate = dueDate.minusDays(daysBefore.toLong())
                        val dayWord = if (daysBefore == 1) "tomorrow" else "in $daysBefore days"
                        schedule(
                            toMillis(notifyDate, reminderTime),
                            Intent(context, ReminderReceiver::class.java).apply {
                                action = ReminderContract.ACTION_ASSIGNMENT_DUE
                                putExtra(ReminderContract.EXTRA_TITLE, "$subjectName: $label due $dayWord")
                                putExtra(ReminderContract.EXTRA_BODY, "Due on $dueDate. Mark it submitted once done.")
                                putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, 7000 + idx * 10 + leadIdx)
                            }
                        )
                    }
                }
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_REQUEST_CODES, newRequestCodes)
            .apply()
    }

    fun scheduleCheckInTimeout(context: Context, epochDay: Long, timeoutMinutes: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerMillis = System.currentTimeMillis() + (timeoutMinutes.coerceIn(1, 180) * 60_000L)
        val pi = PendingIntent.getBroadcast(
            context,
            CHECK_IN_TIMEOUT_REQUEST_CODE,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderContract.ACTION_CHECK_IN_TIMEOUT
                putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }

    private fun cancelPreviouslyScheduled(context: Context, alarmManager: AlarmManager) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = sp.getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()
        existing.forEach { codeStr ->
            val reqCode = codeStr.toIntOrNull() ?: return@forEach
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                Intent(context, ReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }
}
