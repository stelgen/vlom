package com.stelgen.vlom.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin

/**
 * R-11.2: стартовая анимация в дизайн-языке Windows VISTA Media Center
 * (исследование R-11.0: Windows Aero — стекло, полупрозрачность, свечение;
 * Vista MCE — тёмный сине-бирюзовый фон и зелёный стеклянный орб «Green
 * Button»; шрифт Segoe UI-подобный, спокойные световые полосы).
 *
 * Сцена (всё рисуется от границ view — ЛЮБОЕ соотношение сторон):
 *   1. Фон: глубокий сине-стальной вертикальный градиент + мягкое бирюзовое
 *      свечение сверху, диагональные световые полосы медленно плывут.
 *   2. ОРБ: зелёный стеклянный шар формируется из свечения (scale-in),
 *      два дуговых блика вращаются встречно (стекло), вокруг — пульс-кольца,
 *      орбитальные блики-точки.
 *   3. Тайтл: всплывает с glow (shadowLayer) + световой свип по тексту.
 *   4. Финал: весь оверлей растворяется (400мс), снимается с окна.
 *
 * R-11.1 (надёжность завершения — корень бага «застревает на старте»):
 *   - onFinished() вызывается РОВНО ОДИН РАЗ из onAnimationEnd главного
 *     аниматора и из фейлсейфа по времени (guardeed флагом removed);
 *     прежний баг: ранний `return` в finish() при fade==0 съедал callback.
 *   - defaultFocusHighlightEnabled = false — системная жёлтая рамка фокуса
 *     больше не рисуется вокруг оверлея.
 *   - Любая клавиша/тап — скип; после снятия оверлей ввод не перехватывает.
 */
class MceStartupView(
    context: Context,
    private val onFinished: () -> Unit,
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f          // 0..1 — основная фаза
    private var fade = 1f       // 1..0 — фаза растворения
    private var removed = false

    private val handler = Handler(Looper.getMainLooper())
    private val failsafe = Runnable { removeNow() }

    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = INTRO_MS
        interpolator = LinearInterpolator()
        addUpdateListener { a ->
            t = a.animatedValue as Float
            invalidate()
        }
        addListener(object : AnimatorListenerAdapter() {
            private var ended = false
            override fun onAnimationEnd(animation: Animator) {
                if (ended) return
                ended = true
                startFadeOut()
            }
        })
    }

    private val fadeAnim = ValueAnimator.ofFloat(1f, 0f).apply {
        duration = FADE_MS
        interpolator = LinearInterpolator()
        addUpdateListener { a ->
            fade = a.animatedValue as Float
            invalidate()
        }
        addListener(object : AnimatorListenerAdapter() {
            private var ended = false
            override fun onAnimationEnd(animation: Animator) {
                if (ended) return
                ended = true
                removeNow()
            }
        })
    }

    init {
        // R-11.1: фокус нужен только для перехвата клавиш; системную жёлтую
        // рамку фокуса (скриншот bug-репорта) отключаем
        isFocusable = true
        isFocusableInTouchMode = true
        defaultFocusHighlightEnabled = false
        setBackgroundColor(BG_FALLBACK)
        anim.start()
        // фейлсейф: даже если колбэки аниматора не сработают (любая системная
        // аномалия) — оверлей обязан уйти с экрана
        handler.postDelayed(failsafe, INTRO_MS + FADE_MS + FAILSAFE_MARGIN_MS)
    }

    /** Скип по клавише/тапу. */
    fun skip() = startFadeOut()

    private fun startFadeOut() {
        if (removed || fadeAnim.isStarted) return
        anim.cancel()
        fadeAnim.start()
    }

    /** Единственная точка снятия оверлея: ровно один раз. */
    private fun removeNow() {
        if (removed) return
        removed = true
        handler.removeCallbacks(failsafe)
        if (anim.isStarted) anim.cancel()
        if (fadeAnim.isStarted) fadeAnim.cancel()
        onFinished()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestFocus()
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(failsafe)
        super.onDetachedFromWindow()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (removed) return super.onKeyDown(keyCode, event)
        skip()
        return true
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        if (removed) return super.onTouchEvent(event)
        if (event?.action == MotionEvent.ACTION_DOWN) {
            skip()
            return true
        }
        return true
    }

    // ------------------------------------------------------------------ draw

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val fa = fade.coerceIn(0f, 1f)

        drawBackdrop(canvas, w, h, fa)
        drawStreaks(canvas, w, h, fa)
        drawOrb(canvas, w, h, fa)
        drawTitle(canvas, w, h, fa)
    }

    /** Фон: вертикальный градиент Vista (сталь-синий -> почти чёрный) + бирюзовое свечение. */
    private fun drawBackdrop(canvas: Canvas, w: Float, h: Float, fa: Float) {
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(0xFF17335E.toInt(), 0xFF081527.toInt(), 0xFF020509.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = RadialGradient(
            w * 0.5f, h * 0.34f, h * 0.75f,
            0x2E2E8B8B.toInt(), 0x002E8B8B, Shader.TileMode.CLAMP,
        )
        paint.alpha = (255 * fa).toInt().coerceIn(0, 255)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.alpha = 255
    }

    /** Диагональные световые полосы (Aero light streaks), медленный дрейф. */
    private fun drawStreaks(canvas: Canvas, w: Float, h: Float, fa: Float) {
        val bandH = h * 0.16f
        for (i in 0..2) {
            val phase = (t * 0.55f + i * 0.33f) % 1f
            val y = -bandH + (h + 2 * bandH) * phase
            paint.shader = LinearGradient(
                0f, y, w * 0.35f, y + bandH * 1.2f,
                intArrayOf(0x00FFFFFF, 0x14BFEFFF.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            paint.alpha = (255 * 0.5f * fa).toInt().coerceIn(0, 255)
            canvas.save()
            canvas.rotate(-8f, w / 2f, h / 2f)
            canvas.drawRect(-w * 0.2f, y - bandH, w * 1.2f, y + bandH, paint)
            canvas.restore()
        }
        paint.shader = null
        paint.alpha = 255
    }

    /**
     * Зелёный стеклянный орб Vista MCE: формирование из свечения (0..0.35),
     * встречные дуги-блики (стекло), пульс-кольца, орбитальные искры.
     */
    private fun drawOrb(canvas: Canvas, w: Float, h: Float, fa: Float) {
        val cx = w / 2f
        val cy = h * 0.40f
        val R = minOf(w, h) * 0.30f
        val form = ((t - 0.02f) / 0.33f).coerceIn(0f, 1f)      // появление орба
        val settle = 1f - (1f - form) * (1f - form)            // easeOut
        val pulse = 1f + 0.03f * sin(t * 6.2832f * 2f)

        // внешнее свечение (дышит вместе с формированием)
        paint.shader = RadialGradient(
            cx, cy, R * 1.9f * pulse,
            intArrayOf(0x00386B4A, 0x553FAE5A.toInt(), 0x003FAE5A),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        paint.alpha = (255 * 0.9f * settle * fa).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, R * 1.9f * pulse, paint)
        paint.shader = null

        // тело орба: стекло — тёмная зелень с ярким ядром слева-сверху
        paint.shader = RadialGradient(
            cx - R * 0.35f, cy - R * 0.4f, R * 1.6f,
            intArrayOf(0xFFB9F06A.toInt(), 0xFF3F8E3C.toInt(), 0xFF0C2E1B.toInt()),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
        )
        paint.alpha = (255 * settle * fa).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, R * settle, paint)
        paint.shader = null

        // стеклянная кромка
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = R * 0.035f
        paint.color = 0x66E8FFDC.toInt()
        paint.alpha = (255 * 0.8f * settle * fa).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, R * settle, paint)
        paint.style = Paint.Style.FILL

        // два встречных дуговых блика (стекло)
        for (k in 0..1) {
            val a0 = (if (k == 0) t * 2f * 6.2832f else -t * 1.6f * 6.2832f) + k * 2.4f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = R * 0.10f
            paint.color = 0xFFFFFFFF.toInt()
            paint.alpha = (255 * 0.30f * settle * fa).toInt().coerceIn(0, 255)
            val rect = RectF(cx - R * 0.86f, cy - R * 0.86f, cx + R * 0.86f, cy + R * 0.86f)
            canvas.drawArc(rect, Math.toDegrees(a0.toDouble()).toFloat(), 62f, false, paint)
        }
        paint.style = Paint.Style.FILL

        // пульс-кольца: расходятся на «тактах» интро
        for (k in 0..1) {
            val rp = ((t * 1.4f + k * 0.5f) % 1f)
            val rr = R * (1.05f + rp * 1.1f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = R * 0.03f * (1f - rp)
            paint.color = 0xFF4FD08A.toInt()
            paint.alpha = (255 * (1f - rp) * 0.35f * settle * fa).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, rr, paint)
        }
        paint.style = Paint.Style.FILL

        // орбитальные искры
        for (k in 0..3) {
            val ang = t * 6.2832f * (if (k % 2 == 0) 1f else -1f) + k * 1.57f
            val orbR = R * (1.25f + 0.12f * sin(t * 6.2832f + k))
            val sx = cx + orbR * cos(ang)
            val sy = cy + orbR * 0.92f * sin(ang)
            paint.shader = RadialGradient(
                sx, sy, R * 0.10f,
                0xFFD8FFB0.toInt(), 0x00D8FFB0, Shader.TileMode.CLAMP,
            )
            paint.alpha = (255 * 0.8f * settle * fa).toInt().coerceIn(0, 255)
            canvas.drawCircle(sx, sy, R * 0.10f, paint)
            paint.shader = null
        }
        paint.alpha = 255
    }

    /** Тайтл: всплывает с glow + световой свип по тексту (Segoe-подобный шрифт). */
    private fun drawTitle(canvas: Canvas, w: Float, h: Float, fa: Float) {
        val ta = ((t - 0.30f) / 0.30f).coerceIn(0f, 1f)
        if (ta <= 0f) return
        val label = appLabel()
        val tf = FontLoader.get(context, FontLoader.Style.SEMIBOLD)
        val sizePx = h * 0.052f
        paint.typeface = tf
        paint.textSize = sizePx
        paint.color = 0xFFFFFFFF.toInt()
        paint.setShadowLayer(sizePx * 0.28f, 0f, 0f, 0x934FD08A.toInt())
        val tw = paint.measureText(label)
        val tx = w / 2f - tw / 2f
        val ty = h * 0.76f + (1f - ta) * h * 0.06f
        paint.alpha = (255 * ta * fa).toInt().coerceIn(0, 255)
        canvas.drawText(label, tx, ty, paint)
        paint.setShadowLayer(0f, 0f, 0f, 0)

        // световой свип по тайтлу (клип по строке)
        val sweepX = tx - tw * 0.3f + tw * 1.6f * ((t - 0.30f) / 0.55f).coerceIn(0f, 1f)
        val save = canvas.save()
        canvas.clipRect(tx - sizePx * 0.2f, ty - sizePx * 1.15f, tx + tw + sizePx * 0.2f, ty + sizePx * 0.35f)
        paint.shader = LinearGradient(
            sweepX - tw * 0.25f, 0f, sweepX + tw * 0.25f, 0f,
            intArrayOf(0x00FFFFFF, 0x59E9FFF4.toInt(), 0x00FFFFFF),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        paint.alpha = (255 * 0.9f * ta * fa).toInt().coerceIn(0, 255)
        canvas.drawRect(tx - sizePx, ty - sizePx * 1.3f, tx + tw + sizePx, ty + sizePx * 0.5f, paint)
        paint.shader = null
        canvas.restoreToCount(save)
        paint.alpha = 255
    }

    private fun appLabel(): String = try {
        context.packageManager
            .getApplicationLabel(context.packageManager.getApplicationInfo(context.packageName, 0))
            .toString()
    } catch (e: Exception) {
        "VLOM launcher"
    }

    companion object {
        private const val INTRO_MS = 3200L
        private const val FADE_MS = 450L
        private const val FAILSAFE_MARGIN_MS = 1500L
        private const val BG_FALLBACK = 0xFF0A1B33.toInt()
    }
}
