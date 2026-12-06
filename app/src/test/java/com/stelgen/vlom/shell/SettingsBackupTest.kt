package com.stelgen.vlom.shell

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * S2.4: бэкап/восстановление настроек (SettingsBackup, JSON-схема v1).
 * Чистая логика — JVM, без Android.
 */
class SettingsBackupTest {

    private val base = TileSettings()
        .addApp("wink", "Wink", "com.winktv", null)
        .addWebsite("web.jf", "Jellyfin", "http://192.168.1.10:8096")
        .setHidden(BuiltInTiles.VIDEO, true)

    @Test
    fun `encode decode roundtrip preserves tiles theme city`() {
        val json = SettingsBackup.encode(base, ThemeManager.Theme.GREEN.id, "Москва")
        val data = SettingsBackup.decode(json) ?: error("decode returned null")
        assertEquals("Москва", data.city)
        assertEquals(ThemeManager.Theme.GREEN.id, data.themeId)
        assertEquals(base.tiles, data.tiles.tiles)
    }

    @Test
    fun `encode decode roundtrip without city keeps null city`() {
        val json = SettingsBackup.encode(base, ThemeManager.Theme.BLUE.id, null)
        val data = SettingsBackup.decode(json) ?: error("decode returned null")
        assertNull(data.city)
        assertEquals(ThemeManager.Theme.BLUE.id, data.themeId)
        assertEquals(base.tiles, data.tiles.tiles)
    }

    @Test
    fun `decode empty string returns null never throws`() {
        assertNull(SettingsBackup.decode(""))
    }

    @Test
    fun `decode invalid json returns null`() {
        assertNull(SettingsBackup.decode("{not valid json"))
        assertNull(SettingsBackup.decode("hello world"))
    }

    @Test
    fun `decode wrong schema version returns null`() {
        val json = JSONObject().apply {
            put("v", 2)
            put("kind", "vlom.settings.backup")
            put("tiles", JSONObject(TileSettingsCodec.encode(base)))
        }.toString()
        assertNull(SettingsBackup.decode(json))
    }

    @Test
    fun `decode wrong kind returns null`() {
        val json = JSONObject().apply {
            put("v", 1)
            put("kind", "other.format")
            put("tiles", JSONObject(TileSettingsCodec.encode(base)))
        }.toString()
        assertNull(SettingsBackup.decode(json))
    }

    @Test
    fun `decode missing tiles returns null`() {
        val json = JSONObject().apply {
            put("v", 1)
            put("kind", "vlom.settings.backup")
            put("theme", "blue")
        }.toString()
        assertNull(SettingsBackup.decode(json))
    }

    @Test
    fun `decode corrupt tiles object returns null`() {
        val json = JSONObject().apply {
            put("v", 1)
            put("kind", "vlom.settings.backup")
            put("tiles", "{broken")
            put("theme", "blue")
        }.toString()
        assertNull(SettingsBackup.decode(json))
    }

    @Test
    fun `decode tile missing mandatory id returns null`() {
        val tiles = JSONObject().apply {
            put("v", 1)
            put("tiles", org.json.JSONArray().apply {
                put(JSONObject().apply {
                    put("label", "NoId")
                    put("builtIn", false)
                })
            })
        }
        val json = JSONObject().apply {
            put("v", 1)
            put("kind", "vlom.settings.backup")
            put("tiles", tiles.getJSONObject("tiles"))
            put("theme", "blue")
        }.toString()
        assertNull(SettingsBackup.decode(json))
    }

    @Test
    fun `decode missing theme defaults to blue`() {
        val json = SettingsBackup.encode(base, ThemeManager.Theme.GREEN.id, "Москва")
        val root = JSONObject(json)
        root.remove("theme")
        val data = SettingsBackup.decode(root.toString()) ?: error("decode returned null")
        assertEquals(ThemeManager.Theme.BLUE.id, data.themeId)
    }

    @Test
    fun `export import equivalence 1 to 1`() {
        val json = SettingsBackup.encode(base, ThemeManager.Theme.BLACK.id, "Санкт-Петербург")
        val data = SettingsBackup.decode(json) ?: error("decode returned null")
        assertEquals(base.tiles, data.tiles.tiles)
        assertEquals(ThemeManager.Theme.BLACK.id, data.themeId)
        assertEquals("Санкт-Петербург", data.city)
    }
}
