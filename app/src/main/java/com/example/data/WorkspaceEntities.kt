package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "operation_history")
data class HistoryRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val operationType: String,
    val title: String,
    val targetPath: String,
    val status: String, // SUCCESS, WARNING_FAIL, INFO
    val details: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkRecord(
    @PrimaryKey val path: String,
    val label: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM operation_history ORDER BY timestampMs DESC LIMIT 200")
    fun observeHistory(): Flow<List<HistoryRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: HistoryRecord)

    @Query("DELETE FROM operation_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM operation_history")
    suspend fun clearAll()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAtMs ASC")
    fun observeBookmarks(): Flow<List<BookmarkRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkRecord)

    @Query("DELETE FROM bookmarks WHERE path = :path")
    suspend fun delete(path: String)
}

@Database(
    entities = [HistoryRecord::class, BookmarkRecord::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "apksplit_dev.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class WorkspaceRepository(private val db: AppDatabase) {
    val historyFlow: Flow<List<HistoryRecord>> = db.historyDao().observeHistory()
    val bookmarksFlow: Flow<List<BookmarkRecord>> = db.bookmarkDao().observeBookmarks()

    suspend fun logOperation(
        operationType: String,
        title: String,
        targetPath: String,
        status: String,
        details: String
    ) {
        db.historyDao().insert(
            HistoryRecord(
                operationType = operationType,
                title = title,
                targetPath = targetPath,
                status = status,
                details = details
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) = db.historyDao().deleteById(id)
    suspend fun clearHistory() = db.historyDao().clearAll()

    suspend fun addBookmark(path: String, label: String) {
        db.bookmarkDao().upsert(BookmarkRecord(path = path, label = label))
    }

    suspend fun removeBookmark(path: String) {
        db.bookmarkDao().delete(path)
    }
}
