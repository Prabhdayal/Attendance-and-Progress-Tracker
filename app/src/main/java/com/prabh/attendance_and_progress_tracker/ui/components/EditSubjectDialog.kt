package com.prabh.attendance_and_progress_tracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity

@Composable
fun EditSubjectDialog(
    subject: SubjectEntity,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        code: String,
        roomLocation: String,
        colorHex: Long,
        targetPercentage: Double,
        isLab: Boolean,
        credits: Int,
        hasTutes: Boolean
    ) -> Unit
) {
    var name by remember(subject.id) { mutableStateOf(subject.name) }
    var code by remember(subject.id) { mutableStateOf(subject.code) }
    var room by remember(subject.id) { mutableStateOf(subject.roomLocation) }
    var creditsInput by remember(subject.id) { mutableStateOf(subject.credits.toString()) }
    var target by remember(subject.id) { mutableStateOf(subject.targetPercentage.toString()) }
    var isLab by remember(subject.id) { mutableStateOf(subject.isLab) }
    var hasTutes by remember(subject.id) { mutableStateOf(subject.hasTutes) }
    var selectedColorHex by remember(subject.id) { mutableLongStateOf(subject.colorHex) }

    val parsedCredits = creditsInput.toIntOrNull()
    val isFormValid = name.isNotBlank() && code.isNotBlank() && parsedCredits != null && parsedCredits in 1..10

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Edit Subject",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject Name *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Subject Code *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = creditsInput,
                    onValueChange = { raw -> creditsInput = raw.filter(Char::isDigit).take(2) },
                    label = { Text("Credits (lectures/week, 1–10) *") },
                    singleLine = true,
                    isError = creditsInput.isNotBlank() && (parsedCredits == null || parsedCredits !in 1..10),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Default Room / Lab") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { raw -> target = raw.filter { it.isDigit() || it == '.' }.take(5) },
                    label = { Text("Target Attendance %") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Subject Dot Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SubjectColorPicker(
                    selectedColorHex = selectedColorHex,
                    onSelectColor = { selectedColorHex = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lab Subject (2 Lectures)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = isLab, onCheckedChange = { isLab = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Has Tutorials (4 Tutes = 1 Lec)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = hasTutes, onCheckedChange = { hasTutes = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = isFormValid,
                onClick = {
                    val parsedTarget = target.toDoubleOrNull()?.coerceIn(1.0, 100.0) ?: 75.0
                    onConfirm(
                        name.trim(),
                        code.trim(),
                        room.trim(),
                        selectedColorHex,
                        parsedTarget,
                        isLab,
                        parsedCredits!!,
                        hasTutes
                    )
                    onDismiss()
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
