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
}
