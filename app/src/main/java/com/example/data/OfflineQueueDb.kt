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

@Entity(tableName = "offline_pos_queue")
data class OfflinePosQueueEntity(
    @PrimaryKey val idempotencyKey: String,
    val businessId: String,
    val operationType: String, // "ORDER" or "PAYMENT"
    val summary: String,
    val payloadJson: String,
    val syncStatus: String, // "PENDING", "SYNCED", "CONFLICT"
    val errorMessage: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface OfflineQueueDao {
    @Query("SELECT * FROM offline_pos_queue WHERE businessId = :businessId ORDER BY createdAtMillis DESC")
    fun observeForBusiness(businessId: String): Flow<List<OfflinePosQueueEntity>>

    @Query("SELECT * FROM offline_pos_queue WHERE businessId = :businessId AND syncStatus = 'PENDING' ORDER BY createdAtMillis ASC")
    suspend fun getPendingForBusiness(businessId: String): List<OfflinePosQueueEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(item: OfflinePosQueueEntity)

    @Query("UPDATE offline_pos_queue SET syncStatus = :status, errorMessage = :error WHERE idempotencyKey = :key")
    suspend fun updateStatus(key: String, status: String, error: String = "")

    @Query("DELETE FROM offline_pos_queue WHERE syncStatus = 'SYNCED' AND businessId = :businessId")
    suspend fun clearSynced(businessId: String)
}

@Database(entities = [OfflinePosQueueEntity::class], version = 1, exportSchema = false)
abstract class InnkeeperLocalDatabase : RoomDatabase() {
    abstract fun offlineQueueDao(): OfflineQueueDao

    companion object {
        @Volatile
        private var INSTANCE: InnkeeperLocalDatabase? = null

        fun getInstance(context: Context): InnkeeperLocalDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    InnkeeperLocalDatabase::class.java,
                    "innkeeper_offline_queue.db"
                ).build().also { INSTANCE = it }
            }
    }
}
