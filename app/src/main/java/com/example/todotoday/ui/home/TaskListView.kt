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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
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
    completedTasks: List<Task> = emptyList(),
    categories: List<Category>,
    onToggleComplete: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onSaveOrder: (List<Task>) -> Unit,
    onUpdateSubtasks: (Task, List<Subtask>) -> Unit = { _, _ -> },
    onPriorityChange: (Task, Priority) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    val listState = rememberLazyListState()

    // Sort: Quick first, then by priority order - REACTIVE to tasks changes
    val activeSorted = ReorderLogic.sortActive(tasks)

    // Drag state: the dragged task is tracked by id, never by index
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }   // finger travel since drag start
    var dragStartItemOffset by remember { mutableIntStateOf(0) } // item top when drag started
    var originalOrder by remember { mutableStateOf<List<Task>>(emptyList()) }
    var localTasks by remember { mutableStateOf<List<Task>>(activeSorted) }

    LaunchedEffect(activeSorted) {
        val dragged = draggingId
        if (dragged == null) {
            localTasks = activeSorted
        } else if (activeSorted.none { it.id == dragged }) {
            // Dragged task disappeared (ticked, deleted): cancel the drag
            draggingId = null
            dragOffsetY = 0f
            localTasks = activeSorted
        } else {
            localTasks = ReorderLogic.reconcile(localTasks, activeSorted)
        }
    }

    val currentOnSaveOrder by rememberUpdatedState(onSaveOrder)
    val currentOnPriorityChange by rememberUpdatedState(onPriorityChange)

    fun endDrag(save: Boolean) {
        val id = draggingId
        draggingId = null
        dragOffsetY = 0f
        if (id == null) return
        val drop = if (save) ReorderLogic.resolveDrop(originalOrder, localTasks, id) else null
        if (drop == null) {
            localTasks = activeSorted // cancel: original order and priority
            return
        }
        localTasks = drop.orderedTasks
        if (drop.newPriority != null) currentOnPriorityChange(drop.movedTask, drop.newPriority)
        currentOnSaveOrder(drop.orderedTasks)
    }

    if (activeSorted.isEmpty() && completedTasks.isEmpty()) {
        EmptyStateView()
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "top-spacer") { Spacer(modifier = Modifier.height(4.dp)) }

            items(localTasks, key = { it.id }) { task ->
                val isDragging = draggingId == task.id
                TaskItem(
                    task = task,
                    category = categoryMap[task.categoryId],
                    onToggleComplete = { onToggleComplete(task) },
                    onEdit = { onEdit(task) },
                    onDelete = { onDelete(task) },
                    onUpdateSubtasks = { onUpdateSubtasks(task, it) },
                    modifier = Modifier
                        .then(if (isDragging) Modifier else Modifier.animateItem())
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            if (isDragging) {
                                val info = listState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == task.id }
                                // Follow the finger even after the item slot changed
                                translationY = if (info != null) {
                                    dragStartItemOffset + dragOffsetY - info.offset
                                } else dragOffsetY
                                scaleX = 1.02f
                                scaleY = 1.02f
                            }
                        }
                        .pointerInput(task.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    val info = listState.layoutInfo.visibleItemsInfo
                                        .firstOrNull { it.key == task.id }
                                    if (info != null) {
                                        originalOrder = localTasks
                                        dragStartItemOffset = info.offset
                                        dragOffsetY = 0f
                                        draggingId = task.id
                                    }
                                },
                                onDragCancel = { endDrag(save = false) },
                                onDragEnd = { endDrag(save = true) },
                                onDrag = { change, dragAmount ->
                                    if (draggingId != task.id) return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    dragOffsetY += dragAmount.y

                                    val visible = listState.layoutInfo.visibleItemsInfo
                                    val me = visible.firstOrNull { it.key == task.id }
                                        ?: return@detectDragGesturesAfterLongPress
                                    val center = dragStartItemOffset + dragOffsetY + me.size / 2f
                                    val over = visible.firstOrNull {
                                        val k = it.key
                                        k is Long && k != task.id &&
                                            center >= it.offset && center <= it.offset + it.size
                                    }
                                    val overId = over?.key as? Long
                                    if (overId != null) {
                                        localTasks = ReorderLogic.moveOver(localTasks, task.id, overId)
                                    }
                                }
                            )
                        }
                )
            }

            // Tasks completed today, at the end (untick = back in the active list)
            if (completedTasks.isNotEmpty()) {
                item(key = "done-header") {
                    Text(
                        text = "Terminées",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        modifier = Modifier.padding(top = 8.dp, start = 2.dp)
                    )
                }
                // Prefixed key: a task may briefly be in both lists while the two queries refresh
                items(completedTasks, key = { "done-${it.id}" }) { task ->
                    TaskItem(
                        task = task,
                        category = categoryMap[task.categoryId],
                        onToggleComplete = { onToggleComplete(task) },
                        onEdit = { onEdit(task) },
                        onDelete = { onDelete(task) },
                        modifier = Modifier.alpha(0.55f)
                    )
                }
            }

            item(key = "bottom-spacer") { Spacer(modifier = Modifier.height(80.dp)) }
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
