package com.prabh.attendance_and_progress_tracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.ui.theme.SubjectColorPalette

@Composable
fun AddSubjectDialog(
    suggestedColorHex: Long = SubjectColorPalette.first(),
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        code: String,
        credits: Int,
        isLab: Boolean,
        hasTutes: Boolean,
        colorHex: Long
    ) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var creditsInput by remember { mutableStateOf("3") }
    var isLab by remember { mutableStateOf(false) }
    var hasTutes by remember { mutableStateOf(false) }
    var selectedColorHex by remember(suggestedColorHex) { mutableLongStateOf(suggestedColorHex) }

    val parsedCredits = creditsInput.toIntOrNull()
    val isFormValid = name.isNotBlank() && code.isNotBlank() && parsedCredits != null && parsedCredits in 1..10

    val submitSubject = {
        if (isFormValid) {
            keyboardController?.hide()
            onConfirm(
                name.trim(),
                code.trim(),
                parsedCredits!!,
                isLab,
                hasTutes,
                selectedColorHex
            )
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Add Subject",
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
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitSubject() }),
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
            Button(onClick = submitSubject, enabled = isFormValid) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
