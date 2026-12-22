package com.example.data.local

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

@Entity(tableName = "e2e_messages")
data class E2EMessageEntity(
    @PrimaryKey val id: String,
    val peerUid: String,
    val peerName: String,
    val isOutgoing: Boolean,
    val messageType: String, // TEXT, VOICE
    val content: String, // Decrypted on-device only, never stored plaintext on server
    val voiceDurationSec: Int = 0,
    val timestampMillis: Long,
    val readReceipt: Boolean = false
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey val id: String,
    val peerUid: String,
    val peerName: String,
    val isVideo: Boolean,
    val isOutgoing: Boolean,
    val durationSeconds: Int,
    val status: String, // CONNECTED, MISSED, ENDED
    val timestampMillis: Long
)

@Entity(tableName = "blocked_uids")
data class BlockedUidEntity(
    @PrimaryKey val uid: String,
    val name: String,
    val blockedAtMillis: Long
)

@Entity(tableName = "favorite_products")
data class FavoriteProductEntity(
    @PrimaryKey val productId: String,
    val productCode: String,
    val title: String,
    val savedAtMillis: Long
)

@Dao
interface FleearnLocalDao {
    @Query("SELECT * FROM e2e_messages WHERE peerUid = :peerUid ORDER BY timestampMillis ASC")
    fun observeMessagesForPeer(peerUid: String): Flow<List<E2EMessageEntity>>

    @Query("""
        SELECT * FROM e2e_messages
        WHERE id IN (
            SELECT id FROM e2e_messages AS m2
            WHERE m2.peerUid = e2e_messages.peerUid
            ORDER BY m2.timestampMillis DESC LIMIT 1
        )
        ORDER BY timestampMillis DESC
    """)
    fun observeRecentThreads(): Flow<List<E2EMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: E2EMessageEntity)

    @Query("SELECT * FROM call_logs ORDER BY timestampMillis DESC")
    fun observeCallLogs(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(log: CallLogEntity)

    @Query("SELECT * FROM blocked_uids ORDER BY blockedAtMillis DESC")
    fun observeBlockedUids(): Flow<List<BlockedUidEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockUid(entry: BlockedUidEntity)

    @Query("DELETE FROM blocked_uids WHERE uid = :uid")
    suspend fun unblockUid(uid: String)

    @Query("SELECT * FROM favorite_products ORDER BY savedAtMillis DESC")
    fun observeFavorites(): Flow<List<FavoriteProductEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(item: FavoriteProductEntity)

    @Query("DELETE FROM favorite_products WHERE productId = :productId")
    suspend fun removeFavorite(productId: String)

    @Query("DELETE FROM e2e_messages WHERE peerUid = :peerUid")
    suspend fun deleteMessagesForPeer(peerUid: String)

    @Query("DELETE FROM e2e_messages")
    suspend fun clearAllMessages()
}

@Database(
    entities = [
        E2EMessageEntity::class,
        CallLogEntity::class,
        BlockedUidEntity::class,
        FavoriteProductEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FleearnDatabase : RoomDatabase() {
    abstract fun localDao(): FleearnLocalDao

    companion object {
        @Volatile
        private var INSTANCE: FleearnDatabase? = null

        fun getInstance(context: Context): FleearnDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FleearnDatabase::class.java,
                    "fleearn_local_e2e.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
