package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaAccessTest {
    @Test
    fun libraryScopeKeepsArchiveOptInAndNeverSurfacesTrashedOrHiddenMedia() {
        val archived = setOf("old")
        val hidden = setOf(7L)
        assertTrue(inVisibleLibrary("normal", 2, false, hidden, archived))
        assertFalse(inVisibleLibrary("old", 2, false, hidden, archived))
        assertTrue(inVisibleLibrary("old", 2, false, hidden, archived, includeArchive = true))
        assertFalse(inVisibleLibrary("old", 7, false, hidden, archived, includeArchive = true))
        assertFalse(inVisibleLibrary("normal", 7, false, hidden, archived))
        assertFalse(inVisibleLibrary("normal", 2, true, hidden, archived, includeArchive = true))
    }

    @Test
    fun legacyStorageAppliesOnAndroid11And12Only() {
        for (api in listOf(30, 31, 32)) {
            assertEquals(MediaAccess.Full, resolveMediaAccess(api, legacyStorage = true))
            assertEquals(MediaAccess.None, resolveMediaAccess(api, photos = true, videos = true))
        }
        assertEquals(MediaAccess.None, resolveMediaAccess(33, legacyStorage = true))
    }

    @Test
    fun accessToOnlyOneMediaTypeIsLimited() {
        assertEquals(MediaAccess.Limited, resolveMediaAccess(33, photos = true))
        assertEquals(MediaAccess.Limited, resolveMediaAccess(34, videos = true))
    }

    @Test
    fun selectedAccessStartsOnAndroid14AndCannotOverrideFullAccess() {
        assertEquals(MediaAccess.None, resolveMediaAccess(33, selected = true))
        for (api in 34..37) {
            assertEquals(MediaAccess.Limited, resolveMediaAccess(api, selected = true))
            assertEquals(MediaAccess.Full,
                resolveMediaAccess(api, photos = true, videos = true, selected = true))
            assertEquals(MediaAccess.None, resolveMediaAccess(api))
        }
    }

    @Test
    fun permissionReviewInvalidatesRetainedSlideshowAndCollageRowsButNotIncomingGrants() {
        data class Row(val mediaStoreKey: String?)
        val accessible = Row("allowed")
        val revoked = Row("revoked")
        val incoming = Row(null)
        val slideshow = listOf(accessible, revoked)
        val collage = listOf(revoked, accessible)
        val allowedKeys = setOf("allowed")
        assertTrue(gallerySnapshotRevoked(slideshow, slideshow, allowedKeys, Row::mediaStoreKey))
        assertTrue(gallerySnapshotRevoked(collage, collage, allowedKeys, Row::mediaStoreKey))
        val allowed = listOf(accessible)
        assertFalse(gallerySnapshotRevoked(allowed, allowed, allowedKeys, Row::mediaStoreKey))
        val explicit = listOf(incoming)
        assertFalse(gallerySnapshotRevoked(explicit, explicit, emptySet(), Row::mediaStoreKey))
        assertFalse(gallerySnapshotRevoked(slideshow, explicit, allowedKeys, Row::mediaStoreKey))
        assertFalse(gallerySnapshotRevoked(slideshow, slideshow, setOf("allowed", "revoked"), Row::mediaStoreKey))
    }

    @Test
    fun failedScopeQueryDoesNotAuthorizePreviouslyVisibleGalleryRows() {
        val snapshot = listOf("old-visible")
        assertTrue(gallerySnapshotRevoked(snapshot, snapshot, emptySet()) { it })
    }
}
