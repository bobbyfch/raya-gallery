package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BadgeRevisionKeyTest {
    private val revision = BadgeRevisionKey("content://media/123", 100, 10, 20, 30, false, true, true)

    @Test fun sameMediaRevisionAndBadgeOptionsReuseKey() {
        assertEquals(revision, revision.copy())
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
            revision.copy(sourceName = "seedream.png"),
        ).forEach { assertNotEquals(revision, it) }
    }
}
