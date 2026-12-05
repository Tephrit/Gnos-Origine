package com.gnos.origin.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gnos.origin.model.ChatMessage
import com.gnos.origin.model.Conversation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore("gnos_preferences")

private object Keys {
    val BASE_URL = stringPreferencesKey("base_url")
    val MODEL = stringPreferencesKey("model")
    val CONVERSATIONS = stringPreferencesKey("conversations")
    val MESSAGES_PREFIX = "messages_"
}

const val DEFAULT_BASE_URL = "http://10.0.2.2:8080/v1"
const val DEFAULT_MODEL = "agnes-2.5-flash"

/** Local settings and conversation persistence (DataStore + JSON, no generated code). */
class Preferences(private val context: Context) {

    val baseUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.BASE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_BASE_URL
    }

    val model: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.MODEL]?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL
    }

    val conversations: Flow<List<Conversation>> = context.dataStore.data.map { prefs ->
        decodeConversations(prefs[Keys.CONVERSATIONS].orEmpty())
    }

    fun messages(conversationId: String): Flow<List<ChatMessage>> =
        context.dataStore.data.map { prefs ->
            decodeMessages(prefs[stringPreferencesKey(Keys.MESSAGES_PREFIX + conversationId)].orEmpty())
        }

    suspend fun setBaseUrl(value: String) = edit(Keys.BASE_URL, value.trim())

    suspend fun setModel(value: String) = edit(Keys.MODEL, value.trim())

    suspend fun saveConversations(list: List<Conversation>) =
        edit(Keys.CONVERSATIONS, JSONArray().apply {
            list.forEach { put(JSONObject().put("id", it.id).put("title", it.title).put("updatedAt", it.updatedAt)) }
        }.toString())

    suspend fun saveMessages(conversationId: String, list: List<ChatMessage>) =
        edit(stringPreferencesKey(Keys.MESSAGES_PREFIX + conversationId), JSONArray().apply {
            list.forEach {
                put(
                    JSONObject()
                        .put("id", it.id)
                        .put("conversationId", it.conversationId)
                        .put("role", it.role)
                        .put("content", it.content)
                        .put("createdAt", it.createdAt)
                )
            }
        }.toString())

    private suspend fun edit(key: androidx.datastore.preferences.core.Preferences.Key<String>, value: String) {
        context.dataStore.edit { it[key] = value }
    }

    private fun decodeConversations(raw: String): List<Conversation> = try {
        if (raw.isBlank()) emptyList() else {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Conversation(o.getString("id"), o.getString("title"), o.getLong("updatedAt"))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun decodeMessages(raw: String): List<ChatMessage> = try {
        if (raw.isBlank()) emptyList() else {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                ChatMessage(
                    id = o.getString("id"),
                    conversationId = o.getString("conversationId"),
                    role = o.getString("role"),
                    content = o.getString("content"),
                    createdAt = o.getLong("createdAt"),
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}
