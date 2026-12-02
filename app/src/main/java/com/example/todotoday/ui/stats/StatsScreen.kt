package com.example.todotoday.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.style.TextAlign
import com.example.todotoday.TodoApplication
import com.example.todotoday.data.model.Priority
import com.example.todotoday.util.DateUtils
import com.example.todotoday.viewmodel.SettingsViewModel
import java.util.Calendar
import java.util.Locale

@Composable
fun StatsScreen(
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val deadlineStats by settingsViewModel.deadlineStats.collectAsState()
    val tasksByCategory by settingsViewModel.tasksByCategory.collectAsState()
    val tasksByPriority by settingsViewModel.tasksByPriority.collectAsState()
    val categories by settingsViewModel.categories.collectAsState()
    val statsMonth by settingsViewModel.statsMonth.collectAsState()
    val statsYear by settingsViewModel.statsYear.collectAsState()

    var showDeleteDialog by remember { mutableStateOf(false) }

    // Priority x category counts: not exposed by the ViewModel, computed here from the repository
    val appContext = LocalContext.current.applicationContext
    var crossCounts by remember { mutableStateOf<Map<Pair<String, Long>, Int>>(emptyMap()) }
    LaunchedEffect(statsMonth, statsYear, tasksByCategory, tasksByPriority) {
        val repo = (appContext as TodoApplication).repository
        val start = DateUtils.getFirstDayOfMonth(statsYear, statsMonth)
        val end = DateUtils.getLastDayOfMonth(statsYear, statsMonth)
        crossCounts = repo.getCompletedInRange(start, end)
            .groupingBy { it.priority to it.categoryId }
            .eachCount()
    }

    val monthName = Calendar.getInstance().apply {
        set(Calendar.MONTH, statsMonth)
    }.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.FRANCE)
        ?.replaceFirstChar { it.uppercase() } ?: ""

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "📊 Statistiques",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Month selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { settingsViewModel.changeStatsMonth(-1) }) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Mois précédent")
            }
            Text(
                text = "$monthName $statsYear",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = { settingsViewModel.changeStatsMonth(1) }) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Mois suivant")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Respect des délais ─────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "⏰ Respect des délais",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                val total = deadlineStats.onTime + deadlineStats.late1to3 + deadlineStats.lateMore3

                if (total == 0) {
                    Text(
                        text = "Aucune donnée pour ce mois",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Donut chart
                        DonutChart(
                            values = listOf(
                                deadlineStats.onTime.toFloat(),
                                deadlineStats.late1to3.toFloat(),
                                deadlineStats.lateMore3.toFloat()
                            ),
                            colors = listOf(
                                Color(0xFF6BCB77),
                                Color(0xFFFFA06B),
                                Color(0xFFFF6B6B)
                            ),
                            modifier = Modifier.size(100.dp)
                        )

                        Column {
                            StatRow("✅ Dans les temps", deadlineStats.onTime, Color(0xFF6BCB77))
                            StatRow("⚠️ 1-3 jours retard", deadlineStats.late1to3, Color(0xFFFFA06B))
                            StatRow("❌ +3 jours retard", deadlineStats.lateMore3, Color(0xFFFF6B6B))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Par catégorie ──────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "📂 Par catégorie",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                val categoryMap = categories.associateBy { it.id }
                if (tasksByCategory.isEmpty()) {
                    Text(
                        "Aucune donnée",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                } else {
                    val maxVal = tasksByCategory.values.maxOrNull()?.toFloat() ?: 1f
                    tasksByCategory.forEach { (catId, count) ->
                        val cat = categoryMap[catId]
                        val parsedColor = try {
                            cat?.let { Color(android.graphics.Color.parseColor(it.colorHex)) }
                        } catch (e: Exception) {
                            null
                        }
                        val color = parsedColor ?: MaterialTheme.colorScheme.primary

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 3.dp)
                        ) {
                            Text(
                                text = cat?.name ?: "?",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(100.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(count / maxVal)
                                    .height(16.dp)
                                    .background(color, RoundedCornerShape(4.dp))
                            )
                            if (count / maxVal < 1f) {
                                Spacer(modifier = Modifier.weight(1f - count / maxVal))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("$count", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Par priorité ───────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "🎯 Par priorité",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (tasksByPriority.isEmpty()) {
                    Text(
                        "Aucune donnée",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                } else {
                    val maxVal = tasksByPriority.values.maxOrNull()?.toFloat() ?: 1f
                    Priority.entries.forEach { p ->
                        val count = tasksByPriority[p.name] ?: 0
                        if (count > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 3.dp)
                            ) {
                                Text(
                                    text = p.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.width(120.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(count / maxVal)
                                        .height(16.dp)
                                        .background(p.color, RoundedCornerShape(4.dp))
                                )
                                if (count / maxVal < 1f) {
                                    Spacer(modifier = Modifier.weight(1f - count / maxVal))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("$count", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Priorité x Catégorie ───────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "🧮 Priorité × Catégorie",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (crossCounts.isEmpty()) {
                    Text(
                        "Aucune donnée",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                } else {
                    val cellW = 64.dp
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(120.dp))
                            categories.forEach { cat ->
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(cellW)
                                )
                            }
                            Text(
                                "Total",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(cellW)
                            )
                        }
                        Priority.entries.forEach { p ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.width(120.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(10.dp).background(p.color, CircleShape))
                                    Spacer(Modifier.width(6.dp))
                                    Text(p.displayName, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                categories.forEach { cat ->
                                    val n = crossCounts[p.name to cat.id] ?: 0
                                    Text(
                                        text = if (n == 0) "·" else "$n",
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .width(cellW)
                                            .padding(horizontal = 4.dp)
                                            .background(
                                                if (n == 0) Color.Transparent else p.color.copy(alpha = 0.35f),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .padding(vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "${crossCounts.filterKeys { it.first == p.name }.values.sum()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(cellW)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Text(
                                "Total",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(120.dp)
                            )
                            categories.forEach { cat ->
                                Text(
                                    text = "${crossCounts.filterKeys { it.second == cat.id }.values.sum()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(cellW)
                                )
                            }
                            Text(
                                text = "${crossCounts.values.sum()}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(cellW)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ── Clear data button ──────────────────────────
        Button(
            onClick = { showDeleteDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFF6B6B).copy(alpha = 0.15f),
                contentColor = Color(0xFFFF6B6B)
            )
        ) {
            Icon(Icons.Default.DeleteSweep, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Effacer les données passées 🗑️")
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    // Delete confirmation dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Effacer les données ?") },
            text = {
                Text("Voulez-vous effacer toutes les tâches terminées ou seulement celles avant le mois sélectionné ?")
            },
            confirmButton = {
                TextButton(onClick = {
                    settingsViewModel.clearAllData()
                    showDeleteDialog = false
                }) {
                    Text("Tout effacer", color = Color(0xFFFF6B6B))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Annuler")
                    }
                    TextButton(onClick = {
                        settingsViewModel.clearPastData()
                        showDeleteDialog = false
                    }) {
                        Text("Avant ce mois")
                    }
                }
            }
        )
    }
}

@Composable
private fun StatRow(label: String, value: Int, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$label : $value",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun DonutChart(
    values: List<Float>,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    val total = values.sum()
    if (total == 0f) return

    Canvas(modifier = modifier) {
        val strokeWidth = 20f
        val radius = (size.minDimension - strokeWidth) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        var startAngle = -90f
        values.forEachIndexed { index, value ->
            val sweep = (value / total) * 360f
            drawArc(
                color = colors[index],
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            startAngle += sweep
        }
    }
}
