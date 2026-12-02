package com.example.todotoday.data.backup

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.room.withTransaction
import com.example.todotoday.data.model.ShoppingItem
import com.example.todotoday.viewmodel.SHOPPING_ITEMS_KEY
import com.example.todotoday.viewmodel.shoppingDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import com.example.todotoday.data.db.AppDatabase
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Task
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** JSON backup of categories + tasks. DTOs are separate from the Room entities. */
object BackupManager {

    const val FORMAT_VERSION = 1

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    data class CategoryDto(val id: Long, val name: String, val colorHex: String, val sortOrder: Int)

    @Serializable
    data class TaskDto(
        val id: Long,
        val title: String,
        val description: String? = null,
        val categoryId: Long,
        val priority: String,
        val isManualPriority: Boolean = false,
        val startDate: String? = null,
        val deadline: String? = null,
        val recurrenceJson: String? = null,
        val subtasksJson: String? = null,
        val isCompleted: Boolean = false,
        val completedDate: String? = null,
        val createdAt: Long,
        val sortIndex: Int = 0,
        val uuid: String,
        val seriesUuid: String? = null,
        val recurrenceSeed: String? = null,
        val spawnedFromUuid: String? = null,
        val basePriority: String,
        val updatedAt: Long
    )

    @Serializable
    data class BackupFile(
        val formatVersion: Int,
        val exportedAt: Long,
        val categories: List<CategoryDto>,
        val tasks: List<TaskDto>,
        /** Optional: absent in older backups */
        val shopping: List<ShoppingItem>? = null
    )

    data class ImportResult(val categories: Int, val tasks: Int)

    suspend fun export(context: Context, db: AppDatabase): String {
        val (cats, tasks) = db.withTransaction {
            db.categoryDao().getAllList() to db.categoryDao().getAllTasksForBackup()
        }
        val shopping = runCatching {
            context.shoppingDataStore.data.first()[SHOPPING_ITEMS_KEY]?.let {
                json.decodeFromString(ListSerializer(ShoppingItem.serializer()), it)
            }
        }.getOrNull()
        val file = BackupFile(
            formatVersion = FORMAT_VERSION,
            exportedAt = System.currentTimeMillis(),
            categories = cats.map { CategoryDto(it.id, it.name, it.colorHex, it.sortOrder) },
            tasks = tasks.map {
                TaskDto(
                    it.id, it.title, it.description, it.categoryId, it.priority,
                    it.isManualPriority, it.startDate, it.deadline, it.recurrenceJson,
                    it.subtasksJson, it.isCompleted, it.completedDate, it.createdAt,
                    it.sortIndex, it.uuid, it.seriesUuid, it.recurrenceSeed,
                    it.spawnedFromUuid, it.basePriority, it.updatedAt
                )
            },
            shopping = shopping
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    /** Parses and validates first, then replaces ALL data in one transaction. */
    suspend fun import(context: Context, db: AppDatabase, text: String): ImportResult {
        val file = json.decodeFromString(BackupFile.serializer(), text)
        require(file.formatVersion <= FORMAT_VERSION) { "Version de sauvegarde non supportée" }
        require(file.categories.isNotEmpty()) { "Sauvegarde sans catégorie" }
        val ids = file.categories.map { it.id }.toSet()
        require(file.tasks.all { it.categoryId in ids }) { "Sauvegarde incohérente" }

        val cats = file.categories.map { Category(it.id, it.name, it.colorHex, it.sortOrder) }
        val tasks = file.tasks.map {
            Task(
                id = it.id, title = it.title, description = it.description,
                categoryId = it.categoryId, priority = it.priority,
                isManualPriority = it.isManualPriority, startDate = it.startDate,
                deadline = it.deadline, recurrenceJson = it.recurrenceJson,
                subtasksJson = it.subtasksJson, isCompleted = it.isCompleted,
                completedDate = it.completedDate, createdAt = it.createdAt,
                sortIndex = it.sortIndex, uuid = it.uuid, seriesUuid = it.seriesUuid,
                recurrenceSeed = it.recurrenceSeed, spawnedFromUuid = it.spawnedFromUuid,
                basePriority = it.basePriority, updatedAt = it.updatedAt
            )
        }
        db.withTransaction {
            // Deleting categories cascades to every task
            db.categoryDao().deleteAllCategories()
            db.categoryDao().insertAll(cats)
            db.categoryDao().insertTasksForBackup(tasks)
        }
        // Absent in older backups: keep the current shopping list then
        file.shopping?.let { items ->
            context.shoppingDataStore.edit {
                it[SHOPPING_ITEMS_KEY] = json.encodeToString(ListSerializer(ShoppingItem.serializer()), items)
            }
        }
        return ImportResult(cats.size, tasks.size)
    }
}
