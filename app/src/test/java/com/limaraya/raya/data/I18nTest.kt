package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class I18nTest {
    @Test fun perAppLanguageTagsMatchLocalesConfig() {
        assertEquals("en", perAppLanguageTag(LanguageMode.English))
        assertEquals("id", perAppLanguageTag(LanguageMode.Indonesia))
        assertNull(perAppLanguageTag(LanguageMode.System))
    }

    @Test fun systemModeFollowsSystemLanguage() {
        assertEquals(AppLanguage.Indonesia, resolveLanguage(LanguageMode.System, "id"))
        assertEquals(AppLanguage.Indonesia, resolveLanguage(LanguageMode.System, "in"))
        assertEquals(AppLanguage.English, resolveLanguage(LanguageMode.System, "en"))
        assertEquals(AppLanguage.English, resolveLanguage(LanguageMode.System, "ja"))
    }
}
