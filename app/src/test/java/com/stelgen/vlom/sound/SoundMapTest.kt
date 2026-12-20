package com.stelgen.vlom.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Тесты звуковой карты (S1.4): событие -> WAV 1:1 из assets. */
class SoundMapTest {

    @Test
    fun `focus change maps to original shell focus sound`() {
        // R-8: только оригиналы ehres — jelly-заглушки SDK больше не в карте
        assertEquals(SoundId.ORIG_FOCUS, SoundMap.soundFor(SoundMap.UiEvent.FOCUS_CHANGED))
    }

    @Test
    fun `click maps to original shell select sound`() {
        assertEquals(SoundId.ORIG_SELECT, SoundMap.soundFor(SoundMap.UiEvent.BUTTON_CLICK))
    }

    @Test
    fun `page enter and leave map to original page transition`() {
        assertEquals(SoundId.ORIG_PAGE_TRANSITION, SoundMap.soundFor(SoundMap.UiEvent.PAGE_ENTER))
        assertEquals(SoundId.ORIG_PAGE_TRANSITION, SoundMap.soundFor(SoundMap.UiEvent.PAGE_LEAVE))
    }

    @Test
    fun `all mapped assets are unique`() {
        val names = SoundId.entries.map { it.asset }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `sound inventory covers full corpus of twelve originals`() {
        // R-2: 5 SDK WAV + 7 shell-WAV ehres.dll (assets/mcml/blue) = полный корпус
        assertEquals(12, SoundId.entries.size)
        assertTrue(SoundId.entries.any { it.asset.endsWith("type10_SELECT_A.WAV.bin") })
    }

    @Test
    fun `every mapped event uses original ehres shell wav`() {
        // R-8: карта событий shell целиком на оригинальных звуках (SoundMap дефолт)
        val mapped = SoundMap.UiEvent.entries.map { SoundMap.soundFor(it) }.toSet()
        val orig = SoundId.entries.filter { it.name.startsWith("ORIG_") }.toSet()
        assertTrue(mapped.all { it in orig })
    }
}
