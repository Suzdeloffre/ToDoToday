package com.example.todotoday.functional

import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.recurrence.RecurrenceRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TaskLifecycleTest : DbTestBase() {

    @Test fun tickMovesToCompletedToday_untickBringsItBack() = runBlocking { // A-01, A-02
        val t = add(task("a"))
        repo.toggleTaskComplete(t)
        assertEquals(listOf("a"), repo.getCompletedToday().first().map { it.title })
        assertTrue(repo.getActiveTasks().first().none { it.id == t.id })

        repo.toggleTaskComplete(get(t.id))
        assertTrue(repo.getCompletedToday().first().isEmpty())
        assertEquals(listOf(t.id), repo.getActiveTasks().first().map { it.id })
    }

    @Test fun recurringTick_createsNextOccurrence_untickRemovesIt() = runBlocking { // A-02, A-24
        val rule = RecurrenceRule.daily(1).toJson()
        val t = add(task("r", deadline = d(0), recurrenceJson = rule))
        repo.toggleTaskComplete(t)
        assertEquals(2, repo.getAllTasks().first().size)
        val next = repo.getAllTasks().first().first { !it.isCompleted }
        assertEquals(d(1), next.deadline)

        repo.toggleTaskComplete(get(t.id))
        val all = repo.getAllTasks().first()
        assertEquals(1, all.size)
        assertFalse(all[0].isCompleted)
    }

    @Test fun completedYesterday_hiddenFromViews_butCountedInStats() = runBlocking { // A-03, A-04, A-19
        val t = add(task("old", deadline = d(-3)))
        repo.toggleTaskComplete(t)
        // pretend it was done yesterday
        db.taskDao().update(get(t.id).copy(completedDate = d(-1)))

        assertTrue(repo.getCompletedToday().first().isEmpty())
        assertTrue(repo.getActiveTasks().first().isEmpty())
        assertTrue(repo.getAllActiveTasks().first().isEmpty())
        assertEquals(1, repo.getCompletedInRange(d(-7), d(0)).size)
        val stats = repo.getDeadlineStats(d(-7), d(0))
        assertEquals(1, stats.late1to3 + stats.lateMore3 + stats.onTime)
        assertEquals(1, stats.late1to3) // deadline -3, done -1: 2 days late
    }

    @Test fun completedTasksAreNeverDeletedAutomatically() = runBlocking { // A-04
        val t = add(task("keep"))
        repo.toggleTaskComplete(t)
        db.taskDao().update(get(t.id).copy(completedDate = d(-40)))
        repo.runAutoEscalation(3)
        assertNotNull(repo.getTaskById(t.id))
        assertEquals(1, repo.getCompletedTasks().first().size)
    }

    @Test fun escalationIsReversibleOnRealDb() = runBlocking { // A-05, A-06, A-07, A-09
        val t = add(task("e", priority = Priority.OTHER, deadline = d(2)))
        assertTrue(repo.runAutoEscalation(3))
        assertEquals("URGENT", get(t.id).priority)
        assertEquals("OTHER", get(t.id).basePriority)

        repo.updateTask(get(t.id).copy(deadline = d(10)))
        repo.runAutoEscalation(3)
        assertEquals("OTHER", get(t.id).priority)

        repo.updateTask(get(t.id).copy(deadline = null))
        assertFalse(repo.runAutoEscalation(3))
        assertEquals("OTHER", get(t.id).priority)
    }

    @Test fun manualPriorityChange_becomesBasePriority() = runBlocking { // A-09
        val t = add(task("m", priority = Priority.OTHER))
        repo.saveEditedTask(t, t.copy(priority = Priority.IMPORTANT.name))
        assertEquals("IMPORTANT", get(t.id).basePriority)
    }

    @Test fun deadlineIsOptional() = runBlocking { // A-12
        val t = add(task("nodl", deadline = null))
        assertNull(get(t.id).deadline)
        assertEquals(1, repo.getActiveTasks().first().size)
    }

    @Test fun categoryDeletion_movesTasksThenDeletes() = runBlocking { // A-14
        val a = add(task("a", categoryId = 2))
        val b = add(task("b", categoryId = 2))
        repo.toggleTaskComplete(b) // completed ones move too
        val dao = db.categoryDao()
        assertEquals(2, dao.countTasks(2))

        dao.moveTasksAndDelete(dao.getById(2)!!, 3)

        assertNull(dao.getById(2))
        assertEquals(3L, get(a.id).categoryId)
        assertEquals(3L, get(b.id).categoryId)
        assertEquals(6, dao.count())
    }

    @Test fun deletingCategoryWithoutMoving_wouldCascade_soUiMustMoveFirst() = runBlocking { // A-14
        val a = add(task("a", categoryId = 2))
        db.categoryDao().delete(db.categoryDao().getById(2)!!)
        assertNull(repo.getTaskById(a.id)) // documents the FK cascade the move prevents
    }
}
