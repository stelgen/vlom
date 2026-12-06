package com.stelgen.vlom.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * S4.1+S4.3: выбор скина тайла по теме и фолбэк на синий референс.
 * Чистая логика — JVM, без Android.
 */
class SkinCatalogTest {

    private val music = HomeTile(BuiltInTiles.MUSIC, "Музыка", builtIn = true)
    private val pictures = HomeTile(BuiltInTiles.PICTURES, "Картинки", builtIn = true)

    @Test
    fun `skin selection by theme: black override wins over blue builtin`() {
        SkinCatalog.registerThemeSkins(
            "theme.black.test",
            mapOf(
                BuiltInTiles.MUSIC to SkinCatalog.TileSkin("black/focus.png", "black/nofocus.png"),
            ),
        )
        val blackSkin = SkinCatalog.forTile(music, "theme.black.test")
        assertEquals("black/focus.png", blackSkin?.focus)
        assertEquals("black/nofocus.png", blackSkin?.nofocus)

        // синяя тема — по-прежнему встроенный референс
        val blueSkin = SkinCatalog.forTile(music, ThemeManager.Theme.BLUE.id)
        assertEquals("type10_STARTMENU.QUICKLINK.MUSIC.FOCUS.PNG.png", blueSkin?.focus)
        assertEquals("type10_STARTMENU.QUICKLINK.MUSIC.NOFOCUS.PNG.png", blueSkin?.nofocus)
    }

    @Test
    fun `missing theme skin falls back to blue reference`() {
        // для темы "theme.green.test" ничего не зарегистрировано — фолбэк на синий
        val skin = SkinCatalog.forTile(music, "theme.green.test")
        assertEquals(
            SkinCatalog.TileSkin(
                "type10_STARTMENU.QUICKLINK.MUSIC.FOCUS.PNG.png",
                "type10_STARTMENU.QUICKLINK.MUSIC.NOFOCUS.PNG.png",
            ),
            skin,
        )
    }

    @Test
    fun `unknown tile returns null for any theme`() {
        val unknown = HomeTile("builtin.unknown", "Неизвестно", builtIn = true)
        assertNull(SkinCatalog.forTile(unknown, ThemeManager.Theme.BLACK.id))
        assertNull(SkinCatalog.forTile(unknown, ThemeManager.Theme.GREEN.id))
    }

    @Test
    fun `default forTile uses blue reference`() {
        val skin = SkinCatalog.forTile(pictures)
        assertEquals("type10_STARTMENU.QUICKLINK.PICTURES.FOCUS.PNG.png", skin?.focus)
    }

    @Test
    fun `background paths are theme independent`() {
        assertEquals("type10_COMMON.BACKGROUND.PNG.png", SkinCatalog.homeBackground)
        assertEquals(
            "type10_STARTMENU.QUICKLINK.BACKGROUND.PNG.png",
            SkinCatalog.focusBackground,
        )
    }
}
