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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.ui.components.AppTimePickerDialog
import com.prabh.attendance_and_progress_tracker.ui.components.TimeSelectorField
import com.prabh.attendance_and_progress_tracker.ui.theme.AppTheme
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsPickerTarget {
    LUNCH_START,
    LUNCH_END,
    CHECK_IN_TIME,
    MST_REMINDER_TIME,
    LAB_REMINDER_TIME,
    ASSIGNMENT_REMINDER_TIME,
    MST_SLOT_1,
    MST_SLOT_2,
    MST_SLOT_3
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: AttendanceViewModel,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsState()
    val lunchWindow by viewModel.lunchWindow.collectAsState()
    val lunchWindowLabel by viewModel.lunchWindowLabel.collectAsState()
    val use12Hour by viewModel.use12HourClock.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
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
    val quizMaxMarks by viewModel.quizMaxMarks.collectAsState()
    val assignmentMaxMarks by viewModel.assignmentMaxMarks.collectAsState()
    val lectureDurationMinutes by viewModel.lectureDurationMinutes.collectAsState()
    val mstDurationMinutes by viewModel.mstDurationMinutes.collectAsState()
    val mstSlotStarts by viewModel.mstSlotStarts.collectAsState()
    val tutesPerWeek by viewModel.tutesPerWeek.collectAsState()

    var activePickerTarget by remember { mutableStateOf<SettingsPickerTarget?>(null) }
    var pendingLunchStart by remember(lunchWindow) { mutableIntStateOf(lunchWindow.first) }
    var pendingLunchEnd by remember(lunchWindow) { mutableIntStateOf(lunchWindow.second) }
    var lunchError by remember { mutableStateOf<String?>(null) }

    var pendingCheckInTime by remember(checkInTimeMins) { mutableIntStateOf(checkInTimeMins) }
    var timeoutInput by rememberSaveable(checkInTimeoutMins) { mutableStateOf(checkInTimeoutMins.toString()) }
    var checkInError by remember { mutableStateOf<String?>(null) }

    var leadFirstInput by rememberSaveable(assignmentLeadFirst) { mutableStateOf(assignmentLeadFirst.toString()) }
    var leadSecondInput by rememberSaveable(assignmentLeadSecond) { mutableStateOf(assignmentLeadSecond.toString()) }
    var mstMaxInput by rememberSaveable(mstMaxMarks) { mutableStateOf(mstMaxMarks.toInt().toString()) }
    var quizMaxInput by rememberSaveable(quizMaxMarks) { mutableStateOf(quizMaxMarks.toInt().toString()) }
    var assignmentMaxInput by rememberSaveable(assignmentMaxMarks) { mutableStateOf(assignmentMaxMarks.toInt().toString()) }
    var lectureDurationInput by rememberSaveable(lectureDurationMinutes) { mutableStateOf(lectureDurationMinutes.toString()) }
    var mstDurationInput by rememberSaveable(mstDurationMinutes) { mutableStateOf(mstDurationMinutes.toString()) }
    var tutesPerWeekInput by rememberSaveable(tutesPerWeek) { mutableStateOf(tutesPerWeek.toString()) }

    var statusText by remember { mutableStateOf("") }
    var isStatusError by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var isTransferring by remember { mutableStateOf(false) }

    val overlappingSlotsCount = remember(state.timetableSlots, pendingLunchStart, pendingLunchEnd) {
        if (pendingLunchEnd > pendingLunchStart) viewModel.countSlotsOverlappingLunch(pendingLunchStart, pendingLunchEnd) else 0
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null || isTransferring) return@rememberLauncherForActivityResult
        scope.launch {
            isTransferring = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = viewModel.buildBackupJson().toByteArray(Charsets.UTF_8)
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Unable to open output stream.")
                    stream.use { out ->
                        out.write(payload)
                        out.flush()
                    }
                }
            }
            isTransferring = false
            result.onSuccess {
                statusText = "Backup exported successfully."
                isStatusError = false
                onShowMessage("Exported JSON backup.")
            }.onFailure { err ->
                statusText = "Export failed: ${err.localizedMessage ?: "Unknown error"}"
                isStatusError = true
                onShowMessage(statusText)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || isTransferring) return@rememberLauncherForActivityResult
        scope.launch {
            isTransferring = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: error("Unable to open input stream.")
                    stream.use { it.bufferedReader(Charsets.UTF_8).readText() }
                }
            }
            isTransferring = false
            result.onSuccess { content ->
                if (content.isNotBlank()) pendingRestoreJson = content
                else {
                    statusText = "Selected backup file is empty."
                    isStatusError = true
                    onShowMessage(statusText)
                }
            }.onFailure { err ->
                statusText = "Import failed: ${err.localizedMessage ?: "Unable to read file"}"
                isStatusError = true
                onShowMessage(statusText)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings & Backup",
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
            // --- Appearance (Dark / Light / System) ---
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
                            text = "Appearance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                AppPreferences.THEME_DARK to "Dark",
                                AppPreferences.THEME_LIGHT to "Light",
                                AppPreferences.THEME_SYSTEM to "System"
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text(
                            text = "Clock format is locked to 12-hour AM/PM.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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

            // --- Academic Settings (#23, #25, #27, #28, #39) ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Academic & Marks Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "4 attended tutes = 1 full lecture bonus",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = lectureDurationInput,
                                onValueChange = { raw -> lectureDurationInput = raw.filter(Char::isDigit).take(3) },
                                label = { Text("Lecture (min)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tutesPerWeekInput,
                                onValueChange = { raw -> tutesPerWeekInput = raw.filter(Char::isDigit).take(2) },
                                label = { Text("Tutes / week") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = mstMaxInput,
                                onValueChange = { raw -> mstMaxInput = raw.filter(Char::isDigit).take(3) },
                                label = { Text("MST Max") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = quizMaxInput,
                                onValueChange = { raw -> quizMaxInput = raw.filter(Char::isDigit).take(3) },
                                label = { Text("Quiz Max") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = assignmentMaxInput,
                                onValueChange = { raw -> assignmentMaxInput = raw.filter(Char::isDigit).take(3) },
                                label = { Text("Assign Max") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = mstDurationInput,
                            onValueChange = { raw -> mstDurationInput = raw.filter(Char::isDigit).take(3) },
                            label = { Text("MST Exam Duration (minutes, e.g. 90 = 1h 30m)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "MST Exam Time Slots",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val s1 = mstSlotStarts.getOrElse(0) { AppPreferences.DEFAULT_MST_SLOT_STARTS[0] }
                        val s2 = mstSlotStarts.getOrElse(1) { AppPreferences.DEFAULT_MST_SLOT_STARTS[1] }
                        val s3 = mstSlotStarts.getOrElse(2) { AppPreferences.DEFAULT_MST_SLOT_STARTS[2] }
                        TimeSelectorField(
                            label = "Slot 1 (${formatSlotTimeRange(s1, mstDurationMinutes, true)})",
                            value = formatSingleTime12Hour(s1, true),
                            onClick = { activePickerTarget = SettingsPickerTarget.MST_SLOT_1 }
                        )
                        TimeSelectorField(
                            label = "Slot 2 (${formatSlotTimeRange(s2, mstDurationMinutes, true)})",
                            value = formatSingleTime12Hour(s2, true),
                            onClick = { activePickerTarget = SettingsPickerTarget.MST_SLOT_2 }
                        )
                        TimeSelectorField(
                            label = "Slot 3 (${formatSlotTimeRange(s3, mstDurationMinutes, true)})",
                            value = formatSingleTime12Hour(s3, true),
                            onClick = { activePickerTarget = SettingsPickerTarget.MST_SLOT_3 }
                        )

                        Button(
                            onClick = {
                                val lecDur = lectureDurationInput.toIntOrNull()?.coerceIn(20, 180) ?: 55
                                val tutes = tutesPerWeekInput.toIntOrNull()?.coerceIn(0, 10) ?: 1
                                val mstMax = mstMaxInput.toDoubleOrNull()?.coerceIn(1.0, 200.0) ?: 20.0
                                val quizMax = quizMaxInput.toDoubleOrNull()?.coerceIn(1.0, 200.0) ?: 10.0
                                val assignMax = assignmentMaxInput.toDoubleOrNull()?.coerceIn(1.0, 200.0) ?: 10.0
                                val mstDur = mstDurationInput.toIntOrNull()?.coerceIn(30, 240) ?: 90
                                viewModel.setLectureDurationMinutes(lecDur)
                                viewModel.setTutesPerWeek(tutes)
                                viewModel.setMstMaxMarks(mstMax)
                                viewModel.setQuizMaxMarks(quizMax)
                                viewModel.setAssignmentMaxMarks(assignMax)
                                viewModel.setMstDurationMinutes(mstDur)
                                onShowMessage("Saved academic & MST settings.")
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("Save Academic Settings") }
                    }
                }
            }

            // --- Lunch Break Window ---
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
                        Text("Lunch Break Window", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Active: $lunchWindowLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimeSelectorField("Start", formatSingleTime12Hour(pendingLunchStart, use12Hour), { activePickerTarget = SettingsPickerTarget.LUNCH_START }, Modifier.weight(1f))
                            TimeSelectorField("End", formatSingleTime12Hour(pendingLunchEnd, use12Hour), { activePickerTarget = SettingsPickerTarget.LUNCH_END }, Modifier.weight(1f))
                        }
                        if (overlappingSlotsCount > 0) {
                            Text("Warning: $overlappingSlotsCount lecture slot(s) overlap this window.", style = MaterialTheme.typography.bodySmall, color = AppTheme.status.warning)
                        }
                        if (lunchError != null) {
                            Text(lunchError!!, style = MaterialTheme.typography.bodySmall, color = AppTheme.status.danger)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.setLunchWindow(DEFAULT_LUNCH_START_MINUTES, DEFAULT_LUNCH_END_MINUTES)
                                    lunchError = null
                                    onShowMessage("Reset lunch window to default.")
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Reset") }
                            Button(
                                onClick = {
                                    if (pendingLunchEnd > pendingLunchStart) {
                                        viewModel.setLunchWindow(pendingLunchStart, pendingLunchEnd)
                                        lunchError = null
                                        onShowMessage("Updated lunch window.")
                                    } else {
                                        lunchError = "End time must be after start time."
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Save Lunch") }
                        }
                    }
                }
            }

            // --- Morning Check-In ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Morning Check-In", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Skips weekends, holidays & MST days", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = checkInEnabled, onCheckedChange = { viewModel.setCheckInEnabled(it) })
                        }
                        if (checkInEnabled) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                TimeSelectorField("Time", formatSingleTime12Hour(pendingCheckInTime, use12Hour), { activePickerTarget = SettingsPickerTarget.CHECK_IN_TIME }, Modifier.weight(1f))
                                OutlinedTextField(
                                    value = timeoutInput,
                                    onValueChange = { raw -> timeoutInput = raw.filter(Char::isDigit).take(3) },
                                    label = { Text("Window (min)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (checkInError != null) {
                                Text(checkInError!!, style = MaterialTheme.typography.bodySmall, color = AppTheme.status.danger)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.resetCheckInDefaults()
                                        checkInError = null
                                        onShowMessage("Reset check-in settings to defaults.")
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("Reset") }
                                Button(
                                    onClick = {
                                        val timeout = timeoutInput.toIntOrNull()
                                        if (timeout != null && timeout in 1..180) {
                                            viewModel.setCheckInTimeMinutes(pendingCheckInTime)
                                            viewModel.setCheckInTimeoutMinutes(timeout)
                                            checkInError = null
                                            onShowMessage("Updated check-in settings.")
                                        } else {
                                            checkInError = "Timeout must be 1–180 minutes."
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("Save Check-In") }
                            }
                        }
                    }
                }
            }

            // --- Smart Reminders ---
            item {
                val hasNotifPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val canExactAlarm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Smart Reminders & Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Notifications: ${if (hasNotifPerm) "Allowed" else "Denied"} • Exact alarms: ${if (canExactAlarm) "Ready" else "Fallback"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasNotifPerm && canExactAlarm) AppTheme.status.safe else AppTheme.status.warning,
                                modifier = Modifier.weight(1f)
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canExactAlarm) {
                                TextButton(onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                        )
                                    }
                                }) { Text("Allow") }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Class Popups (-5m / +30m silent)", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                                Text("Skipped on weekends, holidays & MST days", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(checked = classRemindersEnabled, onCheckedChange = { viewModel.setClassRemindersEnabled(it) })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("MST Eve Reminder", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(checked = mstRemindersEnabled, onCheckedChange = { viewModel.setMstRemindersEnabled(it) })
                        }
                        if (mstRemindersEnabled) {
                            TimeSelectorField("MST Eve Time", formatSingleTime12Hour(mstReminderTimeMins, use12Hour), { activePickerTarget = SettingsPickerTarget.MST_REMINDER_TIME })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Lab Eve Practical File Reminder", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(checked = labRemindersEnabled, onCheckedChange = { viewModel.setLabRemindersEnabled(it) })
                        }
                        if (labRemindersEnabled) {
                            TimeSelectorField("Lab Eve Time", formatSingleTime12Hour(labReminderTimeMins, use12Hour), { activePickerTarget = SettingsPickerTarget.LAB_REMINDER_TIME })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Assignment Deadline Reminders", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(checked = assignmentRemindersEnabled, onCheckedChange = { viewModel.setAssignmentRemindersEnabled(it) })
                        }
                        if (assignmentRemindersEnabled) {
                            TimeSelectorField("Reminder Time", formatSingleTime12Hour(assignmentReminderTimeMins, use12Hour), { activePickerTarget = SettingsPickerTarget.ASSIGNMENT_REMINDER_TIME })
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    onShowMessage("Saved assignment lead days ($first & $second).")
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Save Lead Days") }
                        }
                    }
                }
            }

            // --- Backup & Restore ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Backup & Restore (JSON v4)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        OutlinedButton(
                            onClick = { exportLauncher.launch("attendance_backup_${state.currentDate}.json") },
                            enabled = !isTransferring,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text(if (isTransferring) "Working..." else "Export JSON Backup") }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/*")) },
                            enabled = !isTransferring,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("Import & Restore JSON Backup") }
                        if (statusText.isNotEmpty()) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isStatusError) AppTheme.status.danger else AppTheme.status.safe
                            )
                        }
                    }
                }
            }
        }
    }

    activePickerTarget?.let { target ->
        val initial = when (target) {
            SettingsPickerTarget.LUNCH_START -> pendingLunchStart
            SettingsPickerTarget.LUNCH_END -> pendingLunchEnd
            SettingsPickerTarget.CHECK_IN_TIME -> pendingCheckInTime
            SettingsPickerTarget.MST_REMINDER_TIME -> mstReminderTimeMins
            SettingsPickerTarget.LAB_REMINDER_TIME -> labReminderTimeMins
            SettingsPickerTarget.ASSIGNMENT_REMINDER_TIME -> assignmentReminderTimeMins
            SettingsPickerTarget.MST_SLOT_1 -> mstSlotStarts.getOrElse(0) { AppPreferences.DEFAULT_MST_SLOT_STARTS[0] }
            SettingsPickerTarget.MST_SLOT_2 -> mstSlotStarts.getOrElse(1) { AppPreferences.DEFAULT_MST_SLOT_STARTS[1] }
            SettingsPickerTarget.MST_SLOT_3 -> mstSlotStarts.getOrElse(2) { AppPreferences.DEFAULT_MST_SLOT_STARTS[2] }
        }
        val title = when (target) {
            SettingsPickerTarget.LUNCH_START -> "Select Lunch Start"
            SettingsPickerTarget.LUNCH_END -> "Select Lunch End"
            SettingsPickerTarget.CHECK_IN_TIME -> "Select Check-In Time"
            SettingsPickerTarget.MST_REMINDER_TIME -> "Select MST Eve Time"
            SettingsPickerTarget.LAB_REMINDER_TIME -> "Select Lab Eve Time"
            SettingsPickerTarget.ASSIGNMENT_REMINDER_TIME -> "Select Assignment Reminder Time"
            SettingsPickerTarget.MST_SLOT_1 -> "Select MST Slot 1 Start"
            SettingsPickerTarget.MST_SLOT_2 -> "Select MST Slot 2 Start"
            SettingsPickerTarget.MST_SLOT_3 -> "Select MST Slot 3 Start"
        }
        AppTimePickerDialog(
            title = title,
            initialMinutesOfDay = initial,
            is24Hour = false,
            onDismiss = { activePickerTarget = null },
            onConfirm = { picked ->
                when (target) {
                    SettingsPickerTarget.LUNCH_START -> pendingLunchStart = picked
                    SettingsPickerTarget.LUNCH_END -> pendingLunchEnd = picked
                    SettingsPickerTarget.CHECK_IN_TIME -> pendingCheckInTime = picked
                    SettingsPickerTarget.MST_REMINDER_TIME -> viewModel.setMstReminderTimeMinutes(picked)
                    SettingsPickerTarget.LAB_REMINDER_TIME -> viewModel.setLabReminderTimeMinutes(picked)
                    SettingsPickerTarget.ASSIGNMENT_REMINDER_TIME -> viewModel.setAssignmentReminderTimeMinutes(picked)
                    SettingsPickerTarget.MST_SLOT_1 -> viewModel.setMstSlotStart(0, picked)
                    SettingsPickerTarget.MST_SLOT_2 -> viewModel.setMstSlotStart(1, picked)
                    SettingsPickerTarget.MST_SLOT_3 -> viewModel.setMstSlotStart(2, picked)
                }
                lunchError = null
                checkInError = null
                activePickerTarget = null
            }
        )
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { if (!isTransferring) pendingRestoreJson = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restore Backup?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "Replace all subjects, marks, assignments, timetable slots, MST exams, holidays, settings, and attendance logs?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    enabled = !isTransferring,
                    onClick = {
                        val json = pendingRestoreJson.orEmpty()
                        isTransferring = true
                        viewModel.restoreFromJson(json) { res ->
                            isTransferring = false
                            pendingRestoreJson = null
                            res.fold(
                                onSuccess = { msg ->
                                    statusText = msg
                                    isStatusError = false
                                    onShowMessage(msg)
                                },
                                onFailure = { err ->
                                    statusText = "Restore failed: ${err.localizedMessage ?: "Invalid JSON"}"
                                    isStatusError = true
                                    onShowMessage(statusText)
                                }
                            )
                        }
                    }
                ) { Text(if (isTransferring) "Restoring..." else "Restore") }
            },
            dismissButton = {
                TextButton(enabled = !isTransferring, onClick = { pendingRestoreJson = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
