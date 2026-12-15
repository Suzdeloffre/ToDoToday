package com.example.todotoday.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Steps with their own deadline and priority (A-29 to A-32). */
class SubtaskScheduleTest {

    private val today = LocalDate.now()
    private fun d(offset: Long) = today.plusDays(offset).toString()

    private fun task(base: Priority, deadline: String?, vararg steps: Subtask) = Task(
        title = "Cadeau pour papa", categoryId = 1,
        priority = base.name, basePriority = base.name, deadline = deadline,
        subtasksJson = SubtaskSchedule.encode(steps.toList())
    )

    @Test fun currentStepIsTheFirstUnticked_inListOrder() { // A-29
        val steps = listOf(Subtask("idée", isDone = true), Subtask("acheter"), Subtask("emballer"))
        assertEquals("acheter", SubtaskSchedule.currentStep(steps)?.text)
        assertNull(SubtaskSchedule.currentStep(steps.map { it.copy(isDone = true) }))
    }

    @Test fun currentStepPriority_replacesTheTaskPriority() { // A-29
        val t = task(Priority.OTHER, d(30), Subtask("idée", priority = Priority.IMPORTANT.name), Subtask("emballer"))
        assertEquals(Priority.IMPORTANT, SubtaskSchedule.displayedPriority(t, 3))
    }

    @Test fun stepWithoutPriority_usesTheTaskBasePriority() { // A-29
        val t = task(Priority.QUICK, d(30), Subtask("idée"))
        assertEquals(Priority.QUICK, SubtaskSchedule.displayedPriority(t, 3))
    }

    @Test fun closeStepDeadline_escalatesEvenIfTaskDeadlineIsFar() { // A-30
        val t = task(Priority.OTHER, d(30), Subtask("commander", deadline = d(2), priority = Priority.QUICK.name))
        assertEquals(Priority.URGENT, SubtaskSchedule.displayedPriority(t, 3))
        assertEquals(d(2), SubtaskSchedule.drivingDeadline(t))
    }

    @Test fun closeTaskDeadline_escalatesEvenIfStepDeadlineIsLater() { // A-30
        val t = task(Priority.OTHER, d(1), Subtask("emballer", deadline = d(10), priority = Priority.IMPORTANT.name))
        assertEquals(Priority.IMPORTANT_URGENT, SubtaskSchedule.displayedPriority(t, 3))
    }

    @Test fun overdueStep_isEscalated() { // A-30
        val t = task(Priority.QUICK, null, Subtask("idée", deadline = d(-1)))
        assertEquals(Priority.URGENT, SubtaskSchedule.displayedPriority(t, 3))
    }

    @Test fun manualPriority_goesToTheCurrentStepWhenItHasOne() { // A-31
        val t = task(Priority.OTHER, null, Subtask("idée", isDone = true, priority = "IMPORTANT"), Subtask("acheter", priority = "QUICK"))
        val changed = SubtaskSchedule.withManualPriority(t, Priority.URGENT)
        val steps = SubtaskSchedule.parse(changed.subtasksJson)
        assertEquals("IMPORTANT", steps[0].priority)
        assertEquals("URGENT", steps[1].priority)
        assertEquals(Priority.OTHER.name, changed.basePriority)
        assertEquals(Priority.URGENT, SubtaskSchedule.displayedPriority(changed, 3))
    }

    @Test fun manualPriority_goesToTheTaskWhenTheStepHasNone() { // A-31
        val t = task(Priority.OTHER, null, Subtask("acheter"))
        val changed = SubtaskSchedule.withManualPriority(t, Priority.IMPORTANT)
        assertEquals(Priority.IMPORTANT.name, changed.basePriority)
        assertEquals(t.subtasksJson, changed.subtasksJson)
    }

    @Test fun nextOccurrence_unticksStepsAndShiftsTheirDeadlines() { // A-32
        val json = SubtaskSchedule.encode(listOf(Subtask("a", isDone = true, deadline = "2026-12-10"), Subtask("b")))
        val next = SubtaskSchedule.parse(SubtaskSchedule.resetForNextOccurrence(json, 7))
        assertTrue(next.none { it.isDone })
        assertEquals("2026-12-17", next[0].deadline)
        assertNull(next[1].deadline)
    }

    @Test fun oldJsonWithoutTheNewFields_isStillRead_andNullsAreNotWritten() { // regression: stored data
        val old = """[{"text":"idée","isDone":true},{"text":"emballer"}]"""
        val steps = SubtaskSchedule.parse(old)
        assertEquals(listOf(Subtask("idée", true), Subtask("emballer")), steps)
        assertEquals(old, SubtaskSchedule.encode(steps))
    }
}
