package com.prabh.attendance_and_progress_tracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.prabh.attendance_and_progress_tracker.ui.theme.OnSafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceElevatedDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.WarningAmber
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun MorningCheckInDialog(
    date: LocalDate,
    isWindowExpired: Boolean,
    onAttendingToday: () -> Unit,
    onMarkAllAbsent: () -> Unit,
    onDismiss: () -> Unit,
    checkInTimeMinutes: Int,
    timeoutMinutes: Int,
    use12HourClock: Boolean,
    todaySlotsSummary: List<Pair<String, String>>
) {
    val formattedDate = date.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
    val checkInTimeFormatted = formatSingleTime12Hour(checkInTimeMinutes, use12HourClock)
    val expireTimeFormatted = formatSingleTime12Hour(checkInTimeMinutes + timeoutMinutes, use12HourClock)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = "Morning check-in reminder",
                    tint = if (isWindowExpired) WarningAmber else AccentPrimary
                )
                Text(
                    text = if (isWindowExpired) "Check-In Window Passed" else "Morning Check-In",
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

                if (isWindowExpired) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WarningAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "Your $checkInTimeFormatted – $expireTimeFormatted check-in window ended. Confirm below before marking classes absent.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningAmber,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text(
                    text = "Are you attending your scheduled classes today?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimaryDark
                )

                if (todaySlotsSummary.isNotEmpty()) {
                    Text(
                        text = "Scheduled today (${todaySlotsSummary.size}):",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondaryDark
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevatedDark
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        ) {
                            todaySlotsSummary.forEach { (subjectName, timeRange) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = subjectName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimaryDark,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = timeRange,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondaryDark
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Window: $checkInTimeFormatted ($timeoutMinutes min)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryDark
                )

                // Stacked full-width actions prevent crowding on narrow phones and guarantee 48dp touch targets
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAttendingToday,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SafeGreen,
                            contentColor = OnSafeGreen
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Attending Today", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onMarkAllAbsent,
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Mark All Absent", color = DangerRed, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Remind Me Later", color = TextSecondaryDark)
                    }
                }
            }
        },
        confirmButton = {}
    )
}
