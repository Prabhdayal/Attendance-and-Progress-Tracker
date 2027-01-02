package com.prabh.attendance_and_progress_tracker.util

import org.junit.Assert
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class DeviceCalendarHolidaysTest {

    @Test
    fun testIsCalendarHolidayEvent_filtersOutPersonalEventsAndBirthdays() {
        // Birthdays and personal reminders should be filtered out
        assertFalse(isCalendarHolidayEvent(title = "John's Birthday", calendarDisplayName = "Personal Calendar"))
        assertFalse(isCalendarHolidayEvent(title = "Buy Groceries", calendarDisplayName = "Personal Calendar"))
        assertFalse(isCalendarHolidayEvent(title = "Dentist Appointment", calendarDisplayName = "Reminders"))
        assertFalse(isCalendarHolidayEvent(title = "Project Meeting", calendarDisplayName = "Work"))
        assertFalse(isCalendarHolidayEvent(title = "Pay Electricity Bill", calendarDisplayName = "Personal"))
    }

    @Test
    fun testIsCalendarHolidayEvent_identifiesHolidaysAndFestivals() {
        // Holiday calendar titles
        assertTrue(isCalendarHolidayEvent(title = "Diwali", calendarDisplayName = "Holidays in India"))
        assertTrue(isCalendarHolidayEvent(title = "Gandhi Jayanti", calendarDisplayName = "Holidays in India"))
        assertTrue(isCalendarHolidayEvent(title = "Christmas Day", calendarDisplayName = "Holidays"))
        assertTrue(isCalendarHolidayEvent(title = "Republic Day", calendarDisplayName = "Public Holidays"))
        assertTrue(isCalendarHolidayEvent(title = "Institute Holiday", calendarDisplayName = "General"))
        assertTrue(isCalendarHolidayEvent(title = "College Closed", calendarDisplayName = "Classes"))
    }

    @Test
    fun testMultiDayAllDayEventRange() {
        // Simulate multi-day all-day holiday Oct 2, 2024 to Oct 4, 2024 (3 days)
        // Begin: 2024-10-02 00:00:00 UTC
        // End: 2024-10-05 00:00:00 UTC (exclusive)
        val beginMillis = Instant.parse("2024-10-02T00:00:00Z").toEpochMilli()
        val endMillis = Instant.parse("2024-10-05T00:00:00Z").toEpochMilli()

        val startDay = Instant.ofEpochMilli(beginMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
        val rawEndDay = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
        val endDay = (rawEndDay - 1).coerceAtLeast(startDay)

        val days = (startDay..endDay).toList()

        assertEquals(3, days.size)
        assertEquals(Instant.parse("2024-10-02T00:00:00Z").atZone(ZoneOffset.UTC).toLocalDate().toEpochDay(), days[0])
        assertEquals(Instant.parse("2024-10-03T00:00:00Z").atZone(ZoneOffset.UTC).toLocalDate().toEpochDay(), days[1])
        assertEquals(Instant.parse("2024-10-04T00:00:00Z").atZone(ZoneOffset.UTC).toLocalDate().toEpochDay(), days[2])
    }

    private fun assertEquals(expected: Any, actual: Any) {
        Assert.assertEquals(expected, actual)
    }
}
