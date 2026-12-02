package com.example.todotoday.ui.home

import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A-10: drag-and-drop logic (order, priority only on drop). */
class ReorderLogicTest {

    private fun t(id: Long, p: Priority, idx: Int = id.toInt()) =
        Task(id = id, title = "t$id", categoryId = 1, priority = p.name, sortIndex = idx)

    private fun ids(l: List<Task>) = l.map { it.id }

    private val base = listOf(
        t(1, Priority.QUICK), t(2, Priority.IMPORTANT_URGENT), t(3, Priority.IMPORTANT_URGENT),
        t(4, Priority.OTHER), t(5, Priority.OTHER)
    )

    @Test fun sortActive_quickFirst() {
        val sorted = ReorderLogic.sortActive(listOf(t(1, Priority.OTHER), t(2, Priority.QUICK), t(3, Priority.URGENT)))
        assertEquals(listOf(2L, 3L, 1L), ids(sorted))
    }

    @Test fun moveDown_andUp() {
        assertEquals(listOf(1L, 3L, 2L, 4L, 5L), ids(ReorderLogic.moveOver(base, 2, 3)))
        assertEquals(listOf(1L, 3L, 2L, 4L, 5L), ids(ReorderLogic.moveOver(base, 3, 2)))
    }

    @Test fun sameGroup_noPriorityChange() {
        val moved = ReorderLogic.moveOver(base, 2, 3)
        assertNull(ReorderLogic.resolveDrop(base, moved, 2)!!.newPriority)
    }

    @Test fun crossingBoundaryDown_takesGroupAbove() {
        val moved = ReorderLogic.moveOver(base, 3, 4) // 1,2,4,3,5 : 3 lands between OTHERs
        val drop = ReorderLogic.resolveDrop(base, moved, 3)!!
        assertEquals(Priority.OTHER, drop.newPriority)
        assertEquals(Priority.OTHER.name, drop.movedTask.priority)
        assertEquals(Priority.OTHER.name, drop.orderedTasks.first { it.id == 3L }.priority)
        assertTrue(drop.movedTask.isManualPriority)
    }

    @Test fun crossingBoundaryUp_takesGroupBelow() {
        val moved = ReorderLogic.moveOver(base, 4, 3) // 1,2,4,3,5 : 4 lands in the IU group
        assertEquals(Priority.IMPORTANT_URGENT, ReorderLogic.resolveDrop(base, moved, 4)!!.newPriority)
    }

    @Test fun outOfRange_isSafe() {
        assertEquals(listOf(5L, 1L, 2L, 3L, 4L), ids(ReorderLogic.moveTo(base, 5, -10)))
        assertEquals(listOf(2L, 3L, 4L, 5L, 1L), ids(ReorderLogic.moveTo(base, 1, 99)))
        assertSame(base, ReorderLogic.moveTo(base, 42, 1))
        assertSame(base, ReorderLogic.moveOver(base, 1, 42))
        assertSame(emptyList<Task>(), ReorderLogic.moveTo(emptyList(), 1, 0))
        assertNull(ReorderLogic.resolveDrop(base, base, 42))
    }

    // Regression: IndexOutOfBounds during drag (A-10)
    @Test fun listShrinksDuringDrag_noCrash() {
        var local = ReorderLogic.moveOver(base, 4, 3)
        // tasks 3, 5 ticked while dragging: fresh list is shorter than the captured index
        val fresh = base.filter { it.id != 3L && it.id != 5L }
        local = ReorderLogic.reconcile(local, fresh)
        assertEquals(listOf(1L, 2L, 4L), ids(local))
        local = ReorderLogic.moveOver(local, 4, 1)
        assertEquals(listOf(4L, 1L, 2L), ids(local))
        // dragged task itself ticked: drop is a cancel, not a crash
        assertNull(ReorderLogic.resolveDrop(base, fresh.filter { it.id != 4L }, 4))
        assertEquals(listOf(1L, 2L), ids(ReorderLogic.reconcile(fresh, fresh.filter { it.id != 4L })))
    }

    @Test fun reconcile_appendsNewTasks() {
        val fresh = base + t(6, Priority.OTHER)
        assertEquals(listOf(2L, 1L, 3L, 4L, 5L, 6L), ids(ReorderLogic.reconcile(listOf(base[1], base[0], base[2], base[3], base[4]), fresh)))
    }
}
