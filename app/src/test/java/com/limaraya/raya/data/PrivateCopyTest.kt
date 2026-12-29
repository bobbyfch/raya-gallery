package com.limaraya.raya.data

import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrivateCopyTest {
    @get:Rule val directory = TemporaryFolder()

    @Test fun sampleRoundsUpAndAccountsForHeapAndHostileBounds() {
        val heap = 256L * 1024 * 1024
        assertEquals(1, privatePhotoSample(4096, 4096, 4096, heap))
        assertEquals(2, privatePhotoSample(4096, 4096, 4096, heap / 2))
        assertEquals(4, privatePhotoSample(8193, 1, 4096, heap))
        assertEquals(524288, privatePhotoSample(Int.MAX_VALUE, Int.MAX_VALUE, 4096, heap))
        assertNull(privatePhotoSample(0, 1, 4096, heap))
        assertNull(privatePhotoSample(100, 100, 0, heap))
        assertNull(privatePhotoSample(Int.MAX_VALUE, 1, 1, heap))
    }

    @Test fun failedOrCancelledShareDoesNotLeavePrivateBytes() {
        val file = File(directory.root, "salinan.jpg")
        for (failure in listOf(IOException("full"), CancellationException())) {
            val caught = runCatching {
                withShareFile<Unit>(file) {
                    it.writeText("incomplete")
                    throw failure
                }
            }.exceptionOrNull()
            assertSame(failure, caught)
            assertFalse(file.exists())
        }
        assertTrue(runCatching { withShareFile(file) { Unit } }.isFailure)
        assertFalse(file.exists())
    }

    @Test fun occupiedNameNeverOverwritesEarlierShare() {
        val file = File(directory.root, "画 🌿.jpg")
        withShareFile(file) { it.writeText("first") }
        assertTrue(runCatching { withShareFile(file) { it.writeText("second") } }.isFailure)
        assertEquals("first", file.readText())
    }
}
