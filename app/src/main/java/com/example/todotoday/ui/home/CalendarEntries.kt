package com.example.todotoday.ui.home

import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.SubtaskSchedule
import com.example.todotoday.data.model.Task

/**
 * What the calendar shows on a day: a task due that day, or one of its steps due that day
 * ([stepIndex] = position of the step in the task's subtasks).
 */
data class CalendarEntry(val task: Task, val step: Subtask? = null, val stepIndex: Int = -1) {
    val isStep: Boolean get() = step != null

    /** Colour of the dot: the step's own priority, else the task's displayed one. */
    val priority: Priority
        get() = step?.priority?.let(Priority::fromName) ?: task.getPriority()
}

object CalendarEntries {
    /** Pending tasks by deadline, plus their unticked steps by step deadline; tasks first each day. */
    fun byDate(tasks: List<Task>): Map<String, List<CalendarEntry>> {
        val entries = mutableListOf<Pair<String, CalendarEntry>>()
        for (task in tasks) {
            if (task.isCompleted) continue
            task.deadline?.let { entries += it to CalendarEntry(task) }
            SubtaskSchedule.parse(task.subtasksJson).forEachIndexed { index, step ->
                val d = step.deadline
                if (d != null && !step.isDone && step.text.isNotBlank()) {
                    entries += d to CalendarEntry(task, step, index)
                }
            }
        }
        return entries.groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.sortedBy { it.isStep } }
    }
}
