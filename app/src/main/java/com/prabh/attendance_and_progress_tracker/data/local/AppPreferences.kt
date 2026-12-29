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

    fun isUse12HourClock(): Boolean =
        prefs.getBoolean(KEY_USE_12_HOUR, true)

    fun setUse12HourClock(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_12_HOUR, enabled).apply()
    }

    fun getLunchStartMinutes(): Int =
        prefs.getInt(KEY_LUNCH_START_MINUTES, DEFAULT_LUNCH_START_MINUTES).coerceIn(0, 1439)

    fun setLunchStartMinutes(minutes: Int) {
        val start = minutes.coerceIn(0, 1439)
        val end = getLunchEndMinutes()
        val validEnd = if (end <= start) (start + 55).coerceIn(0, 1439) else end
        prefs.edit()
            .putInt(KEY_LUNCH_START_MINUTES, start)
            .putInt(KEY_LUNCH_END_MINUTES, validEnd)
            .apply()
    }

    fun getLunchEndMinutes(): Int =
        prefs.getInt(KEY_LUNCH_END_MINUTES, DEFAULT_LUNCH_END_MINUTES).coerceIn(0, 1439)

    fun setLunchEndMinutes(minutes: Int) {
        val end = minutes.coerceIn(0, 1439)
        val start = getLunchStartMinutes()
        val validStart = if (end <= start) (end - 55).coerceIn(0, 1439) else start
        prefs.edit()
            .putInt(KEY_LUNCH_START_MINUTES, validStart)
            .putInt(KEY_LUNCH_END_MINUTES, end)
            .apply()
    }

    fun setLunchWindow(startMinutes: Int, endMinutes: Int) {
        val clampedStart = startMinutes.coerceIn(0, 1439)
        val clampedEnd = endMinutes.coerceIn(0, 1439)
        val validEnd = if (clampedEnd <= clampedStart) (clampedStart + 55).coerceIn(0, 1439) else clampedEnd
        prefs.edit()
            .putInt(KEY_LUNCH_START_MINUTES, clampedStart)
            .putInt(KEY_LUNCH_END_MINUTES, validEnd)
            .apply()
    }

    fun getCheckInTimeMinutes(): Int = prefs.getInt(KEY_CHECK_IN_TIME_MINUTES, 450) // 7:30 AM
    fun setCheckInTimeMinutes(minutes: Int) = prefs.edit().putInt(KEY_CHECK_IN_TIME_MINUTES, minutes.coerceIn(0, 1439)).apply()

    fun getCheckInTimeoutMinutes(): Int = prefs.getInt(KEY_CHECK_IN_TIMEOUT_MINUTES, 20)
    fun setCheckInTimeoutMinutes(minutes: Int) = prefs.edit().putInt(KEY_CHECK_IN_TIMEOUT_MINUTES, minutes.coerceIn(1, 180)).apply()

    fun isCheckInEnabled(): Boolean = prefs.getBoolean(KEY_CHECK_IN_ENABLED, true)
    fun setCheckInEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_CHECK_IN_ENABLED, enabled).apply()

    fun getLastCheckInDismissedEpochDay(): Long = prefs.getLong(KEY_CHECK_IN_DISMISSED_EPOCH_DAY, -1L)
    fun setLastCheckInDismissedEpochDay(epochDay: Long) = prefs.edit().putLong(KEY_CHECK_IN_DISMISSED_EPOCH_DAY, epochDay).apply()

    companion object {
        private const val PREFS_NAME = "attendance_tracker_prefs"
        private const val KEY_SEMESTER_NUMBER = "semester_number"
        private const val KEY_USE_12_HOUR = "use_12_hour_clock"
        private const val KEY_LUNCH_START_MINUTES = "lunch_start_minutes"
        private const val KEY_LUNCH_END_MINUTES = "lunch_end_minutes"
        private const val KEY_CHECK_IN_TIME_MINUTES = "check_in_time_minutes"
        private const val KEY_CHECK_IN_TIMEOUT_MINUTES = "check_in_timeout_minutes"
        private const val KEY_CHECK_IN_ENABLED = "check_in_enabled"
        private const val KEY_CHECK_IN_DISMISSED_EPOCH_DAY = "check_in_dismissed_epoch_day"
        private const val DEFAULT_SEMESTER_NUMBER = 5 // Odd -> +4 by default
        private const val DEFAULT_LUNCH_START_MINUTES = 815 // 01:35 PM
        private const val DEFAULT_LUNCH_END_MINUTES = 870   // 02:30 PM
    }
}
