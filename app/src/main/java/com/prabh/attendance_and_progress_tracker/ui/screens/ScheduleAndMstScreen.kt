package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.domain.SemesterType
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleAndMstScreen(
    viewModel: AttendanceViewModel,
    onOpenWeeklyGrid: () -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val state by viewModel.uiState.collectAsState()

    var semesterInput by remember(state.semesterType) {
        mutableStateOf(if (state.semesterType == SemesterType.EVEN) "2" else "1")
    }
    var statusText by remember { mutableStateOf("") }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    val parsedSemNumber = semesterInput.toIntOrNull()?.coerceAtLeast(1)
    val derivedSemesterType = parsedSemNumber?.let {
        if (it % 2 == 0) SemesterType.EVEN else SemesterType.ODD
    } ?: state.semesterType
    val derivedBonus = if (derivedSemesterType == SemesterType.EVEN) 6 else 4

    var selectedSubjectId by remember(state.subjects) {
        mutableLongStateOf(state.subjects.firstOrNull()?.subject?.id ?: 0L)
    }

    // MST 2 is shown only after MST 1 has happened (scheduled on or before today) for the selected subject
    val hasMst1Happened = remember(state.mstExams, selectedSubjectId) {
        val todayEpoch = LocalDate.now().toEpochDay()
        state.mstExams.any { exam ->
            exam.subjectId == selectedSubjectId &&
                    exam.mstNumber == 1 &&
                    exam.examEpochDay <= todayEpoch
        }
    }

    var mstNumber by remember { mutableIntStateOf(1) }
    LaunchedEffect(hasMst1Happened) {
        if (!hasMst1Happened && mstNumber == 2) {
            mstNumber = 1
        }
    }

    var examDateInput by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var timeSlotInput by remember { mutableStateOf("01:45 PM - 02:30 PM") }

    val applySemesterAction = {
        keyboardController?.hide()
        val semNum = semesterInput.toIntOrNull()?.coerceIn(1, 12)
        if (semNum != null) {
            val appliedType = viewModel.setSemesterNumber(semNum)
            val bonus = if (appliedType == SemesterType.EVEN) 6 else 4
            statusText = "Semester $semNum (${appliedType.name}) set — +$bonus lecture benefit active."
        } else {
            statusText = "Enter a valid semester number (e.g. 1, 2, 3, 4, 5...)."
        }
    }

    val saveMstExamAction = {
        keyboardController?.hide()
        val parsedDate = runCatching { LocalDate.parse(examDateInput.trim()) }.getOrNull()
        if (parsedDate != null && selectedSubjectId != 0L) {
            val chosenMst = if (mstNumber == 2 && hasMst1Happened) 2 else 1
            // MSTs can fall during lunch time, so no lunch check blocks saving
            viewModel.addMstExam(
                subjectId = selectedSubjectId,
                mstNumber = chosenMst,
                examEpochDay = parsedDate.toEpochDay(),
                timeSlotLabel = timeSlotInput
            )
            statusText = "MST $chosenMst scheduled for $parsedDate"
        } else {
            statusText = "Check date format (YYYY-MM-DD) and subject selection."
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(viewModel.buildBackupJson().toByteArray(Charsets.UTF_8))
            }
            statusText = "Backup exported successfully."
            onShowMessage("Exported JSON backup.")
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
            if (!content.isNullOrBlank()) {
                pendingRestoreJson = content
            } else {
                statusText = "Selected backup file is empty."
                onShowMessage("Import failed: selected backup file is empty.")
            }
        }

    }

    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "MST Schedule & Backup",
                        color = TextPrimaryDark,
                        fontWeight = FontWeight.Bold
                    )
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
            // --- Current Semester Number (1, 2, 3...) -> ODD (+4) / EVEN (+6) ---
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
                            text = "Current Semester",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = "Odd semesters (1, 3, 5...) add +4 lectures; Even semesters (2, 4, 6...) add +6 lectures on subject detail.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                        OutlinedTextField(
                            value = semesterInput,
                            onValueChange = { semesterInput = it.filter(Char::isDigit).take(2) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { applySemesterAction() }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Detected: ${derivedSemesterType.name} Semester → +$derivedBonus lecture benefit",
                            style = MaterialTheme.typography.bodySmall,
                            color = SafeGreen
                        )
                        Button(
                            onClick = applySemesterAction,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Semester")
                        }
                    }
                }
            }

            // --- MST Exam Scheduler (Lunch time allowed; MST 2 shown only after MST 1) ---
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
                            text = "Add MST Exam Date & Time Slot",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = "Lunch break (01:35 PM – 02:30 PM) is bypassed for MST slots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )

                        if (state.subjects.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.subjects.take(4).forEach { item ->
                                    FilterChip(
                                        selected = selectedSubjectId == item.subject.id,
                                        onClick = { selectedSubjectId = item.subject.id },
                                        label = { Text(item.subject.name.take(12)) }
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
                            if (hasMst1Happened) {
                                FilterChip(
                                    selected = mstNumber == 2,
                                    onClick = { mstNumber = 2 },
                                    label = { Text("MST 2") }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = examDateInput,
                            onValueChange = { examDateInput = it },
                            label = { Text("Exam Date (YYYY-MM-DD)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = timeSlotInput,
                            onValueChange = { timeSlotInput = it },
                            label = { Text("Time Slot") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { saveMstExamAction() }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = saveMstExamAction,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save MST Exam")
                        }
                    }
                }
            }

            // --- Export & Import Backup ---
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenWeeklyGrid,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Weekly Grid (Mon–Fri)")
                    }
                    OutlinedButton(
                        onClick = {
                            exportLauncher.launch("attendance_backup_${LocalDate.now()}.json")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Export JSON Backup to Phone Storage")
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Import & Restore JSON Backup")
                    }

                    if (statusText.isNotEmpty()) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = SafeGreen,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            // --- Scheduled MST List ---
            items(state.mstExams, key = { it.id }) { exam ->
                val subjectName = state.subjects.firstOrNull { it.subject.id == exam.subjectId }?.subject?.name
                    ?: "Subject #${exam.subjectId}"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "MST ${exam.mstNumber}: $subjectName",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = "${LocalDate.ofEpochDay(exam.examEpochDay)} • ${exam.timeSlotLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                    }
                }
            }
        }
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            containerColor = SurfaceDark,
            title = { Text("Restore Backup?", color = TextPrimaryDark) },
            text = {
                Text(
                    text = "This will import subjects, marks, timetable slots, MST exams, semester settings, and attendance logs from the selected JSON backup.",
                    color = TextSecondaryDark
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val jsonToRestore = pendingRestoreJson.orEmpty()
                        pendingRestoreJson = null
                        viewModel.restoreFromJson(jsonToRestore) { res ->
                            statusText = res.fold(
                                onSuccess = { it },
                                onFailure = { "Restore failed: ${it.localizedMessage ?: "Invalid JSON"}" }
                            )
                        }
                    }
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) {
                    Text("Cancel", color = TextSecondaryDark)
                }
            }
        )
    }
}