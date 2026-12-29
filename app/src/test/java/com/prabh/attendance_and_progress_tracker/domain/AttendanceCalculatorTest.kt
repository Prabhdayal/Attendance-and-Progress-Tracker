package com.prabh.attendance_and_progress_tracker.domain

import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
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

    @Test
    fun testCalculateAttendance_includesPerLogMstBenefitAndExcludesCancelled() {
        val logs = listOf(
            AttendanceLogEntity(id = 1L, subjectId = 1L, epochDay = 1000L, status = AttendanceStatus.PRESENT),
            AttendanceLogEntity(id = 2L, subjectId = 1L, epochDay = 1001L, status = AttendanceStatus.ABSENT),
            AttendanceLogEntity(id = 3L, subjectId = 1L, epochDay = 1002L, status = AttendanceStatus.CANCELLED),
            AttendanceLogEntity(id = 4L, subjectId = 1L, epochDay = 1003L, status = AttendanceStatus.ABSENT, isMstBenefit = true)
        )

        // Without semester bonus: Log 1 (PRESENT), Log 4 (isMstBenefit) -> 2 attended; Log 1, 2, 4 -> 3 conducted. Log 3 (CANCELLED) is ignored.
        val noBonusSummary = AttendanceCalculator.calculateAttendance(
            logs = logs,
            targetPercentage = 75.0,
            semesterType = SemesterType.ODD,
            applyMstBenefits = false
        )

        assertEquals(2, noBonusSummary.attendedClasses)
        assertEquals(3, noBonusSummary.conductedClasses)
        assertEquals(66.6666, noBonusSummary.percentage, 0.01)

        // With ODD semester bonus (+4): attended = 2 + 4 = 6; conducted = 3 + 4 = 7.
        val bonusSummary = AttendanceCalculator.calculateAttendance(
            logs = logs,
            targetPercentage = 75.0,
            semesterType = SemesterType.ODD,
            applyMstBenefits = true
        )

        assertEquals(6, bonusSummary.attendedClasses)
        assertEquals(7, bonusSummary.conductedClasses)
        assertEquals(85.714, bonusSummary.percentage, 0.01)
    }
}
