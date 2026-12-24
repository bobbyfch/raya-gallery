package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PinLockoutLogicTest {

    @Test
    fun `delay starts at fifth failure and caps at five minutes`() {
        assertEquals(0L, pinLockoutDelayMs(4))
        assertEquals(30_000L, pinLockoutDelayMs(5))
        assertEquals(60_000L, pinLockoutDelayMs(6))
        assertEquals(300_000L, pinLockoutDelayMs(9))
        assertEquals(300_000L, pinLockoutDelayMs(100))
    }

    @Test
    fun `moving wall clock forward does not cut lockout in same boot`() {
        // Jeda 30 dtk mulai elapsed=100_000, boot 7; 10 dtk kemudian jam
        // dinding dimajukan 1 jam: sisa tetap 20 dtk.
        val remaining = pinLockoutRemainingMs(
            durationMs = 30_000L,
            startedElapsedMs = 100_000L,
            storedBootCount = 7,
            lockedUntilWallMs = 1_000_000L + 30_000L,
            nowElapsedMs = 110_000L,
            nowBootCount = 7,
            nowWallMs = 1_000_000L + 3_600_000L,
        )
        assertEquals(20_000L, remaining)
    }

    @Test
    fun `lockout expires by monotonic clock`() {
        val remaining = pinLockoutRemainingMs(
            durationMs = 30_000L,
            startedElapsedMs = 100_000L,
            storedBootCount = 7,
            lockedUntilWallMs = 1_030_000L,
            nowElapsedMs = 131_000L,
            nowBootCount = 7,
            nowWallMs = 1_000_000L,
        )
        assertEquals(0L, remaining)
    }

    @Test
    fun `after reboot wall clock is capped at the original duration`() {
        // Jam dimundurkan sesudah reboot: sisa tidak melebihi durasi awal.
        val remaining = pinLockoutRemainingMs(
            durationMs = 30_000L,
            startedElapsedMs = 100_000L,
            storedBootCount = 7,
            lockedUntilWallMs = 1_030_000L,
            nowElapsedMs = 5_000L,
            nowBootCount = 8,
            nowWallMs = 0L,
        )
        assertEquals(30_000L, remaining)
    }

    @Test
    fun `legacy state without duration is capped at five minutes`() {
        val remaining = pinLockoutRemainingMs(
            durationMs = 0L,
            startedElapsedMs = 0L,
            storedBootCount = -1,
            lockedUntilWallMs = 10_000_000L,
            nowElapsedMs = 0L,
            nowBootCount = 3,
            nowWallMs = 0L,
        )
        assertEquals(300_000L, remaining)
    }

    @Test
    fun `skipped album items are not remaining work`() {
        val progress = VaultAlbumCopyProgress(total = 10, attempted = 7, copied = 7, skipped = 3)
        assertEquals(0, progress.remaining)
    }
}
