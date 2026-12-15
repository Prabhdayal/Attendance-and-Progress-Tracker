package com.prabh.attendance_and_progress_tracker.ui.screens

import java.util.Locale

const val DEFAULT_LUNCH_START_MINUTES = 13 * 60 + 35 // 01:35 PM (815)
const val DEFAULT_LUNCH_END_MINUTES = 14 * 60 + 30   // 02:30 PM (870)

fun defaultMinutesForLecture(lectureNumber: Int): Int {
    val clamped = lectureNumber.coerceIn(1, 8)
    val baseStart = 9 * 60 // 09:00 AM (540)
    val postLunchOffset = if (clamped >= 6) 55 else 0 // 55-min lunch (01:35 PM - 02:30 PM) after Lec 5
    return baseStart + ((clamped - 1) * 55) + postLunchOffset
}

fun formatSingleTime12Hour(totalMinutes: Int, use12Hour: Boolean = true): String {
    val mins = totalMinutes.mod(24 * 60)
    val hour24 = mins / 60
    val minute = mins % 60
    if (!use12Hour) {
        return String.format(Locale.US, "%02d:%02d", hour24, minute)
    }
    val period = if (hour24 >= 12) "PM" else "AM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%02d:%02d %s", hour12, minute, period)
}

fun formatSlotTimeRange(
    startMinutes: Int,
    durationMinutes: Int = 55,
    use12Hour: Boolean = true
): String {
    val startMins = startMinutes.mod(24 * 60)
    val endMins = (startMins + durationMinutes).mod(24 * 60)
    return "${formatSingleTime12Hour(startMins, use12Hour)} – ${formatSingleTime12Hour(endMins, use12Hour)}"
}

fun toMinutesOfDay(
    hourText: String,
    minuteText: String,
    use12Hour: Boolean = true,
    isPm: Boolean = false
): Int {
    val minute = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59)
    if (!use12Hour) {
        val hour24 = (hourText.toIntOrNull() ?: 9).coerceIn(0, 23)
        return hour24 * 60 + minute
    }
    val hour12 = (hourText.toIntOrNull() ?: 9).coerceIn(1, 12)
    val hour24 = when {
        !isPm && hour12 == 12 -> 0
        isPm && hour12 == 12 -> 12
        isPm -> hour12 + 12
        else -> hour12
    }
    return hour24 * 60 + minute
}

fun splitMinutesToFields(
    totalMinutes: Int,
    use12Hour: Boolean = true
): Triple<String, String, Boolean> {
    val mins = totalMinutes.mod(24 * 60)
    val hour24 = mins / 60
    val minute = mins % 60
    val isPm = hour24 >= 12
    val displayHour = if (!use12Hour) {
        hour24
    } else {
        when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
    }
    return Triple(
        String.format(Locale.US, "%02d", displayHour),
        String.format(Locale.US, "%02d", minute),
        isPm
    )
}