package com.prabh.attendance_and_progress_tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import com.prabh.attendance_and_progress_tracker.data.local.TimetableEntity
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel

private val TIME_COL_WIDTH = 86.dp
private val DAY_COL_WIDTH = 132.dp
private val CELL_HEIGHT = 72.dp
private val CELL_GAP = 8.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyTimetableScreen(
    viewModel: AttendanceViewModel,
    onSubjectClick: (Long) -> Unit,
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val lunchWindow by viewModel.lunchWindow.collectAsState()
    val lunchWindowLabel by viewModel.lunchWindowLabel.collectAsState()
    val lectureDuration by viewModel.lectureDurationMinutes.collectAsState()

    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()

    val subjectLookup = remember(state.subjects) {
        state.subjects.associate { it.subject.id to it.subject }
    }
    val slotsByDayAndStart = remember(state.timetableSlots) {
        state.timetableSlots.associateBy { it.dayOfWeek to it.lectureNumber }
    }
    val days = remember {
        listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Weekly Timetable",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Mon–Fri • $lectureDuration min/lecture",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(verticalScroll)
                .horizontalScroll(horizontalScroll)
                .padding(PaddingValues(16.dp)),
            verticalArrangement = Arrangement.spacedBy(CELL_GAP)
        ) {
            // Header row
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                Text(
                    text = "Lecture",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(TIME_COL_WIDTH)
                )
                days.forEach { (_, label) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(DAY_COL_WIDTH)
                    )
                }
            }

            // Before Lunch block (L1–L5) with true vertically merged 2-cell lab cards
            TimetableBlock(
                lectureRange = 1..5,
                days = days,
                slotsByDayAndStart = slotsByDayAndStart,
                subjectLookup = subjectLookup,
                lunchEndMinutes = lunchWindow.second,
                lectureDurationMinutes = lectureDuration,
                onSubjectClick = onSubjectClick
            )

            // Lunch Break divider spanning the entire table width
            val totalWidth = TIME_COL_WIDTH + (DAY_COL_WIDTH * days.size) + (CELL_GAP * days.size)
            Surface(
                modifier = Modifier.width(totalWidth),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Text(
                    text = "Lunch Break • $lunchWindowLabel",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            // After Lunch block (L6–L8) with true vertically merged 2-cell lab cards
            TimetableBlock(
                lectureRange = 6..8,
                days = days,
                slotsByDayAndStart = slotsByDayAndStart,
                subjectLookup = subjectLookup,
                lunchEndMinutes = lunchWindow.second,
                lectureDurationMinutes = lectureDuration,
                onSubjectClick = onSubjectClick
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TimetableBlock(
    lectureRange: IntRange,
    days: List<Pair<Int, String>>,
    slotsByDayAndStart: Map<Pair<Int, Int>, TimetableEntity>,
    subjectLookup: Map<Long, SubjectEntity>,
    lunchEndMinutes: Int,
    lectureDurationMinutes: Int,
    onSubjectClick: (Long) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        // Time axis column
        Column(
            modifier = Modifier.width(TIME_COL_WIDTH),
            verticalArrangement = Arrangement.spacedBy(CELL_GAP)
        ) {
            for (lec in lectureRange) {
                val startMins = defaultMinutesForLecture(lec, lunchEndMinutes, lectureDurationMinutes)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CELL_HEIGHT),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        Text(
                            text = "L$lec",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = formatSingleTime12Hour(startMins, true),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Day columns (each lab spanning 2 lectures merges vertically into ONE tall card!)
        days.forEach { (dayNum, _) ->
            Column(
                modifier = Modifier.width(DAY_COL_WIDTH),
                verticalArrangement = Arrangement.spacedBy(CELL_GAP)
            ) {
                var lec = lectureRange.first
                while (lec <= lectureRange.last) {
                    val slot = slotsByDayAndStart[dayNum to lec]
                    val subject = slot?.let { subjectLookup[it.subjectId] }
                    val isMergedLab = slot != null &&
                        lec + 1 <= lectureRange.last &&
                        (subject?.isLab == true || slot.durationMinutes > lectureDurationMinutes + 10)
                    val cardHeight = if (isMergedLab) (CELL_HEIGHT * 2) + CELL_GAP else CELL_HEIGHT

                    Card(
                        onClick = { slot?.let { onSubjectClick(it.subjectId) } },
                        enabled = slot != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (slot != null) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                        ),
                        border = if (slot != null && subject != null) {
                            BorderStroke(1.dp, Color(subject.colorHex).copy(alpha = 0.45f))
                        } else {
                            null
                        }
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (subject != null) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .fillMaxHeight()
                                        .background(Color(subject.colorHex))
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (slot != null && subject != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = subject.name,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = if (isMergedLab) 3 else 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isMergedLab) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "LAB (L$lec–L${lec + 1})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = slot.roomLocation.ifBlank { subject.roomLocation }.ifBlank { "Room —" },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        text = "Free",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }

                    lec += if (isMergedLab) 2 else 1
                }
            }
        }
    }
}
