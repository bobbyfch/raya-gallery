package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class BatchRenamePlanTest {
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private fun media(
        name: String = "IMG_001.JPG",
        album: String = "Trip / 2026",
        key: String = "photo",
        volume: String = "external_primary",
        time: Long = Instant.parse("2026-12-21T19:00:00Z").toEpochMilli(),
    ) = RenameCandidate(key, volume, "DCIM/Camera/", name, album, time)

    @Test fun patternsPreserveExactExtensionAndUseLocalDate() {
        val item = media()
        assertEquals("Holiday-001.JPG", batchRenameName(item, BatchRenamePattern.Sequence, " Holiday ", 1))
        assertEquals("2026-12-22-002.JPG", batchRenameName(item, BatchRenamePattern.Date, "", 2, jakarta))
        assertEquals("Trip _ 2026-003.JPG", batchRenameName(item, BatchRenamePattern.Album, "", 3))
        assertEquals("IMG_001-004.JPG", batchRenameName(item, BatchRenamePattern.Original, "", 4))
        assertEquals("undated-001.mp4", batchRenameName(media(name="clip.mp4", time=0), BatchRenamePattern.Date, "", 1, jakarta))
    }

    @Test fun rejectsUnsafePrefixesExtensionsAndOversizeNames() {
        assertNull(batchRenameName(media(), BatchRenamePattern.Sequence, "../tmp", 1))
        assertNull(batchRenameName(media(), BatchRenamePattern.Sequence, "\u202Evil", 1))
        assertNull(batchRenameName(media(), BatchRenamePattern.Sequence, "x".repeat(65), 1))
        assertNull(batchRenameName(media(name="noext"), BatchRenamePattern.Sequence, "Trip", 1))
        assertNull(batchRenameName(media(name=".jpg"), BatchRenamePattern.Sequence, "Trip", 1))
        assertNull(batchRenameName(media(name="x".repeat(238)+".jpg"), BatchRenamePattern.Original, "", 1))
        assertFalse(validRenameTarget("IMG.JPG", "IMG.png"))
        assertFalse(validRenameTarget("IMG.JPG", "../IMG.JPG"))
        assertTrue(validRenameTarget("IMG.JPG", "Bali-001.JPG"))
    }

    @Test fun conflictsAreCaseInsensitiveButVolumeScoped() {
        val item = media()
        val existing = batchFileConflictKey("EXTERNAL_PRIMARY", "dcim/camera", "trip-001.jpg")
        assertEquals(RenameDisposition.Conflict, batchRenameDrafts(listOf(item), setOf(existing),
            BatchRenamePattern.Sequence, "Trip").single().status)
        assertEquals(RenameDisposition.Ready, batchRenameDrafts(listOf(media(volume="sdcard")), setOf(existing),
            BatchRenamePattern.Sequence, "Trip").single().status)
    }

    @Test fun selectedFilesAreNeverSwappedAndExactMatchesStayUnchanged() {
        val occupied = media(name="Trip-001.JPG", key="occupied")
        val proposed = media(key="other")
        val drafts = batchRenameDrafts(listOf(proposed, occupied), emptySet(), BatchRenamePattern.Sequence, "Trip")
        assertEquals(RenameDisposition.Conflict, drafts.first().status)
        assertEquals(RenameDisposition.Ready, drafts.last().status)
        assertEquals(RenameDisposition.Unchanged, batchRenameDrafts(listOf(occupied), emptySet(),
            BatchRenamePattern.Sequence, "Trip").single().status)
        assertEquals(RenameDisposition.Conflict, batchRenameDrafts(listOf(occupied), emptySet(),
            BatchRenamePattern.Sequence, "trip").single().status)
    }

    @Test fun duplicateSelectionAndOutOfScopeBatchesAreRejected() {
        assertTrue(batchRenameDrafts(listOf(media(), media()), emptySet(), BatchRenamePattern.Sequence, "Trip").isEmpty())
        assertTrue(batchRenameDrafts((1..101).map { media(key="item$it") }, emptySet(), BatchRenamePattern.Sequence, "Trip").isEmpty())
    }
}
