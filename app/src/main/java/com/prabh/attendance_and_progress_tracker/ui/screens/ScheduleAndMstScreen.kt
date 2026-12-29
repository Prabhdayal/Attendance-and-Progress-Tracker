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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.MstExamEntity
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val state by viewModel.uiState.collectAsState()
    val lunchWindowLabel by viewModel.lunchWindowLabel.collectAsState()

    var statusText by remember { mutableStateOf("") }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var isTransferring by remember { mutableStateOf(false) }

    var selectedSubjectId by remember {
        mutableLongStateOf(state.subjects.firstOrNull()?.subject?.id ?: 0L)
    }

    LaunchedEffect(state.subjects) {
        val ids = state.subjects.map { it.subject.id }
        if (ids.isEmpty()) {
            selectedSubjectId = 0L
        } else if (selectedSubjectId !in ids) {
            selectedSubjectId = ids.first()
        }
    }

    var editingExam by remember { mutableStateOf<MstExamEntity?>(null) }
    var examToDelete by remember { mutableStateOf<MstExamEntity?>(null) }

    // MST 2 is shown only after MST 1 has happened (scheduled on or before today) for the selected subject, or when editing an existing MST 2 exam
    val isEditingMst2 = editingExam?.mstNumber == 2
    val hasMst1Happened = remember(state.mstExams, selectedSubjectId) {
        val todayEpoch = LocalDate.now().toEpochDay()
        state.mstExams.any { exam ->
            exam.subjectId == selectedSubjectId &&
                    exam.mstNumber == 1 &&
                    exam.examEpochDay <= todayEpoch
        }
    }
    val canSelectMst2 = hasMst1Happened || isEditingMst2

    var mstNumber by remember { mutableIntStateOf(1) }
    LaunchedEffect(canSelectMst2) {
        if (!canSelectMst2 && mstNumber == 2) {
            mstNumber = 1
        }
    }

    var examDateInput by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var timeSlotInput by remember { mutableStateOf("01:45 PM - 02:30 PM") }

    val saveOrUpdateMstExamAction = {
        keyboardController?.hide()
        val parsedDate = runCatching { LocalDate.parse(examDateInput.trim()) }.getOrNull()
        if (parsedDate != null && selectedSubjectId != 0L) {
            val chosenMst = if (mstNumber == 2 && canSelectMst2) 2 else 1
            val currentEditing = editingExam
            if (currentEditing != null) {
                viewModel.updateMstExam(
                    currentEditing.copy(
                        subjectId = selectedSubjectId,
                        mstNumber = chosenMst,
                        examEpochDay = parsedDate.toEpochDay(),
                        timeSlotLabel = timeSlotInput.trim()
                    )
                )
                statusText = "MST $chosenMst updated for $parsedDate"
                onShowMessage("Updated MST exam.")
                editingExam = null
            } else {
                viewModel.addMstExam(
                    subjectId = selectedSubjectId,
                    mstNumber = chosenMst,
                    examEpochDay = parsedDate.toEpochDay(),
                    timeSlotLabel = timeSlotInput
                )
                statusText = "MST $chosenMst scheduled for $parsedDate"
                onShowMessage("Scheduled MST exam.")
            }
            examDateInput = LocalDate.now().plusDays(1).toString()
            timeSlotInput = "01:45 PM - 02:30 PM"
            mstNumber = 1
        } else {
            statusText = "Check date format (YYYY-MM-DD) and subject selection."
            onShowMessage("Check date format (YYYY-MM-DD) and subject selection.")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null || isTransferring) return@rememberLauncherForActivityResult
        scope.launch {
            isTransferring = true
            val exportResult = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = viewModel.buildBackupJson().toByteArray(Charsets.UTF_8)
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Unable to open output stream.")
                    stream.use { output ->
                        output.write(payload)
                        output.flush()
                    }
                }
            }
            isTransferring = false
            exportResult
                .onSuccess {
                    statusText = "Backup exported successfully."
                    onShowMessage("Exported JSON backup.")
                }
                .onFailure { err ->
                    val message = "Export failed: ${err.localizedMessage ?: "Unknown error"}"
                    statusText = message
                    onShowMessage(message)
                }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || isTransferring) return@rememberLauncherForActivityResult
        scope.launch {
            isTransferring = true
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: error("Unable to open input stream.")
                    stream.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    }
                }
            }
            isTransferring = false
            readResult
                .onSuccess { content ->
                    if (content.isNotBlank()) {
                        pendingRestoreJson = content
                    } else {
                        statusText = "Selected backup file is empty."
                        onShowMessage("Import failed: selected backup file is empty.")
                    }
                }
                .onFailure { err ->
                    val message = "Import failed: ${err.localizedMessage ?: "Unable to read file"}"
                    statusText = message
                    onShowMessage(message)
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
            // --- Lunch Break Editor ---
            item {
                val lunchWindow by viewModel.lunchWindow.collectAsState()
                val use12Hour by viewModel.use12HourClock.collectAsState()
                var lunchStartInput by remember(lunchWindow, use12Hour) {
                    mutableStateOf(formatSingleTime12Hour(lunchWindow.first, use12Hour))
                }
                var lunchEndInput by remember(lunchWindow, use12Hour) {
                    mutableStateOf(formatSingleTime12Hour(lunchWindow.second, use12Hour))
                }
                var lunchErrorText by remember { mutableStateOf<String?>(null) }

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
                            text = "Lunch Break Window",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = "Current: $lunchWindowLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = lunchStartInput,
                                onValueChange = { lunchStartInput = it },
                                label = { Text("Start (e.g. 01:35 PM)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = lunchEndInput,
                                onValueChange = { lunchEndInput = it },
                                label = { Text("End (e.g. 02:30 PM)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (lunchErrorText != null) {
                            Text(
                                text = lunchErrorText!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.setLunchWindow(815, 870)
                                    lunchErrorText = null
                                    onShowMessage("Reset lunch window to 01:35 PM – 02:30 PM")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reset Default")
                            }
                            Button(
                                onClick = {
                                    val startMins = parseTimeStringToMinutes(lunchStartInput, use12Hour)
                                    val endMins = parseTimeStringToMinutes(lunchEndInput, use12Hour)
                                    if (startMins != null && endMins != null && endMins > startMins) {
                                        viewModel.setLunchWindow(startMins, endMins)
                                        lunchErrorText = null
                                        onShowMessage("Updated lunch window.")
                                    } else {
                                        lunchErrorText = "Invalid time format or end time must be after start time."
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save Lunch")
                            }
                        }
                    }
                }
            }

            // --- Morning Check-In Settings ---
            item {
                val checkInEnabled by viewModel.checkInEnabled.collectAsState()
                val checkInTimeMins by viewModel.checkInTimeMinutes.collectAsState()
                val checkInTimeoutMins by viewModel.checkInTimeoutMinutes.collectAsState()
                val use12Hour by viewModel.use12HourClock.collectAsState()

                var enabledState by remember(checkInEnabled) { mutableStateOf(checkInEnabled) }
                var timeInput by remember(checkInTimeMins, use12Hour) {
                    mutableStateOf(formatSingleTime12Hour(checkInTimeMins, use12Hour))
                }
                var timeoutInput by remember(checkInTimeoutMins) {
                    mutableStateOf(checkInTimeoutMins.toString())
                }
                var checkInErrorText by remember { mutableStateOf<String?>(null) }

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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Morning Check-In",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimaryDark
                                )
                                Text(
                                    text = "Auto-mark absent if unanswered within timeout",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondaryDark
                                )
                            }
                            Switch(
                                checked = enabledState,
                                onCheckedChange = {
                                    enabledState = it
                                    viewModel.setCheckInEnabled(it)
                                    onShowMessage(if (it) "Morning check-in enabled." else "Morning check-in disabled.")
                                }
                            )
                        }

                        if (enabledState) {
                            Text(
                                text = "Current: ${formatSingleTime12Hour(checkInTimeMins, use12Hour)} • ${checkInTimeoutMins}-min timeout",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryDark
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = timeInput,
                                    onValueChange = { timeInput = it },
                                    label = { Text(if (use12Hour) "Time (e.g. 07:30 AM)" else "Time (e.g. 07:30)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = timeoutInput,
                                    onValueChange = { timeoutInput = it },
                                    label = { Text("Timeout (mins)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (checkInErrorText != null) {
                                Text(
                                    text = checkInErrorText!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.resetCheckInDefaults()
                                        checkInErrorText = null
                                        onShowMessage("Reset check-in settings to 07:30 AM, 20-min timeout.")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reset Default")
                                }
                                Button(
                                    onClick = {
                                        val timeMins = parseTimeStringToMinutes(timeInput, use12Hour)
                                        val timeout = timeoutInput.toIntOrNull()
                                        if (timeMins != null && timeout != null && timeout in 1..180) {
                                            viewModel.setCheckInTimeMinutes(timeMins)
                                            viewModel.setCheckInTimeoutMinutes(timeout)
                                            checkInErrorText = null
                                            onShowMessage("Updated check-in settings.")
                                        } else {
                                            checkInErrorText = "Invalid time format or timeout must be 1–180 minutes."
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Save Check-In")
                                }
                            }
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
                            text = if (editingExam != null) "Edit MST Exam" else "Add MST Exam Date & Time Slot",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = "Lunch break ($lunchWindowLabel) is bypassed for MST slots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )

                        if (state.subjects.isEmpty()) {
                            Text(
                                text = "No subjects available. Add a subject first to schedule MST exams.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = state.subjects,
                                    key = { it.subject.id }
                                ) { item ->
                                    FilterChip(
                                        selected = selectedSubjectId == item.subject.id,
                                        onClick = { selectedSubjectId = item.subject.id },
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
                                onDone = { saveOrUpdateMstExamAction() }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (editingExam != null) {
                                OutlinedButton(
                                    onClick = {
                                        editingExam = null
                                        examDateInput = LocalDate.now().plusDays(1).toString()
                                        timeSlotInput = "01:45 PM - 02:30 PM"
                                        mstNumber = 1
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel Edit")
                                }
                            }
                            Button(
                                onClick = saveOrUpdateMstExamAction,
                                modifier = Modifier.weight(1f),
                                enabled = state.subjects.isNotEmpty()
                            ) {
                                Text(if (editingExam != null) "Update MST Exam" else "Save MST Exam")
                            }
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
                        enabled = !isTransferring,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isTransferring) "Working..." else "Export JSON Backup to Phone Storage")
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf("application/json", "application/octet-stream", "text/*")
                            )
                        },
                        enabled = !isTransferring,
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    selectedSubjectId = exam.subjectId
                                    mstNumber = exam.mstNumber
                                    examDateInput = LocalDate.ofEpochDay(exam.examEpochDay).toString()
                                    timeSlotInput = exam.timeSlotLabel
                                    editingExam = exam
                                }
                            ) {
                                Text("Edit")
                            }
                            TextButton(
                                onClick = { examToDelete = exam }
                            ) {
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (examToDelete != null) {
        val exam = examToDelete!!
        AlertDialog(
            onDismissRequest = { examToDelete = null },
            containerColor = SurfaceDark,
            title = { Text("Delete MST Exam?", color = TextPrimaryDark) },
            text = { Text("Are you sure you want to delete this scheduled MST exam?", color = TextSecondaryDark) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMstExam(exam)
                        if (editingExam?.id == exam.id) {
                            editingExam = null
                            examDateInput = LocalDate.now().plusDays(1).toString()
                            timeSlotInput = "01:45 PM - 02:30 PM"
                            mstNumber = 1
                        }
                        examToDelete = null
                        onShowMessage("Deleted MST exam.")
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { examToDelete = null }) {
                    Text("Cancel", color = TextSecondaryDark)
                }
            }
        )
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { if (!isTransferring) pendingRestoreJson = null },
            containerColor = SurfaceDark,
            title = { Text("Restore Backup?", color = TextPrimaryDark) },
            text = {
                Text(
                    text = "This will replace current subjects, marks, timetable slots, MST exams, holidays, semester settings, and attendance logs with the selected JSON backup.",
                    color = TextSecondaryDark
                )
            },
            confirmButton = {
                Button(
                    enabled = !isTransferring,
                    onClick = {
                        val jsonToRestore = pendingRestoreJson.orEmpty()
                        isTransferring = true
                        viewModel.restoreFromJson(jsonToRestore) { res ->
                            isTransferring = false
                            pendingRestoreJson = null
                            val msg = res.fold(
                                onSuccess = { it },
                                onFailure = { "Restore failed: ${it.localizedMessage ?: "Invalid JSON"}" }
                            )
                            statusText = msg
                            onShowMessage(msg)
                        }
                    }
                ) {
                    Text(if (isTransferring) "Restoring..." else "Restore")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isTransferring,
                    onClick = { pendingRestoreJson = null }
                ) {
                    Text("Cancel", color = TextSecondaryDark)
                }
            }
        )
    }
}