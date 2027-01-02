package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.ui.theme.AppTheme
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: AttendanceViewModel,
    onBack: () -> Unit,
    onSubjectClick: (Long) -> Unit = {}
) {
    val statusColors = AppTheme.status
    val state by viewModel.uiState.collectAsState()
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(state.currentDate) }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    val subjectsById = remember(state.subjects) { state.subjects.associateBy { it.subject.id } }
    val slotsByDay = remember(state.timetableSlots) { state.timetableSlots.groupBy { it.dayOfWeek } }
    val customHolidayDays = remember(state.holidays) { state.holidays.map { it.epochDay }.toSet() }

    val firstDayOfMonth = currentMonth.atDay(1)
    val daysInMonth = currentMonth.lengthOfMonth()
    val leadingEmptyCells = firstDayOfMonth.dayOfWeek.value - 1
    val totalCells = ((leadingEmptyCells + daysInMonth + 6) / 7) * 7

    val selectedEpochDay = selectedDate.toEpochDay()
    val selectedDayOfWeek = selectedDate.dayOfWeek.value
    val selectedSlots = remember(slotsByDay, selectedDayOfWeek) {
        slotsByDay[selectedDayOfWeek].orEmpty().sortedBy { it.lectureNumber }
    }
    val logsForSelectedDay = remember(state.allLogs, selectedEpochDay) {
        state.allLogs.filter { it.epochDay == selectedEpochDay }.associateBy { it.subjectId }
    }
    val isCustomHoliday = selectedEpochDay in customHolidayDays
    val existingHoliday = state.holidays.firstOrNull { it.epochDay == selectedEpochDay }

    var showHolidayDialog by remember { mutableStateOf(false) }
    var holidayInputLabel by remember { mutableStateOf("Holiday") }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    fun stepDate(deltaDays: Long) {
        val next = selectedDate.plusDays(deltaDays)
        selectedDate = next
        val nextMonth = YearMonth.from(next)
        if (nextMonth != currentMonth) currentMonth = nextMonth
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Attendance Calendar",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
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
                .padding(innerPadding)
                .pointerInput(selectedDate) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum < -90f) stepDate(1)
                            else if (dragAccum > 90f) stepDate(-1)
                            dragAccum = 0f
                        }
                    )
                },
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Spec #32: Clickable Month / Year header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Month",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Surface(
                        onClick = { showMonthYearPicker = true },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "${currentMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${currentMonth.year} ▾",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                    IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Month",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Weekday labels
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (idx >= 5) statusColors.danger else MaterialTheme.colorScheme.onSurfaceVariant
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
                                val dayNum = (weekStart + dayOffset) - leadingEmptyCells + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val date = currentMonth.atDay(dayNum)
                                    val epochDay = date.toEpochDay()
                                    val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
                                    val isSelected = date == selectedDate
                                    val isHoliday = epochDay in customHolidayDays
                                    val subjectColors = slotsByDay[date.dayOfWeek.value]
                                        .orEmpty()
                                        .mapNotNull { subjectsById[it.subjectId]?.subject?.colorHex }
                                        .distinct()
                                    val ringColor = when {
                                        isHoliday -> statusColors.warning
                                        isSelected -> MaterialTheme.colorScheme.primary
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
                                                    isSelected -> MaterialTheme.colorScheme.surfaceVariant
                                                    isHoliday -> statusColors.warning.copy(alpha = 0.14f)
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
                                                color = if (isWeekend) statusColors.danger else MaterialTheme.colorScheme.onBackground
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

            // Selected Day Card (Sync OS button removed per #31)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedDate.toString() + if (isCustomHoliday) " • Holiday" else "",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isCustomHoliday) statusColors.warning else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Swipe ← / →",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (existingHoliday != null) {
                            Text(
                                text = existingHoliday.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                ) { Text("Edit Holiday") }
                                OutlinedButton(
                                    onClick = { viewModel.removeHoliday(selectedEpochDay) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Unmark Holiday") }
                            } else {
                                Button(
                                    onClick = {
                                        holidayInputLabel = "Holiday"
                                        showHolidayDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Mark Holiday") }
                            }
                        }
                    }
                }
            }

            // Spec #33: Clicking any subject card navigates to its lecture detail screen
            if (selectedSlots.isEmpty()) {
                item {
                    Text(
                        text = if (selectedDate.dayOfWeek == DayOfWeek.SATURDAY || selectedDate.dayOfWeek == DayOfWeek.SUNDAY) {
                            "Weekend — no classes scheduled."
                        } else {
                            "No classes scheduled on this date."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        AttendanceStatus.PRESENT -> statusColors.safe
                        AttendanceStatus.ABSENT -> statusColors.danger
                        AttendanceStatus.CANCELLED -> statusColors.warning
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Card(
                        onClick = { onSubjectClick(slot.subjectId) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f))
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
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Lecture ${slot.lectureNumber} • ${formatSingleTime12Hour(slot.startMinutesOfDay, true)} • Room ${slot.roomLocation.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showMonthYearPicker) {
        var pickedYear by remember { mutableIntStateOf(currentMonth.year) }
        var pickedMonth by remember { mutableIntStateOf(currentMonth.monthValue) }
        AlertDialog(
            onDismissRequest = { showMonthYearPicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Select Month & Year", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { pickedYear-- }) { Text("−") }
                        Text(pickedYear.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        OutlinedButton(onClick = { pickedYear++ }) { Text("+") }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items((1..12).toList()) { m ->
                            val label = Month.of(m).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                            FilterChip(
                                selected = pickedMonth == m,
                                onClick = { pickedMonth = m },
                                label = { Text(label, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ym = YearMonth.of(pickedYear, pickedMonth)
                    currentMonth = ym
                    val clampedDay = selectedDate.dayOfMonth.coerceAtMost(ym.lengthOfMonth())
                    selectedDate = ym.atDay(clampedDay)
                    showMonthYearPicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showMonthYearPicker = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showHolidayDialog) {
        AlertDialog(
            onDismissRequest = { showHolidayDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isCustomHoliday) "Edit Holiday Label" else "Mark Holiday",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Date: $selectedDate", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Button(onClick = {
                    viewModel.setHoliday(selectedEpochDay, holidayInputLabel)
                    showHolidayDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showHolidayDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}
