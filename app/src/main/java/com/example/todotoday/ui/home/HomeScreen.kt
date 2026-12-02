package com.example.todotoday.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import com.example.todotoday.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.todotoday.ui.task.TaskBottomSheet
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.example.todotoday.data.model.Task
import com.example.todotoday.ui.task.DeleteTaskDialog
import com.example.todotoday.viewmodel.TaskViewModel
import com.example.todotoday.viewmodel.ViewMode

@Composable
fun HomeScreen(
    viewModel: TaskViewModel,
    modifier: Modifier = Modifier
) {
    val tasks by viewModel.tasks.collectAsState()
    val allActiveTasks by viewModel.allActiveTasks.collectAsState()
    val completedToday by viewModel.completedToday.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val showSheet by viewModel.showBottomSheet.collectAsState()
    // Trash icon of the lists: same confirmation as in the editor
    var taskToDelete by remember { mutableStateOf<Task?>(null) }
    val editingTask by viewModel.editingTask.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.openCreateSheet() },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nouvelle tâche")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // App title
            Row(
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_todotoday_logo),
                    contentDescription = "Logo",
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ToDoToday",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Category tabs
            CategoryTabBar(
                categories = categories,
                selectedCategoryId = selectedCategoryId,
                onCategorySelected = { viewModel.selectCategory(it) }
            )

            Spacer(modifier = Modifier.height(4.dp))

            // View mode switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (viewMode) {
                        ViewMode.LIST -> "📋 Liste"
                        ViewMode.MATRIX -> "📊 Tableau"
                        ViewMode.CALENDAR -> "📅 Calendrier"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = { viewModel.setViewMode(ViewMode.LIST) },
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = if (viewMode == ViewMode.LIST) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                ) {
                    Icon(Icons.Default.ViewList, contentDescription = "Vue liste")
                }

                IconButton(
                    onClick = { viewModel.setViewMode(ViewMode.MATRIX) },
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = if (viewMode == ViewMode.MATRIX) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                ) {
                    Icon(Icons.Default.GridView, contentDescription = "Vue tableau")
                }

                IconButton(
                    onClick = { viewModel.setViewMode(ViewMode.CALENDAR) },
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = if (viewMode == ViewMode.CALENDAR) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = "Vue calendrier")
                }
            }

            // Content area
            Crossfade(
                targetState = viewMode, 
                label = "viewSwitch",
                modifier = Modifier.weight(1f)
            ) { mode ->
                when (mode) {
                    ViewMode.LIST -> TaskListView(
                        tasks = tasks,
                        completedTasks = completedToday,
                        categories = categories,
                        onToggleComplete = { viewModel.toggleComplete(it) },
                        onEdit = { viewModel.openEditSheet(it) },
                        onDelete = { taskToDelete = it },
                        onSaveOrder = { orderedList -> viewModel.saveTaskOrder(orderedList) },
                        onUpdateSubtasks = { task, subtasks -> viewModel.updateSubtasks(task, subtasks) },
                        onPriorityChange = { task, priority -> viewModel.changePriority(task, priority) }
                    )
                    ViewMode.MATRIX -> TaskMatrixView(
                        tasks = allActiveTasks,
                        completedTasks = completedToday,
                        categories = categories,
                        onToggleComplete = { viewModel.toggleComplete(it) },
                        onEdit = { viewModel.openEditSheet(it) },
                        onDelete = { taskToDelete = it },
                        onUpdateSubtasks = { task, subtasks -> viewModel.updateSubtasks(task, subtasks) }
                    )
                    ViewMode.CALENDAR -> TaskCalendarView(
                        tasks = allActiveTasks,
                        categories = categories,
                        onToggleComplete = { viewModel.toggleComplete(it) },
                        onEdit = { viewModel.openEditSheet(it) },
                        onDelete = { taskToDelete = it },
                        onUpdateSubtasks = { task, subtasks -> viewModel.updateSubtasks(task, subtasks) }
                    )
                }
            }
        }
    }

    taskToDelete?.let { task ->
        DeleteTaskDialog(
            task = task,
            onDelete = { viewModel.deleteTask(it) },
            onSkipOccurrence = { viewModel.skipOccurrence(it) },
            onDeleteSeries = { viewModel.deleteSeries(it) },
            onDismiss = { taskToDelete = null }
        )
    }

    // Bottom sheet
    if (showSheet) {
        TaskBottomSheet(
            editingTask = editingTask,
            categories = categories,
            onSave = { title, desc, catId, priority, start, deadline, subtasks, recurrence ->
                viewModel.saveTask(title, desc, catId, priority, start, deadline, subtasks, recurrence)
            },
            onDismiss = { viewModel.closeSheet() },
            onDelete = { task -> viewModel.deleteFromEditor(task) },
            onSkipOccurrence = { task -> viewModel.skipOccurrence(task) },
            onDeleteSeries = { task -> viewModel.deleteSeries(task) }
        )
    }
}
