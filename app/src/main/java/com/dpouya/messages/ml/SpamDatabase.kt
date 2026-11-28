package com.dpouya.messages.ml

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

@Entity(tableName = "sms_messages")
data class SmsMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val address: String?,
    val body: String,
    val receivedAt: Long,
    val predictedLabel: String,       // "ham" or "spam"
    val spamProbability: Double,
    val userLabel: String? = null,    // user correction: "ham" or "spam"
    val isRead: Boolean = false
) {
    // A user's correction takes precedence over the model prediction.
    fun effectiveLabel(): String = userLabel ?: predictedLabel
}

@Dao
interface SmsMessageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: SmsMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<SmsMessageEntity>)

    @Query("SELECT * FROM sms_messages ORDER BY receivedAt DESC")
    fun observeAll(): Flow<List<SmsMessageEntity>>

    @Query("""
        SELECT * FROM sms_messages
        WHERE COALESCE(userLabel, predictedLabel) = :label
        ORDER BY receivedAt DESC
    """)
    fun observeByLabel(label: String): Flow<List<SmsMessageEntity>>

    @Query("""
        UPDATE sms_messages
        SET userLabel = :correctLabel
        WHERE id = :messageId
    """)
    suspend fun correctLabel(messageId: Long, correctLabel: String)

    @Query("UPDATE sms_messages SET isRead = 1 WHERE id = :messageId")
    suspend fun markRead(messageId: Long)

    @Query("SELECT COUNT(*) FROM sms_messages WHERE COALESCE(userLabel, predictedLabel) = 'spam'")
    fun observeSpamCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sms_messages")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM sms_messages WHERE userLabel IS NOT NULL ORDER BY receivedAt DESC")
    suspend fun getUserCorrections(): List<SmsMessageEntity>

    @Query("DELETE FROM sms_messages WHERE id = :messageId")
    suspend fun delete(messageId: Long)

    @Query("DELETE FROM sms_messages")
    suspend fun deleteAll()
}

@Database(
    entities = [SmsMessageEntity::class],
    version = 1,
    exportSchema = true
)
abstract class SpamDatabase : RoomDatabase() {
    abstract fun smsMessageDao(): SmsMessageDao

    companion object {
        @Volatile private var INSTANCE: SpamDatabase? = null

        fun getInstance(context: Context): SpamDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpamDatabase::class.java,
                    "sms_spam.db"
                ).build().also { INSTANCE = it }
            }
    }
}
