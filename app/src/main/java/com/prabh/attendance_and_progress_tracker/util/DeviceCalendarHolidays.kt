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
        CalendarContract.Instances.ALL_DAY,
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.STATUS
    )
    val selection = "${CalendarContract.Instances.STATUS} != ?"
    val selectionArgs = arrayOf(CalendarContract.Instances.STATUS_CANCELED.toString())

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
            val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
            val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)

            while (cursor.moveToNext()) {
                if (beginIdx == -1) continue
                val isAllDay = allDayIdx != -1 && cursor.getInt(allDayIdx) == 1
                val title = if (titleIdx != -1) cursor.getString(titleIdx).orEmpty() else ""

                // Keep all-day events, or timed events explicitly labeled as holidays
                if (!isAllDay && !title.contains("holiday", ignoreCase = true)) continue

                val beginMillis = cursor.getLong(beginIdx)
                val epochDay = if (isAllDay) {
                    Instant.ofEpochMilli(beginMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                } else {
                    Instant.ofEpochMilli(beginMillis).atZone(zone).toLocalDate().toEpochDay()
                }
                result.add(epochDay)
            }
        }
    }
    result
}