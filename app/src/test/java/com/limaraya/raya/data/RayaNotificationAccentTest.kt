package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Warna bunga/aksen notifikasi mengikuti tema terpilih (26 Des 2026):
 * enam warna resmi persis seed Kala-nya, mode warisan tanpa seed
 * jatuh ke Samudra, kustom memakai warna tersimpan.
 */
class RayaNotificationAccentTest {
    @Test fun offeredAccentsUseTheirSeed() {
        val expected = mapOf(
            AccentMode.Samudra to 0xFF2948B8,
            AccentMode.BenangMerah to 0xFFE63A2E,
            AccentMode.Matahari to 0xFF131A3A,
            AccentMode.CahayaPersik to 0xFFFFB25E,
            AccentMode.Glasier to 0xFF8195E7,
            AccentMode.RuangHijau to 0xFFFF7A66,
        )
        assertEquals(AccentMode.offered.toSet() - AccentMode.MaterialYou, expected.keys)
        for ((mode, argb) in expected) {
            assertEquals(argb.toInt(), notificationAccentArgb(mode, 0L))
        }
        // Tiap tema menghasilkan warna bunga yang berbeda.
        assertEquals(expected.size, expected.values.toSet().size)
    }

    @Test fun seedlessLegacyModeFallsBackToSamudra() {
        assertEquals(
            notificationAccentArgb(AccentMode.Samudra, 0L),
            notificationAccentArgb(AccentMode.MaterialYou, 0L),
        )
    }

    @Test fun customAccentKeepsStoredColorOpaque() {
        assertEquals(
            0xFF123456.toInt(),
            notificationAccentArgb(AccentMode.Kustom, 0x123456L),
        )
        assertTrue(notificationAccentArgb(AccentMode.Kustom, 0L) != 0)
    }
}
