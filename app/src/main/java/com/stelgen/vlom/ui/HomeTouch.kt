package com.stelgen.vlom.ui

import android.graphics.RectF
import com.stelgen.vlom.shell.HomeLayout
import kotlin.math.abs

/**
 * S5.x: сенсорный ввод для HomeView (Vista MCE feel).
 * Чистая JVM-логика без Android View — тестируется на JVM.
 * Преобразует базовые координаты тайлов в экранные RectF, определяет
 * попадание касания в плитку и направление свайпа по полосе.
 */
object HomeTouch {

    /** Экранные прямоугольники тайлов: индекс в полосе -> RectF (экранные координаты). */
    data class HitMap(val screenRects: List<IndexedValue<RectF>>)

    /**
     * Построить HitMap из placement-координат базы DesignScale.
     * Экранная координата = basis * factor + offset (dx/dy), как в HomeView.onDraw.
     */
    fun buildHitMap(
        placements: List<HomeLayout.Placement>,
        factor: Float,
        dx: Float,
        dy: Float,
    ): HitMap {
        return HitMap(
            placements.mapIndexed { i, p ->
                IndexedValue(
                    i,
                    RectF(
                        p.x * factor + dx,
                        p.y * factor + dy,
                        (p.x + p.width) * factor + dx,
                        (p.y + p.height) * factor + dy,
                    ),
                )
            },
        )
    }

    /** Экранные координаты касания -> индекс тайла в полосе (или null, если мимо). */
    fun hitTile(map: HitMap, x: Float, y: Float): Int? {
        return map.screenRects.firstOrNull { it.value.contains(x, y) }?.index
    }

    /**
     * Направление свайпа: -1 = swipe вправо (предыдущий тайтл / prev),
     * +1 = swipe влево (следующий тайтл / next), 0 = нет swipe.
     * Горизонталь доминирует: abs(dx) > abs(dy) и abs(dx) > slop.
     */
    fun swipeDirection(
        downX: Float,
        upX: Float,
        downY: Float,
        upY: Float,
        slop: Float,
    ): Int {
        val dx = upX - downX
        val dy = upY - downY
        if (abs(dx) > abs(dy) && abs(dx) > slop) {
            return if (dx < 0f) +1 else -1
        }
        return 0
    }
}
