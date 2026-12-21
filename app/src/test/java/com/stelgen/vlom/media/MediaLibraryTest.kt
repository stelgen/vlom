package com.stelgen.vlom.media

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

/** R-9: чистая медиатека — форматирование, кодек плейлиста, обход по кругу. */
class MediaLibraryTest {

    @Test
    fun `duration formats minutes-seconds`() {
        assertEquals("3:45", MediaLibrary.formatDuration(225_000))
        assertEquals("1:02:03", MediaLibrary.formatDuration(3_723_000))
        assertEquals("--:--", MediaLibrary.formatDuration(null))
        assertEquals("--:--", MediaLibrary.formatDuration(0))
        assertEquals("0:00", MediaLibrary.formatDuration(1))
    }

    @Test
    fun `size formats MB and GB`() {
        assertEquals("1.0 МБ", MediaLibrary.formatSize(1_048_576))
        assertEquals("1.50 ГБ", MediaLibrary.formatSize(1_610_612_736))
        assertEquals("", MediaLibrary.formatSize(null))
    }

    @Test
    fun `extension stripped but version suffix kept`() {
        assertEquals("Каждый Лучше Чем Прежний", MediaLibrary.stripExtension("Каждый Лучше Чем Прежний.mp3"))
        assertEquals("video.2026", MediaLibrary.stripExtension("video.2026.mkv"))
        assertEquals("имя", MediaLibrary.stripExtension("имя"))
    }

    @Test
    fun `artist title parsed from pattern`() {
        val (artist, title) = MediaLibrary.splitArtistTitle("Трио - Путь")
        assertEquals("Трио", artist)
        assertEquals("Путь", title)
        val (noArtist, plain) = MediaLibrary.splitArtistTitle("Просто имя")
        assertNull(noArtist)
        assertEquals("Просто имя", plain)
    }

    @Test
    fun `playlist codec roundtrip with pipes and unicode`() {
        val src = listOf(
            MediaLibrary.Track("Трек | сложный\nимя", "/sdcard/a|b.mp3", "Автор · Альбом", 123_000),
            MediaLibrary.Track("Другой", "/sdcard/другой.flac"),
        )
        val decoded = MediaLibrary.decodePlaylist(MediaLibrary.encodePlaylist(src))
        assertEquals(src, decoded)
    }

    @Test
    fun `playlist decode tolerant to garbage`() {
        val encoded = listOf(
            "!!not-base64!!",
            java.util.Base64.getEncoder().encodeToString("т".toByteArray()) + "|xx|yy|zz",
        ).joinToString("\n")
        val out = MediaLibrary.decodePlaylist(encoded)
        // мусорная строка пропущена; структурно валидная — сохранена
        assertEquals(1, out.size)
        assertEquals("т", out.single().name)
        assertTrue(MediaLibrary.decodePlaylist(null).isEmpty())
        assertTrue(MediaLibrary.decodePlaylist("").isEmpty())
    }

    @Test
    fun `index wraps in both directions`() {
        assertEquals(2, MediaLibrary.wrapIndex(0, 3, -1))
        assertEquals(0, MediaLibrary.wrapIndex(0, 3, 3))
        assertEquals(0, MediaLibrary.wrapIndex(0, 3, -3))
        assertEquals(0, MediaLibrary.wrapIndex(0, 0, 5))
    }
}