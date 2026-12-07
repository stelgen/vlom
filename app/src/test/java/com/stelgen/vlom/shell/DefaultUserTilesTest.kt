package com.stelgen.vlom.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * V1: default user tiles (Wink/Jellyfin/YouTube/Play Store) — чистая логика match (JVM).
 */
class DefaultUserTilesTest {

    @Test
    fun `defaults contain 4 user tiles first`() {
        val ids = BuiltInTiles.defaults.map { it.id }
        assertEquals(listOf(
            DefaultUserTiles.WINK, DefaultUserTiles.JELLYFIN,
            DefaultUserTiles.YOUTUBE, DefaultUserTiles.PLAY_STORE,
            BuiltInTiles.MUSIC, BuiltInTiles.PICTURES, BuiltInTiles.VIDEO,
            BuiltInTiles.FRIGATE, BuiltInTiles.WEATHER, BuiltInTiles.SETTINGS,
        ), ids)
    }

    @Test
    fun `match resolves by exact package candidate`() {
        val installed = listOf("Wink" to "ru.rw.wink", "Jellyfin" to "org.jellyfin.mobile")
        val res = DefaultUserTiles.match(installed)
        assertEquals("ru.rw.wink", res[DefaultUserTiles.WINK])
        assertEquals("org.jellyfin.mobile", res[DefaultUserTiles.JELLYFIN])
        assertNull(res[DefaultUserTiles.YOUTUBE])
        assertNull(res[DefaultUserTiles.PLAY_STORE])
    }

    @Test
    fun `match resolves by label fallback ignoring case`() {
        val installed = listOf("youtube" to "com.youtube.tv.alt", "PLAY STORE" to "com.android.vending.alt")
        val res = DefaultUserTiles.match(installed)
        assertEquals("com.youtube.tv.alt", res[DefaultUserTiles.YOUTUBE])
        assertEquals("com.android.vending.alt", res[DefaultUserTiles.PLAY_STORE])
    }

    @Test
    fun `match missing tiles are null`() {
        val res = DefaultUserTiles.match(emptyList())
        assertNotNull(res.keys)
        assertEquals(4, res.size)
        res.values.forEach { assertNull(it) }
    }
}
