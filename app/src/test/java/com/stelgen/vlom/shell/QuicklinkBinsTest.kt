package com.stelgen.vlom.shell

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * V5: quicklink bins fallback test (pure JVM).
 */
class QuicklinkBinsTest {

    @Test
    fun `absent theme falls back to blue`() {
        val bins = SkinCatalog.quicklinkBinFor("absent_theme_xyz")
        assertTrue(bins.contains("blue"))
    }

    @Test
    fun `blue is available`() {
        val bins = SkinCatalog.quicklinkBinFor("blue")
        assertTrue(bins.contains("blue"))
    }
}
