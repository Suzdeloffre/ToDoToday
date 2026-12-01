package com.example.todotoday.provider

import com.example.todotoday.data.model.Task
import java.time.LocalDate

/** Pure selection logic of [TaskContentProvider], kept apart so it can be unit tested. */
object TaskQueries {

    /** True when the `scope` query parameter asks for the deadlines. */
    fun isDeadlinesScope(scope: String?): Boolean =
        scope.equals(TodoTaskContract.SCOPE_DEADLINES, ignoreCase = true)

    /**
     * Tasks not completed whose deadline is overdue or falls within [daysAhead] days of [today]
     * (inclusive), sorted by deadline then sortIndex. The start date is ignored on purpose:
     * a deadline matters even if the task is not visible in today's list yet.
     */
    fun upcomingDeadlines(tasks: List<Task>, today: LocalDate, daysAhead: Long): List<Task> {
        val last = today.plusDays(daysAhead)
        return tasks
            .mapNotNull { task ->
                if (task.isCompleted) return@mapNotNull null
                val date = task.deadline?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: return@mapNotNull null
                if (date > last) null else date to task
            }
            .sortedWith(compareBy({ it.first }, { it.second.sortIndex }, { it.second.createdAt }))
            .map { it.second }
    }
}
