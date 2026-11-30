package com.example.todotoday.data.recurrence

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Recurrence rule, format v1 shared with LifeQuest.
 * Reference: LifeQuest/shared/recurrence/SPEC.md (and vectors.json for the expected behaviour).
 */
@Serializable
data class RecurrenceRule(
    val v: Int = 1,
    val freq: Freq,
    val interval: Int = 1,
    /** 1 = Monday … 7 = Sunday */
    val byWeekday: List<Int>? = null,
    /** MONTHLY only: 1..4 = nth weekday, -1 = last */
    val bySetPos: Int? = null,
    /** 1..31, -1 = last day of the month */
    val byMonthDay: Int? = null,
    val anchor: Anchor = Anchor.SCHEDULE,
    /** Last allowed date, "yyyy-MM-dd", included */
    val until: String? = null
) {
    @Serializable
    enum class Freq { DAILY, WEEKLY, MONTHLY, YEARLY }

    @Serializable
    enum class Anchor {
        /** Fixed calendar ("every Monday") */
        SCHEDULE,
        /** Counted from the day the task was done ("3 days after") */
        COMPLETION
    }

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }

        /** Returns null for a missing or unreadable rule (the task is then treated as non-recurring). */
        fun fromJson(value: String?): RecurrenceRule? =
            value?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() }

        // Shortcuts used by the task editor
        fun daily(interval: Int = 1, anchor: Anchor = Anchor.SCHEDULE) =
            RecurrenceRule(freq = Freq.DAILY, interval = interval, anchor = anchor)

        fun weekly(days: List<Int>, interval: Int = 1) =
            RecurrenceRule(freq = Freq.WEEKLY, interval = interval, byWeekday = days.sorted().distinct())

        fun monthlyOnDay(day: Int?, interval: Int = 1) =
            RecurrenceRule(freq = Freq.MONTHLY, interval = interval, byMonthDay = day)

        fun monthlyNthWeekday(position: Int, weekday: Int, interval: Int = 1) =
            RecurrenceRule(freq = Freq.MONTHLY, interval = interval, byWeekday = listOf(weekday), bySetPos = position)

        fun yearly(interval: Int = 1) = RecurrenceRule(freq = Freq.YEARLY, interval = interval)
    }
}
