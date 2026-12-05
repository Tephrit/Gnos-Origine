package com.gnos.origin.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Typed client error. [kind] follows the error families observed in the REA specification. */
class ApiException(val kind: String, message: String) : IOException(message)

/** Minimal OpenAI-compatible streaming client for the local Agnes proxy. */
class ApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val activeCall = AtomicReference<Call?>(null)

    fun cancel() {
        activeCall.get()?.cancel()
    }

    suspend fun stream(
        baseUrl: String,
        model: String,
        history: List<Pair<String, String>>,
        onDelta: (String) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val url = baseUrl.trimEnd('/') + "/chat/completions"
        val messages = JSONArray().apply {
            history.forEach { (role, content) ->
                put(JSONObject().put("role", role).put("content", content))
            }
        }
        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("stream", true)
            .put("temperature", 0.7)
            .toString()

        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/event-stream")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        val call = client.newCall(request)
        activeCall.set(call)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val body = try {
                        response.body?.string().orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    throw mapError(response.code, body)
                }
                val source = requireNotNull(response.body).source()
                val answer = StringBuilder()
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val delta = try {
                        JSONObject(data)
                            .optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("delta")
                            ?.optString("content")
                            .orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    if (delta.isNotEmpty()) {
                        answer.append(delta)
                        onDelta(delta)
                    }
                }
                answer.toString()
            }
        } finally {
            activeCall.set(null)
        }
    }

    private fun mapError(code: Int, body: String): ApiException {
        val lower = body.lowercase()
        val kind = when {
            code == 401 || code == 403 -> "auth"
            code == 429 -> "rate_limit"
            code == 529 || code == 503 || lower.contains("overload") -> "overloaded"
            lower.contains("cloudflare") && lower.contains("challenge") -> "cloudflare_challenge"
            lower.contains("waiting room") -> "cloudflare_waiting_room"
            lower.contains("permission") -> "unknown_permission"
            code in 400..499 -> "invalid_request"
            code in 500..599 -> "server"
            else -> "other"
        }
        val message = try {
            JSONObject(body).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() } ?: body
        } catch (_: Exception) {
            body
        }
        return ApiException(kind, "HTTP $code: ${message.take(300)}")
    }
}
