package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultAvailabilityTest {
    @Test fun `empty missing or empty readable directory does not read index`() {
        assertEquals(VaultInventoryStatus.Empty, exactVaultInventory(false, null) { error("no index") })
        assertEquals(VaultInventoryStatus.Empty, exactVaultInventory(true, emptyList()) { error("no index") })
    }

    @Test fun `unreadable inventory or index fails closed`() {
        assertEquals(VaultInventoryStatus.Unverified, exactVaultInventory(true, null) { error("not readable") })
        assertEquals(VaultInventoryStatus.Unverified, exactVaultInventory(true, listOf(VAULT_METADATA_NAME)) { null })
    }

    @Test fun `orphaned encrypted media or unfinished writes prevent disabling`() {
        for (entry in listOf("orphan.rayav", "meta.tmp", ".hidden-item")) {
            assertEquals(
                VaultInventoryStatus.NotEmpty,
                exactVaultInventory(true, listOf(VAULT_METADATA_NAME, entry)) { error("physical data blocks first") },
            )
        }
    }

    @Test fun `index declares whether an otherwise empty vault can be disabled`() {
        assertEquals(VaultInventoryStatus.NotEmpty, exactVaultInventory(true, listOf(VAULT_METADATA_NAME)) { false })
        assertEquals(VaultInventoryStatus.Empty, exactVaultInventory(true, listOf(VAULT_METADATA_NAME)) { true })
    }

    @Test fun `restore paths are bounded to supported MediaStore roots`() {
        assertEquals("Pictures/Raya", VaultRestoreDestination.Raya.relativePath(video = false))
        assertEquals("Movies/Raya", VaultRestoreDestination.Raya.relativePath(video = true))
        assertEquals("DCIM/Camera", VaultRestoreDestination.Camera.relativePath(video = false))
        assertEquals("DCIM/Camera", VaultRestoreDestination.Camera.relativePath(video = true))
        assertTrue(VaultRestoreDestination.Camera.acceptsPath("DCIM/Camera/", video = true))
        assertFalse(VaultRestoreDestination.Camera.acceptsPath("Pictures/Raya/", video = false))
        assertFalse(VaultRestoreDestination.Raya.acceptsPath("Pictures/Raya/", video = true))
        assertFalse(VaultRestoreDestination.Raya.acceptsPath("Pictures/Raya/../", video = false))
        assertFalse(VaultRestoreDestination.Camera.acceptsPath(null, video = true))
    }
}
