package com.example.todotoday.widget

import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.SubtaskSchedule
import com.example.todotoday.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    private fun withSteps(id: Long, p: Priority, deadline: String?, vararg steps: Subtask) =
        t(id, p, deadline).copy(subtasksJson = SubtaskSchedule.encode(steps.toList()))

    @Test fun overdueStep_putsTheTaskFirst() { // A-35
        val today = "2026-12-02"
        val late = withSteps(1, Priority.OTHER, "2026-12-20", Subtask("idée", deadline = "2026-12-01"))
        val other = t(2, Priority.IMPORTANT_URGENT)
        assertEquals(true, WidgetTaskOrder.isOverdue(late, today))
        assertEquals(listOf(1L, 2L), WidgetTaskOrder.sort(listOf(other, late), today).map { it.id })
    }

    @Test fun dueLabel_showsTheCurrentStepAndItsDeadline() { // A-35
        val today = "2026-12-02"
        val gift = withSteps(
            1, Priority.URGENT, "2026-12-20",
            Subtask("Trouver l'idée", isDone = true, deadline = "2026-11-30"),
            Subtask("Commander", deadline = "2026-12-03")
        )
        val label = WidgetTaskOrder.dueLabel(gift, today)
        assertTrue(label, label.startsWith("➡️ Commander · demain · fin "))

        val noStepDate = withSteps(2, Priority.OTHER, "2026-12-02", Subtask("Emballer"))
        assertEquals("➡️ Emballer · aujourd'hui", WidgetTaskOrder.dueLabel(noStepDate, today))

        assertEquals("Urgent", WidgetTaskOrder.dueLabel(t(3, Priority.URGENT), today))
        assertTrue(WidgetTaskOrder.dueLabel(t(4, Priority.OTHER, "2026-11-30"), today).startsWith("en retard · "))
    }
}
