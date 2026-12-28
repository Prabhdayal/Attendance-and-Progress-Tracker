package com.prabh.attendance_and_progress_tracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.ui.theme.AccentPrimary
import com.prabh.attendance_and_progress_tracker.ui.theme.BorderSubtleDark
import com.prabh.attendance_and_progress_tracker.ui.theme.DangerRed
import com.prabh.attendance_and_progress_tracker.ui.theme.LockedSlate
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceElevatedDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.WarningAmber
import com.prabh.attendance_and_progress_tracker.viewmodel.SubjectDashboardItem
import java.util.Locale

@Composable
fun SubjectCard(
    item: SubjectDashboardItem,
    onMarkAttendance: (AttendanceStatus) -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Card shows exact conducted/attended lectures without +4 / +6 semester bonus
    val conducted = item.exactConductedClasses
    val attended = item.exactAttendedClasses
    val percentage = if (conducted == 0) {
        100.0
    } else {
        (attended.toDouble() / conducted.toDouble()) * 100.0
    }

    val statusColor = when {
        percentage >= item.subject.targetPercentage -> SafeGreen
        percentage >= item.subject.targetPercentage - 5.0 -> WarningAmber
        else -> DangerRed
    }

    val hasMst1 = item.subject.mst1Marks != null
    val hasMst2 = item.subject.mst2Marks != null
    val hasQuiz = item.subject.quiz1Marks != null || item.subject.quiz2Marks != null
    val showInternalOnCard = !item.subject.isLab && hasMst1 && hasMst2 && hasQuiz

    Card(
        onClick = onOpenDetails,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = BorderStroke(1.dp, BorderSubtleDark)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.subject.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryDark
                        )
                        if (item.subject.isLab) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AccentPrimary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "LAB (2x)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    val metaLine = buildList {
                        if (item.subject.code.isNotBlank()) add(item.subject.code)
                        if (item.subject.roomLocation.isNotBlank()) add(item.subject.roomLocation)
                        if (showInternalOnCard) {
                            add("Internal: ${String.format(Locale.US, "%.1f", item.internalMarksTotal)}")
                        }
                    }.joinToString(" • ")

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondaryDark
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        modifier = Modifier.size(56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { (percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxSize(),
                            color = statusColor,
                            trackColor = SurfaceElevatedDark,
                            strokeWidth = 5.dp
                        )
                        Text(
                            text = "${percentage.toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryDark
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$attended/$conducted",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondaryDark
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tap card for semester bonus (+4/+6) & details",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryDark
            )

            Spacer(modifier = Modifier.height(12.dp))

            Spacer(modifier = Modifier.height(12.dp))

            val canMarkToday = !item.isLockedToday && item.latestStatusToday == null

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InteractiveActionButton(
                    label = "Present",
                    activeColor = SafeGreen,
                    isSelected = item.latestStatusToday == AttendanceStatus.PRESENT,
                    enabled = canMarkToday,
                    onClick = { onMarkAttendance(AttendanceStatus.PRESENT) },
                    modifier = Modifier.weight(1f)
                )
                InteractiveActionButton(
                    label = "Absent",
                    activeColor = DangerRed,
                    isSelected = item.latestStatusToday == AttendanceStatus.ABSENT,
                    enabled = canMarkToday,
                    onClick = { onMarkAttendance(AttendanceStatus.ABSENT) },
                    modifier = Modifier.weight(1f)
                )
                InteractiveActionButton(
                    label = "Cancel",
                    activeColor = WarningAmber,
                    isSelected = item.latestStatusToday == AttendanceStatus.CANCELLED,
                    enabled = canMarkToday,
                    onClick = { onMarkAttendance(AttendanceStatus.CANCELLED) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (item.isLockedToday && item.latestStatusToday != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = LockedSlate,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Today marked: ${item.latestStatusToday.name} (Locked)",
                        style = MaterialTheme.typography.labelSmall,
                        color = LockedSlate
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveActionButton(
    label: String,
    activeColor: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "buttonScale"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected -> activeColor.copy(alpha = 0.25f)
            !enabled -> SurfaceElevatedDark.copy(alpha = 0.5f)
            else -> SurfaceElevatedDark
        },
        label = "buttonContainer"
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            isSelected -> activeColor
            !enabled -> TextSecondaryDark.copy(alpha = 0.5f)
            else -> TextPrimaryDark
        },
        label = "buttonContent"
    )

    OutlinedButton(
        onClick = {
            if (enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
        },
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            when {
                isSelected -> activeColor
                !enabled -> BorderSubtleDark.copy(alpha = 0.3f)
                else -> BorderSubtleDark
            }
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor,
            disabledContentColor = contentColor
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}