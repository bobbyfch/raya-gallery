package com.limaraya.raya.feature.memories

import org.junit.Assert.*
import org.junit.Test

class MemoryVideoMakerPlanTest {
    private fun photo(id: Int, time: Long = id.toLong()) = VideoMakerSource("p$id", false, true, 0, time)
    private fun video(id: Int, length: Long = 10_000L) = VideoMakerSource("v$id", true, true, length, id.toLong())

    @Test fun mixedSelectionKeepsBothEvenWhenRareTypeMissesSample() {
        val items = (1..99).map { if (it == 2) video(it) else photo(it) }
        val plan = requireNotNull(planMemoryVideo(items, 15))
        assertEquals(6, plan.clips.size)
        assertTrue(plan.clips.any { it.video })
        assertTrue(plan.clips.any { !it.video })
        assertEquals(15_000L, plan.durationMs)
        assertEquals("p1", plan.clips.first().key)
        assertEquals("p99", plan.clips.last().key)
    }

    @Test fun neverRepeatsOrPadsShortSource() {
        val plan = requireNotNull(planMemoryVideo(listOf(photo(1), video(2, 1_000L)), 60))
        assertEquals(5_000L, plan.durationMs)
        assertEquals(2, plan.clips.size)
        assertEquals(1_000L, plan.clips.last().durationMs)
        assertEquals(0L, plan.clips.last().startMs)
    }

    @Test fun clampsVideoAndUsesCenteredTrim() {
        val plan = requireNotNull(planMemoryVideo(listOf(video(1, 20_000L)), 15))
        assertEquals(VideoMakerClip("v1", true, 6_000L, 8_000L), plan.clips.single())
    }

    @Test fun chronologicalOnlyWhenKnownAndCapIsStrict() {
        val plan = requireNotNull(planMemoryVideo((1..100).map { photo(it) }.reversed(), 60))
        assertEquals(16, plan.clips.size)
        assertEquals(60_000L, plan.durationMs)
        assertEquals("p1", plan.clips.first().key)
        assertEquals("p100", plan.clips.last().key)
        assertEquals(listOf("p2", "p1"), requireNotNull(planMemoryVideo(listOf(photo(2, 0), photo(1)), 15)).clips.map { it.key })
        assertNull(planMemoryVideo(listOf(video(1, 500L), photo(3).copy(eligible = false)), 30))
        assertNull(planMemoryVideo(listOf(photo(1)), 20))
    }
}
