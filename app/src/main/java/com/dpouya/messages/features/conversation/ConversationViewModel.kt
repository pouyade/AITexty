
package com.dpouya.messages.features.conversation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dpouya.messages.data.local.ConversationEntity
import com.dpouya.messages.data.local.MessageEntity
import com.dpouya.messages.data.repository.SmsRepository
import com.dpouya.messages.ml.SpamClassifier
import com.dpouya.messages.ml.SpamPrediction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ConversationViewModel(
    private val conversationId: Long,
    private val smsRepository: SmsRepository,
    private val spamClassifier: SpamClassifier,
) : ViewModel() {

    val conversation: StateFlow<ConversationEntity?> =
        smsRepository.observeConversation(conversationId)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                null
            )

    val messages: StateFlow<List<MessageEntity>> =
        smsRepository.observeMessages(conversationId)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList()
            )

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private val _spamResults =
        MutableStateFlow<Map<Long, SpamPrediction>>(emptyMap())

    val spamResults: StateFlow<Map<Long, SpamPrediction>> =
        _spamResults.asStateFlow()

    private val _checkingMessages =
        MutableStateFlow<Set<Long>>(emptySet())

    val checkingMessages: StateFlow<Set<Long>> =
        _checkingMessages.asStateFlow()

    init {
        viewModelScope.launch {
            smsRepository.markRead(conversationId)
        }
    }

    fun onDraftChange(value: String) {
        _draft.value = value
    }

    fun checkSpam(message: MessageEntity) {
        if (message.isOutgoing || message.body.isBlank()) return

        if (message.id in _checkingMessages.value) return

        viewModelScope.launch {
            _checkingMessages.update { it + message.id }

            try {
                val prediction = withContext(Dispatchers.Default) {
                    spamClassifier.predict(message.body)
                }

                _spamResults.update {
                    it + (message.id to prediction)
                }
            } catch (exception: Exception) {
                // Classification failed; allow the user to retry.
                _spamResults.update {
                    it - message.id
                }
            } finally {
                _checkingMessages.update {
                    it - message.id
                }
            }
        }
    }

    fun clearSpamResult(messageId: Long) {
        _spamResults.update {
            it - messageId
        }
    }

    fun deleteMessage(message: MessageEntity) {
        viewModelScope.launch {
            smsRepository.deleteMessage(message)
            _spamResults.update { it - message.id }
        }
    }

    fun markMessageSpam(message: MessageEntity, probability: Double) {
        viewModelScope.launch {
            smsRepository.markMessageSpam(message.id, probability)
        }
    }

    fun markMessageNotSpam(message: MessageEntity) {
        viewModelScope.launch {
            smsRepository.markMessageNotSpam(message.id)
        }
    }

    fun send() {
        val text = _draft.value
        if (text.isBlank()) return

        viewModelScope.launch {
            smsRepository.sendMessage(conversationId, text)
                .onSuccess {
                    _draft.value = ""
                }
        }
    }

    class Factory(
        private val id: Long,
        private val repo: SmsRepository,
        private val spamClassifier: SpamClassifier,
    ) : ViewModelProvider.Factory {

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(
            modelClass: Class<T>
        ): T {
            return ConversationViewModel(
                conversationId = id,
                smsRepository = repo,
                spamClassifier = spamClassifier
            ) as T
        }
    }
}
