package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.MstExamEntity
import com.prabh.attendance_and_progress_tracker.ui.components.AppDatePickerDialog
import com.prabh.attendance_and_progress_tracker.ui.components.DateSelectorField
import com.prabh.attendance_and_progress_tracker.ui.theme.AppTheme
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsScreen(
    viewModel: AttendanceViewModel,
    onShowMessage: (String) -> Unit = {}
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val state by viewModel.uiState.collectAsState()
    val lunchWindowLabel by viewModel.lunchWindowLabel.collectAsState()
    val mstDurationMinutes by viewModel.mstDurationMinutes.collectAsState()
    val mstSlotStarts by viewModel.mstSlotStarts.collectAsState()

    val slotLabels = remember(mstSlotStarts, mstDurationMinutes) {
        mstSlotStarts.mapIndexed { idx, startMins ->
            "Slot ${idx + 1} • ${formatSlotTimeRange(startMins, mstDurationMinutes, true)}"
        }
    }
    var selectedMstSlotIndex by rememberSaveable { mutableIntStateOf(0) }

    var selectedSubjectId by rememberSaveable {
        mutableLongStateOf(state.subjects.firstOrNull()?.subject?.id ?: 0L)
    }
    LaunchedEffect(state.subjects) {
        val ids = state.subjects.map { it.subject.id }
        if (ids.isEmpty()) selectedSubjectId = 0L
        else if (selectedSubjectId !in ids) selectedSubjectId = ids.first()
    }

    var editingExam by remember { mutableStateOf<MstExamEntity?>(null) }
    var examToDelete by remember { mutableStateOf<MstExamEntity?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val isEditingMst2 = editingExam?.mstNumber == 2
    val hasMst1Happened = remember(state.mstExams, selectedSubjectId, state.currentDate) {
        val todayEpoch = state.currentDate.toEpochDay()
        state.mstExams.any {
            it.subjectId == selectedSubjectId && it.mstNumber == 1 && it.examEpochDay <= todayEpoch
        }
    }
    val canSelectMst2 = hasMst1Happened || isEditingMst2

    var mstNumber by rememberSaveable { mutableIntStateOf(1) }
    LaunchedEffect(canSelectMst2) {
        if (!canSelectMst2 && mstNumber == 2) mstNumber = 1
    }

    var examDateEpochDay by rememberSaveable { mutableLongStateOf(state.currentDate.plusDays(1).toEpochDay()) }
    val selectedTimeSlotLabel = slotLabels.getOrElse(selectedMstSlotIndex) { slotLabels.firstOrNull().orEmpty() }
    var formMessage by remember { mutableStateOf("") }
    var isFormError by remember { mutableStateOf(false) }

    val selectedDate = remember(examDateEpochDay) { LocalDate.ofEpochDay(examDateEpochDay) }
    val subjectsById = remember(state.subjects) { state.subjects.associateBy { it.subject.id } }

    val saveOrUpdate = {
        keyboardController?.hide()
        if (selectedSubjectId == 0L) {
            formMessage = "Add a subject first."
            isFormError = true
            onShowMessage(formMessage)
        } else {
            val chosenMst = if (mstNumber == 2 && canSelectMst2) 2 else 1
            val currentEditing = editingExam
            val ok = if (currentEditing != null) {
                viewModel.updateMstExam(
                    currentEditing.copy(
                        subjectId = selectedSubjectId,
                        mstNumber = chosenMst,
                        examEpochDay = examDateEpochDay,
                        timeSlotLabel = selectedTimeSlotLabel
                    )
                )
            } else {
                viewModel.addMstExam(
                    subjectId = selectedSubjectId,
                    mstNumber = chosenMst,
                    examEpochDay = examDateEpochDay,
                    timeSlotLabel = selectedTimeSlotLabel
                )
            }
            if (ok) {
                val action = if (currentEditing != null) "updated" else "scheduled"
                formMessage = "MST $chosenMst $action for $selectedDate."
                isFormError = false
                onShowMessage(formMessage)
                editingExam = null
                examDateEpochDay = state.currentDate.plusDays(1).toEpochDay()
                selectedMstSlotIndex = 0
                mstNumber = 1
            } else {
                formMessage = "Duplicate blocked: MST $chosenMst already exists for this subject."
                isFormError = true
                onShowMessage(formMessage)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "MST Exams",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
                            text = if (editingExam != null) "Edit MST Exam" else "Schedule MST Exam",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Lunch break ($lunchWindowLabel) is bypassed for MST slots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (state.subjects.isEmpty()) {
                            Text(
                                text = "Add a subject on Home first to schedule MST exams.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.status.danger
                            )
                        } else {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(state.subjects, key = { it.subject.id }) { item ->
                                    FilterChip(
                                        selected = selectedSubjectId == item.subject.id,
                                        onClick = { selectedSubjectId = item.subject.id },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(item.subject.colorHex))
                                            )
                                        },
                                        label = { Text(item.subject.name) }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = mstNumber == 1,
                                onClick = { mstNumber = 1 },
                                label = { Text("MST 1") }
                            )
                            if (canSelectMst2) {
                                FilterChip(
                                    selected = mstNumber == 2,
                                    onClick = { mstNumber = 2 },
                                    label = { Text("MST 2") }
                                )
                            }
                        }

                        DateSelectorField(
                            label = "Exam Date",
                            value = selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")),
                            onClick = { showDatePicker = true },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Select MST Time Slot (configured in Settings)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            slotLabels.forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = selectedMstSlotIndex == idx,
                                    onClick = { selectedMstSlotIndex = idx },
                                    label = { Text(label) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        if (formMessage.isNotEmpty()) {
                            Text(
                                text = formMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isFormError) AppTheme.status.danger else AppTheme.status.safe
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (editingExam != null) {
                                OutlinedButton(
                                    onClick = {
                                        editingExam = null
                                        examDateEpochDay = state.currentDate.plusDays(1).toEpochDay()
                                        selectedMstSlotIndex = 0
                                        mstNumber = 1
                                        formMessage = ""
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("Cancel") }
                            }
                            Button(
                                onClick = saveOrUpdate,
                                enabled = state.subjects.isNotEmpty(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(if (editingExam != null) "Update MST" else "Save MST")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Scheduled Exams (${state.mstExams.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (state.mstExams.isEmpty()) {
                item {
                    Text(
                        text = "No MST exams scheduled yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.mstExams, key = { it.id }) { exam ->
                    val subject = subjectsById[exam.subjectId]?.subject
                    val subjectName = subject?.name ?: "Subject #${exam.subjectId}"
                    val examDate = LocalDate.ofEpochDay(exam.examEpochDay)
                    val isUpcoming = !examDate.isBefore(state.currentDate)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(subject?.colorHex ?: 0xFF4F8EF7))
                                )
                                Column {
                                    Text(
                                        text = "MST ${exam.mstNumber} • $subjectName",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$examDate • ${exam.timeSlotLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isUpcoming) AppTheme.status.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row {
                                TextButton(
                                    onClick = {
                                        selectedSubjectId = exam.subjectId
                                        mstNumber = exam.mstNumber
                                        examDateEpochDay = exam.examEpochDay
                                        val matchIdx = slotLabels.indexOfFirst { it == exam.timeSlotLabel }
                                        selectedMstSlotIndex = if (matchIdx >= 0) matchIdx else 0
                                        editingExam = exam
                                        formMessage = ""
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Edit") }
                                TextButton(
                                    onClick = { examToDelete = exam },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Delete", color = AppTheme.status.danger) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialDate = selectedDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                examDateEpochDay = picked.toEpochDay()
                showDatePicker = false
            }
        )
    }

    if (examToDelete != null) {
        val exam = examToDelete!!
        AlertDialog(
            onDismissRequest = { examToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete MST Exam?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "Remove this scheduled MST exam from your calendar and reminders?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMstExam(exam)
                        if (editingExam?.id == exam.id) {
                            editingExam = null
                            examDateEpochDay = state.currentDate.plusDays(1).toEpochDay()
                            selectedMstSlotIndex = 0
                            mstNumber = 1
                        }
                        examToDelete = null
                        formMessage = "Deleted MST exam."
                        isFormError = false
                        onShowMessage(formMessage)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { examToDelete = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
