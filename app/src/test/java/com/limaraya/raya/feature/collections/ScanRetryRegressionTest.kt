package com.limaraya.raya.feature.collections

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ScanRetryRegressionTest {
    @Test fun failedCacheWriteDoesNotStartRetryAndCancellationPropagates() = runBlocking {
        val phase = AutoScanPhase.Ai
        try {
            AutoCollectionsState.reset(phase)
            assertFalse(resetScanCacheForRetry(phase) { throw IOException("disk full") })
            assertEquals(AutoScanStatus.Failed, AutoCollectionsState.statusFor(phase).value)
            assertTrue(resetScanCacheForRetry(phase) {})
            try {
                resetScanCacheForRetry(phase) { throw CancellationException("cancelled") }
                fail("Cancellation must propagate")
            } catch (_: CancellationException) {}
        } finally {
            AutoCollectionsState.reset(phase)
        }
    }
}
