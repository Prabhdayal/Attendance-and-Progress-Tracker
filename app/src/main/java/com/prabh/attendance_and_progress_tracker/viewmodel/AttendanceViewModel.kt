package com.prabh.attendance_and_progress_tracker.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.HolidayDao
import com.prabh.attendance_and_progress_tracker.data.local.HolidayEntity
import com.prabh.attendance_and_progress_tracker.data.local.MstExamEntity
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import com.prabh.attendance_and_progress_tracker.data.local.TimetableEntity
import com.prabh.attendance_and_progress_tracker.data.repository.AttendanceRepository
import com.prabh.attendance_and_progress_tracker.domain.AttendanceCalculator
import com.prabh.attendance_and_progress_tracker.domain.AttendanceSummary
import com.prabh.attendance_and_progress_tracker.domain.SemesterType
import com.prabh.attendance_and_progress_tracker.ui.screens.defaultMinutesForLecture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class SubjectDashboardItem(
    val subject: SubjectEntity,
    val summary: AttendanceSummary,
    val exactAttendedClasses: Int,
    val exactConductedClasses: Int,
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
    val holidays: List<HolidayEntity> = emptyList(),
    val semesterNumber: Int = 5,
    val semesterType: SemesterType = SemesterType.ODD,
    val overallPercentage: Double = 100.0
)

class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val holidayDao: HolidayDao,
    private val preferences: AppPreferences
) : ViewModel() {

    private val semesterNumberFlow = MutableStateFlow(preferences.getSemesterNumber())
    private val semesterTypeFlow = MutableStateFlow(
        if (semesterNumberFlow.value % 2 == 0) SemesterType.EVEN else SemesterType.ODD
    )

    private val use12HourClockFlow = MutableStateFlow(preferences.isUse12HourClock())

    val use12HourClock: StateFlow<Boolean> = use12HourClockFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), preferences.isUse12HourClock())

    val persistedUse12HourClock: StateFlow<Boolean> = use12HourClockFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), preferences.isUse12HourClock())

    fun setUse12HourClock(enabled: Boolean) {
        preferences.setUse12HourClock(enabled)
        use12HourClockFlow.value = enabled
    }

    fun selectSemester(semesterNumber: Int) {
        setSemesterNumber(semesterNumber)
    }

    val uiState: StateFlow<AttendanceUiState> = combine(
        listOf(
            repository.observeSubjects(),
            repository.observeAllLogs(),
            repository.observeAllSlots(),
            repository.observeMstExams(),
            holidayDao.observeAll(),
            semesterNumberFlow,
            semesterTypeFlow
        )
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val subjects = values[0] as List<SubjectEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[1] as List<AttendanceLogEntity>
        @Suppress("UNCHECKED_CAST")
        val slots = values[2] as List<TimetableEntity>
        @Suppress("UNCHECKED_CAST")
        val exams = values[3] as List<MstExamEntity>
        @Suppress("UNCHECKED_CAST")
        val holidays = values[4] as List<HolidayEntity>
        val semesterNumber = values[5] as Int
        val semesterType = values[6] as SemesterType

        val today = LocalDate.now()
        val todayEpochDay = today.toEpochDay()
        val todayDayOfWeek = today.dayOfWeek.value // 1 = Mon .. 7 = Sun

        val logsBySubject = logs.groupBy { it.subjectId }
        val slotsBySubject = slots.groupBy { it.subjectId }

        val items = subjects.map { subject ->
            val subjectLogs = logsBySubject[subject.id].orEmpty()
            val summary = AttendanceCalculator.calculateAttendance(
                logs = subjectLogs,
                targetPercentage = subject.targetPercentage,
                semesterType = semesterType,
                applyMstBenefits = true
            )

            // Exact conducted & attended classes without semester +4 / +6 bonus
            val exactAttended = subjectLogs.count {
                it.status == AttendanceStatus.PRESENT || it.isMstBenefit
            }
            val exactConducted = subjectLogs.count {
                it.status == AttendanceStatus.PRESENT ||
                        it.status == AttendanceStatus.ABSENT ||
                        it.isMstBenefit
            }

            // No internal marks for lab subjects
            val internalTotal = if (subject.isLab) {
                0.0
            } else {
                AttendanceCalculator.calculateInternalMarks(subject)
            }

            val todaySubjectSlots = slotsBySubject[subject.id]
                .orEmpty()
                .filter { it.dayOfWeek == todayDayOfWeek }
                .sortedBy { it.startMinutesOfDay }

            val todayLog = subjectLogs.firstOrNull { it.epochDay == todayEpochDay }

            SubjectDashboardItem(
                subject = subject,
                summary = summary,
                exactAttendedClasses = exactAttended,
                exactConductedClasses = exactConducted,
                internalMarksTotal = internalTotal,
                todaySlots = todaySubjectSlots,
                latestStatusToday = todayLog?.status,
                isLockedToday = todayLog?.isLocked == true &&
                        (todayLog.status == AttendanceStatus.PRESENT || todayLog.status == AttendanceStatus.ABSENT)
            )
        }

        val totalAttended = items.sumOf { it.exactAttendedClasses }
        val totalConducted = items.sumOf { it.exactConductedClasses }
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
            holidays = holidays,
            semesterNumber = semesterNumber,
            semesterType = semesterType,
            overallPercentage = overallPercent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttendanceUiState(
            semesterNumber = preferences.getSemesterNumber(),
            semesterType = if (preferences.getSemesterNumber() % 2 == 0) {
                SemesterType.EVEN
            } else {
                SemesterType.ODD
            }
        )
    )

    fun toggleHoliday(epochDay: Long, label: String = "Holiday") {
        viewModelScope.launch {
            val exists = uiState.value.holidays.any { it.epochDay == epochDay }
            if (exists) {
                holidayDao.deleteByEpochDay(epochDay)
            } else {
                holidayDao.upsert(
                    HolidayEntity(
                        epochDay = epochDay,
                        label = label,
                        isFromDeviceCalendar = false
                    )
                )
            }
        }
    }

    fun setSemesterType(type: SemesterType) {
        val nextSem = if (type == SemesterType.EVEN) {
            if (semesterNumberFlow.value % 2 == 0) semesterNumberFlow.value else semesterNumberFlow.value + 1
        } else {
            if (semesterNumberFlow.value % 2 == 1) semesterNumberFlow.value else semesterNumberFlow.value + 1
        }.coerceIn(1, 12)
        setSemesterNumber(nextSem)
    }

    fun setSemesterNumber(semesterNumber: Int): SemesterType {
        val clamped = semesterNumber.coerceIn(1, 12)
        val type = if (clamped % 2 == 0) SemesterType.EVEN else SemesterType.ODD
        preferences.setSemesterNumber(clamped)
        semesterNumberFlow.value = clamped
        semesterTypeFlow.value = type
        return type
    }

    private val lunchStartMinutesFlow = MutableStateFlow(815) // 01:35 PM
    private val lunchEndMinutesFlow = MutableStateFlow(870)   // 02:30 PM

    val lunchWindow: StateFlow<Pair<Int, Int>> = combine(
        lunchStartMinutesFlow,
        lunchEndMinutesFlow
    ) { start, end -> start to end }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 815 to 870)

    fun setLunchWindow(startMinutes: Int, endMinutes: Int) {
        if (endMinutes > startMinutes) {
            lunchStartMinutesFlow.value = startMinutes
            lunchEndMinutesFlow.value = endMinutes
        }
    }

    // MST exams can occur during lunch time, so no lunch check is applied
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
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAtEpochDay", LocalDate.now().toEpochDay())
        root.put("semesterNumber", state.semesterNumber)
        root.put("semesterType", state.semesterType.name)
        root.put("use12HourClock", use12HourClockFlow.value)
        root.put("lunchStartMinutes", lunchStartMinutesFlow.value)
        root.put("lunchEndMinutes", lunchEndMinutesFlow.value)

        val subjectsArray = JSONArray()
        state.subjects.forEach { item ->
            val s = item.subject
            subjectsArray.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("code", s.code)
                    put("roomLocation", s.roomLocation)
                    put("targetPercentage", s.targetPercentage)
                    put("isLab", s.isLab)
                    put("mst1Marks", s.mst1Marks)
                    put("mst2Marks", s.mst2Marks)
                    put("quiz1Marks", s.quiz1Marks)
                    put("quiz2Marks", s.quiz2Marks)
                    put("assignmentMarks", s.assignmentMarks)
                }
            )
        }
        root.put("subjects", subjectsArray)

        val slotsArray = JSONArray()
        state.timetableSlots.forEach { slot ->
            slotsArray.put(
                JSONObject().apply {
                    put("id", slot.id)
                    put("subjectId", slot.subjectId)
                    put("dayOfWeek", slot.dayOfWeek)
                    put("startMinutesOfDay", slot.startMinutesOfDay)
                    put("durationMinutes", slot.durationMinutes)
                    put("lectureNumber", slot.lectureNumber)
                    put("roomLocation", slot.roomLocation)
                }
            )
        }
        root.put("timetableSlots", slotsArray)

        val mstArray = JSONArray()
        state.mstExams.forEach { exam ->
            mstArray.put(
                JSONObject().apply {
                    put("id", exam.id)
                    put("subjectId", exam.subjectId)
                    put("mstNumber", exam.mstNumber)
                    put("examEpochDay", exam.examEpochDay)
                    put("timeSlotLabel", exam.timeSlotLabel)
                }
            )
        }
        root.put("mstExams", mstArray)

        val logsArray = JSONArray()
        state.allLogs.forEach { log ->
            logsArray.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("subjectId", log.subjectId)
                    put("epochDay", log.epochDay)
                    put("status", log.status.name)
                    put("isLocked", log.isLocked)
                    put("isMstBenefit", log.isMstBenefit)
                    put("note", log.note)
                }
            )
        }
        root.put("attendanceLogs", logsArray)

        return root.toString(2)
    }

    fun restoreFromJson(
        rawJson: String,
        onComplete: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val result = runCatching {
                val root = JSONObject(rawJson)
                if (
                    !root.has("subjects") &&
                    !root.has("attendanceLogs") &&
                    !root.has("timetableSlots") &&
                    !root.has("mstExams")
                ) {
                    throw IllegalArgumentException("Invalid backup file: missing recognizable sections.")
                }

                if (root.has("semesterNumber")) {
                    setSemesterNumber(root.optInt("semesterNumber", semesterNumberFlow.value))
                } else {
                    val semesterStr = root.optString("semesterType", SemesterType.ODD.name)
                    runCatching { SemesterType.valueOf(semesterStr) }.getOrNull()?.let {
                        setSemesterType(it)
                    }
                }

                if (root.has("use12HourClock")) {
                    setUse12HourClock(root.optBoolean("use12HourClock", use12HourClockFlow.value))
                }

                val lunchStart = root.optInt("lunchStartMinutes", lunchStartMinutesFlow.value)
                val lunchEnd = root.optInt("lunchEndMinutes", lunchEndMinutesFlow.value)
                if (lunchEnd > lunchStart) {
                    lunchStartMinutesFlow.value = lunchStart
                    lunchEndMinutesFlow.value = lunchEnd
                }

                val subjectsArray = root.optJSONArray("subjects") ?: JSONArray()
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
                            targetPercentage = obj.optDouble("targetPercentage", 75.0),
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

                val slotsArray = root.optJSONArray("timetableSlots") ?: JSONArray()
                var restoredSlots = 0
                for (i in 0 until slotsArray.length()) {
                    val obj = slotsArray.getJSONObject(i)
                    val mappedSubjectId = subjectIdMap[obj.optLong("subjectId", -1L)] ?: continue
                    val dayOfWeek = obj.optInt("dayOfWeek", 1)
                    val lectureNumber = obj.optInt("lectureNumber", 1)
                    if (dayOfWeek !in 1..5 || lectureNumber !in 1..8) continue

                    repository.addTimetableSlot(
                        TimetableEntity(
                            subjectId = mappedSubjectId,
                            dayOfWeek = dayOfWeek,
                            startMinutesOfDay = obj.optInt("startMinutesOfDay", defaultMinutesForLecture(lectureNumber)),
                            durationMinutes = obj.optInt("durationMinutes", 55),
                            lectureNumber = lectureNumber,
                            roomLocation = obj.optString("roomLocation", "")
                        )
                    )
                    restoredSlots++
                }

                val mstArray = root.optJSONArray("mstExams") ?: JSONArray()
                var restoredMst = 0
                for (i in 0 until mstArray.length()) {
                    val obj = mstArray.getJSONObject(i)
                    val mappedSubjectId = subjectIdMap[obj.optLong("subjectId", -1L)] ?: continue
                    repository.addMstExam(
                        MstExamEntity(
                            subjectId = mappedSubjectId,
                            mstNumber = obj.optInt("mstNumber", 1).coerceIn(1, 2),
                            examEpochDay = obj.optLong("examEpochDay", LocalDate.now().toEpochDay()),
                            timeSlotLabel = obj.optString("timeSlotLabel", "")
                        )
                    )
                    restoredMst++
                }

                val logsArray = root.optJSONArray("attendanceLogs") ?: JSONArray()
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

                "Restored ${subjectIdMap.size} subject(s), $restoredSlots slot(s), $restoredMst MST(s), and $restoredLogs log(s)."
            }
            onComplete(result)
        }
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

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            repository.deleteSubjectCascade(subject)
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
            val safeMst2 = if (mst1 != null) mst2 else null
            repository.updateMarks(
                subjectId = subjectId,
                mst1 = mst1,
                mst2 = safeMst2,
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
        startMinutesOfDay: Int = defaultMinutesForLecture(lectureNumber),
        durationMinutes: Int = if (isLab) 110 else 55
    ): Boolean {
        if (hasSlotCollision(dayOfWeek, startMinutesOfDay, durationMinutes)) return false
        if (dayOfWeek !in 1..5 || lectureNumber !in 1..8) return false
        if (isLab && lectureNumber == 5) return false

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

    fun deleteTimetableSlot(slot: TimetableEntity) {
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
        if (dayOfWeek !in 1..5 || lectureNumber !in 1..8) return false
        val duration = if (existing.durationMinutes == 110) 110 else 55
        if (duration == 110 && lectureNumber == 5) return false

        val endMinutes = startMinutesOfDay + duration
        val lunchStart = lunchStartMinutesFlow.value
        val lunchEnd = lunchEndMinutesFlow.value
        if (startMinutesOfDay < lunchEnd && endMinutes > lunchStart) return false

        if (
            hasSlotCollision(
                dayOfWeek = dayOfWeek,
                startMinutesOfDay = startMinutesOfDay,
                durationMinutes = duration,
                ignoreSlotId = existing.id
            )
        ) return false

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

    class Factory(
        private val repository: AttendanceRepository,
        private val holidayDao: HolidayDao,
        private val preferences: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
                return AttendanceViewModel(repository, holidayDao, preferences) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    private fun hasSlotCollision(
        dayOfWeek: Int,
        startMinutesOfDay: Int,
        durationMinutes: Int,
        ignoreSlotId: Long? = null
    ): Boolean {
        val newStart = startMinutesOfDay
        val newEnd = startMinutesOfDay + durationMinutes

        return uiState.value.timetableSlots
            .asSequence()
            .filter { it.id != ignoreSlotId && it.dayOfWeek == dayOfWeek }
            .any { existing ->
                val existingStart = existing.startMinutesOfDay
                val existingEnd = existingStart + existing.durationMinutes
                newStart < existingEnd && newEnd > existingStart
            }
    }

    fun logRetroactiveAttendance(
        subjectId: Long,
        epochDay: Long,
        status: AttendanceStatus,
        note: String,
        isMstBenefit: Boolean = false
    ): Boolean {
        val todayEpochDay = LocalDate.now().toEpochDay()
        if (epochDay > todayEpochDay) return false

        val alreadyLogged = uiState.value.allLogs.any {
            it.subjectId == subjectId && it.epochDay == epochDay
        }
        if (alreadyLogged) return false

        val cleanNote = note.trim().ifBlank { "Retroactive entry" }
        viewModelScope.launch {
            repository.recordAttendance(
                subjectId = subjectId,
                epochDay = epochDay,
                status = status,
                isMstBenefit = isMstBenefit,
                note = cleanNote
            )
        }
        return true
    }
}
