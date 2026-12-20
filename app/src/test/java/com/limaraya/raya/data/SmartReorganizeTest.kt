package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartReorganizeTest {
    @Test fun sameNameAcrossAlbumsUsesStableMediaOrderAndDoesNotDuplicate() {
        val first = input("a", "folder-a", "Limaraya")
        val second = input("b", "folder-b", "limaraya")
        val only = suggestOrganization(listOf(first, second, first)).single()
        assertEquals(OrganizeReason.SameAlbumName, only.reason)
        assertEquals(2, only.albumCount)
        assertEquals(listOf("a", "b"), only.keys)
        assertEquals(listOf(OrganizeSource("Limaraya", "a"), OrganizeSource("limaraya", "b")), only.sources)
    }

    @Test fun sameFolderDoesNotCreateRedundantGroup() {
        assertTrue(suggestOrganization(listOf(input("a", "one"), input("b", "one"))).isEmpty())
    }

    @Test fun screenshotAndVideoRulesAreDistinctAtTenThousandItems() {
        val inputs = List(10_000) { i ->
            val video = i % 2 == 0
            OrganizeInput(i.toString(), "album-${i % 11}", "Name ${i % 11}", screenshot = true, video = video)
        }
        val suggestions = suggestOrganization(inputs)
        assertEquals(listOf(OrganizeReason.Screenshots, OrganizeReason.Videos), suggestions.map { it.reason })
        assertEquals(5_000, suggestions[0].keys.size)
        assertEquals(5_000, suggestions[1].keys.size)
        assertEquals(11, suggestions[1].albumCount)
        assertEquals(listOf("0", "2"), suggestions[1].sources.map { it.coverKey })
        assertEquals(listOf("1", "3"), suggestions[0].sources.map { it.coverKey })
    }

    @Test fun captureDatesGroupOnlyEnoughPicturesAcrossAlbums() {
        val day = "2026-12-19"
        val photos = List(6) { i -> input("p$i", "album-${i % 2}", "Name ${i % 2}").copy(captureDay = day) }
        assertTrue(suggestOrganization(photos.take(5)).isEmpty())
        val suggestion = suggestOrganization(photos).single()
        assertEquals(OrganizeReason.SameCaptureDay, suggestion.reason)
        assertEquals(day, suggestion.albumName)
        assertEquals(6, suggestion.keys.size)
    }

    private fun input(key: String, folder: String, name: String = "Test") =
        OrganizeInput(key, folder, name, screenshot = false, video = false)
}
