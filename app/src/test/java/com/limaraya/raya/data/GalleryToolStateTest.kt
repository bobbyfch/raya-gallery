package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryToolStateTest {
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
}
