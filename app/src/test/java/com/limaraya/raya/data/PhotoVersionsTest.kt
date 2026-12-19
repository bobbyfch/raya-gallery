package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoVersionsTest {
    private val original = id(1)
    private val cropped = id(2)
    private val compressed = id(3)
    private val edit = id(4)
    private val edges = listOf(
        PhotoVersionEdge(original, cropped, PhotoVersionOperation.Crop, "4:5", "JPEG"),
        PhotoVersionEdge(cropped, compressed, PhotoVersionOperation.Compression, null, "WEBP"),
        PhotoVersionEdge(original, edit, PhotoVersionOperation.Edit, null, "JPEG"),
    )

    @Test fun parentAndDerivativesOpenSameFamily() {
        val expected = listOf(original, cropped, edit, compressed)
        expected.forEach { key ->
            val family = photoVersionFamily(key, edges) { true }
            assertEquals(expected, family.map { it.identity })
            assertEquals(null, family.first().operation)
            assertEquals("4:5", family[1].ratio)
            assertEquals("WEBP", family.last().format)
        }
    }

    @Test fun staleOrMissingMembersAreNeverShownOrRelabelled() {
        assertTrue(photoVersionFamily(compressed, edges) { it == compressed }.isEmpty())
        val family = photoVersionFamily(compressed, edges) { it != original && it != cropped }
        assertEquals(listOf(edit, compressed), family.map { it.identity })
        assertTrue(family.none { it.operation == null })
    }

    @Test fun volumeGenerationAndDateMustMatch() {
        listOf(
            cropped.copy(volume = "ABCD-0123"),
            cropped.copy(generationAdded = 99),
            cropped.copy(dateAdded = 99),
        ).forEach { unrelated ->
            assertTrue(photoVersionFamily(unrelated, edges) { true }.isEmpty())
        }
    }

    @Test fun corruptCyclicRegistryDoesNotHangOrInventAnOriginal() {
        val cycle = edges + PhotoVersionEdge(compressed, original, PhotoVersionOperation.Edit, null, "JPEG")
        assertTrue(photoVersionFamily(compressed, cycle) { true }.isEmpty())
    }

    private fun id(id: Long) = PhotoVersionIdentity("external_primary", id, 1700000000, id + 10)
}
