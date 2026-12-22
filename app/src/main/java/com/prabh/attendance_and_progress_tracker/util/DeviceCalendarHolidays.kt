package com.prabh.attendance_and_progress_tracker.util

import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

fun loadDeviceCalendarHolidayEpochDays(
    context: Context,
    month: YearMonth
): Set<Long> {
    val zone = ZoneId.systemDefault()
    val startMillis = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val endMillis = month.atEndOfMonth().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
    ContentUris.appendId(uriBuilder, startMillis)
    ContentUris.appendId(uriBuilder, endMillis)

    val projection = arrayOf(
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.ALL_DAY
    )

    val result = mutableSetOf<Long>()
    runCatching {
        context.contentResolver.query(
            uriBuilder.build(),
            projection,
            null,
            null,
            null
        )?.use { cursor ->
            val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
            val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
            while (cursor.moveToNext()) {
                if (beginIdx == -1) continue
                val isAllDay = allDayIdx != -1 && cursor.getInt(allDayIdx) == 1
                if (!isAllDay) continue
                val epochDay = Instant.ofEpochMilli(cursor.getLong(beginIdx))
                    .atZone(zone)
                    .toLocalDate()
                    .toEpochDay()
                result.add(epochDay)
            }
        }
    }
    return result
}