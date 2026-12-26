package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EncryptedBackupTest {
    private fun payload() = BackupPayload(
        createdAtMs = 123L,
        profileName = "Bobby",
        collectionsBackupJson = "{\"format\":\"raya-collection-backup\"}",
        smartAlbums = listOf(SmartAlbum("s1", "Liburan", "tag:liburan", pinned = true)),
        folderCoversJson = encodeAlbumCovers(
            mapOf(
                folderCoverOwner(CollectionFolderKey("external_primary", "DCIM/Camera")) to
                    CoverChoice(
                        2L, "content://media/external/images/media/2", "a=100;g=7;m=900",
                        "16:external_primarycontent://media/external/images/media/2",
                        CollectionFolderKey("external_primary", "DCIM/Camera"),
                    ),
            ),
        ),
    )

    @Test fun roundTripWithPassword() {
        val bytes = encryptBackup(payload(), "kata-sandi-kuat".toCharArray())
        val back = decryptBackup(bytes, "kata-sandi-kuat".toCharArray())
        assertEquals("Bobby", back?.profileName)
        assertEquals(1, back?.smartAlbums?.size)
        assertEquals(payload().folderCoversJson, back?.folderCoversJson)
        assertEquals(
            1,
            decodeAlbumCovers(back?.folderCoversJson)?.size,
        )
    }

    @Test fun wrongPasswordAndTamperRejected() {
        val bytes = encryptBackup(payload(), "kata-sandi-kuat".toCharArray())
        assertNull(decryptBackup(bytes, "salah-total".toCharArray()))
        val tampered = bytes.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 1).toByte()
        assertNull(decryptBackup(tampered, "kata-sandi-kuat".toCharArray()))
        assertNull(decryptBackup(byteArrayOf(1, 2, 3), "kata-sandi-kuat".toCharArray()))
    }
}
