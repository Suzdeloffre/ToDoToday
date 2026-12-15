package com.example.todotoday.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.SubtaskSchedule
import com.example.todotoday.data.model.Task
import com.example.todotoday.ui.components.KawaiiCheckbox
import com.example.todotoday.ui.components.PriorityBadge
import com.example.todotoday.util.DateUtils

/**
 * Carte d'une tâche.
 * Background = couleur de la catégorie
 * Coche = couleur de la priorité
 */
@Composable
fun TaskItem(
    task: Task,
    category: Category?,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUpdateSubtasks: (List<Subtask>) -> Unit = {},
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val priority = task.getPriority()
    val parsedCategoryColor = try {
        category?.let { Color(android.graphics.Color.parseColor(it.colorHex)) }
    } catch (e: Exception) {
        null
    }
    val categoryColor = parsedCategoryColor ?: MaterialTheme.colorScheme.surfaceVariant
    val subtasks: List<Subtask> = SubtaskSchedule.parse(task.subtasksJson)
    val currentStep = SubtaskSchedule.currentStep(subtasks)
    val subtasksDone = subtasks.count { it.isDone }
    val hasSubtasks = subtasks.isNotEmpty()
    var detailsExpanded by remember(task.id, compact, hasSubtasks) {
        mutableStateOf(!compact && hasSubtasks)
    }

    // Optimistic UI: show toggled state immediately before DB updates
    // Keyed on the real state: resets as soon as the DB state arrives (ticking and unticking)
    var isCompletedOptimistic by remember(task.id, task.isCompleted) { mutableStateOf(task.isCompleted) }
    val displayIsCompleted = isCompletedOptimistic

    // Days until deadline
    val daysLeft = DateUtils.daysUntil(task.deadline)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                if (compact || !hasSubtasks) onEdit() else detailsExpanded = !detailsExpanded
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = categoryColor.copy(alpha = if (compact) 0.18f else 0.22f)
        ),
        border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.18f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KawaiiCheckbox(
                    checked = displayIsCompleted,
                    onCheckedChange = { 
                        // Optimistic update: toggle immediately for visual feedback
                        isCompletedOptimistic = !isCompletedOptimistic
                        onToggleComplete()
                    },
                    tintColor = priority.color
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (compact) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (displayIsCompleted) TextDecoration.LineThrough else null
                    )

                    if (!compact) {
                        task.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }

                if (hasSubtasks && !compact) {
                    IconButton(onClick = { detailsExpanded = !detailsExpanded }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            if (detailsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (detailsExpanded) "Réduire" else "Développer",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            if (!compact) {
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriorityBadge(priority = priority)

                    if (daysLeft != null) {
                        val deadlineColor = deadlineColor(daysLeft)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = deadlineColor
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = daysLabel(daysLeft),
                                style = MaterialTheme.typography.labelSmall,
                                color = deadlineColor
                            )
                        }
                    }
                }

                if (hasSubtasks) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { if (subtasks.isEmpty()) 0f else subtasksDone.toFloat() / subtasks.size },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = priority.color,
                            trackColor = priority.color.copy(alpha = 0.15f)
                        )
                        Text(
                            text = "$subtasksDone/${subtasks.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }

                    currentStep?.let { step ->
                        val stepPriority = step.priority?.let(Priority::fromName)
                        val stepDays = DateUtils.daysUntil(step.deadline)
                        Text(
                            text = buildString {
                                append("➡️ ")
                                append(step.text)
                                if (stepPriority != null) append(" · ").append(stepPriority.displayName)
                                if (stepDays != null) append(" · ").append(daysLabel(stepDays))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = stepDays?.let { deadlineColor(it) }
                                ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    AnimatedVisibility(visible = detailsExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            subtasks.forEachIndexed { index, subtask ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val newList = subtasks.toMutableList().apply {
                                                this[index] = subtask.copy(isDone = !subtask.isDone)
                                            }
                                            onUpdateSubtasks(newList)
                                        }
                                        .padding(vertical = 2.dp)
                                ) {
                                    KawaiiCheckbox(
                                        checked = subtask.isDone,
                                        onCheckedChange = { isChecked ->
                                            val newList = subtasks.toMutableList().apply {
                                                this[index] = subtask.copy(isDone = isChecked)
                                            }
                                            onUpdateSubtasks(newList)
                                        },
                                        tintColor = priority.color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = subtask.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (subtask.isDone) 0.55f else 0.8f),
                                        textDecoration = if (subtask.isDone) TextDecoration.LineThrough else null,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    subtask.priority?.let(Priority::fromName)?.let { p ->
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(p.color))
                                    }
                                    if (!subtask.isDone) {
                                        DateUtils.daysUntil(subtask.deadline)?.let { days ->
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = daysLabel(days),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = deadlineColor(days)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!compact) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Modifier",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Supprimer",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                    }
                }
            }
        }
    }
}

/** Short label for the days left before a deadline (negative = late). */
private fun daysLabel(daysLeft: Int): String = when {
    daysLeft < 0 -> "En retard !"
    daysLeft == 0 -> "Aujourd'hui"
    daysLeft == 1 -> "Demain"
    else -> "${daysLeft}j"
}

@Composable
private fun deadlineColor(daysLeft: Int): Color = when {
    daysLeft < 0 -> Color(0xFFFF4444)
    daysLeft == 0 -> Color(0xFFFF8800)
    daysLeft <= 3 -> Color(0xFFFFAA00)
    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
}
