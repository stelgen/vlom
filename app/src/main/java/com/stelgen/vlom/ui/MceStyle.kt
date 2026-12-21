package com.stelgen.vlom.ui

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.view.Gravity
import android.view.View
import android.widget.TextView
import com.stelgen.vlom.shell.SkinBitmaps
import com.stelgen.vlom.shell.SectionTints
import com.stelgen.vlom.shell.ThemeManager

/**
 * Вистовый стиль для нативных экранов (v0.7.1, R-4 Visual): скин-фон,
 * стеклянные кнопки, строки списков и панель контекст-меню — оригинальные
 * ассеты ehres (type10). Растяжение — как в McmlRenderer: BitmapDrawable
 * (Gravity.FILL) на bounds View; Drawable нельзя шарить между View —
 * создаём новый экземпляр на каждый бинд (битмап кэшируется в SkinBitmaps).
 */
object MceStyle {

    const val BG = "type10_COMMON.BACKGROUND.PNG.png"
    const val MENU_BG = "type10_CONTEXTMENU.BACKGROUND.PNG.png"
    const val BTN_FOCUS = "type10_GLASSY.BUTTON.FOCUS.PNG.png"
    private const val BTN_DORMANT = "type10_COMMON.BUTTON.NOFOCUS.FULL.PNG.png"
    private const val ROW_DORMANT = "type10_CONTEXTMENU.BUTTON.NOFOCUS.PNG.png"

    /** Текст в покое — приглушённый сине-серый (как Dormant в MCE). */
    const val TEXT_DORMANT = 0xFFB4C0D4.toInt()

    fun skins(context: Context): SkinBitmaps =
        SkinBitmaps(context, ThemeManager.current(context).id)

    /** Растянутый на bounds скин-битмап (новый Drawable на каждый вызов). */
    fun stretched(context: Context, skins: SkinBitmaps, name: String): BitmapDrawable? =
        skins.get(name)?.let { BitmapDrawable(context.resources, it).apply { gravity = Gravity.FILL } }

    /** Вистовый фон всего экрана (универсальный градиент+шард COMMON.BACKGROUND). */
    fun applyBackground(view: View, skins: SkinBitmaps) {
        view.background = stretched(view.context, skins, BG)
    }

    /**
     * Живой фон (R-9 Aurora): слои ehres дрейфуют и светятся; фолбэк — статический BG.
     * R-10.4: section — имя раздела; если в настройках включены «оттенки по
     * разделам», фон мягко подкрашивается (SectionTints), иначе единый.
     */
    fun aurora(view: View, section: String? = null): AuroraBackground {
        val c = view.context
        val tint = if (ThemeManager.bgPerSection(c)) SectionTints.tintFor(section) else 0
        return AuroraBackground(c, ThemeManager.current(c).id, tint).also { view.background = it }
    }

    /**
     * Стеклянная кнопка/строка: в фокусе — стеклянный акцент GLASSY.BUTTON.FOCUS,
     * в покое — Dormant-стрип (или прозрачный для строк списка, как в MCE).
     */
    fun styleGlass(view: TextView, skins: SkinBitmaps, dormantStrip: Boolean) {
        val c = view.context
        fun bind() {
            view.background = stretched(
                c, skins,
                when {
                    view.isFocused -> BTN_FOCUS
                    dormantStrip -> ROW_DORMANT
                    else -> BTN_DORMANT
                },
            )
            view.setTextColor(if (view.isFocused) 0xFFFFFFFF.toInt() else TEXT_DORMANT)
        }
        bind()
        view.setOnFocusChangeListener { v, _ -> bind(); v.invalidate() }
    }

    /** Кнопка MCE (полоса 251×51 растягивается) — стеклянная, Segoe. */
    fun button(view: TextView, skins: SkinBitmaps) {
        view.typeface = FontLoader.get(view.context, FontLoader.Style.SEMIBOLD)
        view.textSize = 18f
        view.gravity = Gravity.CENTER_VERTICAL
        view.setPadding(px(view.context, 20), 0, px(view.context, 20), 0)
        styleGlass(view, skins, dormantStrip = true)
    }

    /** Строка списка MCE: в покое прозрачна, в фокусе — стеклянная полоса. */
    fun listRow(view: TextView, skins: SkinBitmaps) {
        view.typeface = FontLoader.get(view.context)
        view.textSize = 20f
        view.gravity = Gravity.CENTER_VERTICAL
        view.setPadding(px(view.context, 24), 0, px(view.context, 24), 0)
        styleGlass(view, skins, dormantStrip = false)
    }

    private fun px(context: Context, dp: Int): Int =
        (dp * context.resources.displayMetrics.density).toInt()
}
