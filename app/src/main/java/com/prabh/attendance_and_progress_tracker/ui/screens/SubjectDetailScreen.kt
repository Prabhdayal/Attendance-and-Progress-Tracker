package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AssignmentEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.TimetableEntity
import com.prabh.attendance_and_progress_tracker.domain.AttendanceCalculator
import com.prabh.attendance_and_progress_tracker.domain.SemesterType
import com.prabh.attendance_and_progress_tracker.ui.components.AppDatePickerDialog
import com.prabh.attendance_and_progress_tracker.ui.components.DateSelectorField
import com.prabh.attendance_and_progress_tracker.ui.components.EditSubjectDialog
import com.prabh.attendance_and_progress_tracker.ui.theme.AppTheme
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private fun sanitizeDecimalInput(raw: String): String = buildString {
    var hasDot = false
    for (ch in raw) {
        when {
            ch.isDigit() -> append(ch)
            ch == '.' && !hasDot -> {
                append(ch)
                hasDot = true
            }
        }
    }
}.take(6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(
    subjectId: Long,
    viewModel: AttendanceViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val statusColors = AppTheme.status
    val keyboardController = LocalSoftwareKeyboardController.current
    val state by viewModel.uiState.collectAsState()
    val lunchWindow by viewModel.lunchWindow.collectAsState()
    val lunchWindowLabel by viewModel.lunchWindowLabel.collectAsState()
    val lectureDurationMinutes by viewModel.lectureDurationMinutes.collectAsState()
    val mstMaxMarks by viewModel.mstMaxMarks.collectAsState()
    val quizMaxMarks by viewModel.quizMaxMarks.collectAsState()
    val assignmentMaxMarks by viewModel.assignmentMaxMarks.collectAsState()
    val tutesPerWeek by viewModel.tutesPerWeek.collectAsState()

    val item = state.subjects.firstOrNull { it.subject.id == subjectId } ?: return
    val subject = item.subject
    val classWeight = if (subject.isLab) 2 else 1
    val subjectLogs = remember(state.allLogs, subjectId) {
        state.allLogs.filter { it.subjectId == subjectId }
    }
    val subjectSlots = remember(state.timetableSlots, subjectId) {
        state.timetableSlots
            .filter { it.subjectId == subjectId }
            .sortedWith(compareBy({ it.dayOfWeek }, { it.lectureNumber }, { it.startMinutesOfDay }))
    }
    val subjectAssignments = remember(state.allAssignments, subjectId) {
        (1..4).map { num ->
            state.allAssignments.firstOrNull { it.subjectId == subjectId && it.assignmentNumber == num }
                ?: AssignmentEntity(subjectId = subjectId, assignmentNumber = num)
        }
    }

    val summary = item.summary
    val mstBonusLectures = if (state.semesterType == SemesterType.EVEN) 6 else 4
    val tuteBonusLectures = if (subject.hasTutes) subject.tuteBonusLectures() else 0
    val totalBonusLectures = mstBonusLectures + tuteBonusLectures
    val targetPercent = subject.targetPercentage
    val noBonusSummary = item.rawSummary

    val tabTitles = remember { listOf("Overview", "Marks", "Schedule", "History") }
    var selectedTab by rememberSaveable(subjectId) { mutableIntStateOf(0) }

    var showEditSubjectDialog by remember { mutableStateOf(false) }
    var showDeleteSubjectDialog by remember { mutableStateOf(false) }

    // --- Marks form state ---
    var mst1 by rememberSaveable(subject.id) { mutableStateOf(subject.mst1Marks?.toString().orEmpty()) }
    var mst2 by rememberSaveable(subject.id) { mutableStateOf(subject.mst2Marks?.toString().orEmpty()) }
    var quiz1 by rememberSaveable(subject.id) { mutableStateOf(subject.quiz1Marks?.toString().orEmpty()) }
    var quiz2 by rememberSaveable(subject.id) { mutableStateOf(subject.quiz2Marks?.toString().orEmpty()) }
    var assignment by rememberSaveable(subject.id) { mutableStateOf(subject.assignmentMarks?.toString().orEmpty()) }
    var marksMessage by remember { mutableStateOf("") }
    var isMarksError by remember { mutableStateOf(false) }
    val mst1Entered = mst1.trim().toDoubleOrNull() != null
    val quiz1Entered = quiz1.trim().toDoubleOrNull() != null // Spec #24

    // --- Assignments date picker ---
    var editingAssignmentDueNum by remember { mutableStateOf<Int?>(null) }

    // --- Schedule form state (Spec #27: no custom per-lecture time; computed from global duration!) ---
    var selectedDay by rememberSaveable(subject.id) { mutableIntStateOf(1) }
    var selectedLecture by rememberSaveable(subject.id) { mutableIntStateOf(1) }
    var lectureRoom by rememberSaveable(subject.id) { mutableStateOf(subject.roomLocation) }
    var editingSlot by remember(subject.id) { mutableStateOf<TimetableEntity?>(null) }
    var slotStatusMessage by remember { mutableStateOf("") }
    var isSlotError by remember { mutableStateOf(false) }

    // --- Retroactive attendance state ---
    val today = state.currentDate
    var retroEpochDay by rememberSaveable(subject.id) { mutableLongStateOf(today.minusDays(1).toEpochDay()) }
    val retroDate = remember(retroEpochDay) { LocalDate.ofEpochDay(retroEpochDay) }
    var retroStatus by rememberSaveable(subject.id) { mutableStateOf(AttendanceStatus.PRESENT) }
    var retroNote by rememberSaveable(subject.id) { mutableStateOf("") }
    var retroFeedback by remember { mutableStateOf("") }
    var isRetroError by remember { mutableStateOf(false) }
    var showRetroDatePicker by remember { mutableStateOf(false) }
    var showRetroConfirmDialog by remember { mutableStateOf(false) }

    val resetSlotForm = {
        editingSlot = null
        selectedDay = 1
        selectedLecture = 1
        lectureRoom = subject.roomLocation
    }

    val saveMarksAction = {
        keyboardController?.hide()
        val m1Val = if (mst1.isBlank()) null else mst1.toDoubleOrNull()
        val m2Val = if (!mst1Entered || mst2.isBlank()) null else mst2.toDoubleOrNull()
        val q1Val = if (quiz1.isBlank()) null else quiz1.toDoubleOrNull()
        val q2Val = if (!quiz1Entered || quiz2.isBlank()) null else quiz2.toDoubleOrNull()
        val aVal = if (assignment.isBlank()) null else assignment.toDoubleOrNull()

        val error = when {
            mst1.isNotBlank() && (m1Val == null || m1Val < 0.0 || m1Val > mstMaxMarks) ->
                "MST 1 must be between 0 and ${mstMaxMarks.toInt()}."
            mst1Entered && mst2.isNotBlank() && (m2Val == null || m2Val < 0.0 || m2Val > mstMaxMarks) ->
                "MST 2 must be between 0 and ${mstMaxMarks.toInt()}."
            quiz1.isNotBlank() && (q1Val == null || q1Val < 0.0 || q1Val > quizMaxMarks) ->
                "Quiz 1 must be between 0 and ${quizMaxMarks.toInt()}."
            quiz1Entered && quiz2.isNotBlank() && (q2Val == null || q2Val < 0.0 || q2Val > quizMaxMarks) ->
                "Quiz 2 must be between 0 and ${quizMaxMarks.toInt()}."
            assignment.isNotBlank() && (aVal == null || aVal < 0.0 || aVal > assignmentMaxMarks) ->
                "Assignment marks must be between 0 and ${assignmentMaxMarks.toInt()}."
            else -> null
        }

        if (error != null) {
            marksMessage = error
            isMarksError = true
        } else {
            if (!mst1Entered) mst2 = ""
            if (!quiz1Entered) quiz2 = ""
            viewModel.updateMarks(subject.id, m1Val, m2Val, q1Val, q2Val, aVal)
            marksMessage = "Internal marks saved."
            isMarksError = false
            onShowMessage("Saved marks for ${subject.name}.")
        }
    }

    val submitSlotAction = {
        keyboardController?.hide()
        val targetSlot = editingSlot
        val error = if (targetSlot != null) {
            viewModel.updateTimetableSlot(
                existing = targetSlot,
                dayOfWeek = selectedDay,
                lectureNumber = selectedLecture,
                roomLocation = lectureRoom
            )
        } else {
            viewModel.addLectureSlot(
                subjectId = subject.id,
                dayOfWeek = selectedDay,
                lectureNumber = selectedLecture,
                roomLocation = lectureRoom,
                isLab = subject.isLab
            )
        }
        if (error == null) {
            val action = if (targetSlot != null) "Updated" else "Added"
            slotStatusMessage = "$action ${DayOfWeek.of(selectedDay).name} • L$selectedLecture"
            isSlotError = false
            if (targetSlot != null) resetSlotForm()
        } else {
            slotStatusMessage = error
            isSlotError = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(subject.colorHex))
                        )
                        Text(
                            text = subject.name,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showEditSubjectDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Subject & Color",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = { showDeleteSubjectDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Subject",
                            tint = statusColors.danger
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    // ==================== TAB 0: OVERVIEW ====================
                    0 -> {
                        item {
                            val ringColor = when {
                                summary.percentage >= targetPercent -> statusColors.safe
                                summary.percentage >= targetPercent - 5.0 -> statusColors.warning
                                else -> statusColors.danger
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(72.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                progress = { (summary.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                                color = ringColor,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                strokeWidth = 7.dp,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Text(
                                                text = "${summary.percentage.roundToInt()}%",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "With +$totalBonusLectures Bonus: ${summary.attendedClasses}/${summary.conductedClasses}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ringColor
                                            )
                                            Text(
                                                text = "Without bonus: ${noBonusSummary.attendedClasses}/${noBonusSummary.conductedClasses} (${String.format(Locale.US, "%.1f", noBonusSummary.percentage)}%)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Code: ${subject.code.ifBlank { "—" }} • ${subject.credits} credit(s)/wk",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (subject.isLab) {
                                                Text(
                                                    text = "Lab weighting: 2 lectures per entry",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }

                                    // Bonus breakdown (MST + Tutes per #39)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "MST Bonus: +$mstBonusLectures (Sem ${state.semesterNumber} • ${state.semesterType.name})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (subject.hasTutes) {
                                                Text(
                                                    text = "Tutes Bonus: +$tuteBonusLectures lecture(s) (${subject.tutesAttended}/${subject.tutesConducted} tutes • $tutesPerWeek/wk • 4 tutes = 1 lec)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }

                                    if (subject.hasTutes) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { viewModel.recordTute(subject.id, attended = true) },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) { Text("+1 Tute Present") }
                                            OutlinedButton(
                                                onClick = { viewModel.recordTute(subject.id, attended = false) },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) { Text("+1 Tute Missed") }
                                        }
                                    }

                                    val bunkText = when {
                                        summary.conductedClasses == 0 -> "No classes conducted yet."
                                        summary.percentage >= targetPercent ->
                                            "You can miss ${summary.safeBunkClasses} lecture(s) while staying ≥ ${targetPercent.toInt()}%."
                                        else ->
                                            "Attend the next ${summary.classesNeededToTarget} lecture(s) to reach ${targetPercent.toInt()}%."
                                    }
                                    Text(
                                        text = bunkText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ringColor
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Log Past Attendance",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Backdated logs are saved as locked entries.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    DateSelectorField(
                                        label = "Class Date",
                                        value = retroDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")),
                                        onClick = { showRetroDatePicker = true },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = retroStatus == AttendanceStatus.PRESENT,
                                            onClick = { retroStatus = AttendanceStatus.PRESENT },
                                            label = { Text("Present") }
                                        )
                                        FilterChip(
                                            selected = retroStatus == AttendanceStatus.ABSENT,
                                            onClick = { retroStatus = AttendanceStatus.ABSENT },
                                            label = { Text("Absent") }
                                        )
                                    }
                                    OutlinedTextField(
                                        value = retroNote,
                                        onValueChange = { retroNote = it },
                                        label = { Text("Note (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    val isRetroWeekend = retroDate.dayOfWeek == DayOfWeek.SATURDAY || retroDate.dayOfWeek == DayOfWeek.SUNDAY
                                    val isRetroHoliday = state.holidays.any { it.epochDay == retroEpochDay }
                                    if (isRetroWeekend || isRetroHoliday) {
                                        Text(
                                            text = if (isRetroHoliday) "Note: Selected date is a holiday." else "Note: Selected date is a weekend.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = statusColors.warning
                                        )
                                    }
                                    Button(
                                        onClick = { showRetroConfirmDialog = true },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) { Text("Log Past Attendance") }
                                    if (retroFeedback.isNotEmpty()) {
                                        Text(
                                            text = retroFeedback,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isRetroError) statusColors.danger else statusColors.safe
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ==================== TAB 1: MARKS & ASSIGNMENTS ====================
                    1 -> {
                        if (!subject.isLab) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Internal Marks (Total: ${String.format(Locale.US, "%.2f", item.internalMarksTotal)})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Avg(MST 1, MST 2) + Max(Quiz 1, Quiz 2) + Assignment • MST max: ${mstMaxMarks.toInt()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = mst1,
                                                onValueChange = {
                                                    mst1 = sanitizeDecimalInput(it)
                                                    if (mst1.trim().toDoubleOrNull() == null) mst2 = ""
                                                    marksMessage = ""
                                                },
                                                label = { Text("MST 1 (0–${mstMaxMarks.toInt()})") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = mst2,
                                                onValueChange = {
                                                    if (mst1Entered) {
                                                        mst2 = sanitizeDecimalInput(it)
                                                        marksMessage = ""
                                                    }
                                                },
                                                label = { Text("MST 2 (0–${mstMaxMarks.toInt()})") },
                                                enabled = mst1Entered,
                                                supportingText = {
                                                    if (!mst1Entered) Text("Enter MST 1 first", style = MaterialTheme.typography.labelSmall)
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = quiz1,
                                                onValueChange = {
                                                    quiz1 = sanitizeDecimalInput(it)
                                                    if (quiz1.trim().toDoubleOrNull() == null) quiz2 = ""
                                                    marksMessage = ""
                                                },
                                                label = { Text("Quiz 1 (0–${quizMaxMarks.toInt()})") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = quiz2,
                                                onValueChange = {
                                                    if (quiz1Entered) {
                                                        quiz2 = sanitizeDecimalInput(it)
                                                        marksMessage = ""
                                                    }
                                                },
                                                label = { Text("Quiz 2 (0–${quizMaxMarks.toInt()})") },
                                                enabled = quiz1Entered,
                                                supportingText = {
                                                    if (!quiz1Entered) Text("Enter Quiz 1 first", style = MaterialTheme.typography.labelSmall)
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        OutlinedTextField(
                                            value = assignment,
                                            onValueChange = {
                                                assignment = sanitizeDecimalInput(it)
                                                marksMessage = ""
                                            },
                                            label = { Text("Assignment Marks (0–${assignmentMaxMarks.toInt()})") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                                            keyboardActions = KeyboardActions(onDone = { saveMarksAction() }),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            onClick = saveMarksAction,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        ) { Text("Save Marks") }
                                        if (marksMessage.isNotEmpty()) {
                                            Text(
                                                text = marksMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isMarksError) statusColors.danger else statusColors.safe
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4 Assignments Checklist with Material 3 DatePicker
                        item {
                            val submittedCount = subjectAssignments.count { it.isSubmitted }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Assignments (4 Required)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "$submittedCount / 4 submitted",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (submittedCount == 4) statusColors.safe else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    subjectAssignments.forEach { assignmentItem ->
                                        var marksInput by rememberSaveable(assignmentItem.subjectId, assignmentItem.assignmentNumber, assignmentItem.marks) {
                                            mutableStateOf(assignmentItem.marks?.toString().orEmpty())
                                        }
                                        val dueLabel = assignmentItem.dueEpochDay?.let {
                                            LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
                                        } ?: "No due date"

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Checkbox(
                                                            checked = assignmentItem.isSubmitted,
                                                            onCheckedChange = { checked ->
                                                                viewModel.upsertAssignment(
                                                                    subjectId = subject.id,
                                                                    assignmentNumber = assignmentItem.assignmentNumber,
                                                                    title = "Assignment ${assignmentItem.assignmentNumber}",
                                                                    dueEpochDay = assignmentItem.dueEpochDay,
                                                                    isSubmitted = checked,
                                                                    marks = marksInput.toDoubleOrNull()?.coerceIn(0.0, 100.0)
                                                                )
                                                            }
                                                        )
                                                        Text(
                                                            text = "Assignment ${assignmentItem.assignmentNumber}",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (assignmentItem.isSubmitted) statusColors.safe else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    Text(
                                                        text = if (assignmentItem.isSubmitted) "Submitted" else "Pending",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (assignmentItem.isSubmitted) statusColors.safe else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    DateSelectorField(
                                                        label = "Due Date",
                                                        value = dueLabel,
                                                        onClick = { editingAssignmentDueNum = assignmentItem.assignmentNumber },
                                                        modifier = Modifier.weight(1.4f)
                                                    )
                                                    OutlinedTextField(
                                                        value = marksInput,
                                                        onValueChange = { marksInput = sanitizeDecimalInput(it) },
                                                        label = { Text("Marks") },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                        modifier = Modifier.weight(0.8f)
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    TextButton(
                                                        onClick = {
                                                            val parsed = marksInput.toDoubleOrNull()
                                                            if (marksInput.isNotBlank() && (parsed == null || parsed < 0.0 || parsed > assignmentMaxMarks)) {
                                                                onShowMessage("Assignment marks must be 0–${assignmentMaxMarks.toInt()}.")
                                                                return@TextButton
                                                            }
                                                            viewModel.upsertAssignment(
                                                                subjectId = subject.id,
                                                                assignmentNumber = assignmentItem.assignmentNumber,
                                                                title = "Assignment ${assignmentItem.assignmentNumber}",
                                                                dueEpochDay = assignmentItem.dueEpochDay,
                                                                isSubmitted = assignmentItem.isSubmitted,
                                                                marks = parsed
                                                            )
                                                            onShowMessage("Saved A${assignmentItem.assignmentNumber}.")
                                                        }
                                                    ) { Text("Save A${assignmentItem.assignmentNumber}") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ==================== TAB 2: SCHEDULE ====================
                    2 -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (editingSlot != null) "Edit Timetable Slot" else "Add Timetable Slot (Mon–Fri)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Scheduled: ${subjectSlots.size} / ${subject.credits} lecture(s) per week (based on credits) • $lectureDurationMinutes min each",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Lunch Break: $lunchWindowLabel (between L5 & L6)" +
                                            if (subject.isLab) " • Labs span 2 lectures (not L5/L8)" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri").forEach { (num, label) ->
                                            FilterChip(
                                                selected = selectedDay == num,
                                                onClick = { selectedDay = num },
                                                label = { Text(label, maxLines = 1) }
                                            )
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        (1..5).forEach { lec ->
                                            FilterChip(
                                                selected = selectedLecture == lec,
                                                onClick = { selectedLecture = lec },
                                                label = { Text("L$lec", maxLines = 1) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        (6..8).forEach { lec ->
                                            FilterChip(
                                                selected = selectedLecture == lec,
                                                onClick = { selectedLecture = lec },
                                                label = { Text("L$lec", maxLines = 1) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    val computedStart = defaultMinutesForLecture(selectedLecture, lunchWindow.second, lectureDurationMinutes)
                                    val computedDuration = if (subject.isLab) lectureDurationMinutes * 2 else lectureDurationMinutes
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Auto Time: ${formatSlotTimeRange(computedStart, computedDuration, true)} (duration set in Settings)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = lectureRoom,
                                        onValueChange = { lectureRoom = it },
                                        label = { Text("Room for this lecture") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (editingSlot != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    resetSlotForm()
                                                    slotStatusMessage = ""
                                                },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) { Text("Cancel") }
                                        }
                                        Button(
                                            onClick = submitSlotAction,
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Text(if (editingSlot != null) "Update Slot" else "Add Slot")
                                        }
                                    }
                                    if (slotStatusMessage.isNotEmpty()) {
                                        Text(
                                            text = slotStatusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSlotError) statusColors.danger else statusColors.safe
                                        )
                                    }
                                }
                            }
                        }

                        items(subjectSlots, key = { it.id }) { slot ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${DayOfWeek.of(slot.dayOfWeek).name} • L${slot.lectureNumber}" +
                                                if (subject.isLab || slot.durationMinutes > lectureDurationMinutes + 10) "–L${slot.lectureNumber + 1}" else "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${formatSlotTimeRange(slot.startMinutesOfDay, slot.durationMinutes, true)} • Room ${slot.roomLocation.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingSlot = slot
                                            selectedDay = slot.dayOfWeek
                                            selectedLecture = slot.lectureNumber
                                            lectureRoom = slot.roomLocation
                                            slotStatusMessage = "Editing ${DayOfWeek.of(slot.dayOfWeek).name} • L${slot.lectureNumber}"
                                            isSlotError = false
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Slot", tint = MaterialTheme.colorScheme.onSurface)
                                        }
                                        IconButton(onClick = {
                                            if (editingSlot?.id == slot.id) resetSlotForm()
                                            viewModel.deleteTimetableSlot(slot)
                                            slotStatusMessage = "Deleted slot."
                                            isSlotError = false
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Slot", tint = statusColors.danger)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ==================== TAB 3: COLOR-CODED HISTORY ====================
                    3 -> {
                        if (subjectLogs.isEmpty()) {
                            item {
                                Text(
                                    text = "No attendance history logged yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(subjectLogs, key = { it.id }) { log ->
                                val entryColor = when (log.status) {
                                    AttendanceStatus.PRESENT -> statusColors.safe
                                    AttendanceStatus.ABSENT -> statusColors.danger
                                    AttendanceStatus.CANCELLED -> statusColors.warning
                                }
                                val statusText = if (log.status == AttendanceStatus.CANCELLED) "NO CLASS" else log.status.name
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, entryColor.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = LocalDate.ofEpochDay(log.epochDay).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (log.note.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = log.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = entryColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = if (log.isLocked) "$statusText • LOCKED" else statusText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = entryColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRetroDatePicker) {
        AppDatePickerDialog(
            initialDate = retroDate,
            onDismiss = { showRetroDatePicker = false },
            onConfirm = { picked ->
                retroEpochDay = picked.toEpochDay()
                retroFeedback = ""
                showRetroDatePicker = false
            }
        )
    }

    editingAssignmentDueNum?.let { num ->
        val current = subjectAssignments.first { it.assignmentNumber == num }
        val initDate = current.dueEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today.plusDays(7)
        AppDatePickerDialog(
            initialDate = initDate,
            onDismiss = { editingAssignmentDueNum = null },
            onConfirm = { picked ->
                viewModel.upsertAssignment(
                    subjectId = subject.id,
                    assignmentNumber = num,
                    title = "Assignment $num",
                    dueEpochDay = picked.toEpochDay(),
                    isSubmitted = current.isSubmitted,
                    marks = current.marks
                )
                editingAssignmentDueNum = null
            }
        )
    }

    if (showRetroConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRetroConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Confirm Retroactive Entry?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "Save ${retroStatus.name} for ${subject.name} on $retroDate as locked?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(onClick = {
                    showRetroConfirmDialog = false
                    val saved = viewModel.logRetroactiveAttendance(
                        subjectId = subject.id,
                        epochDay = retroEpochDay,
                        status = retroStatus,
                        note = retroNote
                    )
                    if (saved) {
                        retroFeedback = "Saved locked ${retroStatus.name} log for $retroDate."
                        isRetroError = false
                        retroNote = ""
                    } else {
                        retroFeedback = "Blocked: Duplicate date or future date."
                        isRetroError = true
                    }
                }) { Text("Confirm & Lock") }
            },
            dismissButton = {
                TextButton(onClick = { showRetroConfirmDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showEditSubjectDialog) {
        EditSubjectDialog(
            subject = subject,
            onDismiss = { showEditSubjectDialog = false },
            onConfirm = { name, code, room, colorHex, targetPct, isLab, credits, hasTutes ->
                viewModel.updateSubjectDetails(
                    subjectId = subject.id,
                    name = name,
                    code = code,
                    roomLocation = room,
                    colorHex = colorHex,
                    targetPercentage = targetPct,
                    isLab = isLab,
                    credits = credits,
                    hasTutes = hasTutes
                )
            }
        )
    }

    if (showDeleteSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteSubjectDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete ${subject.name}?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "This removes the subject and all its logs, slots, exams, and assignments.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteSubjectDialog = false
                        viewModel.deleteSubject(subject)
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = statusColors.danger)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSubjectDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
