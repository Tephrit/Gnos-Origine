package com.gnos.origin.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gnos.origin.data.ApiException
import com.gnos.origin.data.ChatRepository
import com.gnos.origin.data.DEFAULT_BASE_URL
import com.gnos.origin.data.DEFAULT_MODEL
import com.gnos.origin.data.Preferences
import com.gnos.origin.model.ChatMessage
import com.gnos.origin.model.Conversation
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID

data class SettingsState(val baseUrl: String, val model: String)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ChatRepository(Preferences(application.applicationContext))

    val conversations = repository.conversations.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList(),
    )

    val settings = combine(repository.baseUrl, repository.model) { url, model ->
        SettingsState(url, model)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        SettingsState(DEFAULT_BASE_URL, DEFAULT_MODEL),
    )

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages = _messages.asStateFlow()

    private val _selectedId = MutableStateFlow<String?>(null)
    val selectedId = _selectedId.asStateFlow()

    private val _sending = MutableStateFlow(false)
    val sending = _sending.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private var collectJob: Job? = null

    fun selectConversation(id: String) {
        _selectedId.value = id
        _error.value = null
        collectJob?.cancel()
        collectJob = viewModelScope.launch {
            repository.messages(id).collect { _messages.value = it }
        }
    }

    fun newConversation() {
        collectJob?.cancel()
        _selectedId.value = null
        _messages.value = emptyList()
        _error.value = null
    }

    fun deleteConversation(id: String) = viewModelScope.launch {
        repository.deleteConversation(id)
        if (_selectedId.value == id) newConversation()
    }

    fun setBaseUrl(value: String) = viewModelScope.launch { repository.setBaseUrl(value) }

    fun setModel(value: String) = viewModelScope.launch { repository.setModel(value) }

    fun cancel() = repository.cancel()

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || _sending.value) return

        viewModelScope.launch {
            _sending.value = true
            _error.value = null

            val conversationId = _selectedId.value ?: repository.createConversation(trimmed).id.also {
                _selectedId.value = it
                selectConversation(it)
            }
            val now = System.currentTimeMillis()
            val user = ChatMessage(UUID.randomUUID().toString(), conversationId, "user", trimmed, now)
            val assistant = ChatMessage(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = "assistant",
                content = "",
                createdAt = now + 1,
                streaming = true,
            )

            val history = (_messages.value.filter { !it.streaming } + user).map { it.role to it.content }

            appendSafe(user)
            appendSafe(assistant)

            var partial = ""
            try {
                val currentSettings = settings.value
                partial = repository.stream(currentSettings.baseUrl, currentSettings.model, history) { delta ->
                    _messages.value = _messages.value.map {
                        if (it.id == assistant.id) it.copy(content = it.content + delta) else it
                    }
                }
                repository.updateMessage(assistant.id, partial, conversationId, false)
            } catch (e: Exception) {
                _error.value = friendlyError(e)
                val fallback = partial.ifBlank { "Impossible d'obtenir une réponse." }
                repository.updateMessage(assistant.id, fallback, conversationId, false)
            } finally {
                _sending.value = false
            }
        }
    }

    private suspend fun appendSafe(message: ChatMessage) {
        repository.appendMessage(message)
        _messages.value = _messages.value + message
    }

    private fun friendlyError(error: Exception): String = when (error) {
        is ApiException -> when (error.kind) {
            "auth" -> "Authentification refusée : vérifiez le proxy et la clé API."
            "rate_limit" -> "Limite de débit atteinte : réessayez dans un instant."
            "overloaded" -> "Le modèle est surchargé : réessayez plus tard."
            "invalid_request" -> "Requête invalide : vérifiez le modèle et les paramètres."
            "cloudflare_challenge", "cloudflare_waiting_room" -> "Protection Cloudflare : accès indisponible pour le moment."
            "unknown_permission" -> "Permission refusée sur le modèle demandé."
            "server" -> "Erreur côté serveur : réessayez plus tard."
            else -> error.message ?: "Erreur API inconnue."
        }
        is IOException -> "Réseau indisponible : lancez le proxy (`node proxy/server.mjs`)."
        else -> error.message ?: "Erreur inconnue."
    }
}
