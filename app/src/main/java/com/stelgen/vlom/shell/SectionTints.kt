package com.stelgen.vlom.shell

/**
 * R-10.4: цветовой оттенок фона по разделу.
 *
 * Единый фон — дефолт (tintFor возвращает null для всех разделов при
 * bgMode "single"); в режиме "sections" каждый раздел получает мягкую
 * цветовую доминанту — пользователь ориентируется, где находится.
 * Чистая функция — тестируется в JVM.
 */
object SectionTints {

    const val HOME = "home"
    const val MEDIA = "media"
    const val WEATHER = "weather"
    const val SETTINGS = "settings"
    const val FRIGATE = "frigate"

    /** Оттенки разделов (аргб). HOME — без оттенка: базовый Aurora как есть. */
    private val colors: Map<String, Int> = mapOf(
        HOME to 0x00000000, // нейтрально
        MEDIA to 0x1E1E5AA8.toInt(), // синий (музыка/видео/картинки)
        WEATHER to 0x1E18A0A0.toInt(), // бирюзовый
        SETTINGS to 0x1E5A6470.toInt(), // серо-стальной
        FRIGATE to 0x1E0A4A6E.toInt(), // глубокий синий
    )

    /** tint раздела; для home или неизвестных — прозрачный (фон без окраски). */
    fun tintFor(section: String?): Int = colors[section ?: ""] ?: 0x00000000

    fun isNeutral(section: String?): Boolean = tintFor(section) == 0x00000000
}
