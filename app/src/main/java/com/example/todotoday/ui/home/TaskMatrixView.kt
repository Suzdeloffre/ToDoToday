package com.example.todotoday.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.Task

/**
 * Vue Matrice (Eisenhower) :
 * - Tâches "Rapide" en bande horizontale au-dessus
 * - 2×2 grid : Important+Urgent | Urgent | Important | Autre
 */
@Composable
fun TaskMatrixView(
    tasks: List<Task>,
    completedTasks: List<Task> = emptyList(),
    categories: List<Category>,
    onToggleComplete: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onUpdateSubtasks: (Task, List<Subtask>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val activeTasks = tasks.filter { !it.isCompleted }
    val categoryMap = categories.associateBy { it.id }

    val quickTasks = activeTasks.filter { it.getPriority() == Priority.QUICK }
    val impUrgTasks = activeTasks.filter { it.getPriority() == Priority.IMPORTANT_URGENT }
    val urgTasks = activeTasks.filter { it.getPriority() == Priority.URGENT }
    val impTasks = activeTasks.filter { it.getPriority() == Priority.IMPORTANT }
    val otherTasks = activeTasks.filter { it.getPriority() == Priority.OTHER }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Quick tasks band
        if (quickTasks.isNotEmpty()) {
            item {
                Column {
                    Text(
                        text = "⚡ Rapide",
                        style = MaterialTheme.typography.labelLarge,
                        color = Priority.QUICK.color,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(quickTasks, key = { it.id }) { task ->
                            TaskItem(
                                task = task,
                                category = categoryMap[task.categoryId],
                                onToggleComplete = { onToggleComplete(task) },
                                onEdit = { onEdit(task) },
                                onDelete = { onDelete(task) },
                                onUpdateSubtasks = { onUpdateSubtasks(task, it) },
                                modifier = Modifier.width(200.dp),
                                compact = true
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Matrix
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Row 1: Important+Urgent | Urgent
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MatrixCell(
                        title = "🔥 Important & Urgent",
                        tasks = impUrgTasks,
                        categoryMap = categoryMap,
                        cellColor = Priority.IMPORTANT_URGENT.color.copy(alpha = 0.08f),
                        onToggleComplete = onToggleComplete,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        onUpdateSubtasks = onUpdateSubtasks,
                        modifier = Modifier.weight(1f)
                    )
                    MatrixCell(
                        title = "⏰ Urgent",
                        tasks = urgTasks,
                        categoryMap = categoryMap,
                        cellColor = Priority.URGENT.color.copy(alpha = 0.08f),
                        onToggleComplete = onToggleComplete,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        onUpdateSubtasks = onUpdateSubtasks,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Row 2: Important | Autre
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MatrixCell(
                        title = "⭐ Important",
                        tasks = impTasks,
                        categoryMap = categoryMap,
                        cellColor = Priority.IMPORTANT.color.copy(alpha = 0.08f),
                        onToggleComplete = onToggleComplete,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        onUpdateSubtasks = onUpdateSubtasks,
                        modifier = Modifier.weight(1f)
                    )
                    MatrixCell(
                        title = "📋 Autre",
                        tasks = otherTasks,
                        categoryMap = categoryMap,
                        cellColor = Priority.OTHER.color.copy(alpha = 0.08f),
                        onToggleComplete = onToggleComplete,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        onUpdateSubtasks = onUpdateSubtasks,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Tasks completed today
        if (completedTasks.isNotEmpty()) {
            item {
                Text(
                    text = "Terminées",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.padding(top = 8.dp, start = 2.dp)
                )
            }
            items(completedTasks, key = { "done-${it.id}" }) { task ->
                TaskItem(
                    task = task,
                    category = categoryMap[task.categoryId],
                    onToggleComplete = { onToggleComplete(task) },
                    onEdit = { onEdit(task) },
                    onDelete = { onDelete(task) },
                    onUpdateSubtasks = { onUpdateSubtasks(task, it) },
                    modifier = Modifier.alpha(0.55f),
                    compact = true
                )
            }
        }

        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
private fun MatrixCell(
    title: String,
    tasks: List<Task>,
    categoryMap: Map<Long, Category>,
    cellColor: Color,
    onToggleComplete: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onUpdateSubtasks: (Task, List<Subtask>) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.height(240.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cellColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Vide ✨",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(tasks, key = { it.id }) { task ->
                        TaskItem(
                            task = task,
                            category = categoryMap[task.categoryId],
                            onToggleComplete = { onToggleComplete(task) },
                            onEdit = { onEdit(task) },
                            onDelete = { onDelete(task) },
                            onUpdateSubtasks = { onUpdateSubtasks(task, it) },
                            compact = true
                        )
                    }
                }
            }
        }
    }
}
