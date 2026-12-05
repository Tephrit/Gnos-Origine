package com.gnos.origin.model

/** Conversation metadata. Persisted as JSON in DataStore. */
data class Conversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
)

/** One chat message. [streaming] is transient while the assistant answer is being generated. */
data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val createdAt: Long,
    val streaming: Boolean = false,
)
