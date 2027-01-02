package com.prabh.attendance_and_progress_tracker.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "holidays")
data class HolidayEntity(
    @PrimaryKey val epochDay: Long,
    val label: String,
    val isFromDeviceCalendar: Boolean = false
)