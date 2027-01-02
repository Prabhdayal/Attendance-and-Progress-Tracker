package com.prabh.attendance_and_progress_tracker.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.data.local.AssignmentEntity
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
import com.prabh.attendance_and_progress_tracker.ui.theme.SubjectColorPalette
import com.prabh.attendance_and_progress_tracker.ui.theme.nextDistinctSubjectColorHex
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
    val rawSummary: AttendanceSummary,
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
    val allAssignments: List<AssignmentEntity> = emptyList(),
    val semesterNumber: Int = 5,
    val semesterType: SemesterType = SemesterType.ODD,
    val overallPercentage: Double = 100.0,
    val overallSummary: AttendanceSummary = AttendanceSummary(0, 0, 100.0, 0, 0),
    val currentDate: LocalDate = LocalDate.now(),
    val isLoaded: Boolean = false
)

class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val holidayDao: HolidayDao,
    private val preferences: AppPreferences,
    private val onScheduleChanged: (() -> Unit)? = null
) : ViewModel() {

    private val semesterNumberFlow = MutableStateFlow(preferences.getSemesterNumber())
    private val semesterTypeFlow = MutableStateFlow(
        if (semesterNumberFlow.value % 2 == 0) SemesterType.EVEN else SemesterType.ODD
    )

    private val use12HourClockFlow = MutableStateFlow(true) // Spec #26: always 12-hour AM/PM clock
    private val currentDateFlow = MutableStateFlow(LocalDate.now())
    private val themeModeFlow = MutableStateFlow(preferences.getThemeMode())

    val use12HourClock: StateFlow<Boolean> = use12HourClockFlow.asStateFlow()

    val themeMode: StateFlow<String> = themeModeFlow.asStateFlow()

    fun setThemeMode(mode: String) {
        preferences.setThemeMode(mode)
        themeModeFlow.value = preferences.getThemeMode()
    }

    fun refreshCurrentDate() {
        val now = LocalDate.now()
        if (currentDateFlow.value != now) {
            currentDateFlow.value = now
        }
    }

    fun setUse12HourClock(@Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        preferences.setUse12HourClock(true)
        use12HourClockFlow.value = true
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
            repository.observeAllAssignments(),
            semesterNumberFlow,
            semesterTypeFlow,
            currentDateFlow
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
        @Suppress("UNCHECKED_CAST")
        val assignments = values[5] as List<AssignmentEntity>
        val semesterNumber = values[6] as Int
        val semesterType = values[7] as SemesterType
        val today = values[8] as LocalDate
        val todayEpochDay = today.toEpochDay()
        val todayDayOfWeek = today.dayOfWeek.value // 1 = Mon .. 7 = Sun

        val logsBySubject = logs.groupBy { it.subjectId }
        val slotsBySubject = slots.groupBy { it.subjectId }

        val items = subjects.map { subject ->
            val subjectLogs = logsBySubject[subject.id].orEmpty()
            val classWeight = if (subject.isLab) 2 else 1
            val tuteBonus = if (subject.hasTutes) subject.tuteBonusLectures() else 0
            val summary = AttendanceCalculator.calculateAttendance(
                logs = subjectLogs,
                targetPercentage = subject.targetPercentage,
                semesterType = semesterType,
                applyMstBenefits = true,
                classWeight = classWeight,
                extraBonusLectures = tuteBonus
            )

            val rawSummary = AttendanceCalculator.calculateAttendance(
                logs = subjectLogs,
                targetPercentage = subject.targetPercentage,
                semesterType = semesterType,
                applyMstBenefits = false,
                classWeight = classWeight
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
                rawSummary = rawSummary,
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
        val overallTarget = if (items.isEmpty()) 75.0 else items.minOf { it.subject.targetPercentage }
        val overallSummary = AttendanceCalculator.summarizeCounts(
            attended = totalAttended,
            conducted = totalConducted,
            targetPercentage = overallTarget
        )

        AttendanceUiState(
            subjects = items,
            allLogs = logs,
            timetableSlots = slots,
            mstExams = exams,
            holidays = holidays,
            allAssignments = assignments,
            semesterNumber = semesterNumber,
            semesterType = semesterType,
            overallPercentage = overallSummary.percentage,
            overallSummary = overallSummary,
            currentDate = today,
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
            onScheduleChanged?.invoke()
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
            onScheduleChanged?.invoke()
        }
    }

    fun removeHoliday(epochDay: Long) {
        viewModelScope.launch {
            holidayDao.deleteByEpochDay(epochDay)
            onScheduleChanged?.invoke()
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
        onScheduleChanged?.invoke()
    }

    fun setCheckInTimeMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, 1439)
        preferences.setCheckInTimeMinutes(clamped)
        checkInTimeMinutesFlow.value = clamped
        onScheduleChanged?.invoke()
    }

    fun setCheckInTimeoutMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 180)
        preferences.setCheckInTimeoutMinutes(clamped)
        checkInTimeoutMinutesFlow.value = clamped
        onScheduleChanged?.invoke()
    }

    // --- Reminder Engine Settings ---
    private val classRemindersEnabledFlow = MutableStateFlow(preferences.isClassRemindersEnabled())
    val classRemindersEnabled: StateFlow<Boolean> = classRemindersEnabledFlow.asStateFlow()

    private val mstRemindersEnabledFlow = MutableStateFlow(preferences.isMstRemindersEnabled())
    val mstRemindersEnabled: StateFlow<Boolean> = mstRemindersEnabledFlow.asStateFlow()

    private val mstReminderTimeMinutesFlow = MutableStateFlow(preferences.getMstReminderTimeMinutes())
    val mstReminderTimeMinutes: StateFlow<Int> = mstReminderTimeMinutesFlow.asStateFlow()

    private val labRemindersEnabledFlow = MutableStateFlow(preferences.isLabRemindersEnabled())
    val labRemindersEnabled: StateFlow<Boolean> = labRemindersEnabledFlow.asStateFlow()

    private val labReminderTimeMinutesFlow = MutableStateFlow(preferences.getLabReminderTimeMinutes())
    val labReminderTimeMinutes: StateFlow<Int> = labReminderTimeMinutesFlow.asStateFlow()

    private val assignmentRemindersEnabledFlow = MutableStateFlow(preferences.isAssignmentRemindersEnabled())
    val assignmentRemindersEnabled: StateFlow<Boolean> = assignmentRemindersEnabledFlow.asStateFlow()

    private val assignmentReminderTimeMinutesFlow = MutableStateFlow(preferences.getAssignmentReminderTimeMinutes())
    val assignmentReminderTimeMinutes: StateFlow<Int> = assignmentReminderTimeMinutesFlow.asStateFlow()

    private val assignmentLeadDaysFirstFlow = MutableStateFlow(preferences.getAssignmentLeadDaysFirst())
    val assignmentLeadDaysFirst: StateFlow<Int> = assignmentLeadDaysFirstFlow.asStateFlow()

    private val assignmentLeadDaysSecondFlow = MutableStateFlow(preferences.getAssignmentLeadDaysSecond())
    val assignmentLeadDaysSecond: StateFlow<Int> = assignmentLeadDaysSecondFlow.asStateFlow()

    private val mstMaxMarksFlow = MutableStateFlow(preferences.getMstMaxMarks())
    val mstMaxMarks: StateFlow<Double> = mstMaxMarksFlow.asStateFlow()

    private val quizMaxMarksFlow = MutableStateFlow(preferences.getQuizMaxMarks())
    val quizMaxMarks: StateFlow<Double> = quizMaxMarksFlow.asStateFlow()

    private val assignmentMaxMarksFlow = MutableStateFlow(preferences.getAssignmentMaxMarks())
    val assignmentMaxMarks: StateFlow<Double> = assignmentMaxMarksFlow.asStateFlow()

    private val lectureDurationMinutesFlow = MutableStateFlow(preferences.getLectureDurationMinutes())
    val lectureDurationMinutes: StateFlow<Int> = lectureDurationMinutesFlow.asStateFlow()

    private val mstDurationMinutesFlow = MutableStateFlow(preferences.getMstDurationMinutes())
    val mstDurationMinutes: StateFlow<Int> = mstDurationMinutesFlow.asStateFlow()

    private val mstSlotStartsFlow = MutableStateFlow(preferences.getMstSlotStarts())
    val mstSlotStarts: StateFlow<List<Int>> = mstSlotStartsFlow.asStateFlow()

    private val tutesPerWeekFlow = MutableStateFlow(preferences.getTutesPerWeek())
    val tutesPerWeek: StateFlow<Int> = tutesPerWeekFlow.asStateFlow()

    fun setQuizMaxMarks(maxMarks: Double) {
        preferences.setQuizMaxMarks(maxMarks)
        quizMaxMarksFlow.value = preferences.getQuizMaxMarks()
    }

    fun setAssignmentMaxMarks(maxMarks: Double) {
        preferences.setAssignmentMaxMarks(maxMarks)
        assignmentMaxMarksFlow.value = preferences.getAssignmentMaxMarks()
    }

    fun setLectureDurationMinutes(minutes: Int) {
        preferences.setLectureDurationMinutes(minutes)
        val updatedDuration = preferences.getLectureDurationMinutes()
        lectureDurationMinutesFlow.value = updatedDuration
        // Keep existing timetable slot timings aligned with the global lecture duration
        val lunchEnd = lunchEndMinutesFlow.value
        val existingSlots = uiState.value.timetableSlots
        if (existingSlots.isNotEmpty()) {
            viewModelScope.launch {
                existingSlots.forEach { slot ->
                    val newDuration = if (slot.durationMinutes >= 100 || uiState.value.subjects.any { it.subject.id == slot.subjectId && it.subject.isLab }) {
                        updatedDuration * 2
                    } else {
                        updatedDuration
                    }
                    val newStart = defaultMinutesForLecture(slot.lectureNumber, lunchEnd, updatedDuration)
                    repository.updateTimetableSlot(
                        slot.copy(startMinutesOfDay = newStart, durationMinutes = newDuration)
                    )
                }
                onScheduleChanged?.invoke()
            }
        } else {
            onScheduleChanged?.invoke()
        }
    }

    fun setMstDurationMinutes(minutes: Int) {
        preferences.setMstDurationMinutes(minutes)
        mstDurationMinutesFlow.value = preferences.getMstDurationMinutes()
    }

    fun setMstSlotStart(slotIndex: Int, startMinutes: Int) {
        val current = mstSlotStartsFlow.value.toMutableList()
        while (current.size < 3) current.add(AppPreferences.DEFAULT_MST_SLOT_STARTS[current.size])
        if (slotIndex in 0..2) {
            current[slotIndex] = startMinutes.coerceIn(0, 1439)
            preferences.setMstSlotStarts(current)
            mstSlotStartsFlow.value = preferences.getMstSlotStarts()
        }
    }

    fun setTutesPerWeek(count: Int) {
        preferences.setTutesPerWeek(count)
        tutesPerWeekFlow.value = preferences.getTutesPerWeek()
    }

    fun recordTute(subjectId: Long, attended: Boolean) {
        val subject = uiState.value.subjects.firstOrNull { it.subject.id == subjectId }?.subject ?: return
        val newAttended = subject.tutesAttended + if (attended) 1 else 0
        val newConducted = subject.tutesConducted + 1
        viewModelScope.launch {
            repository.updateSubjectTutes(subjectId, newAttended, newConducted)
        }
    }

    fun undoLastTute(subjectId: Long, wasAttended: Boolean) {
        val subject = uiState.value.subjects.firstOrNull { it.subject.id == subjectId }?.subject ?: return
        val newConducted = (subject.tutesConducted - 1).coerceAtLeast(0)
        val newAttended = (subject.tutesAttended - if (wasAttended) 1 else 0).coerceIn(0, newConducted)
        viewModelScope.launch {
            repository.updateSubjectTutes(subjectId, newAttended, newConducted)
        }
    }

    fun setClassRemindersEnabled(enabled: Boolean) {
        preferences.setClassRemindersEnabled(enabled)
        classRemindersEnabledFlow.value = enabled
        onScheduleChanged?.invoke()
    }

    fun setMstRemindersEnabled(enabled: Boolean) {
        preferences.setMstRemindersEnabled(enabled)
        mstRemindersEnabledFlow.value = enabled
        onScheduleChanged?.invoke()
    }

    fun setMstReminderTimeMinutes(minutes: Int) {
        preferences.setMstReminderTimeMinutes(minutes)
        mstReminderTimeMinutesFlow.value = preferences.getMstReminderTimeMinutes()
        onScheduleChanged?.invoke()
    }

    fun setLabRemindersEnabled(enabled: Boolean) {
        preferences.setLabRemindersEnabled(enabled)
        labRemindersEnabledFlow.value = enabled
        onScheduleChanged?.invoke()
    }

    fun setLabReminderTimeMinutes(minutes: Int) {
        preferences.setLabReminderTimeMinutes(minutes)
        labReminderTimeMinutesFlow.value = preferences.getLabReminderTimeMinutes()
        onScheduleChanged?.invoke()
    }

    fun setAssignmentRemindersEnabled(enabled: Boolean) {
        preferences.setAssignmentRemindersEnabled(enabled)
        assignmentRemindersEnabledFlow.value = enabled
        onScheduleChanged?.invoke()
    }

    fun setAssignmentReminderTimeMinutes(minutes: Int) {
        preferences.setAssignmentReminderTimeMinutes(minutes)
        assignmentReminderTimeMinutesFlow.value = preferences.getAssignmentReminderTimeMinutes()
        onScheduleChanged?.invoke()
    }

    fun setAssignmentLeadDays(firstDays: Int, secondDays: Int) {
        preferences.setAssignmentLeadDaysFirst(firstDays)
        preferences.setAssignmentLeadDaysSecond(secondDays)
        assignmentLeadDaysFirstFlow.value = preferences.getAssignmentLeadDaysFirst()
        assignmentLeadDaysSecondFlow.value = preferences.getAssignmentLeadDaysSecond()
        onScheduleChanged?.invoke()
    }

    fun setMstMaxMarks(maxMarks: Double) {
        preferences.setMstMaxMarks(maxMarks)
        mstMaxMarksFlow.value = preferences.getMstMaxMarks()
    }

    fun upsertAssignment(
        subjectId: Long,
        assignmentNumber: Int,
        title: String,
        dueEpochDay: Long?,
        isSubmitted: Boolean,
        marks: Double?
    ) {
        val number = assignmentNumber.coerceIn(1, 4)
        viewModelScope.launch {
            val existing = uiState.value.allAssignments.firstOrNull {
                it.subjectId == subjectId && it.assignmentNumber == number
            }
            repository.upsertAssignment(
                AssignmentEntity(
                    id = existing?.id ?: 0L,
                    subjectId = subjectId,
                    assignmentNumber = number,
                    title = title.trim(),
                    dueEpochDay = dueEpochDay,
                    isSubmitted = isSubmitted,
                    marks = marks
                )
            )
            onScheduleChanged?.invoke()
        }
    }

    fun assignUniqueColorsToSubjects() {
        viewModelScope.launch {
            val sorted = uiState.value.subjects.map { it.subject }.sortedBy { it.id }
            sorted.forEachIndexed { index, subject ->
                val targetColor = SubjectColorPalette[index % SubjectColorPalette.size]
                if (subject.colorHex != targetColor) {
                    repository.updateSubjectDetails(
                        subjectId = subject.id,
                        name = subject.name,
                        code = subject.code,
                        roomLocation = subject.roomLocation,
                        colorHex = targetColor,
                        targetPercentage = subject.targetPercentage,
                        isLab = subject.isLab
                    )
                }
            }
        }
    }

    private var checkedInitialDuplicateColors = false
    fun autoFixDuplicateDefaultColorsIfNeeded() {
        if (checkedInitialDuplicateColors || !uiState.value.isLoaded) return
        val subjects = uiState.value.subjects.map { it.subject }
        if (subjects.size <= 1) {
            checkedInitialDuplicateColors = true
            return
        }
        val defaultBlue = 0xFF4F8EF7L
        val allSameDefault = subjects.all { it.colorHex == defaultBlue }
        checkedInitialDuplicateColors = true
        if (allSameDefault) {
            assignUniqueColorsToSubjects()
        }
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

    // MST exams can occur during lunch time, so no lunch check is applied.
    // Returns false if an MST with the same (subjectId, mstNumber) already exists.
    fun addMstExam(
        subjectId: Long,
        mstNumber: Int,
        examEpochDay: Long,
        timeSlotLabel: String
    ): Boolean {
        val clampedMst = mstNumber.coerceIn(1, 2)
        val duplicate = uiState.value.mstExams.any {
            it.subjectId == subjectId && it.mstNumber == clampedMst
        }
        if (duplicate) return false

        viewModelScope.launch {
            repository.addMstExam(
                MstExamEntity(
                    subjectId = subjectId,
                    mstNumber = clampedMst,
                    examEpochDay = examEpochDay,
                    timeSlotLabel = timeSlotLabel.trim()
                )
            )
            onScheduleChanged?.invoke()
        }
        return true
    }

    fun updateMstExam(exam: MstExamEntity): Boolean {
        val clampedMst = exam.mstNumber.coerceIn(1, 2)
        val duplicate = uiState.value.mstExams.any {
            it.id != exam.id && it.subjectId == exam.subjectId && it.mstNumber == clampedMst
        }
        if (duplicate) return false

        viewModelScope.launch {
            repository.updateMstExam(
                exam.copy(
                    mstNumber = clampedMst,
                    timeSlotLabel = exam.timeSlotLabel.trim()
                )
            )
            onScheduleChanged?.invoke()
        }
        return true
    }

    fun deleteMstExam(exam: MstExamEntity) {
        viewModelScope.launch {
            repository.deleteMstExam(exam)
            onScheduleChanged?.invoke()
        }
    }

    fun buildBackupJson(): String {
        val state = uiState.value
        val root = JSONObject()
        root.put("version", 5)
        root.put("exportedAtEpochDay", LocalDate.now().toEpochDay())
        root.put("semesterNumber", state.semesterNumber)
        root.put("semesterType", state.semesterType.name)
        root.put("use12HourClock", true)
        root.put("lectureDurationMinutes", lectureDurationMinutesFlow.value)
        root.put("mstDurationMinutes", mstDurationMinutesFlow.value)
        root.put("mstSlotStarts", JSONArray(mstSlotStartsFlow.value))
        root.put("lunchStartMinutes", lunchStartMinutesFlow.value)
        root.put("lunchEndMinutes", lunchEndMinutesFlow.value)
        root.put("checkInEnabled", checkInEnabledFlow.value)
        root.put("checkInTimeMinutes", checkInTimeMinutesFlow.value)
        root.put("checkInTimeoutMinutes", checkInTimeoutMinutesFlow.value)
        root.put("classRemindersEnabled", classRemindersEnabledFlow.value)
        root.put("mstRemindersEnabled", mstRemindersEnabledFlow.value)
        root.put("mstReminderTimeMinutes", mstReminderTimeMinutesFlow.value)
        root.put("labRemindersEnabled", labRemindersEnabledFlow.value)
        root.put("labReminderTimeMinutes", labReminderTimeMinutesFlow.value)
        root.put("assignmentRemindersEnabled", assignmentRemindersEnabledFlow.value)
        root.put("assignmentReminderTimeMinutes", assignmentReminderTimeMinutesFlow.value)
        root.put("assignmentLeadDaysFirst", assignmentLeadDaysFirstFlow.value)
        root.put("assignmentLeadDaysSecond", assignmentLeadDaysSecondFlow.value)
        root.put("mstMaxMarks", mstMaxMarksFlow.value)
        root.put("quizMaxMarks", quizMaxMarksFlow.value)
        root.put("assignmentMaxMarks", assignmentMaxMarksFlow.value)
        root.put("tutesPerWeek", tutesPerWeekFlow.value)
        root.put("themeMode", themeModeFlow.value)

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
                    put("credits", s.credits)
                    put("hasTutes", s.hasTutes)
                    put("tutesAttended", s.tutesAttended)
                    put("tutesConducted", s.tutesConducted)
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

        val assignmentsArray = JSONArray()
        state.allAssignments.forEach { assignment ->
            assignmentsArray.put(
                JSONObject().apply {
                    put("subjectId", assignment.subjectId)
                    put("assignmentNumber", assignment.assignmentNumber)
                    put("title", assignment.title)
                    put("dueEpochDay", assignment.dueEpochDay)
                    put("isSubmitted", assignment.isSubmitted)
                    put("marks", assignment.marks)
                }
            )
        }
        root.put("assignments", assignmentsArray)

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
                        credits = obj.optInt("credits", 3).coerceIn(1, 10),
                        hasTutes = obj.optBoolean("hasTutes", false),
                        tutesAttended = obj.optInt("tutesAttended", 0).coerceAtLeast(0),
                        tutesConducted = obj.optInt("tutesConducted", 0).coerceAtLeast(0),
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
                val assignmentsArray = root.optJSONArray("assignments")
                val assignmentsToRestore: List<Pair<Long, AssignmentEntity>>? = if (assignmentsArray != null) {
                    buildList {
                        for (i in 0 until assignmentsArray.length()) {
                            val obj = assignmentsArray.getJSONObject(i)
                            val oldSubjectId = obj.optLong("subjectId", -1L)
                            add(
                                oldSubjectId to AssignmentEntity(
                                    subjectId = 0L,
                                    assignmentNumber = obj.optInt("assignmentNumber", 1).coerceIn(1, 4),
                                    title = obj.optString("title", ""),
                                    dueEpochDay = if (obj.has("dueEpochDay") && !obj.isNull("dueEpochDay")) obj.getLong("dueEpochDay") else null,
                                    isSubmitted = obj.optBoolean("isSubmitted", false),
                                    marks = if (obj.has("marks") && !obj.isNull("marks")) obj.getDouble("marks") else null
                                )
                            )
                        }
                    }
                } else {
                    null
                }

                val counts = repository.replaceAllFromBackup(
                    subjects = subjectsToRestore,
                    slots = slotsToRestore.map { it.oldSubjectId to it.slot },
                    mstExams = mstToRestore.map { it.oldSubjectId to it.exam },
                    logs = logsToRestore.map { it.oldSubjectId to it.log },
                    holidays = holidaysToRestore,
                    assignments = assignmentsToRestore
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
                if (root.has("classRemindersEnabled")) {
                    setClassRemindersEnabled(root.optBoolean("classRemindersEnabled", classRemindersEnabledFlow.value))
                }
                if (root.has("mstRemindersEnabled")) {
                    setMstRemindersEnabled(root.optBoolean("mstRemindersEnabled", mstRemindersEnabledFlow.value))
                }
                if (root.has("mstReminderTimeMinutes")) {
                    setMstReminderTimeMinutes(root.optInt("mstReminderTimeMinutes", mstReminderTimeMinutesFlow.value))
                }
                if (root.has("labRemindersEnabled")) {
                    setLabRemindersEnabled(root.optBoolean("labRemindersEnabled", labRemindersEnabledFlow.value))
                }
                if (root.has("labReminderTimeMinutes")) {
                    setLabReminderTimeMinutes(root.optInt("labReminderTimeMinutes", labReminderTimeMinutesFlow.value))
                }
                if (root.has("assignmentRemindersEnabled")) {
                    setAssignmentRemindersEnabled(root.optBoolean("assignmentRemindersEnabled", assignmentRemindersEnabledFlow.value))
                }
                if (root.has("assignmentReminderTimeMinutes")) {
                    setAssignmentReminderTimeMinutes(root.optInt("assignmentReminderTimeMinutes", assignmentReminderTimeMinutesFlow.value))
                }
                if (root.has("assignmentLeadDaysFirst") || root.has("assignmentLeadDaysSecond")) {
                    setAssignmentLeadDays(
                        root.optInt("assignmentLeadDaysFirst", assignmentLeadDaysFirstFlow.value),
                        root.optInt("assignmentLeadDaysSecond", assignmentLeadDaysSecondFlow.value)
                    )
                }
                if (root.has("mstMaxMarks")) {
                    setMstMaxMarks(root.optDouble("mstMaxMarks", mstMaxMarksFlow.value))
                }
                if (root.has("quizMaxMarks")) {
                    setQuizMaxMarks(root.optDouble("quizMaxMarks", quizMaxMarksFlow.value))
                }
                if (root.has("assignmentMaxMarks")) {
                    setAssignmentMaxMarks(root.optDouble("assignmentMaxMarks", assignmentMaxMarksFlow.value))
                }
                if (root.has("lectureDurationMinutes")) {
                    val dur = root.optInt("lectureDurationMinutes", lectureDurationMinutesFlow.value)
                    preferences.setLectureDurationMinutes(dur)
                    lectureDurationMinutesFlow.value = preferences.getLectureDurationMinutes()
                }
                if (root.has("mstDurationMinutes")) {
                    setMstDurationMinutes(root.optInt("mstDurationMinutes", mstDurationMinutesFlow.value))
                }
                if (root.has("mstSlotStarts")) {
                    val arr = root.optJSONArray("mstSlotStarts")
                    if (arr != null && arr.length() >= 3) {
                        val parsed = (0..2).map { arr.optInt(it, AppPreferences.DEFAULT_MST_SLOT_STARTS[it]) }
                        preferences.setMstSlotStarts(parsed)
                        mstSlotStartsFlow.value = preferences.getMstSlotStarts()
                    }
                }
                if (root.has("tutesPerWeek")) {
                    setTutesPerWeek(root.optInt("tutesPerWeek", tutesPerWeekFlow.value))
                }
                if (root.has("themeMode")) {
                    setThemeMode(root.optString("themeMode", themeModeFlow.value))
                }
                snoozedCheckInEpochDay = null
                onScheduleChanged?.invoke()

                "Restored ${counts.subjects} subject(s), ${counts.slots} slot(s), ${counts.mstExams} MST(s), ${counts.logs} log(s), ${counts.holidays} holiday(s), and ${counts.assignments} assignment(s)."
            }
            onComplete(result)
        }
    }

    fun addSubject(
        name: String,
        code: String,
        roomLocation: String = "",
        isLab: Boolean,
        credits: Int = 3,
        hasTutes: Boolean = false,
        colorHex: Long? = null
    ) {
        val trimmedName = name.trim()
        val trimmedCode = code.trim()
        if (trimmedName.isEmpty() || trimmedCode.isEmpty()) return

        val usedColors = uiState.value.subjects.map { it.subject.colorHex }
        val resolvedColor = colorHex ?: nextDistinctSubjectColorHex(usedColors)

        viewModelScope.launch {
            repository.addSubject(
                SubjectEntity(
                    name = trimmedName,
                    code = trimmedCode,
                    roomLocation = roomLocation.trim(),
                    targetPercentage = 75.0,
                    isLab = isLab,
                    credits = credits.coerceIn(1, 10),
                    hasTutes = hasTutes,
                    colorHex = resolvedColor
                )
            )
            onScheduleChanged?.invoke()
        }
    }

    fun updateSubjectDetails(
        subjectId: Long,
        name: String,
        code: String,
        roomLocation: String,
        colorHex: Long,
        targetPercentage: Double,
        isLab: Boolean,
        credits: Int = 3,
        hasTutes: Boolean = false
    ) {
        val trimmedName = name.trim()
        val trimmedCode = code.trim()
        if (trimmedName.isEmpty() || trimmedCode.isEmpty()) return

        viewModelScope.launch {
            repository.updateSubjectDetails(
                subjectId = subjectId,
                name = trimmedName,
                code = trimmedCode,
                roomLocation = roomLocation.trim(),
                colorHex = colorHex,
                targetPercentage = targetPercentage.coerceIn(1.0, 100.0),
                isLab = isLab,
                credits = credits.coerceIn(1, 10),
                hasTutes = hasTutes
            )
            onScheduleChanged?.invoke()
        }
    }

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            repository.deleteSubjectCascade(subject)
            onScheduleChanged?.invoke()
        }
    }

    fun markAttendanceForToday(
        subjectId: Long,
        status: AttendanceStatus,
        note: String = "",
        epochDay: Long = currentDateFlow.value.toEpochDay()
    ): Boolean {
        val alreadyLogged = uiState.value.allLogs.any {
            it.subjectId == subjectId && it.epochDay == epochDay
        }
        if (alreadyLogged) return false

        viewModelScope.launch {
            repository.recordAttendance(
                subjectId = subjectId,
                epochDay = epochDay,
                status = status,
                note = note
            )
        }
        return true
    }

    /**
     * Strictly for the short post-mark snackbar Undo window before the user moves on.
     */
    fun undoRecentAttendance(subjectId: Long, epochDay: Long) {
        viewModelScope.launch {
            repository.deleteAttendanceLog(subjectId, epochDay)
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
            val safeQuiz2 = if (quiz1 != null) quiz2 else null // Spec #24: lock Quiz 2 until Quiz 1 entered
            repository.updateMarks(
                subjectId = subjectId,
                mst1 = mst1,
                mst2 = safeMst2,
                quiz1 = quiz1,
                quiz2 = safeQuiz2,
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
        startMinutesOfDay: Int? = null,
        durationMinutes: Int? = null
    ): String? {
        if (dayOfWeek !in 1..5 || lectureNumber !in 1..8) return "Select Mon–Fri and lecture L1–L8."
        if (isLab && (lectureNumber == 5 || lectureNumber == 8)) return "Labs span 2 lectures and cannot start at L5 or L8."

        val subject = uiState.value.subjects.firstOrNull { it.subject.id == subjectId }?.subject
        val weeklyLimit = subject?.credits?.coerceAtLeast(1) ?: 10
        val currentWeeklyCount = uiState.value.timetableSlots.count { it.subjectId == subjectId }
        if (currentWeeklyCount >= weeklyLimit) {
            return "Weekly limit reached: ${subject?.name ?: "Subject"} has $weeklyLimit credit(s) ($weeklyLimit lecture/week)."
        }

        val unitDuration = lectureDurationMinutesFlow.value
        val resolvedDuration = durationMinutes ?: if (isLab) unitDuration * 2 else unitDuration
        val resolvedStart = startMinutesOfDay ?: defaultMinutesForLecture(lectureNumber, lunchEndMinutesFlow.value, unitDuration)

        if (hasLectureNumberCollision(dayOfWeek, lectureNumber, resolvedDuration)) {
            return "Lecture slot L$lectureNumber on ${java.time.DayOfWeek.of(dayOfWeek).name} is already occupied."
        }
        if (hasSlotCollision(dayOfWeek, resolvedStart, resolvedDuration)) {
            return "Time overlaps with another class."
        }

        viewModelScope.launch {
            repository.addTimetableSlot(
                TimetableEntity(
                    subjectId = subjectId,
                    dayOfWeek = dayOfWeek,
                    startMinutesOfDay = resolvedStart,
                    durationMinutes = resolvedDuration,
                    lectureNumber = lectureNumber,
                    roomLocation = roomLocation.trim()
                )
            )
            onScheduleChanged?.invoke()
        }
        return null
    }

    fun deleteTimetableSlot(slot: TimetableEntity) {
        viewModelScope.launch {
            repository.deleteTimetableSlot(slot)
            onScheduleChanged?.invoke()
        }
    }

    fun updateTimetableSlot(
        existing: TimetableEntity,
        dayOfWeek: Int,
        lectureNumber: Int,
        roomLocation: String,
        startMinutesOfDay: Int? = null
    ): String? {
        if (dayOfWeek !in 1..5 || lectureNumber !in 1..8) return "Select Mon–Fri and lecture L1–L8."
        val isLab = uiState.value.subjects.any { it.subject.id == existing.subjectId && it.subject.isLab }
        val unitDuration = lectureDurationMinutesFlow.value
        val duration = if (isLab) unitDuration * 2 else unitDuration
        if (isLab && (lectureNumber == 5 || lectureNumber == 8)) return "Labs span 2 lectures and cannot start at L5 or L8."
        if (hasLectureNumberCollision(dayOfWeek, lectureNumber, duration, ignoreSlotId = existing.id)) {
            return "Lecture slot L$lectureNumber is already occupied."
        }
        val resolvedStart = startMinutesOfDay ?: defaultMinutesForLecture(lectureNumber, lunchEndMinutesFlow.value, unitDuration)
        if (hasSlotCollision(dayOfWeek, resolvedStart, duration, ignoreSlotId = existing.id)) {
            return "Time overlaps with another class."
        }

        viewModelScope.launch {
            repository.updateTimetableSlot(
                existing.copy(
                    dayOfWeek = dayOfWeek,
                    lectureNumber = lectureNumber,
                    roomLocation = roomLocation.trim(),
                    startMinutesOfDay = resolvedStart,
                    durationMinutes = duration
                )
            )
            onScheduleChanged?.invoke()
        }
        return null
    }

    class Factory(
        private val repository: AttendanceRepository,
        private val holidayDao: HolidayDao,
        private val preferences: AppPreferences,
        private val onScheduleChanged: (() -> Unit)? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
                return AttendanceViewModel(repository, holidayDao, preferences, onScheduleChanged) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    private fun hasLectureNumberCollision(
        dayOfWeek: Int,
        lectureNumber: Int,
        durationMinutes: Int,
        ignoreSlotId: Long? = null
    ): Boolean {
        val unitDuration = lectureDurationMinutesFlow.value
        val requestedSpan = if (durationMinutes > unitDuration + 10) 2 else 1
        val requestedRange = lectureNumber..(lectureNumber + requestedSpan - 1)
        return uiState.value.timetableSlots
            .asSequence()
            .filter { it.id != ignoreSlotId && it.dayOfWeek == dayOfWeek }
            .any { existing ->
                val existingSpan = if (existing.durationMinutes > unitDuration + 10) 2 else 1
                val existingRange = existing.lectureNumber..(existing.lectureNumber + existingSpan - 1)
                requestedRange.first <= existingRange.last && requestedRange.last >= existingRange.first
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
