package com.prabh.attendance_and_progress_tracker.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "assignments",
    indices = [
        Index(value = ["subjectId", "assignmentNumber"], unique = true)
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
data class AssignmentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val subjectId: Long,
    val assignmentNumber: Int, // 1..4
    val title: String = "",
    val dueEpochDay: Long? = null,
    val isSubmitted: Boolean = false,
    val marks: Double? = null
)
