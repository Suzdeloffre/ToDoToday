package com.example.todotoday.widget

import com.example.todotoday.data.model.Task

/** Pure ordering of the widget list: overdue first, then priority, then deadline. */
object WidgetTaskOrder {
    fun isOverdue(task: Task, today: String): Boolean = task.deadline?.let { it < today } == true

    fun sort(tasks: List<Task>, today: String): List<Task> = tasks.sortedWith(
        compareBy<Task> { !isOverdue(it, today) }
            .thenBy { it.getPriority().sortOrder }
            .thenBy { it.deadline ?: "9999-12-31" }
    )
}
