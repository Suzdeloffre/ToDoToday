package com.example.todotoday.data.model

import com.example.todotoday.data.repository.TaskRepository
import org.junit.Assert.assertEquals
import org.junit.Test

/** Priority ordering and escalation (A-05, A-06, A-07). */
class PriorityTest {
    @Test fun listOrder_isImportantUrgentUrgentImportantOtherQuick() { // A-15
        val sorted = Priority.entries.sortedBy { it.sortOrder }
        assertEquals(
            listOf(Priority.IMPORTANT_URGENT, Priority.URGENT, Priority.IMPORTANT, Priority.OTHER, Priority.QUICK),
            sorted
        )
    }

    @Test fun fromName_unknownFallsBackToOther() {
        assertEquals(Priority.URGENT, Priority.fromName("URGENT"))
        assertEquals(Priority.OTHER, Priority.fromName("???"))
    }

    @Test fun noDeadline_neverEscalates() { // A-07
        for (p in Priority.entries) assertEquals(p, TaskRepository.effectivePriority(p, null, 3))
    }

    @Test fun thresholdIsInclusive_andConfigurable() { // A-06
        assertEquals(Priority.URGENT, TaskRepository.effectivePriority(Priority.OTHER, 5, 5))
        assertEquals(Priority.OTHER, TaskRepository.effectivePriority(Priority.OTHER, 5, 4))
    }
}
