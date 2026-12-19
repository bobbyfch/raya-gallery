package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultAlbumLogicTest {
    @Test fun sanitizesEncryptedGroupingAndAcceptsMissingLegacyFields() {
        val id = "a51b9136-70e8-4d19-82dc-bb417984cb95"
        assertNull(VaultAlbumGroup.fromStored("", ""))
        assertNull(VaultAlbumGroup.fromStored("../not-an-id", "Album"))
        assertNull(VaultAlbumGroup.fromStored(id, "\u202e\n"))
        assertEquals(VaultAlbumGroup(id, "Weekend Photos"),
            VaultAlbumGroup.fromStored(id, "  Weekend\n \u202ePhotos   "))
        assertEquals(100, cleanVaultAlbumLabel("a".repeat(1000)).length)
    }

    @Test fun copiesDistinctLocalMediaFromSnapshotAndIgnoresTrash() {
        val input = listOf("A", "trash", "A", "", "B")
        val snapshot = vaultAlbumSnapshot(input, { it }, { it !in setOf("trash") })
        assertEquals(listOf("A", "B"), snapshot)
        assertTrue(isLocalVaultAlbumSource("content://media/external/images/media/17", "image/jpeg", false))
        assertTrue(isLocalVaultAlbumSource("content://media/external_primary/video/media/9", "video/mp4", false))
        assertFalse(isLocalVaultAlbumSource("content://media/picker/0/images/media/17", "image/jpeg", false))
        assertFalse(isLocalVaultAlbumSource("https://example.test/photo.jpg", "image/jpeg", false))
        assertFalse(isLocalVaultAlbumSource("content://media/external/images/media/17", "image/jpeg", true))
    }

    @Test fun tenThousandCopiesUseCheckpointWritesNotPerItemCommits() {
        var writes = 0
        val result = runVaultAlbumCopy(
            input = (1..10_000).toList(),
            stopRequested = { false },
            stage = { it },
            persist = { writes++; assertTrue(it.size <= VAULT_ALBUM_CHECKPOINT); true },
            rollback = { error("no rollback expected") },
            onProgress = {},
        )
        assertEquals(157, writes)
        assertEquals(VaultAlbumCopyProgress(10_000, 10_000, 10_000, 0), result)
    }

    @Test fun failedCheckpointRollsBackOnlyThatCheckpointAndStops() {
        var writes = 0
        val rolledBack = mutableListOf<Int>()
        val result = runVaultAlbumCopy(
            input = (1..200).toList(),
            stopRequested = { false },
            stage = { it },
            persist = { ++writes == 1 },
            rollback = { rolledBack += it },
            onProgress = {},
        )
        assertEquals(2, writes)
        assertEquals((65..128).toList(), rolledBack)
        assertEquals(VaultAlbumCopyProgress(200, 128, 64, 64), result)
        assertEquals(72, result.remaining)
    }

    @Test fun cancellationKeepsCheckpointedCopiesAndDoesNotStageNextItem() {
        var attempted = 0
        val saved = mutableListOf<Int>()
        val result = runVaultAlbumCopy(
            input = (1..15).toList(),
            stopRequested = { attempted >= 8 },
            stage = { attempted++; it.takeUnless { n -> n == 5 } },
            persist = { saved += it; true },
            rollback = { error("no rollback expected") },
            onProgress = {},
        )
        assertEquals((1..8).toList() - 5, saved)
        assertEquals(VaultAlbumCopyProgress(15, 8, 7, 1), result)
        assertEquals(7, result.remaining)
    }
}
