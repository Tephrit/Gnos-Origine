package com.gnos.origin.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiClientTest {

    private val client = ApiClient()

    @Test
    fun mapsEveryHttpFamily() {
        val cases = listOf(
            401 to "auth",
            403 to "auth",
            429 to "rate_limit",
            500 to "server",
            502 to "server",
            529 to "overloaded",
            400 to "invalid_request",
            404 to "invalid_request",
            418 to "invalid_request",
        )
        cases.forEach { (code, expected) ->
            assertEquals("HTTP $code", expected, client.mapError(code, "").kind)
        }
    }

    @Test
    fun mapsBodyBasedErrorFamiliesBeforeHttpCodes() {
        assertEquals("overloaded", client.mapError(200, "model is overloaded").kind)
        assertEquals("sse_initial", client.mapError(200, "SSE initial load failed").kind)
        assertEquals("sse_closed", client.mapError(200, "session sse closed").kind)
        assertEquals("sse_stream", client.mapError(200, "sse stream error").kind)
        assertEquals("no_room_for_answer", client.mapError(200, "no room for answer").kind)
        assertEquals("response_json_parse", client.mapError(200, "response json parse failed").kind)
        assertEquals("retry_timeout", client.mapError(200, "retry attempt timeout").kind)
        assertEquals("retry_budget", client.mapError(200, "retry budget exceeded").kind)
        assertEquals("cloudflare_challenge", client.mapError(200, "cloudflare challenge").kind)
        assertEquals("cloudflare_waiting_room", client.mapError(200, "waiting room").kind)
        assertEquals("unknown_permission", client.mapError(200, "unknown permission").kind)
    }

    @Test
    fun keepsTypedErrorWithProviderMessage() {
        val error = client.mapError(400, "{\"error\":{\"message\":\"bad model\"}}")
        assertEquals("invalid_request", error.kind)
        assertTrue(error.message!!.contains("bad model"))
        assertTrue(error.message!!.contains("HTTP 400"))
    }

    @Test
    fun fallsBackToRawBodyWhenJsonIsInvalid() {
        val error = client.mapError(503, "upstream unavailable")
        assertEquals("overloaded", error.kind)
        assertTrue(error.message!!.contains("upstream unavailable"))
    }

    @Test
    fun truncatesVeryLongMessages() {
        val error = client.mapError(500, "x".repeat(5000))
        assertTrue(error.message!!.length <= 320)
    }

    @Test
    fun classifiesUnknownCodeAsOther() {
        assertEquals("other", client.mapError(302, "redirect").kind)
    }

    @Test
    fun settingsDefaultsAreStable() {
        val defaults = AppSettings()
        assertEquals("https://apihub.agnes-ai.com/v1", defaults.baseUrl)
        assertEquals("agnes-2.5-flash", defaults.model)
        assertEquals("", defaults.apiKey)
    }
}
