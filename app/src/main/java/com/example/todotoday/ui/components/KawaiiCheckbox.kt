package com.example.todotoday.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Checkbox kawaii : cercle arrondi avec coche en forme de cœur quand coché.
 * La couleur est celle de la priorité de la tâche.
 */
@Composable
fun KawaiiCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tintColor: Color,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (checked) 1.1f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "checkScale"
    )

    val bgColor by animateColorAsState(
        targetValue = if (checked) tintColor else Color.Transparent,
        label = "checkBg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (checked) tintColor else tintColor.copy(alpha = 0.5f),
        label = "checkBorder"
    )

    Canvas(
        modifier = modifier
            .size(28.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
    ) {
        val s = size.minDimension * scale
        val offset = (size.minDimension - s) / 2f

        // Background circle
        drawRoundRect(
            color = bgColor,
            topLeft = Offset(offset, offset),
            size = Size(s, s),
            cornerRadius = CornerRadius(s / 2f)
        )

        // Border
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(offset, offset),
            size = Size(s, s),
            cornerRadius = CornerRadius(s / 2f),
            style = Stroke(width = 2.5f)
        )

        // Checkmark (heart-like shape when checked)
        if (checked) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val heartSize = s * 0.35f

            // Simple checkmark
            val path = Path().apply {
                moveTo(cx - heartSize * 0.6f, cy)
                lineTo(cx - heartSize * 0.1f, cy + heartSize * 0.5f)
                lineTo(cx + heartSize * 0.7f, cy - heartSize * 0.4f)
            }
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = 3f)
            )
        }
    }
}
