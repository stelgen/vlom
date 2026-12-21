package com.stelgen.vlom.mcml.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import com.stelgen.vlom.mcml.StartMenuPageBuilder
import com.stelgen.vlom.mcml.anim.PageTransition
import com.stelgen.vlom.mcml.anim.VistaMotion
import com.stelgen.vlom.shell.HomeLayout

/**
 * S1.2: Canvas-рендер RenderNode-дерева в базисе с масштабированием.
 *
 * R-4: старт-меню рендерится движком как MCML-страница:
 *  - Image-узлы рисуются реальными Drawable (ehres-скины, APK-иконки)
 *    через [AssetResolver];
 *  - тайлы (panel class="HomeTile") раскладываются живой стрип-геометрией
 *    HomeLayout.stripe (фокус-скейл, плавный сдвиг полосы) и собираются
 *    композитной политикой TileCompositePolicy (стекло+FOCUS-контент 1:1);
 *  - каскадный старт (stagger × START_STAGGER_MS, влёт START_TILE_MS, 220px);
 *  - переход страницы (слайд+fade) как раньше.
 * Страницы без HomeTile (прочие MCML) рисуются по прежней фазе-1 семантике
 * (полупрозрачные панели/текст-заглушки).
 */
class McmlRenderer(
    private val scale: DesignScale = DesignScale(),
    private val palette: Palette = Palette.VISTA_BLUE,
) {

    /** Палитра темы (заготовка; заменяется ресурсами ehres в фазе 4). */
    data class Palette(
        val backgroundTop: Int,
        val backgroundBottom: Int,
        val text: Int,
        val accent: Int = 0xFF2A5298.toInt(),
        val accentFocus: Int = 0xFF5B8FD9.toInt(),
        val accentOther: Int = 0xFF3A6BC4.toInt(),
    ) {
        companion object {
            val VISTA_BLUE = Palette(0xFF0B3D91.toInt(), 0xFF06142E.toInt(), 0xFFFFFFFF.toInt())
            val VISTA_BLACK = Palette(0xFF101010.toInt(), 0xFF000000.toInt(), 0xFFEDEDED.toInt())
            val VISTA_GREEN = Palette(0xFF0B3D1E.toInt(), 0xFF062E14.toInt(), 0xFFFFFFFF.toInt())
        }
    }

    /** Каскадный старт: точка отсчёта (attach страницы). */
    data class EntryAnim(val startMs: Long)

    /** Живая раскладка стрипа (кэш HomeLayout считается на кадр). */
    data class StripeLayout(val count: Int, val focus: Float, val tileScale: Float)

    /** Источник Drawable для Image-узлов ("skin:<asset>" / "app:<tileId>"). */
    fun interface AssetResolver {
        fun drawable(src: String): Drawable?
    }

    /** Шрифты подписей/заголовка (FontLoader); null — системный по умолчанию. */
    data class Fonts(val label: Typeface? = null, val title: Typeface? = null)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Глобальная альфа перехода страницы (0..255), применяется ко всем узлам. */
    private var alphaScale = 255

    /**
     * S1.3/S1.4: focusedId — подсветка фокусного узла;
     * transition — состояние кадра перехода страницы (слайд+fade);
     * stripe/entry/assets/fonts — расширения R-4 для старт-меню.
     */
    fun draw(
        root: RenderNode,
        canvas: Canvas,
        screenWidth: Int,
        screenHeight: Int,
        focusedId: String? = null,
        transition: PageTransition.Frame? = null,
        stripe: StripeLayout? = null,
        entry: EntryAnim? = null,
        assets: AssetResolver? = null,
        fonts: Fonts? = null,
        withBackdrop: Boolean = true,
    ) {
        val factor = scale.factor(screenWidth, screenHeight)
        val dx = scale.offsetX(screenWidth, factor).toFloat()
        val dy = scale.offsetY(screenHeight, factor).toFloat()

        if (withBackdrop) drawBackdrop(canvas, screenWidth, screenHeight)
        canvas.save()
        if (transition != null) {
            canvas.translate(transition.offset * scale.basisWidth * factor, 0f)
            alphaScale = (transition.alpha.coerceIn(0f, 1f) * 255f).toInt()
        } else {
            alphaScale = 255
        }
        canvas.translate(dx, dy)
        canvas.scale(factor, factor)
        val placements = stripe?.let { HomeLayout.stripe(it.count, it.focus, it.tileScale) }
        Drawer(canvas, factor, focusedId, entry, placements, assets, fonts, skipHomeBackground = !withBackdrop)
            .node(root, 0, 0)
        canvas.restore()
    }

    private fun drawBackdrop(canvas: Canvas, w: Int, h: Int) {
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            palette.backgroundTop, palette.backgroundBottom, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
    }

    private inner class Drawer(
        val canvas: Canvas,
        val factor: Float,
        val focusedId: String?,
        val entry: EntryAnim?,
        val placements: List<HomeLayout.Placement>?,
        val assets: AssetResolver?,
        val fonts: Fonts?,
        val skipHomeBackground: Boolean = false,
    ) {
        val now = System.currentTimeMillis()

        fun node(n: RenderNode, parentX: Int, parentY: Int) {
            // R-9: живой фон рисует AuroraBackground (View.background) — узел фона пропускаем
            if (skipHomeBackground && n.cls == StartMenuPageBuilder.CLS_BACKGROUND) return
            // R-4: тайл старт-меню — живая раскладка + композит + каскад
            if (n is RenderNode.Panel && n.cls == StartMenuPageBuilder.CLS_TILE &&
                placements != null
            ) {
                tile(n)
                return
            }
            val g = n.geometry
            val x = parentX + (g.left ?: 0)
            val y = parentY + (g.top ?: 0)
            val w = g.width
            val h = g.height

            // R-4: Image с реальным Drawable — рисуем битмап, без фазе-1 заливки
            val imageDrawable = (n as? RenderNode.Image)?.source
                ?.let { src -> assets?.drawable(src) }
            val isHomeTitle = n is RenderNode.Text && n.cls == StartMenuPageBuilder.CLS_TITLE

            if (w != null && h != null && imageDrawable == null && !isHomeTitle) {
                paint.style = Paint.Style.FILL
                paint.color = panelColor(n)
                paint.alpha = when {
                    isFocused(n) -> 120
                    n is RenderNode.Panel -> 40
                    else -> 70
                } * alphaScale / 255
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), paint)
                if (isFocused(n)) {
                    // рамка фокуса (visual state; точный скин — фаза 4)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 3f
                    paint.color = 0xFFFFFFFF.toInt()
                    paint.alpha = alphaScale
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), paint)
                    paint.style = Paint.Style.FILL
                }
            }

            when (n) {
                is RenderNode.Text ->
                    if (isHomeTitle) drawHomeTitle(n, x, y) else drawText(n, canvas, x, y, w)
                is RenderNode.Button -> n.label?.let { drawLabel(it, canvas, x, y, w) }
                is RenderNode.Image -> imageDrawable?.let { d ->
                    if (w != null && h != null) {
                        d.mutate().alpha = alphaScale
                        d.setBounds(x, y, x + w, y + h)
                        d.draw(canvas)
                    }
                }
                else -> {}
            }

            n.children.forEach { node(it, x, y) }
        }

        private fun isFocused(n: RenderNode): Boolean =
            focusedId != null && n.id == focusedId

        /** Тайл старт-меню: живая ячейка HomeLayout + политика композита. */
        private fun tile(t: RenderNode.Panel) {
            val idx = t.stagger ?: StartMenuPageBuilder.tileIndexOf(t.id) ?: return
            val p = placements?.getOrNull(idx) ?: return

            // каскадный старт (R-8): задержка индекса × 70мс, влёт 450мс, 220px
            var entryAlpha = 255
            val el = entry?.let { now - it.startMs } ?: Long.MAX_VALUE
            val delay = idx * VistaMotion.START_STAGGER_MS
            if (el < delay) return // тайл ещё не появился
            val entering = entry != null && el < VistaMotion.START_TOTAL_MS
            if (entering) {
                val te = ((el - delay).toFloat() / VistaMotion.START_TILE_MS).coerceIn(0f, 1f)
                val e = VistaMotion.easeOutCubic(te)
                entryAlpha = (e * 255f).toInt().coerceIn(0, 255)
                canvas.save()
                canvas.translate((1f - e) * ENTRY_SLIDE_PX, 0f)
            }

            canvas.save()
            canvas.translate(p.x, p.y)
            val s = p.width / HomeLayout.TILE_W
            canvas.scale(s, s)
            val cellW = HomeLayout.TILE_W
            val cellH = HomeLayout.TILE_H

            val parts = partsOf(t)
            val ops = TileCompositePolicy.plan(parts, focused = t.id == focusedId)
            for (op in ops) {
                val alpha = entryAlpha * alphaScale / 255
                when (op.kind) {
                    TileCompositePolicy.Kind.GLASS,
                    TileCompositePolicy.Kind.FOCUS_CONTENT,
                    TileCompositePolicy.Kind.NOFOCUS_STRETCH,
                    ->
                        op.src?.let { drawableAt(it, 0f, 0f, cellW, cellH, alpha) }

                    TileCompositePolicy.Kind.NOFOCUS_CENTER -> {
                        val d = drawable(op.src) ?: continue
                        val iw = d.intrinsicWidth
                        val ih = d.intrinsicHeight
                        val innerW = cellW * (op.innerWidthFrac ?: 0.62f)
                        val innerH = if (iw > 0 && ih > 0) innerW * ih / iw else cellH * 0.62f
                        val innerTop = cellH / 2f - innerH / 2f -
                            cellH * (op.innerTopShiftFrac ?: 0.04f)
                        drawableAt(d, cellW / 2f - innerW / 2f, innerTop, innerW, innerH, alpha)
                    }

                    TileCompositePolicy.Kind.APK_ICON -> {
                        val d = drawable(op.src) ?: continue
                        val size = op.sizePx ?: (op.sizeFrac ?: 0.45f) * cellH
                        drawableAt(
                            d,
                            cellW / 2f - size / 2f, cellH / 2f - size / 2f,
                            size, size, alpha,
                        )
                    }

                    TileCompositePolicy.Kind.LABEL -> {
                        val text = op.src ?: continue
                        paint.color = palette.text
                        paint.alpha = alpha
                        paint.typeface = fonts?.label
                        paint.textSize = op.textSizePx ?: 26f
                        paint.textAlign = Paint.Align.CENTER
                        canvas.drawText(
                            text,
                            cellW / 2f,
                            cellH - (op.baselineFromBottomPx ?: 34f),
                            paint,
                        )
                    }

                    TileCompositePolicy.Kind.DIM_ROUND -> {
                        paint.style = Paint.Style.FILL
                        paint.color = palette.accent
                        paint.alpha = (alpha * 170 / 255).coerceIn(0, 255)
                        canvas.drawRoundRect(0f, 0f, cellW, cellH, 10f, 10f, paint)
                    }
                }
            }
            canvas.restore()
            if (entering) canvas.restore()
        }

        private fun partsOf(t: RenderNode.Panel): TileCompositePolicy.TileParts {
            var glass: String? = null
            var focus: String? = null
            var nofocus: String? = null
            var appIcon: String? = null
            var label: String? = null
            t.children.forEach { c ->
                when (c.cls) {
                    StartMenuPageBuilder.CLS_GLASS ->
                        if (c is RenderNode.Image) glass = c.source
                    StartMenuPageBuilder.CLS_FOCUS ->
                        if (c is RenderNode.Image) focus = c.source
                    StartMenuPageBuilder.CLS_NOFOCUS ->
                        if (c is RenderNode.Image) nofocus = c.source
                    StartMenuPageBuilder.CLS_APPICON ->
                        if (c is RenderNode.Image) appIcon = c.source
                    StartMenuPageBuilder.CLS_LABEL ->
                        if (c is RenderNode.Text) label = c.value
                }
            }
            // builder-инвариант: label/appIcon эмитятся только для не-builtin тайлов
            return TileCompositePolicy.TileParts(
                glass, focus, nofocus, appIcon, label,
                builtIn = label == null,
            )
        }

        private fun drawable(src: String?): Drawable? = src?.let { assets?.drawable(it) }

        private fun drawableAt(src: String, x: Float, y: Float, w: Float, h: Float, alpha: Int) {
            val d = drawable(src) ?: return
            drawableAt(d, x, y, w, h, alpha)
        }

        private fun drawableAt(d: Drawable, x: Float, y: Float, w: Float, h: Float, alpha: Int) {
            d.mutate().alpha = alpha.coerceIn(0, 255)
            d.setBounds(x.toInt(), y.toInt(), (x + w).toInt(), (y + h).toInt())
            d.draw(canvas)
        }

        private fun drawHomeTitle(n: RenderNode.Text, x: Int, y: Int) {
            if (n.value.isEmpty()) return
            paint.color = palette.text
            paint.alpha = alphaScale
            paint.typeface = fonts?.title
            paint.textSize = 42f
            paint.textAlign = Paint.Align.LEFT
            // HomeView: базлайн заголовка = координата top узла (Vista, 60/120)
            canvas.drawText(n.value, x.toFloat(), y.toFloat(), paint)
        }
    }

    private fun drawText(node: RenderNode.Text, canvas: Canvas, x: Int, y: Int, w: Int?) {
        drawLabel(node.value, canvas, x, y, w)
    }

    private fun drawLabel(value: String, canvas: Canvas, x: Int, y: Int, w: Int?) {
        if (value.isEmpty()) return
        paint.color = palette.text
        paint.textSize = 24f
        paint.textAlign = Paint.Align.LEFT
        // "#Resource.Key" — локализуемые строки: до фазы 2 показываем ключ как есть
        canvas.drawText(value, x.toFloat(), y + 24f, paint)
    }

    private fun panelColor(node: RenderNode): Int = when {
        node.cls?.startsWith("Panel") == true -> Color.parseColor("#3A6BC4")
        node.cls?.startsWith("Button") == true -> Color.parseColor("#5B8FD9")
        node is RenderNode.Image -> Color.parseColor("#2C4E86")
        else -> Color.parseColor("#3A6BC4")
    }

    companion object {
        /** R-8: горизонтальный влёт тайла каскадного старта (px базиса). */
        const val ENTRY_SLIDE_PX = 220f
    }
}
