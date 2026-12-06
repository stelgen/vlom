package com.stelgen.vlom.frigate

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * TASK-05: сборка URL FrigateClient (чистые функции, JVM).
 */
class FrigateClientTest {

    private const val BASE = "http://192.168.1.10:5000"

    @Test
    fun `stats path`() {
        assertEquals("$BASE/api/stats", FrigateClient.statsPath(BASE))
    }

    @Test
    fun `snapshot path`() {
        assertEquals("$BASE/api/front/latest.jpg", FrigateClient.snapshotPath(BASE, "front"))
        assertEquals("$BASE/api/back yard/latest.jpg", FrigateClient.snapshotPath(BASE, "back yard"))
    }

    @Test
    fun `events path`() {
        assertEquals("$BASE/api/events?limit=5", FrigateClient.eventsPath(BASE, 5))
        assertEquals("$BASE/api/events?limit=100", FrigateClient.eventsPath(BASE, 100))
    }

    @Test
    fun `hls path`() {
        assertEquals("$BASE/api/front/hls/playlist.m3u8", FrigateClient.hlsPath(BASE, "front"))
    }

    @Test
    fun `trailing slash base url still builds paths`() {
        assertEquals("http://x/api/stats", FrigateClient.statsPath("http://x/"))
    }
}
