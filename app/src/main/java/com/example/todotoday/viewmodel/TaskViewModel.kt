package com.example.todotoday.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todotoday.TodoApplication
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.Task
import com.example.todotoday.data.repository.TaskRepository
import com.example.todotoday.data.settings.AppSettings
import com.example.todotoday.util.DateUtils
import com.example.todotoday.widget.TaskOverviewWidget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ViewMode { LIST, MATRIX, CALENDAR }

@OptIn(ExperimentalCoroutinesApi::class)
class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TaskRepository =
        (application as TodoApplication).repository

    // ── UI State ───────────────────────────────────────
    private val _selectedCategoryId = MutableStateFlow<Long?>(null) // null = "Tout"
    val selectedCategoryId: StateFlow<Long?> = _selectedCategoryId.asStateFlow()

    private val _viewMode = MutableStateFlow(ViewMode.LIST)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _showBottomSheet = MutableStateFlow(false)
    val showBottomSheet: StateFlow<Boolean> = _showBottomSheet.asStateFlow()

    private val _editingTask = MutableStateFlow<Task?>(null)
    val editingTask: StateFlow<Task?> = _editingTask.asStateFlow()

    // ── Data flows ─────────────────────────────────────
    val categories: StateFlow<List<Category>> = repository.getCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Current day: when it changes (app resumed after midnight) the date-dependent queries are re-run
    private val _today = MutableStateFlow(DateUtils.today())

    private val categoryAndDay = combine(_selectedCategoryId, _today) { categoryId, _ -> categoryId }

    // Tasks for LIST view: filtered by startDate <= today (visible items only)
    val tasks: StateFlow<List<Task>> = categoryAndDay
        .flatMapLatest { categoryId ->
            if (categoryId == null) {
                repository.getActiveTasks()
            } else {
                repository.getActiveTasksByCategory(categoryId)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Tasks for MATRIX & CALENDAR views: all active tasks without startDate filter
    val allActiveTasks: StateFlow<List<Task>> = categoryAndDay
        .flatMapLatest { categoryId ->
            if (categoryId == null) {
                repository.getAllActiveTasks()
            } else {
                repository.getAllActiveTasksByCategory(categoryId)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Tasks completed today ("Terminées" section), for the selected category
    val completedToday: StateFlow<List<Task>> = categoryAndDay
        .flatMapLatest { categoryId ->
            if (categoryId == null) {
                repository.getCompletedToday()
            } else {
                repository.getCompletedTodayByCategory(categoryId)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Run auto-priority escalation on startup
        runEscalation()
    }

    /**
     * Recomputes the displayed priorities (threshold from the settings) and refreshes the
     * widget. Called at startup, on resume, after a save and when coming back to the home tab.
     */
    fun runEscalation() {
        viewModelScope.launch {
            _today.value = DateUtils.today()
            val threshold = AppSettings.thresholdDays(getApplication())
            repository.runAutoEscalation(threshold)
            refreshWidget()
        }
    }

    // ── Actions ────────────────────────────────────────
    fun selectCategory(categoryId: Long?) {
        _selectedCategoryId.value = categoryId
    }

    fun setViewMode(mode: ViewMode) {
        _viewMode.value = mode
    }

    fun openCreateSheet() {
        _editingTask.value = null
        _showBottomSheet.value = true
    }

    fun openEditSheet(task: Task) {
        _editingTask.value = task
        _showBottomSheet.value = true
    }

    fun closeSheet() {
        _showBottomSheet.value = false
        _editingTask.value = null
    }

    fun saveTask(
        title: String,
        description: String?,
        categoryId: Long,
        priority: Priority,
        startDate: String?,
        deadline: String?,
        subtasks: List<Subtask>,
        recurrenceJson: String?
    ) {
        viewModelScope.launch {
            val subtasksJson = if (subtasks.isNotEmpty()) {
                Json.encodeToString(subtasks)
            } else null

            val existing = _editingTask.value
            if (existing != null) {
                // Update
                val updated = existing.copy(
                    title = title,
                    description = description,
                    categoryId = categoryId,
                    priority = priority.name,
                    basePriority = priority.name,
                    isManualPriority = false,
                    startDate = startDate,
                    deadline = deadline,
                    subtasksJson = subtasksJson,
                    recurrenceJson = recurrenceJson
                )
                repository.saveEditedTask(existing, updated)
            } else {
                // Create
                val task = Task(
                    title = title,
                    description = description,
                    categoryId = categoryId,
                    priority = priority.name,
                    basePriority = priority.name,
                    isManualPriority = false,
                    startDate = startDate ?: DateUtils.today(),
                    deadline = deadline,
                    subtasksJson = subtasksJson,
                    recurrenceJson = recurrenceJson,
                    createdAt = System.currentTimeMillis()
                )
                repository.insertTask(task)
            }
            // The chosen priority may need escalating right away (deadline close)
            runEscalation()
            closeSheet()
        }
    }

    fun toggleComplete(task: Task) {
        viewModelScope.launch {
            repository.toggleTaskComplete(task)
            refreshWidget()
        }
    }

    fun skipOccurrence(task: Task) {
        viewModelScope.launch {
            repository.skipOccurrence(task)
            refreshWidget()
            closeSheet()
        }
    }

    fun deleteSeries(task: Task) {
        viewModelScope.launch {
            repository.deleteSeries(task)
            refreshWidget()
            closeSheet()
        }
    }

    /** Deletion from the editor: also closes the sheet. */
    fun deleteFromEditor(task: Task) {
        viewModelScope.launch {
            repository.deleteTask(task)
            refreshWidget()
            closeSheet()
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            repository.deleteTask(task)
            refreshWidget()
        }
    }

    fun changePriority(task: Task, newPriority: Priority) {
        viewModelScope.launch {
            repository.updateTask(
                task.copy(
                    priority = newPriority.name,
                    // The manual choice is the new base: escalation stays reversible
                    basePriority = newPriority.name,
                    isManualPriority = true
                )
            )
            refreshWidget()
        }
    }

    fun updateSubtasks(task: Task, subtasks: List<Subtask>) {
        viewModelScope.launch {
            val json = if (subtasks.isNotEmpty()) Json.encodeToString(subtasks) else null
            repository.updateTask(task.copy(subtasksJson = json))
            refreshWidget()
        }
    }

    fun swapTaskOrder(first: Task, second: Task) {
        if (first.id == second.id) return
        viewModelScope.launch {
            val firstIndex = first.sortIndex
            val secondIndex = second.sortIndex

            if (firstIndex == secondIndex) {
                repository.updateTask(first.copy(sortIndex = secondIndex + 1))
                repository.updateTask(second.copy(sortIndex = secondIndex))
            } else {
                repository.updateTask(first.copy(sortIndex = secondIndex))
                repository.updateTask(second.copy(sortIndex = firstIndex))
            }
            refreshWidget()
        }
    }

    fun saveTaskOrder(orderedTasks: List<Task>) {
        viewModelScope.launch {
            orderedTasks.forEachIndexed { index, task ->
                if (task.sortIndex != index) {
                    repository.updateTask(task.copy(sortIndex = index))
                }
            }
            refreshWidget()
        }
    }

    private fun refreshWidget() {
        TaskOverviewWidget.requestRefresh(getApplication())
    }

    // ── Helper: sort tasks by priority for display ────
    fun sortedByPriority(taskList: List<Task>): List<Task> {
        return taskList.sortedWith(
            compareBy<Task> { it.getPriority().sortOrder }
                .thenBy { it.sortIndex }
                .thenByDescending { it.createdAt }
        )
    }

    fun getQuickTasks(taskList: List<Task>): List<Task> =
        taskList.filter { it.getPriority() == Priority.QUICK && !it.isCompleted }

    fun getMatrixTasks(taskList: List<Task>, priority: Priority): List<Task> =
        taskList.filter { it.getPriority() == priority && !it.isCompleted }
}
