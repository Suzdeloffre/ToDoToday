package com.example.todotoday.data.repository

import com.example.todotoday.data.db.CategoryDao
import com.example.todotoday.data.db.TaskDao
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Task
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Deadline escalation: computed from the base priority, so it is reversible. */
class TaskRepositoryEscalationTest {

    private val today = LocalDate.now()
    private val tasks = mutableListOf<Task>()
    private val repo = TaskRepository(EscalationDao(tasks), NoCategoryDao())

    private fun d(offset: Long) = today.plusDays(offset).toString()

    private fun add(base: Priority, deadline: String?, completed: Boolean = false): Task {
        val t = Task(
            id = tasks.size + 1L, title = "t", categoryId = 1,
            priority = base.name, basePriority = base.name,
            deadline = deadline, isCompleted = completed
        )
        tasks += t
        return t
    }

    private fun priorityOf(id: Long) = tasks.first { it.id == id }.priority

    @Test
    fun appliesTheEscalationTable() {
        val cases = mapOf(
            Priority.OTHER to Priority.URGENT,
            Priority.QUICK to Priority.URGENT,
            Priority.IMPORTANT to Priority.IMPORTANT_URGENT,
            Priority.URGENT to Priority.IMPORTANT_URGENT,
            Priority.IMPORTANT_URGENT to Priority.IMPORTANT_URGENT
        )
        for ((base, expected) in cases) {
            assertEquals(expected, TaskRepository.effectivePriority(base, 3, 3))
            assertEquals(expected, TaskRepository.effectivePriority(base, -2, 3)) // overdue
            assertEquals(base, TaskRepository.effectivePriority(base, 4, 3))
        }
    }

    @Test
    fun urgentBecomesImportantUrgentWhenDeadlineIsClose() = runBlocking {
        val t = add(Priority.URGENT, d(2))
        repo.runAutoEscalation(3)
        assertEquals(Priority.IMPORTANT_URGENT.name, priorityOf(t.id))
    }

    @Test
    fun escalationIsReversible() = runBlocking {
        val t = add(Priority.OTHER, d(2))
        repo.runAutoEscalation(3)
        assertEquals(Priority.URGENT.name, priorityOf(t.id))

        // Deadline moved away: back to the base priority
        tasks.replaceAll { it.copy(deadline = d(10)) }
        repo.runAutoEscalation(3)
        assertEquals(Priority.OTHER.name, priorityOf(t.id))

        // Threshold raised: escalated again; then lowered: back down
        repo.runAutoEscalation(15)
        assertEquals(Priority.URGENT.name, priorityOf(t.id))
        repo.runAutoEscalation(3)
        assertEquals(Priority.OTHER.name, priorityOf(t.id))
    }

    @Test
    fun noDeadlineKeepsTheBasePriority() = runBlocking {
        // e.g. the deadline was cleared while the stored priority was escalated
        val t = add(Priority.IMPORTANT, null)
        tasks.replaceAll { it.copy(priority = Priority.IMPORTANT_URGENT.name) }
        repo.runAutoEscalation(3)
        assertEquals(Priority.IMPORTANT.name, priorityOf(t.id))
    }

    @Test
    fun manualPriorityDoesNotBlockEscalation_andCompletedTasksAreLeftAlone() = runBlocking {
        val manual = add(Priority.QUICK, d(0))
        tasks.replaceAll { it.copy(isManualPriority = true) }
        val done = add(Priority.OTHER, d(0), completed = true)
        repo.runAutoEscalation(3)
        assertEquals(Priority.URGENT.name, priorityOf(manual.id))
        assertEquals(Priority.OTHER.name, priorityOf(done.id))
    }

    private class EscalationDao(val tasks: MutableList<Task>) : TaskDao {
        override suspend fun getAllIncompleteList() = tasks.filter { !it.isCompleted }
        override suspend fun update(task: Task) { tasks.replaceAll { if (it.id == task.id) task else it } }

        override fun getAll(): Flow<List<Task>> = flowOf(tasks)
        override fun getByCategory(categoryId: Long): Flow<List<Task>> = flowOf(tasks)
        override fun getActive(today: String): Flow<List<Task>> = flowOf(tasks)
        override fun getActiveByCategory(today: String, categoryId: Long): Flow<List<Task>> = flowOf(tasks)
        override fun getAllActive(): Flow<List<Task>> = flowOf(tasks)
        override fun getAllActiveByCategory(categoryId: Long): Flow<List<Task>> = flowOf(tasks)
        override fun getCompletedToday(today: String): Flow<List<Task>> = flowOf(emptyList())
        override fun getCompletedTodayByCategory(today: String, categoryId: Long): Flow<List<Task>> = flowOf(emptyList())
        override fun getCompleted(): Flow<List<Task>> = flowOf(emptyList())
        override suspend fun getCompletedList() = emptyList<Task>()
        override suspend fun getActiveList(today: String) = emptyList<Task>()
        override suspend fun getTasksWithDeadline() = emptyList<Task>()
        override suspend fun getTasksDueOn(date: String) = emptyList<Task>()
        override suspend fun getById(id: Long): Task? = tasks.find { it.id == id }
        override suspend fun insert(task: Task): Long = task.id
        override suspend fun delete(task: Task) {}
        override suspend fun deleteAllCompleted() {}
        override suspend fun deleteCompletedBefore(beforeDate: String) {}
        override suspend fun getCompletedInRange(startDate: String, endDate: String) = emptyList<Task>()
        override fun getCompletedInRangeFlow(startDate: String, endDate: String): Flow<List<Task>> = flowOf(emptyList())
        override suspend fun getSpawnedFrom(uuid: String): Task? = null
        override suspend fun deletePendingInSeries(seriesUuid: String) {}
        override suspend fun getCount() = tasks.size
    }

    private class NoCategoryDao : CategoryDao {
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
