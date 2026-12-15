package com.example.todotoday.functional

import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.SubtaskSchedule
import com.example.todotoday.data.recurrence.RecurrenceRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Cadeau pour papa": the task moves through the priorities as its steps are ticked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SubtaskDeadlineTest : DbTestBase() {

    private fun tick(id: Long, index: Int) = runBlocking {
        val t = get(id)
        val steps = SubtaskSchedule.parse(t.subtasksJson).toMutableList()
        steps[index] = steps[index].copy(isDone = true)
        repo.updateTask(t.copy(subtasksJson = SubtaskSchedule.encode(steps)))
        repo.runAutoEscalation(3)
    }

    @Test fun giftForDad_priorityFollowsTheSteps() = runBlocking { // A-29, A-30
        val steps = listOf(
            Subtask("Trouver l'idée", deadline = d(10), priority = Priority.IMPORTANT.name),
            Subtask("Commander le cadeau", deadline = d(2), priority = Priority.QUICK.name),
            Subtask("Emballer", deadline = d(20))
        )
        val t = add(task("Cadeau pour papa", priority = Priority.OTHER, deadline = d(21))
            .copy(subtasksJson = SubtaskSchedule.encode(steps)))
        repo.runAutoEscalation(3)
        assertEquals(Priority.IMPORTANT.name, get(t.id).priority)   // idea: important, far

        tick(t.id, 0)
        assertEquals(Priority.URGENT.name, get(t.id).priority)      // order: quick, but due in 2 days

        tick(t.id, 1)
        assertEquals(Priority.OTHER.name, get(t.id).priority)       // wrap: task priority, far

        // Unticking a step brings the task back to that step
        val back = SubtaskSchedule.parse(get(t.id).subtasksJson).toMutableList()
        back[1] = back[1].copy(isDone = false)
        repo.updateTask(get(t.id).copy(subtasksJson = SubtaskSchedule.encode(back)))
        repo.runAutoEscalation(3)
        assertEquals(Priority.URGENT.name, get(t.id).priority)
    }

    @Test fun manualPriorityChange_onTheCurrentStep_survivesEscalation() = runBlocking { // A-31
        val t = add(task(priority = Priority.OTHER).copy(
            subtasksJson = SubtaskSchedule.encode(listOf(Subtask("a", priority = Priority.QUICK.name)))
        ))
        repo.changePriority(t, Priority.IMPORTANT)
        repo.runAutoEscalation(3)
        assertEquals(Priority.IMPORTANT.name, get(t.id).priority)
        assertEquals(Priority.OTHER.name, get(t.id).basePriority)
    }

    @Test fun recurringTask_nextOccurrenceShiftsStepDeadlines() = runBlocking { // A-32
        val t = add(task("r", deadline = d(0), recurrenceJson = RecurrenceRule.daily(7).toJson()).copy(
            subtasksJson = SubtaskSchedule.encode(listOf(Subtask("prep", isDone = true, deadline = d(-2))))
        ))
        repo.toggleTaskComplete(t)
        val next = repo.getAllTasks().first().first { !it.isCompleted }
        assertEquals(d(7), next.deadline)
        val step = SubtaskSchedule.parse(next.subtasksJson).single()
        assertEquals(d(5), step.deadline)
        assertEquals(false, step.isDone)
    }
}
