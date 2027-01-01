package com.limaraya.raya.ui.components

import com.limaraya.raya.data.AccentMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RayaLauncherIconTest {
    @Test fun fixedModesHaveSeparateComponentIdsAndArtwork() {
        val choices = RayaLauncherIcon.selections
        // 41 Auto aliases + fixed Light/Dark for 20 appearance aliases
        // (6 Kala + 13 legacy curated + retired MonoBlue + Sarah).
        assertEquals(81, choices.size)
        assertEquals(81, choices.map { it.componentSuffix }.distinct().size)
        for (icon in RayaLauncherIcon.curatedEntries + RayaLauncherIcon.legacyAppearanceEntries) {
            val variants = choices.filter { it.icon == icon }
            assertEquals(LauncherIconAppearance.entries.toSet(), variants.map { it.appearance }.toSet())
        }
        for (icon in RayaLauncherIcon.curatedEntries) {
            assertEquals(3, LauncherIconAppearance.entries.map { icon.foregroundFor(it) }.distinct().size)
            assertEquals(3, LauncherIconAppearance.entries.map { icon.backgroundFor(it) }.distinct().size)
        }
        // Sarah tidak ditawarkan lagi (Nila = birunya), tapi alias
        // Auto/Light/Dark tetap terdaftar agar entri lama tidak hilang.
        assertTrue(RayaLauncherIcon.Sarah !in RayaLauncherIcon.curatedEntries)
        assertEquals(LauncherIconAppearance.entries.toSet(),
            choices.filter { it.icon == RayaLauncherIcon.Sarah }.map { it.appearance }.toSet())
        assertEquals("Blue", LauncherIconSelection(RayaLauncherIcon.Blue).componentSuffix)
        assertEquals("BlueDark", LauncherIconSelection(RayaLauncherIcon.Blue, LauncherIconAppearance.Dark).componentSuffix)
        assertEquals("SarahLight", LauncherIconSelection(RayaLauncherIcon.Sarah, LauncherIconAppearance.Light).componentSuffix)
    }

    @Test fun exactlySixKalaIconsCarryTheirThemeColor() {
        val expected = listOf(
            RayaLauncherIcon.Blue to AccentMode.Samudra,
            RayaLauncherIcon.Kirana to AccentMode.BenangMerah,
            RayaLauncherIcon.Aluna to AccentMode.Matahari,
            RayaLauncherIcon.Naya to AccentMode.Glasier,
            RayaLauncherIcon.Keira to AccentMode.RuangHijau,
            RayaLauncherIcon.Gold to AccentMode.CahayaPersik,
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

    @Test fun applyStepsEnableTargetBeforeDisablingOldAlias() {
        // Kasus gagal-sekali: alias lama Blue hidup, tujuan SarahLight
        // belum. Tujuan wajib aktif lebih dulu; tidak ada titik tanpa
        // entri launcher.
        val old = LauncherIconSelection(RayaLauncherIcon.Blue)
        val selected = LauncherIconSelection(
            RayaLauncherIcon.Sarah, LauncherIconAppearance.Light)
        assertEquals(
            listOf(
                LauncherIconApplyStep(selected, enable = true),
                LauncherIconApplyStep(old, enable = false),
            ),
            launcherIconApplySteps(listOf(old), selected),
        )
    }

    @Test fun applyStepsNeverDisableSelectedAndClearEveryOtherAlias() {
        val selected = LauncherIconSelection(
            RayaLauncherIcon.Naya, LauncherIconAppearance.Light)
        val others = listOf(
            LauncherIconSelection(RayaLauncherIcon.Blue),
            LauncherIconSelection(RayaLauncherIcon.Sarah, LauncherIconAppearance.Light),
        )
        // Tujuan belum hidup di antara dua alias lama (mis. fase satu
        // percobaan sebelumnya terputus): aktifkan dulu, matikan semua
        // yang lain, tujuan tidak pernah dimatikan.
        val steps = launcherIconApplySteps(others, selected)
        assertEquals(LauncherIconApplyStep(selected, enable = true), steps.first())
        assertEquals(others.toSet(), steps.drop(1).map { it.selection }.toSet())
        assertTrue(steps.drop(1).none { it.enable })
        assertFalse(steps.any { it.selection == selected && !it.enable })
        // Tujuan sudah hidup bersama alias lama: tinggal mematikan lama.
        val cleanup = launcherIconApplySteps(others + selected, selected)
        assertEquals(others.toSet(), cleanup.map { it.selection }.toSet())
        assertTrue(cleanup.none { it.enable })
    }

    @Test fun applyStepsEmptyWhenSelectedIsSoleEnabledAlias() {
        val selected = LauncherIconSelection(
            RayaLauncherIcon.Keira, LauncherIconAppearance.Light)
        assertEquals(emptyList<LauncherIconApplyStep>(),
            launcherIconApplySteps(listOf(selected), selected))
    }

    @Test fun iconApplyScheduledOnlyWhenReallyLeaving() {
        // Ganti konfigurasi bukan meninggalkan aplikasi.
        assertFalse(shouldScheduleIconApply(changingConfigurations = true))
        assertTrue(shouldScheduleIconApply(changingConfigurations = false))
    }
}
