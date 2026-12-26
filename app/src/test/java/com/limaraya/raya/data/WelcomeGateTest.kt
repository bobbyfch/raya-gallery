package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeGateTest {

    @Test
    fun `fresh install tanpa akses tampil sambutan`() {
        assertEquals(
            WelcomeGate.ShowWelcome,
            welcomeGate(OnboardingStage.NotStarted, hasMediaAccess = false, external = false),
        )
        assertEquals(
            WelcomeGate.ShowWelcome,
            welcomeGate(OnboardingStage.Started, hasMediaAccess = false, external = false),
        )
    }

    @Test
    fun `sambutan berjalan tetap tampil sesudah media diizinkan`() {
        // Langkah opsional tidak dilewati diam-diam.
        assertEquals(
            WelcomeGate.ShowWelcome,
            welcomeGate(OnboardingStage.Started, hasMediaAccess = true, external = false),
        )
    }

    @Test
    fun `pengguna lama berakses tidak disambut ulang`() {
        assertEquals(
            WelcomeGate.EnterAndMarkDone,
            welcomeGate(OnboardingStage.NotStarted, hasMediaAccess = true, external = false),
        )
        assertEquals(
            WelcomeGate.Enter,
            welcomeGate(OnboardingStage.Done, hasMediaAccess = true, external = false),
        )
    }

    @Test
    fun `akses dicabut sesudah onboarding jadi gate izin`() {
        assertEquals(
            WelcomeGate.ShowPermissionGate,
            welcomeGate(OnboardingStage.Done, hasMediaAccess = false, external = false),
        )
    }

    @Test
    fun `berkas eksternal eksplisit tidak terblokir`() {
        for (stage in OnboardingStage.entries) {
            assertEquals(
                WelcomeGate.EnterExternal,
                welcomeGate(stage, hasMediaAccess = false, external = true),
            )
        }
    }

    @Test
    fun `operasi kecil cepat tidak pernah tampil`() {
        assertFalse(fileOperationShouldShow(total = 3, elapsedMs = 0))
        assertFalse(fileOperationShouldShow(total = 9, elapsedMs = 2_999))
        assertTrue(fileOperationShouldShow(total = 3, elapsedMs = 3_000))
    }

    @Test
    fun `operasi besar tampil lebih awal tapi bukan dari berkas pertama`() {
        assertFalse(fileOperationShouldShow(total = 500, elapsedMs = 0))
        assertFalse(fileOperationShouldShow(total = 500, elapsedMs = 1_499))
        assertTrue(fileOperationShouldShow(total = 500, elapsedMs = 1_500))
    }

    @Test
    fun `update notifikasi dibatasi persen dan waktu`() {
        assertTrue(fileOperationShouldNotify(sinceLastMs = 0, percent = 0, lastPercent = -1))
        assertFalse(fileOperationShouldNotify(sinceLastMs = 10_000, percent = 5, lastPercent = 5))
        assertFalse(fileOperationShouldNotify(sinceLastMs = 499, percent = 6, lastPercent = 5))
        assertTrue(fileOperationShouldNotify(sinceLastMs = 500, percent = 6, lastPercent = 5))
    }

    @Test
    fun `notifyUpdates round trip dan default hidup`() {
        assertTrue(RayaSettings().notifyUpdates)
        val off = RayaSettings(notifyUpdates = false)
        assertFalse(RayaSettings.fromMap(off.toMap()).notifyUpdates)
        // Cadangan lama tanpa kunci: hidup.
        assertTrue(RayaSettings.fromMap(emptyMap()).notifyUpdates)
        // Reset seksi Perangkat menghidupkan kembali.
        assertTrue(off.resetSection(SettingsSection.Perangkat).notifyUpdates)
    }
}
