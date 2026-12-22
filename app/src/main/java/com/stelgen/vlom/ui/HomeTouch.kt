package com.stelgen.vlom.ui

import com.stelgen.vlom.shell.HomeLayout
import kotlin.math.abs

/**
 * S5.x: сенсорный ввод для HomeView (Vista MCE feel).
 * Чистая JVM-логика без Android View — тестируется на JVM.
 * Преобразует базовые координаты тайлов в экранные PureRect, определяет
 * попадание касания в плитку и направление свайпа по полосе.
 */
object HomeTouch {

    /**
     * Чистый JVM-прямоугольник (без android.graphics — тестируется в JVM;
     * на устройстве живёт и внутри RectF, поэтому дублирование осознанное).
     */
    data class PureRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        fun contains(x: Float, y: Float): Boolean =
            x >= left && x <= right && y >= top && y <= bottom
    }

    /** Экранные прямоугольники тайлов: индекс в полосе -> PureRect (экранные координаты). */
    data class HitMap(val screenRects: List<IndexedValue<PureRect>>)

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
                    PureRect(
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
     * R-12: вертикальные свайпы для Vista-стека категорий:
     * +2 = swipe вверх (категория выше), -2 = swipe вниз (категория ниже).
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
        if (abs(dy) > slop) {
            return if (dy < 0f) +2 else -2
        }
        return 0
    }
}
