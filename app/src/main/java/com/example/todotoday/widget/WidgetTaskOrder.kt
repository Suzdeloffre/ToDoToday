package com.example.todotoday.widget

import com.example.todotoday.data.model.SubtaskSchedule
import com.example.todotoday.data.model.Task
import com.example.todotoday.util.DateUtils

/**
 * Pure logic of the widget list: overdue first, then priority, then deadline.
 * The deadline that counts is the closest of the current step's and the task's.
 */
object WidgetTaskOrder {
    private fun deadlineOf(task: Task): String? = SubtaskSchedule.drivingDeadline(task)

    fun isOverdue(task: Task, today: String): Boolean = deadlineOf(task)?.let { it < today } == true

    fun sort(tasks: List<Task>, today: String): List<Task> = tasks.sortedWith(
        compareBy<Task> { !isOverdue(it, today) }
            .thenBy { it.getPriority().sortOrder }
            .thenBy { deadlineOf(it) ?: "9999-12-31" }
    )

    /**
     * Line under the title: the current step (with its deadline when it has one), then the
     * task's deadline, e.g. "➡️ Commander · demain · fin 20 déc. 2026".
     */
    fun dueLabel(task: Task, today: String): String {
        val step = SubtaskSchedule.currentStep(task)
        val parts = mutableListOf<String>()
        if (step != null) {
            parts += "➡️ ${step.text}"
            step.deadline?.let { parts += dateLabel(it, today) }
        }
        val deadline = task.deadline
        when {
            deadline == null -> if (step == null) parts += task.getPriority().displayName
            step?.deadline != null -> if (deadline != step.deadline) parts += "fin ${DateUtils.format(deadline)}"
            else -> parts += dateLabel(deadline, today)
        }
        return parts.joinToString(" · ")
    }

    private fun dateLabel(date: String, today: String): String = when {
        date < today -> "en retard · ${DateUtils.format(date)}"
        date == today -> "aujourd'hui"
        date == DateUtils.addDays(today, 1) -> "demain"
        else -> DateUtils.format(date)
    }
}
