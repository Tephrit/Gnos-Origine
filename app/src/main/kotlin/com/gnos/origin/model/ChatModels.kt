package com.gnos.origin.model

/** Conversation metadata stored in the local SQLite database. */
data class Conversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
)

/**
 * One chat message. [status] follows the observed states: sent, retrying, failed.
 * [attempts] mirrors the retry-budget concept seen in the Claude analysis.
 */
data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val createdAt: Long,
    val streaming: Boolean = false,
    val status: String = "sent",
    val attempts: Int = 0,
)
