package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryCollectionViewsTest {
    @Test fun aiGroupsActionsAndDoesNotPromoteFilenameProvider() {
        assertEquals(AiCollectionGroup(AiCollectionAction.Generated, "OpenAI"),
            aiCollectionGroup(AiProvenance(AiMediaAction.Generated, "OpenAI", evidence = "Metadata")))
        assertEquals(AiCollectionGroup(AiCollectionAction.Edited, "Adobe"),
            aiCollectionGroup(AiProvenance(AiMediaAction.Edited, "Adobe", evidence = "Metadata")))
        assertEquals(AiCollectionGroup(AiCollectionAction.Uncertain, null),
            aiCollectionGroup(AiProvenance(AiMediaAction.Possible, "OpenAI", evidence = "File name")))
        assertEquals(AiCollectionGroup(AiCollectionAction.Uncertain, "OpenAI"),
            aiCollectionGroup(AiProvenance(AiMediaAction.Possible, "OpenAI", evidence = "Header")))
        assertEquals(AiCollectionGroup(AiCollectionAction.Uncertain, null),
            aiCollectionGroup(AiProvenance(AiMediaAction.Credentials, "OpenAI", evidence = "C2PA marker")))
    }

    @Test fun aiSourcesMergeActionsPerProvider() {
        val groups = aiSourceGroups(listOf(
            AiCollectionGroup(AiCollectionAction.Generated, "OpenAI") to "a",
            AiCollectionGroup(AiCollectionAction.Uncertain, "OpenAI") to "b",
            AiCollectionGroup(AiCollectionAction.Generated, "openai") to "c",
            AiCollectionGroup(AiCollectionAction.Uncertain, null) to "d",
            AiCollectionGroup(AiCollectionAction.Edited, null) to "e",
            AiCollectionGroup(AiCollectionAction.Edited, "Adobe") to "f",
        ))
        // Satu baris per sumber, total gabungan, terbesar dulu.
        assertEquals(listOf("OpenAI", null, "Adobe"), groups.map { it.provider })
        assertEquals(listOf(3, 2, 1), groups.map { it.total })
        assertEquals(listOf("a", "b", "c"), groups[0].items)
        assertEquals(2, groups[0].byAction.getValue(AiCollectionAction.Generated).size)
        assertEquals(1, groups[0].byAction.getValue(AiCollectionAction.Uncertain).size)
        assertEquals(null, groups[0].byAction[AiCollectionAction.Edited])
        assertEquals("a", groups[0].cover)
    }

    @Test fun inboxUsesFolderBoundariesAndSingleKind() {
        assertEquals(GalleryInboxKind.Screenshot, galleryInboxKind(true, "Download/", "Download"))
        assertEquals(GalleryInboxKind.Download, galleryInboxKind(false, "Download/web/", "web"))
        assertEquals(GalleryInboxKind.Received,
            galleryInboxKind(false, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/", "WhatsApp Images"))
        assertNull(galleryInboxKind(false, "Pictures/Downloaded Art/", "Downloaded Art"))
        assertNull(galleryInboxKind(false, "DCIM/Camera/", "Camera"))
    }

    @Test fun inboxPrefersAddedTimeAndRejectsUnknownOrFuture() {
        val now = 1_800_000_000_000L
        assertTrue(galleryInboxRecent(now / 1000, 10, now))
        assertTrue(galleryInboxRecent(0, now - 1_000, now))
        assertTrue(!galleryInboxRecent(now / 1000 + 1, now - 1_000, now))
        assertTrue(!galleryInboxRecent(0, 0, now))
        assertTrue(!galleryInboxRecent((now - 31 * 86_400_000L) / 1000, now, now))
    }

    @Test fun inboxReviewsBoundedAndReusedMediaIdGetsFreshReview() {
        val old = inboxReviewKey("content://photos/1", 1, 42)
        val new = inboxReviewKey("content://photos/1", 2, 42)
        assertNotEquals(old, new)
        val history = (1..(GALLERY_INBOX_REVIEW_LIMIT + 1)).map { inboxReviewKey("content://photos/$it", it.toLong(), 0) }
        val retained = trimInboxReviewed(setOf(old), history)
        assertEquals(GALLERY_INBOX_REVIEW_LIMIT, retained.size)
        assertTrue(history.last() in retained)
        assertTrue(old !in retained)
    }

    @Test fun undoOnlyRemovesLastReviewAndPreservesIndependentReview() {
        val delta = applyInboxReview(setOf("1|2|old"), setOf("1|2|old", "2|2|new"))
        assertEquals(setOf("2|2|new"), delta.added)
        assertEquals(setOf("1|2|old", "3|2|independent"),
            undoInboxReview(delta.updated + "3|2|independent", delta))
    }

    @Test fun undoRestoresTrimmedHistoryWhenSpaceIsAvailable() {
        val history = (1..GALLERY_INBOX_REVIEW_LIMIT).map { "${it}|0|key" }.toSet()
        val delta = applyInboxReview(history, setOf("${GALLERY_INBOX_REVIEW_LIMIT + 1}|0|new"))
        assertEquals(1, delta.evicted.size)
        assertEquals(history, undoInboxReview(delta.updated, delta))
    }
}
