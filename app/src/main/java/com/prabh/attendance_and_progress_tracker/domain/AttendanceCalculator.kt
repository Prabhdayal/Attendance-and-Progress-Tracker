package com.prabh.attendance_and_progress_tracker.domain

import android.health.connect.datatypes.units.Percentage
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import org.intellij.lang.annotations.Subst
import kotlin.math.ceil
import kotlin.math.floor

enum class SemesterType(val mstBenefitPerSubject: Int){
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

object AttendanceCalculator{
    fun calculateAttendance(
        logs: List<AttendanceLogEntity>,
        targetPercentage: Double = 75.0,
        semesterType: SemesterType = SemesterType.ODD,
        applyMstBenefits: Boolean = true
    ): AttendanceSummary {
        val validLogs = logs.filter { it.status != AttendanceStatus.CANCELLED }
        val loggedPresent = validLogs.count { it.status == AttendanceStatus.PRESENT }
        val loggedAbsent = validLogs.count { it.status == AttendanceStatus.ABSENT }

        val benefitCredits = if (applyMstBenefits) semesterType.mstBenefitPerSubject else 0
        val totalPresent = loggedPresent + benefitCredits
        val totalConducted = loggedPresent + loggedAbsent + benefitCredits

        if (totalConducted == 0) {
            return AttendanceSummary(
                attendedClasses = 0,
                conductedClasses = 0,
                percentage = 100.0,
                safeBunkClasses = 0,
                classesNeededToTarget = 0
            )
        }

        val currentPercent = (totalPresent.toDouble() / totalConducted.toDouble()) * 100.0
        val targetFraction = (targetPercentage / 100.0).coerceIn(0.0, 0.9999)

        val activeLogs = logs.filter { it.status != AttendanceStatus.CANCELLED }
        val attendedBase = activeLogs.count { it.status == AttendanceStatus.PRESENT || it.isMstBenefit }
        val conductedBase = activeLogs.count {
            it.status == AttendanceStatus.PRESENT ||
                    it.status == AttendanceStatus.ABSENT ||
                    it.isMstBenefit
        }
        
        // Safe bunks: totalPresent / (totalConducted + b) >= targetFraction
        // => b <= (totalPresent / targetFraction) - totalConducted
        val safeBunks = if (currentPercent >= targetPercentage) {
            floor((totalPresent.toDouble() / targetFraction) - totalConducted.toDouble())
                .toInt()
                .coerceAtLeast(0)
        } else {
            0
        }

        // Classes needed to recover: (totalPresent + x) / (totalConducted + x) >= targetFraction
        // => x >= (targetFraction * totalConducted - totalPresent) / (1.0 - targetFraction)
        val classesNeeded = if (currentPercent < targetPercentage) {
            val rawNeeded = ((targetFraction * totalConducted) - totalPresent) / (1.0 - targetFraction)
            ceil(rawNeeded).toInt().coerceAtLeast(1)
        } else {
            0
        }

        return AttendanceSummary(
            attendedClasses = totalPresent,
            conductedClasses = totalConducted,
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