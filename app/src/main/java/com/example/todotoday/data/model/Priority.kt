package com.example.todotoday.data.model

import androidx.compose.ui.graphics.Color

/**
 * 5 niveaux de priorité avec code couleur fixé.
 */
enum class Priority(
    val displayName: String,
    val color: Color,
    val sortOrder: Int
) {
    IMPORTANT_URGENT(
        displayName = "Important et Urgent",
        color = Color(0xFFFF6B6B),
        sortOrder = 0
    ),
    URGENT(
        displayName = "Urgent",
        color = Color(0xFFFFA06B),
        sortOrder = 1
    ),
    IMPORTANT(
        displayName = "Important",
        color = Color(0xFFFFD93D),
        sortOrder = 2
    ),
    OTHER(
        displayName = "Autre",
        color = Color(0xFF6BC5FF),
        sortOrder = 3
    ),
    QUICK(
        displayName = "Rapide",
        color = Color(0xFF6BCB77),
        sortOrder = 4
    );

    companion object {
        fun fromName(name: String): Priority {
            return entries.find { it.name == name } ?: OTHER
        }
    }
}
