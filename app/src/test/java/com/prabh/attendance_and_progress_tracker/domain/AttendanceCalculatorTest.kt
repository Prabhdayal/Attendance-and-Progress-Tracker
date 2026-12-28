package com.prabh.attendance_and_progress_tracker.domain

import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceCalculatorTest {

    @Test
    fun testHighestQuizMarks_takesMaximum() {
        val subjectWithBothQuizzes = SubjectEntity(
            name = "Math",
            quiz1Marks = 8.0,
            quiz2Marks = 10.0
        )
        assertEquals(10.0, subjectWithBothQuizzes.highestQuizMarks() ?: 0.0, 0.001)

        val subjectWithQuiz1Only = SubjectEntity(
            name = "Physics",
            quiz1Marks = 7.5,
            quiz2Marks = null
        )
        assertEquals(7.5, subjectWithQuiz1Only.highestQuizMarks() ?: 0.0, 0.001)
    }

    @Test
    fun testCalculateInternalMarks() {
        val subject = SubjectEntity(
            name = "OS",
            mst1Marks = 15.0,
            mst2Marks = 17.0,
            quiz1Marks = 8.0,
            quiz2Marks = 10.0, // max is 10.0
            assignmentMarks = 5.0
        )
        // mstAverage = (15 + 17) / 2 = 16.0
        // bestQuiz = 10.0
        // assignment = 5.0
        // total = 16.0 + 10.0 + 5.0 = 31.0
        val internal = AttendanceCalculator.calculateInternalMarks(subject)
        assertEquals(31.0, internal, 0.001)
    }
}
