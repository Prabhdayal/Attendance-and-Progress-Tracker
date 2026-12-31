package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.ui.components.AddSubjectDialog
import com.prabh.attendance_and_progress_tracker.ui.components.MorningCheckInDialog
import com.prabh.attendance_and_progress_tracker.ui.components.SubjectCard
import com.prabh.attendance_and_progress_tracker.ui.theme.AccentPrimary
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.DangerRed
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceElevatedDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.WarningAmber
import com.prabh.attendance_and_progress_tracker.ui.theme.nextDistinctSubjectColorHex
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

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
    val checkInWindowExpired by viewModel.checkInWindowExpired.collectAsState()
    val checkInTimeMins by viewModel.checkInTimeMinutes.collectAsState()
    val checkInTimeoutMins by viewModel.checkInTimeoutMinutes.collectAsState()
    val use12HourClock by viewModel.use12HourClock.collectAsState()
    val mstMaxMarks by viewModel.mstMaxMarks.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showSemesterDialog by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }

    LaunchedEffect(state.isLoaded, state.subjects) {
        if (state.isLoaded) {
            viewModel.autoFixDuplicateDefaultColorsIfNeeded()
        }
    }

    LaunchedEffect(state.isLoaded, state.timetableSlots, state.holidays, state.mstExams) {
        if (state.isLoaded) {
            viewModel.evaluateMorningCheckIn(currentDate = today)
        }
    }

    val targetThreshold = remember(state.subjects) {
        if (state.subjects.isEmpty()) 75.0 else state.subjects.minOf { it.subject.targetPercentage }
    }
    val warningThreshold = (targetThreshold - 5.0).coerceAtLeast(0.0)

    val overallColor = when {
        state.overallPercentage >= targetThreshold -> SafeGreen
        state.overallPercentage >= warningThreshold -> WarningAmber
        else -> MaterialTheme.colorScheme.error
    }

    val mstTrackedItems = remember(state.subjects) {
        state.subjects.filter { !it.subject.isLab && it.subject.mst1Marks != null }
    }
    val suggestedNewSubjectColor = remember(state.subjects) {
        nextDistinctSubjectColorHex(state.subjects.map { it.subject.colorHex })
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark),
                actions = {
                    TextButton(onClick = onOpenScheduleAndMst) {
                        Text("Settings / MST", color = AccentPrimary)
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(60.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    progress = { (state.overallPercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxSize(),
                                    color = overallColor,
                                    trackColor = SurfaceElevatedDark,
                                    strokeWidth = 6.dp
                                )
                                Text(
                                    text = "${state.overallPercentage.roundToInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimaryDark
                                )
                            }
                            Column {
                                Text(
                                    text = "Overall Attendance",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimaryDark
                                )
                                Text(
                                    text = "Target: ${String.format(Locale.US, "%.1f", targetThreshold)}% • ${state.subjects.size} subject(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondaryDark
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { showSemesterDialog = true }
                        ) {
                            Text(
                                text = "Sem ${state.semesterNumber}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimaryDark,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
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

            // --- #20 & #21 Bottom MST 1 / MST 2 / Average Progress Tracker ---
            if (mstTrackedItems.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "MST Progress Tracker",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimaryDark
                                )
                                Text(
                                    text = "Out of ${String.format(Locale.US, "%.0f", mstMaxMarks)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondaryDark
                                )
                            }

                            mstTrackedItems.forEach { item ->
                                val s = item.subject
                                val m1 = s.mst1Marks ?: 0.0
                                val m2 = s.mst2Marks
                                val m1Ratio = (m1 / mstMaxMarks).toFloat().coerceIn(0f, 1f)
                                val m1Color = mstProgressColor(m1Ratio)

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSubjectClick(s.id) },
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(s.colorHex))
                                            )
                                            Text(
                                                text = s.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextPrimaryDark
                                            )
                                        }
                                        if (m2 != null) {
                                            val avg = (m1 + m2) / 2.0
                                            Text(
                                                text = "Avg: ${String.format(Locale.US, "%.1f", avg)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = mstProgressColor((avg / mstMaxMarks).toFloat().coerceIn(0f, 1f))
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "MST 1",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondaryDark
                                        )
                                        LinearProgressIndicator(
                                            progress = { m1Ratio },
                                            color = m1Color,
                                            trackColor = SurfaceElevatedDark,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1f", m1),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = m1Color
                                        )
                                    }

                                    if (m2 != null) {
                                        val m2Ratio = (m2 / mstMaxMarks).toFloat().coerceIn(0f, 1f)
                                        val m2Color = mstProgressColor(m2Ratio)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "MST 2",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondaryDark
                                            )
                                            LinearProgressIndicator(
                                                progress = { m2Ratio },
                                                color = m2Color,
                                                trackColor = SurfaceElevatedDark,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(8.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%.1f", m2),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = m2Color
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
            suggestedColorHex = suggestedNewSubjectColor,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, code, isLab, roomLocation, colorHex ->
                viewModel.addSubject(
                    name = name,
                    code = code,
                    roomLocation = roomLocation,
                    isLab = isLab,
                    colorHex = colorHex
                )
            }
        )
    }

    if (showCheckInDialog) {
        val todayDayOfWeek = today.dayOfWeek.value
        val todaySlotsSummary = remember(state.timetableSlots, state.subjects, use12HourClock, todayDayOfWeek) {
            state.timetableSlots
                .filter { it.dayOfWeek == todayDayOfWeek }
                .sortedBy { it.startMinutesOfDay }
                .map { slot ->
                    val subjectName = state.subjects.firstOrNull { it.subject.id == slot.subjectId }?.subject?.name ?: "Subject"
                    val timeRange = formatSlotTimeRange(slot.startMinutesOfDay, slot.durationMinutes, use12HourClock)
                    subjectName to timeRange
                }
        }

        MorningCheckInDialog(
            date = today,
            isWindowExpired = checkInWindowExpired,
            onAttendingToday = { viewModel.confirmAttendingToday(currentDate = today) },
            onMarkAllAbsent = {
                viewModel.markAllAbsentToday(currentDate = today, onNotification = onShowMessage)
            },
            onDismiss = { viewModel.dismissCheckInDialog(currentDate = today) },
            checkInTimeMinutes = checkInTimeMins,
            timeoutMinutes = checkInTimeoutMins,
            use12HourClock = use12HourClock,
            todaySlotsSummary = todaySlotsSummary
        )
    }
}

private fun mstProgressColor(ratio: Float): Color = when {
    ratio >= 0.75f -> SafeGreen
    ratio >= 0.50f -> WarningAmber
    else -> DangerRed
}
