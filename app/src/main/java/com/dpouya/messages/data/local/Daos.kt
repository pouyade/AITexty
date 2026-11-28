package com.dpouya.messages.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("""
        SELECT * FROM conversations
        WHERE NOT EXISTS (
            SELECT 1 FROM messages
            WHERE messages.conversationId = conversations.id
              AND LOWER(messages.spamLabel) = 'spam'
        )
        ORDER BY timestamp DESC
    """)
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    fun observeById(id: Long): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getById(id: Long): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE address = :address LIMIT 1")
    suspend fun getByAddress(address: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ConversationEntity): Long

    @Update
    suspend fun update(entity: ConversationEntity)

    @Query("UPDATE conversations SET unreadCount = 0 WHERE id = :id")
    suspend fun clearUnread(id: Long)

    @Query("""
        SELECT * FROM conversations
        WHERE (displayName LIKE '%' || :q || '%' OR address LIKE '%' || :q || '%' OR snippet LIKE '%' || :q || '%')
          AND NOT EXISTS (
              SELECT 1 FROM messages
              WHERE messages.conversationId = conversations.id
                AND LOWER(messages.spamLabel) = 'spam'
          )
        ORDER BY timestamp DESC
    """)
    fun search(q: String): Flow<List<ConversationEntity>>

    @Query("SELECT COUNT(*) FROM conversations")
    suspend fun count(): Int

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: Long)
}

data class SpamMessageItem(
    val id: Long,
    val conversationId: Long,
    val address: String,
    val displayName: String,
    val body: String,
    val timestamp: Long,
    val spamProbability: Double,
)

data class SpamConversationItem(
    val conversationId: Long,
    val address: String,
    val displayName: String,
    val latestBody: String,
    val latestTimestamp: Long,
    val spamCount: Int,
    val spamProbability: Double,
)

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun observeForConversation(conversationId: Long): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MessageEntity): Long

    @Query("UPDATE messages SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("SELECT * FROM messages WHERE isOutgoing = 0")
    suspend fun getIncomingMessages(): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    suspend fun getForConversation(conversationId: Long): List<MessageEntity>

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteForConversation(conversationId: Long)

    @Query("UPDATE messages SET spamLabel = :label, spamProbability = :probability WHERE id = :id AND spamUserOverride = 0")
    suspend fun updateSpamClassification(id: Long, label: String, probability: Double)

    @Query("""
        SELECT messages.id AS id,
               messages.conversationId AS conversationId,
               messages.address AS address,
               COALESCE(conversations.displayName, messages.address) AS displayName,
               messages.body AS body,
               messages.timestamp AS timestamp,
               messages.spamProbability AS spamProbability
        FROM messages
        LEFT JOIN conversations ON conversations.id = messages.conversationId
        WHERE LOWER(messages.spamLabel) = 'spam'
        ORDER BY messages.timestamp DESC
    """)
    fun observeSpamMessages(): Flow<List<SpamMessageItem>>

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(spamLabel) = 'spam'")
    fun observeSpamCount(): Flow<Int>

    /**
     * One row per conversation that still contains spam messages. The latest
     * spam message supplies the preview, timestamp and probability.
     */
    @Query("""
        SELECT messages.conversationId AS conversationId,
               messages.address AS address,
               COALESCE(NULLIF(conversations.displayName, ''), messages.address) AS displayName,
               messages.body AS latestBody,
               messages.timestamp AS latestTimestamp,
               messages.spamProbability AS spamProbability,
               (
                   SELECT COUNT(*) FROM messages AS spam_messages
                   WHERE spam_messages.conversationId = messages.conversationId
                     AND LOWER(spam_messages.spamLabel) = 'spam'
               ) AS spamCount
        FROM messages
        LEFT JOIN conversations ON conversations.id = messages.conversationId
        WHERE LOWER(messages.spamLabel) = 'spam'
          AND messages.id = (
              SELECT latest.id FROM messages AS latest
              WHERE latest.conversationId = messages.conversationId
                AND LOWER(latest.spamLabel) = 'spam'
              ORDER BY latest.timestamp DESC, latest.id DESC
              LIMIT 1
          )
        ORDER BY messages.timestamp DESC
    """)
    fun observeSpamConversations(): Flow<List<SpamConversationItem>>

    @Query("""
        UPDATE messages
        SET spamLabel = 'ham', spamProbability = 0.0, spamUserOverride = 1
        WHERE conversationId = :conversationId AND LOWER(spamLabel) = 'spam'
    """)
    suspend fun markConversationAsNotSpam(conversationId: Long)

    @Query("""
        UPDATE messages
        SET spamLabel = 'spam', spamProbability = :probability, spamUserOverride = 1
        WHERE conversationId = :conversationId AND isOutgoing = 0
    """)
    suspend fun markConversationAsSpam(conversationId: Long, probability: Double = 1.0)

    @Query("UPDATE messages SET spamLabel = 'spam', spamProbability = :probability, spamUserOverride = 1 WHERE id = :id")
    suspend fun markMessageAsSpam(id: Long, probability: Double)

    @Query("UPDATE messages SET spamLabel = 'ham', spamProbability = 0.0, spamUserOverride = 1 WHERE id = :id")
    suspend fun markMessageAsNotSpam(id: Long)
}
