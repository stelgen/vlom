package com.stelgen.vlom.mcml.render

/**
 * R-4: политика композитного тайла старт-меню (чистая JVM, без android.*).
 *
 * 1:1 повторяет семантику HomeView.drawTile (v0.6.0):
 *  - фокус: стекло (QUICKLINK.BACKGROUND) всегда; поверх — FOCUS-контент тайла;
 *    без FOCUS-слоя (Frigate/Погода/приложения) — NOFOCUS-битмап внутрь стекла
 *    (62% ширины, аспект сохранён, сдвиг вверх на 4% высоты);
 *    без скинов вовсе (app/web-тайтл) — APK-иконка 128px + подпись 26;
 *  - не-фокус: NOFOCUS-битмап растянут на всю ячейку; без скина —
 *    приглушённый скруглённый прямоугольник + APK-иконка 45% высоты + подпись 24.
 *
 * Рендерер исполняет план; порядок Op = z-порядок отрисовки.
 */
object TileCompositePolicy {

    enum class Kind { GLASS, FOCUS_CONTENT, NOFOCUS_CENTER, NOFOCUS_STRETCH, APK_ICON, LABEL, DIM_ROUND }

    /**
     * @param src                  скин-имя (SkinCatalog) или "app:<tileId>" для APK-иконки;
     *                             null для DIM_ROUND (цвет из палитры рендерера).
     * @param sizePx               APK_ICON: размер в px ячейки (взаимоисключим с sizeFrac).
     * @param sizeFrac             APK_ICON: доля высоты ячейки.
     * @param innerWidthFrac       NOFOCUS_CENTER: доля ширины стекла (0.62).
     * @param innerTopShiftFrac    NOFOCUS_CENTER: сдвиг центра вверх, доля высоты (0.04).
     * @param textSizePx           LABEL: размер шрифта в px ячейки.
     * @param baselineFromBottomPx LABEL: базлайн от низа ячейки.
     */
    data class Op(
        val kind: Kind,
        val src: String? = null,
        val sizePx: Float? = null,
        val sizeFrac: Float? = null,
        val innerWidthFrac: Float? = null,
        val innerTopShiftFrac: Float? = null,
        val textSizePx: Float? = null,
        val baselineFromBottomPx: Float? = null,
    )

    /** Части тайла, известные странице (классы узлов MCML). */
    data class TileParts(
        val glass: String?,      // class="TileGlass"
        val focus: String?,      // class="TileFocusContent"
        val nofocus: String?,    // class="TileNoFocus"
        val appIcon: String?,    // class="TileAppIcon" ("app:<id>")
        val label: String?,      // class="TileLabel" (текст узла)
        val builtIn: Boolean,
    )

    fun plan(parts: TileParts, focused: Boolean): List<Op> = if (focused) planFocus(parts) else planNoFocus(parts)

    private fun planFocus(p: TileParts): List<Op> {
        val ops = mutableListOf<Op>()
        p.glass?.let { ops += Op(Kind.GLASS, src = it) }
        val focus = p.focus
        if (focus != null) {
            ops += Op(Kind.FOCUS_CONTENT, src = focus)
            if (!p.builtIn) {
                p.appIcon?.let { ops += apkIconPx(it, 96f) }
                p.label?.let { ops += label(it, 26f, 34f) }
            }
        } else {
            val nofocus = p.nofocus
            if (nofocus != null) {
                ops += Op(
                    Kind.NOFOCUS_CENTER, src = nofocus,
                    innerWidthFrac = 0.62f, innerTopShiftFrac = 0.04f,
                )
            } else {
                p.appIcon?.let { ops += apkIconPx(it, 128f) }
                p.label?.let { ops += label(it, 26f, 34f) }
            }
        }
        return ops
    }

    private fun planNoFocus(p: TileParts): List<Op> {
        val nofocus = p.nofocus
        if (nofocus != null) return listOf(Op(Kind.NOFOCUS_STRETCH, src = nofocus))
        val ops = mutableListOf<Op>()
        ops += Op(Kind.DIM_ROUND)
        p.appIcon?.let { ops += apkIconFrac(it, 0.45f) }
        p.label?.let { ops += label(it, 24f, 30f) }
        return ops
    }

    private fun apkIconPx(src: String, px: Float) = Op(Kind.APK_ICON, src = src, sizePx = px)

    private fun apkIconFrac(src: String, frac: Float) = Op(Kind.APK_ICON, src = src, sizeFrac = frac)

    private fun label(text: String, sizePx: Float, fromBottom: Float) = Op(
        Kind.LABEL, src = text, textSizePx = sizePx, baselineFromBottomPx = fromBottom,
    )
}
