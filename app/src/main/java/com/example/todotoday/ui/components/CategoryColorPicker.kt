package com.example.todotoday.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val availableColors = listOf(
    "#FFB5C8", "#C8B5FF", "#B5FFD9", "#FFD9B5",
    "#B5DFFF", "#E8B5FF", "#FFB5B5", "#B5FFF0",
    "#FFE5B5", "#D5FFB5", "#FFB5E8", "#B5C8FF",
    "#FFC8B5", "#C8FFB5", "#B5B5FF", "#FFFAB5"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryColorPicker(
    selectedColor: String,
    onColorSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        availableColors.forEach { colorHex ->
            val color = Color(android.graphics.Color.parseColor(colorHex))
            val isSelected = colorHex.equals(selectedColor, ignoreCase = true)

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(color, CircleShape)
                    .then(
                        if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        else Modifier.border(1.dp, color.copy(alpha = 0.3f), CircleShape)
                    )
                    .clickable { onColorSelected(colorHex) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Sélectionné",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
