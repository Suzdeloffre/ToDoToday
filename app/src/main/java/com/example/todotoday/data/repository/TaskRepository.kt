package com.example.todotoday.data.repository

import com.example.todotoday.data.db.CategoryDao
import com.example.todotoday.data.db.TaskDao
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Task
import com.example.todotoday.util.DateUtils
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val taskDao: TaskDao,
    private val categoryDao: CategoryDao
) {
    // ── Tasks ──────────────────────────────────────────
    fun getActiveTasks(): Flow<List<Task>> = taskDao.getActive(DateUtils.today())

    fun getActiveTasksByCategory(categoryId: Long): Flow<List<Task>> =
        taskDao.getActiveByCategory(DateUtils.today(), categoryId)

    // For MATRIX & CALENDAR views: all active tasks without startDate filter
    fun getAllActiveTasks(): Flow<List<Task>> = taskDao.getAllActive()

    fun getAllActiveTasksByCategory(categoryId: Long): Flow<List<Task>> =
        taskDao.getAllActiveByCategory(categoryId)

    fun getAllTasks(): Flow<List<Task>> = taskDao.getAll()

    fun getCompletedTasks(): Flow<List<Task>> = taskDao.getCompleted()

    suspend fun getTaskById(id: Long): Task? = taskDao.getById(id)

    suspend fun insertTask(task: Task): Long = taskDao.insert(task)

    suspend fun updateTask(task: Task) = taskDao.update(task)

    suspend fun deleteTask(task: Task) = taskDao.delete(task)

    suspend fun toggleTaskComplete(task: Task) {
        val completionDate = DateUtils.today()
        val updated = task.copy(
            isCompleted = !task.isCompleted,
            completedDate = if (!task.isCompleted) completionDate else null
        )
        taskDao.update(updated)

        // Only create next occurrence when marking as DONE (not when un-checking)
        if (!task.isCompleted && task.recurrenceJson != null) {
            try {
                val recurrence = kotlinx.serialization.json.Json
                    .decodeFromString<com.example.todotoday.data.model.RecurrenceType>(task.recurrenceJson)

                // Base = today (completion date), not the original deadline
                // This means "every 7 days FROM when you finished it"
                val nextStartDate: String
                val nextDeadline: String?

                if (task.startDate != null && task.deadline != null) {
                    // Task had both start and deadline: keep the same duration window
                    val duration = DateUtils.daysBetween(task.startDate, task.deadline)
                    // Calculate the next startDate from completion date
                    nextStartDate = DateUtils.calculateNextRecurrenceDate(completionDate, recurrence)
                    nextDeadline = DateUtils.addDays(nextStartDate, duration)
                } else if (task.deadline != null) {
                    // Task had only a deadline: next occurrence = completionDate + interval
                    val nextDate = DateUtils.calculateNextRecurrenceDate(completionDate, recurrence)
                    // Keep original startDate relative gap if any, else use nextDate as start
                    nextStartDate = nextDate
                    nextDeadline = nextDate
                } else {
                    // Task had only a startDate
                    nextStartDate = DateUtils.calculateNextRecurrenceDate(completionDate, recurrence)
                    nextDeadline = null
                }

                val newTask = task.copy(
                    id = 0,
                    isCompleted = false,
                    completedDate = null,
                    // startDate controls visibility: hidden until that day arrives
                    startDate = nextStartDate,
                    deadline = if (task.deadline != null) nextDeadline else null,
                    createdAt = System.currentTimeMillis()
                )
                taskDao.insert(newTask)
            } catch (e: Exception) {
                // Silently ignore malformed recurrenceJson
            }
        }
    }

    // ── Categories ─────────────────────────────────────
    fun getCategories(): Flow<List<Category>> = categoryDao.getAll()

    suspend fun getCategoryById(id: Long): Category? = categoryDao.getById(id)

    suspend fun insertCategory(category: Category) = categoryDao.insert(category)

    suspend fun updateCategory(category: Category) = categoryDao.update(category)

    suspend fun deleteCategory(category: Category) = categoryDao.delete(category)

    // ── Auto-Priority Escalation ───────────────────────
    /**
     * Vérifie toutes les tâches avec deadline et monte la priorité
     * si la deadline est à <= thresholdDays jours.
     * La priorité manuelle prime toujours.
     */
    suspend fun runAutoEscalation(thresholdDays: Int) {
        val tasks = taskDao.getTasksWithDeadline()
        for (task in tasks) {
            if (task.isManualPriority) continue

            val daysLeft = DateUtils.daysUntil(task.deadline) ?: continue
            if (daysLeft > thresholdDays) continue

            val currentPriority = task.getPriority()
            val newPriority = currentPriority.escalateForDeadline()

            if (newPriority != currentPriority) {
                taskDao.update(task.copy(priority = newPriority.name, isManualPriority = false))
            }
        }
    }

    private fun Priority.escalateForDeadline(): Priority = when (this) {
        Priority.OTHER -> Priority.URGENT
        Priority.IMPORTANT -> Priority.IMPORTANT_URGENT
        Priority.QUICK -> Priority.URGENT
        Priority.URGENT -> Priority.IMPORTANT_URGENT
        Priority.IMPORTANT_URGENT -> Priority.IMPORTANT_URGENT
    }

    // ── Statistics ──────────────────────────────────────
    suspend fun getCompletedInRange(startDate: String, endDate: String): List<Task> =
        taskDao.getCompletedInRange(startDate, endDate)

    suspend fun deleteAllCompletedTasks() = taskDao.deleteAllCompleted()

    suspend fun deleteCompletedBefore(date: String) = taskDao.deleteCompletedBefore(date)

    data class DeadlineStats(
        val onTime: Int,
        val late1to3: Int,
        val lateMore3: Int
    )

    suspend fun getDeadlineStats(startDate: String, endDate: String): DeadlineStats {
        val tasks = taskDao.getCompletedInRange(startDate, endDate)
        var onTime = 0
        var late1to3 = 0
        var lateMore3 = 0

        for (task in tasks) {
            val deadline = task.deadline ?: continue
            val completed = task.completedDate ?: continue
            val daysLate = DateUtils.daysBetween(deadline, completed)
            when {
                daysLate <= 0 -> onTime++
                daysLate in 1..3 -> late1to3++
                else -> lateMore3++
            }
        }
        return DeadlineStats(onTime, late1to3, lateMore3)
    }
}
