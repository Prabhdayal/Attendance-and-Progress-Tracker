package com.prabh.attendance_and_progress_tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.ui.theme.SubjectColorPalette
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark

@Composable
fun SubjectColorPicker(
    selectedColorHex: Long,
    onSelectColor: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(SubjectColorPalette, key = { _, hex -> hex }) { index, hex ->
            val isSelected = hex == selectedColorHex
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) TextPrimaryDark else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable { onSelectColor(hex) }
                    .semantics {
                        contentDescription = "Subject color ${index + 1}" + if (isSelected) ", selected" else ""
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color(0xFF101418),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
