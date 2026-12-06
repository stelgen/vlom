package com.stelgen.vlom.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * S4.3/TASK-03: тема и пользовательский акцент (чистые части, тестируются в JVM без Context).
 * accentColor/tileScale/palette(context) требуют Android Context и проверяются в SettingsActivity.
 */
class ThemeManagerTest {

    @Test
    fun `base palettes differ by background`() {
        val blue = ThemeManager.palette(ThemeManager.Theme.BLUE)
        val black = ThemeManager.palette(ThemeManager.Theme.BLACK)
        val green = ThemeManager.palette(ThemeManager.Theme.GREEN)
        assertNotEquals(blue.backgroundBottom, black.backgroundBottom)
        assertNotEquals(blue.backgroundBottom, green.backgroundBottom)
        assertNotEquals(black.backgroundBottom, green.backgroundBottom)
    }

    @Test
    fun `base palettes have white text on dark background`() {
        assertEquals(0xFFFFFFFF.toInt(), ThemeManager.palette(ThemeManager.Theme.BLUE).text)
        assertEquals(0xFFFFFFFF.toInt(), ThemeManager.palette(ThemeManager.Theme.GREEN).text)
    }

    @Test
    fun `applyAccentOverride null returns base unchanged (same instance)`() {
        val base = ThemeManager.palette(ThemeManager.Theme.BLUE)
        assertSame(base, ThemeManager.applyAccentOverride(base, null))
    }

    @Test
    fun `applyAccentOverride replaces accent only keeps background and text`() {
        val base = ThemeManager.palette(ThemeManager.Theme.BLUE)
        val custom = 0xFF123456.toInt()
        val p = ThemeManager.applyAccentOverride(base, custom)
        assertEquals(custom, p.accent)
        assertEquals(base.backgroundTop, p.backgroundTop)
        assertEquals(base.backgroundBottom, p.backgroundBottom)
        assertEquals(base.text, p.text)
        // прочие акцент-поля базовой палитры сохраняются (меняется только principal accent)
        assertEquals(base.accentFocus, p.accentFocus)
        assertEquals(base.accentOther, p.accentOther)
    }
}
