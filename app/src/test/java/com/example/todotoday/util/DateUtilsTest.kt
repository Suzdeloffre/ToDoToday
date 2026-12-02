package com.example.todotoday.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Pure date helpers (A-11, A-12). */
class DateUtilsTest {
    private val today = LocalDate.now()

    @Test fun daysUntil_countsCalendarDays() { // A-06
        assertEquals(0, DateUtils.daysUntil(today.toString()))
        assertEquals(3, DateUtils.daysUntil(today.plusDays(3).toString()))
        assertEquals(-2, DateUtils.daysUntil(today.minusDays(2).toString()))
    }

    @Test fun daysUntil_nullOrInvalidIsNull() { // A-07
        assertNull(DateUtils.daysUntil(null))
        assertNull(DateUtils.daysUntil("pas une date"))
    }

    @Test fun daysBetween_isSigned() {
        assertEquals(5, DateUtils.daysBetween("2026-03-01", "2026-03-06"))
        assertEquals(-1, DateUtils.daysBetween("2026-03-01", "2026-02-28"))
        assertEquals(1, DateUtils.daysBetween("2026-03-28", "2026-03-29")) // DST change in Europe
    }

    @Test fun addDays_crossesMonthAndYear() {
        assertEquals("2027-01-01", DateUtils.addDays("2026-12-31", 1))
        assertEquals("2026-02-28", DateUtils.addDays("2026-03-01", -1))
        assertEquals("pas", DateUtils.addDays("pas", 2))
    }
}
