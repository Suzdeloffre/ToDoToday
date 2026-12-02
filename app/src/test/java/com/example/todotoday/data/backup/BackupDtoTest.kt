package com.example.todotoday.data.backup

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pure serialization of the backup file (A-25). */
class BackupDtoTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun file() = BackupManager.BackupFile(
        formatVersion = BackupManager.FORMAT_VERSION,
        exportedAt = 123L,
        categories = listOf(BackupManager.CategoryDto(1, "Études", "#B5DFFF", 0)),
        tasks = listOf(
            BackupManager.TaskDto(
                id = 1, title = "t", categoryId = 1, priority = "URGENT", createdAt = 1,
                uuid = "u1", basePriority = "OTHER", updatedAt = 2, deadline = null,
                isCompleted = true, completedDate = "2026-12-01"
            )
        )
    )

    @Test fun serializationRoundTrip() { // A-25
        val f = file()
        val back = json.decodeFromString(BackupManager.BackupFile.serializer(),
            json.encodeToString(BackupManager.BackupFile.serializer(), f))
        assertEquals(f, back)
    }

    @Test fun optionalDeadlineAndShoppingMayBeAbsent() { // A-12, A-25
        val text = """{"formatVersion":1,"exportedAt":1,"categories":[{"id":1,"name":"a","colorHex":"#FFF","sortOrder":0}],
            "tasks":[{"id":1,"title":"t","categoryId":1,"priority":"OTHER","createdAt":1,"uuid":"u","basePriority":"OTHER","updatedAt":1}]}"""
        val f = json.decodeFromString(BackupManager.BackupFile.serializer(), text)
        assertNull(f.tasks[0].deadline)
        assertNull(f.shopping)
    }
}
