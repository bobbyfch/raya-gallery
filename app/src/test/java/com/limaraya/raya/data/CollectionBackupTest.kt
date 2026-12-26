package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionBackupTest {
    private val folder = CollectionFolderKey("external_primary", "DCIM/Camera")
    private val second = CollectionFolderKey("external_primary", "Pictures")
    private val hash = "a".repeat(64)
    private val hint = CollectionBackupMedia("old-1", "image.jpg", 42, folder, hash)
    private val original = RayaCollection(
        "source", "Trip", folderKeys = setOf(folder), mediaKeys = setOf("old-1"),
        excludedKeys = setOf("old-2"), description = "Family", kind = CollectionKind.Journey,
        coverChoice = CoverChoice.legacy("old-1", folder),
    )
    private val backup = CollectionBackup(listOf(original), listOf(hint))

    @Test fun roundTripAndTamperDetection() {
        val bytes = encodeCollectionBackup(backup)
        assertEquals(backup, decodeCollectionBackup(bytes))
        assertNull(decodeCollectionBackup(bytes.toString(Charsets.UTF_8).replace("Family", "Other").toByteArray()))
        assertNull(decodeCollectionBackup(ByteArray(MAX_COLLECTION_BACKUP_BYTES + 1)))
        assertNull(decodeCollectionBackup("[".repeat(100) .plus("]".repeat(100)).toByteArray()))
        assertEquals(bytes.size, readCollectionBackupBytes(ByteArrayInputStream(bytes))?.size)
        assertNull(readCollectionBackupBytes(ByteArrayInputStream(ByteArray(MAX_COLLECTION_BACKUP_BYTES + 1))))
    }

    @Test fun invalidFolderAndUnexpectedManifestKeysRejected() {
        val malicious = backup.copy(collections = listOf(original.copy(folderKeys =
            setOf(CollectionFolderKey("external_primary", "DCIM/../Secret")))))
        assertTrue(runCatching { encodeCollectionBackup(malicious) }.isFailure)
        assertTrue(runCatching { encodeCollectionBackup(backup.copy(media = listOf(hint.copy(sourceKey = "outside")))) }.isFailure)
    }

    @Test fun sameNameOrSizeAloneNeverMatchesAndAmbiguityIsRejected() {
        val candidate = hint.copy(sourceKey = "new-1")
        assertNull(chooseCollectionBackupMatch(hint, listOf(candidate.copy(sha256 = "b".repeat(64)))))
        assertNull(chooseCollectionBackupMatch(hint, listOf(candidate.copy(size = 43))))
        assertEquals("new-1", chooseCollectionBackupMatch(hint, listOf(candidate)))
        assertNull(chooseCollectionBackupMatch(hint, listOf(candidate, candidate.copy(sourceKey = "new-2"))))
        assertEquals("new-1", chooseCollectionBackupMatch(hint, listOf(candidate,
            candidate.copy(sourceKey = "new-2", folder = second))))
    }

    @Test fun folderLinksOptInAndUnresolvedExclusionsBlockThem() {
        val mapped = mapOf("old-1" to "new-1", "old-2" to "new-2")
        val safe = restoreCollectionReferences(backup, mapped, setOf(folder), false)
        assertEquals(0, safe.folderLinks)
        assertEquals(1, safe.skippedFolderLinks)
        assertTrue(safe.collections.single().folderKeys.isEmpty())
        assertEquals(setOf("new-1"), safe.collections.single().mediaKeys)
        assertEquals("new-1", safe.collections.single().preferredCoverKey)
        assertEquals(1, restoreCollectionReferences(backup, mapped, setOf(folder), true).folderLinks)
        assertEquals(0, restoreCollectionReferences(backup, mapOf("old-1" to "new-1"), setOf(folder), true).folderLinks)
        assertEquals(0, restoreCollectionReferences(backup, mapped, emptySet(), true).folderLinks)
    }

    @Test fun coverCarriedOnlyWhenStillMemberAfterRestore() {
        // Sampul hanya lewat folder tertaut, bukan pilihan langsung.
        val linkedOnly = backup.copy(
            collections = listOf(original.copy(mediaKeys = emptySet(), excludedKeys = emptySet())),
        )
        val mapped = mapOf("old-1" to "new-1")
        // Folder tidak dipulihkan: bukan anggota lagi, sampul reset.
        assertNull(
            restoreCollectionReferences(linkedOnly, mapped, setOf(folder), false)
                .collections.single().preferredCoverKey,
        )
        // Folder ikut dipulihkan: sampul dibawa, divalidasi render.
        assertEquals(
            "new-1",
            restoreCollectionReferences(linkedOnly, mapped, setOf(folder), true)
                .collections.single().preferredCoverKey,
        )
        // Foto sampul tidak terverifikasi hash: tidak dibawa.
        assertNull(
            restoreCollectionReferences(linkedOnly, emptyMap(), setOf(folder), true)
                .collections.single().preferredCoverKey,
        )
    }

    @Test fun aliasesAndMissingReferencesNeverBecomeRawStoredIds() {
        val result = restoreCollectionReferences(backup, mapOf("old-1" to "new-1", "old-2" to "new-1"), setOf(folder), true)
        assertEquals(0, result.matched)
        assertEquals(3, result.missing)
        val restored = result.collections.single()
        assertTrue(restored.mediaKeys.isEmpty())
        assertTrue(restored.excludedKeys.isEmpty())
        assertTrue(restored.folderKeys.isEmpty())
        assertNull(restored.preferredCoverKey)
    }

    @Test fun importConflictsCreateOneCopyAndNeverOverwriteExisting() {
        val existing = original.copy(description = "Local story")
        val first = mergeCollectionBackup(listOf(existing), listOf(original))
        assertEquals(1, first.added)
        assertEquals(1, first.conflicts)
        assertEquals(existing, first.collections.first())
        assertEquals("Trip (2)", first.collections.last().name)
        assertFalse(existing.id == first.collections.last().id)
        val second = mergeCollectionBackup(first.collections, listOf(original))
        assertEquals(0, second.added)
        assertEquals(1, second.unchanged)
        assertEquals(first.collections, second.collections)
    }

    @Test fun localPinDoesNotDuplicateCollectionOnImport() {
        val pinned = original.copy(pinned = true)
        val preview = mergeCollectionBackup(listOf(pinned), listOf(original))
        assertEquals(0, preview.added)
        assertEquals(listOf(pinned), preview.collections)
    }
}
