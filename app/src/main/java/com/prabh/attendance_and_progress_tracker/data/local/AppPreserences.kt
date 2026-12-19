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

    companion object {
        private const val PREFS_NAME = "attendance_tracker_prefs"
        private const val KEY_SEMESTER_NUMBER = "semester_number"
        private const val KEY_USE_12_HOUR = "use_12_hour_clock"
        private const val DEFAULT_SEMESTER_NUMBER = 5 // Odd -> +4 by default
    }
}