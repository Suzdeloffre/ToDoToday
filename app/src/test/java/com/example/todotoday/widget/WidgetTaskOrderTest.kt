package com.example.todotoday.widget

import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Test

/** A-21: widget order. */
class WidgetTaskOrderTest {
    private fun t(id: Long, p: Priority, deadline: String? = null) =
        Task(id = id, title = "t$id", categoryId = 1, priority = p.name, deadline = deadline)

    @Test fun overdueFirst_thenPriority_thenDeadline() { // A-21
        val today = "2026-12-02"
        val list = listOf(
            t(1, Priority.IMPORTANT_URGENT),
            t(2, Priority.QUICK, "2026-12-01"),
            t(3, Priority.URGENT, "2026-12-05"),
            t(4, Priority.URGENT, "2026-12-03"),
            t(5, Priority.IMPORTANT, "2026-11-20"),
            t(6, Priority.URGENT)
        )
        assertEquals(listOf(5L, 2L, 1L, 4L, 3L, 6L), WidgetTaskOrder.sort(list, today).map { it.id })
    }

    @Test fun dueTodayIsNotOverdue() { // A-21
        assertEquals(false, WidgetTaskOrder.isOverdue(t(1, Priority.OTHER, "2026-12-02"), "2026-12-02"))
    }
}
