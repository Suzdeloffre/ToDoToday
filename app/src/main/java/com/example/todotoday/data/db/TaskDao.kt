package com.example.todotoday.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.todotoday.data.model.Task
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks ORDER BY sortIndex ASC, createdAt DESC")
    fun getAll(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE categoryId = :categoryId ORDER BY sortIndex ASC, createdAt DESC")
    fun getByCategory(categoryId: Long): Flow<List<Task>>

    @Query("""
        SELECT * FROM tasks 
        WHERE isCompleted = 0
          AND (startDate IS NULL OR startDate <= :today)
        ORDER BY sortIndex ASC, createdAt DESC
    """)
    fun getActive(today: String): Flow<List<Task>>

    @Query("""
        SELECT * FROM tasks 
        WHERE isCompleted = 0
          AND (startDate IS NULL OR startDate <= :today)
          AND categoryId = :categoryId
        ORDER BY sortIndex ASC, createdAt DESC
    """)
    fun getActiveByCategory(today: String, categoryId: Long): Flow<List<Task>>

    // For MATRIX & CALENDAR views: all active tasks (no startDate filter)
    @Query("""
        SELECT * FROM tasks 
        WHERE isCompleted = 0
        ORDER BY sortIndex ASC, createdAt DESC
    """)
    fun getAllActive(): Flow<List<Task>>

    @Query("""
        SELECT * FROM tasks 
        WHERE isCompleted = 0
          AND categoryId = :categoryId
        ORDER BY sortIndex ASC, createdAt DESC
    """)
    fun getAllActiveByCategory(categoryId: Long): Flow<List<Task>>

    /** Tasks ticked today (shown in the "Terminées" section; older ones stay hidden, kept for stats) */
    @Query("SELECT * FROM tasks WHERE isCompleted = 1 AND completedDate = :today ORDER BY updatedAt DESC")
    fun getCompletedToday(today: String): Flow<List<Task>>

    @Query("""
        SELECT * FROM tasks 
        WHERE isCompleted = 1 AND completedDate = :today AND categoryId = :categoryId
        ORDER BY updatedAt DESC
    """)
    fun getCompletedTodayByCategory(today: String, categoryId: Long): Flow<List<Task>>

    /** Every task still to do, whatever its dates (used by the escalation) */
    @Query("SELECT * FROM tasks WHERE isCompleted = 0")
    suspend fun getAllIncompleteList(): List<Task>

    @Query("SELECT * FROM tasks WHERE isCompleted = 1 ORDER BY completedDate DESC")
    fun getCompleted(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 1")
    suspend fun getCompletedList(): List<Task>

    @Query("""
        SELECT * FROM tasks 
        WHERE isCompleted = 0
          AND (startDate IS NULL OR startDate <= :today)
        ORDER BY sortIndex ASC, createdAt DESC
    """)
    suspend fun getActiveList(today: String): List<Task>

    @Query("SELECT * FROM tasks WHERE deadline IS NOT NULL AND isCompleted = 0")
    suspend fun getTasksWithDeadline(): List<Task>

    @Query("SELECT * FROM tasks WHERE deadline = :date AND isCompleted = 0")
    suspend fun getTasksDueOn(date: String): List<Task>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: Long): Task?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Delete
    suspend fun delete(task: Task)

    @Query("DELETE FROM tasks WHERE isCompleted = 1")
    suspend fun deleteAllCompleted()

    @Query("DELETE FROM tasks WHERE isCompleted = 1 AND completedDate < :beforeDate")
    suspend fun deleteCompletedBefore(beforeDate: String)

    @Query("SELECT * FROM tasks WHERE isCompleted = 1 AND completedDate >= :startDate AND completedDate <= :endDate")
    suspend fun getCompletedInRange(startDate: String, endDate: String): List<Task>

    @Query("SELECT * FROM tasks WHERE isCompleted = 1 AND completedDate >= :startDate AND completedDate <= :endDate")
    fun getCompletedInRangeFlow(startDate: String, endDate: String): Flow<List<Task>>

    /** Occurrence created when [uuid] was ticked (null if none) */
    @Query("SELECT * FROM tasks WHERE spawnedFromUuid = :uuid LIMIT 1")
    suspend fun getSpawnedFrom(uuid: String): Task?

    /** Removes the occurrences still to do of a series (done ones stay as history) */
    @Query("DELETE FROM tasks WHERE seriesUuid = :seriesUuid AND isCompleted = 0")
    suspend fun deletePendingInSeries(seriesUuid: String)

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun getCount(): Int
}
