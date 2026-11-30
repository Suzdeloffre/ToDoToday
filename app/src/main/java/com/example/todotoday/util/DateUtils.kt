package com.example.todotoday.util

import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale

/**
 * Utilitaires pour les dates.
 * Format standard : "yyyy-MM-dd"
 */
object DateUtils {
    // Locale.ROOT: always Western digits in the stored dates, whatever the phone language
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
    private val displayFormat = SimpleDateFormat("dd MMM yyyy", Locale.FRANCE)
    private val monthYearFormat = SimpleDateFormat("MMMM yyyy", Locale.FRANCE)

    fun today(): String = LocalDate.now().toString()

    fun format(dateString: String?): String {
        if (dateString == null) return ""
        return try {
            val date = dateFormat.parse(dateString)
            if (date != null) displayFormat.format(date) else dateString
        } catch (e: Exception) {
            dateString
        }
    }

    fun monthYear(dateString: String): String {
        return try {
            val date = dateFormat.parse(dateString)
            if (date != null) monthYearFormat.format(date) else dateString
        } catch (e: Exception) {
            dateString
        }
    }

    /** Calendar days from today to [deadline] (negative = late). Correct across daylight-saving changes. */
    fun daysUntil(deadline: String?): Int? {
        if (deadline == null) return null
        return runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(deadline)).toInt() }.getOrNull()
    }

    /** Calendar days from [date1] to [date2]. Correct across daylight-saving changes. */
    fun daysBetween(date1: String, date2: String): Int =
        runCatching { ChronoUnit.DAYS.between(LocalDate.parse(date1), LocalDate.parse(date2)).toInt() }.getOrDefault(0)

    fun addDays(dateString: String, days: Int): String =
        runCatching { LocalDate.parse(dateString).plusDays(days.toLong()).toString() }.getOrDefault(dateString)

    fun getCalendar(dateString: String): Calendar? {
        return try {
            val date = dateFormat.parse(dateString) ?: return null
            Calendar.getInstance().apply { time = date }
        } catch (e: Exception) {
            null
        }
    }

    fun fromCalendar(calendar: Calendar): String {
        return dateFormat.format(calendar.time)
    }

    fun fromMillis(millis: Long): String {
        return dateFormat.format(millis)
    }

    fun getYear(dateString: String): Int {
        return getCalendar(dateString)?.get(Calendar.YEAR) ?: Calendar.getInstance().get(Calendar.YEAR)
    }

    fun getMonth(dateString: String): Int {
        return getCalendar(dateString)?.get(Calendar.MONTH) ?: Calendar.getInstance().get(Calendar.MONTH)
    }

    fun getFirstDayOfMonth(year: Int, month: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return dateFormat.format(cal.time)
    }

    fun getLastDayOfMonth(year: Int, month: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return dateFormat.format(cal.time)
    }

    fun getDaysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun getFirstDayOfWeekInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        // Convert to Monday=0 .. Sunday=6
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }
}
