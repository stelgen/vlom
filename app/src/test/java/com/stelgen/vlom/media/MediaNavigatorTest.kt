package com.stelgen.vlom.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * TASK-06: чистая логика навигации медиабраузера (JVM, без Android).
 */
class MediaNavigatorTest {

    @Test
    fun `sort entries folders first then by name case insensitive`() {
        val entries = listOf(
            MediaEntry("b.txt", MediaType.FOLDER, "/b.txt"),
            MediaEntry("a.txt", MediaType.FILE, "/a.txt"),
            MediaEntry("A.txt", MediaType.FOLDER, "/A.txt"),
            MediaEntry("B.txt", MediaType.FILE, "/B.txt"),
        )
        val sorted = MediaNavigator.sortEntries(entries)

        assertEquals(4, sorted.size)
        assertEquals("A.txt", sorted[0].name)
        assertEquals("b.txt", sorted[1].name)
        assertEquals("a.txt", sorted[2].name)
        assertEquals("B.txt", sorted[3].name)
    }

    @Test
    fun `push adds segment to stack`() {
        val stack = MediaNavigator.push(emptyList(), "music")
        assertEquals(listOf("music"), stack)

        val stack2 = MediaNavigator.push(stack, "artist")
        assertEquals(listOf("music", "artist"), stack2)
    }

    @Test
    fun `pop removes last segment`() {
        assertEquals(emptyList<String>(), MediaNavigator.pop(emptyList()))
        assertEquals(listOf("music"), MediaNavigator.pop(listOf("music", "artist")))
        assertEquals(emptyList<String>(), MediaNavigator.pop(listOf("music")))
    }

    @Test
    fun `encode path joins segments`() {
        assertEquals("", MediaNavigator.encodePath(emptyList()))
        assertEquals("music", MediaNavigator.encodePath(listOf("music")))
        assertEquals("music/artist", MediaNavigator.encodePath(listOf("music", "artist")))
    }

    @Test
    fun `decode path splits into segments`() {
        assertEquals(emptyList<String>(), MediaNavigator.decodePath(""))
        assertEquals(emptyList<String>(), MediaNavigator.decodePath("   "))
        assertEquals(listOf("music"), MediaNavigator.decodePath("music"))
        assertEquals(listOf("music", "artist"), MediaNavigator.decodePath("music/artist"))
    }

    @Test
    fun `find category by first segment`() {
        val categories = listOf(
            MediaCategory("music", "Музыка"),
            MediaCategory("video", "Видео"),
            MediaCategory("pictures", "Картинки"),
        )
        assertEquals("music", MediaNavigator.findCategory(listOf("music"), categories)?.id)
        assertEquals("video", MediaNavigator.findCategory(listOf("video", "file.mp4"), categories)?.id)
        assertNull(MediaNavigator.findCategory(listOf("unknown"), categories))
        assertNull(MediaNavigator.findCategory(emptyList(), categories))
    }
}
