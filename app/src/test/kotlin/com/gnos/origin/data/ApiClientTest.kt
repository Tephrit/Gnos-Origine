package com.gnos.origin.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ApiClientTest {

    private val client = ApiClient()

    @Test
    fun mapsAuthRateLimitAndServer() {
        assertEquals("auth", client.mapError(401, "").kind)
        assertEquals("auth", client.mapError(403, "").kind)
        assertEquals("rate_limit", client.mapError(429, "").kind)
        assertEquals("overloaded", client.mapError(529, "").kind)
        assertEquals("server", client.mapError(500, "").kind)
    }

    @Test
    fun mapsSseAndPayloadErrors() {
        assertEquals("sse_initial", client.mapError(200, "SSE initial load failed").kind)
        assertEquals("sse_closed", client.mapError(200, "session sse closed").kind)
        assertEquals("sse_stream", client.mapError(200, "sse stream error").kind)
        assertEquals("no_room_for_answer", client.mapError(200, "no room for answer").kind)
        assertEquals("response_json_parse", client.mapError(200, "response json parse error").kind)
        assertEquals("cloudflare_challenge", client.mapError(200, "cloudflare challenge").kind)
        assertEquals("unknown_permission", client.mapError(200, "unknown permission").kind)
    }

    @Test
    fun extractsProviderMessage() {
        val error = client.mapError(400, "{\"error\":{\"message\":\"bad model\"}}")
        assertEquals("invalid_request", error.kind)
        assertEquals(true, error.message!!.contains("bad model"))
    }
}
