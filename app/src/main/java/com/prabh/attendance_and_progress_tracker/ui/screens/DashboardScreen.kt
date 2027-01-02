package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.ui.components.AddSubjectDialog
import com.prabh.attendance_and_progress_tracker.ui.components.MorningCheckInDialog
import com.prabh.attendance_and_progress_tracker.ui.components.SubjectCard
import com.prabh.attendance_and_progress_tracker.ui.theme.AppTheme
import com.prabh.attendance_and_progress_tracker.ui.theme.nextDistinctSubjectColorHex
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: AttendanceViewModel,
    onSubjectClick: (Long) -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onShowUndoMessage: (message: String, onUndo: () -> Unit) -> Unit = { msg, _ -> onShowMessage(msg) }
) {
    val statusColors = AppTheme.status
    val state by viewModel.uiState.collectAsState()
    val showCheckInDialog by viewModel.showCheckInDialog.collectAsState()
    val checkInWindowExpired by viewModel.checkInWindowExpired.collectAsState()
    val checkInTimeMins by viewModel.checkInTimeMinutes.collectAsState()
    val checkInTimeoutMins by viewModel.checkInTimeoutMinutes.collectAsState()
    val use12HourClock by viewModel.use12HourClock.collectAsState()
    val mstMaxMarks by viewModel.mstMaxMarks.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showSemesterDialog by remember { mutableStateOf(false) }
    val today = state.currentDate
    val todayEpochDay = today.toEpochDay()
    val todayDayOfWeek = today.dayOfWeek.value

    LaunchedEffect(state.isLoaded, state.subjects) {
        if (state.isLoaded) viewModel.autoFixDuplicateDefaultColorsIfNeeded()
    }

    LaunchedEffect(state.isLoaded, state.timetableSlots, state.holidays, state.mstExams, today) {
        if (state.isLoaded) viewModel.evaluateMorningCheckIn(currentDate = today)
    }

    val targetThreshold = remember(state.subjects) {
        if (state.subjects.isEmpty()) 75.0 else state.subjects.minOf { it.subject.targetPercentage }
    }
    val warningThreshold = (targetThreshold - 5.0).coerceAtLeast(0.0)
    val overallSummary = state.overallSummary
    val overallProgress by animateFloatAsState(
        targetValue = (overallSummary.percentage / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "overallProgress"
    )
    val overallColor = when {
        overallSummary.percentage >= targetThreshold -> statusColors.safe
        overallSummary.percentage >= warningThreshold -> statusColors.warning
        else -> statusColors.danger
    }
    val overallTip = when {
        overallSummary.conductedClasses == 0 -> "Log your first class to track progress."
        overallSummary.percentage >= targetThreshold -> "You can miss ${overallSummary.safeBunkClasses} class(es)."
        else -> "Attend the next ${overallSummary.classesNeededToTarget} class(es)."
    }

    val isTodayHoliday = remember(state.holidays, todayEpochDay) {
        state.holidays.any { it.epochDay == todayEpochDay }
    }
    val hasExamToday = remember(state.mstExams, todayEpochDay) {
        state.mstExams.any { it.examEpochDay == todayEpochDay }
    }
    val subjectsById = remember(state.subjects) {
        state.subjects.associateBy { it.subject.id }
    }
    val todaysOrderedSlots = remember(state.timetableSlots, todayDayOfWeek, isTodayHoliday) {
        if (isTodayHoliday) emptyList()
        else state.timetableSlots
            .filter { it.dayOfWeek == todayDayOfWeek }
            .sortedBy { it.startMinutesOfDay }
    }
    val mstTrackedItems = remember(state.subjects) {
        state.subjects.filter { !it.subject.isLab && it.subject.mst1Marks != null }
    }
    val suggestedNewSubjectColor = remember(state.subjects) {
        nextDistinctSubjectColorHex(state.subjects.map { it.subject.colorHex })
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Attendance Tracker",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    IconButton(onClick = onOpenCalendar) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Attendance Calendar",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Subject")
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
            // --- Overall Summary Card ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(68.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    progress = { overallProgress },
                                    modifier = Modifier.fillMaxSize(),
                                    color = overallColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeWidth = 6.dp
                                )
                                Text(
                                    text = "${overallSummary.percentage.roundToInt()}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Overall Attendance",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = overallTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = overallColor
                                )
                                Text(
                                    text = "Target: ${String.format(Locale.US, "%.1f", targetThreshold)}% • ${state.subjects.size} subject(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // --- Today's Classes Section ---
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = when {
                            isTodayHoliday -> "Today's Classes • Holiday"
                            hasExamToday -> "Today's Classes • MST Day"
                            else -> "Today's Classes (${todaysOrderedSlots.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (todaysOrderedSlots.isEmpty()) {
                        Text(
                            text = if (isTodayHoliday) "Enjoy your day off!" else "No classes scheduled for today.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(todaysOrderedSlots, key = { it.id }) { slot ->
                                val item = subjectsById[slot.subjectId]
                                val subject = item?.subject
                                val status = item?.latestStatusToday
                                val statusLabel = when (status) {
                                    AttendanceStatus.PRESENT -> "Present"
                                    AttendanceStatus.ABSENT -> "Absent"
                                    AttendanceStatus.CANCELLED -> "No class"
                                    null -> "Pending"
                                }
                                val pillColor = when (status) {
                                    AttendanceStatus.PRESENT -> statusColors.safe
                                    AttendanceStatus.ABSENT -> statusColors.danger
                                    AttendanceStatus.CANCELLED -> statusColors.warning
                                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Card(
                                    onClick = { onSubjectClick(slot.subjectId) },
                                    modifier = Modifier.width(164.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, Color(subject?.colorHex ?: 0xFF4F8EF7).copy(alpha = 0.5f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(subject?.colorHex ?: 0xFF4F8EF7))
                                            )
                                            Text(
                                                text = subject?.name ?: "Class",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = formatSingleTime12Hour(slot.startMinutesOfDay, use12HourClock),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Room ${slot.roomLocation.ifBlank { subject?.roomLocation.orEmpty() }.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = pillColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- Subjects ---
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(state.subjects, key = { it.subject.id }) { item ->
                    SubjectCard(
                        item = item,
                        onMarkAttendance = { status: AttendanceStatus ->
                            if (!item.isLockedToday && item.latestStatusToday == null) {
                                val saved = viewModel.markAttendanceForToday(
                                    subjectId = item.subject.id,
                                    status = status,
                                    epochDay = todayEpochDay
                                )
                                if (saved) {
                                    val label = if (status == AttendanceStatus.CANCELLED) "No class" else status.name.lowercase().replaceFirstChar { it.uppercase() }
                                    onShowUndoMessage("$label — ${item.subject.name}") {
                                        viewModel.undoRecentAttendance(item.subject.id, todayEpochDay)
                                    }
                                }
                            }
                        },
                        onOpenDetails = { onSubjectClick(item.subject.id) }
                    )
                }
            }

            // --- Bottom MST 1 / MST 2 / Average Progress Tracker ---
            if (mstTrackedItems.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Out of ${String.format(Locale.US, "%.0f", mstMaxMarks)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            mstTrackedItems.forEach { item ->
                                val s = item.subject
                                val m1 = s.mst1Marks ?: 0.0
                                val m2 = s.mst2Marks
                                val m1Ratio = (m1 / mstMaxMarks).toFloat().coerceIn(0f, 1f)
                                val m1Color = when {
                                    m1Ratio >= 0.75f -> statusColors.safe
                                    m1Ratio >= 0.50f -> statusColors.warning
                                    else -> statusColors.danger
                                }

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
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (m2 != null) {
                                            val avg = (m1 + m2) / 2.0
                                            val avgRatio = (avg / mstMaxMarks).toFloat().coerceIn(0f, 1f)
                                            val avgColor = when {
                                                avgRatio >= 0.75f -> statusColors.safe
                                                avgRatio >= 0.50f -> statusColors.warning
                                                else -> statusColors.danger
                                            }
                                            Text(
                                                text = "Avg: ${String.format(Locale.US, "%.1f", avg)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = avgColor
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("MST 1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        LinearProgressIndicator(
                                            progress = { m1Ratio },
                                            color = m1Color,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                        Text(String.format(Locale.US, "%.1f", m1), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = m1Color)
                                    }

                                    if (m2 != null) {
                                        val m2Ratio = (m2 / mstMaxMarks).toFloat().coerceIn(0f, 1f)
                                        val m2Color = when {
                                            m2Ratio >= 0.75f -> statusColors.safe
                                            m2Ratio >= 0.50f -> statusColors.warning
                                            else -> statusColors.danger
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text("MST 2", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            LinearProgressIndicator(
                                                progress = { m2Ratio },
                                                color = m2Color,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                                            )
                                            Text(String.format(Locale.US, "%.1f", m2), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = m2Color)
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
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Select Semester",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..12).forEach { sem ->
                        val isSelected = sem == state.semesterNumber
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectSemester(sem)
                                    showSemesterDialog = false
                                }
                        ) {
                            val typeLabel = if (sem % 2 == 0) "EVEN (+6)" else "ODD (+4)"
                            Text(
                                text = "Semester $sem • $typeLabel",
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSemesterDialog = false }) {
                    Text("Close", color = MaterialTheme.colorScheme.primary)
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
        val todaySlotsSummary = remember(todaysOrderedSlots, state.subjects, use12HourClock) {
            todaysOrderedSlots.map { slot ->
                val subjectName = subjectsById[slot.subjectId]?.subject?.name ?: "Subject"
                val timeRange = formatSlotTimeRange(slot.startMinutesOfDay, slot.durationMinutes, use12HourClock)
                subjectName to timeRange
            }
        }

        MorningCheckInDialog(
            date = today,
            isWindowExpired = checkInWindowExpired,
            onAttendingToday = { viewModel.confirmAttendingToday(currentDate = today) },
            onMarkAllAbsent = { viewModel.markAllAbsentToday(currentDate = today, onNotification = onShowMessage) },
            onDismiss = { viewModel.dismissCheckInDialog(currentDate = today) },
            checkInTimeMinutes = checkInTimeMins,
            timeoutMinutes = checkInTimeoutMins,
            use12HourClock = use12HourClock,
            todaySlotsSummary = todaySlotsSummary
        )
    }
}
