package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SimilarPhotoStacksTest {
    private fun frame(n: Int, time: Long, bucket: Long = 1L, folder: String = "DCIM/Camera", photo: Boolean = true) =
        BurstFrame("image-$n.jpg", folder, time, time, bucket, 4000, 3000, photo)
    private val good = PhotoSignature(0x2222222222222222L, 120, 70)

    @Test fun twoMatchingNearbyPhotosCanStackWithoutBurstFilename() {
        val frames = listOf(frame(1, 10_000), frame(2, 12_000), frame(3, 50_000))
        assertEquals(setOf(0, 1), similarStackCandidates(frames, emptyList()))
        assertEquals(listOf(0..1), findSimilarPhotoStacks(frames, mapOf(0 to good, 1 to good)))
        assertEquals(emptyList<IntRange>(), findSimilarPhotoStacks(frames, mapOf(0 to good, 2 to good)))
    }

    @Test fun candidatesBoundedNewestFirstInBothSortOrders() {
        val frames = (0..30).map { frame(it, 10_000L + it * 1000) }
        assertEquals(setOf(27, 28, 29, 30), similarStackCandidates(frames, emptyList(), 4))
        assertEquals(setOf(0, 1, 2, 3), similarStackCandidates(frames.reversed(), emptyList(), 4))
        assertFalse(similarStackCandidates(frames, listOf(29..30)).any { it >= 29 })
        val distant = frames.take(2) + frame(31, 30L * 24 * 60 * 60 * 1000)
        assertEquals(emptySet<Int>(), similarStackCandidates(distant, emptyList()))
    }

    @Test fun unrelatedAndFailedDecodesNeverHidePhotos() {
        val a = frame(1, 10_000)
        val b = frame(2, 11_000)
        fun stacks(second: BurstFrame, signature: PhotoSignature = good) =
            findSimilarPhotoStacks(listOf(a, second), mapOf(0 to good, 1 to signature))
        assertEquals(emptyList<IntRange>(), stacks(b.copy(folder = "other")))
        assertEquals(emptyList<IntRange>(), stacks(b.copy(dateBucket = 2L)))
        assertEquals(emptyList<IntRange>(), stacks(b.copy(isPhoto = false)))
        assertEquals(emptyList<IntRange>(), stacks(b.copy(capturedMs = 0)))
        assertEquals(emptyList<IntRange>(), stacks(b, good.copy(meanLuma = 170)))
        assertEquals(emptyList<IntRange>(), stacks(b, good.copy(contrast = 2)))
        assertEquals(emptyList<IntRange>(), stacks(b, good.copy(hash = 0L)))
        assertEquals(emptyList<IntRange>(), findSimilarPhotoStacks(listOf(a, b), mapOf(0 to good)))
    }

    @Test fun nearDuplicateChainsDoNotSwallowDistinctLastImage() {
        val frames = listOf(frame(0, 10_000), frame(1, 11_000), frame(2, 12_000))
        val b = good.copy(hash = good.hash xor 0b11111)
        val c = b.copy(hash = b.hash xor (0b11111L shl 5))
        assertEquals(listOf(0..1), findSimilarPhotoStacks(frames, mapOf(0 to good, 1 to b, 2 to c)))
    }
}
