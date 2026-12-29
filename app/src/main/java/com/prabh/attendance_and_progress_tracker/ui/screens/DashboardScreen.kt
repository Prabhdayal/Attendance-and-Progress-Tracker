package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.ui.components.AddSubjectDialog
import com.prabh.attendance_and_progress_tracker.ui.components.MorningCheckInDialog
import com.prabh.attendance_and_progress_tracker.ui.components.SubjectCard
import com.prabh.attendance_and_progress_tracker.ui.theme.AccentPrimary
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.WarningAmber
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: AttendanceViewModel,
    onSubjectClick: (Long) -> Unit = {},
    onOpenScheduleAndMst: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val showCheckInDialog by viewModel.showCheckInDialog.collectAsState()
    val checkInTimeMins by viewModel.checkInTimeMinutes.collectAsState()
    val checkInTimeoutMins by viewModel.checkInTimeoutMinutes.collectAsState()
    val use12HourClock by viewModel.use12HourClock.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showSemesterDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.timetableSlots, state.holidays) {
        viewModel.evaluateMorningCheckIn(onAutoAbsentNotification = onShowMessage)
    }

    val targetThreshold = remember(state.subjects) {
        if (state.subjects.isEmpty()) {
            75.0
        } else {
            state.subjects.minOf { it.subject.targetPercentage }
        }
    }
    val warningThreshold = (targetThreshold - 5.0).coerceAtLeast(0.0)

    val overallColor = when {
        state.overallPercentage >= targetThreshold -> SafeGreen
        state.overallPercentage >= warningThreshold -> WarningAmber
        else -> MaterialTheme.colorScheme.error
    }

    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Attendance Tracker",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundDark
                ),
                actions = {
                    TextButton(onClick = onOpenScheduleAndMst) {
                        Text("MST / Backup", color = AccentPrimary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onOpenCalendar) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Attendance Calendar",
                            tint = TextPrimaryDark
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = AccentPrimary,
                contentColor = TextPrimaryDark
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Subject"
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Overall Attendance",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondaryDark
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", state.overallPercentage)}%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = overallColor
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { showSemesterDialog = true }
                            ) {
                                Text(
                                    text = "Sem ${state.semesterNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimaryDark,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Text(
                            text = "Target: ${String.format(Locale.US, "%.1f", targetThreshold)}% • ${state.subjects.size} subject(s) tracked",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                    }
                }
            }

            if (state.subjects.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No subjects yet. Tap + to add your first subject.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondaryDark
                        )
                    }
                }
            } else {
                items(
                    items = state.subjects,
                    key = { it.subject.id }
                ) { item ->
                    SubjectCard(
                        item = item,
                        onMarkAttendance = { status: AttendanceStatus ->
                            if (!item.isLockedToday && item.latestStatusToday == null) {
                                viewModel.markAttendanceForToday(item.subject.id, status)
                            }
                        },
                        onOpenDetails = { onSubjectClick(item.subject.id) }
                    )
                }
            }
        }
    }

    if (showSemesterDialog) {
        AlertDialog(
            onDismissRequest = { showSemesterDialog = false },
            containerColor = SurfaceDark,
            title = {
                Text(
                    text = "Select Semester",
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..12).forEach { sem ->
                        val isSelected = sem == state.semesterNumber
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) {
                                AccentPrimary.copy(alpha = 0.2f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectSemester(sem)
                                    showSemesterDialog = false
                                }
                        ) {
                            Text(
                                text = "Semester $sem",
                                color = if (isSelected) AccentPrimary else TextPrimaryDark,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSemesterDialog = false }) {
                    Text("Close", color = AccentPrimary)
                }
            }
        )
    }

    if (showAddDialog) {
        AddSubjectDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, code, isLab, roomLocation ->
                viewModel.addSubject(
                    name = name,
                    code = code,
                    roomLocation = roomLocation,
                    isLab = isLab
                )
            }
        )
    }

    if (showCheckInDialog) {
        val todayDayOfWeek = LocalDate.now().dayOfWeek.value
        val todaySlots = state.timetableSlots.filter { it.dayOfWeek == todayDayOfWeek }
        val todaySlotsSummary = todaySlots.map { slot ->
            val subjectName = state.subjects.firstOrNull { it.subject.id == slot.subjectId }?.subject?.name ?: "Subject"
            val timeRange = formatSlotTimeRange(slot.startMinutesOfDay, slot.durationMinutes, use12HourClock)
            subjectName to timeRange
        }

        MorningCheckInDialog(
            onAttendingToday = { viewModel.confirmAttendingToday() },
            onMarkAllAbsent = {
                viewModel.markAllAbsentToday(onNotification = onShowMessage)
            },
            onDismiss = { viewModel.dismissCheckInDialog() },
            checkInTimeMinutes = checkInTimeMins,
            timeoutMinutes = checkInTimeoutMins,
            use12HourClock = use12HourClock,
            todaySlotsSummary = todaySlotsSummary
        )
    }
}