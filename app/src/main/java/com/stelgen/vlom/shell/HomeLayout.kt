package com.stelgen.vlom.shell

import com.stelgen.vlom.mcml.render.DesignScale
import kotlin.math.abs

/**
 * S2.1/S2.2: геометрия home-сетки Vista MCE.
 *
 * Старт-скрин MCE: горизонтальная полоса тайтлов (stripe), фокусный тайтл
 * крупнее, соседние — меньше, полоса сдвигается так, чтобы фокусный тайтл
 * держался в зоне внимания. Все координаты — в базисе 1366×768 (DesignScale
 * растянет на экран). Чистая математика — тестируется в JVM.
 */
object HomeLayout {

    const val BASIS_W = DesignScale.DEFAULT_BASIS_WIDTH
    const val BASIS_H = DesignScale.DEFAULT_BASIS_HEIGHT

    /** Параметры полосы (стоп-кадр Vista; скринтюнинг фазы 4). */
    // Аспект = 258x145 (QUICKLINK.FOCUS) — фокусный PNG ложится в ячейку 1:1
    const val TILE_W = 420f
    const val TILE_H = 236f
    const val GAP = 24f
    const val STRIPE_TOP = 260f
    const val FOCUS_SCALE = 1.18f
    const val NEIGHBOUR_SCALE = 0.94f

    data class Placement(
        val index: Int,
        val x: Float,          // левый край тайла (базис)
        val y: Float,
        val width: Float,
        val height: Float,
        val scale: Float,
    )

    /**
     * Раскладка видимых тайтлов вокруг фокусного (int = дискретный вариант).
     */
    fun stripe(count: Int, focusedIndex: Int, tileScale: Float = 1.0f): List<Placement> =
        stripe(count, focusedIndex.toFloat(), tileScale)

    /**
     * Раскладка с ПЛАВНЫМ фокусом (S4.2, U4): fractional focus даёт непрерывное
     * скольжение полосы при смене тайтла (анимация 180мс в HomeView).
     * Центры ячеек идут с постоянным шагом; масштаб — интерполяция
     * FOCUS_SCALE (|rel|=0) -> NEIGHBOUR_SCALE (|rel|=1) -> *0.95 дальше.
     * tileScale (0.9/1.0/1.1) умножает итоговый масштаб каждой ячейки
     * (масштаб тайлов из настроек, S2.4/TASK-03).
     */
    fun stripe(count: Int, focused: Float, tileScale: Float = 1.0f): List<Placement> =
        stripe(count, focused, tileScale, BASIS_W / 2f)

    /**
     * R-12: вариант с явным горизонтальным центром (Vista-стек категорий:
     * полоса тайлов смещена вправо от колонки категорий).
     */
    fun stripe(count: Int, focused: Float, tileScale: Float, centerX: Float): List<Placement> {
        require(count >= 0) { "count must be non-negative" }
        val fi = focused.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())

        // R-10: масштабы ячеек (прежняя интерполяция)
        val scales = (0 until count).map { i ->
            val rel = abs(i - fi)
            val baseScale = when {
                rel <= 1f -> FOCUS_SCALE + (NEIGHBOUR_SCALE - FOCUS_SCALE) * rel
                else -> NEIGHBOUR_SCALE * 0.95f
            }
            baseScale * tileScale
        }
        val widths = scales.map { TILE_W * it }
        val heights = scales.map { TILE_H * it }

        // R-10: центры по СМЕЖНЫМ парам. Шаг пары = максимум(старый pitch,
        // полусумма ширин пары + GAP) — наложение тайлов невозможно при любом
        // tileScale (при 1.0 пара сосед|фокус требовала 467px против шага 444).
        val pitch = TILE_W + GAP
        val centers = FloatArray(count)
        if (count > 0) {
            centers[0] = BASIS_W / 2f + (0f - fi) * pitch
            for (i in 1 until count) {
                val eff = maxOf(pitch, (widths[i - 1] + widths[i]) / 2f + GAP)
                centers[i] = centers[i - 1] + eff
            }
            // центр фокусной ячейки (интерполяция целых сеток) возвращаем на BASIS_W/2
            val lo = kotlin.math.floor(fi).toInt().coerceIn(0, count - 1)
            val hi = kotlin.math.ceil(fi).toInt().coerceIn(0, count - 1)
            val frac = fi - lo
            val focusCenter = if (lo == hi) centers[lo]
            else centers[lo] + (centers[hi] - centers[lo]) * frac
            val delta = centerX - focusCenter
            for (i in centers.indices) centers[i] += delta
        }

        return (0 until count).map { i ->
            val w = widths[i]
            val h = heights[i]
            Placement(i, centers[i] - w / 2f, STRIPE_TOP + (TILE_H - h) / 2f, w, h, scales[i])
        }
    }

    private fun abs(v: Int): Int = if (v < 0) -v else v
}
