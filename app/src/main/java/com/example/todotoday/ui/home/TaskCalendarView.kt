package com.example.todotoday.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.SubtaskSchedule
import com.example.todotoday.ui.components.KawaiiCheckbox
import com.example.todotoday.data.model.Task
import com.example.todotoday.util.DateUtils
import java.util.Calendar
import java.util.Locale

/**
 * Vue Calendrier : grille mensuelle avec les tâches positionnées par deadline.
 */
@Composable
fun TaskCalendarView(
    tasks: List<Task>,
    categories: List<Category>,
    onToggleComplete: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onUpdateSubtasks: (Task, List<Subtask>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val today = DateUtils.today()
    var currentYear by remember { mutableIntStateOf(DateUtils.getYear(today)) }
    var currentMonth by remember { mutableIntStateOf(DateUtils.getMonth(today)) }
    var selectedDay by remember { mutableStateOf<String?>(null) }

    val categoryMap = categories.associateBy { it.id }

    // Pending tasks by deadline and their unticked steps by step deadline - REACTIVE
    val entriesByDate = CalendarEntries.byDate(tasks)

    val daysInMonth = DateUtils.getDaysInMonth(currentYear, currentMonth)
    val firstDayOffset = DateUtils.getFirstDayOfWeekInMonth(currentYear, currentMonth)

    val monthName = Calendar.getInstance().apply {
        set(Calendar.YEAR, currentYear)
        set(Calendar.MONTH, currentMonth)
    }.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.FRANCE)?.replaceFirstChar { it.uppercase() } ?: ""

    // Whole view scrolls so the selected day's tasks are never cut off
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Month navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                if (currentMonth == 0) {
                    currentMonth = 11; currentYear--
                } else currentMonth--
                selectedDay = null
            }) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Mois précédent")
            }

            Text(
                text = "$monthName $currentYear",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            IconButton(onClick = {
                if (currentMonth == 11) {
                    currentMonth = 0; currentYear++
                } else currentMonth++
                selectedDay = null
            }) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Mois suivant")
            }
        }

        // Day of week headers
        val dayHeaders = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            dayHeaders.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Calendar grid
        val totalCells = firstDayOffset + daysInMonth
        val rows = (totalCells + 6) / 7

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0..6) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - firstDayOffset + 1

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dayNum in 1..daysInMonth) {
                                val dateStr = String.format(
                                    "%04d-%02d-%02d",
                                    currentYear, currentMonth + 1, dayNum
                                )
                                val entriesOnDay = entriesByDate[dateStr] ?: emptyList()
                                val isToday = dateStr == today
                                val isSelected = dateStr == selectedDay

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable {
                                            selectedDay = dateStr
                                        }
                                        .padding(2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isToday) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    // Task dots
                                    // Full dot = task deadline, ring = step deadline
                                    if (entriesOnDay.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            entriesOnDay.take(3).forEach { entry ->
                                                val dot = Modifier.size(5.dp)
                                                Box(
                                                    modifier = if (entry.isStep) {
                                                        dot.border(1.dp, entry.priority.color, CircleShape)
                                                    } else {
                                                        dot.background(entry.priority.color, CircleShape)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Tasks for selected day
        if (selectedDay != null) {
            val dayEntries = entriesByDate[selectedDay].orEmpty()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Text(
                        text = "📌 ${DateUtils.format(selectedDay)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (dayEntries.isEmpty()) {
                        Text(
                            text = "Aucune échéance ce jour ✨",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayEntries.forEach { entry ->
                                val task = entry.task
                                val step = entry.step
                                if (step != null) {
                                    StepCalendarRow(
                                        entry = entry,
                                        onTick = {
                                            val steps = SubtaskSchedule.parse(task.subtasksJson).toMutableList()
                                            if (entry.stepIndex in steps.indices) {
                                                steps[entry.stepIndex] = steps[entry.stepIndex].copy(isDone = true)
                                                onUpdateSubtasks(task, steps)
                                            }
                                        },
                                        onOpen = { onEdit(task) }
                                    )
                                } else TaskItem(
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
        // FAB clearance
        Spacer(modifier = Modifier.height(96.dp))
    }
}

/** A step due on the selected day: tick it, or touch it to open its task. */
@Composable
private fun StepCalendarRow(entry: CalendarEntry, onTick: () -> Unit, onOpen: () -> Unit) {
    val step = entry.step ?: return
    val color = entry.priority.color
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KawaiiCheckbox(checked = false, onCheckedChange = { onTick() }, tintColor = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "➡️ ${step.text}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Étape de « ${entry.task.title} » · ${entry.priority.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
