package com.limaraya.raya.ui.components

import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.accentSeedArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RayaLauncherIconTest {
    @Test fun fixedModesHaveSeparateComponentIdsAndArtwork() {
        val choices = RayaLauncherIcon.selections
        assertEquals(64, choices.size)
        assertEquals(64, choices.map { it.componentSuffix }.distinct().size)
        for (icon in RayaLauncherIcon.curatedEntries) {
            val variants = choices.filter { it.icon == icon }
            assertEquals(LauncherIconAppearance.entries.toSet(), variants.map { it.appearance }.toSet())
            assertEquals(3, LauncherIconAppearance.entries.map { icon.foregroundFor(it) }.distinct().size)
            assertEquals(3, LauncherIconAppearance.entries.map { icon.backgroundFor(it) }.distinct().size)
        }
        assertEquals(listOf(LauncherIconAppearance.Auto), choices.filter { it.icon == RayaLauncherIcon.Gold }.map { it.appearance })
        assertEquals("Blue", LauncherIconSelection(RayaLauncherIcon.Blue).componentSuffix)
        assertEquals("BlueDark", LauncherIconSelection(RayaLauncherIcon.Blue, LauncherIconAppearance.Dark).componentSuffix)
    }

    @Test fun fourteenCuratedIconsHaveDistinctIntendedRoles() {
        val expected = listOf(
            RayaLauncherIcon.Blue to AccentMode.Samudra,
            RayaLauncherIcon.MonoBlue to AccentMode.Samudra,
            RayaLauncherIcon.Spectrum to AccentMode.Anggrek,
            RayaLauncherIcon.Nebula to AccentMode.MerahMuda,
            RayaLauncherIcon.Aurora to AccentMode.Toska,
            RayaLauncherIcon.MonoAomori to AccentMode.Rimba,
            RayaLauncherIcon.Coral to AccentMode.Senja,
            RayaLauncherIcon.Ink to AccentMode.Monokrom,
            RayaLauncherIcon.Eclipse to AccentMode.Langit,
            RayaLauncherIcon.Color01 to AccentMode.MaterialYou,
            RayaLauncherIcon.Color02 to AccentMode.MaterialYou,
            RayaLauncherIcon.Color05 to AccentMode.MaterialYou,
            RayaLauncherIcon.Color07 to AccentMode.MaterialYou,
            RayaLauncherIcon.WhiteColor09 to AccentMode.MaterialYou,
        )
        assertEquals(expected, RayaLauncherIcon.curatedEntries.map { it to it.accentFor(36) })
        assertEquals(36, RayaLauncherIcon.entries.size)
        assertEquals(22, RayaLauncherIcon.entries.count { it.suggestedAccent == null })
    }

    @Test fun android11RetainsAccentForMulticolorWithoutWallpaperPalette() {
        for (icon in listOf(RayaLauncherIcon.Color01, RayaLauncherIcon.Color02, RayaLauncherIcon.Color05, RayaLauncherIcon.Color07, RayaLauncherIcon.WhiteColor09)) {
            assertNull(icon.accentFor(30))
            assertEquals(AccentMode.MaterialYou, icon.accentFor(31))
        }
        assertEquals(AccentMode.Samudra, RayaLauncherIcon.Blue.accentFor(30))
        assertEquals(AccentMode.Langit, RayaLauncherIcon.Eclipse.accentFor(30))
        assertEquals(AccentMode.Langit, AccentMode.fromStored("Langit"))
        assertNotEquals(accentSeedArgb(AccentMode.Samudra, 0), accentSeedArgb(AccentMode.Langit, 0))
        assertEquals(AccentMode.Samudra, RayaLauncherIcon.MonoBlue.accentFor(36))
    }
}
