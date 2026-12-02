package com.example.todotoday.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.todotoday.data.model.Category

/**
 * Barre d'onglets de catégories (scrollable horizontalement).
 * "Tout" toujours en premier.
 */
@Composable
fun CategoryTabBar(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onCategorySelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // "Tout" chip
        CategoryChip(
            label = "✨ Tout",
            color = MaterialTheme.colorScheme.primary,
            isSelected = selectedCategoryId == null,
            onClick = { onCategorySelected(null) }
        )

        // Category chips
        categories.forEach { category ->
            val parsedCatColor = try {
                Color(android.graphics.Color.parseColor(category.colorHex))
            } catch (e: Exception) {
                null
            }
            val catColor = parsedCatColor ?: MaterialTheme.colorScheme.secondary

            CategoryChip(
                label = category.name,
                color = catColor,
                isSelected = selectedCategoryId == category.id,
                onClick = { onCategorySelected(category.id) }
            )
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) color else color.copy(alpha = 0.15f),
        label = "chipBg"
    )
    val textColor by animateColorAsState(
        // Dark text on the solid pastel; theme text on the faint tint (works in dark mode)
        targetValue = if (isSelected) Color(0xFF3A2D3F) else MaterialTheme.colorScheme.onSurface,
        label = "chipText"
    )

    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor
            )
        },
        shape = RoundedCornerShape(20.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = bgColor,
            selectedContainerColor = bgColor
        ),
        border = null
    )
}
