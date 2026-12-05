package com.gnos.origin.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gnos.origin.data.ApiException
import com.gnos.origin.data.AppSettings
import com.gnos.origin.data.ChatRepository
import com.gnos.origin.model.ChatMessage
import com.gnos.origin.model.Conversation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val MAX_RETRIES = 2
    }

    private val repository = ChatRepository(application.applicationContext)

    private val _settings = MutableStateFlow(repository.loadSettings())
    val settings = _settings.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations = _conversations.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages = _messages.asStateFlow()

    private val _selectedId = MutableStateFlow<String?>(null)
    val selectedId = _selectedId.asStateFlow()

    private val _sending = MutableStateFlow(false)
    val sending = _sending.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _testResult = MutableStateFlow<String?>(null)
    val testResult = _testResult.asStateFlow()

    private val _draft = MutableStateFlow("")
    val draft = _draft.asStateFlow()

    init {
        refreshConversations()
    }

    private fun refreshConversations() = viewModelScope.launch(Dispatchers.IO) {
        _conversations.value = repository.listConversations()
    }

    fun selectConversation(id: String) = viewModelScope.launch(Dispatchers.IO) {
        _selectedId.value = id
        _error.value = null
        _messages.value = repository.listMessages(id)
    }

    /** Prefill the composer from a received share / PROCESS_TEXT intent. */
    fun setDraft(text: String) {
        _draft.value = text
        newConversation()
    }

    fun consumeDraft() {
        _draft.value = ""
    }

    fun deleteMessage(id: String) = viewModelScope.launch(Dispatchers.IO) {
        repository.deleteMessage(id)
        _messages.value = _messages.value.filterNot { it.id == id }
    }

    fun newConversation() {
        _selectedId.value = null
        _messages.value = emptyList()
        _error.value = null
    }

    fun deleteConversation(id: String) = viewModelScope.launch(Dispatchers.IO) {
        repository.deleteConversation(id)
        refreshConversations().join()
        if (_selectedId.value == id) withContext(Dispatchers.Main) { newConversation() }
    }

    fun saveSettings(baseUrl: String, model: String, apiKey: String) {
        val updated = AppSettings(baseUrl.trim(), model.trim(), apiKey.trim())
        // Update state first so an immediate "Tester la connexion" uses the new values.
        _settings.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveSettings(updated)
        }
    }

    fun cancel() = repository.cancel()

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || _sending.value) return

        viewModelScope.launch(Dispatchers.IO) {
            _sending.value = true
            _error.value = null

            val conversationId = _selectedId.value ?: repository.createConversation(trimmed).id.also {
                _selectedId.value = it
                refreshConversations().join()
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

            repository.appendMessage(user)
            _messages.value = _messages.value + user
            repository.appendMessage(assistant)
            _messages.value = _messages.value + assistant

            var partial = ""
            var attempts = 0
            val retryable = setOf(
                "rate_limit", "overloaded", "server", "retry_timeout",
                "sse_initial", "sse_closed", "sse_stream",
            )
            try {
                while (true) {
                    partial = ""
                    _messages.value = _messages.value.map {
                        if (it.id == assistant.id) {
                            it.copy(content = "", streaming = true, status = "retrying", attempts = attempts)
                        } else it
                    }
                    try {
                        partial = repository.stream(
                            settings = _settings.value,
                            history = history,
                            onDelta = { delta ->
                                _messages.value = _messages.value.map {
                                    if (it.id == assistant.id) it.copy(content = it.content + delta) else it
                                }
                            },
                        )
                        break
                    } catch (e: Exception) {
                        if (e is ApiException && e.kind in retryable && attempts < MAX_RETRIES) {
                            attempts++
                            repository.updateMessage(
                                assistant.copy(
                                    content = "Nouvelle tentative ($attempts/$MAX_RETRIES)…",
                                    streaming = true,
                                    status = "retrying",
                                    attempts = attempts,
                                )
                            )
                            delay(800L * attempts)
                            continue
                        }
                        throw e
                    }
                }
                repository.updateMessage(
                    assistant.copy(content = partial, streaming = false, status = "sent", attempts = attempts)
                )
            } catch (e: Exception) {
                _error.value = friendlyError(e)
                repository.updateMessage(
                    assistant.copy(
                        content = partial.ifBlank { "Impossible d'obtenir une réponse." },
                        streaming = false,
                        status = "failed",
                        attempts = attempts,
                    )
                )
            } finally {
                _sending.value = false
                refreshConversations().join()
            }
        }
    }

    /** Regenerate the answer that follows the selected message (observed retry behaviour). */
    fun retryFrom(messageId: String) {
        val snapshot = _messages.value
        val index = snapshot.indexOfFirst { it.id == messageId }
        if (index < 0 || _sending.value) return

        viewModelScope.launch(Dispatchers.IO) {
            _sending.value = true
            _error.value = null
            val kept = snapshot.take(index + 1)
            snapshot.drop(index + 1).forEach { repository.deleteMessage(it.id) }

            val source = kept.last()
            val assistant = ChatMessage(
                id = UUID.randomUUID().toString(),
                conversationId = source.conversationId,
                role = "assistant",
                content = "",
                createdAt = System.currentTimeMillis(),
                streaming = true,
                status = "retrying",
            )
            repository.appendMessage(assistant)
            _messages.value = kept + assistant

            try {
                val answer = repository.stream(
                    settings = _settings.value,
                    history = kept.map { it.role to it.content },
                    onDelta = { delta ->
                        _messages.value = _messages.value.map {
                            if (it.id == assistant.id) it.copy(content = it.content + delta) else it
                        }
                    },
                )
                repository.updateMessage(assistant.copy(content = answer, streaming = false, status = "sent"))
            } catch (e: Exception) {
                _error.value = friendlyError(e)
                repository.updateMessage(
                    assistant.copy(content = "Nouvelle tentative impossible.", streaming = false, status = "failed")
                )
            } finally {
                _sending.value = false
            }
        }
    }

    /** Real-time connectivity check against the configured cloud API. */
    fun testConnection() = viewModelScope.launch(Dispatchers.IO) {
        _testResult.value = "Test en cours…"
        try {
            val answer = repository.stream(
                settings = _settings.value,
                history = listOf("user" to "Réponds uniquement par le mot OK."),
                onDelta = {},
                maxTokens = 24,
            )
            _testResult.value = if (answer.isNotBlank()) {
                "Connexion OK — le modèle répond (${answer.take(40)})."
            } else {
                "Connexion OK mais réponse vide (le modèle a peut-être épuisé les tokens de raisonnement)."
            }
        } catch (e: Exception) {
            _testResult.value = friendlyError(e)
        }
    }

    private fun friendlyError(error: Exception): String = when (error) {
        is ApiException -> when (error.kind) {
            "auth" -> "Authentification refusée : vérifiez la clé API dans les paramètres."
            "rate_limit" -> "Limite de débit atteinte : réessayez dans un instant."
            "overloaded" -> "Le modèle est surchargé : réessayez plus tard."
            "invalid_request" -> "Requête invalide : vérifiez le modèle et l'URL."
            "cloudflare_challenge", "cloudflare_waiting_room" -> "Protection Cloudflare : accès indisponible."
            "unknown_permission" -> "Permission refusée sur le modèle demandé."
            "server" -> "Erreur côté serveur : réessayez plus tard."
            "sse_initial" -> "Le flux SSE n'a pas pu démarrer."
            "sse_closed" -> "Le flux SSE a été fermé avant la fin de la réponse."
            "sse_stream" -> "Erreur pendant le flux SSE."
            "retry_timeout" -> "Une tentative a dépassé son délai."
            "retry_budget" -> "Budget de reprises épuisé."
            "no_room_for_answer" -> "Le modèle n'a pas produit de réponse exploitable."
            "response_json_parse" -> "Réponse API illisible (JSON invalide)."
            else -> error.message ?: "Erreur API inconnue."
        }
        is IOException -> "Réseau indisponible : vérifiez la connexion Internet."
        else -> error.message ?: "Erreur inconnue."
    }
}
