package com.limaraya.raya.data

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wrong-typed restored prefs must read as defaults. Screens read these
 * in composition; a ClassCastException there crashed Memories, Tools,
 * and RayaDays on every open until app data was cleared.
 */
class SafePrefsTest {

    private fun prefs(values: Map<String, Any?>): SharedPreferences =
        Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            val key = args?.firstOrNull() as? String
            val fallback = args?.getOrNull(1)
            val stored = values[key]
            when (method.name) {
                "getString" -> stored as String? ?: fallback
                "getStringSet" -> stored as Set<*>? ?: fallback
                "getBoolean" -> stored as Boolean? ?: fallback
                "getInt" -> stored as Int? ?: fallback
                "getLong" -> stored as Long? ?: fallback
                else -> throw UnsupportedOperationException(method.name)
            }
        } as SharedPreferences

    @Test fun correctTypesPassThrough() {
        val prefs = prefs(
            mapOf(
                "name" to "Raya",
                "pins" to setOf("a", "b"),
                "flag" to true,
                "count" to 7,
                "stamp" to 99L,
            ),
        )
        assertEquals("Raya", prefs.safeString("name"))
        assertEquals(setOf("a", "b"), prefs.safeStringSet("pins"))
        assertTrue(prefs.safeBoolean("flag"))
        assertEquals(7, prefs.safeInt("count"))
        assertEquals(99L, prefs.safeLong("stamp"))
    }

    @Test fun wrongTypesReadAsDefaults() {
        val prefs = prefs(
            mapOf(
                "name" to 42,
                "pins" to "bukan-set",
                "flag" to "ya",
                "count" to "tujuh",
                "stamp" to 1.5f,
            ),
        )
        assertNull(prefs.safeString("name"))
        assertEquals("bawaan", prefs.safeString("name", "bawaan"))
        assertTrue(prefs.safeStringSet("pins").isEmpty())
        assertFalse(prefs.safeBoolean("flag"))
        assertTrue(prefs.safeBoolean("flag", true))
        assertEquals(0, prefs.safeInt("count"))
        assertEquals(0L, prefs.safeLong("stamp"))
    }

    @Test fun missingKeysReadAsDefaults() {
        val prefs = prefs(emptyMap())
        assertNull(prefs.safeString("tidak-ada"))
        assertTrue(prefs.safeStringSet("tidak-ada").isEmpty())
        assertFalse(prefs.safeBoolean("tidak-ada"))
        assertEquals(3, prefs.safeInt("tidak-ada", 3))
    }
}
