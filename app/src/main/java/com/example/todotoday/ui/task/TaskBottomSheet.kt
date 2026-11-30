package com.example.todotoday.ui.task

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.RecurrenceType
import com.example.todotoday.data.model.Subtask
import com.example.todotoday.data.model.Task
import com.example.todotoday.util.DateUtils
import java.util.Calendar
import kotlinx.serialization.json.Json

/**
 * Bottom sheet pour créer ou modifier une tâche.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskBottomSheet(
    editingTask: Task?,
    categories: List<Category>,
    onSave: (
        title: String,
        description: String?,
        categoryId: Long,
        priority: Priority,
        startDate: String?,
        deadline: String?,
        subtasks: List<Subtask>,
        recurrenceJson: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // ── Form state ─────────────────────────────────────
    var title by remember { mutableStateOf(editingTask?.title ?: "") }
    var description by remember { mutableStateOf(editingTask?.description ?: "") }
    var selectedCategoryId by remember {
        mutableStateOf(editingTask?.categoryId ?: categories.firstOrNull()?.id ?: 1L)
    }
    var selectedPriority by remember {
        mutableStateOf(editingTask?.getPriority() ?: Priority.OTHER)
    }
    var startDate by remember { mutableStateOf(editingTask?.startDate ?: DateUtils.today()) }
    var deadline by remember { mutableStateOf(editingTask?.deadline ?: startDate) }
    val initialRecurrence = remember(editingTask?.recurrenceJson) {
        editingTask?.recurrenceJson?.let {
            runCatching { Json.decodeFromString<RecurrenceType>(it) }.getOrNull()
        }
    }
    var recurrenceEnabled by remember { mutableStateOf(initialRecurrence != null) }
    var recurrenceMode by remember { mutableStateOf<RecurrenceType?>(initialRecurrence) }
    var recurrenceInterval by remember {
        mutableStateOf(
            (initialRecurrence as? RecurrenceType.EveryXDays)?.interval?.toString() ?: "2"
        )
    }
    var recurrenceWeekDay by remember {
        mutableStateOf(
            (initialRecurrence as? RecurrenceType.WeeklyOnDay)?.dayOfWeek
                ?: androidDayToRecurrenceDay(DateUtils.getCalendar(startDate)?.get(Calendar.DAY_OF_WEEK) ?: Calendar.MONDAY)
        )
    }

    val subtasks = remember {
        mutableStateListOf<Subtask>().apply {
            editingTask?.subtasksJson?.let { json ->
                try {
                    addAll(Json.decodeFromString<List<Subtask>>(json))
                } catch (_: Exception) {}
            }
        }
    }

    // Date picker states
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showDeadlinePicker by remember { mutableStateOf(false) }

    val isEditing = editingTask != null
    val titleError = title.isBlank()
    val deadlineError = deadline.isNullOrBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Header
            Text(
                text = if (isEditing) "✏️ Modifier la tâche" else "✨ Nouvelle tâche",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titre *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = titleError,
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Description
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description / Notes") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                maxLines = 4,
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Category picker
            Text(
                text = "📂 Catégorie",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    val parsedCatColor = try {
                        Color(android.graphics.Color.parseColor(cat.colorHex))
                    } catch (e: Exception) {
                        null
                    }
                    val catColor = parsedCatColor ?: MaterialTheme.colorScheme.secondary
                    val isSelected = selectedCategoryId == cat.id

                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategoryId = cat.id },
                        label = {
                            Text(
                                cat.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) Color.White else catColor
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = catColor.copy(alpha = 0.15f),
                            selectedContainerColor = catColor
                        ),
                        border = null
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Priority picker
            Text(
                text = "🎯 Priorité",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Priority.entries.forEach { p ->
                    val isSelected = selectedPriority == p
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedPriority = p },
                        label = {
                            Text(
                                p.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) Color.White else p.color
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.color.copy(alpha = 0.15f),
                            selectedContainerColor = p.color
                        ),
                        border = null
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Dates
            Text(
                text = "📅 Dates",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Start date
                    OutlinedButton(
                    onClick = { showStartDatePicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Début: ${DateUtils.format(startDate)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                // Deadline
                OutlinedButton(
                    onClick = { showDeadlinePicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Fin *: ${DateUtils.format(deadline)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (deadlineError) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "La date de fin est obligatoire",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Recurrence
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🔁 Récurrence",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                FilterChip(
                    selected = recurrenceEnabled,
                    onClick = {
                        recurrenceEnabled = !recurrenceEnabled
                        if (!recurrenceEnabled) recurrenceMode = null
                        if (recurrenceMode == null) recurrenceMode = RecurrenceType.Daily
                    },
                    label = { Text(if (recurrenceEnabled) "Activée" else "Aucune") },
                    shape = RoundedCornerShape(16.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        selectedContainerColor = MaterialTheme.colorScheme.primary
                    ),
                    border = null
                )
            }

            if (recurrenceEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recurrenceOptions.forEach { option ->
                        val currentClass = recurrenceMode?.let { it::class }
                        val isSelected = currentClass == option::class
                        FilterChip(
                            selected = isSelected,
                            onClick = { recurrenceMode = option },
                            label = { Text(optionLabel(option)) },
                            shape = RoundedCornerShape(16.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                selectedContainerColor = MaterialTheme.colorScheme.primary
                            ),
                            border = null
                        )
                    }
                }

                if (recurrenceMode is RecurrenceType.EveryXDays) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = recurrenceInterval,
                        onValueChange = { recurrenceInterval = it.filter(Char::isDigit).take(3) },
                        label = { Text("Tous les X jours") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                if (recurrenceMode is RecurrenceType.WeeklyOnDay) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            1 to "Lun",
                            2 to "Mar",
                            3 to "Mer",
                            4 to "Jeu",
                            5 to "Ven",
                            6 to "Sam",
                            7 to "Dim"
                        ).forEach { (day, label) ->
                            val selected = recurrenceWeekDay == day
                            FilterChip(
                                selected = selected,
                                onClick = { recurrenceWeekDay = day },
                                label = { Text(label) },
                                shape = RoundedCornerShape(16.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    selectedContainerColor = MaterialTheme.colorScheme.primary
                                ),
                                border = null
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = recurrenceSummary(recurrenceMode, recurrenceInterval, recurrenceWeekDay),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Subtasks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📝 Sous-tâches (${subtasks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { subtasks.add(Subtask("")) }) {
                    Icon(Icons.Default.Add, contentDescription = "Ajouter sous-tâche")
                }
            }

            subtasks.forEachIndexed { index, subtask ->
                SubtaskItem(
                    text = subtask.text,
                    isDone = subtask.isDone,
                    onTextChange = { subtasks[index] = subtask.copy(text = it) },
                    onToggle = { subtasks[index] = subtask.copy(isDone = it) },
                    onRemove = { subtasks.removeAt(index) }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Annuler")
                }

                Button(
                    onClick = {
                        if (title.isNotBlank() && !deadline.isNullOrBlank()) {
                            val cleanSubtasks = subtasks.filter { it.text.isNotBlank() }
                            val recurrenceJson = if (recurrenceEnabled) {
                                val mode = when (val currentMode = recurrenceMode ?: RecurrenceType.Daily) {
                                    is RecurrenceType.EveryXDays -> currentMode.copy(
                                        interval = recurrenceInterval.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                    )
                                    is RecurrenceType.WeeklyOnDay -> currentMode.copy(dayOfWeek = recurrenceWeekDay)
                                    else -> currentMode
                                }
                                Json.encodeToString(RecurrenceType.serializer(), mode)
                            } else null
                            onSave(
                                title.trim(),
                                description.ifBlank { null },
                                selectedCategoryId,
                                selectedPriority,
                                startDate,
                                deadline,
                                cleanSubtasks,
                                recurrenceJson
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = title.isNotBlank() && !deadline.isNullOrBlank(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("Sauvegarder ✨")
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // Date Pickers
    if (showStartDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("Annuler")
                }
            }
        ) {
            val state = rememberDatePickerState()
            DatePicker(state = state)
            state.selectedDateMillis?.let {
                startDate = DateUtils.fromMillis(it)
            }
        }
    }

    if (showDeadlinePicker) {
        DatePickerDialog(
            onDismissRequest = { showDeadlinePicker = false },
            confirmButton = {
                TextButton(onClick = { showDeadlinePicker = false }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeadlinePicker = false }) {
                    Text("Annuler")
                }
            }
        ) {
            val state = rememberDatePickerState()
            DatePicker(state = state)
            state.selectedDateMillis?.let {
                deadline = DateUtils.fromMillis(it)
            }
        }
    }
}

private val recurrenceOptions = listOf<RecurrenceType>(
    RecurrenceType.Daily,
    RecurrenceType.EveryXDays(2),
    RecurrenceType.WeeklyOnDay(1),
    RecurrenceType.WeeklySliding,
    RecurrenceType.Monthly,
    RecurrenceType.Yearly
)

private fun optionLabel(option: RecurrenceType): String = when (option) {
    RecurrenceType.Daily -> "Chaque jour"
    is RecurrenceType.EveryXDays -> "Tous les X jours"
    is RecurrenceType.WeeklyOnDay -> "Chaque semaine"
    RecurrenceType.WeeklySliding -> "7 jours glissants"
    RecurrenceType.Monthly -> "Chaque mois"
    RecurrenceType.Yearly -> "Chaque année"
    is RecurrenceType.Custom -> "Personnalisé"
}

private fun recurrenceSummary(
    recurrence: RecurrenceType?,
    interval: String,
    weekDay: Int
): String = when (recurrence) {
    null -> "Aucune récurrence"
    RecurrenceType.Daily -> "Répétition quotidienne"
    is RecurrenceType.EveryXDays -> "Répétition tous les ${interval.ifBlank { "?" }} jours"
    is RecurrenceType.WeeklyOnDay -> "Répétition chaque semaine"
    RecurrenceType.WeeklySliding -> "Répétition glissante sur 7 jours"
    RecurrenceType.Monthly -> "Répétition mensuelle"
    RecurrenceType.Yearly -> "Répétition annuelle"
    is RecurrenceType.Custom -> "Récurrence personnalisée"
}

private fun androidDayToRecurrenceDay(androidDay: Int): Int = when (androidDay) {
    Calendar.MONDAY -> 1
    Calendar.TUESDAY -> 2
    Calendar.WEDNESDAY -> 3
    Calendar.THURSDAY -> 4
    Calendar.FRIDAY -> 5
    Calendar.SATURDAY -> 6
    Calendar.SUNDAY -> 7
    else -> 1
}
