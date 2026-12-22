package com.stelgen.vlom.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.stelgen.vlom.mcml.anim.PageTransition
import com.stelgen.vlom.mcml.anim.TransitionType
import com.stelgen.vlom.mcml.anim.VistaMotion
import com.stelgen.vlom.mcml.render.DesignScale
import com.stelgen.vlom.shell.AppRepository
import com.stelgen.vlom.shell.HomeCategories
import com.stelgen.vlom.shell.HomeLayout
import com.stelgen.vlom.shell.HomeTile
import com.stelgen.vlom.shell.SkinBitmaps
import com.stelgen.vlom.shell.SkinCatalog
import com.stelgen.vlom.shell.ThemeManager
import com.stelgen.vlom.shell.TileIconProvider
import com.stelgen.vlom.shell.TileSettings
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap

/**
 * S2.1: старт-скрин / home-сетка Vista MCE — горизонтальная полоса тайтлов.
 * Порядок/состав тайтлов — из TileSettings (S2.2, SharedPreferences),
 * приложения запускаются через AppRepository (S2.3), темы — ThemeManager (S4.3).
 */
class HomeView(
    context: Context,
    private val settings: TileSettings,
    private val onTileActivated: (HomeTile) -> Unit = {},
) : View(context) {

    @Suppress("unused")
    constructor(context: Context, attrs: android.util.AttributeSet?) : this(context)

    @Suppress("unused")
    constructor(context: Context) : this(context, com.stelgen.vlom.shell.TileSettings())

    private val visible: List<HomeTile> = settings.visible
    // R-12: Vista-стек категорий (демо PpDe5JZOYCo, кадры 6-9s)
    private val categories: List<HomeCategories.Category> = HomeCategories.groups(settings.visible)
    private var categoryIndex: Int = 0
    // анимация смены категории (вертикальный съезд полосы + dim)
    private var catFrom = 0f
    private var catTo = 0f
    private var catAnimStart = 0L
    private var focusedIndex: Int = 0
    // S5.x: сенсорный ввод — точка нажатия ACTION_DOWN
    private var touchDownX = 0f
    private var touchDownY = 0f
    // интро-звук проигрывается один раз при первом вхождении в окно
    private var introPlayed = false

    // S4.2 (U4): анимации — плавный слайд полосы + вход старт-скрина
    private var focusFrom = 0f
    private var focusTo = 0f
    private var focusAnimStart = 0L
    private var entryStart = 0L
    // V11: выход с тайла (page-leave перед запуском)
    private var exitStart = 0L
    private var exitTile: HomeTile? = null
    private val exitTransition =
        PageTransition(TransitionType.LEAVE, durationMs = VistaMotion.PAGE_MS)
    private val theme = ThemeManager.current(context).id
    private val icons = TileIconProvider(context)
    private val skins = SkinBitmaps(context, theme)
    private val bgRect = RectF()
    private val tileRect = RectF()
    private val innerRect = RectF()
    private val scale = DesignScale()
    private val palette = ThemeManager.palette(context)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val font = FontLoader.get(context)

    private val sounds = SoundEngine(context)
    private val apps = AppRepository(context)

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        sounds.loadAll()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // V12: интро-звук один раз при первом показе старт-экрана
        if (!introPlayed) {
            introPlayed = true
            sounds.playIntro()
        }
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)
        entryStart = System.currentTimeMillis()
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        sounds.release()
        super.onDetachedFromWindow()
    }

    /** V2: звук ухода со страницы (Назад). */
    fun playPageLeave() {
        sounds.play(SoundMap.UiEvent.PAGE_LEAVE)
    }

    private fun currentCategory(): HomeCategories.Category =
        categories.getOrNull(categoryIndex) ?: HomeCategories.Category("", emptyList())

    private fun animateCategoryTo(target: Int) {
        if (target !in categories.indices || target == categoryIndex) return
        catFrom = categoryIndex.toFloat()
        catTo = target.toFloat()
        catAnimStart = System.currentTimeMillis()
        categoryIndex = target
        focusedIndex = 0
        focusFrom = 0f
        focusTo = 0f
        onStripeMoved()
        postInvalidateOnAnimation()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val cat = currentCategory()
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (focusedIndex > 0) {
                animateFocusTo(focusedIndex - 1)
                onStripeMoved()
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (focusedIndex < cat.size - 1) {
                animateFocusTo(focusedIndex + 1)
                onStripeMoved()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                animateCategoryTo(categoryIndex - 1)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                animateCategoryTo(categoryIndex + 1)
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                val tile = cat.tiles.getOrNull(focusedIndex) ?: return true
                activate(tile)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (visible.isEmpty()) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.x
                touchDownY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
                val dir = HomeTouch.swipeDirection(touchDownX, event.x, touchDownY, event.y, slop)
                when (dir) {
                    1 -> if (focusedIndex < currentCategory().size - 1) {
                        animateFocusTo(focusedIndex + 1)
                        onStripeMoved()
                    }
                    -1 -> if (focusedIndex > 0) {
                        animateFocusTo(focusedIndex - 1)
                        onStripeMoved()
                    }
                    2 -> animateCategoryTo(categoryIndex - 1)   // свайп вверх — категория выше
                    -2 -> animateCategoryTo(categoryIndex + 1)  // свайп вниз — категория ниже
                    else -> {
                        val factor = scale.factor(width, height)
                        val dx = scale.offsetX(width, factor).toFloat()
                        val dy = scale.offsetY(height, factor).toFloat()
                        val map = HomeTouch.buildHitMap(
                            HomeLayout.stripe(currentCategory().size, focusedIndex.toFloat(), ThemeManager.tileScale(context)),
                            factor,
                            dx,
                            dy,
                        )
                        val index = HomeTouch.hitTile(map, event.x, event.y)
                        if (index == focusedIndex) {
                            currentCategory().tiles.getOrNull(index!!)?.let { activate(it) }
                        } else if (index != null) {
                            animateFocusTo(index)
                            onStripeMoved()
                        }
                    }
                }
                return true
            }
        }
        return true
    }

    private fun animateFocusTo(target: Int) {
        focusFrom = focusTo
        focusTo = target.toFloat()
        focusAnimStart = System.currentTimeMillis()
        focusedIndex = target
        postInvalidateOnAnimation()
    }

    private fun onStripeMoved() {
        sounds.play(SoundMap.UiEvent.FOCUS_CHANGED)
        invalidate()
    }

    private fun activate(tile: HomeTile) {
        sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
        if (exitTile != null) return // выход уже в_progress
        exitTile = tile
        exitStart = System.currentTimeMillis()
        postInvalidateOnAnimation()
    }

    private fun launchTile(tile: HomeTile) {
        when {
            tile.isWebTile -> {
                // S3.3: веб-тайтл — встроенный браузер
                context.startActivity(
                    android.content.Intent(context, WebActivity::class.java)
                        .putExtra(WebActivity.EXTRA_URL, tile.webUrl)
                )
            }
            tile.isAppTile -> {
                if (!apps.launch(tile)) {
                    Log.w(TAG, "app launch failed: ${tile.id}")
                }
            }
            else -> onTileActivated(tile) // встроенный тайтл: внутренний экран
        }
    }

    // Анимация полосы: пересборка placements каждый кадр (маленький список,-count<20).
    // Кэширование отложено до профилирования (S5.1 на устройстве).
    @android.annotation.SuppressLint("DrawAllocation")
    override fun onDraw(canvas: Canvas) {
        val w = width
        val h = height
        val factor = scale.factor(w, h)
        val dx = scale.offsetX(w, factor).toFloat()
        val dy = scale.offsetY(h, factor).toFloat()

        // V11: выход с тайла (page-leave перед запуском)
        if (exitTile != null) {
            val el = System.currentTimeMillis() - exitStart
            val f = exitTransition.frame(el)
            canvas.save()
            canvas.translate(f.offset * scale.basisWidth * factor, 0f)
            val layer = canvas.saveLayerAlpha(0f, 0f, w.toFloat(), h.toFloat(),
                (f.alpha.coerceIn(0f, 1f) * 255).toInt())
            drawHomeContent(canvas, w, h, factor, dx, dy, skipEntry = true)
            canvas.restoreToCount(layer)
            canvas.restore()
            if (el >= exitTransition.durationMs) {
                launchTile(exitTile!!)
                exitTile = null
            } else {
                postInvalidateOnAnimation()
            }
            return
        }

        drawHomeContent(canvas, w, h, factor, dx, dy, skipEntry = false)
    }

    private fun drawHomeContent(
        canvas: Canvas,
        w: Int,
        h: Int,
        factor: Float,
        dx: Float,
        dy: Float,
        skipEntry: Boolean,
    ) {
        // фон темы (S4.3): градиент из палитры
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            palette.backgroundTop, palette.backgroundBottom, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        // S4.1: оригинальный фон ehres (COMMON.BACKGROUND) поверх палитры
        skins.get(SkinCatalog.homeBackground)?.let { bg ->
            bgRect.set(0f, 0f, w.toFloat(), h.toFloat())
            canvas.drawBitmap(bg, null, bgRect, paint)
        }

        canvas.save()

        // S4.2: плавный слайд полосы (180мс, easeOutCubic)
        val t = ((System.currentTimeMillis() - focusAnimStart).toFloat() / FOCUS_ANIM_MS).coerceIn(0f, 1f)
        val ease = 1f - (1f - t) * (1f - t) * (1f - t)
        val focusCurrent = focusFrom + (focusTo - focusFrom) * ease
        if (t < 1f) postInvalidateOnAnimation()

        // R-12: анимация смены категории (вертикальный съезд, 220мс, easeOutCubic)
        val catEl = System.currentTimeMillis() - catAnimStart
        val catT = (catEl.toFloat() / CAT_ANIM_MS).coerceIn(0f, 1f)
        val catEase = VistaMotion.easeOutCubic(catT)
        val slide = (1f - catEase) * 90f
        if (catT < 1f) postInvalidateOnAnimation()

        val cat = currentCategory()
        val placements = HomeLayout.stripe(
            cat.size,
            focusCurrent.coerceIn(0f, (cat.size - 1).coerceAtLeast(0).toFloat()),
            ThemeManager.tileScale(context),
            STRIPE_CENTER_X,
        )

        canvas.translate(dx, dy)
        canvas.scale(factor, factor)

        // R-12: вертикальный watermark "start" слева (как в демо, кадр 8-9s)
        paint.color = palette.text
        paint.alpha = 46
        paint.typeface = FontLoader.get(context, FontLoader.Style.SEMIBOLD)
        paint.textSize = 120f
        paint.textAlign = Paint.Align.LEFT
        canvas.save()
        canvas.rotate(-90f, 48f, 620f)
        canvas.drawText("start", -560f, 620f, paint)
        canvas.restore()
        paint.alpha = 255

        // R-12: колонка категорий Vista (вертикальный стек, кадр f_0007/f_0008)
        paint.typeface = font
        paint.textAlign = Paint.Align.LEFT
        categories.forEachIndexed { i, category ->
            val focused = i == categoryIndex
            paint.textSize = if (focused) 44f else 36f
            paint.color = palette.text
            paint.alpha = if (focused) 255 else 90
            canvas.drawText(category.label, 72f, 260f + i * 92f, paint)
        }
        paint.alpha = 255

        // R-8: каскадный старт в духе MCE — тайлы влетают слева направо
        // (задержка START_STAGGER_MS на индекс, влёт START_TILE_MS, easeOutCubic)
        val entryEl = System.currentTimeMillis() - entryStart
        val entryActive = !skipEntry && entryEl < VistaMotion.START_TOTAL_MS

        placements.forEach { p ->
            val tile = cat.tiles.getOrNull(p.index) ?: return@forEach
            if (entryActive) {
                val delay = p.index * VistaMotion.START_STAGGER_MS
                if (entryEl < delay) return@forEach // тайл ещё не появился
                val te = ((entryEl - delay).toFloat() / VistaMotion.START_TILE_MS).coerceIn(0f, 1f)
                val enter = VistaMotion.easeOutCubic(te)
                canvas.save()
                canvas.translate((1f - enter) * 220f, 0f)
                paint.alpha = (enter * 255f).toInt().coerceIn(0, 255)
                drawTile(canvas, tile, p, p.index == focusedIndex)
                paint.alpha = 255
                canvas.restore()
            } else if (catT < 1f) {
                // R-12: съезд полосы при смене категории
                canvas.save()
                canvas.translate(0f, slide)
                paint.alpha = (catEase * 255f).toInt().coerceIn(0, 255)
                drawTile(canvas, tile, p, p.index == focusedIndex)
                paint.alpha = 255
                canvas.restore()
            } else {
                drawTile(canvas, tile, p, p.index == focusedIndex)
            }
        }
        if (entryActive) postInvalidateOnAnimation()
        canvas.restore()
    }

    private fun drawTile(canvas: Canvas, tile: HomeTile, p: HomeLayout.Placement, focused: Boolean) {
        val rect = tileRect
        rect.set(p.x, p.y, p.x + p.width, p.y + p.height)
        val skin = SkinCatalog.forTile(tile, theme)

        if (focused) {
            // R-8: корпус композитный — фокус = стекло (QUICKLINK.BACKGROUND 258x145)
            // ПЛЮС контент-слой (QUICKLINK.<N>.FOCUS 258x145). Раньше рисовался только
            // один из них — отсюда «пустое стекло» (причина жалобы на v0.5.0).
            skins.get(SkinCatalog.focusBackground)?.let {
                canvas.drawBitmap(it, null, rect, paint)
            }
            val content = skin?.focus?.let { skins.get(it) }
            if (content != null) {
                canvas.drawBitmap(content, null, rect, paint)
                if (!tile.builtIn) {
                    // app/web-тайтл: иконка APK по центру + русская подпись
                    icons.iconFor(tile)?.let { d ->
                        val size = 96f
                        d.setBounds(
                            (rect.centerX() - size / 2f).toInt(),
                            (rect.centerY() - size / 2f).toInt(),
                            (rect.centerX() + size / 2f).toInt(),
                            (rect.centerY() + size / 2f).toInt(),
                        )
                        d.draw(canvas)
                    }
                    drawLabel(canvas, tile.label, rect.centerX(), rect.bottom - 34f, 26f)
                }
                return
            }
            // нет FOCUS-слоя (Frigate/Погода/приложения): контент — NOFOCUS-битмап
            // по центру стекла (~62% ширины), как Vista подкладывает для оверлей-тайтлов
            val nofocus = skin?.nofocus?.let { skins.get(it) }
            if (nofocus != null) {
                val innerW = rect.width() * 0.62f
                val innerH = innerW * nofocus.height / nofocus.width
                val innerTop = rect.centerY() - innerH / 2f - rect.height() * 0.04f
                innerRect.set(
                    rect.centerX() - innerW / 2f, innerTop,
                    rect.centerX() + innerW / 2f, innerTop + innerH,
                )
                canvas.drawBitmap(nofocus, null, innerRect, paint)
            } else {
                icons.iconFor(tile)?.let { d ->
                    val size = 128f
                    d.setBounds(
                        (rect.centerX() - size / 2f).toInt(),
                        (rect.centerY() - size / 2f).toInt(),
                        (rect.centerX() + size / 2f).toInt(),
                        (rect.centerY() + size / 2f).toInt(),
                    )
                    d.draw(canvas)
                }
                if (!tile.builtIn) drawLabel(canvas, tile.label, rect.centerX(), rect.bottom - 34f, 26f)
            }
            return
        }

        // не-фокус: маленькая иконка NOFOCUS (builtIn) или APK-иконка
        val iconBmp = skin?.nofocus?.let { skins.get(it) }
        if (iconBmp != null) {
            canvas.drawBitmap(iconBmp, null, rect, paint)
        } else {
            paint.style = Paint.Style.FILL
            paint.color = palette.accent
            paint.alpha = 170
            canvas.drawRoundRect(rect, 10f, 10f, paint)
            paint.alpha = 255
            icons.iconFor(tile)?.let { d ->
                val size = p.height * 0.45f
                d.setBounds(
                    (rect.centerX() - size / 2f).toInt(),
                    (rect.centerY() - size / 2f).toInt(),
                    (rect.centerX() + size / 2f).toInt(),
                    (rect.centerY() + size / 2f).toInt(),
                )
                d.draw(canvas)
            }
            drawLabel(canvas, tile.label, rect.centerX(), rect.bottom - 30f, 24f)
        }
    }

    private fun drawLabel(canvas: Canvas, text: String, cx: Float, cy: Float, size: Float) {
        paint.color = palette.text
        paint.alpha = 255
        paint.typeface = font
        paint.textSize = size
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(text, cx, cy, paint)
    }

    companion object {
        private const val TAG = "HomeView"
        private val FOCUS_ANIM_MS = VistaMotion.STRIPE_MS
        private const val CAT_ANIM_MS = 220L
        // R-12: центр полосы тайлов смещён вправо от колонки категорий (кадр f_0008)
        private const val STRIPE_CENTER_X = 900f
    }
}
