package com.example.todotoday.data.model

import com.example.todotoday.util.DateUtils
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

/**
 * Steps with their own deadline and priority.
 *
 * The current step (first unticked subtask, in list order) gives the task its base priority
 * (its own, or the task's when it has none) and its deadline: the closest of the step deadline
 * and the task deadline. The usual deadline escalation then applies. Ticking a step moves the
 * task to the priority of the next one, so the task travels through the priorities
 * (e.g. Important -> Rapide -> Autre -> Urgent) until it is done.
 */
object SubtaskSchedule {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(subtasksJson: String?): List<Subtask> =
        subtasksJson?.let { runCatching { json.decodeFromString<List<Subtask>>(it) }.getOrNull() } ?: emptyList()

    fun encode(subtasks: List<Subtask>): String? =
        if (subtasks.isEmpty()) null else json.encodeToString(subtasks)

    /** First unticked step, or null when there is none (no steps, or all done). */
    fun currentStep(subtasks: List<Subtask>): Subtask? =
        subtasks.firstOrNull { !it.isDone && it.text.isNotBlank() }

    fun currentStep(task: Task): Subtask? = currentStep(parse(task.subtasksJson))

    /** Base priority before escalation: the current step's own priority, else the task's. */
    fun basePriority(task: Task): Priority =
        currentStep(task)?.priority?.let(Priority::fromName) ?: Priority.fromName(task.basePriority)

    /** Deadline that matters now: the closest of the current step's and the task's. */
    fun drivingDeadline(task: Task): String? =
        listOfNotNull(currentStep(task)?.deadline, task.deadline).minOrNull()

    /** Priority to display for [task] today, with the escalation threshold in days. */
    fun displayedPriority(task: Task, thresholdDays: Int): Priority =
        Escalation.effectivePriority(basePriority(task), DateUtils.daysUntil(drivingDeadline(task)), thresholdDays)

    /**
     * Manual priority change (drag in the list): when the current step has its own priority,
     * that step is changed (otherwise the escalation would bring it back); else the task's base.
     */
    fun withManualPriority(task: Task, newPriority: Priority): Task {
        val steps = parse(task.subtasksJson)
        val index = steps.indexOfFirst { !it.isDone && it.text.isNotBlank() }
        return if (index >= 0 && steps[index].priority != null) {
            val updated = steps.toMutableList().apply { this[index] = this[index].copy(priority = newPriority.name) }
            task.copy(priority = newPriority.name, subtasksJson = encode(updated), isManualPriority = true)
        } else {
            task.copy(priority = newPriority.name, basePriority = newPriority.name, isManualPriority = true)
        }
    }

    /** New occurrence of a recurring task: steps unticked, step deadlines moved by [shiftDays]. */
    fun resetForNextOccurrence(subtasksJson: String?, shiftDays: Long): String? {
        if (subtasksJson == null) return null
        val steps = runCatching { json.decodeFromString<List<Subtask>>(subtasksJson) }.getOrNull()
            ?: return subtasksJson
        return encode(steps.map { s ->
            s.copy(
                isDone = false,
                deadline = s.deadline?.let { d ->
                    runCatching { LocalDate.parse(d).plusDays(shiftDays).toString() }.getOrDefault(d)
                }
            )
        })
    }
}

/** Deadline escalation table (reversible: always computed from a base priority). */
object Escalation {
    /** Displayed priority for a base priority and the days left before the deadline (null = none). */
    fun effectivePriority(base: Priority, daysLeft: Int?, thresholdDays: Int): Priority =
        if (daysLeft != null && daysLeft <= thresholdDays) escalate(base) else base

    private fun escalate(p: Priority): Priority = when (p) {
        Priority.OTHER -> Priority.URGENT
        Priority.IMPORTANT -> Priority.IMPORTANT_URGENT
        Priority.QUICK -> Priority.URGENT
        Priority.URGENT -> Priority.IMPORTANT_URGENT
        Priority.IMPORTANT_URGENT -> Priority.IMPORTANT_URGENT
    }
}
