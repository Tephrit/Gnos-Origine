package com.gnos.origin.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.gnos.origin.model.ChatMessage
import com.gnos.origin.model.Conversation

/** Local SQLite database with WAL journaling. No network, no cloud persistence. */
class GnosDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE conversations (" +
                "id TEXT PRIMARY KEY, " +
                "title TEXT NOT NULL, " +
                "updated_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE messages (" +
                "id TEXT PRIMARY KEY, " +
                "conversation_id TEXT NOT NULL, " +
                "role TEXT NOT NULL, " +
                "content TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, " +
                "streaming INTEGER NOT NULL DEFAULT 0, " +
                "status TEXT NOT NULL DEFAULT 'sent', " +
                "attempts INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL("CREATE INDEX idx_messages_conversation ON messages(conversation_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS messages")
        db.execSQL("DROP TABLE IF EXISTS conversations")
        onCreate(db)
    }

    /** WAL must be enabled outside onCreate: SQLiteOpenHelper holds a transaction there. */
    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        try {
            db.execSQL("PRAGMA journal_mode=WAL")
        } catch (_: Exception) {
            // Some devices/filesystems refuse WAL; the default journal remains valid.
        }
    }

    fun listConversations(): List<Conversation> = readableDatabase.query(
        "conversations", null, null, null, null, null, "updated_at DESC"
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    Conversation(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        title = cursor.getString(cursor.getColumnIndexOrThrow("title")),
                        updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow("updated_at")),
                    )
                )
            }
        }
    }

    fun insertConversation(conversation: Conversation) {
        writableDatabase.insert(
            "conversations",
            null,
            ContentValues().apply {
                put("id", conversation.id)
                put("title", conversation.title)
                put("updated_at", conversation.updatedAt)
            }
        )
    }

    fun deleteConversation(id: String) {
        val db = writableDatabase
        db.delete("messages", "conversation_id = ?", arrayOf(id))
        db.delete("conversations", "id = ?", arrayOf(id))
    }

    fun listMessages(conversationId: String): List<ChatMessage> = readableDatabase.query(
        "messages", null, "conversation_id = ?", arrayOf(conversationId), null, null, "created_at ASC"
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    ChatMessage(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        conversationId = cursor.getString(cursor.getColumnIndexOrThrow("conversation_id")),
                        role = cursor.getString(cursor.getColumnIndexOrThrow("role")),
                        content = cursor.getString(cursor.getColumnIndexOrThrow("content")),
                        createdAt = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                        streaming = cursor.getInt(cursor.getColumnIndexOrThrow("streaming")) == 1,
                        status = cursor.getString(cursor.getColumnIndexOrThrow("status")),
                        attempts = cursor.getInt(cursor.getColumnIndexOrThrow("attempts")),
                    )
                )
            }
        }
    }

    fun insertMessage(message: ChatMessage) {
        writableDatabase.insert("messages", null, message.toValues())
    }

    fun deleteMessage(id: String) {
        writableDatabase.delete("messages", "id = ?", arrayOf(id))
    }

    fun updateMessage(message: ChatMessage) {
        writableDatabase.update("messages", message.toValues(), "id = ?", arrayOf(message.id))
    }

    private fun ChatMessage.toValues() = ContentValues().apply {
        put("id", id)
        put("conversation_id", conversationId)
        put("role", role)
        put("content", content)
        put("created_at", createdAt)
        put("streaming", if (streaming) 1 else 0)
        put("status", status)
        put("attempts", attempts)
    }

    private companion object {
        const val DB_NAME = "gnos_local.db"
        const val DB_VERSION = 2
    }
}
