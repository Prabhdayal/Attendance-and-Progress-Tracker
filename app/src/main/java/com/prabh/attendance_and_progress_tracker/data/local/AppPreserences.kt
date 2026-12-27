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
        prefs.getInt(KEY_LUNCH_START_MINUTES, DEFAULT_LUNCH_START_MINUTES)

    fun setLunchStartMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_LUNCH_START_MINUTES, minutes).apply()
    }

    fun getLunchEndMinutes(): Int =
        prefs.getInt(KEY_LUNCH_END_MINUTES, DEFAULT_LUNCH_END_MINUTES)

    fun setLunchEndMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_LUNCH_END_MINUTES, minutes).apply()
    }

    companion object {
        private const val PREFS_NAME = "attendance_tracker_prefs"
        private const val KEY_SEMESTER_NUMBER = "semester_number"
        private const val KEY_USE_12_HOUR = "use_12_hour_clock"
        private const val KEY_LUNCH_START_MINUTES = "lunch_start_minutes"
        private const val KEY_LUNCH_END_MINUTES = "lunch_end_minutes"
        private const val DEFAULT_SEMESTER_NUMBER = 5 // Odd -> +4 by default
        private const val DEFAULT_LUNCH_START_MINUTES = 815 // 01:35 PM
        private const val DEFAULT_LUNCH_END_MINUTES = 870   // 02:30 PM
    }
}
