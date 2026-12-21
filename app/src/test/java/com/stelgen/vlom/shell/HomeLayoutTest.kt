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
    fun `stripe default tileScale 1_0 keeps original focus scale`() {
        val p = HomeLayout.stripe(3, 1)
        assertEquals(HomeLayout.FOCUS_SCALE, p[1].scale, 0.001f)
        assertEquals(HomeLayout.NEIGHBOUR_SCALE, p[0].scale, 0.001f)
    }

    @Test
    fun `stripe tileScale 0_9 scales every cell down`() {
        val p = HomeLayout.stripe(3, 1, 0.9f)
        assertEquals(HomeLayout.FOCUS_SCALE * 0.9f, p[1].scale, 0.001f)
        assertEquals(HomeLayout.NEIGHBOUR_SCALE * 0.9f, p[0].scale, 0.001f)
        assertEquals(HomeLayout.TILE_W * (HomeLayout.FOCUS_SCALE * 0.9f), p[1].width, 0.5f)
        assertEquals(HomeLayout.TILE_H * (HomeLayout.FOCUS_SCALE * 0.9f), p[1].height, 0.5f)
    }

    @Test
    fun `stripe tileScale 1_1 scales every cell up`() {
        val p = HomeLayout.stripe(3, 1, 1.1f)
        assertEquals(HomeLayout.FOCUS_SCALE * 1.1f, p[1].scale, 0.001f)
        assertEquals(HomeLayout.NEIGHBOUR_SCALE * 1.1f, p[0].scale, 0.001f)
    }

    @Test
    fun `stripe no overlap at any tileScale`() {
        // R-10: старый инвариант «pitch всегда TILE_W+GAP» дал наложение
        // (фокус 1.18 + сосед 0.94 требуют 445+px против шага 444px).
        // Новый: при любом tileScale тайлы не перекрываются (правый край <= левый край соседа).
        for (ts in listOf(0.9f, 1.0f, 1.1f)) {
            for (focus in listOf(0, 1, 2, 3)) {
                val p = HomeLayout.stripe(4, focus, ts)
                for (i in 0 until p.size - 1) {
                    val right = p[i].x + p[i].width
                    val nextLeft = p[i + 1].x
                    val msg = "overlap tileScale=" + ts + " focus=" + focus +
                        " i=" + i + ": right=" + right + " nextLeft=" + nextLeft
                    assertTrue(msg, nextLeft >= right - 0.5f)
                }
            }
        }
        // шаг сосед|фокус больше старого pitch (место под растяжение добавлено),
        // шаг фокус|сосед тоже: расстояние центров >= TILE_W + GAP
        val p = HomeLayout.stripe(4, 1, 1.0f)
        val c = p.map { it.x + it.width / 2f }
        assertTrue(c[1] - c[0] >= HomeLayout.TILE_W + HomeLayout.GAP - 0.5f)
        assertTrue(c[2] - c[1] >= HomeLayout.TILE_W + HomeLayout.GAP - 0.5f)
        // фокус остаётся в центре экрана
        assertEquals(HomeLayout.BASIS_W / 2f, c[1], 0.5f)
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
    fun `stripe out_of_range focus is safe with tileScale`() {
        val p = HomeLayout.stripe(3, 99, 0.9f)
        assertTrue(p.isNotEmpty())
    }
}
