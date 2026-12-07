package com.stelgen.vlom.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * V10c: black/green скины зарегистрированы из DLL-ресурсов; пути theme-relative.
 */
class SkinCatalogThemeSkinsTest {

    private fun tile(id: String) = HomeTile(id = id, label = id, builtIn = true)

    @Test
    fun `black theme has quicklink skins`() {
        val skin = SkinCatalog.forTile(tile(BuiltInTiles.MUSIC), "black")
        assertNotNull(skin)
        assertEquals(
            "type10_STARTMENU.QUICKLINK.MUSIC.FOCUS.PNG.png",
            skin!!.focus,
        )
        assertEquals(
            "type10_STARTMENU.QUICKLINK.MUSIC.NOFOCUS.PNG.png",
            skin.nofocus,
        )
    }

    @Test
    fun `green theme has quicklink skins`() {
        val skin = SkinCatalog.forTile(tile(BuiltInTiles.PICTURES), "green")
        assertNotNull(skin)
        assertTrue(skin!!.nofocus!!.endsWith("QUICKLINK.PICTURES.NOFOCUS.PNG.png"))
    }

    @Test
    fun `quicklink bins accept all three themes`() {
        assertEquals(listOf("blue"), SkinCatalog.quicklinkBinFor("blue"))
        assertEquals(listOf("black"), SkinCatalog.quicklinkBinFor("black"))
        assertEquals(listOf("green"), SkinCatalog.quicklinkBinFor("green"))
        assertEquals(listOf("blue"), SkinCatalog.quicklinkBinFor("unknown"))
    }

    @Test
    fun `black theme full skin coverage for builtin tiles`() {
        // R-1: после упаковки PN-bin скинов все registered-пути полные (focus+nofocus)
        for (id in listOf(
            BuiltInTiles.MUSIC, BuiltInTiles.PICTURES, BuiltInTiles.VIDEO, BuiltInTiles.SETTINGS,
        )) {
            val skin = SkinCatalog.forTile(tile(id), "black")
            assertNotNull("black skin for $id", skin)
            assertNotNull("black focus for $id", skin!!.focus)
            assertNotNull("black nofocus for $id", skin.nofocus)
        }
    }

    @Test
    fun `green theme full skin coverage for builtin tiles`() {
        for (id in listOf(
            BuiltInTiles.MUSIC, BuiltInTiles.PICTURES, BuiltInTiles.VIDEO, BuiltInTiles.SETTINGS,
        )) {
            val skin = SkinCatalog.forTile(tile(id), "green")
            assertNotNull("green skin for $id", skin)
            assertNotNull("green focus for $id", skin!!.focus)
            assertNotNull("green nofocus for $id", skin.nofocus)
        }
    }
}
