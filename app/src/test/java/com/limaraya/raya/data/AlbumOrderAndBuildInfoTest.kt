package com.limaraya.raya.data

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumOrderAndBuildInfoTest {
    private val items = listOf(
        AlbumOrderEntry(1, "Éclair", 50, 3, pinned = false),
        AlbumOrderEntry(3, "Zebra", 30, 7, pinned = true),
        AlbumOrderEntry(2, "Beta", 60, 1, pinned = false),
        AlbumOrderEntry(4, "Arsip", 17, 17, pinned = false),
    )

    @Test fun pinAndSortRespectRequestedOrder() {
        assertEquals(listOf(3L, 4L, 2L, 1L), sortedAlbumIds(items, AlbumSort.Name, emptyList(), Locale.US))
        assertEquals(listOf(3L, 2L, 1L, 4L), sortedAlbumIds(items, AlbumSort.Newest, emptyList()))
        assertEquals(listOf(3L, 4L, 1L, 2L), sortedAlbumIds(items, AlbumSort.MostItems, emptyList()))
        assertEquals(listOf(3L, 2L, 4L, 1L), sortedAlbumIds(items, AlbumSort.Custom, listOf(2L, 4L), Locale.US))
    }

    @Test fun dragMovesOnlyInCurrentSectionAndPreservesUnseenFolders() {
        val current = listOf(1L, 99L, 2L, 3L, 4L)
        val section = listOf(1L, 2L, 4L)
        assertEquals(listOf(2L, 99L, 4L, 3L, 1L), moveAlbumOrder(current, section, 1, 4))
        assertEquals(listOf(4L, 99L, 1L, 3L, 2L), moveAlbumOrder(current, section, 4, 1))
        assertEquals(current, moveAlbumOrder(current, section, 1, 3))
        assertEquals(listOf(2L, 1L, 4L), moveAlbumOrder(emptyList(), section, 2, 1))
        assertEquals(listOf(3L, -1L), decodeAlbumOrder("3,not-an-id,-1,3"))
    }

    @Test fun nightlyDateAndRevisionAreSeparateWithoutChangingInstalledVersion() {
        assertEquals(RayaBuildInfo("0.5.0", "19 Dec 2026", "cd8933e"),
            rayaBuildInfo("0.5.0-nightly.20261219+cd8933e", Locale.US))
        assertEquals("RC 1 · v0.5.0", rayaAboutBuildLabel("0.5.0-rc.1", Locale.US))
        assertEquals(RayaBuildInfo("0.5.0-debug"), rayaBuildInfo("0.5.0-debug", Locale.US))
        assertEquals(RayaBuildInfo("0.5.0-nightly.20260231+abcdef0"),
            rayaBuildInfo("0.5.0-nightly.20260231+abcdef0", Locale.US))
    }

    @Test fun largestAlbumsUseBytesAndSameNamesDoNotMerge() {
        val albums = listOf(StorageAlbumUsage(1, "Camera", 100, 300),
            StorageAlbumUsage(2, "Camera", 10, 5000), StorageAlbumUsage(3, "Download", 5, 4500))
        assertEquals(listOf(2L, 3L, 1L), largestStorageAlbums(albums).map(StorageAlbumUsage::id))
        assertEquals(listOf(2L, 3L), largestStorageAlbums(albums, 2).map(StorageAlbumUsage::id))
    }

    @org.junit.Test fun essentialSortKeepsPinnedFirstAndDoesNotChangeOtherSorts() {
        val items = listOf(
            AlbumOrderEntry(1, "Zulu", 80, 1, pinned = true),
            AlbumOrderEntry(2, "Camera", 10, 10, pinned = false, essential = true),
            AlbumOrderEntry(3, "A", 90, 999, pinned = false),
        )
        org.junit.Assert.assertEquals(listOf(1L, 2L, 3L), sortedAlbumIds(items, AlbumSort.Essential, emptyList()))
        org.junit.Assert.assertEquals(listOf(1L, 3L, 2L), sortedAlbumIds(items, AlbumSort.MostItems, emptyList()))
    }
}
