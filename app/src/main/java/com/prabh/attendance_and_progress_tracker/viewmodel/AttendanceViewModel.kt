package com.prabh.attendance_and_progress_tracker.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.MstExamEntity
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import com.prabh.attendance_and_progress_tracker.data.local.TimetableEntity
import com.prabh.attendance_and_progress_tracker.data.repository.AttendanceRepository
import com.prabh.attendance_and_progress_tracker.domain.AttendanceCalculator
import com.prabh.attendance_and_progress_tracker.domain.AttendanceSummary
import com.prabh.attendance_and_progress_tracker.domain.SemesterType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SubjectDashboardItem(
    val subject: SubjectEntity,
    val summary: AttendanceSummary,
    val internalMarksTotal: Double,
    val todaySlots: List<TimetableEntity>,
    val latestStatusToday: AttendanceStatus?,
    val isLockedToday: Boolean
)

data class AttendanceUiState(
    val subjects: List<SubjectDashboardItem> = emptyList(),
    val allLogs: List<AttendanceLogEntity> = emptyList(),
    val timetableSlots: List<TimetableEntity> = emptyList(),
    val mstExams: List<MstExamEntity> = emptyList(),
    val semesterType: SemesterType = SemesterType.ODD,
    val overallPercentage: Double = 100.0
)

class AttendanceViewModel(
    private val repository: AttendanceRepository
) : ViewModel() {

    private val semesterTypeFlow = MutableStateFlow(SemesterType.ODD)

    val uiState: StateFlow<AttendanceUiState> = combine(
        repository.observeSubjects(),
        repository.observeAllLogs(),
        repository.observeAllSlots(),
        repository.observeMstExams(),
        semesterTypeFlow
    ) { subjects, logs, slots, exams, semesterType ->
        val today = LocalDate.now()
        val todayEpochDay = today.toEpochDay()
        val todayDayOfWeek = today.dayOfWeek.value // 1 = Mon .. 7 = Sun

        val logsBySubject = logs.groupBy { it.subjectId }
        val slotsBySubject = slots.groupBy { it.subjectId }

        val items = subjects.map { subject ->
            val subjectLogs = logsBySubject[subject.id].orEmpty()
            val summary = AttendanceCalculator.calculateAttendance(
                logs = subjectLogs,
                targetPercentage = 75.0,
                semesterType = semesterType,
                applyMstBenefits = true
            )
            val internalTotal = AttendanceCalculator.calculateInternalMarks(subject)
            val todaySubjectSlots = slotsBySubject[subject.id]
                .orEmpty()
                .filter { it.dayOfWeek == todayDayOfWeek }
                .sortedBy { it.startMinutesOfDay }

            val todayLog = subjectLogs.firstOrNull { it.epochDay == todayEpochDay }

            SubjectDashboardItem(
                subject = subject,
                summary = summary,
                internalMarksTotal = internalTotal,
                todaySlots = todaySubjectSlots,
                latestStatusToday = todayLog?.status,
                isLockedToday = todayLog?.isLocked == true &&
                        (todayLog.status == AttendanceStatus.PRESENT || todayLog.status == AttendanceStatus.ABSENT)
            )
        }

        val totalAttended = items.sumOf { it.summary.attendedClasses }
        val totalConducted = items.sumOf { it.summary.conductedClasses }
        val overallPercent = if (totalConducted == 0) {
            100.0
        } else {
            (totalAttended.toDouble() / totalConducted.toDouble()) * 100.0
        }

        AttendanceUiState(
            subjects = items,
            allLogs = logs,
            timetableSlots = slots,
            mstExams = exams,
            semesterType = semesterType,
            overallPercentage = overallPercent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttendanceUiState()
    )

    fun setSemesterType(type: SemesterType) {
        semesterTypeFlow.value = type
    }

    fun addSubject(
        name: String,
        code: String,
        roomLocation: String,
        isLab: Boolean
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return

        viewModelScope.launch {
            repository.addSubject(
                SubjectEntity(
                    name = trimmedName,
                    code = code.trim(),
                    roomLocation = roomLocation.trim(),
                    targetPercentage = 75.0,
                    isLab = isLab
                )
            )
        }
    }

    fun markAttendanceForToday(subjectId: Long, status: AttendanceStatus, note: String = "") {
        viewModelScope.launch {
            repository.recordAttendance(
                subjectId = subjectId,
                epochDay = LocalDate.now().toEpochDay(),
                status = status,
                note = note
            )
        }
    }

    fun updateMarks(
        subjectId: Long,
        mst1: Double?,
        mst2: Double?,
        quiz1: Double?,
        quiz2: Double?,
        assignment: Double?
    ) {
        viewModelScope.launch {
            repository.updateMarks(
                subjectId = subjectId,
                mst1 = mst1,
                mst2 = mst2,
                quiz1 = quiz1,
                quiz2 = quiz2,
                assignment = assignment
            )
        }
    }

    class Factory(private val repository: AttendanceRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
                return AttendanceViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}