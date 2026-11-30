package com.example.todotoday.data.recurrence

import com.example.todotoday.data.recurrence.RecurrenceRule.Anchor
import com.example.todotoday.data.recurrence.RecurrenceRule.Freq
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Computes the next occurrence of a recurring task.
 * Pure functions on calendar dates (no time, no time zone): same results on every device.
 * Must pass every case of LifeQuest/shared/recurrence/vectors.json (see RecurrenceEngineTest).
 */
object RecurrenceEngine {

    /** Safety limit when walking through periods (e.g. a 2nd Tuesday that never matches). */
    private const val MAX_PERIODS = 2_000

    /**
     * @param seed first due date of the series (defines the phase and the default days)
     * @param previousDue due date of the occurrence that has just been done
     * @param completedOn day it was done
     * @return the next due date, or null when the series is over (`until` passed)
     */
    fun next(rule: RecurrenceRule, seed: LocalDate, previousDue: LocalDate, completedOn: LocalDate): LocalDate? {
        val interval = rule.interval.coerceAtLeast(1).toLong()
        val result = when (rule.anchor) {
            Anchor.COMPLETION -> when (rule.freq) {
                Freq.DAILY -> completedOn.plusDays(interval)
                Freq.WEEKLY -> completedOn.plusWeeks(interval)
                Freq.MONTHLY -> completedOn.plusMonths(interval) // clamps to the end of the month
                Freq.YEARLY -> completedOn.plusYears(interval)   // Feb 29 -> Feb 28
            }
            Anchor.SCHEDULE -> firstScheduledAfter(rule, seed, maxOf(previousDue, completedOn), interval)
        }
        val until = rule.until?.let(LocalDate::parse)
        return if (result == null || (until != null && result.isAfter(until))) null else result
    }

    /** First date of the calendar (rule + seed) strictly after [after]. */
    private fun firstScheduledAfter(rule: RecurrenceRule, seed: LocalDate, after: LocalDate, interval: Long): LocalDate? {
        val earliest = maxOf(after.plusDays(1), seed)
        return when (rule.freq) {
            Freq.DAILY -> {
                val days = ChronoUnit.DAYS.between(seed, earliest)
                val steps = Math.floorDiv(days + interval - 1, interval) // round up
                seed.plusDays(steps * interval)
            }
            Freq.WEEKLY -> {
                val days = (rule.byWeekday?.takeIf { it.isNotEmpty() } ?: listOf(seed.dayOfWeek.value)).sorted()
                val seedWeek = seed.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val startWeek = earliest.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                var period = alignDown(ChronoUnit.WEEKS.between(seedWeek, startWeek), interval)
                repeat(MAX_PERIODS) {
                    val monday = seedWeek.plusWeeks(period)
                    days.map { monday.plusDays((it - 1).toLong()) }
                        .firstOrNull { !it.isBefore(earliest) }
                        ?.let { return it }
                    period += interval
                }
                null
            }
            Freq.MONTHLY -> {
                val seedMonth = YearMonth.from(seed)
                var period = alignDown(ChronoUnit.MONTHS.between(seedMonth, YearMonth.from(earliest)), interval)
                repeat(MAX_PERIODS) {
                    val candidate = dayInMonth(rule, seed, seedMonth.plusMonths(period))
                    if (candidate != null && !candidate.isBefore(earliest)) return candidate
                    period += interval
                }
                null
            }
            Freq.YEARLY -> {
                var period = alignDown((earliest.year - seed.year).toLong(), interval)
                repeat(MAX_PERIODS) {
                    val month = YearMonth.of(seed.year + period.toInt(), seed.month)
                    val day = rule.byMonthDay ?: seed.dayOfMonth
                    val candidate = clampedDay(month, day)
                    if (!candidate.isBefore(earliest)) return candidate
                    period += interval
                }
                null
            }
        }
    }

    /** Date of the occurrence inside a given month (nth weekday, or day of month clamped). */
    private fun dayInMonth(rule: RecurrenceRule, seed: LocalDate, month: YearMonth): LocalDate? {
        val position = rule.bySetPos
        val weekday = rule.byWeekday?.firstOrNull()
        if (position != null && weekday != null) {
            val dow = DayOfWeek.of(weekday)
            return if (position == -1) {
                month.atEndOfMonth().with(TemporalAdjusters.previousOrSame(dow))
            } else {
                val date = month.atDay(1).with(TemporalAdjusters.dayOfWeekInMonth(position, dow))
                date.takeIf { YearMonth.from(it) == month } // a 5th Tuesday may not exist
            }
        }
        return clampedDay(month, rule.byMonthDay ?: seed.dayOfMonth)
    }

    /** Day of month, -1 = last day; 31 in a 30-day month gives the 30th (clamped, no drift). */
    private fun clampedDay(month: YearMonth, day: Int): LocalDate =
        if (day == -1) month.atEndOfMonth() else month.atDay(day.coerceIn(1, month.lengthOfMonth()))

    private fun alignDown(value: Long, interval: Long): Long =
        Math.floorDiv(value, interval) * interval
}
