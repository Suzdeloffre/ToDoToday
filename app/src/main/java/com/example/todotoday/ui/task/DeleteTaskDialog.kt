package com.example.todotoday.ui.task

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.example.todotoday.data.model.Task

/**
 * Delete confirmation, shared by the editor and the trash icon of the lists.
 * Recurring task: skip this occurrence, or stop the series (history kept).
 */
@Composable
fun DeleteTaskDialog(
    task: Task,
    onDelete: (Task) -> Unit,
    onSkipOccurrence: (Task) -> Unit,
    onDeleteSeries: (Task) -> Unit,
    onDismiss: () -> Unit
) {
    val isRecurring = task.recurrenceJson != null && task.seriesUuid != null
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null) },
        title = { Text("Supprimer « ${task.title} » ?") },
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
                    TextButton(onClick = { onDismiss(); onSkipOccurrence(task) }) {
                        Text("Sauter cette fois")
                    }
                    TextButton(onClick = { onDismiss(); onDeleteSeries(task) }) {
                        Text("Supprimer la série", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    TextButton(onClick = { onDismiss(); onDelete(task) }) {
                        Text("Supprimer", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Annuler") }
            }
        }
    )
}
