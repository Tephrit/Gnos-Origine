package com.gnos.origin.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SseParserTest {

    @Test
    fun parsesNormalContentDeltas() {
        assertEquals(
            "Bonjour",
            (SseParser.parse("""data: {"choices":[{"delta":{"content":"Bonjour"}}]}""") as SseEvent.Delta).text,
        )
        assertEquals(
            " le monde",
            (SseParser.parse("""data:{"choices":[{"delta":{"content":" le monde"}}]}""") as SseEvent.Delta).text,
        )
    }

    @Test
    fun concatenatesSeveralChunksInOrder() {
        val lines = listOf(
            """data: {"choices":[{"delta":{"role":"assistant","content":""}}]}""",
            """data: {"choices":[{"delta":{"content":"Un"}}]}""",
            """data: {"choices":[{"delta":{"content":" deux"}}]}""",
            """data: {"choices":[{"delta":{"content":" trois"}}]}""",
            "data: [DONE]",
        )
        val answer = StringBuilder()
        var done = false
        for (line in lines) {
            when (val event = SseParser.parse(line)) {
                is SseEvent.Delta -> answer.append(event.text)
                SseEvent.Done -> { done = true; break }
                SseEvent.Ignore -> Unit
            }
        }
        assertEquals("Un deux trois", answer.toString())
        assertTrue(done)
    }

    @Test
    fun ignoresMetadataAndMalformedPayloads() {
        assertTrue(SseParser.parse(": keepalive") is SseEvent.Ignore)
        assertTrue(SseParser.parse("event: message") is SseEvent.Ignore)
        assertTrue(SseParser.parse("") is SseEvent.Ignore)
        assertTrue(SseParser.parse("data: not-json") is SseEvent.Ignore)
        assertTrue(
            SseParser.parse("""data: {"choices":[{"delta":{"reasoning_content":"thinking"}}]}""") is SseEvent.Ignore,
        )
        assertTrue(
            SseParser.parse("""data: {"choices":[{"delta":{"content":""}}]}""") is SseEvent.Ignore,
        )
        assertTrue(SseParser.parse("""data: {"choices":[]}""") is SseEvent.Ignore)
    }

    @Test
    fun recognizesStreamTermination() {
        assertTrue(SseParser.parse("data: [DONE]") is SseEvent.Done)
        assertTrue(SseParser.parse("data:[DONE]") is SseEvent.Done)
        assertTrue(SseParser.parse("data: [DONE] ") is SseEvent.Done)
    }

    @Test
    fun keepsUnicodeAndInlineCode() {
        val delta = SseParser.parse(
            """data: {"choices":[{"delta":{"content":"Bonsoir `read/write` 😀"}}]}""",
        ) as SseEvent.Delta
        assertEquals("Bonsoir `read/write` 😀", delta.text)
    }
}
