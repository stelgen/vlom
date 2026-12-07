package com.stelgen.vlom.mcml.anim

/**
 * A-1: единый источник таймингов/кривых движения shell (Vista MCE).
 * HomeView (стрип фокуса) и PageTransition (переходы страниц) ссылаются сюда.
 */
object VistaMotion {
    /** Длительность стрипа фокуса home (мс). */
    const val STRIPE_MS = 180L

    /** Длительность перехода страниц (мс). */
    const val PAGE_MS = 350L

    /** Кривая затухания WMC shell (easeOutCubic): быстрый старт, мягкая посадка. */
    fun easeOutCubic(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        val inv = 1f - x
        return 1f - inv * inv * inv
    }
}
