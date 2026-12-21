package com.stelgen.vlom.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.stelgen.vlom.shell.SkinBitmaps
import com.stelgen.vlom.shell.SectionTints
import com.stelgen.vlom.shell.ThemeManager

/**
 * R-10.2: стартовая анимация в духе Vista MCE — оригинальный shell на старте
 * показывает вращающийся стеклянный орб (лезвия сходятся в логотип) и
 * всплывающий тайтл со свипом блеска, под джингл запуска (звук играет
 * McmlStartView под оверлеем).
 *
 * Реализация: Canvas — два встречно вращающихся шарда из скина (SHARDA2/
 * GOODSHARD) вокруг центра + мягкое кольцо сияния; тайтл «влетает» по
 * каскадной кривой (DecelerateInterpolator), поверх — узкая полоса
 * LITESHARD со свипом (клип по тайтлу). Полная последовательность
 * ~2.6с, затем затухание 400мс и onFinished — оверлей снимается.
 * Любая клавиша/тап — мгновенный скип (не заставляем ждать).
 */
class MceStartupView(
    context: Context,
    private val onFinished: () -> Unit,
) : View(context) {

    private val skins = SkinBitmaps(context, ThemeManager.current(context).id)
    private val shardA = skins.get("type10_COMMON.BACKGROUND.SHARDA2.PNG.png")
    private val shardB = skins.get("type10_COMMON.BACKGROUND.GOODSHARD.PNG.png")
    private val lite = skins.get("type10_COMMON.BACKGROUND.LITESHARD.PNG.png")

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()

    private var t = 0f           // 0..1 вся последовательность
    private var fade = 1f        // альфа оверлея в конце
    private var done = false

    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = INTRO_MS
        interpolator = DecelerateInterpolator(0.8f)
        addUpdateListener {
            t = it.animatedValue as Float
            invalidate()
            if (t >= 1f && !done) {
                done = true
                // затухание оверлея
                val fadeAnim = ValueAnimator.ofFloat(1f, 0f).apply {
                    duration = FADE_MS
                    addUpdateListener { a ->
                        fade = a.animatedValue as Float
                        invalidate()
                    }
                    addListener(onAnimationEndListener())
                }
                fadeAnim.start()
            }
        }
    }

    private fun onAnimationEndListener() = object : android.animation.Animator.AnimatorListener {
        override fun onAnimationEnd(a: android.animation.Animator) = finish()
        override fun onAnimationStart(a: android.animation.Animator) = Unit
        override fun onAnimationCancel(a: android.animation.Animator) = finish()
        override fun onAnimationRepeat(a: android.animation.Animator) = Unit
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        background = MceStyle.aurora(this, section = SectionTints.HOME)
        anim.start()
    }

    /** Мгновенный скип (клавиша/тап). */
    fun skip() = finish()

    private fun finish() {
        if (fade <= 0f && done) return
        done = true
        fade = 0f
        onFinished()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestFocus()
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        if (anim.isRunning) anim.cancel()
        super.onDetachedFromWindow()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        skip()
        return true
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        if (event?.action == MotionEvent.ACTION_DOWN) {
            skip()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.alpha = (255 * fade).toInt().coerceIn(0, 255)

        // 1. Орб: встречно вращающиеся стеклянные шарды вокруг центра
        val cx = w / 2f
        val cy = h * 0.42f
        drawOrb(canvas, shardA, cx, cy, size = minOf(w, h) * 0.62f, angle = 360f * t, alpha = 0.9f)
        drawOrb(canvas, shardB, cx, cy, size = minOf(w, h) * 0.44f, angle = -300f * t - 40f, alpha = 0.8f)

        // 2. Тайтл: влёт (трансляция + альфа) + свип блеска по тексту
        val titleAlpha = ((t - TITLE_START) / (TITLE_IN - TITLE_START)).coerceIn(0f, 1f)
        if (titleAlpha > 0f) {
            val rise = (1f - titleAlpha) * h * 0.08f
            val ty = h * 0.74f + rise
            paint.alpha = (255 * titleAlpha * fade).toInt().coerceIn(0, 255)
            paint.color = 0xFFFFFFFF.toInt()
            val tf = FontLoader.get(context, FontLoader.Style.SEMIBOLD)
            val textSizePx = h * 0.055f
            paint.typeface = tf
            paint.textSize = textSizePx
            val pm = context.packageManager
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(context.packageName, 0)).toString()
            } catch (e: Exception) {
                context.getString(context.applicationInfo.labelRes)
            }
            val tw = paint.measureText(label)
            val tx = cx - tw / 2f
            canvas.drawText(label, tx, ty, paint)
            // свип LITESHARD по тайтлу (клип)
            lite?.let {
                val bandX = tx - tw + (3 * tw) * t
                val save = canvas.save()
                canvas.clipRect(tx - textSizePx, ty - textSizePx * 1.4f, tx + tw + textSizePx, ty + textSizePx * 0.4f)
                matrix.reset()
                matrix.setScale(textSizePx * 2f / it.width, h * 0.16f / it.height)
                matrix.postTranslate(bandX, ty - h * 0.08f)
                paint.alpha = (255 * titleAlpha * fade * 0.55f).toInt().coerceIn(0, 255)
                canvas.drawBitmap(it, matrix, paint)
                canvas.restoreToCount(save)
            }
        }
        paint.alpha = (255 * fade).toInt().coerceIn(0, 255)
    }

    private fun drawOrb(canvas: Canvas, bmp: Bitmap?, cx: Float, cy: Float, size: Float, angle: Float, alpha: Float) {
        if (bmp == null) return
        matrix.reset()
        val s = size / maxOf(bmp.width, bmp.height)
        matrix.setScale(s, s)
        matrix.postTranslate(-size / 2f, -size / 2f)
        matrix.postRotate(angle)
        matrix.postTranslate(cx, cy)
        paint.alpha = (255 * alpha * fade).toInt().coerceIn(0, 255)
        canvas.drawBitmap(bmp, matrix, paint)
    }

    companion object {
        private const val INTRO_MS = 2600L
        private const val FADE_MS = 400L
        private const val TITLE_START = 0.25f
        private const val TITLE_IN = 0.55f
    }
}
