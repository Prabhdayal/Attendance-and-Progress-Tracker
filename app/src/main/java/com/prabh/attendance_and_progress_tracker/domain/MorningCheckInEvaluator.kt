package com.prabh.attendance_and_progress_tracker.domain

enum class MorningCheckInDecision {
    HIDE,
    SHOW_ACTIVE,
    SHOW_EXPIRED
}

object MorningCheckInEvaluator {
    fun evaluate(
        isLoaded: Boolean,
        isEnabled: Boolean,
        dayOfWeek: Int,
        todayEpochDay: Long,
        hasClassesToday: Boolean,
        isHolidayToday: Boolean,
        hasMstExamToday: Boolean,
        lastDismissedEpochDay: Long,
        snoozedEpochDay: Long?,
        currentMinutesOfDay: Int,
        checkInTimeMinutes: Int,
        timeoutMinutes: Int
    ): MorningCheckInDecision {
        if (!isLoaded || !isEnabled) return MorningCheckInDecision.HIDE
        if (dayOfWeek !in 1..5) return MorningCheckInDecision.HIDE
        if (isHolidayToday || hasMstExamToday || !hasClassesToday) return MorningCheckInDecision.HIDE
        if (lastDismissedEpochDay == todayEpochDay || snoozedEpochDay == todayEpochDay) {
            return MorningCheckInDecision.HIDE
        }

        val expireMinutes = checkInTimeMinutes + timeoutMinutes
        return when {
            currentMinutesOfDay < checkInTimeMinutes -> MorningCheckInDecision.HIDE
            currentMinutesOfDay <= expireMinutes -> MorningCheckInDecision.SHOW_ACTIVE
            else -> MorningCheckInDecision.SHOW_EXPIRED
        }
    }
}
