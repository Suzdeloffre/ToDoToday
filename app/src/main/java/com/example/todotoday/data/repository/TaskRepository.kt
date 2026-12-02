package com.example.todotoday.data.repository

import com.example.todotoday.data.db.CategoryDao
import com.example.todotoday.data.db.TaskDao
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.Task
import com.example.todotoday.data.recurrence.RecurrenceEngine
import com.example.todotoday.data.recurrence.RecurrenceRule
import com.example.todotoday.util.DateUtils
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Single entry point for task changes (app, widget, Retrofutur via the ContentProvider),
 * so the recurrence rules are applied the same way everywhere.
 */
class TaskRepository(
    private val taskDao: TaskDao,
    private val categoryDao: CategoryDao,
    private val database: RoomDatabase? = null
) {
    private val json = Json { ignoreUnknownKeys = true }

    // ── Tasks ──────────────────────────────────────────
    fun getActiveTasks(): Flow<List<Task>> = taskDao.getActive(DateUtils.today())

    fun getActiveTasksByCategory(categoryId: Long): Flow<List<Task>> =
        taskDao.getActiveByCategory(DateUtils.today(), categoryId)

    // For MATRIX & CALENDAR views: all active tasks without startDate filter
    fun getAllActiveTasks(): Flow<List<Task>> = taskDao.getAllActive()

    fun getAllActiveTasksByCategory(categoryId: Long): Flow<List<Task>> =
        taskDao.getAllActiveByCategory(categoryId)

    fun getCompletedToday(): Flow<List<Task>> = taskDao.getCompletedToday(DateUtils.today())

    fun getCompletedTodayByCategory(categoryId: Long): Flow<List<Task>> =
        taskDao.getCompletedTodayByCategory(DateUtils.today(), categoryId)

    fun getAllTasks(): Flow<List<Task>> = taskDao.getAll()

    fun getCompletedTasks(): Flow<List<Task>> = taskDao.getCompleted()

    suspend fun getTaskById(id: Long): Task? = taskDao.getById(id)

    /** New task: a recurring one starts its own series, seeded on its due date. */
    suspend fun insertTask(task: Task): Long {
        val rule = RecurrenceRule.fromJson(task.recurrenceJson)
        val prepared = task.copy(
            basePriority = task.priority,
            seriesUuid = if (rule != null) (task.seriesUuid ?: UUID.randomUUID().toString()) else null,
            recurrenceSeed = if (rule != null) referenceDate(task) else null,
            recurrenceJson = rule?.toJson(),
            updatedAt = System.currentTimeMillis()
        )
        return taskDao.insert(prepared)
    }

    /** Technical update (order, subtasks, escalation…): keeps the series as it is. */
    suspend fun updateTask(task: Task) = taskDao.update(task.copy(updatedAt = System.currentTimeMillis()))

    /**
     * Update from the task editor. If the rule or the dates changed, the series is re-seeded
     * on the new due date; the chosen priority becomes the base priority.
     */
    suspend fun saveEditedTask(before: Task, after: Task) {
        val rule = RecurrenceRule.fromJson(after.recurrenceJson)
        val scheduleChanged = after.recurrenceJson != before.recurrenceJson ||
            after.startDate != before.startDate || after.deadline != before.deadline
        taskDao.update(
            after.copy(
                basePriority = after.priority,
                recurrenceJson = rule?.toJson(),
                seriesUuid = if (rule != null) (before.seriesUuid ?: UUID.randomUUID().toString()) else null,
                recurrenceSeed = when {
                    rule == null -> null
                    scheduleChanged || before.recurrenceSeed == null -> referenceDate(after)
                    else -> before.recurrenceSeed
                },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteTask(task: Task) = taskDao.delete(task)

    /** Recurring task: skips this occurrence (the next one is created, this one removed). */
    suspend fun skipOccurrence(task: Task) = inTransaction {
        val current = taskDao.getById(task.id) ?: return@inTransaction
        spawnNextOccurrence(current, DateUtils.today())
        taskDao.delete(current)
    }

    /** Recurring task: stops the series (upcoming occurrences removed, history of done ones kept). */
    suspend fun deleteSeries(task: Task) = inTransaction {
        val series = task.seriesUuid
        if (series == null) taskDao.delete(task) else taskDao.deletePendingInSeries(series)
    }

    /**
     * Ticks or un-ticks a task. For a recurring task:
     * - ticking creates the next occurrence (only once, even if ticked several times);
     * - un-ticking removes the occurrence it had created (if it hasn't been done yet).
     */
    suspend fun toggleTaskComplete(task: Task) = inTransaction {
        val current = taskDao.getById(task.id) ?: return@inTransaction
        val now = System.currentTimeMillis()
        if (!current.isCompleted) {
            val today = DateUtils.today()
            taskDao.update(current.copy(isCompleted = true, completedDate = today, updatedAt = now))
            spawnNextOccurrence(current, today)
        } else {
            taskDao.update(current.copy(isCompleted = false, completedDate = null, updatedAt = now))
            taskDao.getSpawnedFrom(current.uuid)
                ?.takeIf { !it.isCompleted }
                ?.let { taskDao.delete(it) }
        }
    }

    /** Sets the completion state (used by the ContentProvider / Retrofutur widget). */
    suspend fun setTaskCompleted(id: Long, completed: Boolean): Boolean {
        val task = taskDao.getById(id) ?: return false
        if (task.isCompleted != completed) toggleTaskComplete(task)
        return true
    }

    private suspend fun spawnNextOccurrence(done: Task, completedOn: String) {
        val rule = RecurrenceRule.fromJson(done.recurrenceJson) ?: return
        if (taskDao.getSpawnedFrom(done.uuid) != null) return // already created: no duplicate

        val previousDue = LocalDate.parse(referenceDate(done))
        val seed = done.recurrenceSeed?.let(LocalDate::parse) ?: previousDue
        val nextDue = RecurrenceEngine.next(rule, seed, previousDue, LocalDate.parse(completedOn))
            ?: return // series over (until reached)

        // Keep the visibility window (start -> deadline) of the series
        val start = done.startDate?.let(LocalDate::parse)
        val deadline = done.deadline?.let(LocalDate::parse)
        val (nextStart, nextDeadline) = when {
            start != null && deadline != null ->
                nextDue.minusDays(ChronoUnit.DAYS.between(start, deadline)) to nextDue
            deadline != null -> null to nextDue          // visible right away, due on nextDue
            else -> nextDue to null                      // hidden until nextDue
        }

        val now = System.currentTimeMillis()
        taskDao.insert(
            done.copy(
                id = 0,
                uuid = UUID.randomUUID().toString(),
                spawnedFromUuid = done.uuid,
                seriesUuid = done.seriesUuid ?: UUID.randomUUID().toString(),
                recurrenceSeed = seed.toString(),
                isCompleted = false,
                completedDate = null,
                startDate = nextStart?.toString(),
                deadline = nextDeadline?.toString(),
                subtasksJson = resetSubtasks(done.subtasksJson),
                priority = done.basePriority,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /** Date the recurrence is computed from: deadline, else start date, else today. */
    private fun referenceDate(task: Task): String = task.deadline ?: task.startDate ?: DateUtils.today()

    private fun resetSubtasks(subtasksJson: String?): String? {
        if (subtasksJson == null) return null
        return runCatching {
            val list = json.decodeFromString<List<Subtask>>(subtasksJson)
            json.encodeToString(list.map { it.copy(isDone = false) })
        }.getOrDefault(subtasksJson)
    }

    private suspend fun inTransaction(block: suspend () -> Unit) {
        val db = database
        if (db != null) db.withTransaction { block() } else block()
    }

    // ── Categories ─────────────────────────────────────
    fun getCategories(): Flow<List<Category>> = categoryDao.getAll()

    suspend fun getCategoryById(id: Long): Category? = categoryDao.getById(id)

    suspend fun insertCategory(category: Category) = categoryDao.insert(category)

    suspend fun updateCategory(category: Category) = categoryDao.update(category)

    suspend fun deleteCategory(category: Category) = categoryDao.delete(category)

    // ── Auto-Priority Escalation ───────────────────────
    /**
     * Recomputes the displayed priority of every pending task from its base priority (the one
     * chosen by the user): escalated when the deadline is <= [thresholdDays] days away (or
     * overdue), the base priority otherwise. Reversible: moving the deadline or raising the
     * threshold brings the priority back down. Returns true if something changed.
     */
    suspend fun runAutoEscalation(thresholdDays: Int): Boolean {
        var changed = false
        for (task in taskDao.getAllIncompleteList()) {
            val target = effectivePriority(
                Priority.fromName(task.basePriority),
                DateUtils.daysUntil(task.deadline),
                thresholdDays
            )
            if (target.name != task.priority) {
                taskDao.update(task.copy(priority = target.name))
                changed = true
            }
        }
        return changed
    }

    companion object {
        /** Displayed priority for a base priority and the days left before the deadline (null = none). */
        fun effectivePriority(base: Priority, daysLeft: Int?, thresholdDays: Int): Priority =
            if (daysLeft != null && daysLeft <= thresholdDays) base.escalateForDeadline() else base

        private fun Priority.escalateForDeadline(): Priority = when (this) {
            Priority.OTHER -> Priority.URGENT
            Priority.IMPORTANT -> Priority.IMPORTANT_URGENT
            Priority.QUICK -> Priority.URGENT
            Priority.URGENT -> Priority.IMPORTANT_URGENT
            Priority.IMPORTANT_URGENT -> Priority.IMPORTANT_URGENT
        }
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
