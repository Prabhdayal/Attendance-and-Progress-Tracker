package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.TimetableEntity
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceElevatedDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyTimetableScreen(
    viewModel: AttendanceViewModel,
    onSubjectClick: (Long) -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val use12Hour by viewModel.use12HourClock.collectAsState()
    val lunchWindowLabel by viewModel.lunchWindowLabel.collectAsState()
    val horizontalScroll = rememberScrollState()

    val subjectLookup = remember(state.subjects) {
        state.subjects.associate { it.subject.id to it.subject }
    }
    val slotLookup = remember(state.timetableSlots) {
        buildMap<Pair<Int, Int>, TimetableEntity> {
            state.timetableSlots.forEach { slot ->
                put(slot.dayOfWeek to slot.lectureNumber, slot)
                if (slot.durationMinutes == 110) {
                    put(slot.dayOfWeek to (slot.lectureNumber + 1), slot)
                }
            }
        }
    }
    val days = remember {
        listOf(
            1 to "Mon",
            2 to "Tue",
            3 to "Wed",
            4 to "Thu",
            5 to "Fri"
        )
    }

    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Weekly Timetable (Mon–Fri)",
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
                actions = {
                    FilterChip(
                        selected = use12Hour,
                        onClick = { viewModel.setUse12HourClock(!use12Hour) },
                        label = { Text(if (use12Hour) "12h" else "24h") },
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .horizontalScroll(horizontalScroll),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Lec",
                        color = TextSecondaryDark,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(56.dp)
                    )
                    days.forEach { (_, label) ->
                        Text(
                            text = label,
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(136.dp)
                        )
                    }
                }
            }

            items(8) { index ->
                val lectureNum = index + 1
                if (lectureNum == 6) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevatedDark)
                    ) {
                        Text(
                            text = "Lunch Break ($lunchWindowLabel)",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "L$lectureNum",
                        color = TextSecondaryDark,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .width(56.dp)
                            .padding(top = 10.dp)
                    )

                    days.forEach { (dayNum, _) ->
                        val slot = slotLookup[dayNum to lectureNum]
                        val subject = slot?.let { subjectLookup[it.subjectId] }

                        Card(
                            onClick = { slot?.let { onSubjectClick(it.subjectId) } },
                            enabled = slot != null,
                            modifier = Modifier
                                .width(136.dp)
                                .height(68.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (slot != null) SurfaceDark else SurfaceElevatedDark.copy(alpha = 0.45f)
                            )
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                if (subject != null) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height(68.dp)
                                            .background(Color(subject.colorHex))
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    if (slot != null && subject != null) {
                                        Text(
                                            text = subject.name,
                                            color = TextPrimaryDark,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = slot.roomLocation.ifBlank { subject.roomLocation }.ifBlank { "—" },
                                            color = TextSecondaryDark,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Text(
                                            text = "Free",
                                            color = TextSecondaryDark,
                                            style = MaterialTheme.typography.labelSmall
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
