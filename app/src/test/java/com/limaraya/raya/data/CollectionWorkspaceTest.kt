package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionWorkspaceTest {
    private val camera = CollectionFolderKey("primary", "DCIM/Camera")
    private val portraits = CollectionFolderKey("primary", "Pictures/Portraits")
    private val secondCamera = CollectionFolderKey("sd", "DCIM/Camera")
    private val photo = CollectionMediaRef("photo", camera)
    private val video = CollectionMediaRef("video", camera)
    private val standalone = CollectionMediaRef("standalone", null)
    private val empty = RayaCollection("test", "Limaraya")

    @Test fun bothTabsBuildOneSelectionAndOneUpdate() {
        val draft = CollectionSelection().toggleAlbum(camera).toggleMedia(photo.key)
            .toggleAlbum(portraits).toggleMedia(standalone.key).toggleMedia(photo.key)
        assertTrue(draft.isNotEmpty)
        assertEquals(setOf(camera, portraits), draft.albums)
        assertEquals(setOf(standalone.key), draft.media)
        val saved = addCollectionReferences(empty, listOf(standalone), draft.albums)
        assertEquals(draft.albums, saved.folderKeys)
        assertEquals(draft.media, saved.mediaKeys)
        assertFalse(CollectionSelection().toggleAlbum(camera).toggleAlbum(camera).isNotEmpty)
    }

    @Test fun groupedShowsProvenanceWhileFlatShowsEachItemOnce() {
        val source = addCollectionReferences(empty, listOf(photo, standalone), setOf(camera, portraits))
        val inaccessible = CollectionMediaRef("card photo", secondCamera)
        val trash = CollectionMediaRef("trashed", camera, trashed = true)
        val workspace = collectionWorkspace(source, listOf(video, photo, photo, inaccessible, standalone, trash)) { it }
        assertEquals(listOf(video, photo), workspace.byAlbum[camera])
        assertEquals(emptyList<CollectionMediaRef>(), workspace.byAlbum[portraits])
        assertEquals(listOf(photo, standalone), workspace.direct)
        assertEquals(listOf(video, photo, standalone), workspace.all)
    }

    @Test fun directRemovalKeepsAlbumMembershipAndUnlinkKeepsIndividualPick() {
        val source = addCollectionReferences(empty, listOf(photo), setOf(camera))
        val directRemoved = collectionWorkspace(removeDirectCollectionItems(source, listOf(photo)), listOf(photo, video)) { it }
        assertTrue(directRemoved.direct.isEmpty())
        assertEquals(listOf(photo, video), directRemoved.all)
        val albumRemoved = collectionWorkspace(source.copy(folderKeys = emptySet()), listOf(photo, video)) { it }
        assertEquals(listOf(photo), albumRemoved.all)
        assertEquals(listOf(photo), albumRemoved.direct)
    }

    @Test fun linkedFolderTracksFutureMediaButKeepsPriorExclusions() {
        val source = excludeCollectionItems(addCollectionReferences(empty, emptyList(), setOf(camera)), listOf(photo))
        val newer = CollectionMediaRef("new photo", camera)
        assertEquals(listOf(video, newer), collectionWorkspace(source, listOf(photo, video, newer)) { it }.all)
        val explicit = addCollectionReferences(source, listOf(photo), emptySet())
        assertEquals(listOf(photo), collectionWorkspace(explicit, listOf(video, photo, newer)) { it }.direct)
    }

    @Test fun largeWorkspaceDoesNotDuplicateRows() {
        val gallery = (1..10000).map { CollectionMediaRef("item-$it", camera) }
        val workspace = collectionWorkspace(addCollectionReferences(empty, gallery.take(6), setOf(camera)), gallery + gallery) { it }
        assertEquals(gallery, workspace.all)
        assertEquals(gallery.take(6), workspace.direct)
        assertEquals(10000, workspace.byAlbum[camera]?.size)
    }
}
