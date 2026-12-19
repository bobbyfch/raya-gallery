package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BurstStackTest {
    private fun frame(
        name: String,
        time: Long,
        folder: String = "DCIM/Camera",
        day: Long = 2,
        photo: Boolean = true,
        captured: Long = time,
    ) = BurstFrame(name, folder, time, captured, day, 4000, 3000, photo)

    @Test
    fun explicitTagsGroupButDoNotCrossDateHeadingsOrCaptureSessions() {
        val frames = listOf(
            frame("IMG_123_BURST001.jpg", 1000),
            frame("IMG_123_BURST002.jpg", 1100),
            frame("IMG_123_BURST003.jpg", 1200, day = 3),
            frame("IMG_123_BURST20261208121900_COVER.jpg", 1300, day = 3),
            frame("IMG_123_BURST20261208121901.jpg", 1400, day = 3),
        )
        assertEquals(listOf(0..1), findBurstStacks(frames))
    }

    @Test
    fun inferredSequencesNeedThreeMatchingConsecutiveCameraNumbers() {
        val frames = (13 downTo 11).mapIndexed { index, number ->
            frame("DSCF_00$number.jpg", 3000L - index * 250L)
        }
        assertEquals(listOf(0..2), findBurstStacks(frames))
        assertEquals(listOf(0..2), findBurstStacks(frames.reversed()))
        assertEquals(emptyList<IntRange>(), findBurstStacks(frames.take(2)))
        assertEquals(
            emptyList<IntRange>(),
            findBurstStacks(frames.map { it.copy(capturedMs = 0L) }),
        )
    }

    @Test
    fun separateFoldersAndNonPhotoItemsBreakStacks() {
        val a = frame("IMG_ABC_BURST001.jpg", 1_000)
        val b = frame("IMG_ABC_BURST002.jpg", 1_800)
        assertEquals(emptyList<IntRange>(), findBurstStacks(listOf(a, b.copy(folder = "Downloads"))))
        assertEquals(emptyList<IntRange>(), findBurstStacks(listOf(a, b.copy(isPhoto = false))))
        assertEquals(emptyList<IntRange>(), findBurstStacks(listOf(a, b.copy(sortTimeMs = 50_000))))
    }
}
