package com.prabh.attendance_and_progress_tracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.ui.screens.formatSingleTime12Hour
import com.prabh.attendance_and_progress_tracker.ui.theme.AccentPrimary
import com.prabh.attendance_and_progress_tracker.ui.theme.DangerRed
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun MorningCheckInDialog(
    onAttendingToday: () -> Unit,
    onMarkAllAbsent: () -> Unit,
    onDismiss: () -> Unit,
    checkInTimeMinutes: Int,
    timeoutMinutes: Int,
    use12HourClock: Boolean,
    todaySlotsSummary: List<Pair<String, String>>
) {
    val today = LocalDate.now()
    val formattedDate = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
    val checkInTimeFormatted = formatSingleTime12Hour(checkInTimeMinutes, use12HourClock)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = AccentPrimary
                )
                Text(
                    text = "Morning Check-In",
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelLarge,
                    color = AccentPrimary,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "Are you attending your scheduled classes today?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimaryDark
                )

                if (todaySlotsSummary.isNotEmpty()) {
                    Text(
                        text = "Classes scheduled today (${todaySlotsSummary.size}):",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondaryDark
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        todaySlotsSummary.forEach { (subjectName, timeRange) ->
                            Text(
                                text = "• $subjectName ($timeRange)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimaryDark
                            )
                        }
                    }
                }

                Text(
                    text = "Check-in time: $checkInTimeFormatted ($timeoutMinutes-min window).\nIf left unanswered within timeout, all scheduled classes will be auto-marked absent.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryDark
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAttendingToday,
                colors = ButtonDefaults.buttonColors(containerColor = SafeGreen)
            ) {
                Text("Attending Today", color = TextPrimaryDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = onMarkAllAbsent
                ) {
                    Text("Mark All Absent", color = DangerRed)
                }
                TextButton(onClick = onDismiss) {
                    Text("Later", color = TextSecondaryDark)
                }
            }
        }
    )
}
