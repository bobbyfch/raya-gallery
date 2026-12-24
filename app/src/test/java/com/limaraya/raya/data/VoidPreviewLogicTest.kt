package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoidPreviewLogicTest {
    @Test
    fun reportsObservedInputOnlyForVerifiedOutputsAndReadableHeaders() {
        val report = summarizeVoidPreview(
            selected = 6,
            observations = listOf(
                VoidSourceObservation(true, setOf(VoidTraceCategory.Gps, VoidTraceCategory.DeviceExif)),
                VoidSourceObservation(true, setOf(VoidTraceCategory.AiCredentials)),
                VoidSourceObservation(false, setOf(VoidTraceCategory.Gps)),
            ),
            formats = setOf("JPG", "WEBP"),
            bytes = 1024,
            unsupported = 1,
            notVerified = 1,
            limitReached = 1,
        )
        assertEquals(3, report.verified)
        assertEquals(1, report.unknownSources)
        assertEquals(1, report.detected[VoidTraceCategory.Gps])
        assertEquals(1, report.detected[VoidTraceCategory.AiCredentials])
        assertEquals(1, report.unsupported)
        assertEquals(1, report.notVerified)
        assertEquals(1, report.limitReached)
    }

    @Test
    fun unreadableAndFailedAreNotCountedAsRemovedMetadata() {
        val report = summarizeVoidPreview(
            selected = 3,
            observations = listOf(VoidSourceObservation(false, emptySet())),
            formats = setOf("PNG"),
            bytes = 12,
            unsupported = 1,
            notVerified = 1,
            limitReached = 0,
        )
        assertTrue(report.detected.isEmpty())
        assertEquals(1, report.unknownSources)
        assertEquals(1, report.verified)
    }

    @Test
    fun distinguishesFailedPreparationReasonsWithoutClaimingUnsupportedAsVerified() {
        val reasons = mapOf(VoidFailureReason.Decode to 1, VoidFailureReason.Verify to 2)
        val report = summarizeVoidPreview(5, listOf(VoidSourceObservation(true, emptySet())),
            setOf("JPG"), 1200, 1, 3, 0, reasons)
        assertEquals(1, report.verified)
        assertEquals(1, report.unsupported)
        assertEquals(3, report.notVerified)
        assertEquals(reasons, report.failureReasons)
    }

    @Test(expected = IllegalArgumentException::class)
    fun failureCountCannotExceedActualFailures() {
        summarizeVoidPreview(1, emptyList(), emptySet(), 0, 0, 1, 0, mapOf(VoidFailureReason.Verify to 2))
    }

    @Test(expected = IllegalArgumentException::class)
    fun inconsistentCountsCannotClaimSuccess() {
        summarizeVoidPreview(10, emptyList(), emptySet(), 0, 0, 0, 0)
    }
}
