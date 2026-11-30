package com.example.todotoday.ui.task

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.todotoday.data.recurrence.RecurrenceRule
import com.example.todotoday.data.recurrence.RecurrenceRule.Anchor
import com.example.todotoday.data.recurrence.RecurrenceRule.Freq
import java.time.LocalDate
import java.time.YearMonth

private val WEEKDAYS = listOf(1 to "Lun", 2 to "Mar", 3 to "Mer", 4 to "Jeu", 5 to "Ven", 6 to "Sam", 7 to "Dim")
private val WEEKDAY_NAMES = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")

/**
 * Editor for a [RecurrenceRule] (format v1 shared with LifeQuest).
 * @param referenceDate due date of the task ("yyyy-MM-dd"): used to suggest days.
 */
@Composable
fun RecurrenceEditor(
    rule: RecurrenceRule,
    referenceDate: String,
    onChange: (RecurrenceRule) -> Unit
) {
    val ref = runCatching { LocalDate.parse(referenceDate) }.getOrElse { LocalDate.now() }

    Column {
        // Period
        ChipRow {
            listOf(Freq.DAILY to "Jours", Freq.WEEKLY to "Semaines", Freq.MONTHLY to "Mois", Freq.YEARLY to "Années")
                .forEach { (freq, label) ->
                    Chip(label, rule.freq == freq) { onChange(defaultRuleFor(freq, rule.interval, rule.anchor, ref)) }
                }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tous les", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                value = rule.interval.toString(),
                onValueChange = { text ->
                    text.filter(Char::isDigit).take(3).toIntOrNull()?.let { onChange(rule.copy(interval = it.coerceAtLeast(1))) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(80.dp),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(unitLabel(rule.freq, rule.interval), style = MaterialTheme.typography.bodyMedium)
        }

        // Fixed calendar or from completion
        Spacer(Modifier.height(8.dp))
        ChipRow {
            Chip("Calendrier fixe", rule.anchor == Anchor.SCHEDULE) { onChange(rule.copy(anchor = Anchor.SCHEDULE)) }
            Chip("À partir de la réalisation", rule.anchor == Anchor.COMPLETION) {
                onChange(rule.copy(anchor = Anchor.COMPLETION))
            }
        }

        // Day choices (only meaningful on a fixed calendar)
        if (rule.anchor == Anchor.SCHEDULE && rule.freq == Freq.WEEKLY) {
            Spacer(Modifier.height(8.dp))
            ChipRow {
                val selected = rule.byWeekday ?: listOf(ref.dayOfWeek.value)
                WEEKDAYS.forEach { (day, label) ->
                    Chip(label, day in selected) {
                        val updated = if (day in selected) selected - day else selected + day
                        if (updated.isNotEmpty()) onChange(rule.copy(byWeekday = updated.sorted()))
                    }
                }
            }
        }

        if (rule.anchor == Anchor.SCHEDULE && rule.freq == Freq.MONTHLY) {
            Spacer(Modifier.height(8.dp))
            val nth = nthWeekdayOf(ref)
            ChipRow {
                Chip("Le ${ref.dayOfMonth}", rule.bySetPos == null && rule.byMonthDay != -1) {
                    onChange(rule.copy(byMonthDay = ref.dayOfMonth, bySetPos = null, byWeekday = null))
                }
                Chip("Le dernier jour", rule.byMonthDay == -1) {
                    onChange(rule.copy(byMonthDay = -1, bySetPos = null, byWeekday = null))
                }
                Chip("Le ${positionLabel(nth.first)} ${WEEKDAY_NAMES[nth.second - 1]}", rule.bySetPos != null) {
                    onChange(rule.copy(byMonthDay = null, bySetPos = nth.first, byWeekday = listOf(nth.second)))
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = describe(rule, ref),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        )
    }
}

/** Default rule when the period changes: days taken from the due date. */
fun defaultRuleFor(freq: Freq, interval: Int, anchor: Anchor, ref: LocalDate): RecurrenceRule = when (freq) {
    Freq.DAILY -> RecurrenceRule.daily(interval, anchor)
    Freq.WEEKLY -> RecurrenceRule.weekly(listOf(ref.dayOfWeek.value), interval).copy(anchor = anchor)
    Freq.MONTHLY -> RecurrenceRule.monthlyOnDay(ref.dayOfMonth, interval).copy(anchor = anchor)
    Freq.YEARLY -> RecurrenceRule.yearly(interval).copy(anchor = anchor)
}

/** Plain-language summary, e.g. "Toutes les 2 semaines, le lundi et le jeudi". */
fun describe(rule: RecurrenceRule, ref: LocalDate): String {
    val n = rule.interval
    val every = when (rule.freq) {
        Freq.DAILY -> if (n == 1) "Tous les jours" else "Tous les $n jours"
        Freq.WEEKLY -> if (n == 1) "Toutes les semaines" else "Toutes les $n semaines"
        Freq.MONTHLY -> if (n == 1) "Tous les mois" else "Tous les $n mois"
        Freq.YEARLY -> if (n == 1) "Tous les ans" else "Tous les $n ans"
    }
    if (rule.anchor == Anchor.COMPLETION) return "$every après l'avoir fait"
    val detail = when (rule.freq) {
        Freq.DAILY -> null
        Freq.WEEKLY -> (rule.byWeekday ?: listOf(ref.dayOfWeek.value)).joinToString(" et ") { "le " + WEEKDAY_NAMES[it - 1] }
        Freq.MONTHLY -> when {
            rule.bySetPos != null && rule.byWeekday?.firstOrNull() != null ->
                "le ${positionLabel(rule.bySetPos)} ${WEEKDAY_NAMES[rule.byWeekday.first() - 1]}"
            rule.byMonthDay == -1 -> "le dernier jour"
            else -> "le ${rule.byMonthDay ?: ref.dayOfMonth}" + if ((rule.byMonthDay ?: ref.dayOfMonth) > 28) " (ou le dernier jour du mois)" else ""
        }
        Freq.YEARLY -> "le ${ref.dayOfMonth}/${"%02d".format(ref.monthValue)}"
    }
    return if (detail == null) every else "$every, $detail"
}

/** (position, weekday) of a date in its month: the 4th or 5th occurrence becomes "last" when it is the last one. */
private fun nthWeekdayOf(date: LocalDate): Pair<Int, Int> {
    val position = (date.dayOfMonth - 1) / 7 + 1
    val isLast = date.plusWeeks(1).let { YearMonth.from(it) != YearMonth.from(date) }
    return (if (isLast && position >= 4) -1 else position) to date.dayOfWeek.value
}

private fun positionLabel(position: Int): String = when (position) {
    -1 -> "dernier"
    1 -> "1er"
    else -> "${position}e"
}

private fun unitLabel(freq: Freq, n: Int): String = when (freq) {
    Freq.DAILY -> if (n > 1) "jours" else "jour"
    Freq.WEEKLY -> if (n > 1) "semaines" else "semaine"
    Freq.MONTHLY -> "mois"
    Freq.YEARLY -> if (n > 1) "ans" else "an"
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = RoundedCornerShape(16.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            selectedContainerColor = MaterialTheme.colorScheme.primary
        ),
        border = null
    )
}
