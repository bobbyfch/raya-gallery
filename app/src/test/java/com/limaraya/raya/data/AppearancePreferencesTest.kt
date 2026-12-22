package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearancePreferencesTest {
    @Test fun gridAutoplayIsOptInAndIndependentOfViewer() {
        assertEquals(false, RayaSettings.fromMap(mapOf("gifAutoplay" to "true")).gifGridAutoplay)
        val settings = RayaSettings(gifAutoplay = false, gifGridAutoplay = true)
        val restored = RayaSettings.fromMap(settings.toMap())
        assertEquals(false, restored.gifAutoplay)
        assertEquals(true, restored.gifGridAutoplay)
    }

    @Test fun fontChoiceRoundTripsAndDefaultsOnLegacyOrUnknownValues() {
        for (font in FontMode.entries) {
            val settings = RayaSettings(fontMode = font, fontScale = 1.25f)
            val restored = RayaSettings.fromMap(settings.toMap())
            assertEquals(font, restored.fontMode)
            assertEquals(1.25f, restored.fontScale, 0.001f)
        }
        assertEquals(FontMode.Limaraya, RayaSettings.fromMap(emptyMap()).fontMode)
        assertEquals(FontMode.Limaraya, RayaSettings.fromMap(mapOf("fontMode" to "Unavailable")).fontMode)
        assertEquals(FontMode.Limaraya,
            RayaSettings(fontMode = FontMode.DmSans).resetSection(SettingsSection.Tampilan).fontMode)
    }

    @Test fun monochromeAccentDoesNotReplaceThemeOrExistingCharcoalChoice() {
        assertEquals(AccentMode.Monokrom, AccentMode.fromStored("Monokrom"))
        assertEquals(AccentMode.Arang, AccentMode.fromStored("Arang"))
        assertEquals(0xFF454545L, accentSeedArgb(AccentMode.Monokrom, 0L))
        assertEquals(false, isDarkTheme(ThemeMode.Terang, true))
        assertEquals(true, isDarkTheme(ThemeMode.Amoled, false))
    }
}
