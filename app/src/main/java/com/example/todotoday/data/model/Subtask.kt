package com.example.todotoday.data.model

import kotlinx.serialization.Serializable

/**
 * Sous-tâche cochable rattachée à une tâche principale.
 *
 * Steps are done in list order: the first unticked one is the "current step" and drives the
 * displayed priority of its task (see SubtaskSchedule). Both fields are optional and omitted
 * from the JSON when null, so the stored format stays compatible with older versions.
 */
@Serializable
data class Subtask(
    val text: String,
    val isDone: Boolean = false,
    /** Step deadline "yyyy-MM-dd"; null = only the task's deadline applies */
    val deadline: String? = null,
    /** Step priority (Priority.name); null = the task's base priority */
    val priority: String? = null
)
