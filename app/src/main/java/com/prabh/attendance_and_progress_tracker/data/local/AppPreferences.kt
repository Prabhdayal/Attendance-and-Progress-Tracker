package com.prabh.attendance_and_progress_tracker.data.local

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSemesterNumber(): Int =
        prefs.getInt(KEY_SEMESTER_NUMBER, DEFAULT_SEMESTER_NUMBER).coerceIn(1, 12)

    fun setSemesterNumber(semesterNumber: Int) {
        prefs.edit().putInt(KEY_SEMESTER_NUMBER, semesterNumber.coerceIn(1, 12)).apply()
    }

    // Spec #26: App uses 12-hour AM/PM clock exclusively.
    fun isUse12HourClock(): Boolean = true
    fun setUse12HourClock(@Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_12_HOUR, true).apply()
    }

    // Spec #27: Global lecture duration in minutes (default 55).
    fun getLectureDurationMinutes(): Int =
        prefs.getInt(KEY_LECTURE_DURATION_MINUTES, DEFAULT_LECTURE_DURATION_MINUTES).coerceIn(20, 180)

    fun setLectureDurationMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_LECTURE_DURATION_MINUTES, minutes.coerceIn(20, 180)).apply()
    }

    // Spec #28: MST exam duration (default 90 min = 1h 30m) & configurable start-time slots.
    fun getMstDurationMinutes(): Int =
        prefs.getInt(KEY_MST_DURATION_MINUTES, DEFAULT_MST_DURATION_MINUTES).coerceIn(30, 240)

    fun setMstDurationMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_MST_DURATION_MINUTES, minutes.coerceIn(30, 240)).apply()
    }

    fun getMstSlotStarts(): List<Int> {
        val raw = prefs.getString(KEY_MST_SLOT_STARTS, DEFAULT_MST_SLOT_STARTS_CSV).orEmpty()
        val parsed = raw.split(",")
            .mapNotNull { it.trim().toIntOrNull()?.coerceIn(0, MAX_END_MINUTES) }
        return if (parsed.size >= 3) parsed.take(3) else DEFAULT_MST_SLOT_STARTS
    }

    fun setMstSlotStarts(starts: List<Int>) {
        val sanitized = (0..2).map { idx ->
            starts.getOrElse(idx) { DEFAULT_MST_SLOT_STARTS[idx] }.coerceIn(0, MAX_END_MINUTES)
        }
        prefs.edit().putString(KEY_MST_SLOT_STARTS, sanitized.joinToString(",")).apply()
    }

    fun getLunchStartMinutes(): Int =
        prefs.getInt(KEY_LUNCH_START_MINUTES, DEFAULT_LUNCH_START_MINUTES).coerceIn(0, MAX_START_MINUTES)

    fun setLunchStartMinutes(minutes: Int) {
        val start = minutes.coerceIn(0, MAX_START_MINUTES)
        val end = getLunchEndMinutes()
        val validEnd = if (end <= start) (start + 55).coerceIn(start + 1, MAX_END_MINUTES) else end
        prefs.edit()
            .putInt(KEY_LUNCH_START_MINUTES, start)
            .putInt(KEY_LUNCH_END_MINUTES, validEnd)
            .apply()
    }

    fun getLunchEndMinutes(): Int =
        prefs.getInt(KEY_LUNCH_END_MINUTES, DEFAULT_LUNCH_END_MINUTES).coerceIn(1, MAX_END_MINUTES)

    fun setLunchEndMinutes(minutes: Int) {
        val end = minutes.coerceIn(1, MAX_END_MINUTES)
        val start = getLunchStartMinutes()
        val validStart = if (end <= start) (end - 55).coerceIn(0, end - 1) else start
        prefs.edit()
            .putInt(KEY_LUNCH_START_MINUTES, validStart)
            .putInt(KEY_LUNCH_END_MINUTES, end)
            .apply()
    }

    fun setLunchWindow(startMinutes: Int, endMinutes: Int) {
        val clampedStart = startMinutes.coerceIn(0, MAX_START_MINUTES)
        val clampedEnd = endMinutes.coerceIn(1, MAX_END_MINUTES)
        val validEnd = if (clampedEnd <= clampedStart) {
            (clampedStart + 55).coerceIn(clampedStart + 1, MAX_END_MINUTES)
        } else {
            clampedEnd
        }
        prefs.edit()
            .putInt(KEY_LUNCH_START_MINUTES, clampedStart)
            .putInt(KEY_LUNCH_END_MINUTES, validEnd)
            .apply()
    }

    fun getCheckInTimeMinutes(): Int = prefs.getInt(KEY_CHECK_IN_TIME_MINUTES, DEFAULT_CHECK_IN_TIME_MINUTES)
    fun setCheckInTimeMinutes(minutes: Int) = prefs.edit().putInt(KEY_CHECK_IN_TIME_MINUTES, minutes.coerceIn(0, MAX_END_MINUTES)).apply()

    fun getCheckInTimeoutMinutes(): Int = prefs.getInt(KEY_CHECK_IN_TIMEOUT_MINUTES, DEFAULT_CHECK_IN_TIMEOUT_MINUTES)
    fun setCheckInTimeoutMinutes(minutes: Int) = prefs.edit().putInt(KEY_CHECK_IN_TIMEOUT_MINUTES, minutes.coerceIn(1, 180)).apply()

    fun isCheckInEnabled(): Boolean = prefs.getBoolean(KEY_CHECK_IN_ENABLED, true)
    fun setCheckInEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_CHECK_IN_ENABLED, enabled).apply()

    fun getLastCheckInDismissedEpochDay(): Long = prefs.getLong(KEY_CHECK_IN_DISMISSED_EPOCH_DAY, -1L)
    fun setLastCheckInDismissedEpochDay(epochDay: Long) = prefs.edit().putLong(KEY_CHECK_IN_DISMISSED_EPOCH_DAY, epochDay).apply()

    // --- Reminder Engine Settings ---
    fun isClassRemindersEnabled(): Boolean = prefs.getBoolean(KEY_CLASS_REMINDERS_ENABLED, true)
    fun setClassRemindersEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_CLASS_REMINDERS_ENABLED, enabled).apply()

    fun isMstRemindersEnabled(): Boolean = prefs.getBoolean(KEY_MST_REMINDERS_ENABLED, true)
    fun setMstRemindersEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_MST_REMINDERS_ENABLED, enabled).apply()

    fun getMstReminderTimeMinutes(): Int = prefs.getInt(KEY_MST_REMINDER_TIME_MINUTES, DEFAULT_MST_REMINDER_TIME_MINUTES).coerceIn(0, MAX_END_MINUTES)
    fun setMstReminderTimeMinutes(minutes: Int) = prefs.edit().putInt(KEY_MST_REMINDER_TIME_MINUTES, minutes.coerceIn(0, MAX_END_MINUTES)).apply()

    fun isLabRemindersEnabled(): Boolean = prefs.getBoolean(KEY_LAB_REMINDERS_ENABLED, true)
    fun setLabRemindersEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_LAB_REMINDERS_ENABLED, enabled).apply()

    fun getLabReminderTimeMinutes(): Int = prefs.getInt(KEY_LAB_REMINDER_TIME_MINUTES, DEFAULT_LAB_REMINDER_TIME_MINUTES).coerceIn(0, MAX_END_MINUTES)
    fun setLabReminderTimeMinutes(minutes: Int) = prefs.edit().putInt(KEY_LAB_REMINDER_TIME_MINUTES, minutes.coerceIn(0, MAX_END_MINUTES)).apply()

    fun isAssignmentRemindersEnabled(): Boolean = prefs.getBoolean(KEY_ASSIGNMENT_REMINDERS_ENABLED, true)
    fun setAssignmentRemindersEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_ASSIGNMENT_REMINDERS_ENABLED, enabled).apply()

    fun getAssignmentReminderTimeMinutes(): Int = prefs.getInt(KEY_ASSIGNMENT_REMINDER_TIME_MINUTES, DEFAULT_ASSIGNMENT_REMINDER_TIME_MINUTES).coerceIn(0, MAX_END_MINUTES)
    fun setAssignmentReminderTimeMinutes(minutes: Int) = prefs.edit().putInt(KEY_ASSIGNMENT_REMINDER_TIME_MINUTES, minutes.coerceIn(0, MAX_END_MINUTES)).apply()

    fun getAssignmentLeadDaysFirst(): Int = prefs.getInt(KEY_ASSIGNMENT_LEAD_DAYS_FIRST, DEFAULT_ASSIGNMENT_LEAD_DAYS_FIRST).coerceIn(1, 30)
    fun setAssignmentLeadDaysFirst(days: Int) = prefs.edit().putInt(KEY_ASSIGNMENT_LEAD_DAYS_FIRST, days.coerceIn(1, 30)).apply()

    fun getAssignmentLeadDaysSecond(): Int = prefs.getInt(KEY_ASSIGNMENT_LEAD_DAYS_SECOND, DEFAULT_ASSIGNMENT_LEAD_DAYS_SECOND).coerceIn(1, 30)
    fun setAssignmentLeadDaysSecond(days: Int) = prefs.edit().putInt(KEY_ASSIGNMENT_LEAD_DAYS_SECOND, days.coerceIn(1, 30)).apply()

    // Specs #23 & #25: Max marks for MST, Quiz, and Assignments
    fun getMstMaxMarks(): Double = prefs.getFloat(KEY_MST_MAX_MARKS, DEFAULT_MST_MAX_MARKS.toFloat()).toDouble().coerceAtLeast(1.0)
    fun setMstMaxMarks(maxMarks: Double) = prefs.edit().putFloat(KEY_MST_MAX_MARKS, maxMarks.coerceIn(1.0, 200.0).toFloat()).apply()

    fun getQuizMaxMarks(): Double = prefs.getFloat(KEY_QUIZ_MAX_MARKS, DEFAULT_QUIZ_MAX_MARKS.toFloat()).toDouble().coerceAtLeast(1.0)
    fun setQuizMaxMarks(maxMarks: Double) = prefs.edit().putFloat(KEY_QUIZ_MAX_MARKS, maxMarks.coerceIn(1.0, 200.0).toFloat()).apply()

    fun getAssignmentMaxMarks(): Double = prefs.getFloat(KEY_ASSIGNMENT_MAX_MARKS, DEFAULT_ASSIGNMENT_MAX_MARKS.toFloat()).toDouble().coerceAtLeast(1.0)
    fun setAssignmentMaxMarks(maxMarks: Double) = prefs.edit().putFloat(KEY_ASSIGNMENT_MAX_MARKS, maxMarks.coerceIn(1.0, 200.0).toFloat()).apply()

    // Spec #39: Number of tutorials (tutes) per week
    fun getTutesPerWeek(): Int = prefs.getInt(KEY_TUTES_PER_WEEK, DEFAULT_TUTES_PER_WEEK).coerceIn(0, 10)
    fun setTutesPerWeek(count: Int) = prefs.edit().putInt(KEY_TUTES_PER_WEEK, count.coerceIn(0, 10)).apply()

    fun getThemeMode(): String = prefs.getString(KEY_THEME_MODE, THEME_DARK) ?: THEME_DARK
    fun setThemeMode(mode: String) {
        val normalized = when (mode) {
            THEME_LIGHT, THEME_SYSTEM -> mode
            else -> THEME_DARK
        }
        prefs.edit().putString(KEY_THEME_MODE, normalized).apply()
    }

    companion object {
        private const val PREFS_NAME = "attendance_tracker_prefs"
        private const val KEY_SEMESTER_NUMBER = "semester_number"
        private const val KEY_USE_12_HOUR = "use_12_hour_clock"
        private const val KEY_LECTURE_DURATION_MINUTES = "lecture_duration_minutes"
        private const val KEY_MST_DURATION_MINUTES = "mst_duration_minutes"
        private const val KEY_MST_SLOT_STARTS = "mst_slot_starts"
        private const val KEY_LUNCH_START_MINUTES = "lunch_start_minutes"
        private const val KEY_LUNCH_END_MINUTES = "lunch_end_minutes"
        private const val KEY_CHECK_IN_TIME_MINUTES = "check_in_time_minutes"
        private const val KEY_CHECK_IN_TIMEOUT_MINUTES = "check_in_timeout_minutes"
        private const val KEY_CHECK_IN_ENABLED = "check_in_enabled"
        private const val KEY_CHECK_IN_DISMISSED_EPOCH_DAY = "check_in_dismissed_epoch_day"
        private const val KEY_CLASS_REMINDERS_ENABLED = "class_reminders_enabled"
        private const val KEY_MST_REMINDERS_ENABLED = "mst_reminders_enabled"
        private const val KEY_MST_REMINDER_TIME_MINUTES = "mst_reminder_time_minutes"
        private const val KEY_LAB_REMINDERS_ENABLED = "lab_reminders_enabled"
        private const val KEY_LAB_REMINDER_TIME_MINUTES = "lab_reminder_time_minutes"
        private const val KEY_ASSIGNMENT_REMINDERS_ENABLED = "assignment_reminders_enabled"
        private const val KEY_ASSIGNMENT_REMINDER_TIME_MINUTES = "assignment_reminder_time_minutes"
        private const val KEY_ASSIGNMENT_LEAD_DAYS_FIRST = "assignment_lead_days_first"
        private const val KEY_ASSIGNMENT_LEAD_DAYS_SECOND = "assignment_lead_days_second"
        private const val KEY_MST_MAX_MARKS = "mst_max_marks"
        private const val KEY_QUIZ_MAX_MARKS = "quiz_max_marks"
        private const val KEY_ASSIGNMENT_MAX_MARKS = "assignment_max_marks"
        private const val KEY_TUTES_PER_WEEK = "tutes_per_week"
        private const val KEY_THEME_MODE = "theme_mode"

        const val THEME_DARK = "dark"
        const val THEME_LIGHT = "light"
        const val THEME_SYSTEM = "system"

        private const val DEFAULT_SEMESTER_NUMBER = 5 // Odd -> +4 by default
        private const val MAX_START_MINUTES = 1438
        private const val MAX_END_MINUTES = 1439
        const val DEFAULT_LECTURE_DURATION_MINUTES = 55
        const val DEFAULT_MST_DURATION_MINUTES = 90 // 1h 30m
        val DEFAULT_MST_SLOT_STARTS = listOf(570, 690, 810) // 09:30 AM, 11:30 AM, 01:30 PM
        private const val DEFAULT_MST_SLOT_STARTS_CSV = "570,690,810"
        const val DEFAULT_LUNCH_START_MINUTES = 815 // 01:35 PM
        const val DEFAULT_LUNCH_END_MINUTES = 870   // 02:30 PM
        const val DEFAULT_CHECK_IN_TIME_MINUTES = 450 // 07:30 AM
        const val DEFAULT_CHECK_IN_TIMEOUT_MINUTES = 20
        const val DEFAULT_MST_REMINDER_TIME_MINUTES = 18 * 60 // 06:00 PM
        const val DEFAULT_LAB_REMINDER_TIME_MINUTES = 19 * 60 // 07:00 PM
        const val DEFAULT_ASSIGNMENT_REMINDER_TIME_MINUTES = 17 * 60 // 05:00 PM
        const val DEFAULT_ASSIGNMENT_LEAD_DAYS_FIRST = 3
        const val DEFAULT_ASSIGNMENT_LEAD_DAYS_SECOND = 1
        const val DEFAULT_MST_MAX_MARKS = 20.0
        const val DEFAULT_QUIZ_MAX_MARKS = 10.0
        const val DEFAULT_ASSIGNMENT_MAX_MARKS = 10.0
        const val DEFAULT_TUTES_PER_WEEK = 1
    }
}
