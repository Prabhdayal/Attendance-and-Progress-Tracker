package com.prabh.attendance_and_progress_tracker.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AttendanceStatus {
    PRESENT,
    ABSENT,
    CANCELLED
}

@Entity(
    tableName = "attendance_logs",
    indices = [
        Index(value = ["subjectId", "epochDay"], unique = true)
    ],
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AttendanceLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val subjectId: Long,
    val epochDay: Long,
    val status: AttendanceStatus,
    val isLocked: Boolean = true,
    val isMstBenefit: Boolean = false,
    val note: String = ""
)