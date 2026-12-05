package com.gnos.origin.data

import com.gnos.origin.model.ChatMessage
import com.gnos.origin.model.Conversation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

/** Combines streaming API access with local persistence. */
class ChatRepository(private val preferences: Preferences) {

    private val api = ApiClient()

    val baseUrl: Flow<String> = preferences.baseUrl
    val model: Flow<String> = preferences.model
    val conversations: Flow<List<Conversation>> = preferences.conversations

    fun messages(conversationId: String): Flow<List<ChatMessage>> = preferences.messages(conversationId)

    suspend fun setBaseUrl(value: String) = preferences.setBaseUrl(value)
    suspend fun setModel(value: String) = preferences.setModel(value)

    suspend fun createConversation(title: String): Conversation {
        val conversation = Conversation(
            id = UUID.randomUUID().toString(),
            title = title.trim().take(60).ifBlank { "Nouvelle conversation" },
            updatedAt = System.currentTimeMillis(),
        )
        val current = preferences.conversations.first()
        preferences.saveConversations(listOf(conversation) + current)
        return conversation
    }

    suspend fun deleteConversation(id: String) {
        preferences.saveConversations(preferences.conversations.first().filterNot { it.id == id })
        preferences.saveMessages(id, emptyList())
    }

    suspend fun appendMessage(message: ChatMessage) {
        val current = preferences.messages(message.conversationId).first()
        preferences.saveMessages(message.conversationId, current + message)
    }

    suspend fun updateMessage(id: String, content: String, conversationId: String, streaming: Boolean) {
        val current = preferences.messages(conversationId).first()
        preferences.saveMessages(
            conversationId,
            current.map { if (it.id == id) it.copy(content = content, streaming = streaming) else it },
        )
    }

    suspend fun stream(
        baseUrl: String,
        model: String,
        history: List<Pair<String, String>>,
        onDelta: (String) -> Unit,
    ): String = api.stream(baseUrl, model, history, onDelta)

    fun cancel() = api.cancel()
}
