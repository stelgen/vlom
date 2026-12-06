package com.stelgen.vlom.frigate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * TASK-05: чистый парсер GET /api/events Frigate (JVM, без Android).
 */
class FrigateEventsParserTest {

    @Test
    fun `events json array parses`() {
        val json = """
        [{"id":"e1","camera":"front","label":"person","start_time":1700000000,"score":0.95},
         {"id":"e2","camera":"back","label":"motion","start_time":1700001000}]
        """.trimIndent()
        val events = FrigateEventsParser.parse(json)

        assertEquals(2, events.size)
        assertEquals("e1", events[0].id)
        assertEquals("front", events[0].camera)
        assertEquals("person", events[0].label)
        assertEquals(1700000000L, events[0].startTime)
        assertEquals(0.95f, events[0].score ?: -1f, 0.001f)

        assertEquals("e2", events[1].id)
        assertEquals("motion", events[1].label)
        assertNull(events[1].score)
    }

    @Test
    fun `events object with events field parses`() {
        val json = """{"events":[{"id":"e1","camera":"front","label":"person"}],"other":1}"""
        val events = FrigateEventsParser.parse(json)
        assertEquals(1, events.size)
        assertEquals("e1", events[0].id)
    }

    @Test
    fun `events missing optional fields handled`() {
        val json = """[{"id":"e1","camera":"front"}]"""
        val events = FrigateEventsParser.parse(json)
        assertEquals(1, events.size)
        assertNull(events[0].label)
        assertNull(events[0].startTime)
        assertNull(events[0].score)
    }

    @Test
    fun `events empty returns empty list`() {
        assertEquals(0, FrigateEventsParser.parse("""[]""").size)
        assertEquals(0, FrigateEventsParser.parse("""{"events":[]}""").size)
        assertEquals(0, FrigateEventsParser.parse("""{}""").size)
    }
}
