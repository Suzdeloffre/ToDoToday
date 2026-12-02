package com.example.todotoday.data.repository

import com.example.todotoday.data.db.CategoryDao
import com.example.todotoday.data.db.TaskDao
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.Task
import com.example.todotoday.data.recurrence.RecurrenceRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Ticking / un-ticking recurring tasks, on an in-memory database.
 * Covers the bugs of the old version: duplicates, inherited subtasks / priority,
 * occurrence not removed when un-ticking, ticking from Retrofutur breaking the series.
 */
class TaskRepositoryRecurrenceTest {

    private val today = LocalDate.now()
    private val dao = FakeTaskDao()
    private val repo = TaskRepository(dao, FakeCategoryDao())

    private fun d(offset: Long) = today.plusDays(offset).toString()

    private fun newTask(rule: RecurrenceRule?, start: String? = d(0), deadline: String? = d(0), subtasks: List<Subtask> = emptyList()) =
        runBlocking {
            val id = repo.insertTask(
                Task(
                    title = "Arroser les plantes",
                    categoryId = 1,
                    priority = Priority.QUICK.name,
                    startDate = start,
                    deadline = deadline,
                    recurrenceJson = rule?.toJson(),
                    subtasksJson = if (subtasks.isEmpty()) null else Json.encodeToString(subtasks)
                )
            )
            dao.byId(id)
        }

    @Test
    fun tickingCreatesTheNextOccurrenceWithFreshState() = runBlocking {
        val task = newTask(
            RecurrenceRule.weekly(listOf(today.dayOfWeek.value)),
            subtasks = listOf(Subtask("Salon", isDone = true), Subtask("Balcon", isDone = true))
        )
        // automatic escalation happened on this occurrence
        dao.update(dao.byId(task.id).copy(priority = Priority.URGENT.name))

        repo.toggleTaskComplete(dao.byId(task.id))

        val done = dao.byId(task.id)
        assertTrue(done.isCompleted)
        val next = dao.tasks.single { !it.isCompleted }
        assertEquals(d(7), next.deadline)
        assertEquals(d(7), next.startDate)
        assertEquals(task.uuid, next.spawnedFromUuid)
        assertEquals(task.seriesUuid, next.seriesUuid)
        assertEquals("base priority, not the escalated one", Priority.QUICK.name, next.priority)
        val subtasks = Json.decodeFromString<List<Subtask>>(next.subtasksJson!!)
        assertTrue("subtasks unchecked", subtasks.none { it.isDone })
    }

    @Test
    fun untickingRemovesTheCreatedOccurrence_andRetickingDoesNotDuplicate() = runBlocking {
        val task = newTask(RecurrenceRule.daily())
        repeat(3) {
            repo.toggleTaskComplete(dao.byId(task.id)) // tick
            repo.toggleTaskComplete(dao.byId(task.id)) // untick
        }
        assertEquals("only the original remains", 1, dao.tasks.size)
        assertFalse(dao.byId(task.id).isCompleted)

        repo.toggleTaskComplete(dao.byId(task.id))
        assertEquals(2, dao.tasks.size)
    }

    @Test
    fun tickingTwiceFromRetrofuturCreatesOnlyOneOccurrence() = runBlocking {
        val task = newTask(RecurrenceRule.daily())
        repo.setTaskCompleted(task.id, true)
        repo.setTaskCompleted(task.id, true) // the widget sends the same order twice
        assertEquals(2, dao.tasks.size)
        assertEquals(1, dao.tasks.count { !it.isCompleted })
    }

    @Test
    fun untickingKeepsANextOccurrenceThatWasAlreadyDone() = runBlocking {
        val task = newTask(RecurrenceRule.daily())
        repo.toggleTaskComplete(dao.byId(task.id))
        val next = dao.tasks.single { !it.isCompleted }
        repo.toggleTaskComplete(next) // next one done too
        repo.toggleTaskComplete(dao.byId(task.id)) // un-tick the first one
        assertNotNull("the done occurrence is history: kept", dao.tasks.find { it.id == next.id })
    }

    @Test
    fun visibilityWindowIsKept() = runBlocking {
        // visible 2 days before its deadline
        val task = newTask(RecurrenceRule.daily(interval = 3, anchor = RecurrenceRule.Anchor.COMPLETION), start = d(-2), deadline = d(0))
        repo.toggleTaskComplete(dao.byId(task.id))
        val next = dao.tasks.single { !it.isCompleted }
        assertEquals(d(3), next.deadline)
        assertEquals(d(1), next.startDate)
    }

    @Test
    fun nonRecurringTaskDoesNotRepeat() = runBlocking {
        val task = newTask(null)
        repo.toggleTaskComplete(dao.byId(task.id))
        assertEquals(1, dao.tasks.size)
        assertNull(dao.byId(task.id).seriesUuid)
    }

    @Test
    fun seriesStopsAfterItsEndDate() = runBlocking {
        val task = newTask(RecurrenceRule.daily().copy(until = d(0)))
        repo.toggleTaskComplete(dao.byId(task.id))
        assertEquals(1, dao.tasks.size)
    }

    @Test
    fun skippingAnOccurrenceKeepsTheSeriesGoing() = runBlocking {
        val task = newTask(RecurrenceRule.weekly(listOf(today.dayOfWeek.value)))
        repo.skipOccurrence(dao.byId(task.id))
        val next = dao.tasks.single()
        assertEquals("this one is gone, the next one exists", d(7), next.deadline)
        assertEquals(task.seriesUuid, next.seriesUuid)
        assertFalse(next.isCompleted)
    }

    @Test
    fun deletingTheSeriesKeepsTheHistory() = runBlocking {
        val task = newTask(RecurrenceRule.daily())
        repo.toggleTaskComplete(dao.byId(task.id)) // one done + one to do
        repo.deleteSeries(dao.tasks.single { !it.isCompleted })
        assertEquals("only the done occurrence remains", 1, dao.tasks.size)
        assertTrue(dao.tasks.single().isCompleted)
    }

    // ── In-memory DAOs ─────────────────────────────────────────────

    private class FakeTaskDao : TaskDao {
        val tasks = mutableListOf<Task>()
        private var nextId = 1L
        fun byId(id: Long) = tasks.first { it.id == id }

        override suspend fun insert(task: Task): Long {
            val saved = if (task.id == 0L) task.copy(id = nextId++) else task
            tasks.removeAll { it.id == saved.id || it.uuid == saved.uuid }
            tasks += saved
            return saved.id
        }
        override suspend fun update(task: Task) { tasks.replaceAll { if (it.id == task.id) task else it } }
        override suspend fun delete(task: Task) { tasks.removeAll { it.id == task.id } }
        override suspend fun getById(id: Long) = tasks.find { it.id == id }
        override suspend fun getSpawnedFrom(uuid: String) = tasks.find { it.spawnedFromUuid == uuid }
        override suspend fun getTasksWithDeadline() = tasks.filter { it.deadline != null && !it.isCompleted }
        override suspend fun getCount() = tasks.size
        override suspend fun deletePendingInSeries(seriesUuid: String) {
            tasks.removeAll { it.seriesUuid == seriesUuid && !it.isCompleted }
        }

        // Not used by these tests
        override fun getAll(): Flow<List<Task>> = flowOf(tasks)
        override fun getByCategory(categoryId: Long): Flow<List<Task>> = flowOf(tasks)
        override fun getActive(today: String): Flow<List<Task>> = flowOf(tasks)
        override fun getActiveByCategory(today: String, categoryId: Long): Flow<List<Task>> = flowOf(tasks)
        override fun getAllActive(): Flow<List<Task>> = flowOf(tasks)
        override fun getAllActiveByCategory(categoryId: Long): Flow<List<Task>> = flowOf(tasks)
        override fun getCompleted(): Flow<List<Task>> = flowOf(tasks)
        override fun getCompletedToday(today: String): Flow<List<Task>> = flowOf(tasks.filter { it.isCompleted && it.completedDate == today })
        override fun getCompletedTodayByCategory(today: String, categoryId: Long): Flow<List<Task>> =
            flowOf(tasks.filter { it.isCompleted && it.completedDate == today && it.categoryId == categoryId })
        override suspend fun getAllIncompleteList() = tasks.filter { !it.isCompleted }
        override suspend fun getCompletedList() = tasks.filter { it.isCompleted }
        override suspend fun getActiveList(today: String) = tasks.filter { !it.isCompleted }
        override suspend fun getTasksDueOn(date: String) = tasks.filter { it.deadline == date }
        override suspend fun deleteAllCompleted() { tasks.removeAll { it.isCompleted } }
        override suspend fun deleteCompletedBefore(beforeDate: String) {}
        override suspend fun getCompletedInRange(startDate: String, endDate: String) = emptyList<Task>()
        override fun getCompletedInRangeFlow(startDate: String, endDate: String): Flow<List<Task>> = flowOf(emptyList())
    }

    private class FakeCategoryDao : CategoryDao {
        override fun getAll(): Flow<List<Category>> = flowOf(emptyList())
        override suspend fun getAllList() = emptyList<Category>()
        override suspend fun getById(id: Long): Category? = null
        override suspend fun insert(category: Category) {}
        override suspend fun insertAll(categories: List<Category>) {}
        override suspend fun update(category: Category) {}
        override suspend fun delete(category: Category) {}
        override suspend fun countTasks(categoryId: Long) = 0
        override suspend fun count() = 0
        override suspend fun moveTasks(old: Long, target: Long) {}
        override suspend fun getAllTasksForBackup() = emptyList<Task>()
        override suspend fun insertTasksForBackup(tasks: List<Task>) {}
        override suspend fun deleteAllCategories() {}
    }
}
