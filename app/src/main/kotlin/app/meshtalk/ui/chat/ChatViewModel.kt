package app.meshtalk.ui.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.meshtalk.core.model.MessageText
import app.meshtalk.data.repo.ChatHeader
import app.meshtalk.data.repo.ChatMessage
import app.meshtalk.data.repo.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ComposerState(
    val text: String = "",
    val sending: Boolean = false,
    val error: String? = null,
) {
    val length: Int get() = MessageText.length(text)

    /** data-model.md Message.text: 1–1000 chars (FR-009). */
    val canSend: Boolean get() = !sending && length in 1..MessageText.MAX_LENGTH

    /** contracts/ui-screens.md: counter shown from 900 characters. */
    val showCounter: Boolean get() = length >= COUNTER_FROM

    companion object {
        const val COUNTER_FROM = 900
    }
}

@HiltViewModel
class ChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ChatRepository,
) : ViewModel() {
    val conversationId: String = checkNotNull(savedStateHandle[ARG_CONVERSATION_ID])

    val messages: StateFlow<List<ChatMessage>> = repository.messages(conversationId)
        .onEach { repository.markRead(conversationId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val header: StateFlow<ChatHeader?> = repository.header(conversationId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _composer = MutableStateFlow(ComposerState())
    val composer: StateFlow<ComposerState> = _composer.asStateFlow()

    init {
        repository.setActiveConversation(conversationId)
    }

    fun onTextChange(text: String) = _composer.update { it.copy(text = text, error = null) }

    fun send() {
        val current = _composer.value
        if (!current.canSend) return
        _composer.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            try {
                repository.send(conversationId, current.text)
                _composer.update { ComposerState() }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _composer.update { it.copy(sending = false, error = e.message ?: "Couldn't send") }
            }
        }
    }

    /** FR-013 */
    fun resend(messageId: String) {
        viewModelScope.launch {
            try {
                repository.resend(conversationId, messageId)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _composer.update { it.copy(error = e.message ?: "Couldn't resend") }
            }
        }
    }

    override fun onCleared() {
        repository.setActiveConversation(null)
    }

    companion object {
        const val ARG_CONVERSATION_ID = "conversationId"
    }
}
