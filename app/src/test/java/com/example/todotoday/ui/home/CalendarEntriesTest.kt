package com.example.todotoday.ui.home

import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.SubtaskSchedule
import com.example.todotoday.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A-34: step deadlines in the calendar. */
class CalendarEntriesTest {
    private fun task(id: Long, deadline: String?, vararg steps: Subtask, done: Boolean = false) = Task(
        id = id, title = "t$id", categoryId = 1, priority = Priority.OTHER.name, deadline = deadline,
        isCompleted = done, subtasksJson = SubtaskSchedule.encode(steps.toList())
    )

    @Test fun stepsAppearOnTheirOwnDay_besideTheTaskDeadline() { // A-34
        val t = task(
            1, "2026-12-20",
            Subtask("idée", deadline = "2026-12-05", priority = Priority.IMPORTANT.name),
            Subtask("commander", deadline = "2026-12-12"),
            Subtask("emballer")
        )
        val map = CalendarEntries.byDate(listOf(t))
        assertEquals(setOf("2026-12-05", "2026-12-12", "2026-12-20"), map.keys)
        val idea = map.getValue("2026-12-05").single()
        assertEquals("idée", idea.step?.text)
        assertEquals(0, idea.stepIndex)
        assertEquals(Priority.IMPORTANT, idea.priority)
        assertEquals(1, map.getValue("2026-12-12").single().stepIndex)
        assertNull(map.getValue("2026-12-20").single().step)
    }

    @Test fun doneStepsAndCompletedTasksAreHidden_taskComesBeforeSteps() { // A-34
        val a = task(1, null, Subtask("fait", isDone = true, deadline = "2026-12-05"), Subtask("à faire", deadline = "2026-12-05"))
        val b = task(2, "2026-12-05")
        val c = task(3, "2026-12-05", Subtask("x", deadline = "2026-12-05"), done = true)
        val day = CalendarEntries.byDate(listOf(a, b, c)).getValue("2026-12-05")
        assertEquals(listOf(null, "à faire"), day.map { it.step?.text })
        assertTrue(day.none { it.task.id == 3L })
    }
}
