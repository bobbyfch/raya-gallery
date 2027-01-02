package com.limaraya.raya.ui.theme

import androidx.compose.ui.graphics.Color
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.accentSeedArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RayaPaletteTest {
    @Test fun samudraKeepsTheBrandHueInLightModeAndReadsLegacyAlias() {
        assertEquals(0xFF2948B8L, accentSeedArgb(AccentMode.Samudra, 0))
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("Limaraya"))
        assertEquals(AccentMode.RuangHijau, AccentMode.fromStored("Olive"))
        assertEquals(AccentMode.BenangMerah, AccentMode.fromStored("Burgundy"))
        val scheme = rayaPresetColors(AccentMode.Samudra, 0, false, false)
        assertEquals(Bloom.artisticBlue, scheme.primary)
        assertEquals(Color.White, scheme.background)
        assertEquals(Bloom.mist, scheme.primaryContainer)
        val dark = rayaPresetColors(AccentMode.Samudra, 0, true, false)
        assertEquals(Bloom.paleBlue, dark.primary)
        assertEquals(Bloom.deepBlue, dark.primaryContainer)
        assertEquals(Bloom.dark, dark.background)
        assertTrue(contrastRatio(scheme.primary, scheme.surface) >= 4.5f)
    }

    @Test fun bulanNavySeedStaysExactAndSchemeStaysReadable() {
        assertEquals(0xFF131A3AL, accentSeedArgb(AccentMode.Matahari, 0))
        for (dark in listOf(false, true)) {
            val scheme = rayaPresetColors(AccentMode.Matahari, 0, dark, false)
            assertTrue(contrastRatio(scheme.primary, scheme.surface) >= 4.5f)
            assertTrue(contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5f)
        }
        assertEquals(
            listOf(0xFF2948B8L, 0xFFE63A2EL, 0xFF131A3AL, 0xFF8195E7L, 0xFFFF7A66L, 0xFFFFB25EL),
            (AccentMode.offered - AccentMode.MaterialYou).map { accentSeedArgb(it, 0) },
        )
    }

    @Test fun foregroundTokensReachAaAcrossPresetsAndExtremeCustomColors() {
        val options = AccentMode.entries.flatMap { mode ->
            if (mode == AccentMode.Kustom) {
                listOf(0xFF000000L, 0xFFFFFFFFL, 0xFFFFFF00L, 0xFF0000FFL).map { mode to it }
            } else listOf(mode to 0L)
        }
        for ((mode, argb) in options) {
            for ((dark, oled) in listOf(false to false, true to false, true to true)) {
                val scheme = rayaPresetColors(mode, argb, dark, oled)
                if (oled) assertEquals(Color.Black, scheme.surface)
                val pairs = listOf(
                    scheme.onPrimary to scheme.primary,
                    scheme.onSecondary to scheme.secondary,
                    scheme.onTertiary to scheme.tertiary,
                    scheme.onPrimaryContainer to scheme.primaryContainer,
                    scheme.onSecondaryContainer to scheme.secondaryContainer,
                    scheme.onTertiaryContainer to scheme.tertiaryContainer,
                    scheme.onSurface to scheme.surfaceContainerHighest,
                    scheme.onBackground to scheme.background,
                    scheme.onSurfaceVariant to scheme.surfaceVariant,
                    scheme.primary to scheme.surface,
                    scheme.inversePrimary to scheme.inverseSurface,
                    scheme.onError to scheme.error,
                    scheme.onErrorContainer to scheme.errorContainer,
                )
                pairs.forEachIndexed { index, (foreground, background) ->
                    val contrast = contrastRatio(foreground, background)
                    assertTrue("$mode/$argb dark=$dark oled=$oled, pair $index: $contrast", contrast >= 4.5f)
                }
            }
        }
    }
}
