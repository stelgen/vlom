package com.stelgen.vlom.ui

import com.stelgen.vlom.shell.HomeLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S5.x: чистая JVM-проверка HomeTouch (buildHitMap / hitTile / swipeDirection).
 * Тестируется на JVM, без Android View.
 */
class HomeTouchTest {

    private fun centerX(p: HomeLayout.Placement): Float = p.x + p.width / 2f
    private fun centerY(p: HomeLayout.Placement): Float = p.y + p.height / 2f

    @Test
    fun `hit center of tile 0 with factor 1 dx0 dy0 to 0`() {
        val placements = HomeLayout.stripe(3, 1, 1.0f)
        val map = HomeTouch.buildHitMap(placements, 1.0f, 0f, 0f)
        assertEquals(0, HomeTouch.hitTile(map, centerX(placements[0]), centerY(placements[0])))
    }

    @Test
    fun `hit center of tile 2 with factor 1 dx0 dy0 to 2`() {
        val placements = HomeLayout.stripe(3, 1, 1.0f)
        val map = HomeTouch.buildHitMap(placements, 1.0f, 0f, 0f)
        assertEquals(2, HomeTouch.hitTile(map, centerX(placements[2]), centerY(placements[2])))
    }

    @Test
    fun `hit between tiles to null`() {
        val placements = HomeLayout.stripe(3, 1, 1.0f)
        val map = HomeTouch.buildHitMap(placements, 1.0f, 0f, 0f)
        // R-10: наложений больше нет — между тайлами зазор (GAP), стык = null
        val x = (placements[0].x + placements[0].width + placements[1].x) / 2f
        val y = centerY(placements[0])
        assertNull(HomeTouch.hitTile(map, x, y))
    }

    @Test
    fun `hit outside all rects to null`() {
        val placements = HomeLayout.stripe(3, 1, 1.0f)
        val map = HomeTouch.buildHitMap(placements, 1.0f, 0f, 0f)
        assertNull(HomeTouch.hitTile(map, -100f, -100f))
    }

    @Test
    fun `hitTile respects factor and offset`() {
        val placements = HomeLayout.stripe(3, 1, 1.0f)
        val map = HomeTouch.buildHitMap(placements, 2.0f, 10f, 20f)
        val p = placements[0]
        assertEquals(
            0,
            HomeTouch.hitTile(
                map,
                centerX(p) * 2f + 10f,
                centerY(p) * 2f + 20f,
            ),
        )
    }

    @Test
    fun `swipeDirection left (dx=-200,dy=10) to +1 next`() {
        assertEquals(+1, HomeTouch.swipeDirection(200f, 0f, 100f, 110f, 10f))
    }

    @Test
    fun `swipeDirection right (dx=200,dy=10) to -1 prev`() {
        assertEquals(-1, HomeTouch.swipeDirection(0f, 200f, 100f, 110f, 10f))
    }

    @Test
    fun `swipeDirection vertical dominates (dx=10,dy=200) to -2 category below`() {
        // R-12: вертикаль — смена категории Vista-стека
        assertEquals(-2, HomeTouch.swipeDirection(100f, 110f, 100f, 300f, 10f))
    }

    @Test
    fun `swipeDirection vertical up (dy=-200) to +2 category above`() {
        assertEquals(+2, HomeTouch.swipeDirection(100f, 110f, 300f, 100f, 10f))
    }

    @Test
    fun `swipeDirection small dx below slop to 0`() {
        assertEquals(0, HomeTouch.swipeDirection(100f, 105f, 100f, 100f, 10f))
    }

    @Test
    fun `swipeDirection dx equals slop to 0`() {
        assertEquals(0, HomeTouch.swipeDirection(100f, 110f, 100f, 100f, 10f))
    }

    @Test
    fun `buildHitMap empty placements to empty rects`() {
        val map = HomeTouch.buildHitMap(emptyList(), 1.0f, 0f, 0f)
        assertTrue(map.screenRects.isEmpty())
    }

    @Test
    fun `hitmap index to rect structure`() {
        val placements = HomeLayout.stripe(2, 0, 1.0f)
        val map = HomeTouch.buildHitMap(placements, 1.0f, 0f, 0f)
        assertEquals(2, map.screenRects.size)
        assertEquals(0, map.screenRects[0].index)
        assertTrue(map.screenRects[0].value is HomeTouch.PureRect)
        assertEquals(1, map.screenRects[1].index)
    }
}
