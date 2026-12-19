package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CollectionRelinkTest {
    private val camera = CollectionFolderKey("external_primary", "DCIM/Camera")
    private val old = CollectionFolderKey("card-1", "Pictures/Old")
    private val replacement = CollectionFolderKey("external_primary", "Pictures/New")
    private val mounted = setOf("external_primary")

    @Test fun distinguishesUnmountedStorageLimitedAccessAndUnindexedFolders() {
        assertEquals(
            mapOf(old to CollectionFolderVisibility.StorageUnavailable, camera to CollectionFolderVisibility.AccessLimited),
            missingCollectionFolders(setOf(old, camera), emptySet(), mounted, false),
        )
        assertEquals(
            mapOf(camera to CollectionFolderVisibility.NotInLibrary),
            missingCollectionFolders(setOf(camera), emptySet(), mounted, true),
        )
        assertEquals(
            mapOf(old to CollectionFolderVisibility.AccessLimited),
            missingCollectionFolders(setOf(old), emptySet(), null, false),
        )
        assertEquals(emptyMap<CollectionFolderKey, CollectionFolderVisibility>(),
            missingCollectionFolders(setOf(old), setOf(old), mounted, false))
    }

    @Test fun relinkPreservesManualItemsExclusionsAndOtherLiveReferences() {
        val original = RayaCollection("id", "Trip", setOf(camera, old, replacement), setOf("manual"), setOf("hidden"))
        val updated = replaceCollectionFolder(original, old, replacement)
        assertEquals(original.copy(folderKeys = setOf(camera, replacement)), updated)
        assertSame(updated, replaceCollectionFolder(updated, old, replacement))
    }

    @Test fun invalidOrEquivalentReplacementDoesNotOverwriteReferences() {
        val original = RayaCollection("id", "Trip", setOf(old))
        assertSame(original, replaceCollectionFolder(original, old, old.copy(relativePath = "Pictures/Old/")))
        assertSame(original, replaceCollectionFolder(original, old, old.copy(relativePath = "../Camera")))
        assertSame(original, replaceCollectionFolder(original, camera, replacement))
    }
}
