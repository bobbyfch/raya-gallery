package com.limaraya.raya.ui.components

import com.limaraya.raya.data.AccentMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RayaLauncherIconTest {
    @Test fun twelveCuratedIconsHaveDistinctIntendedRoles() {
        val expected = listOf(
            RayaLauncherIcon.Blue to AccentMode.Samudra,
            RayaLauncherIcon.Spectrum to AccentMode.Anggrek,
            RayaLauncherIcon.Nebula to AccentMode.MerahMuda,
            RayaLauncherIcon.Aurora to AccentMode.Toska,
            RayaLauncherIcon.MonoAomori to AccentMode.Rimba,
            RayaLauncherIcon.Coral to AccentMode.Senja,
            RayaLauncherIcon.Ink to AccentMode.Monokrom,
            RayaLauncherIcon.Color01 to AccentMode.MaterialYou,
            RayaLauncherIcon.Color02 to AccentMode.MaterialYou,
            RayaLauncherIcon.Color05 to AccentMode.MaterialYou,
            RayaLauncherIcon.Color07 to AccentMode.MaterialYou,
            RayaLauncherIcon.WhiteColor09 to AccentMode.MaterialYou,
        )
        assertEquals(expected, RayaLauncherIcon.curatedEntries.map { it to it.accentFor(36) })
        assertEquals(36, RayaLauncherIcon.entries.size)
        assertEquals(24, RayaLauncherIcon.entries.count { it.suggestedAccent == null })
    }

    @Test fun android11RetainsAccentForMulticolorWithoutWallpaperPalette() {
        for (icon in listOf(RayaLauncherIcon.Color01, RayaLauncherIcon.Color02, RayaLauncherIcon.Color05, RayaLauncherIcon.Color07, RayaLauncherIcon.WhiteColor09)) {
            assertNull(icon.accentFor(30))
            assertEquals(AccentMode.MaterialYou, icon.accentFor(31))
        }
        assertEquals(AccentMode.Samudra, RayaLauncherIcon.Blue.accentFor(30))
        assertNull(RayaLauncherIcon.MonoBlue.accentFor(36))
    }
}
