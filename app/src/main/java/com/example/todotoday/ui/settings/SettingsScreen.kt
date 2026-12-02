package com.example.todotoday.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.example.todotoday.data.model.Category
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.todotoday.ui.components.CategoryColorPicker
import com.example.todotoday.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val thresholdDays by settingsViewModel.thresholdDays.collectAsState()
    val morningHour by settingsViewModel.morningHour.collectAsState()
    val isDarkTheme by settingsViewModel.isDarkTheme.collectAsState()
    val categories by settingsViewModel.categories.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }
    var pendingImportText by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            val text = settingsViewModel.exportJson()
            val ok = text != null && withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } != null
                } catch (e: Exception) { false }
            }
            Toast.makeText(context, if (ok) "Sauvegarde exportée ✨" else "Échec de l'export", Toast.LENGTH_LONG).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { String(it.readBytes()) }
                } catch (e: Exception) { null }
            }
            if (text == null) Toast.makeText(context, "Fichier illisible", Toast.LENGTH_LONG).show()
            else pendingImportText = text
        }
    }

    categoryToDelete?.let { cat ->
        DeleteCategoryDialog(
            category = cat,
            others = categories.filter { it.id != cat.id },
            settingsViewModel = settingsViewModel,
            onDismiss = { categoryToDelete = null }
        )
    }

    pendingImportText?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingImportText = null },
            title = { Text("Importer la sauvegarde ?") },
            text = { Text("Toutes les catégories et tâches actuelles seront REMPLACÉES par celles du fichier.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImportText = null
                    scope.launch {
                        val r = settingsViewModel.importJson(text)
                        val msg = if (r == null) "Fichier invalide, rien n'a été modifié"
                        else "Import réussi : ${r.categories} catégories, ${r.tasks} tâches"
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }) { Text("Remplacer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingImportText = null }) { Text("Annuler") } }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "⚙\uFE0F Paramètres",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(20.dp))

        // ── Theme ──────────────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "\uD83C\uDF19 Thème sombre",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isDarkTheme) "Mode sombre activé" else "Mode clair activé",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = { settingsViewModel.setDarkTheme(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Escalation Threshold ───────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "⚡ Seuil d'escalade automatique",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Nombre de jours avant la deadline pour monter la priorité",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "$thresholdDays jours",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Slider(
                    value = thresholdDays.toFloat(),
                    onValueChange = { settingsViewModel.setThresholdDays(it.toInt()) },
                    valueRange = 1f..14f,
                    steps = 12,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Morning Reminder ───────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "\uD83D\uDD14 Rappel matinal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Heure du rappel pour les tâches du jour",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "${morningHour}h00",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Slider(
                    value = morningHour.toFloat(),
                    onValueChange = { settingsViewModel.setMorningHour(it.toInt()) },
                    valueRange = 5f..12f,
                    steps = 6,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Categories ─────────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "\uD83D\uDCC2 Catégories",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Modifier le nom et la couleur",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )

                Spacer(modifier = Modifier.height(12.dp))

                categories.forEachIndexed { index, category ->
                    var editName by remember(category.id) { mutableStateOf(category.name) }
                    var editColor by remember(category.id) { mutableStateOf(category.colorHex) }
                    var showColorPicker by remember { mutableStateOf(false) }

                    val parsedCatColor = try {
                        Color(android.graphics.Color.parseColor(editColor))
                    } catch (e: Exception) {
                        null
                    }
                    val catColor = parsedCatColor ?: MaterialTheme.colorScheme.primary

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = editName,
                                onValueChange = { newName ->
                                    editName = newName
                                    settingsViewModel.updateCategory(
                                        category.copy(name = newName)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                textStyle = MaterialTheme.typography.bodyMedium
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            // Color swatch button
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(catColor)
                                    .clickable { showColorPicker = !showColorPicker }
                            )
                        }

                        if (showColorPicker) {
                            Spacer(modifier = Modifier.height(8.dp))
                            CategoryColorPicker(
                                selectedColor = editColor,
                                onColorSelected = { newColor ->
                                    editColor = newColor
                                    settingsViewModel.updateCategory(
                                        category.copy(colorHex = newColor)
                                    )
                                    showColorPicker = false
                                }
                            )
                        }

                        if (index < categories.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (categories.size > 1) categoryToDelete = category
                            else Toast.makeText(context, "Impossible de supprimer la dernière catégorie", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        settingsViewModel.addCategory("Nouvelle catégorie", "#6200EE")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ajouter une catégorie")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Backup ─────────────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "\uD83D\uDCBE Sauvegarde",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Exporter ou importer catégories et tâches (fichier JSON)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        exportLauncher.launch("todotoday-sauvegarde-$date.json")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Exporter mes données") }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Importer une sauvegarde") }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

/** Asks where to move the tasks of a category before deleting it (or plain confirmation if empty). */
@Composable
private fun DeleteCategoryDialog(
    category: Category,
    others: List<Category>,
    settingsViewModel: SettingsViewModel,
    onDismiss: () -> Unit
) {
    var taskCount by remember(category.id) { mutableStateOf<Int?>(null) }
    var target by remember(category.id) { mutableStateOf<Long?>(others.firstOrNull()?.id) }
    LaunchedEffect(category.id) { taskCount = settingsViewModel.countTasks(category.id) }

    val count = taskCount ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Supprimer « ${category.name} » ?") },
        text = {
            if (count == 0) {
                Text("Cette catégorie est vide.")
            } else {
                Column {
                    Text("$count tâche(s) (terminées comprises) seront déplacées vers :")
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                        others.forEach { c ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { target = c.id },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = target == c.id, onClick = { target = c.id })
                                Text(c.name)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = count == 0 || target != null,
                onClick = {
                    settingsViewModel.deleteCategory(category, if (count == 0) null else target)
                    onDismiss()
                }
            ) {
                Text(if (count == 0) "Supprimer" else "Déplacer et supprimer", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
