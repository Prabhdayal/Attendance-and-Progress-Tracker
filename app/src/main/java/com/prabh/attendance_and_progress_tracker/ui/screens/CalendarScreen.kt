package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.prabh.attendance_and_progress_tracker.ui.theme.AccentPrimary
import com.prabh.attendance_and_progress_tracker.ui.theme.AppTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.DangerRed
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceElevatedDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.WarningAmber
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: AttendanceViewModel,
    onBack: () -> Unit,
    deviceHolidayEpochDays: Set<Long> = emptySet(),
    currentMonth: YearMonth = YearMonth.now(),
    onMonthChange: (YearMonth) -> Unit = {},
    onRequestCalendarSync: (YearMonth) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    val subjectsById = remember(state.subjects) {
        state.subjects.associateBy { it.subject.id }
    }
    val slotsByDay = remember(state.timetableSlots) {
        state.timetableSlots.groupBy { it.dayOfWeek }
    }
    val customHolidayDays = remember(state.holidays) {
        state.holidays.map { it.epochDay }.toSet()
    }
    val allHolidayDays = remember(customHolidayDays, deviceHolidayEpochDays) {
        customHolidayDays + deviceHolidayEpochDays
    }

    val firstDayOfMonth = currentMonth.atDay(1)
    val daysInMonth = currentMonth.lengthOfMonth()
    // Mon = 0 .. Sun = 6
    val leadingEmptyCells = firstDayOfMonth.dayOfWeek.value - 1
    val totalCells = ((leadingEmptyCells + daysInMonth + 6) / 7) * 7

    val selectedEpochDay = selectedDate.toEpochDay()
    val selectedDayOfWeek = selectedDate.dayOfWeek.value // 1=Mon..7=Sun
    val selectedSlots = remember(slotsByDay, selectedDayOfWeek) {
        slotsByDay[selectedDayOfWeek].orEmpty().sortedBy { it.lectureNumber }
    }
    val logsForSelectedDay = remember(state.allLogs, selectedEpochDay) {
        state.allLogs
            .filter { it.epochDay == selectedEpochDay }
            .associateBy { it.subjectId }
    }
    val isSelectedHoliday = selectedEpochDay in allHolidayDays
    val selectedHolidayLabel = state.holidays
        .firstOrNull { it.epochDay == selectedEpochDay }
        ?.label
        ?: if (selectedEpochDay in deviceHolidayEpochDays) "Device Calendar Holiday" else null

    var showHolidayDialog by remember { mutableStateOf(false) }
    var holidayInputLabel by remember { mutableStateOf("Holiday") }
    val isCustomHoliday = selectedEpochDay in customHolidayDays
    val existingHoliday = state.holidays.firstOrNull { it.epochDay == selectedEpochDay }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text("Attendance Calendar", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Month Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onMonthChange(currentMonth.minusMonths(1)) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Month",
                            tint = TextPrimaryDark
                        )
                    }
                    Text(
                        text = "${currentMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${currentMonth.year}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                    IconButton(onClick = { onMonthChange(currentMonth.plusMonths(1)) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Month",
                            tint = TextPrimaryDark
                        )
                    }
                }
            }

            // Weekday Labels (Sat & Sun in Red)
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (idx >= 5) DangerRed else TextSecondaryDark
                        )
                    }
                }
            }

            // Calendar Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (weekStart in 0 until totalCells step 7) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (dayOffset in 0 until 7) {
                                val cellIndex = weekStart + dayOffset
                                val dayNum = cellIndex - leadingEmptyCells + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val date = currentMonth.atDay(dayNum)
                                    val epochDay = date.toEpochDay()
                                    val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY ||
                                            date.dayOfWeek == DayOfWeek.SUNDAY
                                    val isSelected = date == selectedDate
                                    val isHoliday = epochDay in allHolidayDays

                                    val subjectColors = slotsByDay[date.dayOfWeek.value]
                                        .orEmpty()
                                        .mapNotNull { subjectsById[it.subjectId]?.subject?.colorHex }
                                        .distinct()

                                    val ringColor = when {
                                        isHoliday -> WarningAmber
                                        subjectColors.isNotEmpty() -> Color(subjectColors.first())
                                        else -> Color.Transparent
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> SurfaceElevatedDark
                                                    isHoliday -> WarningAmber.copy(alpha = 0.14f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (ringColor != Color.Transparent) 2.dp else 0.dp,
                                                color = ringColor,
                                                shape = CircleShape
                                            )
                                            .clickable { selectedDate = date }
                                            .semantics {
                                                contentDescription = buildString {
                                                    append(date.toString())
                                                    if (isHoliday) append(", Holiday")
                                                    if (subjectColors.isNotEmpty()) append(", ${subjectColors.size} class(es)")
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isWeekend) DangerRed else TextPrimaryDark
                                            )
                                            if (subjectColors.isNotEmpty()) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    subjectColors.take(4).forEach { hex ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(4.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(hex))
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
            }

            // Selected Day Header + Holiday Toggle + OS Sync
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = selectedDate.toString() + if (isSelectedHoliday) " • Holiday" else "",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelectedHoliday) WarningAmber else TextPrimaryDark
                        )
                        if (selectedHolidayLabel != null) {
                            Text(
                                text = selectedHolidayLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryDark
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isCustomHoliday) {
                                Button(
                                    onClick = {
                                        holidayInputLabel = existingHoliday?.label ?: "Holiday"
                                        showHolidayDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Edit Holiday")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.removeHoliday(selectedEpochDay) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Unmark")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        holidayInputLabel = "Holiday"
                                        showHolidayDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Mark Holiday")
                                }
                            }
                            OutlinedButton(
                                onClick = { onRequestCalendarSync(currentMonth) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Sync OS")
                            }
                        }
                    }
                }
            }

            // Scheduled Subjects & Attendance Status for Selected Date
            if (selectedSlots.isEmpty()) {
                item {
                    Text(
                        text = if (selectedDate.dayOfWeek == DayOfWeek.SATURDAY || selectedDate.dayOfWeek == DayOfWeek.SUNDAY) {
                            "Weekend — no classes scheduled."
                        } else {
                            "No classes scheduled on this date."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark
                    )
                }
            } else {
                items(selectedSlots, key = { it.id }) { slot ->
                    val subjectItem = subjectsById[slot.subjectId]
                    val subjectName = subjectItem?.subject?.name ?: "Unknown Subject"
                    val dotColor = Color(subjectItem?.subject?.colorHex ?: 0xFF4F8EF7)
                    val log = logsForSelectedDay[slot.subjectId]
                    val statusText = when (log?.status) {
                        AttendanceStatus.PRESENT -> "Attended"
                        AttendanceStatus.ABSENT -> "Missed"
                        AttendanceStatus.CANCELLED -> "No class"
                        null -> "Not logged"
                    }
                    val statusColor = when (log?.status) {
                        AttendanceStatus.PRESENT -> AppTheme.status.safe
                        AttendanceStatus.ABSENT -> AppTheme.status.danger
                        AttendanceStatus.CANCELLED -> AppTheme.status.warning
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Column {
                                    Text(
                                        text = subjectName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimaryDark
                                    )
                                    Text(
                                        text = "Lecture ${slot.lectureNumber} • Room ${slot.roomLocation.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondaryDark
                                    )
                                }
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHolidayDialog) {
        AlertDialog(
            onDismissRequest = { showHolidayDialog = false },
            containerColor = SurfaceDark,
            title = {
                Text(
                    text = if (isCustomHoliday) "Edit Holiday Label" else "Mark Holiday",
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Date: $selectedDate",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark
                    )
                    OutlinedTextField(
                        value = holidayInputLabel,
                        onValueChange = { holidayInputLabel = it },
                        label = { Text("Holiday Label (e.g. Diwali)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setHoliday(selectedEpochDay, holidayInputLabel)
                        showHolidayDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHolidayDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}