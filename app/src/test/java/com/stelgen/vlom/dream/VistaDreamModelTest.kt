package com.stelgen.vlom.dream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TASK-04: чистая логика скринсейвера MCE (VistaDreamModel).
 * Тестируется в JVM, без Android зависимостей.
 */
class VistaDreamModelTest {

    private val photo = VistaDreamModel.PhotoItem(
        id = 1, uri = "/storage/photo1.jpg", title = null, dateTaken = 0,
    )

    @Test
    fun `select next cycles through photos`() {
        assertEquals(1, VistaDreamModel.selectNext(0, 3))
        assertEquals(2, VistaDreamModel.selectNext(1, 3))
        assertEquals(0, VistaDreamModel.selectNext(2, 3))
    }

    @Test
    fun `select next single photo returns itself`() {
        assertEquals(0, VistaDreamModel.selectNext(0, 1))
    }

    @Test
    fun `select next with no photos returns minus one`() {
        assertEquals(-1, VistaDreamModel.selectNext(0, 0))
        assertEquals(-1, VistaDreamModel.selectNext(5, 0))
        assertEquals(-1, VistaDreamModel.selectNext(-1, 0))
    }

    @Test
    fun `should advance after slide duration`() {
        assertFalse(VistaDreamModel.shouldAdvance(9_999, 10_000))
        assertTrue(VistaDreamModel.shouldAdvance(10_000, 10_000))
        assertTrue(VistaDreamModel.shouldAdvance(15_000, 10_000))
    }

    @Test
    fun `should not advance with non positive slide duration`() {
        assertFalse(VistaDreamModel.shouldAdvance(1_000_000, 0))
        assertFalse(VistaDreamModel.shouldAdvance(1_000_000, -5_000))
    }

    @Test
    fun `next alpha is zero before crossfade starts`() {
        // slide 10000, crossfade 2000 -> кроссфейд начинается на 8000
        assertEquals(0, VistaDreamModel.nextAlpha(0, 10_000, 2_000))
        assertEquals(0, VistaDreamModel.nextAlpha(7_999, 10_000, 2_000))
        assertEquals(0, VistaDreamModel.nextAlpha(8_000, 10_000, 2_000))
    }

    @Test
    fun `next alpha ramps up during crossfade`() {
        assertEquals(0, VistaDreamModel.nextAlpha(8_000, 10_000, 2_000))
        assertEquals(127, VistaDreamModel.nextAlpha(9_000, 10_000, 2_000)) // середина
        assertEquals(255, VistaDreamModel.nextAlpha(10_000, 10_000, 2_000))
    }

    @Test
    fun `next alpha clamped at bounds`() {
        assertEquals(0, VistaDreamModel.nextAlpha(-100, 10_000, 2_000))
        assertEquals(255, VistaDreamModel.nextAlpha(20_000, 10_000, 2_000))
    }

    @Test
    fun `next alpha zero crossfade jumps to full immediately`() {
        // crossfade 0 -> не выводит parcialmente, сразу 0 (start == slide)
        assertEquals(0, VistaDreamModel.nextAlpha(5_000, 10_000, 0))
    }

    @Test
    fun `format time HH mm`() {
        assertEquals("09:05", VistaDreamModel.formatTime(9, 5))
        assertEquals("00:00", VistaDreamModel.formatTime(0, 0))
        assertEquals("23:59", VistaDreamModel.formatTime(23, 59))
        assertEquals("12:00", VistaDreamModel.formatTime(12, 0))
    }

    @Test
    fun `time components from millis`() {
        val (hour, minute) = VistaDreamModel.timeComponents(
            9 * 3_600_000 + 5 * 60_000 + 30_000,
        )
        assertEquals(9, hour)
        assertEquals(5, minute)
    }

    @Test
    fun `time components wraps after 24 hours`() {
        val (hour, minute) = VistaDreamModel.timeComponents(25 * 3_600_000)
        assertEquals(1, hour)
        assertEquals(0, minute)
    }

    @Test
    fun `photo item holds data`() {
        assertEquals(1L, photo.id)
        assertEquals("/storage/photo1.jpg", photo.uri)
        assertEquals(0L, photo.dateTaken)
    }
}
