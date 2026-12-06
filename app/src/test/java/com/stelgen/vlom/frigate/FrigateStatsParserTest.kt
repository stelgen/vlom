package com.stelgen.vlom.frigate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * TASK-05: чистый парсер GET /api/stats Frigate (JVM, без Android).
 */
class FrigateStatsParserTest {

    @Test
    fun `stats json parses two cameras`() {
        val json = """
        {"cameras":{
          "front":{"latest_event":{"id":"e1","label":"person","start_time":1700000000,"score":0.95},
                   "process":{"fps":15.5}},
          "back":{"process":{"fps":10.0}}
        }}
        """.trimIndent()
        val stats = FrigateStatsParser.parse(json, "http://192.168.1.10:5000")

        assertEquals(2, stats.cameras.size)
        val front = stats.cameras.first { it.name == "front" }
        assertEquals("front", front.name)
        assertEquals(15.5, front.fps, 0.001)
        assertNotNull(front.latestEvent)
        assertEquals("e1", front.latestEvent?.id)
        assertEquals("person", front.latestEvent?.label)
        assertEquals("http://192.168.1.10:5000/api/front/latest.jpg", front.snapshotUrl)

        val back = stats.cameras.first { it.name == "back" }
        assertEquals("back", back.name)
        assertEquals(10.0, back.fps, 0.001)
        assertNull(back.latestEvent)
        assertEquals("http://192.168.1.10:5000/api/back/latest.jpg", back.snapshotUrl)
    }

    @Test
    fun `stats without cameras returns empty`() {
        val stats = FrigateStatsParser.parse("""{"service":{"uptime":123}}""", "http://x")
        assertEquals(0, stats.cameras.size)
    }

    @Test
    fun `stats empty object returns empty`() {
        val stats = FrigateStatsParser.parse("""{}""", "http://x")
        assertEquals(0, stats.cameras.size)
    }

    @Test
    fun `stats camera with missing event and fps defaults to zero`() {
        val json = """{"cameras":{"cam1":{}}}"""
        val stats = FrigateStatsParser.parse(json, "http://x")
        assertEquals(1, stats.cameras.size)
        assertEquals(0.0, stats.cameras[0].fps, 0.001)
        assertNull(stats.cameras[0].latestEvent)
    }
}
