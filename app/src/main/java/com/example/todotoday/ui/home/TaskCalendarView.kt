package com.example.todotoday.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Subtask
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

    // Tasks with deadlines grouped by date (only non-completed) - REACTIVE
    val tasksByDate = tasks
        .filter { it.deadline != null && !it.isCompleted }
        .groupBy { it.deadline!! }

    val daysInMonth = DateUtils.getDaysInMonth(currentYear, currentMonth)
    val firstDayOffset = DateUtils.getFirstDayOfWeekInMonth(currentYear, currentMonth)

    val monthName = Calendar.getInstance().apply {
        set(Calendar.YEAR, currentYear)
        set(Calendar.MONTH, currentMonth)
    }.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.FRANCE)?.replaceFirstChar { it.uppercase() } ?: ""

    Column(modifier = modifier.fillMaxSize()) {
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
                                val tasksOnDay = tasksByDate[dateStr] ?: emptyList()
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
                                    if (tasksOnDay.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            tasksOnDay.take(3).forEach { task ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .background(
                                                            if (task.isCompleted) Color.Gray.copy(alpha = 0.5f)
                                                            else task.getPriority().color,
                                                            CircleShape
                                                        )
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
            val dayTasks = tasksByDate[selectedDay].orEmpty()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 80.dp), // FAB clearance
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    Text(
                        text = "📌 ${DateUtils.format(selectedDay)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (dayTasks.isEmpty()) {
                        Text(
                            text = "Aucune deadline ce jour ✨",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(dayTasks, key = { it.id }) { task ->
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
        } else {
            // Reserve the FAB space when nothing is selected
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}
