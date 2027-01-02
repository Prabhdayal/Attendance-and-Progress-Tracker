package com.prabh.attendance_and_progress_tracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.ui.theme.AppTheme
import com.prabh.attendance_and_progress_tracker.viewmodel.SubjectDashboardItem
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SubjectCard(
    item: SubjectDashboardItem,
    onMarkAttendance: (AttendanceStatus) -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = AppTheme.status
    val conducted = item.exactConductedClasses
    val attended = item.exactAttendedClasses
    val percentage = if (conducted == 0) 100.0 else (attended.toDouble() / conducted.toDouble()) * 100.0
    val roundedPercentage = percentage.roundToInt()

    val animatedProgress by animateFloatAsState(
        targetValue = (percentage / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "subjectProgress"
    )

    val statusColor = when {
        percentage >= item.subject.targetPercentage -> statusColors.safe
        percentage >= item.subject.targetPercentage - 5.0 -> statusColors.warning
        else -> statusColors.danger
    }
    val subjectAccentColor = Color(item.subject.colorHex)

    val hasMst1 = item.subject.mst1Marks != null
    val hasMst2 = item.subject.mst2Marks != null
    val hasQuiz = item.subject.quiz1Marks != null || item.subject.quiz2Marks != null
    val showInternalOnCard = !item.subject.isLab && hasMst1 && hasMst2 && hasQuiz

    val metaLine = buildList {
        if (item.subject.code.isNotBlank()) add(item.subject.code)
        if (item.subject.roomLocation.isNotBlank()) add(item.subject.roomLocation)
        if (showInternalOnCard) {
            add("Internal: ${String.format(Locale.US, "%.1f", item.internalMarksTotal)}")
        }
    }.joinToString(" • ")

    val todayStatus = item.latestStatusToday
    val canMarkToday = !item.isLockedToday && todayStatus == null

    Card(
        onClick = onOpenDetails,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(subjectAccentColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.subject.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.subject.isLab) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "LAB (2x)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (metaLine.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Spec #37: Show consecutive lectures needed when below target percentage
                    if (conducted > 0 && percentage < item.subject.targetPercentage) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val needed = item.rawSummary.classesNeededToTarget
                        Text(
                            text = "Attend next $needed consecutive lecture(s) for ${item.subject.targetPercentage.toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .semantics {
                                contentDescription = "${item.subject.name} attendance $roundedPercentage percent, $attended of $conducted classes"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.fillMaxSize(),
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeWidth = 5.dp
                        )
                        Text(
                            text = "$roundedPercentage%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$attended/$conducted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InteractiveActionButton(
                    label = "Present",
                    activeColor = statusColors.safe,
                    isSelected = todayStatus == AttendanceStatus.PRESENT,
                    enabled = canMarkToday,
                    onClick = { onMarkAttendance(AttendanceStatus.PRESENT) },
                    modifier = Modifier.weight(1f)
                )
                InteractiveActionButton(
                    label = "Absent",
                    activeColor = statusColors.danger,
                    isSelected = todayStatus == AttendanceStatus.ABSENT,
                    enabled = canMarkToday,
                    onClick = { onMarkAttendance(AttendanceStatus.ABSENT) },
                    modifier = Modifier.weight(1f)
                )
                InteractiveActionButton(
                    label = "No class",
                    activeColor = statusColors.warning,
                    isSelected = todayStatus == AttendanceStatus.CANCELLED,
                    enabled = canMarkToday,
                    onClick = { onMarkAttendance(AttendanceStatus.CANCELLED) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (todayStatus != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = statusColors.locked,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val label = if (todayStatus == AttendanceStatus.CANCELLED) "NO CLASS" else todayStatus.name
                    Text(
                        text = "Today marked: $label (Locked)",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColors.locked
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
        targetValue = if (enabled && isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "buttonScale"
    )

    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected -> activeColor.copy(alpha = 0.22f)
            !enabled -> surfaceVariant.copy(alpha = 0.5f)
            else -> surfaceVariant
        },
        label = "buttonContainer"
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            isSelected -> activeColor
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.onSurface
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
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            when {
                isSelected -> activeColor
                !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outline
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
