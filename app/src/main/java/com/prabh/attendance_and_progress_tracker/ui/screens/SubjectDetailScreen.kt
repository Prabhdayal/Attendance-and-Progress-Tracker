package com.prabh.attendance_and_progress_tracker.ui.screens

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.prabh.attendance_and_progress_tracker.ui.components.EditSubjectDialog
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.DangerRed
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceElevatedDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    onBack: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val state by viewModel.uiState.collectAsState()
    val item = state.subjects.firstOrNull { it.subject.id == subjectId } ?: return
    val subject = item.subject
    val subjectLogs = state.allLogs.filter { it.subjectId == subjectId }
    val subjectSlots = state.timetableSlots
        .filter { it.subjectId == subjectId }
        .sortedWith(compareBy({ it.dayOfWeek }, { it.lectureNumber }, { it.startMinutesOfDay }))

    val summary = item.summary
    val bonusLectures = if (state.semesterType == SemesterType.EVEN) 6 else 4
    val targetPercent = subject.targetPercentage

    val noBonusSummary = remember(subjectLogs, targetPercent, state.semesterType) {
        AttendanceCalculator.calculateAttendance(
            logs = subjectLogs,
            targetPercentage = targetPercent,
            semesterType = state.semesterType,
            applyMstBenefits = false
        )
    }

    val bunkStatusText = when {
        summary.conductedClasses == 0 -> "No classes conducted yet."
        summary.percentage >= targetPercent ->
            "Safe to bunk ${summary.safeBunkClasses} lecture(s) while staying >= $targetPercent%."

        else ->
            "Attend next ${summary.classesNeededToTarget} lecture(s) in a row to reach $targetPercent%."
    }

    val rawBunkText = when {
        noBonusSummary.conductedClasses == 0 -> "No-bonus: no classes logged yet."
        noBonusSummary.percentage >= targetPercent ->
            "No-bonus: safe to bunk ${noBonusSummary.safeBunkClasses} lecture(s)."

        else ->
            "No-bonus: need ${noBonusSummary.classesNeededToTarget} consecutive lecture(s)."
    }

    var mst1 by remember(subject.id) { mutableStateOf(subject.mst1Marks?.toString() ?: "") }
    var mst2 by remember(subject.id) { mutableStateOf(subject.mst2Marks?.toString() ?: "") }
    var quiz1 by remember(subject.id) { mutableStateOf(subject.quiz1Marks?.toString() ?: "") }
    var quiz2 by remember(subject.id) { mutableStateOf(subject.quiz2Marks?.toString() ?: "") }
    var assignment by remember(subject.id) {
        mutableStateOf(
            subject.assignmentMarks?.toString() ?: ""
        )
    }
    var marksSavedMessage by remember { mutableStateOf("") }

    val use12Hour by viewModel.use12HourClock.collectAsState()
    val lunchWindow by viewModel.lunchWindow.collectAsState()
    val lunchWindowLabel by viewModel.lunchWindowLabel.collectAsState()
    var isPm by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableIntStateOf(1) } // 1 = Mon .. 5 = Fri
    val initialSlotTime = remember(subject.id, use12Hour, lunchWindow.second) {
        splitMinutesToFields(defaultMinutesForLecture(1, lunchWindow.second), use12Hour)
    }
    var startHour by remember(subject.id) { mutableStateOf(initialSlotTime.first) }
    var startMinute by remember(subject.id) { mutableStateOf(initialSlotTime.second) }
    var slotStatusMessage by remember { mutableStateOf("") }

    var selectedLecture by remember(subject.id) { mutableIntStateOf(1) }
    var lectureRoom by remember(subject.id) { mutableStateOf(subject.roomLocation) }
    var editingSlot by remember(subject.id) { mutableStateOf<TimetableEntity?>(null) }
    var showDeleteSubjectDialog by remember { mutableStateOf(false) }
    var showEditSubjectDialog by remember { mutableStateOf(false) }
    val subjectAssignments = remember(state.allAssignments, subject.id) {
        (1..4).map { num ->
            state.allAssignments.firstOrNull { it.subjectId == subject.id && it.assignmentNumber == num }
                ?: AssignmentEntity(subjectId = subject.id, assignmentNumber = num)
        }
    }

    // MST 2 marks are only allowed once MST 1 marks are entered
    val mst1Entered = mst1.trim().toDoubleOrNull() != null
    val effectiveMst2 = if (mst1Entered) mst2.toDoubleOrNull() else null

    val today = remember { LocalDate.now() }
    var retroDate by remember(subject.id) { mutableStateOf(today.minusDays(1)) }
    var retroStatus by remember(subject.id) { mutableStateOf(AttendanceStatus.PRESENT) }
    var retroNote by remember(subject.id) { mutableStateOf("") }
    var retroFeedback by remember { mutableStateOf("") }
    var showRetroConfirmDialog by remember { mutableStateOf(false) }

    val resetSlotForm = {
        editingSlot = null
        selectedDay = 1
        selectedLecture = 1
        lectureRoom = subject.roomLocation
        val (h, m, pm) = splitMinutesToFields(defaultMinutesForLecture(1, lunchWindow.second), use12Hour)
        startHour = h
        startMinute = m
        isPm = pm
    }

    val saveMarksAction = {
        keyboardController?.hide()
        if (!mst1Entered) {
            mst2 = ""
        }
        viewModel.updateMarks(
            subjectId = subject.id,
            mst1 = mst1.toDoubleOrNull(),
            mst2 = effectiveMst2,
            quiz1 = quiz1.toDoubleOrNull(),
            quiz2 = quiz2.toDoubleOrNull(),
            assignment = assignment.toDoubleOrNull()
        )
        marksSavedMessage = "Internal marks updated."
    }

    val submitSlotAction = {
        keyboardController?.hide()
        val startMins = toMinutesOfDay(startHour, startMinute, use12Hour, isPm)
        val targetSlot = editingSlot

        if (targetSlot != null) {
            val updated = viewModel.updateTimetableSlot(
                existing = targetSlot,
                dayOfWeek = selectedDay,
                lectureNumber = selectedLecture,
                roomLocation = lectureRoom,
                startMinutesOfDay = startMins
            )
            if (updated) {
                slotStatusMessage =
                    "Updated ${DayOfWeek.of(selectedDay).name} • Lec $selectedLecture"
                resetSlotForm()
            } else {
                slotStatusMessage =
                    "Blocked: Check Mon-Fri day, Lec 1-8, lunch, lab span, or slot collision."
            }
        } else {
            val added = viewModel.addLectureSlot(
                subjectId = subject.id,
                dayOfWeek = selectedDay,
                lectureNumber = selectedLecture,
                roomLocation = lectureRoom,
                startMinutesOfDay = startMins,
                isLab = subject.isLab
            )
            slotStatusMessage = if (added) {
                "Added ${DayOfWeek.of(selectedDay).name} • Lec $selectedLecture"
            } else {
                "Blocked: Check Mon-Fri day, Lec 1-8, lunch, lab span, or slot collision."
            }
        }
    }

    Scaffold(
        containerColor = BackgroundDark,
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
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimaryDark
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showEditSubjectDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Subject & Color",
                            tint = TextPrimaryDark
                        )
                    }
                    IconButton(onClick = { showDeleteSubjectDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Subject",
                            tint = DangerRed
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- Semester Bonus (+4 / +6) Card ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Semester Bonus (+$bonusLectures Lectures • ${state.semesterType.name})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.semesterType == SemesterType.ODD,
                                onClick = { viewModel.setSemesterType(SemesterType.ODD) },
                                label = { Text("ODD (+4)") }
                            )
                            FilterChip(
                                selected = state.semesterType == SemesterType.EVEN,
                                onClick = { viewModel.setSemesterType(SemesterType.EVEN) },
                                label = { Text("EVEN (+6)") }
                            )
                        }
                        Text(
                            text = "With +$bonusLectures bonus: ${summary.attendedClasses}/${summary.conductedClasses} (${
                                String.format(
                                    Locale.US,
                                    "%.1f",
                                    summary.percentage
                                )
                            }%)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SafeGreen
                        )
                        Text(
                            text = "Exact without bonus: ${noBonusSummary.attendedClasses}/${noBonusSummary.conductedClasses}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                        Text(
                            text = bunkStatusText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (summary.percentage >= targetPercent) SafeGreen else DangerRed
                        )
                        Text(
                            text = rawBunkText,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                    }
                }
            }

            // --- Internal Marks Card (Hidden for Lab subjects) ---
            if (!subject.isLab) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Internal Marks (Total: ${
                                    String.format(
                                        Locale.US,
                                        "%.2f",
                                        item.internalMarksTotal
                                    )
                                })",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimaryDark
                            )
                            Text(
                                text = "Formula: Avg(MST 1, MST 2) + Max(Quiz 1, Quiz 2) + Assignment",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryDark
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = mst1,
                                    onValueChange = { updated ->
                                        mst1 = sanitizeDecimalInput(updated)
                                        if (mst1.trim().toDoubleOrNull() == null) {
                                            mst2 = ""
                                        }
                                        marksSavedMessage = ""
                                    },
                                    label = { Text("MST 1") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = mst2,
                                    onValueChange = {
                                        if (mst1Entered) {
                                            mst2 = sanitizeDecimalInput(it)
                                            marksSavedMessage = ""
                                        }
                                    },
                                    label = { Text("MST 2") },
                                    enabled = mst1Entered,
                                    supportingText = {
                                        if (!mst1Entered) {
                                            Text(
                                                "Enter MST 1 first",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = quiz1,
                                    onValueChange = {
                                        quiz1 = sanitizeDecimalInput(it)
                                        marksSavedMessage = ""
                                    },
                                    label = { Text("Quiz 1") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = quiz2,
                                    onValueChange = {
                                        quiz2 = sanitizeDecimalInput(it)
                                        marksSavedMessage = ""
                                    },
                                    label = { Text("Quiz 2") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = assignment,
                                onValueChange = {
                                    assignment = sanitizeDecimalInput(it)
                                    marksSavedMessage = ""
                                },
                                label = { Text("Custom Assignment Marks") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { saveMarksAction() }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = saveMarksAction,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Marks")
                            }

                            if (marksSavedMessage.isNotEmpty()) {
                                Text(
                                    text = marksSavedMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SafeGreen
                                )
                            }
                        }
                    }
                }
            }

            // --- #17 Assignments Checklist (4 per Subject) ---
            item {
                val submittedCount = subjectAssignments.count { it.isSubmitted }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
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
                                color = TextPrimaryDark
                            )
                            Text(
                                text = "$submittedCount / 4 submitted",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (submittedCount == 4) SafeGreen else TextSecondaryDark
                            )
                        }

                        subjectAssignments.forEach { assignmentItem ->
                            var dueInput by remember(assignmentItem.id, assignmentItem.dueEpochDay) {
                                mutableStateOf(
                                    assignmentItem.dueEpochDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty()
                                )
                            }
                            var marksInput by remember(assignmentItem.id, assignmentItem.marks) {
                                mutableStateOf(assignmentItem.marks?.toString().orEmpty())
                            }
                            var dateError by remember(assignmentItem.assignmentNumber) { mutableStateOf(false) }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceElevatedDark)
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
                                                    val parsedDate = if (dueInput.isBlank()) null else runCatching { LocalDate.parse(dueInput.trim()).toEpochDay() }.getOrNull()
                                                    viewModel.upsertAssignment(
                                                        subjectId = subject.id,
                                                        assignmentNumber = assignmentItem.assignmentNumber,
                                                        title = assignmentItem.title.ifBlank { "Assignment ${assignmentItem.assignmentNumber}" },
                                                        dueEpochDay = parsedDate ?: assignmentItem.dueEpochDay,
                                                        isSubmitted = checked,
                                                        marks = marksInput.toDoubleOrNull()
                                                    )
                                                }
                                            )
                                            Text(
                                                text = "Assignment ${assignmentItem.assignmentNumber}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (assignmentItem.isSubmitted) SafeGreen else TextPrimaryDark
                                            )
                                        }
                                        Text(
                                            text = if (assignmentItem.isSubmitted) "Submitted" else "Pending",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (assignmentItem.isSubmitted) SafeGreen else TextSecondaryDark
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = dueInput,
                                            onValueChange = {
                                                dueInput = it
                                                dateError = false
                                            },
                                            label = { Text("Due (YYYY-MM-DD)") },
                                            singleLine = true,
                                            isError = dateError,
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
                                                val parsedDate = if (dueInput.isBlank()) {
                                                    null
                                                } else {
                                                    runCatching { LocalDate.parse(dueInput.trim()).toEpochDay() }.getOrNull()
                                                }
                                                if (dueInput.isNotBlank() && parsedDate == null) {
                                                    dateError = true
                                                    return@TextButton
                                                }
                                                viewModel.upsertAssignment(
                                                    subjectId = subject.id,
                                                    assignmentNumber = assignmentItem.assignmentNumber,
                                                    title = "Assignment ${assignmentItem.assignmentNumber}",
                                                    dueEpochDay = parsedDate,
                                                    isSubmitted = assignmentItem.isSubmitted,
                                                    marks = marksInput.toDoubleOrNull()
                                                )
                                            }
                                        ) {
                                            Text("Save A${assignmentItem.assignmentNumber}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- Weekly Timetable Slot Card ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (editingSlot != null) "Edit Timetable Slot" else "Weekly Timetable (Mon–Fri • 55m)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimaryDark,
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = use12Hour,
                                onClick = {
                                    val nextUse12Hour = !use12Hour
                                    val currentMins =
                                        toMinutesOfDay(startHour, startMinute, use12Hour, isPm)
                                    viewModel.setUse12HourClock(nextUse12Hour)
                                    val (h, m, pm) = splitMinutesToFields(
                                        currentMins,
                                        nextUse12Hour
                                    )
                                    startHour = h
                                    startMinute = m
                                    isPm = pm
                                },
                                label = { Text(if (use12Hour) "12h AM/PM" else "24h") }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                1 to "Mon",
                                2 to "Tue",
                                3 to "Wed",
                                4 to "Thu",
                                5 to "Fri"
                            ).forEach { (dayNum, label) ->
                                FilterChip(
                                    selected = selectedDay == dayNum,
                                    onClick = { selectedDay = dayNum },
                                    label = { Text(label, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        Text(
                            text = "Before Lunch (Lectures 1–5)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (1..5).forEach { lec ->
                                FilterChip(
                                    selected = selectedLecture == lec,
                                    onClick = {
                                        selectedLecture = lec
                                        val (h, m, pm) = splitMinutesToFields(
                                            defaultMinutesForLecture(lec, lunchWindow.second),
                                            use12Hour
                                        )
                                        startHour = h
                                        startMinute = m
                                        isPm = pm
                                    },
                                    label = { Text("L$lec", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text(
                            text = "Lunch Break ($lunchWindowLabel, After Lecture 5)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            text = "After Lunch (Lectures 6–8)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (6..8).forEach { lec ->
                                FilterChip(
                                    selected = selectedLecture == lec,
                                    onClick = {
                                        selectedLecture = lec
                                        val (h, m, pm) = splitMinutesToFields(
                                            defaultMinutesForLecture(lec, lunchWindow.second),
                                            use12Hour
                                        )
                                        startHour = h
                                        startMinute = m
                                        isPm = pm
                                    },
                                    label = { Text("L$lec", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = lectureRoom,
                            onValueChange = { lectureRoom = it },
                            label = { Text("Room for this lecture") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = startHour,
                                onValueChange = { startHour = it.filter(Char::isDigit).take(2) },
                                label = { Text(if (use12Hour) "Hour (1-12)" else "Hour (0-23)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = startMinute,
                                onValueChange = { startMinute = it.filter(Char::isDigit).take(2) },
                                label = { Text("Minute (0-59)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitSlotAction() }
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (use12Hour) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !isPm,
                                    onClick = { isPm = false },
                                    label = { Text("AM") }
                                )
                                FilterChip(
                                    selected = isPm,
                                    onClick = { isPm = true },
                                    label = { Text("PM") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (editingSlot != null) {
                                OutlinedButton(
                                    onClick = {
                                        resetSlotForm()
                                        slotStatusMessage = "Edit cancelled."
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel Edit")
                                }
                            }
                            Button(
                                onClick = submitSlotAction,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (editingSlot != null) "Update Class Slot" else "Add Class Slot")
                            }
                        }

                        if (slotStatusMessage.isNotEmpty()) {
                            Text(
                                text = slotStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (slotStatusMessage.startsWith("Blocked")) DangerRed else SafeGreen
                            )
                        }

                        subjectSlots.forEach { slot ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceElevatedDark)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${DayOfWeek.of(slot.dayOfWeek).name} • Lec ${slot.lectureNumber}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPrimaryDark
                                        )
                                        Text(
                                            text = "${
                                                formatSlotTimeRange(
                                                    slot.startMinutesOfDay,
                                                    slot.durationMinutes,
                                                    use12Hour
                                                )
                                            } • Room: ${slot.roomLocation.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondaryDark
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                editingSlot = slot
                                                selectedDay = slot.dayOfWeek
                                                selectedLecture = slot.lectureNumber
                                                lectureRoom = slot.roomLocation
                                                val (h, m, pm) = splitMinutesToFields(
                                                    slot.startMinutesOfDay,
                                                    use12Hour
                                                )
                                                startHour = h
                                                startMinute = m
                                                isPm = pm
                                                slotStatusMessage =
                                                    "Editing ${DayOfWeek.of(slot.dayOfWeek).name} • Lec ${slot.lectureNumber}"
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit Slot",
                                                tint = TextPrimaryDark,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (editingSlot?.id == slot.id) {
                                                    resetSlotForm()
                                                }
                                                viewModel.deleteTimetableSlot(slot)
                                                slotStatusMessage =
                                                    "Deleted ${DayOfWeek.of(slot.dayOfWeek).name} • Lec ${slot.lectureNumber}"
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete Slot",
                                                tint = DangerRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- Retroactive Attendance Card ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Retroactive Attendance (Locked Audit)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = "Backdated logs are permanent once saved. Select a past date (up to today).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    retroDate = retroDate.minusDays(1)
                                    retroFeedback = ""
                                }
                            ) { Text("-1d") }

                            Text(
                                text = retroDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
                                color = TextPrimaryDark,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedButton(
                                enabled = retroDate.isBefore(today),
                                onClick = {
                                    retroDate = retroDate.plusDays(1)
                                    retroFeedback = ""
                                }
                            ) { Text("+1d") }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = retroStatus == AttendanceStatus.PRESENT,
                                onClick = { retroStatus = AttendanceStatus.PRESENT },
                                label = { Text("PRESENT") }
                            )
                            FilterChip(
                                selected = retroStatus == AttendanceStatus.ABSENT,
                                onClick = { retroStatus = AttendanceStatus.ABSENT },
                                label = { Text("ABSENT") }
                            )
                        }

                        OutlinedTextField(
                            value = retroNote,
                            onValueChange = { retroNote = it },
                            label = { Text("Reason / note (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        val retroEpochDay = retroDate.toEpochDay()
                        val isRetroWeekend = retroDate.dayOfWeek == DayOfWeek.SATURDAY ||
                            retroDate.dayOfWeek == DayOfWeek.SUNDAY
                        val isRetroHoliday = state.holidays.any { it.epochDay == retroEpochDay }
                        if (isRetroWeekend || isRetroHoliday) {
                            Text(
                                text = if (isRetroHoliday) {
                                    "Note: Selected date is marked as a holiday."
                                } else {
                                    "Note: Selected date is a weekend."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = com.prabh.attendance_and_progress_tracker.ui.theme.WarningAmber
                            )
                        }

                        Button(
                            onClick = { showRetroConfirmDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Log Past Attendance")
                        }

                        if (retroFeedback.isNotEmpty()) {
                            Text(
                                text = retroFeedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (retroFeedback.startsWith("Blocked")) DangerRed else SafeGreen
                            )
                        }
                    }
                }
            }

            // --- Immutable Attendance History ---
            item {
                Text(
                    text = "Attendance History (${subjectLogs.size} logs)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryDark
                )
            }

            items(subjectLogs, key = { it.id }) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = LocalDate.ofEpochDay(log.epochDay).toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimaryDark
                            )
                            if (log.note.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = log.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondaryDark
                                )
                            }
                        }
                        Text(
                            text = if (log.isLocked) "${log.status.name} (LOCKED)" else log.status.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondaryDark
                        )
                    }
                }
            }
        }
    }

    if (showRetroConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRetroConfirmDialog = false },
            containerColor = SurfaceDark,
            title = { Text("Confirm Retroactive Entry?", color = TextPrimaryDark) },
            text = {
                Text(
                    text = "Save ${retroStatus.name} for ${subject.name} on $retroDate as LOCKED?",
                    color = TextSecondaryDark
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRetroConfirmDialog = false
                        val statusAtSave = retroStatus
                        val dateAtSave = retroDate
                        val saved = viewModel.logRetroactiveAttendance(
                            subjectId = subject.id,
                            epochDay = dateAtSave.toEpochDay(),
                            status = statusAtSave,
                            note = retroNote
                        )
                        retroFeedback = if (saved) {
                            retroNote = ""
                            "Saved locked ${statusAtSave.name} log for $dateAtSave."
                        } else {
                            "Blocked: Duplicate date or future date."
                        }
                    }
                ) {
                    Text("Confirm & Lock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRetroConfirmDialog = false }) {
                    Text("Cancel", color = TextSecondaryDark)
                }
            }
        )
    }

    if (showEditSubjectDialog) {
        EditSubjectDialog(
            subject = subject,
            onDismiss = { showEditSubjectDialog = false },
            onConfirm = { name, code, room, colorHex, targetPct, isLab ->
                viewModel.updateSubjectDetails(
                    subjectId = subject.id,
                    name = name,
                    code = code,
                    roomLocation = room,
                    colorHex = colorHex,
                    targetPercentage = targetPct,
                    isLab = isLab
                )
            }
        )
    }

    if (showDeleteSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteSubjectDialog = false },
            containerColor = SurfaceDark,
            title = { Text("Delete ${subject.name}?", color = TextPrimaryDark) },
            text = {
                Text(
                    text = "This removes the subject and its associated records.",
                    color = TextSecondaryDark
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteSubjectDialog = false
                        viewModel.deleteSubject(subject)
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSubjectDialog = false }) {
                    Text("Cancel", color = TextSecondaryDark)
                }
            }
        )
    }
}