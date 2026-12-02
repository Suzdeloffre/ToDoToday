package com.example.todotoday.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Task
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    fun getAll(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    suspend fun getAllList(): List<Category>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): Category?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: Category)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<Category>)

    @Update
    suspend fun update(category: Category)

    @Delete
    suspend fun delete(category: Category)

    @Query("SELECT COUNT(*) FROM tasks WHERE categoryId = :categoryId")
    suspend fun countTasks(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Query("UPDATE tasks SET categoryId = :target WHERE categoryId = :old")
    suspend fun moveTasks(old: Long, target: Long)

    /** Moves every task (completed included) to [target], then deletes the category, atomically. */
    @Transaction
    suspend fun moveTasksAndDelete(category: Category, target: Long) {
        moveTasks(category.id, target)
        delete(category)
    }

    // ── Backup helpers (tasks table) ──
    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksForBackup(): List<Task>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasksForBackup(tasks: List<Task>)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()
}
