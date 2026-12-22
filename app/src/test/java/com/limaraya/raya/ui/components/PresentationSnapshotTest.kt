package com.limaraya.raya.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentationSnapshotTest {
    @Test
    fun previousRowsStayVisibleWithoutBeingActionable() {
        val firstQuery = Any()
        val secondQuery = Any()
        val slowSnapshot = PresentationSnapshot(firstQuery, listOf("sunset-1", "sunset-2"))

        assertEquals(listOf("sunset-1", "sunset-2"), slowSnapshot.value)
        assertNull(slowSnapshot.currentFor(secondQuery))
        assertEquals(slowSnapshot.value, slowSnapshot.currentFor(firstQuery))
    }

    @Test
    fun oldImagesAppearOnlyForSameSourceAndNeverForRevokedMedia() {
        val original = listOf("private-media", "public-media")
        val reduced = listOf("public-media")
        val first = Any()
        val next = Any()
        val snapshot = SourcePresentationSnapshot(original, first, listOf("private-thumbnail"))

        assertEquals(snapshot.value, snapshot.visibleFor(original.toList()))
        assertEquals(snapshot.value, snapshot.currentFor(original, first))
        assertNull(snapshot.currentFor(original, next))
        assertNull(snapshot.visibleFor(reduced))
        assertNull(snapshot.currentFor(reduced, first))
    }

    @Test
    fun sameOrderedKeysInDifferentScopesDoNotReuseActionGeneration() {
        data class Scope(val mediaKeys: List<String>)
        val original = Scope(listOf("media-4", "media-9"))
        val regrouped = original.copy()

        assertEquals(original, regrouped)
        assertFalse(original.matchesPresentation(regrouped))
        assertNull(PresentationSnapshot(original, original.mediaKeys).currentFor(regrouped))
    }

    @Test
    fun queuedCallbacksRemainBlockedWhenDisabledOrSuperseded() {
        val old = Any()
        val next = Any()

        assertFalse(old.matchesPresentation(null))
        assertFalse(old.matchesPresentation(next))
        assertFalse(null.matchesPresentation(null))
        assertTrue(next.matchesPresentation(next))
    }
}
