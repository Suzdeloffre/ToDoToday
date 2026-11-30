package com.example.todotoday.util

import com.example.todotoday.data.model.RecurrenceType
import com.example.todotoday.data.model.RecurrenceUnit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Utilitaires pour les dates.
 * Format standard : "yyyy-MM-dd"
 */
object DateUtils {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val displayFormat = SimpleDateFormat("dd MMM yyyy", Locale.FRANCE)
    private val monthYearFormat = SimpleDateFormat("MMMM yyyy", Locale.FRANCE)

    fun today(): String {
        return dateFormat.format(Calendar.getInstance().time)
    }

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

    fun daysUntil(deadline: String?): Int? {
        if (deadline == null) return null
        return try {
            val deadlineDate = dateFormat.parse(deadline) ?: return null
            val todayCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffMs = deadlineDate.time - todayCal.timeInMillis
            (diffMs / (1000 * 60 * 60 * 24)).toInt()
        } catch (e: Exception) {
            null
        }
    }

    fun daysBetween(date1: String, date2: String): Int {
        return try {
            val d1 = dateFormat.parse(date1) ?: return 0
            val d2 = dateFormat.parse(date2) ?: return 0
            val diffMs = d2.time - d1.time
            (diffMs / (1000 * 60 * 60 * 24)).toInt()
        } catch (e: Exception) {
            0
        }
    }

    fun addDays(dateString: String, days: Int): String {
        return try {
            val date = dateFormat.parse(dateString) ?: return dateString
            val cal = Calendar.getInstance().apply {
                time = date
                add(Calendar.DAY_OF_MONTH, days)
            }
            dateFormat.format(cal.time)
        } catch (e: Exception) {
            dateString
        }
    }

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

    fun calculateNextRecurrenceDate(baseDate: String, recurrence: RecurrenceType): String {
        val cal = getCalendar(baseDate) ?: return baseDate
        when (recurrence) {
            is RecurrenceType.Daily -> cal.add(Calendar.DAY_OF_MONTH, 1)
            is RecurrenceType.EveryXDays -> cal.add(Calendar.DAY_OF_MONTH, recurrence.interval)
            is RecurrenceType.WeeklyOnDay -> {
                // Find next specific day of week
                val currentDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
                // Our RecurrenceType dayOfWeek: 1=Lundi .. 7=Dimanche
                val targetAndroidDay = when (recurrence.dayOfWeek) {
                    1 -> Calendar.MONDAY
                    2 -> Calendar.TUESDAY
                    3 -> Calendar.WEDNESDAY
                    4 -> Calendar.THURSDAY
                    5 -> Calendar.FRIDAY
                    6 -> Calendar.SATURDAY
                    7 -> Calendar.SUNDAY
                    else -> Calendar.MONDAY
                }
                var daysToAdd = targetAndroidDay - currentDayOfWeek
                if (daysToAdd <= 0) daysToAdd += 7
                cal.add(Calendar.DAY_OF_MONTH, daysToAdd)
            }
            is RecurrenceType.WeeklySliding -> cal.add(Calendar.DAY_OF_MONTH, 7)
            is RecurrenceType.Monthly -> cal.add(Calendar.MONTH, 1)
            is RecurrenceType.Yearly -> cal.add(Calendar.YEAR, 1)
            is RecurrenceType.Custom -> {
                val field = when (recurrence.unit) {
                    RecurrenceUnit.DAYS -> Calendar.DAY_OF_MONTH
                    RecurrenceUnit.WEEKS -> Calendar.WEEK_OF_YEAR
                    RecurrenceUnit.MONTHS -> Calendar.MONTH
                }
                cal.add(field, recurrence.interval)
            }
        }
        return fromCalendar(cal)
    }
}
