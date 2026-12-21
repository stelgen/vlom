package com.stelgen.vlom.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.stelgen.vlom.mcml.McmlParser
import com.stelgen.vlom.mcml.StartMenuPageBuilder
import com.stelgen.vlom.mcml.anim.PageTransition
import com.stelgen.vlom.mcml.anim.TransitionType
import com.stelgen.vlom.mcml.anim.VistaMotion
import com.stelgen.vlom.mcml.render.DesignScale
import com.stelgen.vlom.mcml.render.FocusModel
import com.stelgen.vlom.mcml.render.McmlRenderer
import com.stelgen.vlom.mcml.render.RenderNode
import com.stelgen.vlom.mcml.render.RenderNodeBuilder
import com.stelgen.vlom.shell.AppRepository
import com.stelgen.vlom.shell.HomeLayout
import com.stelgen.vlom.shell.HomeTile
import com.stelgen.vlom.shell.SkinBitmaps
import com.stelgen.vlom.shell.ThemeManager
import com.stelgen.vlom.shell.TileIconProvider
import com.stelgen.vlom.shell.TileSettings
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap

/**
 * R-4: старт-экран на MCML-движке (интерпретатор MCML + Canvas) вместо
 * ручной отрисовки HomeView.
 *
 * Конвейер: StartMenuPageBuilder (TileSettings -> MCML-страница) -> McmlParser ->
 * RenderNodeBuilder -> FocusModel (D-pad) -> McmlRenderer (живая раскладка стрипа
 * HomeLayout, композит QUICKLINK 1:1, каскадный старт VistaMotion, звуки SoundEngine).
 * Геометрия/анимации/звуки — те же, что в HomeView (parity v0.6.0); страница и её
 * узлы теперь описаны языком MCML и исполняются движком.
 */
class McmlStartView(
    context: Context,
    settings: TileSettings,
    private val onTileActivated: (HomeTile) -> Unit = {},
) : View(context) {

    @Suppress("unused")
    constructor(context: Context, attrs: android.util.AttributeSet?) : this(context, TileSettings())

    private val visible: List<HomeTile> = settings.visible
    private val theme = ThemeManager.current(context).id
    private val tileScale = ThemeManager.tileScale(context)
    private val scale = DesignScale()
    private val renderer = McmlRenderer(scale, ThemeManager.palette(context))
    private val skins = SkinBitmaps(context, theme)
    private val icons = TileIconProvider(context)
    private val apps = AppRepository(context)
    private val sounds = SoundEngine(context)
    private val font = FontLoader.get(context)
    private val fontTitle = FontLoader.get(context, FontLoader.Style.SEMIBOLD)

    private var root: RenderNode? = null
    private var focusModel: FocusModel? = null
    private val tileById: Map<String, HomeTile> = visible.associateBy { it.id }

    // сенсорный ввод — точка нажатия ACTION_DOWN (S5.x)
    private var touchDownX = 0f
    private var touchDownY = 0f

    // плавный слайд полосы (S4.2, U4) — как в HomeView
    private var focusFrom = 0f
    private var focusTo = 0f
    private var focusAnimStart = 0L

    // каскадный старт (R-8): вход старт-скрина
    private var entryStart = 0L
    private var introPlayed = false

    // выход с тайла (page-leave перед запуском, V11)
    private var exitStart = 0L
    private var exitTile: HomeTile? = null
    private val exitTransition =
        PageTransition(TransitionType.LEAVE, durationMs = VistaMotion.PAGE_MS)

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        background = MceStyle.aurora(this) // R-9: живой вистовый фон вместо статического градиента
        sounds.loadAll()
        loadPage()
    }

    /** Страница MCML собралась и готова к рендеру (иначе чёрный экран — хост обязан упасть на фолбэк). */
    var isLoaded: Boolean = false
        private set

    /** Сборка MCML-страницы старт-меню из настроек и разбор её движком. */
    private fun loadPage() {
        try {
            val xml = StartMenuPageBuilder.build(visible, theme)
            val doc = McmlParser.parse("vlom:STARTMENU", xml.byteInputStream())
            root = doc.root?.let { RenderNodeBuilder.build(it) }
            focusModel = root?.let { FocusModel(it, StartMenuPageBuilder.tileId(0)) }
            isLoaded = root != null
        } catch (e: Exception) {
            Log.w(TAG, "start page build/parse failed", e)
        }
    }

    private val assets = McmlRenderer.AssetResolver { src ->
        when {
            src.startsWith("skin:") ->
                skins.get(src.removePrefix("skin:"))?.let { BitmapDrawable(resources, it) }
            src.startsWith("app:") -> tileById[src.removePrefix("app:")]?.let { icons.iconFor(it) }
            else -> null
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        entryStart = System.currentTimeMillis()
        // V12: интро-джингл один раз на показ старт-экрана (MediaPlayer, R-8)
        if (!introPlayed) {
            introPlayed = true
            sounds.playIntro()
        }
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)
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

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val fm = focusModel ?: return super.onKeyDown(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT ->
                if (fm.focusedIndex > 0) {
                    animateFocusTo(fm.focusedIndex - 1)
                    return true
                }
            KeyEvent.KEYCODE_DPAD_RIGHT ->
                if (fm.focusedIndex < visible.size - 1) {
                    animateFocusTo(fm.focusedIndex + 1)
                    return true
                }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                visible.getOrNull(fm.focusedIndex)?.let { activate(it) }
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
                when (HomeTouch.swipeDirection(touchDownX, event.x, touchDownY, event.y, slop)) {
                    1 -> if (focusedIndex() < visible.size - 1) animateFocusTo(focusedIndex() + 1)
                    -1 -> if (focusedIndex() > 0) animateFocusTo(focusedIndex() - 1)
                    else -> {
                        val factor = scale.factor(width, height)
                        val dx = scale.offsetX(width, factor).toFloat()
                        val dy = scale.offsetY(height, factor).toFloat()
                        val map = HomeTouch.buildHitMap(
                            HomeLayout.stripe(visible.size, focusedIndex(), tileScale),
                            factor, dx, dy,
                        )
                        val index = HomeTouch.hitTile(map, event.x, event.y)
                        if (index == focusedIndex()) {
                            index?.let { visible.getOrNull(it)?.let { t -> activate(t) } }
                        } else if (index != null) {
                            animateFocusTo(index)
                        }
                    }
                }
                return true
            }
        }
        return true
    }

    private fun focusedIndex(): Int = focusModel?.focusedIndex ?: 0

    private fun animateFocusTo(target: Int) {
        focusFrom = focusTo
        focusTo = target.toFloat()
        focusAnimStart = System.currentTimeMillis()
        if (focusModel?.focusAt(target) == true) {
            sounds.play(SoundMap.UiEvent.FOCUS_CHANGED)
        }
        postInvalidateOnAnimation()
    }

    private fun activate(tile: HomeTile) {
        sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
        if (exitTile != null) return // выход уже в progress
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

    @android.annotation.SuppressLint("DrawAllocation")
    override fun onDraw(canvas: Canvas) {
        val r = root ?: return
        val w = width
        val h = height
        val now = System.currentTimeMillis()

        // плавный слайд полосы: 180мс, easeOutCubic (S4.2, U4)
        val t = ((now - focusAnimStart).toFloat() / VistaMotion.STRIPE_MS).coerceIn(0f, 1f)
        val focusCurrent = focusFrom + (focusTo - focusFrom) * VistaMotion.easeOutCubic(t)
        if (t < 1f) postInvalidateOnAnimation()

        // выход с тайла: page-leave переход, затем запуск (V11)
        val exitTileNow = exitTile
        var transition: PageTransition.Frame? = null
        if (exitTileNow != null) {
            val el = now - exitStart
            transition = exitTransition.frame(el)
            if (el >= exitTransition.durationMs) {
                launchTile(exitTileNow)
                exitTile = null
            }
        }

        // каскадный старт — не во время выхода (HomeView.skipEntry)
        val entry = if (exitTileNow == null && now - entryStart < VistaMotion.START_TOTAL_MS) {
            McmlRenderer.EntryAnim(entryStart)
        } else {
            null
        }

        renderer.draw(
            r, canvas, w, h,
            focusedId = focusModel?.focused?.id,
            transition = transition,
            stripe = McmlRenderer.StripeLayout(visible.size, focusCurrent, tileScale),
            entry = entry,
            assets = assets,
            fonts = McmlRenderer.Fonts(font, fontTitle),
            withBackdrop = false,
        )

        // R-9: плавная подпись фокусного тайла снизу (Vista): гаснет при движении,
        // выезжает на месте (как надписи экранов MCE, анимированные переводом)
        drawFocusedLabel(canvas, w, h, focusCurrent)

        if (exitTile != null) postInvalidateOnAnimation()
    }

    private fun drawFocusedLabel(canvas: Canvas, w: Int, h: Int, focusCurrent: Float) {
        if (exitTile != null) return // уход со страницы — подпись уходит со страницей
        val settled = 1f - kotlin.math.abs(focusCurrent - kotlin.math.round(focusCurrent))
        // 0 — движение между тайлами, 1 — фокус на месте
        val appear = (settled * 2f - 1f).coerceIn(0f, 1f) // старт гашения с половины пути
        val eased = 1f - (1f - appear) * (1f - appear)
        val tile = visible.getOrNull(kotlin.math.round(focusCurrent).toInt()) ?: return
        val factor = scale.factor(w, h)
        val textPx = 30f * factor
        labelPaint.textSize = textPx
        labelPaint.typeface = fontTitle
        labelPaint.alpha = (255f * eased).toInt().coerceIn(0, 255)
        val labelX = w / 2f
        val labelY = h - 56f * factor + (1f - eased) * 12f * factor
        canvas.drawText(tile.label, labelX, labelY, labelPaint)
        if (eased < 1f) postInvalidateOnAnimation()
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        setShadowLayer(6f, 0f, 2f, 0x99000000)
    }

    companion object {
        private const val TAG = "McmlStartView"
    }
}
