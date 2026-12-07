package com.stelgen.vlom.mcml.anim

import org.junit.Assert.assertEquals
import org.junit.Test

/** A-1: VistaMotion — единственный источник таймингов и кривой. */
class VistaMotionTest {

    @Test
    fun `timings match the fixed shell motion`() {
        assertEquals(180L, VistaMotion.STRIPE_MS)
        assertEquals(350L, VistaMotion.PAGE_MS)
    }

    @Test
    fun `easeOutCubic endpoints`() {
        assertEquals(0f, VistaMotion.easeOutCubic(0f), 1e-6f)
        assertEquals(1f, VistaMotion.easeOutCubic(1f), 1e-6f)
    }

    @Test
    fun `easeOutCubic midpoint is 0_875`() {
        assertEquals(0.875f, VistaMotion.easeOutCubic(0.5f), 1e-6f)
    }

    @Test
    fun `easeOutCubic clamps out of range`() {
        assertEquals(0f, VistaMotion.easeOutCubic(-0.5f), 1e-6f)
        assertEquals(1f, VistaMotion.easeOutCubic(1.5f), 1e-6f)
    }
}
