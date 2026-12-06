package com.stelgen.vlom.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S2.1/TASK-03: геометрия home-строки с пользовательским масштабом тайлов (tileScale).
 * Чистая математика — JVM.
 */
class HomeLayoutTest {

    @Test
    fun `stripe default tileScale 1.0 keeps original focus scale`() {
        val p = HomeLayout.stripe(3, 1)
        assertEquals(HomeLayout.FOCUS_SCALE, p[1].scale, 0.001f)
        assertEquals(HomeLayout.NEIGHBOUR_SCALE, p[0].scale, 0.001f)
    }

    @Test
    fun `stripe tileScale 0.9 scales every cell down`() {
        val p = HomeLayout.stripe(3, 1, 0.9f)
        assertEquals(HomeLayout.FOCUS_SCALE * 0.9f, p[1].scale, 0.001f)
        assertEquals(HomeLayout.NEIGHBOUR_SCALE * 0.9f, p[0].scale, 0.001f)
        assertEquals(HomeLayout.TILE_W * (HomeLayout.FOCUS_SCALE * 0.9f), p[1].width, 0.5f)
        assertEquals(HomeLayout.TILE_H * (HomeLayout.FOCUS_SCALE * 0.9f), p[1].height, 0.5f)
    }

    @Test
    fun `stripe tileScale 1.1 scales every cell up`() {
        val p = HomeLayout.stripe(3, 1, 1.1f)
        assertEquals(HomeLayout.FOCUS_SCALE * 1.1f, p[1].scale, 0.001f)
        assertEquals(HomeLayout.NEIGHBOUR_SCALE * 1.1f, p[0].scale, 0.001f)
    }

    @Test
    fun `stripe tileScale does not change cell centers or pitch`() {
        val p1 = HomeLayout.stripe(4, 1, 1.0f)
        val p2 = HomeLayout.stripe(4, 1, 1.1f)
        assertEquals(p1[0].x, p2[0].x, 0.5f)
        assertEquals(p1[1].x, p2[1].x, 0.5f)
        // центры по-прежнему на шаге pitch = TILE_W + GAP
        assertEquals(HomeLayout.TILE_W + HomeLayout.GAP, p2[1].x - p2[0].x, 0.5f)
    }

    @Test
    fun `stripe far neighbours also scaled by tileScale`() {
        val p = HomeLayout.stripe(5, 2, 0.5f)
        assertEquals(HomeLayout.FOCUS_SCALE * 0.5f, p[2].scale, 0.001f)
        assertEquals(HomeLayout.NEIGHBOUR_SCALE * 0.95f * 0.5f, p[0].scale, 0.001f)
    }

    @Test
    fun `stripe empty with tileScale is empty`() {
        assertTrue(HomeLayout.stripe(0, 0, 1.1f).isEmpty())
    }

    @Test
    fun `stripe out-of-range focus is safe with tileScale`() {
        val p = HomeLayout.stripe(3, 99, 0.9f)
        assertTrue(p.isNotEmpty())
    }
}
