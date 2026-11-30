package com.example.todotoday.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Task = one occurrence (Room entity). Same model as LifeQuest (LifeQuest/shared/recurrence/SPEC.md).
 * Dates stored as "yyyy-MM-dd" (String) for simplicity and lexicographic sorting.
 * createdAt / updatedAt stored as epoch millis (Long).
 *
 * Recurring tasks: every occurrence of the same series shares seriesUuid, recurrenceJson
 * (RecurrenceRule v1) and recurrenceSeed. Ticking an occurrence creates the next one
 * (spawnedFromUuid = uuid of the ticked one); un-ticking removes it.
 */
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["isCompleted", "completedDate", "startDate"]),
        Index(value = ["sortIndex", "createdAt"]),
        Index(value = ["uuid"], unique = true),
        Index(value = ["seriesUuid"]),
        Index(value = ["spawnedFromUuid"])
    ]
)
data class Task(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String? = null,
    val categoryId: Long,
    val priority: String = Priority.OTHER.name,
    val isManualPriority: Boolean = false,
    val startDate: String? = null,
    val deadline: String? = null,
    val recurrenceJson: String? = null,
    val subtasksJson: String? = null,
    val isCompleted: Boolean = false,
    val completedDate: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val sortIndex: Int = 0,
    /** Stable identifier of the occurrence (for LifeQuest import / future server) */
    val uuid: String = UUID.randomUUID().toString(),
    /** Same value for every occurrence of a recurring task */
    val seriesUuid: String? = null,
    /** First due date of the series: defines the phase of the recurrence */
    val recurrenceSeed: String? = null,
    /** uuid of the occurrence whose completion created this one */
    val spawnedFromUuid: String? = null,
    /** Priority chosen by the user: each new occurrence starts again from it */
    val basePriority: String = priority,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun getPriority(): Priority = Priority.fromName(priority)
}
