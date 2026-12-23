package com.limaraya.raya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class VoiceStoryStoreTest {
    @Test fun boundedCopyRejectsUntrustedLength() = runBlocking {
        val output = ByteArrayOutputStream()
        try {
            copyVoiceWithinLimit(ByteArrayInputStream(ByteArray(5)), output, 4)
            fail("oversize accepted")
        } catch (_: VoiceLimitExceeded) {
            assertTrue(output.size() <= 4)
        }
    }

    @Test fun exactLimitIsAllowed() = runBlocking {
        val source = byteArrayOf(1, 2, 3, 4)
        val output = ByteArrayOutputStream()
        assertEquals(4L, copyVoiceWithinLimit(ByteArrayInputStream(source), output, 4))
        assertArrayEquals(source, output.toByteArray())
    }

    @Test fun identitiesDoNotCrossVolumeOrRecycledPhoto() {
        val source = VoiceStorySource("content://media/external/images/media/1", "external_primary", 100)
        assertNotEquals(source.revision("v1"), source.revision("v2"))
        assertNotEquals(source.revision("v1"), source.copy(dateAdded = 101).revision("v1"))
        assertNotEquals(source.revision("v1"), source.copy(volume = "sdcard").revision("v1"))
    }
}
