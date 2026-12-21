package com.stelgen.vlom.shell

import android.content.Context
import android.content.SharedPreferences
import com.stelgen.vlom.mcml.render.McmlRenderer

/**
 * S4.3: темы Blue / Black / Green (REQ-001 U2). Выбор хранится в SharedPreferences,
 * палитры — стоп-кадры из ehres (пиксельная верность скинов — по мере скринтюнинга).
 */
object ThemeManager {

    enum class Theme(val id: String, val label: String) {
        BLUE("blue", "Blue"),
        BLACK("black", "Black"),
        GREEN("green", "Green");

        companion object {
            fun fromId(id: String?): Theme = entries.firstOrNull { it.id == id } ?: BLUE
        }
    }

    private const val PREFS = "vlom_shell"
    private const val KEY = "theme"

    fun current(context: Context): Theme =
        prefs(context).getString(KEY, null).let { Theme.fromId(it) }

    fun set(context: Context, theme: Theme) {
        prefs(context).edit().putString(KEY, theme.id).apply()
    }

    fun palette(theme: Theme): McmlRenderer.Palette = when (theme) {
        Theme.BLUE -> McmlRenderer.Palette.VISTA_BLUE
        Theme.BLACK -> McmlRenderer.Palette.VISTA_BLACK
        Theme.GREEN -> McmlRenderer.Palette.VISTA_GREEN
    }

    fun palette(context: Context): McmlRenderer.Palette =
        applyAccentOverride(palette(current(context)), accentColor(context))

    // ---------- S2.4/TASK-03: пользовательский акцент + масштаб тайлов ----------

    private const val KEY_ACCENT = "accent_color"
    private const val KEY_TILE_SCALE = "tile_scale"

    // Предустановленные акцент-цвета для пользовательского выбора (без "по теме").
    // Цвета — данные, подписи к ним — в resources (strings.xml).
    val accentPresets: List<Int> = listOf(
        0xFF2A5298.toInt(), // синий (Vista)
        0xFF2E7D32.toInt(), // зелёный
        0xFFE65100.toInt(), // оранжевый
        0xFF7B1FA2.toInt(), // пурпурный
        0xFFC62828.toInt(), // красный
    )

    /** Акцент-цвет пользователя (null — использовать акцент темы по умолчанию). */
    fun accentColor(context: Context): Int? =
        if (prefs(context).contains(KEY_ACCENT)) prefs(context).getInt(KEY_ACCENT, 0) else null

    fun setAccentColor(context: Context, color: Int?) {
        if (color == null) prefs(context).edit().remove(KEY_ACCENT).apply()
        else prefs(context).edit().putInt(KEY_ACCENT, color).apply()
    }

    /** Масштаб ячеек тайлов (0.9 / 1.0 / 1.1), дефолт 1.0. Живёт после рестарта. */
    fun tileScale(context: Context): Float =
        prefs(context).getFloat(KEY_TILE_SCALE, 1.0f).coerceIn(0.9f, 1.1f)

    fun setTileScale(context: Context, scale: Float) {
        prefs(context).edit().putFloat(KEY_TILE_SCALE, scale.coerceIn(0.9f, 1.1f)).apply()
    }

    // ---------- R-10.4: единый фон / оттенки по разделам ----------

    private const val KEY_BG_PER_SECTION = "bg_per_section"

    /**
     * R-10.4: раскрашивать ли фон под текущий раздел (true) или держать
     * единый фон на всех экранах (false — дефолт).
     */
    fun bgPerSection(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BG_PER_SECTION, false)

    fun setBgPerSection(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_BG_PER_SECTION, value).apply()
    }

    /**
     * Наложить кастомный акцент на базовую палитру темы.
     * Чистая функция — тестируется в JVM без Android Context.
     * null акцент — возвращает базовую палитру без изменений.
     */
    fun applyAccentOverride(base: McmlRenderer.Palette, accent: Int?): McmlRenderer.Palette =
        accent?.let { base.copy(accent = it) } ?: base

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
