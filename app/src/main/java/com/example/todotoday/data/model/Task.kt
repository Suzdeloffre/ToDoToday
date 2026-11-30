package com.example.todotoday.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tâche (Room entity).
 * Dates stockées en format "yyyy-MM-dd" (String) pour simplicité et tri lexicographique.
 * createdAt stocké en epoch millis (Long).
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
        Index(value = ["sortIndex", "createdAt"])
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
    val sortIndex: Int = 0
) {
    fun getPriority(): Priority = Priority.fromName(priority)
}
