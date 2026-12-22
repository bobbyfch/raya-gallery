package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class VaultArchiveSafetyTest {
    @Test
    fun canonicalUuidOnly() {
        assertTrue(isCanonicalVaultId("01234567-89ab-cdef-0123-456789abcdef"))
        assertFalse(isCanonicalVaultId("1-1-1-1-1"))
        assertFalse(isCanonicalVaultId("../01234567-89ab-cdef-0123-456789abcdef"))
        assertFalse(isCanonicalVaultId("01234567-89AB-CDEF-0123-456789ABCDEF"))
    }

    @Test
    fun exactLimitAndEmptyEntryAreValid() {
        val payload = ByteArray(65_537) { it.toByte() }
        val output = ByteArrayOutputStream()
        assertEquals(payload.size.toLong(), copyVaultEntryBounded(ByteArrayInputStream(payload), output, payload.size.toLong()))
        assertArrayEquals(payload, output.toByteArray())
        assertEquals(0L, copyVaultEntryBounded(ByteArrayInputStream(byteArrayOf()), output, 0L))
    }

    @Test
    fun compressedEntryCannotWriteBeyondCap() {
        val compressed = ByteArrayOutputStream()
        ZipOutputStream(compressed).use { zip ->
            zip.putNextEntry(ZipEntry("items/abc.enc"))
            zip.write(ByteArray(2_000_000))
            zip.closeEntry()
        }
        val staged = ByteArrayOutputStream()
        ZipInputStream(ByteArrayInputStream(compressed.toByteArray())).use { zip ->
            zip.nextEntry
            try {
                copyVaultEntryBounded(zip, staged, 70_000)
                fail("Expected an over-limit entry to be rejected")
            } catch (_: IOException) {
                assertTrue(staged.size() <= 70_000)
            }
        }
    }
}
