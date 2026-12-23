package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelatedMomentsTest {
    private val h = 3_600_000L
    private fun fact(key: String, date: Long, album: String?, vararg tags: String) =
        RelatedMomentFact(key, key, date, album, tags.toSet())

    @Test fun exactReasonsAndRankAreDeterministic() {
        val source = fact("current", 100*h, "a", "Trip")
        val rows = sequenceOf(
            source, fact("no-evidence", 200*h, "b"),
            fact("weak", 200*h, "a"),
            fact("nearby", 100*h + 60_000L, "b"),
            fact("tag", 200*h, "b", " trip "),
            fact("all", 100*h + 15_000L, "a", "TRIP"),
        )
        val result = rankRelatedMoments(source, rows)
        assertEquals(listOf("all", "tag", "nearby", "weak"), result.map { it.key })
        assertEquals(setOf(RelatedMomentReason.SharedTag, RelatedMomentReason.NearbyCapture,
            RelatedMomentReason.SameAlbum), result.first().reasons)
        assertEquals(setOf(RelatedMomentReason.SameAlbum), result.last().reasons)
    }

    @Test fun missingCaptureNeverBecomesTimeEvidence() {
        val source = fact("current", 0, "a")
        val result = rankRelatedMoments(source, sequenceOf(
            fact("same-album", 0, "a"), fact("unrelated", 0, "b"),
        ))
        assertEquals(listOf("same-album"), result.map { it.key })
        assertFalse(RelatedMomentReason.NearbyCapture in result.single().reasons)
        assertTrue(result.single().captureDistanceMs == Long.MAX_VALUE)
    }

    @Test fun boundaryAndStableTopK() {
        val source = fact("current", 100*h, null)
        val sameWindow = (200 downTo 0).asSequence().map { i ->
            fact("row-%03d".format(i), 100*h + 90L*60L*1000L, null)
        }
        val result = rankRelatedMoments(source, sameWindow, limit = 4)
        assertEquals(listOf("row-000", "row-001", "row-002", "row-003"), result.map { it.key })
        assertTrue(rankRelatedMoments(source, sequenceOf(
            fact("outside", 100*h + 90L*60L*1000L + 1L, null),
        )).isEmpty())
    }

    @Test fun albumIdentityRequiresVolumeAndFolder() {
        assertNotNull(relatedMomentAlbum("primary", "Pictures/Travel"))
        assertEquals(relatedMomentAlbum("primary", "/Pictures//Travel/"),
            relatedMomentAlbum("primary", "Pictures/Travel"))
        assertFalse(relatedMomentAlbum("primary", "Pictures/Travel").equals(
            relatedMomentAlbum("sd", "Pictures/Travel")))
        assertNull(relatedMomentAlbum("", "Pictures/Travel"))
        assertNull(relatedMomentAlbum("primary", ""))
        assertNull(relatedMomentAlbum("primary", "../Travel"))
    }

    @Test fun scopePredicatesNeverExposeHiddenArchiveOrTrash() {
        assertTrue(inVisibleLibrary("visible", 1, false, setOf(2L), setOf("archive")))
        assertFalse(inVisibleLibrary("hidden", 2, false, setOf(2L), emptySet()))
        assertFalse(inVisibleLibrary("archive", 1, false, emptySet(), setOf("archive")))
        assertFalse(inVisibleLibrary("trash", 1, true, emptySet(), emptySet()))
    }

    @Test fun sameCollectionRespectsFolderAndDirectExclusions() {
        val folder = CollectionFolderKey("primary", "Pictures/Trip")
        val source = CollectionMediaRef("source", null)
        val lookup = RelatedCollectionLookup(source, listOf(
            RayaCollection("first", "First", folderKeys = setOf(folder),
                mediaKeys = setOf("source", "direct", "no"), excludedKeys = setOf("x", "y", "no")),
            RayaCollection("second", "Second", folderKeys = setOf(folder),
                mediaKeys = setOf("source"), excludedKeys = setOf("x")),
            RayaCollection("wrong", "Not the source collection", mediaKeys = setOf("other")),
            RayaCollection("excluded-source", "Excluded", mediaKeys = setOf("source", "bad"),
                excludedKeys = setOf("source")),
        ))
        assertTrue(lookup.hasMembership)
        assertTrue(lookup.contains(CollectionMediaRef("direct", null)))
        assertTrue(lookup.contains(CollectionMediaRef("y", folder)))
        assertFalse(lookup.contains(CollectionMediaRef("x", folder)))
        assertFalse(lookup.contains(CollectionMediaRef("no", null)))
        assertFalse(lookup.contains(CollectionMediaRef("bad", null)))
        assertFalse(lookup.contains(CollectionMediaRef("other", null)))
        assertFalse(lookup.contains(CollectionMediaRef("direct", null, trashed = true)))
        val results = rankRelatedMoments(fact("current", 0, null),
            sequenceOf(fact("collection", 0, null).copy(sharedCollection = true)))
        assertEquals(setOf(RelatedMomentReason.SameCollection), results.single().reasons)
    }

    @Test fun manualNamesAndPlacesAreExplicitReasonsNotGpsOrFaceRecognition() {
        val source = fact("current", 0, null).copy(people = setOf("Ibu"), placeLabel = "Jogja")
        val result = rankRelatedMoments(source, sequenceOf(
            fact("place", 0, null).copy(placeLabel = "JOGJA"),
            fact("person", 0, null).copy(people = setOf("ibu")),
            fact("wrong", 0, null).copy(placeLabel = "Jawa Tengah"),
        ))
        assertEquals(listOf("person", "place"), result.map { it.key })
        assertEquals(setOf(RelatedMomentReason.SamePersonLabel), result.first().reasons)
        assertEquals(setOf(RelatedMomentReason.SamePlaceLabel), result.last().reasons)
    }

    @Test fun deterministicCancellationCheckpointOnLargeScan() {
        val source = fact("current", 100*h, null)
        var checks = 0
        rankRelatedMoments(source, (0..1024).asSequence().map { fact("r$it", 0, null) },
            checkpoint = { checks++ })
        assertTrue(checks >= 5)
    }
}
