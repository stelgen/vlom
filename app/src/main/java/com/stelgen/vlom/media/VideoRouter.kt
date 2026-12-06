package com.stelgen.vlom.media

/**
 * TASK-07: роутинг видеоссылок (B3).
 * Классифицирует URL: прямой медиафайл по расширению, HLS (.m3u8), DASH (.mpd),
 * иначе — веб-страница. Чистая JVM-логика без Android-зависимостей.
 * media3/ExoPlayer — только TODO-хук, зависимость не добавлена.
 */
object VideoRouter {

    private val directExtensions = setOf("mp4", "mkv", "avi", "webm", "mov", "ts")
    private val hlsExtensions = setOf("m3u8")
    private val dashExtensions = setOf("mpd")

    enum class Route { DIRECT, HLS, DASH, WEB }

    /** Путь URL до первого '?' или '#'. */
    private fun pathOf(url: String): String {
        val cut = url.indexOfAny(charArrayOf('?', '#'))
        return if (cut >= 0) url.substring(0, cut) else url
    }

    private fun extOf(url: String): String? {
        val path = pathOf(url)
        val dot = path.lastIndexOf('.')
        return if (dot >= 0 && dot < path.length - 1) path.substring(dot + 1).lowercase() else null
    }

    /** Классифицировать URL. */
    fun route(url: String): Route {
        val ext = extOf(url) ?: return Route.WEB
        return when {
            ext in hlsExtensions -> Route.HLS
            ext in dashExtensions -> Route.DASH
            ext in directExtensions -> Route.DIRECT
            else -> Route.WEB
        }
    }

    /** МIME-тип по расширению (для ACTION_VIEW intent). */
    fun mimeType(url: String): String? {
        val ext = extOf(url) ?: return null
        return when (ext) {
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "ts" -> "video/mp2t"
            else -> null
        }
    }
}
