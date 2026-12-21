package com.stelgen.vlom.mcml

import com.stelgen.vlom.shell.BuiltInTiles
import com.stelgen.vlom.shell.HomeLayout
import com.stelgen.vlom.shell.HomeTile
import com.stelgen.vlom.shell.SkinCatalog

/**
 * R-4: сборка MCML-страницы старт-меню из TileSettings (чистая JVM).
 *
 * В Vista MCE стартовое меню рисовал host-класс ehshell (type23_STARTMENU.XML —
 * только data-модель категорий, без визуала). Здесь визуал выражен языком MCML:
 * страница = фон + заголовок + полоса тайлов, каждый тайл — <panel class="HomeTile">
 * с дочерними скин-слоями по SkinCatalog (стекло/FOCUS-контент/NOFOCUS).
 *
 * Геометрия: тайлы лежат в канонических ячейках (HomeLayout.TILE_W×TILE_H,
 * шаг pitch); живую раскладку (фокус-скейл, сдвиг полосы) применяет рендерер
 * через HomeLayout.stripe — объявленная геометрия нужна FocusModel (D-pad).
 *
 * Атрибут stagger = индекс тайла (каскадный старт, VistaMotion.START_*).
 */
object StartMenuPageBuilder {

    const val GLASS_SRC = "skin:type10_STARTMENU.QUICKLINK.BACKGROUND.PNG.png"
    const val TITLE_TEXT = "Vista"

    // классы узлов (ключи TileCompositePolicy.TileParts)
    const val CLS_TILE = "HomeTile"
    const val CLS_GLASS = "TileGlass"
    const val CLS_FOCUS = "TileFocusContent"
    const val CLS_NOFOCUS = "TileNoFocus"
    const val CLS_APPICON = "TileAppIcon"
    const val CLS_LABEL = "TileLabel"
    const val CLS_BACKGROUND = "HomeBackground"
    const val CLS_TITLE = "HomeTitle"

    /**
     * R-4: каноническая ячейка тайла в странице (все тайлы одинаковые, центры
     * целые: (683 + i*pitch, 378)) — D-pad UP/DOWN не находит ложных соседей.
     * Живую геометрию фокуса (скейл/сдвиг) применяет McmlRenderer через
     * HomeLayout.stripe — объявленная геометрия нужна FocusModel.
     */
    const val CELL_W = 420
    const val CELL_H = 236
    const val CELL_TOP = 260
    const val CELL_PITCH = 444 // TILE_W + GAP

    /** Левый край канонической ячейки i-го тайла (целые, центры без дрейфа). */
    fun cellLeft(i: Int): Int = HomeLayout.BASIS_W / 2 - CELL_W / 2 + i * CELL_PITCH

    /** Имя узла тайла по индексу: "_tile-<i>" (фокусируемый, префикс "_" по конвенции). */
    fun tileId(index: Int): String = "_tile-$index"

    fun tileIndexOf(id: String?): Int? =
        id?.takeIf { it.startsWith("_tile-") }?.removePrefix("_tile-")?.toIntOrNull()

    /**
     * @param visible   видимые тайтлы (TileSettings.visible)
     * @param theme     id темы (blue/black/green) — пока только для состава скинов
     * @param title     текст заголовка (по умолчанию "Vista")
     */
    fun build(
        visible: List<HomeTile>,
        theme: String = "blue",
        title: String = TITLE_TEXT,
    ): String {
        val sb = StringBuilder()
        sb.append("<Mcml xmlns=\"http://schemas.microsoft.com/2006/mcml\">\r\n")
        sb.append("<panel class=\"HomeRoot\" id=\"home-root\" left=\"0\" top=\"0\" width=\"")
        sb.append(HomeLayout.BASIS_W).append("\" height=\"").append(HomeLayout.BASIS_H).append("\">\r\n")
        sb.append("<image class=\"").append(CLS_BACKGROUND)
        sb.append("\" src=\"skin:type10_COMMON.BACKGROUND.PNG.png\"")
        sb.append(" left=\"0\" top=\"0\" width=\"").append(HomeLayout.BASIS_W)
        sb.append("\" height=\"").append(HomeLayout.BASIS_H).append("\"/>\r\n")
        sb.append("<text class=\"").append(CLS_TITLE).append("\" left=\"60\" top=\"120\">")
        sb.append(escape(title)).append("</text>\r\n")

        visible.forEachIndexed { i, tile ->
            sb.append("<panel class=\"").append(CLS_TILE).append("\" id=\"").append(tileId(i))
            sb.append("\" left=\"").append(cellLeft(i))
            sb.append("\" top=\"").append(CELL_TOP)
            sb.append("\" width=\"").append(CELL_W)
            sb.append("\" height=\"").append(CELL_H)
            sb.append("\" stagger=\"").append(i).append("\">\r\n")
            sb.append("<image class=\"").append(CLS_GLASS).append("\" src=\"").append(GLASS_SRC)
            sb.append("\" left=\"0\" top=\"0\" width=\"").append(CELL_W)
            sb.append("\" height=\"").append(CELL_H).append("\"/>\r\n")
            val skin = SkinCatalog.forTile(tile, theme)
            skin?.focus?.let {
                sb.append("<image class=\"").append(CLS_FOCUS).append("\" src=\"skin:").append(it)
                sb.append("\" left=\"0\" top=\"0\" width=\"").append(CELL_W)
                sb.append("\" height=\"").append(CELL_H).append("\"/>\r\n")
            }
            skin?.nofocus?.let {
                sb.append("<image class=\"").append(CLS_NOFOCUS).append("\" src=\"skin:").append(it)
                sb.append("\" left=\"0\" top=\"0\" width=\"").append(CELL_W)
                sb.append("\" height=\"").append(CELL_H).append("\"/>\r\n")
            }
            // Frigate — builtin, но со своим лого и подписью (app-стиль тайла)
            if (!tile.builtIn || tile.id == BuiltInTiles.FRIGATE) {
                sb.append("<image class=\"").append(CLS_APPICON).append("\" src=\"app:")
                sb.append(escape(tile.id))
                sb.append("\" left=\"0\" top=\"0\" width=\"").append(CELL_W)
                sb.append("\" height=\"").append(CELL_H).append("\"/>\r\n")
                sb.append("<text class=\"").append(CLS_LABEL).append("\" left=\"0\" top=\"0\">")
                sb.append(escape(tile.label)).append("</text>\r\n")
            }
            sb.append("</panel>\r\n")
        }
        sb.append("</panel>\r\n</Mcml>")
        return sb.toString()
    }

    private fun escape(s: String): String = buildString(s.length) {
        for (c in s) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            else -> append(c)
        }
    }
}
