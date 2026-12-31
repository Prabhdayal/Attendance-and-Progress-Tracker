package com.prabh.attendance_and_progress_tracker.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDatabase
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AttendanceDatabase.getInstance(appContext)
                val prefs = AppPreferences(appContext)
                val notificationId = intent.getIntExtra(ReminderContract.EXTRA_NOTIFICATION_ID, 0)

                when (action) {
                    ReminderContract.ACTION_MORNING_CHECK_IN -> {
                        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
                        val isHoliday = db.holidayDao().getAll().any { it.epochDay == epochDay }
                        val hasExam = db.attendanceDao().getExamsOnDate(epochDay).isNotEmpty()
                        if (!prefs.isCheckInEnabled() || isHoliday || hasExam || prefs.getLastCheckInDismissedEpochDay() == epochDay) {
                            return@launch
                        }
                        val timeout = intent.getIntExtra(ReminderContract.EXTRA_TIMEOUT_MINUTES, prefs.getCheckInTimeoutMinutes())
                        val body = intent.getStringExtra(ReminderContract.EXTRA_BODY) ?: "Classes scheduled today"
                        NotificationHelper.showMorningCheckInNotification(appContext, notificationId, epochDay, timeout, body)
                        ReminderScheduler.scheduleCheckInTimeout(appContext, epochDay, timeout)
                    }

                    ReminderContract.ACTION_CHECK_IN_TIMEOUT -> {
                        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
                        if (!prefs.isCheckInEnabled() || prefs.getLastCheckInDismissedEpochDay() == epochDay) return@launch
                        val isHoliday = db.holidayDao().getAll().any { it.epochDay == epochDay }
                        val hasExam = db.attendanceDao().getExamsOnDate(epochDay).isNotEmpty()
                        if (isHoliday || hasExam) return@launch
                        markDayAbsent(db, prefs, epochDay, "Auto-marked absent (morning check-in timeout)")
                    }

                    ReminderContract.ACTION_CHECK_IN_ATTENDING -> {
                        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
                        prefs.setLastCheckInDismissedEpochDay(epochDay)
                        if (notificationId != 0) NotificationHelper.cancel(appContext, notificationId)
                    }

                    ReminderContract.ACTION_CHECK_IN_ABSENT_ALL -> {
                        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
                        if (notificationId != 0) NotificationHelper.cancel(appContext, notificationId)
                        markDayAbsent(db, prefs, epochDay, "Marked absent (morning check-in)")
                    }

                    ReminderContract.ACTION_PRE_CLASS -> {
                        val todayEpoch = LocalDate.now().toEpochDay()
                        if (db.holidayDao().getAll().any { it.epochDay == todayEpoch }) return@launch
                        if (db.attendanceDao().getExamsOnDate(todayEpoch).isNotEmpty()) return@launch
                        val name = intent.getStringExtra(ReminderContract.EXTRA_SUBJECT_NAME) ?: return@launch
                        val room = intent.getStringExtra(ReminderContract.EXTRA_ROOM).orEmpty()
                        val timeLabel = intent.getStringExtra(ReminderContract.EXTRA_TIME_LABEL).orEmpty()
                        NotificationHelper.showPreClassNotification(appContext, notificationId, name, room, timeLabel)
                    }

                    ReminderContract.ACTION_POST_CLASS -> {
                        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
                        if (db.holidayDao().getAll().any { it.epochDay == epochDay }) return@launch
                        if (db.attendanceDao().getExamsOnDate(epochDay).isNotEmpty()) return@launch
                        val subjectId = intent.getLongExtra(ReminderContract.EXTRA_SUBJECT_ID, -1L)
                        if (subjectId <= 0L) return@launch
                        if (db.attendanceDao().getAttendanceLog(subjectId, epochDay) != null) return@launch
                        val name = intent.getStringExtra(ReminderContract.EXTRA_SUBJECT_NAME) ?: "Class"
                        val timeLabel = intent.getStringExtra(ReminderContract.EXTRA_TIME_LABEL).orEmpty()
                        NotificationHelper.showPostClassSilentNotification(appContext, notificationId, subjectId, name, epochDay, timeLabel)
                    }

                    ReminderContract.ACTION_MARK_PRESENT,
                    ReminderContract.ACTION_MARK_ABSENT,
                    ReminderContract.ACTION_MARK_CANCELLED -> {
                        val subjectId = intent.getLongExtra(ReminderContract.EXTRA_SUBJECT_ID, -1L)
                        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
                        if (subjectId > 0L && db.attendanceDao().getAttendanceLog(subjectId, epochDay) == null) {
                            val status = when (action) {
                                ReminderContract.ACTION_MARK_PRESENT -> AttendanceStatus.PRESENT
                                ReminderContract.ACTION_MARK_ABSENT -> AttendanceStatus.ABSENT
                                else -> AttendanceStatus.CANCELLED
                            }
                            db.attendanceDao().insertAttendanceLog(
                                AttendanceLogEntity(
                                    subjectId = subjectId,
                                    epochDay = epochDay,
                                    status = status,
                                    isLocked = true,
                                    note = "Logged from post-class popup"
                                )
                            )
                        }
                        if (notificationId != 0) NotificationHelper.cancel(appContext, notificationId)
                    }

                    ReminderContract.ACTION_MST_EVE -> {
                        val title = intent.getStringExtra(ReminderContract.EXTRA_TITLE) ?: "MST Exam Tomorrow"
                        val body = intent.getStringExtra(ReminderContract.EXTRA_BODY).orEmpty()
                        NotificationHelper.showSimpleNotification(appContext, NotificationHelper.CHANNEL_MST_EVE, notificationId, title, body)
                    }

                    ReminderContract.ACTION_LAB_EVE -> {
                        val title = intent.getStringExtra(ReminderContract.EXTRA_TITLE) ?: "Lab Reminder"
                        val body = intent.getStringExtra(ReminderContract.EXTRA_BODY).orEmpty()
                        NotificationHelper.showSimpleNotification(appContext, NotificationHelper.CHANNEL_LAB_EVE, notificationId, title, body)
                    }

                    ReminderContract.ACTION_ASSIGNMENT_DUE -> {
                        val title = intent.getStringExtra(ReminderContract.EXTRA_TITLE) ?: "Assignment Due Soon"
                        val body = intent.getStringExtra(ReminderContract.EXTRA_BODY).orEmpty()
                        NotificationHelper.showSimpleNotification(appContext, NotificationHelper.CHANNEL_ASSIGNMENT_DUE, notificationId, title, body)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun markDayAbsent(
        db: AttendanceDatabase,
        prefs: AppPreferences,
        epochDay: Long,
        note: String
    ) {
        val dow = LocalDate.ofEpochDay(epochDay).dayOfWeek.value
        val subjectIds = db.attendanceDao().getAllSlots()
            .filter { it.dayOfWeek == dow }
            .map { it.subjectId }
            .distinct()
        var marked = 0
        for (subjectId in subjectIds) {
            if (db.attendanceDao().getAttendanceLog(subjectId, epochDay) == null) {
                val id = db.attendanceDao().insertAttendanceLog(
                    AttendanceLogEntity(
                        subjectId = subjectId,
                        epochDay = epochDay,
                        status = AttendanceStatus.ABSENT,
                        isLocked = true,
                        note = note
                    )
                )
                if (id != -1L) marked++
            }
        }
        prefs.setLastCheckInDismissedEpochDay(epochDay)
        if (marked > 0) {
            // Confirm quietly so user knows why attendance updated
        }
    }
}
