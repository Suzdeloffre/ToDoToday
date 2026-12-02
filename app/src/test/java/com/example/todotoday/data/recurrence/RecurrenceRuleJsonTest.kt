package com.example.todotoday.data.recurrence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** JSON round-trip of the rule stored in tasks (A-24). */
class RecurrenceRuleJsonTest {
    @Test fun roundTrip_preservesEveryField() { // A-24
        val rules = listOf(
            RecurrenceRule.daily(3, RecurrenceRule.Anchor.COMPLETION),
            RecurrenceRule.weekly(listOf(1, 3, 5), 2),
            RecurrenceRule.monthlyOnDay(-1),
            RecurrenceRule.monthlyNthWeekday(2, 2),
            RecurrenceRule.yearly(),
            RecurrenceRule.daily().copy(until = "2027-01-31")
        )
        for (r in rules) assertEquals(r, RecurrenceRule.fromJson(r.toJson()))
    }

    @Test fun missingOrBrokenJson_isNull() { // A-24
        assertNull(RecurrenceRule.fromJson(null))
        assertNull(RecurrenceRule.fromJson("{pas du json"))
        assertNull(RecurrenceRule.fromJson(""))
    }

    @Test fun unknownFieldsAreIgnored() {
        val r = RecurrenceRule.fromJson("""{"v":1,"freq":"DAILY","interval":2,"futur":true}""")
        assertEquals(RecurrenceRule.daily(2), r)
    }
}
