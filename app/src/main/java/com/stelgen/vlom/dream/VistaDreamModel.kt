package com.stelgen.vlom.dream

/**
 * S2.4/TASK-04: чистая логика скринсейвера MCE.
 *
 * Выбор следующего фото, тайминги кроссфейда и форматирование часов не
 * зависят от Android и тестируются в чистой JVM. Обслуживает DreamService
 * и (опционально) экран настроек скринсейвера.
 */
object VistaDreamModel {

    const val DEFAULT_SLIDE_MS: Long = 10_000
    const val DEFAULT_CROSSFADE_MS: Long = 2_000
    const val MIN_SLIDE_MS: Long = 3_000

    /** Фото из MediaStore (чистые данные, без Android Uri/Cursor). */
    data class PhotoItem(
        val id: Long,
        val uri: String,
        val title: String?,
        val dateTaken: Long,
    )

    /**
     * Следующий индекс фото при циклическом слайд-шоу.
     * count <= 0 -> -1 (нет фото).
     */
    fun selectNext(current: Int, count: Int): Int =
        if (count <= 0) -1 else (current + 1) % count

    /** Требуется ли перейти к следующему фото (текущий слайд показан целиком). */
    fun shouldAdvance(elapsedMs: Long, slideMs: Long): Boolean =
        slideMs > 0 && elapsedMs >= slideMs

    /**
     * Альфа следующего фото при кроссфейде (0..255).
     * Кроссфейд от последних crossfadeMs каждого слайда.
     * snippet: при slideMs=10000, crossfadeMs=2000 кроссфейд начинается на 8000 мс.
     */
    fun nextAlpha(elapsedMs: Long, slideMs: Long, crossfadeMs: Long): Int {
        val slide = slideMs.coerceAtLeast(0)
        val cf = crossfadeMs.coerceAtLeast(0).coerceAtMost(slide)
        val start = slide - cf
        if (elapsedMs <= start || cf <= 0) return 0
        val progress = (elapsedMs - start).toFloat() / cf.coerceAtLeast(1)
        return (progress * 255).coerceIn(0f, 255f).toInt()
    }

    /** Часы в стиле MCE: HH:mm (24-часовой формат). */
    fun formatTime(hour: Int, minute: Int): String =
        "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    /**
     * Разбить timestamp (мс с эпохи, trakt как UTC для детерминизма тестов)
     * на час и минуту.
     */
    fun timeComponents(millis: Long): Pair<Int, Int> {
        val totalMinutes = (millis / 60_000).toInt()
        val hour = (totalMinutes / 60).rem(24).coerceIn(0, 23)
        val minute = totalMinutes.rem(60).coerceIn(0, 59)
        return hour to minute
    }
}
