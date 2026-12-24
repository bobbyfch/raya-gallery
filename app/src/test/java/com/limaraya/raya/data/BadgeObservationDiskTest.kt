package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test
import java.io.*

class BadgeObservationDiskTest {
    private val prefix = "a".repeat(64)
    @Test fun cacheRoundTripUsesOnlyDigestAndFlags() {
        val data = mapOf("${prefix}1" to BadgeFlags(gps = true), "${prefix}2" to BadgeFlags(ai = true))
        val bytes = ByteArrayOutputStream().apply { DataOutputStream(this).use { BadgeObservationDisk.write(it, data) } }.toByteArray()
        val stored = DataInputStream(ByteArrayInputStream(bytes)).use(BadgeObservationDisk::read)
        assertEquals(data, stored)
        assertEquals(BadgeFlags(gps = true, ai = true), BadgeObservationDisk.lookup(stored, prefix, 3))
        assertNull(BadgeObservationDisk.lookup(stored, "b".repeat(64), 3))
        assertNull(BadgeObservationDisk.lookup(mapOf("${prefix}1" to BadgeFlags(gps = true)), prefix, 3))
        assertEquals(BadgeFlags(ai = true), BadgeObservationDisk.lookup(mapOf("${prefix}3" to BadgeFlags(true, true)), prefix, 2))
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
