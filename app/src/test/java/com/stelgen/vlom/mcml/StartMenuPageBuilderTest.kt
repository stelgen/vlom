package com.stelgen.vlom.mcml

import com.stelgen.vlom.mcml.render.RenderNodeBuilder
import com.stelgen.vlom.shell.BuiltInTiles
import com.stelgen.vlom.shell.HomeLayout
import com.stelgen.vlom.shell.HomeTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * R-4: старт-меню как MCML-страница. Builder: TileSettings -> MCML.
 */
class StartMenuPageBuilderTest {

    private val visible = BuiltInTiles.defaults

    private fun parse(xml: String) = McmlParser.parse("test", ByteArrayInputStream(xml.toByteArray()))

    @Test
    fun `generated page parses and has one HomeTile panel per visible tile`() {
        val doc = parse(StartMenuPageBuilder.build(visible, "blue"))
        val root = assertNotNull(doc.root)
        val tiles = root.allChildren
            .filter { it.attributes["class"] == StartMenuPageBuilder.CLS_TILE }
            .toList()
        assertEquals(visible.size, tiles.size)
        tiles.forEachIndexed { i, t ->
            assertEquals(StartMenuPageBuilder.tileId(i), t.attributes["id"])
            assertEquals(i.toString(), t.attributes["stagger"])
        }
    }

    @Test
    fun `tiles use canonical cells with drift-free integer centers`() {
        val doc = parse(StartMenuPageBuilder.build(visible, "blue"))
        val root = assertNotNull(doc.root)
        val tiles = root.allChildren
            .filter { it.attributes["class"] == StartMenuPageBuilder.CLS_TILE }
            .toList()
        val pitch = HomeLayout.TILE_W + HomeLayout.GAP // 444
        val cx = HomeLayout.BASIS_W / 2f // 683
        val cy = HomeLayout.STRIPE_TOP + HomeLayout.TILE_H / 2f // 378
        tiles.forEachIndexed { i, t ->
            val left = t.attributes["left"]!!.toFloat()
            val top = t.attributes["top"]!!.toFloat()
            val width = t.attributes["width"]!!.toFloat()
            val height = t.attributes["height"]!!.toFloat()
            assertEquals(cx + i * pitch, left + width / 2f, 1e-3f)
            assertEquals(cy, top + height / 2f, 1e-3f)
            assertEquals(StartMenuPageBuilder.CELL_W.toFloat(), width, 0f)
            assertEquals(StartMenuPageBuilder.CELL_H.toFloat(), height, 0f)
        }
    }

    @Test
    fun `builtin tile with skin gets focus content and nofocus layers`() {
        val music = visible.first { it.id == BuiltInTiles.MUSIC }
        val doc = parse(StartMenuPageBuilder.build(listOf(music), "blue"))
        val tile = assertNotNull(
            assertNotNull(doc.root).allChildren
                .first { it.attributes["class"] == StartMenuPageBuilder.CLS_TILE },
        )
        val focus = tile.children.first { it.attributes["class"] == StartMenuPageBuilder.CLS_FOCUS }
        assertEquals("skin:type10_STARTMENU.QUICKLINK.MUSIC.FOCUS.PNG.png", focus.attributes["src"])
        val nofocus = tile.children.first { it.attributes["class"] == StartMenuPageBuilder.CLS_NOFOCUS }
        assertEquals("skin:type10_STARTMENU.QUICKLINK.MUSIC.NOFOCUS.PNG.png", nofocus.attributes["src"])
        // builtin: без APK-иконки и подписи
        assertTrue(tile.children.none { it.attributes["class"] == StartMenuPageBuilder.CLS_APPICON })
        assertTrue(tile.children.none { it.attributes["class"] == StartMenuPageBuilder.CLS_LABEL })
    }

    @Test
    fun `frigate tile gets brand logo and label`() {
        // R-9: Frigate — фирменный лого (app:ref) + подпись, без иконки камеры
        val frigate = visible.first { it.id == BuiltInTiles.FRIGATE }
        val doc = parse(StartMenuPageBuilder.build(listOf(frigate), "blue"))
        val tile = assertNotNull(doc.root).allChildren
            .first { it.attributes["class"] == StartMenuPageBuilder.CLS_TILE }
        assertTrue(tile.children.none { it.attributes["class"] == StartMenuPageBuilder.CLS_FOCUS })
        assertTrue(tile.children.none { it.attributes["class"] == StartMenuPageBuilder.CLS_NOFOCUS })
        assertTrue(tile.children.any { it.attributes["class"] == StartMenuPageBuilder.CLS_GLASS })
        val icon = tile.children.first { it.attributes["class"] == StartMenuPageBuilder.CLS_APPICON }
        assertEquals("app:builtin.frigate", icon.attributes["src"])
        val label = tile.children.first { it.attributes["class"] == StartMenuPageBuilder.CLS_LABEL }
        assertEquals("Наблюдение", label.text)
    }

    @Test
    fun `app tile gets appicon ref and escaped label`() {
        val app = HomeTile("user.test&<1", "Тест&Движок", packageName = "com.example.test")
        val doc = parse(StartMenuPageBuilder.build(listOf(app), "blue"))
        val tile = assertNotNull(doc.root).allChildren
            .first { it.attributes["class"] == StartMenuPageBuilder.CLS_TILE }
        val icon = tile.children.first { it.attributes["class"] == StartMenuPageBuilder.CLS_APPICON }
        assertEquals("app:user.test&<1", icon.attributes["src"])
        val label = tile.children.first { it.attributes["class"] == StartMenuPageBuilder.CLS_LABEL }
        assertEquals("Тест&Движок", label.text)
    }

    @Test
    fun `page carries background image and Vista title`() {
        val doc = parse(StartMenuPageBuilder.build(visible, "blue"))
        val root = assertNotNull(doc.root)
        val bg = root.allChildren.first { it.attributes["class"] == StartMenuPageBuilder.CLS_BACKGROUND }
        assertEquals("skin:type10_COMMON.BACKGROUND.PNG.png", bg.attributes["src"])
        assertEquals("1366", bg.attributes["width"])
        val title = root.allChildren.first { it.attributes["class"] == StartMenuPageBuilder.CLS_TITLE }
        assertEquals("Vista", title.text)
    }

    @Test
    fun `built page flows through RenderNodeBuilder`() {
        val doc = parse(StartMenuPageBuilder.build(visible, "blue"))
        val root = RenderNodeBuilder.build(assertNotNull(doc.root))
        val tiles = root.allChildren
            .filter { it.cls == StartMenuPageBuilder.CLS_TILE }
            .toList()
        assertEquals(visible.size, tiles.size)
        tiles.forEachIndexed { i, t ->
            assertEquals(StartMenuPageBuilder.tileId(i), t.id)
            assertEquals(i, (t as com.stelgen.vlom.mcml.render.RenderNode.Panel).stagger)
        }
    }

    private fun <T> assertNotNull(v: T?): T = v ?: throw AssertionError("null")
}
