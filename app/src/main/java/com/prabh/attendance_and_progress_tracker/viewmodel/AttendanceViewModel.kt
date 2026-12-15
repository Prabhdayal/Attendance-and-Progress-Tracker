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

    // Add these state flows right below semesterTypeFlow:
    private val lunchStartMinutesFlow = MutableStateFlow(13 * 60) // Default 1:00 PM (780)
    private val lunchEndMinutesFlow = MutableStateFlow(14 * 60)   // Default 2:00 PM (840)

    val lunchWindow: StateFlow<Pair<Int, Int>> = combine(
        lunchStartMinutesFlow,
        lunchEndMinutesFlow
    ) { start, end -> start to end }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 780 to 840)

    fun setLunchWindow(startMinutes: Int, endMinutes: Int) {
        if (endMinutes > startMinutes) {
            lunchStartMinutesFlow.value = startMinutes
            lunchEndMinutesFlow.value = endMinutes
        }
    }

    /**
     * Adds a weekly slot (55 min for lecture, 110 min for 2-lecture lab).
     * Returns false if the slot overlaps with the global lunch break.
     */
    fun addTimetableSlot(
        subjectId: Long,
        dayOfWeek: Int,
        startMinutesOfDay: Int,
        isLab: Boolean
    ): Boolean {
        val duration = if (isLab) 110 else 55
        val endMinutes = startMinutesOfDay + duration
        val lunchStart = lunchStartMinutesFlow.value
        val lunchEnd = lunchEndMinutesFlow.value

        val overlapsLunch = startMinutesOfDay < lunchEnd && endMinutes > lunchStart
        if (overlapsLunch) return false

        viewModelScope.launch {
            repository.addTimetableSlot(
                TimetableEntity(
                    subjectId = subjectId,
                    dayOfWeek = dayOfWeek,
                    startMinutesOfDay = startMinutesOfDay,
                    durationMinutes = duration
                )
            )
        }
        return true
    }

    fun addMstExam(
        subjectId: Long,
        mstNumber: Int,
        examEpochDay: Long,
        timeSlotLabel: String
    ) {
        viewModelScope.launch {
            repository.addMstExam(
                MstExamEntity(
                    subjectId = subjectId,
                    mstNumber = mstNumber.coerceIn(1, 2),
                    examEpochDay = examEpochDay,
                    timeSlotLabel = timeSlotLabel.trim()
                )
            )
        }
    }

    fun buildBackupJson(): String {
        val state = uiState.value
        val root = org.json.JSONObject()
        root.put("exportedAtEpochDay", LocalDate.now().toEpochDay())
        root.put("semesterType", state.semesterType.name)
        root.put("lunchStartMinutes", lunchStartMinutesFlow.value)
        root.put("lunchEndMinutes", lunchEndMinutesFlow.value)

        val subjectsArray = org.json.JSONArray()
        state.subjects.forEach { item ->
            val s = item.subject
            subjectsArray.put(
                org.json.JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("code", s.code)
                    put("roomLocation", s.roomLocation)
                    put("isLab", s.isLab)
                    put("mst1Marks", s.mst1Marks)
                    put("mst2Marks", s.mst2Marks)
                    put("quiz1Marks", s.quiz1Marks)
                    put("quiz2Marks", s.quiz2Marks)
                    put("assignmentMarks", s.assignmentMarks)
                    put("attendancePercentage", item.summary.percentage)
                }
            )
        }
        root.put("subjects", subjectsArray)

        val logsArray = org.json.JSONArray()
        state.allLogs.forEach { log ->
            logsArray.put(
                org.json.JSONObject().apply {
                    put("id", log.id)
                    put("subjectId", log.subjectId)
                    put("epochDay", log.epochDay)
                    put("status", log.status.name)
                    put("isLocked", log.isLocked)
                    put("note", log.note)
                }
            )
        }
        root.put("attendanceLogs", logsArray)

        return root.toString(2)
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

    fun addLectureSlot(
        subjectId: Long,
        dayOfWeek: Int,
        lectureNumber: Int,
        roomLocation: String,
        isLab: Boolean,
        startMinutesOfDay: Int = defaultStartMinutesForLecture(lectureNumber),
        durationMinutes: Int = if (isLab) 110 else 55
    ): Boolean {
        if (lectureNumber !in 1..8) return false

        val spansLunchAfterLec5 = isLab && lectureNumber == 5
        if (spansLunchAfterLec5) return false

        val endMinutes = startMinutesOfDay + durationMinutes
        val lunchStart = lunchStartMinutesFlow.value
        val lunchEnd = lunchEndMinutesFlow.value
        if (startMinutesOfDay < lunchEnd && endMinutes > lunchStart) return false

        viewModelScope.launch {
            repository.addTimetableSlot(
                TimetableEntity(
                    subjectId = subjectId,
                    dayOfWeek = dayOfWeek,
                    startMinutesOfDay = startMinutesOfDay,
                    durationMinutes = durationMinutes,
                    lectureNumber = lectureNumber,
                    roomLocation = roomLocation.trim()
                )
            )
        }
        return true
    }

    private fun defaultStartMinutesForLecture(lectureNumber: Int): Int {
        // Lectures 1–5 before lunch; Lectures 6–8 after the lunch break following Lecture 5
        val baseStart = 9 * 60 // 09:00 AM
        val postLunchOffset = if (lectureNumber >= 6) 60 else 0 // 60-min lunch after Lecture 5
        return baseStart + ((lectureNumber - 1) * 55) + postLunchOffset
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

    fun deleteTimetableSlot(slot: TimetableEntity){
        viewModelScope.launch {
            repository.deleteTimetableSlot(slot)
        }
    }

    fun updateTimetableSlot(
        existing: TimetableEntity,
        dayOfWeek: Int,
        lectureNumber: Int,
        roomLocation: String,
        startMinutesOfDay: Int
    ): Boolean {
        if(dayOfWeek !in 1..5 || lectureNumber !in 1..8)return false
        val duration = if (existing.durationMinutes == 110) 110 else 55
        if (duration == 110 && lectureNumber == 5) return false

        val endMinutes = startMinutesOfDay + duration
        val lunchStart = lunchStartMinutesFlow.value
        val lunchEnd = lunchEndMinutesFlow.value
        if (startMinutesOfDay < lunchEnd && endMinutes > lunchStart) return false

        viewModelScope.launch {
            repository.updateTimetableSlot(
                existing.copy(
                    dayOfWeek = dayOfWeek,
                    lectureNumber = lectureNumber,
                    roomLocation = roomLocation.trim(),
                    startMinutesOfDay = startMinutesOfDay,
                    durationMinutes = duration
                )
            )
        }
        return true
    }

    fun restoreFromJson(
        rawJson: String,
        onComplete: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val result = runCatching {
                val root = org.json.JSONObject(rawJson)
                if (!root.has("subjects") && !root.has("attendanceLogs")) {
                    throw IllegalArgumentException("Invalid backup file: missing subjects or attendanceLogs.")
                }

                val semesterStr = root.optString("semesterType", SemesterType.ODD.name)
                runCatching { SemesterType.valueOf(semesterStr) }.getOrNull()?.let {
                    semesterTypeFlow.value = it
                }

                val lunchStart = root.optInt("lunchStartMinutes", lunchStartMinutesFlow.value)
                val lunchEnd = root.optInt("lunchEndMinutes", lunchEndMinutesFlow.value)
                if (lunchEnd > lunchStart) {
                    lunchStartMinutesFlow.value = lunchStart
                    lunchEndMinutesFlow.value = lunchEnd
                }

                val subjectsArray = root.optJSONArray("subjects") ?: org.json.JSONArray()
                val subjectIdMap = mutableMapOf<Long, Long>()

                for (i in 0 until subjectsArray.length()) {
                    val obj = subjectsArray.getJSONObject(i)
                    val oldId = obj.optLong("id", -1L)
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue

                    val insertedId = repository.addSubject(
                        SubjectEntity(
                            name = name,
                            code = obj.optString("code", ""),
                            roomLocation = obj.optString("roomLocation", ""),
                            targetPercentage = 75.0,
                            isLab = obj.optBoolean("isLab", false),
                            mst1Marks = if (obj.has("mst1Marks") && !obj.isNull("mst1Marks")) obj.getDouble("mst1Marks") else null,
                            mst2Marks = if (obj.has("mst2Marks") && !obj.isNull("mst2Marks")) obj.getDouble("mst2Marks") else null,
                            quiz1Marks = if (obj.has("quiz1Marks") && !obj.isNull("quiz1Marks")) obj.getDouble("quiz1Marks") else null,
                            quiz2Marks = if (obj.has("quiz2Marks") && !obj.isNull("quiz2Marks")) obj.getDouble("quiz2Marks") else null,
                            assignmentMarks = if (obj.has("assignmentMarks") && !obj.isNull("assignmentMarks")) obj.getDouble("assignmentMarks") else null
                        )
                    )
                    if (oldId != -1L) {
                        subjectIdMap[oldId] = insertedId
                    }
                }

                val logsArray = root.optJSONArray("attendanceLogs") ?: org.json.JSONArray()
                var restoredLogs = 0
                for (i in 0 until logsArray.length()) {
                    val obj = logsArray.getJSONObject(i)
                    val mappedSubjectId = subjectIdMap[obj.optLong("subjectId", -1L)] ?: continue
                    val status = runCatching {
                        AttendanceStatus.valueOf(obj.optString("status", AttendanceStatus.PRESENT.name))
                    }.getOrDefault(AttendanceStatus.PRESENT)

                    repository.recordAttendance(
                        subjectId = mappedSubjectId,
                        epochDay = obj.optLong("epochDay", LocalDate.now().toEpochDay()),
                        status = status,
                        note = obj.optString("note", "")
                    )
                    restoredLogs++
                }

                "Restored ${subjectIdMap.size} subject(s) and $restoredLogs log(s)."
            }
            onComplete(result)
        }
    }
}