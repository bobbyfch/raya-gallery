package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearancePreferencesTest {
    @Test fun gifGridChoiceRoundTrips() {
        // Putar GIF di grid kembali jadi pilihan pengguna (26 Des 2026).
        assertEquals(true, RayaSettings.fromMap(mapOf("gifGridAutoplay" to "true")).gifGridAutoplay)
        assertEquals(false, RayaSettings().gifGridAutoplay)
        val settings = RayaSettings(gifAutoplay = false, gifGridAutoplay = true)
        val restored = RayaSettings.fromMap(settings.toMap())
        assertEquals(false, restored.gifAutoplay)
        assertEquals(true, restored.gifGridAutoplay)
    }

    @Test fun fontChoiceIsLimarayaOrSystemAndDmSansMigrates() {
        for (font in listOf(FontMode.Limaraya, FontMode.System)) {
            val settings = RayaSettings(fontMode = font, fontScale = 1.25f)
            val restored = RayaSettings.fromMap(settings.toMap())
            assertEquals(font, restored.fontMode)
            assertEquals(1.25f, restored.fontScale, 0.001f)
        }
        assertEquals(FontMode.Limaraya,
            RayaSettings.fromMap(mapOf("fontMode" to "DmSans")).fontMode)
        assertEquals(FontMode.Limaraya, RayaSettings.fromMap(emptyMap()).fontMode)
        assertEquals(FontMode.Limaraya, RayaSettings.fromMap(mapOf("fontMode" to "Unavailable")).fontMode)
    }

    @Test fun legacyMonochromeAndCharcoalMigrateToBobby() {
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("Monokrom"))
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("Arang"))
        assertEquals(false, isDarkTheme(ThemeMode.Terang, true))
        assertEquals(true, isDarkTheme(ThemeMode.Amoled, false))
    }
}
