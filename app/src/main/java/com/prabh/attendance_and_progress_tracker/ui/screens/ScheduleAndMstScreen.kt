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
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val state by viewModel.uiState.collectAsState()
    val lunchWindow by viewModel.lunchWindow.collectAsState()

    var lunchStartHour by remember { mutableStateOf((lunchWindow.first / 60).toString()) }
    var lunchEndHour by remember { mutableStateOf((lunchWindow.second / 60).toString()) }
    var statusText by remember { mutableStateOf("") }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    var selectedSubjectId by remember(state.subjects) {
        mutableLongStateOf(state.subjects.firstOrNull()?.subject?.id ?: 0L)
    }
    var mstNumber by remember { mutableIntStateOf(1) }
    var examDateInput by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var timeSlotInput by remember { mutableStateOf("10:00 AM - 11:30 AM") }

    val saveLunchAction = {
        keyboardController?.hide()
        val s = (lunchStartHour.toIntOrNull() ?: 13).coerceIn(0, 22)
        val e = (lunchEndHour.toIntOrNull() ?: 14).coerceIn(s + 1, 23)
        viewModel.setLunchWindow(s * 60, e * 60)
        statusText = "Global lunch set to %02d:00 - %02d:00".format(s, e)
    }

    val saveMstExamAction = {
        keyboardController?.hide()
        val parsedDate = runCatching { LocalDate.parse(examDateInput.trim()) }.getOrNull()
        if (parsedDate != null && selectedSubjectId != 0L) {
            viewModel.addMstExam(
                subjectId = selectedSubjectId,
                mstNumber = mstNumber,
                examEpochDay = parsedDate.toEpochDay(),
                timeSlotLabel = timeSlotInput
            )
            statusText = "MST $mstNumber scheduled for $parsedDate"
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
            // --- Global Lunch Window ---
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
                            text = "Global Lunch Break (24h Hour)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = lunchStartHour,
                                onValueChange = { lunchStartHour = it.filter(Char::isDigit).take(2) },
                                label = { Text("Start Hour (e.g. 13)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = lunchEndHour,
                                onValueChange = { lunchEndHour = it.filter(Char::isDigit).take(2) },
                                label = { Text("End Hour (e.g. 14)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { saveLunchAction() }
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = saveLunchAction,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Global Lunch")
                        }
                    }
                }
            }

            // --- MST Exam Scheduler ---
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

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = mstNumber == 1,
                                onClick = { mstNumber = 1 },
                                label = { Text("MST 1") }
                            )
                            FilterChip(
                                selected = mstNumber == 2,
                                onClick = { mstNumber = 2 },
                                label = { Text("MST 2") }
                            )
                        }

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
                    text = "This will import subjects, marks, and attendance logs from the selected JSON backup.",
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