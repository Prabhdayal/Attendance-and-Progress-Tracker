package com.prabh.attendance_and_progress_tracker.ui.screens

import java.util.Locale

const val DEFAULT_LUNCH_START_MINUTES = 13 * 60 + 35 // 01:35 PM (815)
const val DEFAULT_LUNCH_END_MINUTES = 14 * 60 + 30   // 02:30 PM (870)

fun defaultMinutesForLecture(
    lectureNumber: Int,
    lunchEndMinutes: Int = DEFAULT_LUNCH_END_MINUTES,
    lectureDurationMinutes: Int = 55
): Int {
    val clamped = lectureNumber.coerceIn(1, 8)
    val duration = lectureDurationMinutes.coerceIn(20, 180)
    val baseStart = 9 * 60 // 09:00 AM (540)
    return if (clamped <= 5) {
        baseStart + (clamped - 1) * duration
    } else {
        lunchEndMinutes + (clamped - 6) * duration
    }
}

fun formatLunchWindow(startMinutes: Int, endMinutes: Int, use12Hour: Boolean = true): String {
    val duration = (endMinutes - startMinutes).coerceAtLeast(1)
    return formatSlotTimeRange(startMinutes, duration, use12Hour)
}

fun parseTimeStringToMinutes(input: String, use12Hour: Boolean = true): Int? {
    val trimmed = input.trim().uppercase(Locale.US)
    val isPm = trimmed.contains("PM")
    val isAm = trimmed.contains("AM")
    val cleanStr = trimmed.replace("PM", "").replace("AM", "").trim()
    val parts = cleanStr.split(":")
    if (parts.size != 2) return null
    val hourRaw = parts[0].toIntOrNull() ?: return null
    val minuteRaw = parts[1].toIntOrNull() ?: return null
    if (minuteRaw !in 0..59) return null

    if (use12Hour || isPm || isAm) {
        if (hourRaw !in 1..12) return null
        val hour24 = when {
            !isPm && hourRaw == 12 -> 0
            isPm && hourRaw == 12 -> 12
            isPm -> hourRaw + 12
            else -> hourRaw
        }
        return hour24 * 60 + minuteRaw
    } else {
        if (hourRaw !in 0..23) return null
        return hourRaw * 60 + minuteRaw
    }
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