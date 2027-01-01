package org.futo.voiceinput.shared.tinyasr

import org.junit.Assert.assertEquals
import org.junit.Test

class TinyASREventsTest {
    @Test
    fun decodesStreamingPartialEvents() {
        val events = decodeTinyASREvents(
            """[{"type":"partial","open":[{"text":"hello"}],"tail":[{"text":"there","join":false}]}]"""
        )

        assertEquals(1, events.size)
        assertEquals("partial", events.single().type)
        assertEquals(listOf("hello", "there"), (events.single().open + events.single().tail).map { it.text })
    }
}
