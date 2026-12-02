package com.example.todotoday.functional

import com.example.todotoday.data.backup.BackupManager
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.recurrence.RecurrenceRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BackupRoundTripTest : DbTestBase() {

    @Test fun exportThenImport_preservesCountsAndData() = runBlocking { // A-25
        add(task("a", priority = Priority.URGENT, deadline = d(2)))
        add(task("b"))
        val done = add(task("c", recurrenceJson = RecurrenceRule.daily().toJson(), deadline = d(0)))
        repo.toggleTaskComplete(done) // completed + spawned occurrence
        val before = db.categoryDao().getAllTasksForBackup().sortedBy { it.id }
        val text = BackupManager.export(context, db)

        // wipe, then restore
        db.categoryDao().deleteAllCategories()
        assertEquals(0, db.categoryDao().getAllTasksForBackup().size)
        val res = BackupManager.import(context, db, text)

        assertEquals(7, res.categories)
        assertEquals(before.size, res.tasks)
        assertEquals(before, db.categoryDao().getAllTasksForBackup().sortedBy { it.id })
        assertTrue(db.categoryDao().getAllTasksForBackup().any { it.isCompleted })
    }

    @Test fun import_invalidFileLeavesDataUntouched() = runBlocking { // A-25
        add(task("x"))
        val bad = """{"formatVersion":1,"exportedAt":1,"categories":[],"tasks":[]}"""
        try { BackupManager.import(context, db, bad); fail("expected failure") } catch (_: IllegalArgumentException) {}
        val newer = """{"formatVersion":99,"exportedAt":1,"categories":[{"id":1,"name":"a","colorHex":"#FFF","sortOrder":0}],"tasks":[]}"""
        try { BackupManager.import(context, db, newer); fail("expected failure") } catch (_: IllegalArgumentException) {}
        assertEquals(1, db.categoryDao().getAllTasksForBackup().size)
        assertEquals(7, db.categoryDao().count())
    }
}
