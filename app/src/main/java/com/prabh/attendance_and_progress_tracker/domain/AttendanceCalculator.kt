package com.prabh.attendance_and_progress_tracker.domain

import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import kotlin.math.ceil
import kotlin.math.floor

enum class SemesterType(val mstBenefitPerSubject: Int) {
    ODD(4),
    EVEN(6)
}

data class AttendanceSummary(
    val attendedClasses: Int,
    val conductedClasses: Int,
    val percentage: Double,
    val safeBunkClasses: Int,
    val classesNeededToTarget: Int
)

object AttendanceCalculator {
    /**
     * Spec #39: Every 4 attended tutorials (tutes) convert to 1 full lecture bonus.
     */
    fun tuteBonusLectures(tutesAttended: Int): Int = (tutesAttended / 4).coerceAtLeast(0)

    fun calculateAttendance(
        logs: List<AttendanceLogEntity>,
        targetPercentage: Double = 75.0,
        semesterType: SemesterType = SemesterType.ODD,
        applyMstBenefits: Boolean = true,
        classWeight: Int = 1,
        extraBonusLectures: Int = 0
    ): AttendanceSummary {
        val weight = classWeight.coerceAtLeast(1)
        val validLogs = logs.filter { it.status != AttendanceStatus.CANCELLED }
        val loggedPresent = validLogs.count { it.status == AttendanceStatus.PRESENT || it.isMstBenefit } * weight
        val loggedConducted = validLogs.count {
            it.status == AttendanceStatus.PRESENT ||
                it.status == AttendanceStatus.ABSENT ||
                it.isMstBenefit
        } * weight

        val benefitCredits = if (applyMstBenefits) {
            semesterType.mstBenefitPerSubject + extraBonusLectures.coerceAtLeast(0)
        } else {
            0
        }
        return summarizeCounts(
            attended = loggedPresent + benefitCredits,
            conducted = loggedConducted + benefitCredits,
            targetPercentage = targetPercentage
        )
    }

    fun summarizeCounts(
        attended: Int,
        conducted: Int,
        targetPercentage: Double = 75.0
    ): AttendanceSummary {
        if (conducted == 0) {
            return AttendanceSummary(
                attendedClasses = 0,
                conductedClasses = 0,
                percentage = 100.0,
                safeBunkClasses = 0,
                classesNeededToTarget = 0
            )
        }

        val currentPercent = (attended.toDouble() / conducted.toDouble()) * 100.0
        val targetFraction = (targetPercentage / 100.0).coerceIn(0.0, 0.9999)

        val safeBunks = if (currentPercent >= targetPercentage && targetFraction > 0.0) {
            floor((attended.toDouble() / targetFraction) - conducted.toDouble())
                .toInt()
                .coerceAtLeast(0)
        } else {
            0
        }

        val classesNeeded = if (currentPercent < targetPercentage) {
            val rawNeeded = ((targetFraction * conducted) - attended) / (1.0 - targetFraction)
            ceil(rawNeeded).toInt().coerceAtLeast(1)
        } else {
            0
        }

        return AttendanceSummary(
            attendedClasses = attended,
            conductedClasses = conducted,
            percentage = currentPercent,
            safeBunkClasses = safeBunks,
            classesNeededToTarget = classesNeeded
        )
    }

    /**
     * Computes internal assessment total using:
     * - Average of MST 1 and MST 2 (if both present; falls back to whichever is available)
     * - Higher of Quiz 1 and Quiz 2
     * - Assignment marks
     */
    fun calculateInternalMarks(subject: SubjectEntity): Double {
        val mstAverage = when {
            subject.mst1Marks != null && subject.mst2Marks != null ->
                (subject.mst1Marks + subject.mst2Marks) / 2.0
            subject.mst1Marks != null -> subject.mst1Marks
            subject.mst2Marks != null -> subject.mst2Marks
            else -> 0.0
        }

        val bestQuiz = subject.highestQuizMarks() ?: 0.0
        val assignment = subject.assignmentMarks ?: 0.0

        return mstAverage + bestQuiz + assignment
    }
}
