package com.stelgen.vlom.shell

/**
 * R-12: Vista-категории старт-экрана (референс — демо-видео PpDe5JZOYCo,
 * кадры 6-9s): вертикальный стек из 5 полос; сфокусированная полоса
 * раскрывается в горизонтальный ряд тайлов, остальные — dimmed заголовки.
 *
 * Группировка детерминирована; порядок внутри группы = порядок visible
 * из TileSettings. Неизвестные app-тайтлы -> Задачи, web-тайтлы -> Онлайн-медиа,
 * известные видеосервисы (wink/jellyfin) -> ТВ и фильмы.
 */
object HomeCategories {
    const val TV_MOVIES = "ТВ и фильмы"
    const val MUSIC = "Музыка"
    const val PICTURES_VIDEOS = "Картинки и видео"
    const val ONLINE_MEDIA = "Онлайн-медиа"
    const val TASKS = "Задачи"

    val ORDER = listOf(TV_MOVIES, MUSIC, PICTURES_VIDEOS, ONLINE_MEDIA, TASKS)

    data class Category(val label: String, val tiles: List<HomeTile>) {
        val size: Int get() = tiles.size
    }

    private val MEDIA_PACKAGES = listOf("wink", "jellyfin", "youtube", "ivi", "okko", "kinopoisk")

    fun groups(visible: List<HomeTile>): List<Category> {
        val buckets = ORDER.associateWith { mutableListOf<HomeTile>() }
        visible.forEach { t ->
            val label = when {
                t.id == BuiltInTiles.MUSIC -> MUSIC
                t.id == BuiltInTiles.PICTURES -> PICTURES_VIDEOS
                t.id == BuiltInTiles.VIDEO -> TV_MOVIES
                t.id == BuiltInTiles.WEATHER -> ONLINE_MEDIA
                t.id == BuiltInTiles.FRIGATE -> TASKS
                t.id == BuiltInTiles.SETTINGS -> TASKS
                t.isAppTile -> {
                    val pkg = (t.packageName ?: "").lowercase()
                    if (MEDIA_PACKAGES.any { pkg.contains(it) }) TV_MOVIES else TASKS
                }
                t.isWebTile -> ONLINE_MEDIA
                else -> TASKS
            }
            buckets.getValue(label).add(t)
        }
        return ORDER.map { Category(it, buckets.getValue(it)) }.filter { it.tiles.isNotEmpty() }
    }
}
