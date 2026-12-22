package com.prabh.attendance_and_progress_tracker.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val colorHex: Long = 0xFF4F8EF7,
    val name: String,
    val code: String = "",
    val roomLocation: String = "",
    val targetPercentage: Double = 75.0,
    val isLab: Boolean = false,
    val mst1Marks: Double? = null,
    val mst2Marks: Double? = null,
    val quiz1Marks: Double? = null,
    val quiz2Marks: Double? = null,
    val assignmentMarks: Double? = null
) {
//    Returns the higher of Quiz 1 and Quiz 2 for internal marks calculation.
fun highestQuizMarks(): Double? {
    return when{
        quiz1Marks != null && quiz2Marks != null -> maxOf(quiz1Marks, quiz2Marks)
        quiz1Marks != null -> quiz1Marks
        quiz2Marks != null -> quiz2Marks
        else -> null
    }
}
}