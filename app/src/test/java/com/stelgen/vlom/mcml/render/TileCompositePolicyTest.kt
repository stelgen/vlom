package com.stelgen.vlom.mcml.render

import com.stelgen.vlom.mcml.render.TileCompositePolicy.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R-4: политика композитного тайла — parity с HomeView.drawTile (v0.6.0).
 */
class TileCompositePolicyTest {

    private val builtinSkins = TileCompositePolicy.TileParts(
        glass = "g", focus = "f", nofocus = "n",
        appIcon = null, label = null, builtIn = true,
    )
    private val glassOnly = TileCompositePolicy.TileParts(
        glass = "g", focus = null, nofocus = "n",
        appIcon = null, label = null, builtIn = true,
    )
    private val app = TileCompositePolicy.TileParts(
        glass = "g", focus = null, nofocus = null,
        appIcon = "app:1", label = "L", builtIn = false,
    )

    @Test
    fun `builtin with focus composite draws glass then content`() {
        val ops = TileCompositePolicy.plan(builtinSkins, focused = true)
        assertEquals(listOf(Kind.GLASS, Kind.FOCUS_CONTENT), ops.map { it.kind })
        assertEquals("g", ops[0].src)
        assertEquals("f", ops[1].src)
    }

    @Test
    fun `builtin unfocused stretches nofocus over whole cell`() {
        val ops = TileCompositePolicy.plan(builtinSkins, focused = false)
        assertEquals(listOf(Kind.NOFOCUS_STRETCH), ops.map { it.kind })
        assertEquals("n", ops[0].src)
    }

    @Test
    fun `glass-only focused centers nofocus inside glass`() {
        val ops = TileCompositePolicy.plan(glassOnly, focused = true)
        assertEquals(listOf(Kind.GLASS, Kind.NOFOCUS_CENTER), ops.map { it.kind })
        assertEquals(0.62f, ops[1].innerWidthFrac!!, 1e-6f)
        assertEquals(0.04f, ops[1].innerTopShiftFrac!!, 1e-6f)
    }

    @Test
    fun `glass-only unfocused stretches nofocus`() {
        val ops = TileCompositePolicy.plan(glassOnly, focused = false)
        assertEquals(listOf(Kind.NOFOCUS_STRETCH), ops.map { it.kind })
    }

    @Test
    fun `app tile focused draws glass apk icon and label`() {
        val ops = TileCompositePolicy.plan(app, focused = true)
        assertEquals(listOf(Kind.GLASS, Kind.APK_ICON, Kind.LABEL), ops.map { it.kind })
        assertEquals(128f, ops[1].sizePx!!, 1e-6f)
        assertEquals("app:1", ops[1].src)
        assertEquals(26f, ops[2].textSizePx!!, 1e-6f)
        assertEquals(34f, ops[2].baselineFromBottomPx!!, 1e-6f)
    }

    @Test
    fun `app tile unfocused draws dim rounded icon and smaller label`() {
        val ops = TileCompositePolicy.plan(app, focused = false)
        assertEquals(listOf(Kind.DIM_ROUND, Kind.APK_ICON, Kind.LABEL), ops.map { it.kind })
        assertEquals(0.45f, ops[1].sizeFrac!!, 1e-6f)
        assertEquals(24f, ops[2].textSizePx!!, 1e-6f)
        assertEquals(30f, ops[2].baselineFromBottomPx!!, 1e-6f)
        assertTrue(ops[0].src == null) // DIM_ROUND — цвет палитры, без Drawable
    }
}
