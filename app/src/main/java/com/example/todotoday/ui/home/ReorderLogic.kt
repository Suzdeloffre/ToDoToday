package com.example.todotoday.ui.home

import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Task

/** Result of a drop: the list to persist and the priority change to apply, if any. */
data class DropResult(
    val orderedTasks: List<Task>,
    val movedTask: Task,
    val newPriority: Priority?
)

/**
 * Pure (no Compose) logic of the drag-and-drop reordering of the active list.
 * Everything is looked up by task id, never by a captured index, so a list that
 * changes during a drag (task ticked, flow update) can never go out of bounds.
 */
object ReorderLogic {

    /** Display order: QUICK first, then by priority order, then by sortIndex. */
    fun sortActive(tasks: List<Task>): List<Task> =
        tasks.filter { !it.isCompleted }.sortedWith(
            compareBy<Task> {
                if (it.getPriority() == Priority.QUICK) -1 else it.getPriority().sortOrder
            }.thenBy { it.sortIndex }
        )

    /** Moves the task [id] to [toIndex] (clamped). Unknown id: list unchanged. */
    fun moveTo(list: List<Task>, id: Long, toIndex: Int): List<Task> {
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return list
        val to = toIndex.coerceIn(0, list.lastIndex)
        if (to == from) return list
        val result = list.toMutableList()
        result.add(to, result.removeAt(from))
        return result
    }

    /** Moves the task [id] onto the slot of the task [overId]. Unknown ids: unchanged. */
    fun moveOver(list: List<Task>, id: Long, overId: Long): List<Task> {
        val over = list.indexOfFirst { it.id == overId }
        if (over < 0) return list
        return moveTo(list, id, over)
    }

    /**
     * Merges a fresh list (flow update) into the order being dragged: tasks that
     * disappeared are dropped, the current order is kept, new tasks are appended
     * in their fresh order. Fresh data replaces stale task copies.
     */
    fun reconcile(current: List<Task>, fresh: List<Task>): List<Task> {
        val freshById = fresh.associateBy { it.id }
        val kept = current.mapNotNull { freshById[it.id] }
        val keptIds = kept.map { it.id }.toSet()
        return kept + fresh.filter { it.id !in keptIds }
    }

    /**
     * Priority the moved task takes at its drop position, or null if unchanged.
     * Keeps its priority when it still touches a task of the same priority;
     * otherwise it takes the group it entered (above when moved down, below when moved up).
     */
    fun targetPriority(current: List<Task>, id: Long, originalIndex: Int): Priority? {
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return null
        val own = current[index].getPriority()
        val prev = current.getOrNull(index - 1)?.getPriority()
        val next = current.getOrNull(index + 1)?.getPriority()
        if (prev == own || next == own) return null
        val target = if (index > originalIndex) prev ?: next else next ?: prev
        return target?.takeIf { it != own }
    }

    /**
     * Computes what to persist at drop time. Null when the task vanished
     * (treat as a cancel). The moved task carries its new priority in the
     * returned list so saving the order does not overwrite the priority change.
     */
    fun resolveDrop(original: List<Task>, current: List<Task>, id: Long): DropResult? {
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return null
        val originalIndex = original.indexOfFirst { it.id == id }.let { if (it < 0) index else it }
        val newPriority = targetPriority(current, id, originalIndex)
        val moved = current[index].let {
            if (newPriority == null) it else it.copy(
                priority = newPriority.name,
                basePriority = newPriority.name,
                isManualPriority = true
            )
        }
        val ordered = current.toMutableList().also { it[index] = moved }
        return DropResult(ordered, moved, newPriority)
    }
}
