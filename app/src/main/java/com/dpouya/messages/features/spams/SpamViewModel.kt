package com.dpouya.messages.features.spams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dpouya.messages.data.local.SpamConversationItem
import com.dpouya.messages.data.repository.SmsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SpamViewModel(
    private val smsRepository: SmsRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")

    val spamConversations: StateFlow<List<SpamConversationItem>> = combine(
        smsRepository.observeSpamConversations(),
        query,
    ) { conversations, q ->
        if (q.isBlank()) conversations
        else conversations.filter {
            it.displayName.contains(q, ignoreCase = true) ||
                it.address.contains(q, ignoreCase = true) ||
                it.latestBody.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val searchQuery: StateFlow<String> = query

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun markNotSpam(conversationId: Long) {
        viewModelScope.launch {
            smsRepository.markConversationNotSpam(conversationId)
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            smsRepository.deleteConversation(conversationId)
        }
    }

    fun sync() {
        viewModelScope.launch { smsRepository.syncFromProvider() }
    }

    class Factory(private val repo: SmsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SpamViewModel(repo) as T
    }
}
