package com.stelgen.vlom.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Тесты звуковой карты (S1.4): событие -> WAV 1:1 из assets. */
class SoundMapTest {

    @Test
    fun `focus change maps to hover jelly`() {
        assertEquals(SoundId.HOVER, SoundMap.soundFor(SoundMap.UiEvent.FOCUS_CHANGED))
    }

    @Test
    fun `click maps to selected jelly`() {
        assertEquals(SoundId.SELECTED, SoundMap.soundFor(SoundMap.UiEvent.BUTTON_CLICK))
    }

    @Test
    fun `page enter maps to launch`() {
        assertEquals(SoundId.LAUNCH, SoundMap.soundFor(SoundMap.UiEvent.PAGE_ENTER))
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
    fun `original shell sounds are not mapped by default`() {
        // семантика по именам не верифицирована — дефолтная карта неизменна
        val mapped = SoundMap.UiEvent.entries.map { SoundMap.soundFor(it) }.toSet()
        val orig = SoundId.entries.filter { it.name.startsWith("ORIG_") }.toSet()
        assertTrue(mapped.intersect(orig).isEmpty())
    }
}
