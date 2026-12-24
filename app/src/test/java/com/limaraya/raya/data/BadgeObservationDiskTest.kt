package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test
import java.io.*

class BadgeObservationDiskTest {
    private val prefix = "a".repeat(64)
    @Test fun cacheRoundTripUsesOnlyDigestAndAiFlag() {
        val other = "b".repeat(64)
        val data = mapOf("${prefix}2" to BadgeFlags(ai = true), "${other}2" to BadgeFlags(ai = false))
        val bytes = ByteArrayOutputStream().apply { DataOutputStream(this).use { BadgeObservationDisk.write(it, data) } }.toByteArray()
        val stored = DataInputStream(ByteArrayInputStream(bytes)).use(BadgeObservationDisk::read)
        assertEquals(data, stored)
        assertEquals(BadgeFlags(ai = true), BadgeObservationDisk.lookup(stored, prefix))
        assertEquals(BadgeFlags(ai = false), BadgeObservationDisk.lookup(stored, other))
        assertNull(BadgeObservationDisk.lookup(stored, "c".repeat(64)))
    }

    @Test fun legacyCombinedObservationMigratesButGpsOnlyDoesNotBecomeAiNegative() {
        val gpsOnly = "b".repeat(64)
        val aiOnly = "c".repeat(64)
        val combinedNegative = "d".repeat(64)
        val bytes = ByteArrayOutputStream().apply {
            DataOutputStream(this).use {
                it.writeInt(1)
                it.writeUTF(AI_LABEL_DB_VERSION)
                it.writeInt(4)
                it.writeUTF("${prefix}3")
                it.writeByte(3)
                it.writeUTF("${gpsOnly}1")
                it.writeByte(1)
                it.writeUTF("${aiOnly}2")
                it.writeByte(2)
                it.writeUTF("${combinedNegative}3")
                it.writeByte(1)
            }
        }.toByteArray()
        val stored = DataInputStream(ByteArrayInputStream(bytes)).use(BadgeObservationDisk::read)
        assertEquals(setOf("${prefix}2", "${aiOnly}2", "${combinedNegative}2"), stored.keys)
        assertEquals(BadgeFlags(ai = true), BadgeObservationDisk.lookup(stored, prefix))
        assertEquals(BadgeFlags(ai = true), BadgeObservationDisk.lookup(stored, aiOnly))
        assertEquals(BadgeFlags(ai = false), BadgeObservationDisk.lookup(stored, combinedNegative))
        assertNull(BadgeObservationDisk.lookup(stored, gpsOnly))
    }
    @Test fun obsoleteSchemaAndMalformedKeysDoNotBecomeObservations() {
        val obsolete = ByteArrayOutputStream().apply { DataOutputStream(this).use { it.writeInt(0) } }.toByteArray()
        assertTrue(DataInputStream(ByteArrayInputStream(obsolete)).use(BadgeObservationDisk::read).isEmpty())
        val malformed = ByteArrayOutputStream().apply {
            DataOutputStream(this).use { BadgeObservationDisk.write(it, mapOf("raw-filename.jpg" to BadgeFlags(ai = true))) }
        }.toByteArray()
        assertThrows(IllegalArgumentException::class.java) {
            DataInputStream(ByteArrayInputStream(malformed)).use(BadgeObservationDisk::read)
        }
    }
}
