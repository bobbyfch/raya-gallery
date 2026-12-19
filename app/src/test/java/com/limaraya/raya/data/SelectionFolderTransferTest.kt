package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionFolderTransferTest {
    private val destination = SelectionFolder("external_primary", "Pictures/Work/", "Work")

    @Test fun normalizesVisibleRelativePathButRejectsTraversal() {
        assertEquals("DCIM/Camera/", selectionFolderPath("DCIM/Camera"))
        assertEquals("Pictures/Raya Fajar/", selectionFolderPath("Pictures/Raya Fajar/"))
        for (bad in listOf("/DCIM", "DCIM/../Pictures", "DCIM/./Camera", "DCIM//Camera", "a\\b", "a\nb", "")) {
            assertNull(bad, selectionFolderPath(bad))
        }
    }

    @Test fun sameFolderIsNoOpButSamePathOnAnotherVolumeCanBeCopied() {
        assertEquals(
            SelectionTransferStatus.SameFolder,
            selectionTransferBlock("external_primary", "Pictures/Work", destination, SelectionTransferMode.Copy),
        )
        assertNull(selectionTransferBlock("card-1", "Pictures/Work", destination, SelectionTransferMode.Copy))
        assertEquals(
            SelectionTransferStatus.CrossVolumeMove,
            selectionTransferBlock("card-1", "Pictures/Work", destination, SelectionTransferMode.Move),
        )
        assertNull(selectionTransferBlock("external_primary", "Pictures/Old", destination, SelectionTransferMode.Move))
    }

    @Test fun rejectsSyntheticVolumesAndInvalidTargets() {
        assertEquals(
            SelectionTransferStatus.Unsupported,
            selectionTransferBlock("external", "Pictures/Old", destination, SelectionTransferMode.Copy),
        )
        assertEquals(
            SelectionTransferStatus.Unsupported,
            selectionTransferBlock("card-1", "Pictures/Old", destination.copy(path = "../"), SelectionTransferMode.Copy),
        )
    }

    @Test fun tenThousandResultsHaveBoundedApprovalBatchesAndProgress() {
        val total = 10_000
        val chunks = (0 until total).asSequence().chunked(FOLDER_WRITE_CHUNK)
        var progress = SelectionTransferProgress(total)
        var count = 0
        for (chunk in chunks) {
            assertTrue(chunk.size <= 1000)
            count++
            for (item in chunk) {
                val status = when (item % 4) {
                    0 -> SelectionTransferStatus.Copied
                    1 -> SelectionTransferStatus.Moved
                    2 -> SelectionTransferStatus.CrossVolumeMove
                    else -> SelectionTransferStatus.VerificationFailed
                }
                progress = progress.record(status)
            }
        }
        assertEquals(10, count)
        assertEquals(total, progress.processed)
        assertEquals(5_000, progress.succeeded)
        assertEquals(2_500, progress.skipped)
        assertEquals(2_500, progress.failed)
        assertEquals(0, progress.remaining)
    }
}
