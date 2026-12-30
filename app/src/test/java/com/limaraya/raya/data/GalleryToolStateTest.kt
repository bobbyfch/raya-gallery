package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryToolStateTest {
    @Test fun completeAiIndexCanSupplyBadgeWithoutOpeningOriginal() {
        assertEquals(null, ObservedAiLabel(null, unreadable = true).badgeObservation())
        assertEquals(BadgeFlags(ai = false), ObservedAiLabel(null).badgeObservation())
        assertEquals(BadgeFlags(ai = true),
            ObservedAiLabel(AiCollectionGroup(AiCollectionAction.Uncertain, "OpenAI")).badgeObservation())
    }

    @Test fun firstMeasuredTotalAndCompletionBypassProgressThrottle() {
        val ai = com.limaraya.raya.feature.collections.AutoScanPhase.Ai
        val initial = com.limaraya.raya.feature.collections.AutoScanProgress(ai, 0, 0)
        val known = initial.copy(processed = 2445, total = 5027)
        assertTrue(com.limaraya.raya.feature.collections.shouldPublishScanProgress(null, 0, initial))
        assertTrue(com.limaraya.raya.feature.collections.shouldPublishScanProgress(initial, 10, known))
        assertFalse(com.limaraya.raya.feature.collections.shouldPublishScanProgress(known, 10,
            known.copy(processed = 2446)))
        assertTrue(com.limaraya.raya.feature.collections.shouldPublishScanProgress(known, 1000,
            known.copy(processed = 2446)))
        assertTrue(com.limaraya.raya.feature.collections.shouldPublishScanProgress(known, 10,
            known.copy(processed = 5027)))
    }

    @Test fun aiReviewNeverDisplaysZeroOfZeroOverCachedInventory() {
        val ai = com.limaraya.raya.feature.collections.AutoScanPhase.Ai
        val smart = com.limaraya.raya.feature.collections.AutoScanPhase.Smart
        val initial = com.limaraya.raya.feature.collections.AutoScanProgress(ai, 0, 0)
        val review = { p: com.limaraya.raya.feature.collections.AutoScanProgress?, count: Int, total: Int ->
            com.limaraya.raya.feature.collections.aiReviewProgress(p, count, total)
        }
        assertEquals(null, review(initial, 0, 0))
        assertEquals(initial.copy(processed = 2451, total = 5027), review(initial, 2451, 5027))
        assertEquals(2451, review(initial.copy(processed = 2400, total = 5027), 2451, 5027)?.processed)
        assertEquals(2500, review(initial.copy(processed = 2500, total = 5027), 2451, 5027)?.processed)
        assertEquals(2451, review(initial.copy(processed = 4000, total = 8000), 2451, 5027)?.processed)
        assertEquals(2451, review(initial.copy(phase = smart, processed = 4000, total = 5027), 2451, 5027)?.processed)
    }

    @Test fun scanBudgetProtectsBrowsingAndOnlyRunsDemandedPhase() {
        val ai = com.limaraya.raya.feature.collections.AutoScanPhase.Ai
        val smart = com.limaraya.raya.feature.collections.AutoScanPhase.Smart
        val allowed = { phase: com.limaraya.raya.feature.collections.AutoScanPhase,
            visible: Boolean, demand: com.limaraya.raya.feature.collections.AutoScanPhase?, saver: Boolean ->
            com.limaraya.raya.feature.collections.scanAllowed(phase, visible, demand, saver)
        }
        assertFalse(allowed(ai, true, null, false))
        assertFalse(allowed(smart, true, ai, false))
        assertTrue(allowed(ai, true, ai, false))
        assertTrue(allowed(smart, false, null, false))
        assertFalse(allowed(ai, false, null, true))
    }

    @Test fun scanBudgetDefersThermalWorkWithoutBlockingExplicitModerateReview() {
        val phase = com.limaraya.raya.feature.collections.AutoScanPhase.Ai
        val allowed = { p: com.limaraya.raya.feature.collections.AutoScanPhase, visible: Boolean, demand: com.limaraya.raya.feature.collections.AutoScanPhase?, saver: Boolean, thermal: Int ->
            com.limaraya.raya.feature.collections.scanAllowed(p, visible, demand, saver, thermal)
        }
        assertTrue(allowed(phase, false, null, false, 1))
        assertFalse(allowed(phase, false, null, false, 2))
        assertTrue(allowed(phase, true, phase, true, 2))
        assertFalse(allowed(phase, true, phase, false, 3))
    }

    @Test fun scanBudgetKeepsNewestReviewAndOnePermit() {
        val budget = com.limaraya.raya.feature.collections.AutoScanBudget
        val ai = com.limaraya.raya.feature.collections.AutoScanPhase.Ai
        val smart = com.limaraya.raya.feature.collections.AutoScanPhase.Smart
        budget.appVisible = true
        budget.reviewHostActive = true
        val old = budget.enter(ai)
        val current = budget.enter(smart)
        try {
            budget.leave(old)
            assertTrue(budget.reviewing(smart))
            assertFalse(budget.reviewing(ai))
            assertTrue(budget.allows(smart, false))
            assertFalse(budget.allows(ai, false))
            assertTrue(budget.permit.tryLock())
            try { assertFalse(budget.permit.tryLock()) }
            finally { budget.permit.unlock() }
        } finally {
            budget.leave(current)
            budget.reviewHostActive = false
            budget.appVisible = false
        }
    }

    @Test fun weakMediaStoreRevisionsWorkWithoutPersistingAcrossUntrustedEpochs() {
        assertEquals("epoch", scanRevisionEpoch("epoch", 0, 100, 120, "process-a"))
        assertEquals("epoch", scanRevisionEpoch("epoch", 1, 0, 0, "process-b"))
        assertNotEquals(scanRevisionEpoch(null, 0, 0, 0, "process-a"),
            scanRevisionEpoch(null, 0, 0, 0, "process-b"))
        assertEquals(scanRevisionEpoch(null, 0, 0, 0, "process-a"),
            scanRevisionEpoch(null, 0, 0, 0, "process-a"))
        assertNotEquals(scanRevisionEpoch("epoch", 0, 0, 0, "process-a"),
            scanRevisionEpoch("epoch", 0, 0, 0, "process-b"))
    }

    @Test fun aiAndCleanupHaveIndependentUniqueQueueNames() {
        val ai = com.limaraya.raya.feature.collections.scanWorkName(
            com.limaraya.raya.feature.collections.AutoScanPhase.Ai)
        val smart = com.limaraya.raya.feature.collections.scanWorkName(
            com.limaraya.raya.feature.collections.AutoScanPhase.Smart)
        assertNotEquals(ai, smart)
        assertNotEquals("raya-auto-collections", ai)
        assertNotEquals("raya-auto-collections", smart)
    }

    @Test fun staleWorkerCannotClearAnotherPhaseOrReplacement() {
        val state = com.limaraya.raya.feature.collections.AutoCollectionsState
        val ai = com.limaraya.raya.feature.collections.AutoScanPhase.Ai
        val smart = com.limaraya.raya.feature.collections.AutoScanPhase.Smart
        val old = java.util.UUID.randomUUID()
        val fresh = java.util.UUID.randomUUID()
        val cleanup = java.util.UUID.randomUUID()
        try {
            state.start(ai, old)
            state.start(smart, cleanup)
            state.report(smart, cleanup, com.limaraya.raya.feature.collections.AutoScanProgress(smart, 2, 7))
            state.start(ai, fresh)
            state.report(ai, fresh, com.limaraya.raya.feature.collections.AutoScanProgress(ai, 8, 12))
            state.finish(ai, old)
            assertEquals(8, state.aiProgress.value?.processed)
            assertEquals(2, state.smartProgress.value?.processed)
            state.finish(ai, fresh)
            assertEquals(null, state.aiProgress.value)
            assertEquals(2, state.smartProgress.value?.processed)
        } finally {
            state.reset(ai)
            state.reset(smart)
        }
    }

    @Test fun revisionsChangeForVolumeRebuildInPlaceEditAndFileRename() {
        val original = listOf("volume-revision", "sd-card", "content://media/external/images/media/1",
            "image/jpeg", "lampu.jpg", "Pictures/Unsorted/", 84L, 123L, 90L, 640L)
        val first = galleryToolRevision(original)
        assertEquals(first, galleryToolRevision(original.toList()))
        assertTrue(first.matches(Regex("[0-9a-f]{64}")))
        assertFalse(first.contains("lampu"))
        for (index in original.indices) {
            val changed = original.toMutableList().also { it[index] = "changed" }
            assertNotEquals("field $index", first, galleryToolRevision(changed))
        }
        assertNotEquals(galleryToolRevision(listOf("a", "bc")), galleryToolRevision(listOf("ab", "c")))
    }

    @Test fun receiptPersistsOnlyKnownFailuresAndNeverPermitsRetryAfterUncertainInterruption() {
        val folder = SelectionFolder("external_primary", "Pictures/Work/", "Work")
        val row = FolderRetryRow("a".repeat(64), folder, "volume-revision")
        val receipt = FolderTransferReceipt(
            SelectionTransferMode.Copy, SelectionTransferProgress(total = 15, processed = 12,
                succeeded = 9, failed = 1, skipped = 2), inProgress = false, stopped = true, retry = listOf(row),
        )
        fun roundTrip(value: FolderTransferReceipt): FolderTransferReceipt {
            val buffer = ByteArrayOutputStream()
            DataOutputStream(buffer).use { FolderTransferReceipts.write(it, value) }
            return DataInputStream(ByteArrayInputStream(buffer.toByteArray())).use {
                checkNotNull(FolderTransferReceipts.read(it))
            }
        }
        assertEquals(receipt, roundTrip(receipt))
        assertEquals(3, roundTrip(receipt).progress.remaining)
        assertTrue(roundTrip(receipt.copy(inProgress = true)).retry.isEmpty())
    }

    @Test fun aiCacheRecordsReadableNoLabelButDoesNotConfuseItWithAnUnreadableItem() {
        val noLabel = "a".repeat(64)
        val withLabel = "b".repeat(64)
        val unreadable = "d".repeat(64)
        val rows = mapOf(noLabel to ObservedAiLabel(null),
            // Gagal baca diingat per revisi agar pemindaian otomatis
            // berhenti, bukan mengulang file yang sama selamanya.
            unreadable to ObservedAiLabel(null, unreadable = true),
            withLabel to ObservedAiLabel(AiCollectionGroup(AiCollectionAction.Edited, "Google")))
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { AiCollectionsCache.write(it, rows) }
        val restored = DataInputStream(ByteArrayInputStream(buffer.toByteArray())).use(AiCollectionsCache::read)
        assertEquals(rows, restored)
        assertFalse(restored.containsKey("c".repeat(64)))
        // Tiga baris revisi 64 char + header; tetap ringkas per baris.
        assertTrue(buffer.size() < 280)
    }

    @Test fun aiCacheRejectsUnknownGroupsFromPreviousResolverVersion() {
        val oldCache = ByteArrayOutputStream()
        DataOutputStream(oldCache).use { output ->
            output.writeInt(1)
            output.writeUTF(AI_LABEL_DB_VERSION)
            output.writeInt(1)
            output.writeUTF("a".repeat(64))
            output.writeInt(AiCollectionAction.Uncertain.ordinal)
            output.writeUTF("")
        }
        val restored = DataInputStream(ByteArrayInputStream(oldCache.toByteArray())).use(AiCollectionsCache::read)
        assertTrue(restored.isEmpty())
    }

    @Test fun retryNeverIncludesSucceededSkippedOrChangedSources() {
        val retryable = SelectionTransferStatus.entries.filter { it.canRetryFolderTransfer() }.toSet()
        assertEquals(
            setOf(SelectionTransferStatus.PermissionDenied, SelectionTransferStatus.ReadFailed,
                SelectionTransferStatus.WriteFailed, SelectionTransferStatus.VerificationFailed),
            retryable,
        )
    }

    @Test fun aiCacheV3IsCompactAndStillReadsV2() {
        // 1.000 baris provider sama: format v3 ~34 byte/baris (revisi
        // mentah + kamus provider), jauh di bawah ~72 byte/baris v2.
        val rows = (0 until 1_000).associate { i ->
            "%064x".format(i) to ObservedAiLabel(
                AiCollectionGroup(AiCollectionAction.Generated, "OpenAI"))
        }
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { AiCollectionsCache.write(it, rows) }
        assertTrue("v3 ${buffer.size()} byte", buffer.size() < 36_000)
        val restored = DataInputStream(ByteArrayInputStream(buffer.toByteArray()))
            .use(AiCollectionsCache::read)
        assertEquals(rows, restored)
        // Provider dibagikan satu String, bukan salinan per baris.
        val providers = restored.values.map { it.group?.provider }
        assertSame(providers[0], providers[999])

        // Berkas v2 lama tetap terbaca: upgrade tidak memindai ulang.
        val legacy = ByteArrayOutputStream()
        DataOutputStream(legacy).use { output ->
            output.writeInt(2)
            output.writeUTF(AI_LABEL_DB_VERSION)
            output.writeInt(2)
            output.writeUTF("a".repeat(64))
            output.writeInt(AiCollectionAction.Edited.ordinal)
            output.writeUTF("Google")
            output.writeUTF("b".repeat(64))
            output.writeInt(-2)
        }
        val migrated = DataInputStream(ByteArrayInputStream(legacy.toByteArray()))
            .use(AiCollectionsCache::read)
        assertEquals(ObservedAiLabel(AiCollectionGroup(AiCollectionAction.Edited, "Google")),
            migrated["a".repeat(64)])
        assertEquals(ObservedAiLabel(null, unreadable = true), migrated["b".repeat(64)])
    }
}
