package com.example.todotoday.viewmodel

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todotoday.TodoApplication
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.repository.TaskRepository
import com.example.todotoday.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val dataStore = application.dataStore
    private val repository: TaskRepository = (application as TodoApplication).repository

    // ── Preference Keys ────────────────────────────────
    companion object {
        val THRESHOLD_DAYS = intPreferencesKey("deadline_threshold_days")
        val MORNING_HOUR = intPreferencesKey("morning_reminder_hour")
        val DARK_THEME = booleanPreferencesKey("is_dark_theme")
    }

    // ── State ──────────────────────────────────────────
    val thresholdDays: StateFlow<Int> = dataStore.data
        .map { prefs -> prefs[THRESHOLD_DAYS] ?: 3 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

    val morningHour: StateFlow<Int> = dataStore.data
        .map { prefs -> prefs[MORNING_HOUR] ?: 8 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 8)

    val isDarkTheme: StateFlow<Boolean> = dataStore.data
        .map { prefs -> prefs[DARK_THEME] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val categories: StateFlow<List<Category>> = repository.getCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ── Stats State ────────────────────────────────────
    private val _statsMonth = MutableStateFlow(DateUtils.getMonth(DateUtils.today()))
    val statsMonth: StateFlow<Int> = _statsMonth.asStateFlow()

    private val _statsYear = MutableStateFlow(DateUtils.getYear(DateUtils.today()))
    val statsYear: StateFlow<Int> = _statsYear.asStateFlow()

    private val _deadlineStats = MutableStateFlow(TaskRepository.DeadlineStats(0, 0, 0))
    val deadlineStats: StateFlow<TaskRepository.DeadlineStats> = _deadlineStats.asStateFlow()

    private val _tasksByCategory = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val tasksByCategory: StateFlow<Map<Long, Int>> = _tasksByCategory.asStateFlow()

    private val _tasksByPriority = MutableStateFlow<Map<String, Int>>(emptyMap())
    val tasksByPriority: StateFlow<Map<String, Int>> = _tasksByPriority.asStateFlow()

    init {
        refreshStats()
    }

    // ── Actions ────────────────────────────────────────
    fun setThresholdDays(days: Int) {
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[THRESHOLD_DAYS] = days }
        }
    }

    fun setMorningHour(hour: Int) {
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[MORNING_HOUR] = hour }
        }
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[DARK_THEME] = isDark }
        }
    }

    fun updateCategory(category: Category) {
        viewModelScope.launch {
            repository.updateCategory(category)
        }
    }

    fun addCategory(name: String, colorHex: String) {
        viewModelScope.launch {
            val maxSortOrder = categories.value.maxOfOrNull { it.sortOrder } ?: 0
            val newCategory = Category(
                name = name,
                colorHex = colorHex,
                sortOrder = maxSortOrder + 1
            )
            repository.insertCategory(newCategory)
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            repository.deleteCategory(category)
        }
    }

    // ── Stats ──────────────────────────────────────────
    fun changeStatsMonth(delta: Int) {
        var month = _statsMonth.value + delta
        var year = _statsYear.value
        if (month < 0) { month = 11; year-- }
        if (month > 11) { month = 0; year++ }
        _statsMonth.value = month
        _statsYear.value = year
        refreshStats()
    }

    fun refreshStats() {
        viewModelScope.launch {
            val start = DateUtils.getFirstDayOfMonth(_statsYear.value, _statsMonth.value)
            val end = DateUtils.getLastDayOfMonth(_statsYear.value, _statsMonth.value)

            _deadlineStats.value = repository.getDeadlineStats(start, end)

            val completed = repository.getCompletedInRange(start, end)
            _tasksByCategory.value = completed.groupBy { it.categoryId }
                .mapValues { it.value.size }
            _tasksByPriority.value = completed.groupBy { it.priority }
                .mapValues { it.value.size }
        }
    }

    fun clearPastData() {
        viewModelScope.launch {
            val endOfPrevMonth = DateUtils.getFirstDayOfMonth(_statsYear.value, _statsMonth.value)
            repository.deleteCompletedBefore(endOfPrevMonth)
            refreshStats()
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.deleteAllCompletedTasks()
            refreshStats()
        }
    }
}
