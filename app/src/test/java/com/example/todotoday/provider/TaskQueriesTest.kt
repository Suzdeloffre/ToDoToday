package com.example.todotoday.provider

import com.example.todotoday.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskQueriesTest {

    private val today = LocalDate.of(2026, 12, 2)

    private fun task(id: Long, deadline: String?, done: Boolean = false, sortIndex: Int = 0) =
        Task(id = id, title = "T$id", categoryId = 1, deadline = deadline, isCompleted = done, sortIndex = sortIndex)

    @Test
    fun scopeParameter() {
        assertTrue(TaskQueries.isDeadlinesScope("deadlines"))
        assertTrue(TaskQueries.isDeadlinesScope("DEADLINES"))
        assertFalse(TaskQueries.isDeadlinesScope(null))
        assertFalse(TaskQueries.isDeadlinesScope("today"))
    }

    @Test
    fun keepsOverdueAndNextSevenDays_sortedByDeadline() {
        val result = TaskQueries.upcomingDeadlines(
            listOf(
                task(1, "2026-12-09"),            // today + 7: included
                task(2, "2026-12-10"),            // today + 8: too far
                task(3, "2026-11-20"),            // overdue: included
                task(4, "2026-12-02"),            // today
                task(5, null),                    // no deadline
                task(6, "2026-12-03", done = true),
                task(7, "pas une date")           // malformed: ignored
            ),
            today, daysAhead = 7
        )
        assertEquals(listOf(3L, 4L, 1L), result.map { it.id })
    }

    @Test
    fun sameDeadlineFollowsSortIndex() {
        val result = TaskQueries.upcomingDeadlines(
            listOf(task(1, "2026-12-04", sortIndex = 2), task(2, "2026-12-04", sortIndex = 1)),
            today, daysAhead = 7
        )
        assertEquals(listOf(2L, 1L), result.map { it.id })
    }
}
