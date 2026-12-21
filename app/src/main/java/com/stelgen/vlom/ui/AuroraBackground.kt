package com.stelgen.vlom.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import com.stelgen.vlom.shell.SkinBitmaps

/**
 * R-9 Aurora: живой фон в стиле Vista MCE из оригинальных слоёв ehres
 * (type10_COMMON.BACKGROUND.*). Базовый градиент NEWGRAD/GRAD2; поверх —
 * медленно дрейфующие стеклянные шарды (SHARD*) и «дышащее» северное
 * сияние (LAYER3/LAYER4 в режиме SCREEN) со световым лучом LITESHARD.
 *
 * Анимация — ValueAnimator ~24fps через invalidateSelf; старт/пауза по
 * setVisible (Drawable получает колбэк от View) — вне экрана ни кадра.
 * Все ресурсы — оригинальные скин-битмапы; отсутствие ассета деградирует
 * в статический градиент (фолбэк без красок).
 */
@Suppress("DEPRECATION")
class AuroraBackground(context: Context, theme: String) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()

    private val skins = SkinBitmaps(context, theme)

    private val gradBase = skins.get("type10_COMMON.BACKGROUND.NEWGRAD.PNG.png")
        ?: skins.get("type10_COMMON.BACKGROUND.PNG.png")
    private val auroraA = skins.get("type10_COMMON.BACKGROUND.LAYER3.PNG.png")
    private val auroraB = skins.get("type10_COMMON.BACKGROUND.LAYER4.PNG.png")
    private val shardA = skins.get("type10_COMMON.BACKGROUND.SHARDA2.PNG.png")
    private val shardB = skins.get("type10_COMMON.BACKGROUND.SHARDB3.PNG.png")
    private val lite = skins.get("type10_COMMON.BACKGROUND.LITESHARD.PNG.png")

    private var t = 0f // фаза 0..1 (цикл 24с)
    private var w = 0
    private var h = 0

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = AURORA_CYCLE_MS
        interpolator = LinearInterpolator()
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            t = it.animatedValue as Float
            invalidateSelf()
        }
        start()
    }

    override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        if (visible) animator.resume() else animator.pause()
        return super.setVisible(visible, restart)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (w != b.width() || h != b.height()) {
            w = b.width()
            h = b.height()
        }
        if (w <= 0 || h <= 0) return

        // 1. База: оригинальный градиент + мягкое сияние ядра
        gradBase?.let {
            matrix.reset()
            matrix.setScale(w / it.width.toFloat(), h / it.height.toFloat())
            canvas.drawBitmap(it, matrix, paint)
        } ?: run {
            paint.shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                0xFF0B3D91.toInt(), 0xFF06142E.toInt(), Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null
        }

        // 2. Северное сияние: два ленточных слоя в SCREEN, дрейф + пульс альфы
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        drift(canvas, auroraA, phase = 0.0f, periodFrac = 1.7f, baseAlpha = 0.34f, breathe = 0.30f, yFrac = 0.05f, scaleY = 0.55f)
        drift(canvas, auroraB, phase = 0.5f, periodFrac = 1.25f, baseAlpha = 0.26f, breathe = 0.34f, yFrac = 0.18f, scaleY = 0.40f)

        // 3. Стеклянные шарды: крупные плоскости, медленный пассивный дрейф
        paint.xfermode = null
        drift(canvas, shardA, phase = 0.25f, periodFrac = 2.4f, baseAlpha = 0.16f, breathe = 0.06f, yFrac = -0.10f, scaleY = 1.0f, additive = false)
        drift(canvas, shardB, phase = 0.75f, periodFrac = 1.9f, baseAlpha = 0.12f, breathe = 0.06f, yFrac = 0.22f, scaleY = 1.0f, additive = false)

        // 4. Световой луч: одиночный LITESHARD-свип слева направо (блеск стекла)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        lite?.let {
            val lw = w * 1.1f
            val sweep = -lw + (w + 2 * lw) * sweepPhase(t)
            matrix.reset()
            matrix.setScale(lw / it.width, h * 1.4f / it.height)
            matrix.postTranslate(sweep, -h * 0.2f)
            paint.alpha = (255 * (0.22f + 0.10f * kotlin.math.sin(TWO_PI * t))).toInt().coerceIn(0, 255)
            canvas.drawBitmap(it, matrix, paint)
        }
        paint.xfermode = null
        paint.alpha = 255
    }

    /** Тлеющее сияние: альфа = базовая + дышащая синусоидальная компонента. */
    private fun breathe(baseAlpha: Float, breathe: Float, t: Float, phase: Float): Int =
        (255 * (baseAlpha + breathe * kotlin.math.sin(TWO_PI * (t + phase))))
            .toInt().coerceIn(0, 255)

    /** Горизонтальный дрейф слоя с заворотом (bitmap шире экрана идёт по кругу). */
    private fun drift(
        canvas: Canvas,
        bmp: Bitmap?,
        phase: Float,
        periodFrac: Float,
        baseAlpha: Float,
        breathe: Float,
        yFrac: Float,
        scaleY: Float,
        additive: Boolean = true,
    ) {
        if (bmp == null) return
        val bw = w * 1.6f
        val bh = h * scaleY
        val x0 = if (additive) {
            -bw * 0.2f + (t * periodFrac % 1f) * bw * 0.4f
        } else {
            -bw * 0.3f + (t * periodFrac % 1f) * bw * 0.6f
        }
        matrix.reset()
        matrix.setScale(bw / bmp.width, bh / bmp.height)
        matrix.postTranslate(x0, h * yFrac)
        paint.alpha = breathe(baseAlpha, breathe, t, phase)
        canvas.drawBitmap(bmp, matrix, paint)
    }

    /** Фаза луча 0..1 с ease для «дыхания» скорости (лёгкое ускорение в центре). */
    private fun sweepPhase(t: Float): Float {
        val u = t % 1f
        return if (u < 0.5f) 2f * u * u else 1f - 2f * (1f - u) * (1f - u)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(cf: android.graphics.ColorFilter?) = Unit
    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT

    companion object {
        private const val AURORA_CYCLE_MS = 24_000L
        private const val TWO_PI = (2.0 * Math.PI).toFloat()
    }
}