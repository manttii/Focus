package com.example.focus.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "batched_notifications")
data class BatchedNotification(
    @PrimaryKey(autoGenerate = true) var id: Int = 0,
    val packageName: String,
    val appName: String,
    val title: String?,
    val text: String?,
    val timestamp: Long
)

@Dao
interface NotificationDao {
    @Query("SELECT * FROM batched_notifications ORDER BY timestamp DESC")
    fun getAllNotificationsFlow(): Flow<List<BatchedNotification>>

    @Query("SELECT * FROM batched_notifications ORDER BY timestamp DESC")
    suspend fun getAllNotifications(): List<BatchedNotification>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notification: BatchedNotification)

    @Delete
    suspend fun delete(notification: BatchedNotification)

    @Query("DELETE FROM batched_notifications WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM batched_notifications")
    suspend fun deleteAll()
}

@Database(entities = [BatchedNotification::class], version = 1, exportSchema = false)
abstract class NotificationDatabase : RoomDatabase() {
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var INSTANCE: NotificationDatabase? = null

        fun getDatabase(context: Context): NotificationDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    NotificationDatabase::class.java,
                    "notification_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
