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
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.Delete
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
import com.example.todotoday.data.recurrence.RecurrenceRule
import java.time.LocalDate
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
    onDismiss: () -> Unit,
    onDelete: (Task) -> Unit = {},
    onSkipOccurrence: (Task) -> Unit = {},
    onDeleteSeries: (Task) -> Unit = {}
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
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
    // Recurrence rule v1 (shared with LifeQuest); null = no recurrence
    var recurrence by remember {
        mutableStateOf(RecurrenceRule.fromJson(editingTask?.recurrenceJson))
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
                    selected = recurrence != null,
                    onClick = {
                        recurrence = if (recurrence == null) {
                            val ref = runCatching { LocalDate.parse(deadline ?: startDate) }.getOrElse { LocalDate.now() }
                            defaultRuleFor(RecurrenceRule.Freq.WEEKLY, 1, RecurrenceRule.Anchor.SCHEDULE, ref)
                        } else null
                    },
                    label = { Text(if (recurrence != null) "Activée" else "Aucune") },
                    shape = RoundedCornerShape(16.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        selectedContainerColor = MaterialTheme.colorScheme.primary
                    ),
                    border = null
                )
            }

            recurrence?.let { rule ->
                Spacer(modifier = Modifier.height(8.dp))
                RecurrenceEditor(
                    rule = rule,
                    referenceDate = deadline ?: startDate,
                    onChange = { recurrence = it }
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
                            val recurrenceJson = recurrence?.toJson()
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

            // Delete (existing task only), with confirmation
            if (editingTask != null) {
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Supprimer la tâche", color = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // Date Pickers
    if (showDeleteDialog && editingTask != null) {
        val isRecurring = editingTask.recurrenceJson != null && editingTask.seriesUuid != null
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text("Supprimer « ${editingTask.title} » ?") },
            text = {
                Text(
                    if (isRecurring) "C'est une tâche récurrente. Vous pouvez sauter seulement cette fois " +
                        "(la suivante sera créée), ou arrêter la série (les occurrences à venir sont supprimées, " +
                        "l'historique des tâches faites est gardé)."
                    else "Cette action est définitive."
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (isRecurring) {
                        TextButton(onClick = { showDeleteDialog = false; onSkipOccurrence(editingTask) }) {
                            Text("Sauter cette fois")
                        }
                        TextButton(onClick = { showDeleteDialog = false; onDeleteSeries(editingTask) }) {
                            Text("Supprimer la série", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        TextButton(onClick = { showDeleteDialog = false; onDelete(editingTask) }) {
                            Text("Supprimer", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showDeleteDialog = false }) { Text("Annuler") }
                }
            }
        )
    }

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
