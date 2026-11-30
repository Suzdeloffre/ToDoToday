package com.example.todotoday.data.model

import kotlinx.serialization.Serializable

/**
 * Sous-tâche cochable rattachée à une tâche principale.
 */
@Serializable
data class Subtask(
    val text: String,
    val isDone: Boolean = false
)
