package com.example.todotoday.ui.home

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.Task

/**
 * Vue Liste : Rapide en premier, puis Important et Urgent, etc.
 */
@Composable
fun TaskListView(
    tasks: List<Task>,
    categories: List<Category>,
    onToggleComplete: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onSaveOrder: (List<Task>) -> Unit,
    onUpdateSubtasks: (Task, List<Subtask>) -> Unit = { _, _ -> },
    onPriorityChange: (Task, Priority) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val categoryMap = androidx.compose.runtime.remember(categories) { categories.associateBy { it.id } }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }
    val dragThresholdPx = 64f // Increased threshold for stability

    // Sort: Quick first, then by priority order - REACTIVE to tasks changes
    val activeSorted = tasks
        .filter { !it.isCompleted }
        .sortedWith(
            compareBy<Task> {
                if (it.getPriority() == Priority.QUICK) -1 else it.getPriority().sortOrder
            }.thenBy { it.sortIndex }
        )
        
    var localTasks by remember { mutableStateOf<List<Task>>(activeSorted) }
    
    androidx.compose.runtime.LaunchedEffect(activeSorted) {
        if (draggingIndex == -1) {
            localTasks = activeSorted
        }
    }

    // Completed tasks - ensure no duplicates with active tasks
    val completedTasks = tasks.filter { it.isCompleted && !localTasks.any { active -> active.id == it.id } }

    // Use stable states for drag callbacks to avoid pointerInput restarts
    val currentOnSaveOrder by androidx.compose.runtime.rememberUpdatedState(onSaveOrder)
    val currentOnPriorityChange by androidx.compose.runtime.rememberUpdatedState(onPriorityChange)

    if (activeSorted.isEmpty() && completedTasks.isEmpty()) {
        EmptyStateView()
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            items(localTasks, key = { it.id }) { task ->
                val index = localTasks.indexOfFirst { it.id == task.id }
                TaskItem(
                    task = task,
                    category = categoryMap[task.categoryId],
                    onToggleComplete = { onToggleComplete(task) },
                    onEdit = { onEdit(task) },
                    onDelete = { onDelete(task) },
                    onUpdateSubtasks = { onUpdateSubtasks(task, it) },
                    modifier = Modifier
                        .zIndex(if (draggingIndex == index) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (draggingIndex == index) draggingOffsetY else 0f
                            scaleX = if (draggingIndex == index) 1.02f else 1f
                            scaleY = if (draggingIndex == index) 1.02f else 1f
                        }
                        .pointerInput(task.id) { // Use task.id as key for stability
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingIndex = localTasks.indexOfFirst { it.id == task.id }
                                    draggingOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingIndex = -1
                                    draggingOffsetY = 0f
                                    localTasks = activeSorted
                                },
                                onDragEnd = {
                                    draggingIndex = -1
                                    draggingOffsetY = 0f
                                    currentOnSaveOrder(localTasks)
                                },
                                onDrag = { change, dragAmount ->
                                    if (draggingIndex == -1) return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    draggingOffsetY += dragAmount.y

                                    val list = localTasks
                                    val currentIndex = draggingIndex

                                    if (draggingOffsetY > dragThresholdPx && currentIndex < list.lastIndex) {
                                        val nextTask = list[currentIndex + 1]
                                        var movingTask = task
                                        // Priority boundary check
                                        if (movingTask.getPriority() != nextTask.getPriority()) {
                                            movingTask = movingTask.copy(priority = nextTask.getPriority().name, isManualPriority = true)
                                            currentOnPriorityChange(task, nextTask.getPriority())
                                        }
                                        
                                        val newList = list.toMutableList()
                                        newList[currentIndex] = nextTask
                                        newList[currentIndex + 1] = movingTask
                                        localTasks = newList
                                        
                                        draggingIndex = currentIndex + 1
                                        draggingOffsetY -= dragThresholdPx
                                    } else if (draggingOffsetY < -dragThresholdPx && currentIndex > 0) {
                                        val prevTask = list[currentIndex - 1]
                                        var movingTask = task
                                        // Priority boundary check
                                        if (movingTask.getPriority() != prevTask.getPriority()) {
                                            movingTask = movingTask.copy(priority = prevTask.getPriority().name, isManualPriority = true)
                                            currentOnPriorityChange(task, prevTask.getPriority())
                                        }
                                        
                                        val newList = list.toMutableList()
                                        newList[currentIndex] = prevTask
                                        newList[currentIndex - 1] = movingTask
                                        localTasks = newList
                                        
                                        draggingIndex = currentIndex - 1
                                        draggingOffsetY += dragThresholdPx
                                    }
                                }
                            )
                        }
                )
            }

            // Show completed tasks from the original tasks list (ensure no duplicates)
            val completedTasks = tasks.filter { it.isCompleted && !localTasks.any { active -> active.id == it.id } }
            if (completedTasks.isNotEmpty()) {
                item {
                    Text(
                        text = "Terminées",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        modifier = Modifier.padding(top = 8.dp, start = 2.dp)
                    )
                }
                items(completedTasks, key = { it.id }) { task ->
                    TaskItem(
                        task = task,
                        category = categoryMap[task.categoryId],
                        onToggleComplete = { onToggleComplete(task) },
                        onEdit = { onEdit(task) },
                        onDelete = { onDelete(task) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun EmptyStateView() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(id = com.example.todotoday.R.drawable.ic_todotoday_logo),
                contentDescription = "Logo",
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Aucune tâche pour le moment",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
            Text(
                text = "Appuyez sur + pour en créer une !",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                textAlign = TextAlign.Center
            )
        }
    }
}
