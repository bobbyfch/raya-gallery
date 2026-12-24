package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RayaCollectionsTest {
    private val camera = collectionFolderKey("external_primary", "DCIM/Camera/")!!
    private val cardCamera = collectionFolderKey("sd-123", "DCIM/Camera")!!
    private val downloads = collectionFolderKey("external_primary", "Download/")!!
    private val a = CollectionMediaRef("photo-a", camera)
    private val b = CollectionMediaRef("video-b", camera)
    private val c = CollectionMediaRef("photo-c", downloads)
    private val cardPhoto = CollectionMediaRef("photo-card", cardCamera)

    @Test fun manualMergePreservesDynamicFoldersAndDistinctReferencesWithoutTouchingSources() {
        val left = RayaCollection("left", "Left", setOf(camera), setOf(c.key))
        val right = RayaCollection("right", "Right", setOf(cardCamera), setOf(c.key))
        val combined = mergeManualCollectionReferences(listOf(left, right), "new", "Merged")!!
        assertEquals(setOf(camera, cardCamera), combined.folderKeys)
        assertEquals(setOf(c.key), combined.mediaKeys)
        assertEquals(listOf(a, b, c, cardPhoto), resolveCollection(combined, listOf(a, b, c, cardPhoto)) { it })
        assertEquals(setOf(camera), left.folderKeys)
        assertNull(mergeManualCollectionReferences(listOf(left, right.copy(excludedKeys = setOf(a.key))), "new", "Merged"))
        assertNull(mergeManualCollectionReferences(listOf(left), "new", "Merged"))
    }

    @Test fun optionalPinnedFieldRoundTripsAndOldCollectionsDefaultUnpinned() {
        val plain = RayaCollection("plain", "Plain", setOf(camera))
        val pinned = plain.copy(id = "pin", name = "Pinned", pinned = true)
        assertEquals(listOf(plain, pinned), decodeCollections(encodeCollections(listOf(plain, pinned))))
        assertEquals(false, decodeCollections(encodeCollections(listOf(plain)))!!.single().pinned)
    }

    @Test fun dynamicFolderIncludesFuturePhotosAndVideosButNotOtherStorage() {
        val collection = RayaCollection("1", "Camera", setOf(camera), setOf(c.key))
        val items = listOf(a, cardPhoto, a, c, b, CollectionMediaRef("trash", camera, trashed = true))
        assertEquals(listOf(a, c, b), resolveCollection(collection, items) { it })
        val index = CollectionRefIndex(items)
        assertEquals(3, index.count(collection))
        assertEquals(a.key, index.coverKey(collection))
        assertEquals(c.key, index.coverKey(collection.copy(excludedKeys = setOf(a.key))))
        assertNull(collectionFolderKey("", "DCIM/Camera"))
        assertNull(collectionFolderKey("sd-123", "DCIM/../Camera"))
    }

    @Test fun removingInheritedItemExcludesItUntilExplicitReadd() {
        val source = RayaCollection("1", "Mix", setOf(camera))
        val removed = excludeCollectionItems(source, listOf(a))
        assertEquals(setOf(a.key), removed.excludedKeys)
        assertEquals(listOf(b), resolveCollection(removed, listOf(a, b)) { it })
        val readded = insertCollectionItems(removed, listOf(a))
        assertTrue(readded.excludedKeys.isEmpty())
        assertEquals(listOf(a, b), resolveCollection(readded, listOf(a, b)) { it })
        assertEquals(listOf(a), resolveCollection(readded.copy(folderKeys = emptySet()), listOf(a, b)) { it })
    }

    @Test fun sameMediaCanBelongToManyCollectionsWithoutDuplication() {
        val left = insertCollectionItems(RayaCollection("left", "Left", setOf(camera)), listOf(a, a))
        val right = insertCollectionItems(RayaCollection("right", "Right"), listOf(a))
        assertEquals(listOf(a), resolveCollection(left, listOf(a, a)) { it })
        assertEquals(listOf(a), resolveCollection(right, listOf(a, a)) { it })
        assertTrue(resolveCollection(excludeCollectionItems(left, listOf(a)), listOf(a)) { it }.isEmpty())
        assertEquals(listOf(a), resolveCollection(right, listOf(a)) { it })
    }

    @Test fun moveOnlyChangesReferencesAndRequiresAValidDestination() {
        val source = RayaCollection("source", "S", setOf(camera), setOf(c.key))
        val target = RayaCollection("target", "T", excludedKeys = setOf(b.key))
        val state = listOf(source, target)
        assertEquals(state, moveCollectionItems(state, source.id, setOf("absent", source.id), listOf(a, b)))
        val changed = moveCollectionItems(state, source.id, setOf(target.id), listOf(b, c, cardPhoto))
        assertEquals(listOf(a), resolveCollection(changed[0], listOf(a, b, c)) { it })
        assertEquals(listOf(b, c), resolveCollection(changed[1], listOf(a, b, c, cardPhoto)) { it })
    }

    @Test fun stableResolutionAndIndexAgreeForTenThousandReferences() {
        val library = (0 until 10_000).map { i ->
            CollectionMediaRef("media-$i", if (i % 2 == 0) camera else cardCamera, trashed = i % 10 == 0)
        }
        val duplicateLibrary = library + library.take(500)
        val source = RayaCollection("main", "Library", setOf(camera), setOf("media-1", "media-3", "media-4"), setOf("media-1", "media-4"))
        val index = CollectionRefIndex(duplicateLibrary)
        val result = resolveCollection(source, duplicateLibrary) { it }
        assertEquals(4_000, result.size)
        assertEquals(result.size, index.count(source))
        assertEquals(result.first().key, index.coverKey(source))
        assertEquals(result.map { it.key }.distinct(), result.map { it.key })
        assertEquals("media-2", result.first().key)
        assertEquals("media-9998", result.last().key)
    }

    @Test fun chosenCoverMustBelongToVisibleCollectionAndFallsBackWhenUnavailable() {
        val collection = RayaCollection("1", "Camera", folderKeys = setOf(camera), mediaKeys = setOf(c.key))
        val chosen = setCollectionCover(collection, b)
        assertEquals(b.key, chosen.preferredCoverKey)
        val index = CollectionRefIndex(listOf(a, b, c))
        assertEquals(b.key, index.coverKey(chosen))
        assertEquals(a.key, CollectionRefIndex(listOf(a, c)).coverKey(chosen))
        assertEquals(a.key, index.coverKey(excludeCollectionItems(chosen, listOf(b))))
        assertEquals(chosen, setCollectionCover(chosen, cardPhoto))
        assertEquals(chosen, setCollectionCover(chosen, b.copy(trashed = true)))
        assertEquals(a.key, index.coverKey(setCollectionCover(chosen, null)))
        assertEquals(3, index.count(chosen))
    }

    @Test fun legacyRowsMigrateAndDetailsDontChangeReferences() {
        val legacy = """{"version":1,"collections":[{"id":"one","name":"Buku","files":["photo-a"],"excluded":[],"folders":[]}]}"""
        val original = RayaCollection("one", "Buku", mediaKeys = setOf(a.key))
        assertEquals(listOf(original), decodeCollections(legacy))
        val note = normalizedCollectionDescription("  Catatan\nkeluarga  ")
        assertEquals("Catatan\nkeluarga", note)
        assertNull(normalizedCollectionDescription("a\u0000b"))
        assertNull(normalizedCollectionDescription("x".repeat(MAX_COLLECTION_DESCRIPTION + 1)))
        val enriched = setCollectionCover(original.copy(description = note!!, kind = CollectionKind.Chapter), a)
        assertEquals(listOf(enriched), decodeCollections(encodeCollections(listOf(enriched))))
        assertEquals(listOf(a), resolveCollection(enriched, listOf(a, b)) { it })
        assertEquals(listOf(original), decodeCollections(encodeCollections(listOf(original))))
        val unknownKind = legacy.replace("\"files\":", "\"kind\":\"unknown\",\"files\":")
        assertNull(decodeCollections(unknownKind))
    }

    @Test fun codecRoundTripsAndCorruptDataStaysDetectable() {
        val saved = listOf(RayaCollection("one", "Buku & film", setOf(camera, cardCamera), setOf(a.key), setOf(b.key)))
        assertEquals(saved, decodeCollections(encodeCollections(saved)))
        assertNull(decodeCollections("{\"version\":2}"))
        assertNull(decodeCollections("not JSON"))
        assertEquals(emptyList<RayaCollection>(), decodeCollections(null))
    }
}
