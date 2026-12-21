package com.stelgen.vlom.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-10.4: чистая карта оттенков разделов. */
class SectionTintsTest {

    @Test
    fun `home is neutral`() {
        assertTrue(SectionTints.isNeutral(SectionTints.HOME))
        assertEquals(0x00000000, SectionTints.tintFor(SectionTints.HOME))
    }

    @Test
    fun `sections have tints`() {
        for (s in listOf(SectionTints.MEDIA, SectionTints.WEATHER, SectionTints.SETTINGS, SectionTints.FRIGATE)) {
            assertFalse(SectionTints.isNeutral(s))
            assertTrue(SectionTints.tintFor(s) != 0x00000000)
        }
    }

    @Test
    fun `unknown or null section is neutral`() {
        assertTrue(SectionTints.isNeutral(null))
        assertTrue(SectionTints.isNeutral("unknown"))
        assertEquals(0x00000000, SectionTints.tintFor(null))
    }
}
