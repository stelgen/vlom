package com.stelgen.vlom.mcml.render

import com.stelgen.vlom.mcml.McmlParser
import com.stelgen.vlom.mcml.StartMenuPageBuilder
import com.stelgen.vlom.shell.BuiltInTiles
import com.stelgen.vlom.shell.TileSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * R-4: конвейер старт-меню TileSettings -> MCML -> RenderNode -> FocusModel.
 * Индексация focusables обязана совпадать с порядком видимых тайтлов.
 */
class McmlStartPipelineTest {

    private val visible = TileSettings(BuiltInTiles.defaults).visible

    private fun root(): RenderNode = RenderNodeBuilder.build(
        assertNotNull(
            McmlParser.parse(
                "test",
                ByteArrayInputStream(StartMenuPageBuilder.build(visible, "blue").toByteArray()),
            ).root,
        ),
    )

    @Test
    fun `focusables equal visible tiles in order`() {
        val fm = FocusModel(root(), StartMenuPageBuilder.tileId(0))
        assertEquals(visible.size, fm.focusables.size)
        visible.indices.forEach { i ->
            assertEquals(StartMenuPageBuilder.tileId(i), fm.focusables[i].id)
        }
        assertEquals(StartMenuPageBuilder.tileId(0), fm.focused?.id)
    }

    @Test
    fun `dpad left-right walks the stripe`() {
        val fm = FocusModel(root(), StartMenuPageBuilder.tileId(0))
        assertTrue(fm.move(FocusModel.Direction.RIGHT))
        assertEquals(StartMenuPageBuilder.tileId(1), fm.focused?.id)
        assertTrue(fm.move(FocusModel.Direction.RIGHT))
        assertEquals(StartMenuPageBuilder.tileId(2), fm.focused?.id)
        assertTrue(fm.move(FocusModel.Direction.LEFT))
        assertEquals(StartMenuPageBuilder.tileId(1), fm.focused?.id)
        // вверх/вниз в однострочной полосе не двигают фокус
        assertFalse(fm.move(FocusModel.Direction.UP))
        assertFalse(fm.move(FocusModel.Direction.DOWN))
    }

    @Test
    fun `focusAt selects arbitrary index for touch`() {
        val fm = FocusModel(root(), StartMenuPageBuilder.tileId(0))
        assertTrue(fm.focusAt(3))
        assertEquals(StartMenuPageBuilder.tileId(3), fm.focused?.id)
        assertFalse(fm.focusAt(3)) // тот же индекс — нет смены
        assertFalse(fm.focusAt(-1))
        assertFalse(fm.focusAt(visible.size))
        assertEquals(StartMenuPageBuilder.tileId(3), fm.focused?.id)
    }

    @Test
    fun `tile nodes carry stagger and skin layers`() {
        val r = root()
        val tiles = r.allChildren.toList().filter { it.cls == StartMenuPageBuilder.CLS_TILE }
        assertEquals(visible.size, tiles.size)
        val music = tiles[visible.indexOfFirst { it.id == BuiltInTiles.MUSIC }]
        val images = music.children.filterIsInstance<RenderNode.Image>()
        assertTrue(images.any { it.cls == StartMenuPageBuilder.CLS_GLASS })
        assertTrue(images.any { it.cls == StartMenuPageBuilder.CLS_FOCUS })
        assertTrue(images.any { it.cls == StartMenuPageBuilder.CLS_NOFOCUS })
    }

    private fun <T> assertNotNull(v: T?): T = v ?: throw AssertionError("null")
}
