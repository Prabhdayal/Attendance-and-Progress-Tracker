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
import com.prabh.attendance_and_progress_tracker.domain.MorningCheckInDecision
import com.prabh.attendance_and_progress_tracker.domain.MorningCheckInEvaluator
import com.prabh.attendance_and_progress_tracker.domain.SemesterType
import com.prabh.attendance_and_progress_tracker.ui.screens.DEFAULT_LUNCH_END_MINUTES
import com.prabh.attendance_and_progress_tracker.ui.screens.DEFAULT_LUNCH_START_MINUTES
import com.prabh.attendance_and_progress_tracker.ui.screens.defaultMinutesForLecture
import com.prabh.attendance_and_progress_tracker.ui.screens.formatLunchWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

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
    val overallPercentage: Double = 100.0,
    val isLoaded: Boolean = false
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

            val rawSummary = AttendanceCalculator.calculateAttendance(
                logs = subjectLogs,
                targetPercentage = subject.targetPercentage,
                semesterType = semesterType,
                applyMstBenefits = false
            )
            val exactAttended = rawSummary.attendedClasses
            val exactConducted = rawSummary.conductedClasses

            // No internal marks for lab subjects
            val internalTotal = if (subject.isLab) {
                0.0
            } else {
                AttendanceCalculator.calculateInternalMarks(subject)
            }

            val isTodayHoliday = holidays.any { it.epochDay == todayEpochDay }
            val todaySubjectSlots = if (isTodayHoliday) {
                emptyList()
            } else {
                slotsBySubject[subject.id]
                    .orEmpty()
                    .filter { it.dayOfWeek == todayDayOfWeek }
                    .sortedBy { it.startMinutesOfDay }
            }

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
            overallPercentage = overallPercent,
            isLoaded = true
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

    fun setHoliday(epochDay: Long, label: String) {
        viewModelScope.launch {
            holidayDao.upsert(
                HolidayEntity(
                    epochDay = epochDay,
                    label = label.ifBlank { "Holiday" },
                    isFromDeviceCalendar = false
                )
            )
        }
    }

    fun removeHoliday(epochDay: Long) {
        viewModelScope.launch {
            holidayDao.deleteByEpochDay(epochDay)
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

    private val lunchStartMinutesFlow = MutableStateFlow(preferences.getLunchStartMinutes())
    private val lunchEndMinutesFlow = MutableStateFlow(preferences.getLunchEndMinutes())

    val lunchWindow: StateFlow<Pair<Int, Int>> = combine(
        lunchStartMinutesFlow,
        lunchEndMinutesFlow
    ) { start, end -> start to end }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            preferences.getLunchStartMinutes() to preferences.getLunchEndMinutes()
        )

    val lunchWindowLabel: StateFlow<String> = combine(
        lunchWindow,
        use12HourClock
    ) { (start, end), use12H ->
        formatLunchWindow(start, end, use12H)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        formatLunchWindow(preferences.getLunchStartMinutes(), preferences.getLunchEndMinutes(), preferences.isUse12HourClock())
    )

    fun setLunchWindow(startMinutes: Int, endMinutes: Int) {
        if (endMinutes > startMinutes) {
            preferences.setLunchWindow(startMinutes, endMinutes)
            lunchStartMinutesFlow.value = preferences.getLunchStartMinutes()
            lunchEndMinutesFlow.value = preferences.getLunchEndMinutes()
        }
    }

    fun countSlotsOverlappingLunch(startMinutes: Int, endMinutes: Int): Int {
        return uiState.value.timetableSlots.count { slot ->
            val slotEnd = slot.startMinutesOfDay + slot.durationMinutes
            slot.startMinutesOfDay < endMinutes && slotEnd > startMinutes
        }
    }

    private val checkInEnabledFlow = MutableStateFlow(preferences.isCheckInEnabled())
    val checkInEnabled: StateFlow<Boolean> = checkInEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), preferences.isCheckInEnabled())

    private val checkInTimeMinutesFlow = MutableStateFlow(preferences.getCheckInTimeMinutes())
    val checkInTimeMinutes: StateFlow<Int> = checkInTimeMinutesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), preferences.getCheckInTimeMinutes())

    private val checkInTimeoutMinutesFlow = MutableStateFlow(preferences.getCheckInTimeoutMinutes())
    val checkInTimeoutMinutes: StateFlow<Int> = checkInTimeoutMinutesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), preferences.getCheckInTimeoutMinutes())

    private val _showCheckInDialog = MutableStateFlow(false)
    val showCheckInDialog: StateFlow<Boolean> = _showCheckInDialog.asStateFlow()

    private val _checkInWindowExpired = MutableStateFlow(false)
    val checkInWindowExpired: StateFlow<Boolean> = _checkInWindowExpired.asStateFlow()

    private var snoozedCheckInEpochDay: Long? = null

    fun setCheckInEnabled(enabled: Boolean) {
        preferences.setCheckInEnabled(enabled)
        checkInEnabledFlow.value = enabled
        if (!enabled) {
            _showCheckInDialog.value = false
            _checkInWindowExpired.value = false
        }
    }

    fun setCheckInTimeMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, 1439)
        preferences.setCheckInTimeMinutes(clamped)
        checkInTimeMinutesFlow.value = clamped
    }

    fun setCheckInTimeoutMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 180)
        preferences.setCheckInTimeoutMinutes(clamped)
        checkInTimeoutMinutesFlow.value = clamped
    }

    fun resetCheckInDefaults() {
        setCheckInEnabled(true)
        setCheckInTimeMinutes(AppPreferences.DEFAULT_CHECK_IN_TIME_MINUTES)
        setCheckInTimeoutMinutes(AppPreferences.DEFAULT_CHECK_IN_TIMEOUT_MINUTES)
    }

    fun evaluateMorningCheckIn(
        currentDate: LocalDate = LocalDate.now(),
        currentMinutesOfDay: Int = LocalTime.now().hour * 60 + LocalTime.now().minute
    ) {
        val state = uiState.value
        val todayEpochDay = currentDate.toEpochDay()
        val dayOfWeek = currentDate.dayOfWeek.value // 1 = Mon ... 5 = Fri
        val hasClassesToday = state.timetableSlots.any { it.dayOfWeek == dayOfWeek }
        val isHolidayToday = state.holidays.any { it.epochDay == todayEpochDay }
        val hasMstExamToday = state.mstExams.any { it.examEpochDay == todayEpochDay }

        val decision = MorningCheckInEvaluator.evaluate(
            isLoaded = state.isLoaded,
            isEnabled = preferences.isCheckInEnabled(),
            dayOfWeek = dayOfWeek,
            todayEpochDay = todayEpochDay,
            hasClassesToday = hasClassesToday,
            isHolidayToday = isHolidayToday,
            hasMstExamToday = hasMstExamToday,
            lastDismissedEpochDay = preferences.getLastCheckInDismissedEpochDay(),
            snoozedEpochDay = snoozedCheckInEpochDay,
            currentMinutesOfDay = currentMinutesOfDay,
            checkInTimeMinutes = preferences.getCheckInTimeMinutes(),
            timeoutMinutes = preferences.getCheckInTimeoutMinutes()
        )

        when (decision) {
            MorningCheckInDecision.HIDE -> {
                _showCheckInDialog.value = false
                _checkInWindowExpired.value = false
            }
            MorningCheckInDecision.SHOW_ACTIVE -> {
                _checkInWindowExpired.value = false
                _showCheckInDialog.value = true
            }
            MorningCheckInDecision.SHOW_EXPIRED -> {
                // Avoid silently locking every class absent on a late cold launch;
                // prompt the user clearly to confirm or mark absent instead.
                _checkInWindowExpired.value = true
                _showCheckInDialog.value = true
            }
        }
    }

    fun confirmAttendingToday(currentDate: LocalDate = LocalDate.now()) {
        val todayEpochDay = currentDate.toEpochDay()
        preferences.setLastCheckInDismissedEpochDay(todayEpochDay)
        snoozedCheckInEpochDay = null
        _showCheckInDialog.value = false
        _checkInWindowExpired.value = false
    }

    fun markAllAbsentToday(
        currentDate: LocalDate = LocalDate.now(),
        onNotification: ((String) -> Unit)? = null
    ) {
        val todayEpochDay = currentDate.toEpochDay()
        val dayOfWeek = currentDate.dayOfWeek.value
        val slots = uiState.value.timetableSlots.filter { it.dayOfWeek == dayOfWeek }
        performMorningCheckInAutoAbsent(todayEpochDay, slots, onNotification)
    }

    fun dismissCheckInDialog(currentDate: LocalDate = LocalDate.now()) {
        snoozedCheckInEpochDay = currentDate.toEpochDay()
        _showCheckInDialog.value = false
    }

    private fun performMorningCheckInAutoAbsent(
        todayEpochDay: Long,
        todaySlots: List<TimetableEntity>,
        onNotification: ((String) -> Unit)?
    ) {
        viewModelScope.launch {
            val subjectIds = todaySlots.map { it.subjectId }.distinct()
            var markedCount = 0

            for (subjectId in subjectIds) {
                val existingLog = uiState.value.allLogs.firstOrNull {
                    it.subjectId == subjectId && it.epochDay == todayEpochDay
                }
                if (existingLog == null) {
                    val recorded = repository.recordAttendance(
                        subjectId = subjectId,
                        epochDay = todayEpochDay,
                        status = AttendanceStatus.ABSENT,
                        isLocked = true,
                        note = "Marked absent (Morning check-in)"
                    )
                    if (recorded) markedCount++
                }
            }

            preferences.setLastCheckInDismissedEpochDay(todayEpochDay)
            snoozedCheckInEpochDay = null
            _showCheckInDialog.value = false
            _checkInWindowExpired.value = false

            val msg = if (markedCount > 0) {
                "Marked $markedCount scheduled class(es) absent today."
            } else {
                "Scheduled classes were already logged today."
            }
            onNotification?.invoke(msg)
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

    fun updateMstExam(exam: MstExamEntity) {
        viewModelScope.launch {
            repository.updateMstExam(
                exam.copy(
                    mstNumber = exam.mstNumber.coerceIn(1, 2),
                    timeSlotLabel = exam.timeSlotLabel.trim()
                )
            )
        }
    }

    fun deleteMstExam(exam: MstExamEntity) {
        viewModelScope.launch {
            repository.deleteMstExam(exam)
        }
    }

    fun buildBackupJson(): String {
        val state = uiState.value
        val root = JSONObject()
        root.put("version", 3)
        root.put("exportedAtEpochDay", LocalDate.now().toEpochDay())
        root.put("semesterNumber", state.semesterNumber)
        root.put("semesterType", state.semesterType.name)
        root.put("use12HourClock", use12HourClockFlow.value)
        root.put("lunchStartMinutes", lunchStartMinutesFlow.value)
        root.put("lunchEndMinutes", lunchEndMinutesFlow.value)
        root.put("checkInEnabled", checkInEnabledFlow.value)
        root.put("checkInTimeMinutes", checkInTimeMinutesFlow.value)
        root.put("checkInTimeoutMinutes", checkInTimeoutMinutesFlow.value)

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
                    put("colorHex", s.colorHex)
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

        val holidaysArray = JSONArray()
        state.holidays.forEach { holiday ->
            holidaysArray.put(
                JSONObject().apply {
                    put("epochDay", holiday.epochDay)
                    put("label", holiday.label)
                    put("isFromDeviceCalendar", holiday.isFromDeviceCalendar)
                }
            )
        }
        root.put("holidays", holidaysArray)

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
                    !root.has("mstExams") &&
                    !root.has("holidays")
                ) {
                    throw IllegalArgumentException("Invalid backup file: missing recognizable sections.")
                }

                val subjectsArray = root.optJSONArray("subjects") ?: JSONArray()
                val subjectsToRestore = mutableListOf<Pair<Long, SubjectEntity>>()
                for (i in 0 until subjectsArray.length()) {
                    val obj = subjectsArray.getJSONObject(i)
                    val oldId = obj.optLong("id", -1L)
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue

                    subjectsToRestore += oldId to SubjectEntity(
                        name = name,
                        code = obj.optString("code", ""),
                        roomLocation = obj.optString("roomLocation", ""),
                        targetPercentage = obj.optDouble("targetPercentage", 75.0),
                        isLab = obj.optBoolean("isLab", false),
                        colorHex = if (obj.has("colorHex") && !obj.isNull("colorHex")) {
                            obj.getLong("colorHex")
                        } else {
                            0xFF4F8EF7L
                        },
                        mst1Marks = if (obj.has("mst1Marks") && !obj.isNull("mst1Marks")) obj.getDouble("mst1Marks") else null,
                        mst2Marks = if (obj.has("mst2Marks") && !obj.isNull("mst2Marks")) obj.getDouble("mst2Marks") else null,
                        quiz1Marks = if (obj.has("quiz1Marks") && !obj.isNull("quiz1Marks")) obj.getDouble("quiz1Marks") else null,
                        quiz2Marks = if (obj.has("quiz2Marks") && !obj.isNull("quiz2Marks")) obj.getDouble("quiz2Marks") else null,
                        assignmentMarks = if (obj.has("assignmentMarks") && !obj.isNull("assignmentMarks")) obj.getDouble("assignmentMarks") else null
                    )
                }

                data class RawSlot(val oldSubjectId: Long, val slot: TimetableEntity)
                val slotsArray = root.optJSONArray("timetableSlots") ?: JSONArray()
                val slotsToRestore = buildList {
                    for (i in 0 until slotsArray.length()) {
                        val obj = slotsArray.getJSONObject(i)
                        val oldSubjectId = obj.optLong("subjectId", -1L)
                        val dayOfWeek = obj.optInt("dayOfWeek", 1)
                        val lectureNumber = obj.optInt("lectureNumber", 1)
                        if (dayOfWeek !in 1..5 || lectureNumber !in 1..8) continue
                        add(
                            RawSlot(
                                oldSubjectId = oldSubjectId,
                                slot = TimetableEntity(
                                    subjectId = 0L,
                                    dayOfWeek = dayOfWeek,
                                    startMinutesOfDay = obj.optInt("startMinutesOfDay", defaultMinutesForLecture(lectureNumber)),
                                    durationMinutes = obj.optInt("durationMinutes", 55),
                                    lectureNumber = lectureNumber,
                                    roomLocation = obj.optString("roomLocation", "")
                                )
                            )
                        )
                    }
                }

                data class RawMst(val oldSubjectId: Long, val exam: MstExamEntity)
                val mstArray = root.optJSONArray("mstExams") ?: JSONArray()
                val mstToRestore = buildList {
                    for (i in 0 until mstArray.length()) {
                        val obj = mstArray.getJSONObject(i)
                        val oldSubjectId = obj.optLong("subjectId", -1L)
                        add(
                            RawMst(
                                oldSubjectId = oldSubjectId,
                                exam = MstExamEntity(
                                    subjectId = 0L,
                                    mstNumber = obj.optInt("mstNumber", 1).coerceIn(1, 2),
                                    examEpochDay = obj.optLong("examEpochDay", LocalDate.now().toEpochDay()),
                                    timeSlotLabel = obj.optString("timeSlotLabel", "")
                                )
                            )
                        )
                    }
                }

                data class RawLog(val oldSubjectId: Long, val log: AttendanceLogEntity)
                val logsArray = root.optJSONArray("attendanceLogs") ?: JSONArray()
                val logsToRestore = buildList {
                    for (i in 0 until logsArray.length()) {
                        val obj = logsArray.getJSONObject(i)
                        val oldSubjectId = obj.optLong("subjectId", -1L)
                        val status = runCatching {
                            AttendanceStatus.valueOf(obj.optString("status", AttendanceStatus.PRESENT.name))
                        }.getOrDefault(AttendanceStatus.PRESENT)
                        add(
                            RawLog(
                                oldSubjectId = oldSubjectId,
                                log = AttendanceLogEntity(
                                    subjectId = 0L,
                                    epochDay = obj.optLong("epochDay", LocalDate.now().toEpochDay()),
                                    status = status,
                                    isLocked = obj.optBoolean("isLocked", true),
                                    isMstBenefit = obj.optBoolean("isMstBenefit", false),
                                    note = obj.optString("note", "")
                                )
                            )
                        )
                    }
                }

                val holidaysArray = root.optJSONArray("holidays")
                val holidaysToRestore: List<HolidayEntity>? = if (holidaysArray != null) {
                    buildList {
                        for (i in 0 until holidaysArray.length()) {
                            val obj = holidaysArray.getJSONObject(i)
                            if (!obj.has("epochDay") || obj.isNull("epochDay")) continue
                            add(
                                HolidayEntity(
                                    epochDay = obj.getLong("epochDay"),
                                    label = obj.optString("label", "Holiday").ifBlank { "Holiday" },
                                    isFromDeviceCalendar = obj.optBoolean("isFromDeviceCalendar", false)
                                )
                            )
                        }
                    }
                } else {
                    null
                }

                // Clear & re-insert inside a single DB transaction before mutating preferences/flows
                val counts = repository.replaceAllFromBackup(
                    subjects = subjectsToRestore,
                    slots = slotsToRestore.map { it.oldSubjectId to it.slot },
                    mstExams = mstToRestore.map { it.oldSubjectId to it.exam },
                    logs = logsToRestore.map { it.oldSubjectId to it.log },
                    holidays = holidaysToRestore
                )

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
                    setLunchWindow(lunchStart, lunchEnd)
                }

                if (root.has("checkInEnabled")) {
                    setCheckInEnabled(root.optBoolean("checkInEnabled", checkInEnabledFlow.value))
                }
                if (root.has("checkInTimeMinutes")) {
                    setCheckInTimeMinutes(root.optInt("checkInTimeMinutes", checkInTimeMinutesFlow.value))
                }
                if (root.has("checkInTimeoutMinutes")) {
                    setCheckInTimeoutMinutes(root.optInt("checkInTimeoutMinutes", checkInTimeoutMinutesFlow.value))
                }
                snoozedCheckInEpochDay = null

                "Restored ${counts.subjects} subject(s), ${counts.slots} slot(s), ${counts.mstExams} MST(s), ${counts.logs} log(s), and ${counts.holidays} holiday(s)."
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
        val todayEpochDay = LocalDate.now().toEpochDay()
        val alreadyLogged = uiState.value.allLogs.any {
            it.subjectId == subjectId && it.epochDay == todayEpochDay
        }
        if (alreadyLogged) return

        viewModelScope.launch {
            repository.recordAttendance(
                subjectId = subjectId,
                epochDay = todayEpochDay,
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
        startMinutesOfDay: Int = defaultMinutesForLecture(lectureNumber, lunchEndMinutesFlow.value),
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

    companion object {
        const val DEFAULT_LUNCH_START = DEFAULT_LUNCH_START_MINUTES
        const val DEFAULT_LUNCH_END = DEFAULT_LUNCH_END_MINUTES
    }
}
