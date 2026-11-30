package com.example.todotoday.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [Task::class, Category::class],
    // v3: series fields (uuid, seriesUuid, recurrenceSeed, spawnedFromUuid, basePriority, updatedAt)
    // and RecurrenceRule v1 in recurrenceJson.
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "todotoday_database"
                )
                    // Only the old versions (1, 2) are wiped: fresh start chosen for v3.
                    // From v3 on, every schema change needs a real Migration, or the app
                    // refuses to start instead of silently erasing the tasks.
                    .fallbackToDestructiveMigrationFrom(true, 1, 2)
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    /**
     * Pre-populate les 7 catégories par défaut au premier lancement.
     */
    private class DatabaseCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                CoroutineScope(Dispatchers.IO).launch {
                    database.categoryDao().insertAll(Category.defaults())
                }
            }
        }
    }
}
