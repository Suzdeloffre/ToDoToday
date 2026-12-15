package com.example.todotoday.ui.task

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.todotoday.data.model.Priority
import com.example.todotoday.util.DateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * One step of a task in the editor: text, optional deadline and optional priority
 * (null = the task's own). [taskDeadline] is used to warn about a step due after the task.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtaskItem(
    text: String,
    isDone: Boolean,
    onTextChange: (String) -> Unit,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    deadline: String? = null,
    priority: String? = null,
    taskDeadline: String? = null,
    onDeadlineChange: (String?) -> Unit = {},
    onPriorityChange: (String?) -> Unit = {}
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showPriorityMenu by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isDone,
                onCheckedChange = onToggle,
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = MaterialTheme.colorScheme.outline
                )
            )
            Spacer(modifier = Modifier.width(4.dp))
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Sous-tâche...") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Supprimer",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                )
            }
        }

        // Step deadline and priority
        Row(
            modifier = Modifier.padding(start = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { showDatePicker = true },
                label = {
                    Text(
                        if (deadline == null) "Échéance" else "Avant le ${DateUtils.format(deadline)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(14.dp)) }
            )
            if (deadline != null) {
                IconButton(onClick = { onDeadlineChange(null) }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Effacer l'échéance de l'étape",
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Box {
                val p = priority?.let(Priority::fromName)
                AssistChip(
                    onClick = { showPriorityMenu = true },
                    label = {
                        Text(p?.displayName ?: "Priorité de la tâche", style = MaterialTheme.typography.labelSmall)
                    },
                    leadingIcon = {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(p?.color ?: MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                )
                DropdownMenu(expanded = showPriorityMenu, onDismissRequest = { showPriorityMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Comme la tâche") },
                        onClick = { onPriorityChange(null); showPriorityMenu = false }
                    )
                    Priority.entries.forEach { entry ->
                        DropdownMenuItem(
                            text = { Text(entry.displayName, color = entry.color) },
                            onClick = { onPriorityChange(entry.name); showPriorityMenu = false }
                        )
                    }
                }
            }
        }

        if (deadline != null && taskDeadline != null && deadline > taskDeadline) {
            Text(
                text = "Cette étape finit après la tâche",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 48.dp)
            )
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = deadline?.let {
                runCatching { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    // The picker returns midnight UTC of the chosen day
                    state.selectedDateMillis?.let {
                        onDeadlineChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
