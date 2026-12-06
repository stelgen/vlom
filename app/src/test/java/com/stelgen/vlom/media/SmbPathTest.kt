package com.stelgen.vlom.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * TASK-06b: SmbPath парсер/нормализатор (JVM, без jcifs).
 */
class SmbPathTest {

    @Test
    fun `parse simple smb URL without credentials`() {
        val p = SmbPath.parse("smb://server/share/folder/file")
        assertEquals("server", p.host)
        assertEquals(445, p.port)
        assertEquals("share", p.share)
        assertEquals("folder/file", p.path)
        assertNull(p.user)
        assertNull(p.password)
    }

    @Test
    fun `parse smb URL with user only`() {
        val p = SmbPath.parse("smb://user@server/share")
        assertEquals("user", p.user)
        assertNull(p.password)
        assertEquals("share", p.share)
        assertEquals("", p.path)
    }

    @Test
    fun `parse smb URL with user and password`() {
        val p = SmbPath.parse("smb://user:pass@server/share/dir")
        assertEquals("user", p.user)
        assertEquals("pass", p.password)
        assertEquals("server", p.host)
        assertEquals("share", p.share)
        assertEquals("dir", p.path)
    }

    @Test
    fun `parse smb URL with custom port`() {
        val p = SmbPath.parse("smb://server:139/share")
        assertEquals("server", p.host)
        assertEquals(139, p.port)
    }

    @Test
    fun `parse smb URL with port and credentials`() {
        val p = SmbPath.parse("smb://u:p@nas:445/media/films/2024")
        assertEquals("u", p.user)
        assertEquals("p", p.password)
        assertEquals("nas", p.host)
        assertEquals(445, p.port)
        assertEquals("media", p.share)
        assertEquals("films/2024", p.path)
    }

    @Test
    fun `parse smb URL root share only`() {
        val p = SmbPath.parse("smb://server/share")
        assertEquals("", p.path)
    }

    @Test
    fun `parse throws on non smb URL`() {
        assertThrows(IllegalArgumentException::class.java) { SmbPath.parse("http://server/share") }
        assertThrows(IllegalArgumentException::class.java) { SmbPath.parse("ftp://server/share") }
    }

    @Test
    fun `build round trip`() {
        val p = SmbPathSpec(user = "u", password = "p", host = "nas", port = 139,
            share = "media", path = "films/2024")
        assertEquals("smb://u:p@nas:139/media/films/2024", SmbPath.build(p))
    }

    @Test
    fun `build default port omitted`() {
        val p = SmbPathSpec(host = "nas", port = 445, share = "media", path = "")
        assertEquals("smb://nas/media", SmbPath.build(p))
    }

    @Test
    fun `normalize removes dot segments`() {
        assertEquals("a/b", SmbPath.normalize("a/./b"))
        assertEquals("a", SmbPath.normalize("a/../b"))
        assertEquals("", SmbPath.normalize("."))
        assertEquals("a/b/c", SmbPath.normalize("a//b///c"))
    }

    @Test
    fun `parent returns empty for root or single`() {
        assertEquals("", SmbPath.parent(""))
        assertEquals("", SmbPath.parent("single"))
        assertEquals("a/b", SmbPath.parent("a/b/c"))
    }

    @Test
    fun `join combines paths`() {
        assertEquals("a/b", SmbPath.join("a", "b"))
        assertEquals("a/b", SmbPath.join("", "a/b"))
        assertEquals("a", SmbPath.join("a", ""))
        assertEquals("a/b/c", SmbPath.join("a/b", "c"))
    }
}
