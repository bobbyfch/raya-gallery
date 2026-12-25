package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptedBackupTest {
    private fun payload() = BackupPayload(
        createdAtMs = 123L,
        profileName = "Bobby",
        collectionsBackupJson = "{\"format\":\"raya-collection-backup\"}",
        smartAlbums = listOf(SmartAlbum("s1", "Liburan", "tag:liburan", pinned = true)),
        peopleMeta = mapOf("p1" to PersonMeta(name = "Ibu", centroid = floatArrayOf(0.6f, 0.8f))),
    )

    @Test fun roundTripWithPassword() {
        val bytes = encryptBackup(payload(), "kata-sandi-kuat".toCharArray())
        val back = decryptBackup(bytes, "kata-sandi-kuat".toCharArray())
        assertEquals("Bobby", back?.profileName)
        assertEquals(1, back?.smartAlbums?.size)
        assertEquals("Ibu", back?.peopleMeta?.get("p1")?.name)
        assertTrue(back!!.peopleMeta.getValue("p1").centroid.contentEquals(floatArrayOf(0.6f, 0.8f)))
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
