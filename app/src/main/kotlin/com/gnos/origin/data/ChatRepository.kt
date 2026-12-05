package com.gnos.origin.data

import android.content.Context
import com.gnos.origin.model.ChatMessage
import com.gnos.origin.model.Conversation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/** All data stays on the device in SQLite; only chat completions go to the configured cloud. */
class ChatRepository(context: Context) {

    private val appContext = context.applicationContext
    private val database = GnosDatabase(appContext)
    private val settingsStore = SettingsStore(appContext)
    private val api = ApiClient()

    fun loadSettings(): AppSettings = settingsStore.load()

    fun saveSettings(settings: AppSettings) = settingsStore.save(settings)

    suspend fun listConversations(): List<Conversation> = withContext(Dispatchers.IO) {
        database.listConversations()
    }

    suspend fun listMessages(conversationId: String): List<ChatMessage> = withContext(Dispatchers.IO) {
        database.listMessages(conversationId)
    }

    suspend fun createConversation(title: String): Conversation = withContext(Dispatchers.IO) {
        val conversation = Conversation(
            id = UUID.randomUUID().toString(),
            title = title.trim().take(60).ifBlank { "Nouvelle conversation" },
            updatedAt = System.currentTimeMillis(),
        )
        database.insertConversation(conversation)
        conversation
    }

    suspend fun deleteConversation(id: String) = withContext(Dispatchers.IO) {
        database.deleteConversation(id)
    }

    suspend fun appendMessage(message: ChatMessage) = withContext(Dispatchers.IO) {
        database.insertMessage(message)
    }

    suspend fun updateMessage(message: ChatMessage) = withContext(Dispatchers.IO) {
        database.updateMessage(message)
    }

    suspend fun deleteMessage(id: String) = withContext(Dispatchers.IO) {
        database.deleteMessage(id)
    }

    suspend fun stream(
        settings: AppSettings,
        history: List<Pair<String, String>>,
        onDelta: (String) -> Unit,
        maxTokens: Int? = null,
    ): String = api.stream(
        baseUrl = settings.baseUrl,
        apiKey = settings.apiKey,
        model = settings.model,
        history = history,
        onDelta = onDelta,
        maxTokens = maxTokens,
    )

    fun cancel() = api.cancel()
}
