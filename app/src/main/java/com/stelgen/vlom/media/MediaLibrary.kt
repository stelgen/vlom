package com.stelgen.vlom.media

import java.util.Base64

/**
 * R-9: чистая медиатека (без android.*): форматирование длительности/размера,
 * разбор имён файлов и кодек плейлиста для интентов плееров (Base64-поля,
 * строки '\n' — устойчиво к спецсимволам путей).
 */
object MediaLibrary {

    data class Track(
        val name: String,
        val path: String,
        val subtitle: String? = null,
        val durationMs: Long? = null,
    )

    /** Мм-мин:с (или чч:мм:с для длинных); отрицательное/0 -> null-safe "--:--". */
    fun formatDuration(ms: Long?): String {
        if (ms == null || ms <= 0L) return "--:--"
        val totalSec = (ms + 500L) / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    /** Человекочитаемый размер в МБ/ГБ (одна десятая). */
    fun formatSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) String.format(java.util.Locale.ROOT, "%.2f ГБ", mb / 1024.0)
        else String.format(java.util.Locale.ROOT, "%.1f МБ", mb)
    }

    /** Имя файла без расширения (кроме системных каталогов "." — не режем). */
    fun stripExtension(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0 && dot > name.length - 12) name.substring(0, dot) else name
    }

    /** Стабильный парсер исполнителя из "Исполнитель - Название.mp3" (пустые поля -> null). */
    fun splitArtistTitle(stripped: String): Pair<String?, String> {
        val idx = stripped.indexOf(" - ")
        return if (idx > 0) stripped.substring(0, idx).trim() to stripped.substring(idx + 3).trim()
        else null to stripped
    }

    /**
     * Плейлист -> одна строка для интента (Base64(UTF-8) поля, разделители).
     * '\n' внутри Base64-блоков невозможен — кодек устойчив.
     */
    fun encodePlaylist(tracks: List<Track>): String =
        tracks.joinToString("\n") { t ->
            listOf(t.name, t.path, t.subtitle ?: "", t.durationMs?.toString() ?: "")
                .joinToString("|") { f -> Base64.getEncoder().encodeToString(f.toByteArray(Charsets.UTF_8)) }
        }

    /** Обратный [encodePlaylist]; повреждённые строки пропускаются молча. */
    fun decodePlaylist(encoded: String?): List<Track> {
        if (encoded.isNullOrBlank()) return emptyList()
        return encoded.split('\n').mapNotNull { line ->
            val f = line.split('|')
            if (f.size != 4) return@mapNotNull null
            try {
                fun dec(i: Int): String = String(Base64.getDecoder().decode(f[i]), Charsets.UTF_8)
                val sub = dec(2)
                val dur = dec(3)
                Track(
                    name = dec(0),
                    path = dec(1),
                    subtitle = sub.ifEmpty { null },
                    durationMs = dur.ifEmpty { null }?.toLongOrNull(),
                )
            } catch (e: IllegalArgumentException) {
                null
            }
        }
    }

    /** Следующий по кругу индекс плейлиста (для D-pad в плеерах). */
    fun wrapIndex(index: Int, size: Int, delta: Int): Int {
        if (size <= 0) return 0
        return ((index + delta) % size + size) % size
    }
}