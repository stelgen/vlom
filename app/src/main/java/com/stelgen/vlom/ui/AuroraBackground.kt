package com.stelgen.vlom.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import com.stelgen.vlom.shell.SkinBitmaps

/**
 * R-9/R-10.3 Aurora: живой фон в стиле Vista MCE из оригинальных слоёв ehres.
 *
 * R-10.3 (бесшовность): каждый дрейфующий слой — marquee-петля: битмап
 * рисуется в двух позициях (x и x - span), потому стык при «перевороте»
 * периода невозможен; альфа дышит синусом (тоже непрерывно). Световой
 * луч — ping-pong sweep (скорость меняется плавно, направление реверс —
 * рывка нет). Добавлены шарды SHARDA1/SHARDA3/SHARDB1 — больше стекла.
 *
 * R-10.4 (оттенок раздела): необязательный мягкий аргб-мист в конце draw
 * (SectionTints); null — фон единый на всех экранах.
 *
 * Анимация — ValueAnimator ~24fps через invalidateSelf; пауза вне экрана.
 * Отсутствие ассета деградирует в статический градиент.
 */
@Suppress("DEPRECATION")
class AuroraBackground(
    context: Context,
    theme: String,
    private val sectionTint: Int? = null,
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()

    private val skins = SkinBitmaps(context, theme)

    private val gradBase = skins.get("type10_COMMON.BACKGROUND.NEWGRAD.PNG.png")
        ?: skins.get("type10_COMMON.BACKGROUND.PNG.png")
    private val auroraA = skins.get("type10_COMMON.BACKGROUND.LAYER3.PNG.png")
    private val auroraB = skins.get("type10_COMMON.BACKGROUND.LAYER4.PNG.png")
    private val shardA = skins.get("type10_COMMON.BACKGROUND.SHARDA2.PNG.png")
    private val shardB = skins.get("type10_COMMON.BACKGROUND.SHARDB3.PNG.png")
    private val shardC = skins.get("type10_COMMON.BACKGROUND.SHARDA1.PNG.png")
    private val shardD = skins.get("type10_COMMON.BACKGROUND.SHARDA3.PNG.png")
    private val shardE = skins.get("type10_COMMON.BACKGROUND.SHARDB1.PNG.png")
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

        // 1. R-11.3 БАЗА: процедурный градиент Vista MCE, строится ОТ ТЕКУЩИХ
        // границ на каждом кадре — фон по-настоящему универсален (любое
        // соотношение/разрешение без «приклеивания» к формату скина).
        // Сверху — бирюзовое свечение (Aero), снизу — глубокий синий.
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                0xFF16345F.toInt(),
                0xFF0B2144.toInt(),
                0xFF05122A.toInt(),
                0xFF02060F.toInt(),
            ),
            floatArrayOf(0f, 0.42f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = RadialGradient(
            w * 0.22f, -h * 0.12f, h * 0.85f,
            0x3F2FA8C4.toInt(), 0x002FA8C4, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = RadialGradient(
            w * 0.86f, h * 1.08f, h * 0.7f,
            0x2E1F7A5C.toInt(), 0x001F7A5C, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        // Skin-градиент больше не база — очень мягкий мист поверх (преемственность
        // с оригиналом), тоже cover-fit
        gradBase?.let {
            matrix.reset()
            val scale = maxOf(w / it.width.toFloat(), h / it.height.toFloat())
            matrix.setScale(scale, scale)
            matrix.postTranslate((w - it.width * scale) / 2f, (h - it.height * scale) / 2f)
            paint.alpha = 26
            canvas.drawBitmap(it, matrix, paint)
            paint.alpha = 255
        }

        // 2. Северное сияние: ленты в SCREEN, бесшовный marquee-дрейф + пульс альфы
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        drift(canvas, auroraA, phase = 0.0f, bwFrac = 1.7f, baseAlpha = 0.34f, breathe = 0.30f, yFrac = 0.05f, scaleY = 0.55f)
        drift(canvas, auroraB, phase = 0.5f, bwFrac = 1.25f, baseAlpha = 0.26f, breathe = 0.34f, yFrac = 0.18f, scaleY = 0.40f)

        // 3. Стеклянные шарды: R-10.3 три новых слоя — глубже стекло
        paint.xfermode = null
        drift(canvas, shardA, phase = 0.25f, bwFrac = 2.4f, baseAlpha = 0.16f, breathe = 0.06f, yFrac = -0.10f, scaleY = 1.0f, additive = false)
        drift(canvas, shardB, phase = 0.75f, bwFrac = 1.9f, baseAlpha = 0.12f, breathe = 0.06f, yFrac = 0.22f, scaleY = 1.0f, additive = false)
        drift(canvas, shardC, phase = 0.10f, bwFrac = 2.8f, baseAlpha = 0.10f, breathe = 0.05f, yFrac = 0.32f, scaleY = 0.9f, additive = false)
        drift(canvas, shardD, phase = 0.60f, bwFrac = 2.1f, baseAlpha = 0.09f, breathe = 0.05f, yFrac = -0.02f, scaleY = 1.1f, additive = false)
        drift(canvas, shardE, phase = 0.40f, bwFrac = 3.0f, baseAlpha = 0.08f, breathe = 0.04f, yFrac = 0.50f, scaleY = 0.8f, additive = false)

        // 4. Световой луч: ping-pong LITESHARD-свип (блеск стекла)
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

        // 5. R-10.4: мягкий оттенок раздела (не перекрывает — лишь подкрашивает)
        sectionTint?.let { if (it != 0) {
            paint.color = it
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.color = 0xFFFFFFFF.toInt()
        } }
    }

    /** Тлеющее сияние: альфа = базовая + дышащая синусоидальная компонента. */
    private fun breatheAlpha(baseAlpha: Float, breathe: Float, t: Float, phase: Float): Int =
        (255 * (baseAlpha + breathe * kotlin.math.sin(TWO_PI * (t + phase))))
            .toInt().coerceIn(0, 255)

    /**
     * R-10.3: бесшовный marquee-дрейф. Две копии слоя со сдвигом ровно bw
     * (x и x - bw), ход x0 = -bw + frac*bw — окно покрытия скользит, стык
     * копий всегда закрыт; при замыкании периода x0 = -bw идентично x0 = 0.
     * Разная bwFrac даёт слоям разную скорость (px/s = bw / 24с).
     */
    private fun drift(
        canvas: Canvas,
        bmp: Bitmap?,
        phase: Float,
        bwFrac: Float,
        baseAlpha: Float,
        breathe: Float,
        yFrac: Float,
        scaleY: Float,
        additive: Boolean = true,
    ) {
        if (bmp == null) return
        val bw = w * bwFrac
        val bh = h * scaleY
        val frac = (t + phase) % 1f
        val x0 = -bw + frac * bw
        paint.alpha = breatheAlpha(baseAlpha, breathe, t, phase)
        // R-11.3 FIX: копии на x0 и x0 + bw (раньше k * -bw — при frac < 1/bwFrac
        // правая часть экрана оставалась без слоя: фон «мигал»/выглядел приклеенным)
        for (k in 0..1) {
            matrix.reset()
            matrix.setScale(bw / bmp.width, bh / bmp.height)
            matrix.postTranslate(x0 + k * bw, h * yFrac)
            canvas.drawBitmap(bmp, matrix, paint)
        }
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
