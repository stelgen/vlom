package com.stelgen.vlom.shell

import org.json.JSONObject

/**
 * S2.4 (v2.4): бэкап и восстановление настроек VLOM.
 *
 * JSON-схема v1:
 * {
 *   "v": 1,                              // версия схемы (обязательно 1)
 *   "kind": "vlom.settings.backup",      // маркер формата бэкапа VLOM
 *   "tiles": {                           // тайтлы (структура TileSettings, см. TileSettingsCodec)
 *     "v": 1,
 *     "tiles": [...]
 *   },
 *   "theme": "blue",                     // id активной темы (ThemeManager.Theme.id)
 *   "city": "Москва"                     // город погоды (опционально)
 * }
 *
 * decode() — safe-decode: любой битый/чужой/неизвестный файл → null, никогда не бросает исключение.
 * UI показывает тост при null. encode() — всегда валидный JSON схемы v1.
 */
object SettingsBackup {

    const val SCHEMA_VERSION = 1
    private const val KIND = "vlom.settings.backup"

    data class BackupData(
        val tiles: TileSettings,
        val themeId: String,
        val city: String?,
    )

    /** Собрать бэкап всех настроек в JSON-строку (схема v1). */
    fun encode(settings: TileSettings, themeId: String, city: String?): String {
        return JSONObject().apply {
            put("v", SCHEMA_VERSION)
            put("kind", KIND)
            put("tiles", JSONObject(TileSettingsCodec.encode(settings)))
            put("theme", themeId)
            if (city != null) put("city", city)
        }.toString()
    }

    /**
     * Распарсить бэкап из JSON-строки.
     * Возвращает null при любой ошибке (битый JSON, неизвестная схема, отсутствие/битость полей),
     * никогда не бросает исключение.
     */
    fun decode(json: String): BackupData? {
        return try {
            val root = JSONObject(json)
            if (root.optInt("v", -1) != SCHEMA_VERSION) return null
            if (root.optString("kind", "") != KIND) return null
            val tilesObj = root.optJSONObject("tiles") ?: return null
            val tiles = parseTiles(tilesObj)
            val themeId = root.optString("theme", ThemeManager.Theme.BLUE.id)
            val city = root.optString("city", null)
            BackupData(tiles, themeId, city)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Строгий разбор тайтлов: любое отсутствующее/битое поле → исключение → decode вернёт null.
     * Поля id/label/builtIn обязательны; pkg/act/web/opциональны.
     */
    private fun parseTiles(root: JSONObject): TileSettings {
        val arr = root.getJSONArray("tiles")
        val tiles = (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            HomeTile(
                id = o.getString("id"),
                label = o.optString("label", o.getString("id")),
                builtIn = o.optBoolean("builtIn", false),
                packageName = optStringOrNull(o, "pkg"),
                activityName = optStringOrNull(o, "act"),
                webUrl = optStringOrNull(o, "web"),
                hidden = o.optBoolean("hidden", false),
            )
        }
        return TileSettings(tiles)
    }

    private fun optStringOrNull(o: JSONObject, key: String): String? =
        if (o.has(key) && !o.isNull(key)) o.getString(key) else null
}
