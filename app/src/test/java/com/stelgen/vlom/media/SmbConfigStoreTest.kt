package com.stelgen.vlom.media

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TASK-06b: SmbConfigStore (pure JVM, in-memory SharedPreferences).
 */
class SmbConfigStoreTest {

    private class InMemoryPrefs : SharedPreferences {
        val map = HashMap<String, Any?>()

        private inner class Ed : SharedPreferences.Editor {
            val tmp = HashMap<String, Any?>()
            override fun putString(k: String, v: String?): SharedPreferences.Editor { tmp[k] = v; return this }
            override fun putStringSet(k: String, v: MutableSet<String>?): SharedPreferences.Editor { tmp[k] = v; return this }
            override fun putInt(k: String, v: Int): SharedPreferences.Editor { tmp[k] = v; return this }
            override fun putLong(k: String, v: Long): SharedPreferences.Editor { tmp[k] = v; return this }
            override fun putFloat(k: String, v: Float): SharedPreferences.Editor { tmp[k] = v; return this }
            override fun putBoolean(k: String, v: Boolean): SharedPreferences.Editor { tmp[k] = v; return this }
            override fun remove(k: String): SharedPreferences.Editor { tmp[k] = null; return this }
            override fun clear(): SharedPreferences.Editor { tmp.clear(); tmp["__clear"] = true; return this }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (tmp.containsKey("__clear")) map.clear()
                for ((k, v) in tmp) { if (v == null) map.remove(k) else map[k] = v }
            }
        }

        override fun edit(): SharedPreferences.Editor = Ed()
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun getString(key: String, defValues: String?): String? = map[key] as String? ?: defValues
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? = map[key] as MutableSet<String>? ?: defValues
        override fun getInt(key: String, defValue: Int): Int = (map[key] as Int?) ?: defValue
        override fun getLong(key: String, defValue: Long): Long = (map[key] as Long?) ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = (map[key] as Float?) ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = (map[key] as Boolean?) ?: defValue
        override fun getAll(): MutableMap<String, *> = map
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    @Test
    fun `defaults are disabled and blank`() {
        val store = SmbConfigStore(InMemoryPrefs())
        val c = store.load()
        assertFalse(c.enabled)
        assertEquals("", c.host)
        assertNull(store.toSpec())
    }

    @Test
    fun `save load roundtrip`() {
        val store = SmbConfigStore(InMemoryPrefs())
        store.save(SmbConfig("nas", "media", "user", "pass", true))
        val c = store.load()
        assertEquals("nas", c.host)
        assertEquals("media", c.share)
        assertEquals("user", c.user)
        assertEquals("pass", c.password)
        assertTrue(c.enabled)
    }

    @Test
    fun `toSpec requires enabled host and share`() {
        val store = SmbConfigStore(InMemoryPrefs())
        store.save(SmbConfig("", "media", "", "", true))
        assertNull(store.toSpec())
        store.save(SmbConfig("nas", "", "", "", true))
        assertNull(store.toSpec())
        store.save(SmbConfig("nas", "media", "", "", false))
        assertNull(store.toSpec())
        store.save(SmbConfig("nas", "media", "", "", true))
        val spec = store.toSpec()
        assertEquals("nas", spec?.host)
        assertEquals("media", spec?.share)
        assertEquals(445, spec?.port)
        assertEquals("", spec?.path)
        assertNull(spec?.user)
    }

    @Test
    fun `toSpec includes user when set`() {
        val store = SmbConfigStore(InMemoryPrefs())
        store.save(SmbConfig("nas", "media", "user", "pass", true))
        val spec = store.toSpec()
        assertEquals("user", spec?.user)
        assertEquals("pass", spec?.password)
    }

    @Test
    fun `toString masks password`() {
        val c = SmbConfig("nas", "media", "user", "secret", true)
        assertFalse(c.toString().contains("secret"))
    }
}
