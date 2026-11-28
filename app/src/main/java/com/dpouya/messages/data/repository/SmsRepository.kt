package com.dpouya.messages.data.repository

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.dpouya.messages.data.local.ConversationEntity
import com.dpouya.messages.data.local.MessageEntity
import com.dpouya.messages.data.local.MessagesDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.dpouya.messages.ml.SpamClassifier
class SmsRepository(
    private val context: Context,
    private val db: MessagesDatabase,
    private val spamClassifier: SpamClassifier,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val conversations = db.conversationDao()
    private val messages = db.messageDao()

    fun observeConversations(): Flow<List<ConversationEntity>> = conversations.observeAll()
    fun searchConversations(q: String): Flow<List<ConversationEntity>> =
        if (q.isBlank()) conversations.observeAll() else conversations.search(q)
    fun observeConversation(id: Long) = conversations.observeById(id)
    fun observeMessages(conversationId: Long) = messages.observeForConversation(conversationId)
    fun observeSpamMessages() = messages.observeSpamMessages()
    fun observeSpamConversations() = messages.observeSpamConversations()
    fun observeSpamCount() = messages.observeSpamCount()

    suspend fun markConversationNotSpam(conversationId: Long) {
        messages.markConversationAsNotSpam(conversationId)
    }

    suspend fun markConversationSpam(conversationId: Long) {
        messages.markConversationAsSpam(conversationId)
    }

    suspend fun markMessageSpam(messageId: Long, probability: Double) {
        messages.markMessageAsSpam(messageId, probability)
    }

    suspend fun markMessageNotSpam(messageId: Long) {
        messages.markMessageAsNotSpam(messageId)
    }

    suspend fun deleteMessage(message: MessageEntity) = withContext(Dispatchers.IO) {
        deleteFromProvider(message.address, message.body)
        messages.deleteById(message.id)
    }

    suspend fun deleteConversation(conversationId: Long) = withContext(Dispatchers.IO) {
        val conversation = conversations.getById(conversationId) ?: return@withContext
        deleteFromProvider(conversation.address, null)
        messages.deleteForConversation(conversationId)
        conversations.deleteById(conversationId)
    }

    /**
     * Best-effort removal from the system SMS provider so the next sync does
     * not bring the deleted rows back. When this app is not the default SMS
     * app the provider rejects the delete and the local copy is still removed.
     */
    private fun deleteFromProvider(address: String, body: String?) {
        runCatching {
            val resolver = context.contentResolver
            val targetAddress = normalize(address)
            val ids = mutableListOf<Long>()
            resolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY),
                null,
                null,
                null,
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val addressIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                while (cursor.moveToNext()) {
                    val rawAddress = cursor.getString(addressIndex) ?: continue
                    if (normalize(rawAddress) != targetAddress) continue
                    if (body != null && cursor.getString(bodyIndex) != body) continue
                    ids += cursor.getLong(idIndex)
                    if (body != null) break
                }
            }
            ids.forEach { id ->
                resolver.delete(
                    android.content.ContentUris.withAppendedId(Telephony.Sms.CONTENT_URI, id),
                    null,
                    null,
                )
            }
        }
    }

    suspend fun syncFromProvider() = withContext(Dispatchers.IO) {
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
            ),
            null,
            null,
            "${Telephony.Sms.DATE} DESC",
        ) ?: return@withContext

        val contactRepo = ContactRepository(context)
        val latestByAddress = linkedMapOf<String, SmsPreview>()
        cursor.use {
            while (it.moveToNext()) {
                val address = it.getString(0) ?: continue
                val key = normalize(address)
                if (key in latestByAddress) continue
                latestByAddress[key] = SmsPreview(
                    body = it.getString(1) ?: "",
                    date = it.getLong(2),
                    type = it.getInt(3),
                    read = it.getInt(4) == 1,
                    rawAddress = address,
                )
            }
        }

        for ((key, preview) in latestByAddress) {
            val name = contactRepo.resolveDisplayName(preview.rawAddress)
            val conv = conversations.getByAddress(key)
            if (conv == null) {
                val id = conversations.insert(
                    ConversationEntity(
                        address = key,
                        displayName = name,
                        snippet = preview.body,
                        timestamp = preview.date,
                        unreadCount = if (!preview.read && preview.type == Telephony.Sms.MESSAGE_TYPE_INBOX) 1 else 0,
                    ),
                )
                importThread(key, id)
            } else if (preview.date > conv.timestamp) {
                conversations.update(
                    conv.copy(
                        displayName = name,
                        snippet = preview.body,
                        timestamp = preview.date,
                    ),
                )
                importThread(key, conv.id)
            }
        }

        // Re-evaluate messages already stored locally so older inbox messages
        // also appear in the spam list after the classifier feature is enabled.
        // Messages the user explicitly marked as "Not spam" keep that decision.
        messages.getIncomingMessages()
            .filterNot { it.spamUserOverride }
            .forEach { message ->
                val prediction = spamClassifier.predict(message.body)
                messages.updateSpamClassification(
                    id = message.id,
                    label = prediction.label,
                    probability = prediction.spamProbability,
                )
            }
    }

    private suspend fun importThread(addressKey: String, conversationId: Long) {
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
            ),
            null,
            null,
            "${Telephony.Sms.DATE} ASC",
        ) ?: return
        cursor.use {
            while (it.moveToNext()) {
                val address = it.getString(0) ?: continue
                if (normalize(address) != addressKey) continue
                val body = it.getString(1) ?: ""
                val date = it.getLong(2)
                val type = it.getInt(3)
                val isIncoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX
                val prediction = if (isIncoming) spamClassifier.predict(body) else null
                messages.insert(
                    MessageEntity(
                        conversationId = conversationId,
                        address = addressKey,
                        body = body,
                        timestamp = date,
                        isOutgoing = !isIncoming,
                        status = MessageEntity.Status.DELIVERED,
                        spamLabel = prediction?.label ?: "ham",
                        spamProbability = prediction?.spamProbability ?: 0.0,
                    ),
                )
            }
        }
    }

    private data class SmsPreview(
        val body: String,
        val date: Long,
        val type: Int,
        val read: Boolean,
        val rawAddress: String,
    )

    suspend fun getOrCreateConversation(address: String, displayName: String? = null): ConversationEntity {
        val key = normalize(address)
        conversations.getByAddress(key)?.let { return it }
        val name = displayName ?: ContactRepository(context).resolveDisplayName(address)
        val id = conversations.insert(
            ConversationEntity(address = key, displayName = name, timestamp = System.currentTimeMillis()),
        )
        return conversations.getById(id)!!
    }

    suspend fun markRead(conversationId: Long) {
        conversations.clearUnread(conversationId)
    }

    suspend fun sendMessage(conversationId: Long, body: String): Result<Unit> = withContext(Dispatchers.IO) {
        val conv = conversations.getById(conversationId) ?: return@withContext Result.failure(IllegalArgumentException("Missing conversation"))
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty"))

        val msgId = messages.insert(
            MessageEntity(
                conversationId = conversationId,
                address = conv.address,
                body = trimmed,
                timestamp = System.currentTimeMillis(),
                isOutgoing = true,
                status = MessageEntity.Status.SENT,
            ),
        )
        conversations.update(
            conv.copy(snippet = trimmed, timestamp = System.currentTimeMillis()),
        )

        try {
            val sms = context.getSystemService(SmsManager::class.java)
            val sentAction = "com.dpouya.messages.SMS_SENT_$msgId"
            val sentPi = PendingIntent.getBroadcast(
                context,
                msgId.toInt(),
                Intent(sentAction),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    scope.launch {
                        val status = if (resultCode == android.app.Activity.RESULT_OK) {
                            MessageEntity.Status.DELIVERED
                        } else {
                            MessageEntity.Status.FAILED
                        }
                        messages.updateStatus(msgId, status)
                    }
                    try {
                        context.unregisterReceiver(this)
                    } catch (_: Exception) {
                    }
                }
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(sentAction),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            val parts = sms.divideMessage(trimmed)
            if (parts.size == 1) {
                sms.sendTextMessage(conv.address, null, trimmed, sentPi, null)
            } else {
                val sentIntents = ArrayList<PendingIntent>(parts.size)
                repeat(parts.size) { sentIntents.add(sentPi) }
                sms.sendMultipartTextMessage(conv.address, null, parts, sentIntents, null)
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            messages.updateStatus(msgId, MessageEntity.Status.FAILED)
            Result.failure(t)
        }
    }

    fun onIncomingSms(
        address: String,
        body: String,
        timestamp: Long
    ) {
        scope.launch {
            val prediction = spamClassifier.predict(body)

            val key = normalize(address)
            val name = ContactRepository(context).resolveDisplayName(address)

            var conv = conversations.getByAddress(key)

            if (conv == null) {
                val id = conversations.insert(
                    ConversationEntity(
                        address = key,
                        displayName = name,
                        snippet = body,
                        timestamp = timestamp,
                        unreadCount = 1,
                    ),
                )
                conv = conversations.getById(id)
            } else {
                conversations.update(
                    conv.copy(
                        snippet = body,
                        timestamp = timestamp,
                        unreadCount = conv.unreadCount + 1,
                        displayName = name,
                    ),
                )
                conv = conversations.getByAddress(key)
            }

            val conversation = conv ?: return@launch

            messages.insert(
                MessageEntity(
                    conversationId = conversation.id,
                    address = key,
                    body = body,
                    timestamp = timestamp,
                    isOutgoing = false,
                    status = MessageEntity.Status.DELIVERED,

                    spamLabel = prediction.label,
                    spamProbability = prediction.spamProbability,
                ),
            )
        }
    }
    private fun normalize(address: String): String =
        address.filter { it.isDigit() || it == '+' }.ifBlank { address.trim() }
}
