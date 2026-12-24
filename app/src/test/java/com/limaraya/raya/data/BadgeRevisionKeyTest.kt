package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BadgeRevisionKeyTest {
    private val revision = BadgeRevisionKey("content://media/123", 100, 10, 20, 30, false, true, true)

    @Test fun sameMediaRevisionAndBadgeOptionsReuseKey() {
        assertEquals(revision, revision.copy())
    }

    @Test fun successfulScansAreReusedAcrossToggleChanges() {
        val gpsOnly = revision.copy(ai = false)
        val aiOnly = revision.copy(gps = false)
        val full = BadgeFlags(gps = true, ai = true)
        assertEquals(BadgeFlags(gps = true), resolveBadgeFlags(mapOf(revision to full), gpsOnly))
        assertEquals(BadgeFlags(ai = true), resolveBadgeFlags(mapOf(revision to full), aiOnly))
        assertEquals(full, resolveBadgeFlags(mapOf(gpsOnly to BadgeFlags(gps = true), aiOnly to BadgeFlags(ai = true)), revision))
        assertNull(resolveBadgeFlags(mapOf(gpsOnly to BadgeFlags(gps = true)), revision))
        assertEquals(BadgeFlags(gps = true), knownBadgeFlags(mapOf(gpsOnly to BadgeFlags(gps = true)), revision))
        assertNull(resolveBadgeFlags(mapOf(revision to full), revision.copy(generation = 21)))
    }

    @Test fun editsReplacedMediaAndBadgeOptionsInvalidateKey() {
        listOf(
            revision.copy(uri = "content://media/124"),
            revision.copy(bytes = 101),
            revision.copy(added = 11),
            revision.copy(generation = 21),
            revision.copy(modified = 31),
            revision.copy(video = true),
            revision.copy(gps = false),
            revision.copy(ai = false),
            revision.copy(sourceName = "New image.jpg"),
            revision.copy(sourceName = "seedream.png"),
        ).forEach { assertNotEquals(revision, it) }
    }
}
