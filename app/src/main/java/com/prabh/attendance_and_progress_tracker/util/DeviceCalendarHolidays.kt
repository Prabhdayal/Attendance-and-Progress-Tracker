package com.prabh.attendance_and_progress_tracker.util

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

fun isCalendarHolidayEvent(
    title: String,
    calendarDisplayName: String,
    description: String = "",
    isAllDay: Boolean = true,
    ownerAccount: String = ""
): Boolean {
    val cleanTitle = title.lowercase().trim()
    val cleanCalName = calendarDisplayName.lowercase().trim()
    val cleanDesc = description.lowercase().trim()
    val cleanOwner = ownerAccount.lowercase().trim()

    if (cleanOwner.contains("#holiday@")) {
        return true
    }

    // 1. Personal exclusion keywords (birthdays, personal reminders, meetings, appointments, tasks)
    val exclusionKeywords = listOf(
        "birthday", "b'day", "bday", "anniversary", "reminder", "appointment",
        "doctor", "dentist", "meeting", "task", "todo", "buy ", "pick up",
        "call ", "pay ", "bill ", "gym", "workout"
    )

    val matchesExclusion = exclusionKeywords.any { kw ->
        cleanTitle.contains(kw) || cleanDesc.contains(kw)
    }

    // Skip personal reminders unless the title or calendar name explicitly mentions holiday/festival
    if (matchesExclusion && !cleanTitle.contains("holiday") && !cleanCalName.contains("holiday") &&
        !cleanTitle.contains("festival") && !cleanCalName.contains("festival")
    ) {
        return false
    }

    // 2. Check if event originates from a dedicated Holiday/Festival calendar
    val holidayCalendarKeywords = listOf(
        "holiday", "holidays", "festival", "festivals", "public", "national", "observance"
    )
    if (holidayCalendarKeywords.any { cleanCalName.contains(it) }) {
        return true
    }

    // 3. Known holiday keywords in title or description
    val holidayKeywords = listOf(
        "holiday", "holidays", "vacation", "break", "closed", "no class", "no classes",
        "festival", "diwali", "deepavali", "eid", "christmas", "gandhi", "republic day",
        "independence day", "dussehra", "dasara", "durga puja", "holi", "good friday",
        "new year", "thanksgiving", "labor day", "memorial day", "juneteenth", "jayanti",
        "jayanthi", "ambedkar", "mahavir", "janmashtami", "ram navami", "ganesh", "pongal",
        "onam", "sankranti", "pagan", "observance", "bank holiday", "public holiday", "national day"
    )

    if (holidayKeywords.any { cleanTitle.contains(it) || cleanDesc.contains(it) }) {
        return true
    }

    // 4. For generic all-day events: accept if title contains holiday indicators
    if (isAllDay) {
        val genericHolidayIndicators = listOf("holiday", "fest", "off", "vacation", "break", "closed")
        return genericHolidayIndicators.any { cleanTitle.contains(it) }
    }

    return false
}

suspend fun loadDeviceCalendarHolidayEpochDays(
    context: Context,
    month: YearMonth
): Set<Long> = withContext(Dispatchers.IO) {
    if (
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) != PackageManager.PERMISSION_GRANTED
    ) {
        return@withContext emptySet()
    }

    val zone = ZoneId.systemDefault()
    val startMillis = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val endMillis = month.atEndOfMonth().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
    ContentUris.appendId(uriBuilder, startMillis)
    ContentUris.appendId(uriBuilder, endMillis)

    val projection = arrayOf(
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY,
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.STATUS,
        CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        CalendarContract.Instances.DESCRIPTION,
        CalendarContract.Instances.OWNER_ACCOUNT
    )
    val selection = "${CalendarContract.Instances.STATUS} != ?"
    val selectionArgs = arrayOf(CalendarContract.Instances.STATUS_CANCELED.toString())

    val monthStartEpochDay = month.atDay(1).toEpochDay()
    val monthEndEpochDay = month.atEndOfMonth().toEpochDay()

    val result = mutableSetOf<Long>()
    runCatching {
        context.contentResolver.query(
            uriBuilder.build(),
            projection,
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
            val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
            val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
            val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
            val calNameIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
            val descIdx = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
            val ownerIdx = cursor.getColumnIndex(CalendarContract.Instances.OWNER_ACCOUNT)

            while (cursor.moveToNext()) {
                if (beginIdx == -1) continue
                val isAllDay = allDayIdx != -1 && cursor.getInt(allDayIdx) == 1
                val title = if (titleIdx != -1) cursor.getString(titleIdx).orEmpty() else ""
                val calName = if (calNameIdx != -1) cursor.getString(calNameIdx).orEmpty() else ""
                val desc = if (descIdx != -1) cursor.getString(descIdx).orEmpty() else ""
                val owner = if (ownerIdx != -1) cursor.getString(ownerIdx).orEmpty() else ""

                if (!isCalendarHolidayEvent(title, calName, desc, isAllDay, owner)) continue

                val beginMillis = cursor.getLong(beginIdx)
                val eventEndMillis = if (endIdx != -1) cursor.getLong(endIdx) else beginMillis

                val (startEpochDay, endEpochDay) = if (isAllDay) {
                    val startDay = Instant.ofEpochMilli(beginMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    val endDay = if (eventEndMillis > beginMillis) {
                        val rawEndDay = Instant.ofEpochMilli(eventEndMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        (rawEndDay - 1).coerceAtLeast(startDay)
                    } else {
                        startDay
                    }
                    startDay to endDay
                } else {
                    val startDay = Instant.ofEpochMilli(beginMillis).atZone(zone).toLocalDate().toEpochDay()
                    val endDay = if (eventEndMillis > beginMillis) {
                        Instant.ofEpochMilli(eventEndMillis).atZone(zone).toLocalDate().toEpochDay()
                    } else {
                        startDay
                    }
                    startDay to endDay
                }

                val clampedStart = maxOf(startEpochDay, monthStartEpochDay)
                val clampedEnd = minOf(endEpochDay, monthEndEpochDay)
                for (epochDay in clampedStart..clampedEnd) {
                    result.add(epochDay)
                }
            }
        }
    }
    result
}
