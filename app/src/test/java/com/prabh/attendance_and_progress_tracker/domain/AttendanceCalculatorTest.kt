package com.prabh.attendance_and_progress_tracker.domain

import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun testCalculateInternalMarks_andFallbacks() {
        val subject = SubjectEntity(
            name = "OS",
            mst1Marks = 15.0,
            mst2Marks = 17.0,
            quiz1Marks = 8.0,
            quiz2Marks = 10.0,
            assignmentMarks = 5.0
        )
        assertEquals(31.0, AttendanceCalculator.calculateInternalMarks(subject), 0.001)

        val mst1Only = SubjectEntity(name = "DBMS", mst1Marks = 14.0, quiz1Marks = 6.0)
        assertEquals(20.0, AttendanceCalculator.calculateInternalMarks(mst1Only), 0.001)

        val empty = SubjectEntity(name = "CN")
        assertEquals(0.0, AttendanceCalculator.calculateInternalMarks(empty), 0.001)
    }

    @Test
    fun testCalculateAttendance_zeroClassesNoBonus() {
        val summary = AttendanceCalculator.calculateAttendance(
            logs = emptyList(),
            targetPercentage = 75.0,
            semesterType = SemesterType.ODD,
            applyMstBenefits = false
        )
        assertEquals(0, summary.attendedClasses)
        assertEquals(0, summary.conductedClasses)
        assertEquals(100.0, summary.percentage, 0.001)
        assertEquals(0, summary.safeBunkClasses)
        assertEquals(0, summary.classesNeededToTarget)
    }

    @Test
    fun testCalculateAttendance_oddAndEvenBonusAndCancelledExcluded() {
        val logs = listOf(
            AttendanceLogEntity(subjectId = 1, epochDay = 1, status = AttendanceStatus.PRESENT),
            AttendanceLogEntity(subjectId = 1, epochDay = 2, status = AttendanceStatus.ABSENT),
            AttendanceLogEntity(subjectId = 1, epochDay = 3, status = AttendanceStatus.CANCELLED)
        )

        val oddSummary = AttendanceCalculator.calculateAttendance(logs, 75.0, SemesterType.ODD, applyMstBenefits = true)
        assertEquals(5, oddSummary.attendedClasses) // 1 + 4
        assertEquals(6, oddSummary.conductedClasses) // 2 + 4

        val evenSummary = AttendanceCalculator.calculateAttendance(logs, 75.0, SemesterType.EVEN, applyMstBenefits = true)
        assertEquals(7, evenSummary.attendedClasses) // 1 + 6
        assertEquals(8, evenSummary.conductedClasses) // 2 + 6
    }

    @Test
    fun testCalculateAttendance_safeBunksAndRecovery() {
        val aboveTarget = (1L..8L).map {
            AttendanceLogEntity(subjectId = 1, epochDay = it, status = AttendanceStatus.PRESENT)
        }
        val bunkSummary = AttendanceCalculator.calculateAttendance(aboveTarget, 75.0, SemesterType.ODD, applyMstBenefits = false)
        assertEquals(2, bunkSummary.safeBunkClasses) // 8 / (8+2) = 80% >= 75%
        assertEquals(0, bunkSummary.classesNeededToTarget)

        val belowTarget = listOf(
            AttendanceLogEntity(subjectId = 1, epochDay = 1, status = AttendanceStatus.PRESENT),
            AttendanceLogEntity(subjectId = 1, epochDay = 2, status = AttendanceStatus.ABSENT),
            AttendanceLogEntity(subjectId = 1, epochDay = 3, status = AttendanceStatus.ABSENT)
        )
        val recoverSummary = AttendanceCalculator.calculateAttendance(belowTarget, 75.0, SemesterType.ODD, applyMstBenefits = false)
        assertEquals(0, recoverSummary.safeBunkClasses)
        assertEquals(5, recoverSummary.classesNeededToTarget) // (1+5)/(3+5) = 6/8 = 75%
    }

    @Test
    fun testCalculateAttendance_includesPerLogMstBenefitAndExcludesCancelled() {
        val logs = listOf(
            AttendanceLogEntity(id = 1L, subjectId = 1L, epochDay = 1000L, status = AttendanceStatus.PRESENT),
            AttendanceLogEntity(id = 2L, subjectId = 1L, epochDay = 1001L, status = AttendanceStatus.ABSENT),
            AttendanceLogEntity(id = 3L, subjectId = 1L, epochDay = 1002L, status = AttendanceStatus.CANCELLED),
            AttendanceLogEntity(id = 4L, subjectId = 1L, epochDay = 1003L, status = AttendanceStatus.ABSENT, isMstBenefit = true)
        )

        val noBonusSummary = AttendanceCalculator.calculateAttendance(
            logs = logs,
            targetPercentage = 75.0,
            semesterType = SemesterType.ODD,
            applyMstBenefits = false
        )
        assertEquals(2, noBonusSummary.attendedClasses)
        assertEquals(3, noBonusSummary.conductedClasses)
        assertEquals(66.6666, noBonusSummary.percentage, 0.01)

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

    @Test
    fun testCalculateAttendance_labCountsAsTwoClassesPerEntry() {
        val logs = listOf(
            AttendanceLogEntity(subjectId = 1, epochDay = 1, status = AttendanceStatus.PRESENT),
            AttendanceLogEntity(subjectId = 1, epochDay = 2, status = AttendanceStatus.ABSENT),
            AttendanceLogEntity(subjectId = 1, epochDay = 3, status = AttendanceStatus.CANCELLED)
        )
        val rawLab = AttendanceCalculator.calculateAttendance(
            logs = logs,
            targetPercentage = 75.0,
            semesterType = SemesterType.ODD,
            applyMstBenefits = false,
            classWeight = 2
        )
        assertEquals(2, rawLab.attendedClasses)
        assertEquals(4, rawLab.conductedClasses)
        assertEquals(50.0, rawLab.percentage, 0.001)

        val bonusLab = AttendanceCalculator.calculateAttendance(
            logs = logs,
            targetPercentage = 75.0,
            semesterType = SemesterType.ODD,
            applyMstBenefits = true,
            classWeight = 2
        )
        assertEquals(6, bonusLab.attendedClasses)  // 2 + 4 MST benefit
        assertEquals(8, bonusLab.conductedClasses) // 4 + 4 MST benefit
        assertEquals(75.0, bonusLab.percentage, 0.001)
    }

    @Test
    fun testSummarizeCounts_overallSafeBunkAndRecovery() {
        val safe = AttendanceCalculator.summarizeCounts(attended = 16, conducted = 20, targetPercentage = 75.0)
        assertEquals(80.0, safe.percentage, 0.001)
        assertEquals(1, safe.safeBunkClasses)
        assertEquals(0, safe.classesNeededToTarget)

        val behind = AttendanceCalculator.summarizeCounts(attended = 10, conducted = 20, targetPercentage = 75.0)
        assertEquals(50.0, behind.percentage, 0.001)
        assertEquals(0, behind.safeBunkClasses)
        assertEquals(20, behind.classesNeededToTarget) // (10+20)/(20+20) = 30/40 = 75%
    }

    @Test
    fun testTuteBonus_fourTutesEqualOneLecture() {
        assertEquals(0, AttendanceCalculator.tuteBonusLectures(0))
        assertEquals(0, AttendanceCalculator.tuteBonusLectures(3))
        assertEquals(1, AttendanceCalculator.tuteBonusLectures(4))
        assertEquals(2, AttendanceCalculator.tuteBonusLectures(9))

        val logs = listOf(
            AttendanceLogEntity(subjectId = 1, epochDay = 1, status = AttendanceStatus.PRESENT),
            AttendanceLogEntity(subjectId = 1, epochDay = 2, status = AttendanceStatus.ABSENT)
        )
        val summary = AttendanceCalculator.calculateAttendance(
            logs = logs,
            targetPercentage = 75.0,
            semesterType = SemesterType.ODD,
            applyMstBenefits = true,
            classWeight = 1,
            extraBonusLectures = AttendanceCalculator.tuteBonusLectures(8) // +2
        )
        // 1 present + 4 MST + 2 tutes = 7; 2 conducted + 4 MST + 2 tutes = 8
        assertEquals(7, summary.attendedClasses)
        assertEquals(8, summary.conductedClasses)
        assertEquals(87.5, summary.percentage, 0.001)
    }

    @Test
    fun testCalculateAttendance_hundredPercentTargetDoesNotProduceNaNOrInfinity() {
        val logs = listOf(
            AttendanceLogEntity(subjectId = 1, epochDay = 1, status = AttendanceStatus.PRESENT),
            AttendanceLogEntity(subjectId = 1, epochDay = 2, status = AttendanceStatus.ABSENT)
        )
        val summary = AttendanceCalculator.calculateAttendance(logs, 100.0, SemesterType.ODD, applyMstBenefits = false)
        assertTrue(summary.percentage.isFinite())
        assertTrue(summary.classesNeededToTarget >= 1)
    }
}
