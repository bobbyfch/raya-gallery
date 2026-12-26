package com.limaraya.raya.ui.components

import com.limaraya.raya.data.AccentMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RayaLauncherIconTest {
    @Test fun fixedModesHaveSeparateComponentIdsAndArtwork() {
        val choices = RayaLauncherIcon.selections
        // 41 Auto aliases + fixed Light/Dark for 19 appearance aliases
        // (6 member + 12 legacy curated + retired MonoBlue).
        assertEquals(79, choices.size)
        assertEquals(79, choices.map { it.componentSuffix }.distinct().size)
        for (icon in RayaLauncherIcon.curatedEntries + RayaLauncherIcon.legacyAppearanceEntries) {
            val variants = choices.filter { it.icon == icon }
            assertEquals(LauncherIconAppearance.entries.toSet(), variants.map { it.appearance }.toSet())
        }
        for (icon in RayaLauncherIcon.curatedEntries) {
            assertEquals(3, LauncherIconAppearance.entries.map { icon.foregroundFor(it) }.distinct().size)
            assertEquals(3, LauncherIconAppearance.entries.map { icon.backgroundFor(it) }.distinct().size)
        }
        assertEquals(listOf(LauncherIconAppearance.Auto),
            choices.filter { it.icon == RayaLauncherIcon.Gold }.map { it.appearance })
        assertEquals("Blue", LauncherIconSelection(RayaLauncherIcon.Blue).componentSuffix)
        assertEquals("BlueDark", LauncherIconSelection(RayaLauncherIcon.Blue, LauncherIconAppearance.Dark).componentSuffix)
        assertEquals("SarahLight", LauncherIconSelection(RayaLauncherIcon.Sarah, LauncherIconAppearance.Light).componentSuffix)
    }

    @Test fun exactlySixMemberIconsCarryTheirThemeColor() {
        val expected = listOf(
            RayaLauncherIcon.Blue to AccentMode.Samudra,
            RayaLauncherIcon.Sarah to AccentMode.BenangMerah,
            RayaLauncherIcon.Kirana to AccentMode.Matahari,
            RayaLauncherIcon.Aluna to AccentMode.CahayaPersik,
            RayaLauncherIcon.Naya to AccentMode.Glasier,
            RayaLauncherIcon.Keira to AccentMode.RuangHijau,
        )
        assertEquals(expected, RayaLauncherIcon.curatedEntries.map { it to it.accentFor(36) })
        assertEquals(41, RayaLauncherIcon.entries.size)
        assertEquals(35, RayaLauncherIcon.entries.count { it.suggestedAccent == null })
    }

    @Test fun legacyIconsSuggestNoAccentAndStayRegistered() {
        for (icon in RayaLauncherIcon.legacyAppearanceEntries) {
            assertNull(icon.accentFor(36))
        }
        assertNull(RayaLauncherIcon.Color01.accentFor(30))
        assertEquals(AccentMode.Samudra, RayaLauncherIcon.Blue.accentFor(30))
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("Langit"))
    }

    @Test fun pendingIconRoundTripsAndRejectsGarbage() {
        val pending = LauncherIconSelection(
            RayaLauncherIcon.Keira, LauncherIconAppearance.Light)
        assertEquals(pending, decodePendingIcon(pending.encodePending()))
        assertEquals(
            LauncherIconSelection(RayaLauncherIcon.Blue),
            decodePendingIcon("Blue|Auto"))
        assertNull(decodePendingIcon(null))
        assertNull(decodePendingIcon(""))
        assertNull(decodePendingIcon("Keira"))
        assertNull(decodePendingIcon("TidakAda|Light"))
        assertNull(decodePendingIcon("Keira|Ungu"))
        assertNull(decodePendingIcon("Keira|Light|Ekstra"))
    }

    @Test fun displayedSelectionPrefersPendingOverEnabled() {
        val enabled = LauncherIconSelection(
            RayaLauncherIcon.Blue, LauncherIconAppearance.Light)
        val pending = LauncherIconSelection(
            RayaLauncherIcon.Sarah, LauncherIconAppearance.Light)
        assertEquals(pending, displayedIconSelection(pending, enabled))
        assertEquals(enabled, displayedIconSelection(null, enabled))
    }

    @Test fun applyOutcomeKeepsQueueOnFailureAndNewerChoice() {
        val applied = LauncherIconSelection(
            RayaLauncherIcon.Sarah, LauncherIconAppearance.Light)
        val newer = LauncherIconSelection(
            RayaLauncherIcon.Naya, LauncherIconAppearance.Light)
        // Sukses mengosongkan slot yang sama.
        assertNull(pendingIconAfterApply(applied, applied, success = true))
        // Gagal mempertahankan antrean untuk percobaan berikutnya.
        assertEquals(applied, pendingIconAfterApply(applied, applied, success = false))
        // Pilihan lebih baru tidak ikut terhapus oleh hasil yang lama.
        assertEquals(newer, pendingIconAfterApply(newer, applied, success = true))
        assertEquals(newer, pendingIconAfterApply(newer, applied, success = false))
        assertNull(pendingIconAfterApply(null, applied, success = true))
    }
}
