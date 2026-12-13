package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.DangerRed
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(
    subjectId: Long,
    viewModel: AttendanceViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val item = state.subjects.firstOrNull { it.subject.id == subjectId } ?: return
    val subject = item.subject
    val subjectLogs = state.allLogs.filter { it.subjectId == subjectId }
    val subjectSlots = state.timetableSlots.filter { it.subjectId == subjectId }

    var mst1 by remember(subject.id) { mutableStateOf(subject.mst1Marks?.toString() ?: "") }
    var mst2 by remember(subject.id) { mutableStateOf(subject.mst2Marks?.toString() ?: "") }
    var quiz1 by remember(subject.id) { mutableStateOf(subject.quiz1Marks?.toString() ?: "") }
    var quiz2 by remember(subject.id) { mutableStateOf(subject.quiz2Marks?.toString() ?: "") }
    var assignment by remember(subject.id) { mutableStateOf(subject.assignmentMarks?.toString() ?: "") }
    var marksSavedMessage by remember { mutableStateOf("") }

    var selectedDay by remember { mutableIntStateOf(1) } // 1 = Mon .. 5 = Fri
    var startHour by remember { mutableStateOf("09") }
    var startMinute by remember { mutableStateOf("00") }
    var slotStatusMessage by remember { mutableStateOf("") }

    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = subject.name,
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
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- Internal Marks Card ---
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
                            text = "Internal Marks (Total: ${String.format(Locale.US, "%.2f", item.internalMarksTotal)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = "Formula: Avg(MST 1, MST 2) + Max(Quiz 1, Quiz 2) + Assignment",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = mst1,
                                onValueChange = { mst1 = it },
                                label = { Text("MST 1") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = mst2,
                                onValueChange = { mst2 = it },
                                label = { Text("MST 2") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = quiz1,
                                onValueChange = { quiz1 = it },
                                label = { Text("Quiz 1") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = quiz2,
                                onValueChange = { quiz2 = it },
                                label = { Text("Quiz 2") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = assignment,
                            onValueChange = { assignment = it },
                            label = { Text("Custom Assignment Marks") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                viewModel.updateMarks(
                                    subjectId = subject.id,
                                    mst1 = mst1.toDoubleOrNull(),
                                    mst2 = mst2.toDoubleOrNull(),
                                    quiz1 = quiz1.toDoubleOrNull(),
                                    quiz2 = quiz2.toDoubleOrNull(),
                                    assignment = assignment.toDoubleOrNull()
                                )
                                marksSavedMessage = "Internal marks updated."
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Marks")
                        }

                        if (marksSavedMessage.isNotEmpty()) {
                            Text(
                                text = marksSavedMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = SafeGreen
                            )
                        }
                    }
                }
            }

            // --- Weekly Timetable Slot Card ---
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
                        val slotLength = if (subject.isLab) 110 else 55
                        Text(
                            text = "Weekly Timetable ($slotLength mins per session)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri").forEach { (dayNum, label) ->
                                FilterChip(
                                    selected = selectedDay == dayNum,
                                    onClick = { selectedDay = dayNum },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = startHour,
                                onValueChange = { startHour = it.take(2) },
                                label = { Text("Hour (0-23)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = startMinute,
                                onValueChange = { startMinute = it.take(2) },
                                label = { Text("Minute (0-59)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Button(
                            onClick = {
                                val h = startHour.toIntOrNull()?.coerceIn(0, 23) ?: 9
                                val m = startMinute.toIntOrNull()?.coerceIn(0, 59) ?: 0
                                val added = viewModel.addTimetableSlot(
                                    subjectId = subject.id,
                                    dayOfWeek = selectedDay,
                                    startMinutesOfDay = h * 60 + m,
                                    isLab = subject.isLab
                                )
                                slotStatusMessage = if (added) {
                                    "Added ${DayOfWeek.of(selectedDay).name} at %02d:%02d".format(h, m)
                                } else {
                                    "Blocked: Overlaps with global lunch break!"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Class Slot")
                        }

                        if (slotStatusMessage.isNotEmpty()) {
                            Text(
                                text = slotStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (slotStatusMessage.startsWith("Blocked")) DangerRed else SafeGreen
                            )
                        }

                        subjectSlots.forEach { slot ->
                            val h = slot.startMinutesOfDay / 60
                            val m = slot.startMinutesOfDay % 60
                            Text(
                                text = "• ${DayOfWeek.of(slot.dayOfWeek).name}: %02d:%02d (${slot.durationMinutes} min)".format(h, m),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryDark
                            )
                        }
                    }
                }
            }

            // --- Immutable Attendance History ---
            item {
                Text(
                    text = "Attendance History (${subjectLogs.size} logs)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryDark
                )
            }

            items(subjectLogs, key = { it.id }) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = LocalDate.ofEpochDay(log.epochDay).toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimaryDark
                            )
                            if (log.note.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = log.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondaryDark
                                )
                            }
                        }
                        Text(
                            text = "${log.status.name} (LOCKED)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondaryDark
                        )
                    }
                }
            }
        }
    }
}