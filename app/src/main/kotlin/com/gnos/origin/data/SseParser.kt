package com.gnos.origin.data

import org.json.JSONObject

/** Pure SSE event classification, testable without Android or network. */
sealed interface SseEvent {
    data class Delta(val text: String) : SseEvent
    data object Done : SseEvent
    data object Ignore : SseEvent
}

object SseParser {

    fun parse(line: String): SseEvent {
        if (!line.startsWith("data:")) return SseEvent.Ignore
        val data = line.removePrefix("data:").trim()
        if (data == "[DONE]") return SseEvent.Done
        return try {
            val content = JSONObject(data)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("delta")
                ?.optString("content")
                .orEmpty()
            if (content.isNotEmpty()) SseEvent.Delta(content) else SseEvent.Ignore
        } catch (_: Exception) {
            SseEvent.Ignore
        }
    }
}
