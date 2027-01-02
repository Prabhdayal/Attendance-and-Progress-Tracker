package com.prabh.attendance_and_progress_tracker.viewmodel

import com.prabh.attendance_and_progress_tracker.domain.MorningCheckInDecision
import com.prabh.attendance_and_progress_tracker.domain.MorningCheckInEvaluator
import com.prabh.attendance_and_progress_tracker.ui.screens.defaultMinutesForLecture
import com.prabh.attendance_and_progress_tracker.ui.screens.formatLunchWindow
import com.prabh.attendance_and_progress_tracker.ui.screens.formatSingleTime12Hour
import com.prabh.attendance_and_progress_tracker.ui.screens.parseTimeStringToMinutes
import org.junit.Assert.assertEquals
import org.junit.Test

class MorningCheckInTest {

    @Test
    fun testEvaluate_hidesWhenNotLoadedDisabledWeekendHolidayOrMst() {
        fun eval(
            isLoaded: Boolean = true,
            isEnabled: Boolean = true,
            dayOfWeek: Int = 1,
            hasClassesToday: Boolean = true,
            isHolidayToday: Boolean = false,
            hasMstExamToday: Boolean = false,
            lastDismissedEpochDay: Long = -1L,
            snoozedEpochDay: Long? = null,
            currentMinutesOfDay: Int = 455
        ) = MorningCheckInEvaluator.evaluate(
            isLoaded = isLoaded,
            isEnabled = isEnabled,
            dayOfWeek = dayOfWeek,
            todayEpochDay = 100L,
            hasClassesToday = hasClassesToday,
            isHolidayToday = isHolidayToday,
            hasMstExamToday = hasMstExamToday,
            lastDismissedEpochDay = lastDismissedEpochDay,
            snoozedEpochDay = snoozedEpochDay,
            currentMinutesOfDay = currentMinutesOfDay,
            checkInTimeMinutes = 450,
            timeoutMinutes = 20
        )

        assertEquals(MorningCheckInDecision.HIDE, eval(isLoaded = false))
        assertEquals(MorningCheckInDecision.HIDE, eval(isEnabled = false))
        assertEquals(MorningCheckInDecision.HIDE, eval(dayOfWeek = 6)) // Saturday
        assertEquals(MorningCheckInDecision.HIDE, eval(dayOfWeek = 7)) // Sunday
        assertEquals(MorningCheckInDecision.HIDE, eval(hasClassesToday = false))
        assertEquals(MorningCheckInDecision.HIDE, eval(isHolidayToday = true))
        assertEquals(MorningCheckInDecision.HIDE, eval(hasMstExamToday = true))
        assertEquals(MorningCheckInDecision.HIDE, eval(lastDismissedEpochDay = 100L))
        assertEquals(MorningCheckInDecision.HIDE, eval(snoozedEpochDay = 100L))
    }

    @Test
    fun testEvaluate_activeAndExpiredWindows() {
        assertEquals(
            MorningCheckInDecision.HIDE,
            MorningCheckInEvaluator.evaluate(
                isLoaded = true,
                isEnabled = true,
                dayOfWeek = 2,
                todayEpochDay = 100L,
                hasClassesToday = true,
                isHolidayToday = false,
                hasMstExamToday = false,
                lastDismissedEpochDay = -1L,
                snoozedEpochDay = null,
                currentMinutesOfDay = 449, // 7:29 AM
                checkInTimeMinutes = 450,
                timeoutMinutes = 20
            )
        )
        assertEquals(
            MorningCheckInDecision.SHOW_ACTIVE,
            MorningCheckInEvaluator.evaluate(
                isLoaded = true,
                isEnabled = true,
                dayOfWeek = 2,
                todayEpochDay = 100L,
                hasClassesToday = true,
                isHolidayToday = false,
                hasMstExamToday = false,
                lastDismissedEpochDay = -1L,
                snoozedEpochDay = null,
                currentMinutesOfDay = 470, // 7:50 AM inclusive
                checkInTimeMinutes = 450,
                timeoutMinutes = 20
            )
        )
        assertEquals(
            MorningCheckInDecision.SHOW_EXPIRED,
            MorningCheckInEvaluator.evaluate(
                isLoaded = true,
                isEnabled = true,
                dayOfWeek = 2,
                todayEpochDay = 100L,
                hasClassesToday = true,
                isHolidayToday = false,
                hasMstExamToday = false,
                lastDismissedEpochDay = -1L,
                snoozedEpochDay = null,
                currentMinutesOfDay = 540, // 9:00 AM
                checkInTimeMinutes = 450,
                timeoutMinutes = 20
            )
        )
    }

    @Test
    fun testTimeFormatters_lunchAndLectureDefaults() {
        assertEquals("01:35 PM – 02:30 PM", formatLunchWindow(815, 870, use12Hour = true))
        assertEquals("13:35 – 14:30", formatLunchWindow(815, 870, use12Hour = false))
        assertEquals(540, defaultMinutesForLecture(1)) // 09:00 AM
        assertEquals(600, defaultMinutesForLecture(2, lectureDurationMinutes = 60)) // 10:00 AM with 60m duration
        assertEquals(900, defaultMinutesForLecture(6, lunchEndMinutes = 900)) // 03:00 PM
        assertEquals(450, parseTimeStringToMinutes("07:30 AM", use12Hour = true))
        assertEquals(815, parseTimeStringToMinutes("13:35", use12Hour = false))
        assertEquals("12:00 AM", formatSingleTime12Hour(0, use12Hour = true))
        assertEquals("12:00 PM", formatSingleTime12Hour(720, use12Hour = true))
    }
}
