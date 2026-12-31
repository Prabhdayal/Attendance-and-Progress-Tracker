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
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark

@Composable
fun AddSubjectDialog(
    suggestedColorHex: Long = SubjectColorPalette.first(),
    onDismiss: () -> Unit,
    onConfirm: (name: String, code: String, isLab: Boolean, roomLocation: String, colorHex: Long) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var isLab by remember { mutableStateOf(false) }
    var selectedColorHex by remember(suggestedColorHex) { mutableLongStateOf(suggestedColorHex) }

    val submitSubject = {
        val trimmedName = name.trim()
        if (trimmedName.isNotEmpty()) {
            keyboardController?.hide()
            onConfirm(trimmedName, code.trim(), isLab, room.trim(), selectedColorHex)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Text(
                text = "Add Subject",
                color = TextPrimaryDark,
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
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Subject Code (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Lab (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitSubject() }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Subject Dot Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondaryDark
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
                        color = TextSecondaryDark,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = isLab,
                        onCheckedChange = { isLab = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = submitSubject,
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondaryDark)
            }
        }
    )
}
