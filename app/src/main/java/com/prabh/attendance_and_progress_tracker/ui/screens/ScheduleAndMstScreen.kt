package com.prabh.attendance_and_progress_tracker.ui.screens

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.AccessTime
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.MstExamEntity
import com.prabh.attendance_and_progress_tracker.ui.theme.BorderSubtleDark
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.DangerRed
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceElevatedDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.WarningAmber
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class ActiveTimePickerTarget {
    LUNCH_START,
    LUNCH_END,
    CHECK_IN_TIME,
    MST_REMINDER_TIME,
    LAB_REMINDER_TIME,
    ASSIGNMENT_REMINDER_TIME
}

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
    val lunchWindow by viewModel.lunchWindow.collectAsState()
    val lunchWindowLabel by viewModel.lunchWindowLabel.collectAsState()
    val use12Hour by viewModel.use12HourClock.collectAsState()
    val checkInEnabled by viewModel.checkInEnabled.collectAsState()
    val checkInTimeMins by viewModel.checkInTimeMinutes.collectAsState()
    val checkInTimeoutMins by viewModel.checkInTimeoutMinutes.collectAsState()
    val classRemindersEnabled by viewModel.classRemindersEnabled.collectAsState()
    val mstRemindersEnabled by viewModel.mstRemindersEnabled.collectAsState()
    val mstReminderTimeMins by viewModel.mstReminderTimeMinutes.collectAsState()
    val labRemindersEnabled by viewModel.labRemindersEnabled.collectAsState()
    val labReminderTimeMins by viewModel.labReminderTimeMinutes.collectAsState()
    val assignmentRemindersEnabled by viewModel.assignmentRemindersEnabled.collectAsState()
    val assignmentReminderTimeMins by viewModel.assignmentReminderTimeMinutes.collectAsState()
    val assignmentLeadFirst by viewModel.assignmentLeadDaysFirst.collectAsState()
    val assignmentLeadSecond by viewModel.assignmentLeadDaysSecond.collectAsState()
    val mstMaxMarks by viewModel.mstMaxMarks.collectAsState()

    val defaultMstTimeSlot = remember(lunchWindow, use12Hour) {
        formatLunchWindow(lunchWindow.first, lunchWindow.second, use12Hour)
    }

    var statusText by remember { mutableStateOf("") }
    var isStatusError by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var isTransferring by remember { mutableStateOf(false) }
    var activePickerTarget by remember { mutableStateOf<ActiveTimePickerTarget?>(null) }

    var pendingLunchStart by remember(lunchWindow) { mutableIntStateOf(lunchWindow.first) }
    var pendingLunchEnd by remember(lunchWindow) { mutableIntStateOf(lunchWindow.second) }
    var lunchErrorText by remember { mutableStateOf<String?>(null) }

    var pendingCheckInTime by remember(checkInTimeMins) { mutableIntStateOf(checkInTimeMins) }
    var timeoutInput by remember(checkInTimeoutMins) { mutableStateOf(checkInTimeoutMins.toString()) }
    var checkInErrorText by remember { mutableStateOf<String?>(null) }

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
    var timeSlotInput by remember(defaultMstTimeSlot) {
        mutableStateOf(editingExam?.timeSlotLabel ?: defaultMstTimeSlot)
    }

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
                statusText = "MST $chosenMst updated for $parsedDate."
                isStatusError = false
                onShowMessage("Updated MST exam.")
                editingExam = null
            } else {
                viewModel.addMstExam(
                    subjectId = selectedSubjectId,
                    mstNumber = chosenMst,
                    examEpochDay = parsedDate.toEpochDay(),
                    timeSlotLabel = timeSlotInput
                )
                statusText = "MST $chosenMst scheduled for $parsedDate."
                isStatusError = false
                onShowMessage("Scheduled MST exam.")
            }
            examDateInput = LocalDate.now().plusDays(1).toString()
            timeSlotInput = defaultMstTimeSlot
            mstNumber = 1
        } else {
            val msg = "Check date format (YYYY-MM-DD) and subject selection."
            statusText = msg
            isStatusError = true
            onShowMessage(msg)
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
                    isStatusError = false
                    onShowMessage("Exported JSON backup.")
                }
                .onFailure { err ->
                    val message = "Export failed: ${err.localizedMessage ?: "Unknown error"}"
                    statusText = message
                    isStatusError = true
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
                        isStatusError = true
                        onShowMessage("Import failed: selected backup file is empty.")
                    }
                }
                .onFailure { err ->
                    val message = "Import failed: ${err.localizedMessage ?: "Unable to read file"}"
                    statusText = message
                    isStatusError = true
                    onShowMessage(message)
                }
        }
    }

    val subjectsById = remember(state.subjects) {
        state.subjects.associateBy { it.subject.id }
    }
    val overlappingSlotsCount = remember(state.timetableSlots, pendingLunchStart, pendingLunchEnd) {
        if (pendingLunchEnd > pendingLunchStart) {
            viewModel.countSlotsOverlappingLunch(pendingLunchStart, pendingLunchEnd)
        } else {
            0
        }
    }

    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Schedule, Settings & Backup",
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- Lunch Break Editor ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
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
                            text = "Active: $lunchWindowLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TimeSelectorField(
                                label = "Start",
                                value = formatSingleTime12Hour(pendingLunchStart, use12Hour),
                                onClick = { activePickerTarget = ActiveTimePickerTarget.LUNCH_START },
                                modifier = Modifier.weight(1f)
                            )
                            TimeSelectorField(
                                label = "End",
                                value = formatSingleTime12Hour(pendingLunchEnd, use12Hour),
                                onClick = { activePickerTarget = ActiveTimePickerTarget.LUNCH_END },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (overlappingSlotsCount > 0) {
                            Text(
                                text = "Warning: $overlappingSlotsCount existing lecture slot(s) overlap this lunch window.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningAmber
                            )
                        }

                        if (lunchErrorText != null) {
                            Text(
                                text = lunchErrorText!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.setLunchWindow(
                                        DEFAULT_LUNCH_START_MINUTES,
                                        DEFAULT_LUNCH_END_MINUTES
                                    )
                                    lunchErrorText = null
                                    val defaultLabel = formatLunchWindow(
                                        DEFAULT_LUNCH_START_MINUTES,
                                        DEFAULT_LUNCH_END_MINUTES,
                                        use12Hour
                                    )
                                    onShowMessage("Reset lunch window to $defaultLabel")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Reset")
                            }
                            Button(
                                onClick = {
                                    if (pendingLunchEnd > pendingLunchStart) {
                                        viewModel.setLunchWindow(pendingLunchStart, pendingLunchEnd)
                                        lunchErrorText = null
                                        val msg = if (overlappingSlotsCount > 0) {
                                            "Saved lunch window ($overlappingSlotsCount overlapping slot(s))."
                                        } else {
                                            "Updated lunch window."
                                        }
                                        onShowMessage(msg)
                                    } else {
                                        lunchErrorText = "End time must be after start time."
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Save Lunch")
                            }
                        }
                    }
                }
            }

            // --- Morning Check-In Settings ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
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
                                    text = "Prompts on weekdays with classes (skips holidays & MST days)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondaryDark
                                )
                            }
                            Switch(
                                checked = checkInEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setCheckInEnabled(enabled)
                                    onShowMessage(
                                        if (enabled) "Morning check-in enabled." else "Morning check-in disabled."
                                    )
                                }
                            )
                        }

                        if (checkInEnabled) {
                            Text(
                                text = "Current: ${formatSingleTime12Hour(checkInTimeMins, use12Hour)} • ${checkInTimeoutMins}-min window",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryDark
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TimeSelectorField(
                                    label = "Check-In Time",
                                    value = formatSingleTime12Hour(pendingCheckInTime, use12Hour),
                                    onClick = { activePickerTarget = ActiveTimePickerTarget.CHECK_IN_TIME },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = timeoutInput,
                                    onValueChange = { raw -> timeoutInput = raw.filter(Char::isDigit).take(3) },
                                    label = { Text("Window (min)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (checkInErrorText != null) {
                                Text(
                                    text = checkInErrorText!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DangerRed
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
                                        onShowMessage("Reset check-in settings to defaults.")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Reset")
                                }
                                Button(
                                    onClick = {
                                        val timeout = timeoutInput.toIntOrNull()
                                        if (timeout != null && timeout in 1..180) {
                                            viewModel.setCheckInTimeMinutes(pendingCheckInTime)
                                            viewModel.setCheckInTimeoutMinutes(timeout)
                                            checkInErrorText = null
                                            onShowMessage("Updated check-in settings.")
                                        } else {
                                            checkInErrorText = "Timeout must be 1–180 minutes."
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Save Check-In")
                                }
                            }
                        }
                    }
                }
            }

            // --- Smart Reminders & Permissions Card (#5, #6, #11, #15, #16, #20) ---
            item {
                val hasNotifPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val canExactAlarm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

                var leadFirstInput by remember(assignmentLeadFirst) { mutableStateOf(assignmentLeadFirst.toString()) }
                var leadSecondInput by remember(assignmentLeadSecond) { mutableStateOf(assignmentLeadSecond.toString()) }
                var mstMaxInput by remember(mstMaxMarks) { mutableStateOf(mstMaxMarks.toInt().toString()) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Smart Reminders & Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Notifications: ${if (hasNotifPerm) "Allowed" else "Denied"} • Exact alarms: ${if (canExactAlarm) "Ready" else "Fallback"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasNotifPerm && canExactAlarm) SafeGreen else WarningAmber,
                                modifier = Modifier.weight(1f)
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canExactAlarm) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                    data = Uri.parse("package:${context.packageName}")
                                                }
                                            )
                                        }
                                    }
                                ) { Text("Allow") }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Class Popups (-5m / +30m silent)", color = TextPrimaryDark, style = MaterialTheme.typography.bodyMedium)
                                Text("Auto-skipped on weekends, holidays & MST days", color = TextSecondaryDark, style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(
                                checked = classRemindersEnabled,
                                onCheckedChange = { viewModel.setClassRemindersEnabled(it) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("MST Eve Reminder", color = TextPrimaryDark, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = mstRemindersEnabled,
                                onCheckedChange = { viewModel.setMstRemindersEnabled(it) }
                            )
                        }
                        if (mstRemindersEnabled) {
                            TimeSelectorField(
                                label = "MST Eve Time",
                                value = formatSingleTime12Hour(mstReminderTimeMins, use12Hour),
                                onClick = { activePickerTarget = ActiveTimePickerTarget.MST_REMINDER_TIME }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Lab Eve Practical File Reminder", color = TextPrimaryDark, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = labRemindersEnabled,
                                onCheckedChange = { viewModel.setLabRemindersEnabled(it) }
                            )
                        }
                        if (labRemindersEnabled) {
                            TimeSelectorField(
                                label = "Lab Eve Time",
                                value = formatSingleTime12Hour(labReminderTimeMins, use12Hour),
                                onClick = { activePickerTarget = ActiveTimePickerTarget.LAB_REMINDER_TIME }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Assignment Deadline Reminders", color = TextPrimaryDark, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = assignmentRemindersEnabled,
                                onCheckedChange = { viewModel.setAssignmentRemindersEnabled(it) }
                            )
                        }
                        if (assignmentRemindersEnabled) {
                            TimeSelectorField(
                                label = "Assignment Reminder Time",
                                value = formatSingleTime12Hour(assignmentReminderTimeMins, use12Hour),
                                onClick = { activePickerTarget = ActiveTimePickerTarget.ASSIGNMENT_REMINDER_TIME }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = leadFirstInput,
                                    onValueChange = { raw -> leadFirstInput = raw.filter(Char::isDigit).take(2) },
                                    label = { Text("1st Lead (days)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = leadSecondInput,
                                    onValueChange = { raw -> leadSecondInput = raw.filter(Char::isDigit).take(2) },
                                    label = { Text("2nd Lead (days)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    val first = leadFirstInput.toIntOrNull()?.coerceIn(1, 30) ?: 3
                                    val second = leadSecondInput.toIntOrNull()?.coerceIn(1, 30) ?: 1
                                    viewModel.setAssignmentLeadDays(first, second)
                                    onShowMessage("Saved assignment lead days ($first & $second days before).")
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Save Assignment Reminder Days")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = mstMaxInput,
                                onValueChange = { raw -> mstMaxInput = raw.filter(Char::isDigit).take(3) },
                                label = { Text("MST Max Marks") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val parsed = mstMaxInput.toDoubleOrNull()?.coerceIn(1.0, 200.0) ?: 20.0
                                    viewModel.setMstMaxMarks(parsed)
                                    onShowMessage("Updated MST max marks to ${parsed.toInt()}.")
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Save") }
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.assignUniqueColorsToSubjects()
                                onShowMessage("Assigned unique colors to all subjects.")
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("Re-assign Unique Subject Dot Colors")
                        }
                    }
                }
            }

            // --- MST Exam Scheduler ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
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
                                color = DangerRed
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
                                        timeSlotInput = defaultMstTimeSlot
                                        mstNumber = 1
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Cancel Edit")
                                }
                            }
                            Button(
                                onClick = saveOrUpdateMstExamAction,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                enabled = state.subjects.isNotEmpty()
                            ) {
                                Text(if (editingExam != null) "Update MST" else "Save MST Exam")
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Open Weekly Grid (Mon–Fri)")
                    }
                    OutlinedButton(
                        onClick = {
                            exportLauncher.launch("attendance_backup_${LocalDate.now()}.json")
                        },
                        enabled = !isTransferring,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Import & Restore JSON Backup")
                    }

                    if (statusText.isNotEmpty()) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isStatusError) DangerRed else SafeGreen,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            // --- Scheduled MST List ---
            items(state.mstExams, key = { it.id }) { exam ->
                val subjectName = subjectsById[exam.subjectId]?.subject?.name
                    ?: "Subject #${exam.subjectId}"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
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
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Edit")
                            }
                            TextButton(
                                onClick = { examToDelete = exam },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Delete", color = DangerRed)
                            }
                        }
                    }
                }
            }
        }
    }

    activePickerTarget?.let { target ->
        val initialMinutes = when (target) {
            ActiveTimePickerTarget.LUNCH_START -> pendingLunchStart
            ActiveTimePickerTarget.LUNCH_END -> pendingLunchEnd
            ActiveTimePickerTarget.CHECK_IN_TIME -> pendingCheckInTime
            ActiveTimePickerTarget.MST_REMINDER_TIME -> mstReminderTimeMins
            ActiveTimePickerTarget.LAB_REMINDER_TIME -> labReminderTimeMins
            ActiveTimePickerTarget.ASSIGNMENT_REMINDER_TIME -> assignmentReminderTimeMins
        }
        val title = when (target) {
            ActiveTimePickerTarget.LUNCH_START -> "Select Lunch Start"
            ActiveTimePickerTarget.LUNCH_END -> "Select Lunch End"
            ActiveTimePickerTarget.CHECK_IN_TIME -> "Select Check-In Time"
            ActiveTimePickerTarget.MST_REMINDER_TIME -> "Select MST Eve Time"
            ActiveTimePickerTarget.LAB_REMINDER_TIME -> "Select Lab Eve Time"
            ActiveTimePickerTarget.ASSIGNMENT_REMINDER_TIME -> "Select Assignment Reminder Time"
        }
        val pickerState = rememberTimePickerState(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            is24Hour = !use12Hour
        )
        AlertDialog(
            onDismissRequest = { activePickerTarget = null },
            containerColor = SurfaceDark,
            title = { Text(title, color = TextPrimaryDark, fontWeight = FontWeight.SemiBold) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                Button(
                    onClick = {
                        val picked = pickerState.hour * 60 + pickerState.minute
                        when (target) {
                            ActiveTimePickerTarget.LUNCH_START -> pendingLunchStart = picked
                            ActiveTimePickerTarget.LUNCH_END -> pendingLunchEnd = picked
                            ActiveTimePickerTarget.CHECK_IN_TIME -> pendingCheckInTime = picked
                            ActiveTimePickerTarget.MST_REMINDER_TIME -> viewModel.setMstReminderTimeMinutes(picked)
                            ActiveTimePickerTarget.LAB_REMINDER_TIME -> viewModel.setLabReminderTimeMinutes(picked)
                            ActiveTimePickerTarget.ASSIGNMENT_REMINDER_TIME -> viewModel.setAssignmentReminderTimeMinutes(picked)
                        }
                        lunchErrorText = null
                        checkInErrorText = null
                        activePickerTarget = null
                    }
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { activePickerTarget = null }) {
                    Text("Cancel", color = TextSecondaryDark)
                }
            }
        )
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
                            timeSlotInput = defaultMstTimeSlot
                            mstNumber = 1
                        }
                        examToDelete = null
                        statusText = "Deleted MST exam."
                        isStatusError = false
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
                            res.fold(
                                onSuccess = { msg ->
                                    statusText = msg
                                    isStatusError = false
                                    onShowMessage(msg)
                                },
                                onFailure = { err ->
                                    val msg = "Restore failed: ${err.localizedMessage ?: "Invalid JSON"}"
                                    statusText = msg
                                    isStatusError = true
                                    onShowMessage(msg)
                                }
                            )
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

@Composable
private fun TimeSelectorField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = SurfaceElevatedDark,
        border = BorderStroke(1.dp, BorderSubtleDark),
        modifier = modifier.heightIn(min = 56.dp)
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
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryDark
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryDark
                )
            }
            Icon(
                imageVector = Icons.Default.AccessTime,
                contentDescription = "Pick $label time",
                tint = TextSecondaryDark
            )
        }
    }
}
