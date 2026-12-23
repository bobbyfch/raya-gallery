package com.limaraya.raya.feature.memories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlideshowPlaybackLogicTest {
    private val ready = SlideshowVideoPhase.Ready

    @Test fun playbackIsAllowedOnlyForTheActiveForegroundSettledUntouchedPage() {
        assertTrue(slideshowCanRun(true, true, true, false, false, false))
        assertFalse(slideshowCanRun(false, true, true, false, false, false))
        assertFalse(slideshowCanRun(true, false, true, false, false, false))
        assertFalse(slideshowCanRun(true, true, false, false, false, false))
        assertFalse(slideshowCanRun(true, true, true, true, false, false))
        assertFalse(slideshowCanRun(true, true, true, false, true, false))
        assertFalse(slideshowCanRun(true, true, true, false, false, true))
    }

    @Test fun photosUseTimerButVideoWaitsForRealEndOrError() {
        assertEquals(SlideshowPlaybackAction.PhotoTimer, slideshowPlaybackAction(false, ready, true, 3))
        assertEquals(SlideshowPlaybackAction.PlayVideo, slideshowPlaybackAction(true, ready, true, 3))
        assertEquals(SlideshowPlaybackAction.PlayVideo, slideshowPlaybackAction(true, SlideshowVideoPhase.Loading, true, 3))
        assertEquals(SlideshowPlaybackAction.AdvanceVideo, slideshowPlaybackAction(true, SlideshowVideoPhase.Ended, true, 3))
        assertEquals(SlideshowPlaybackAction.SkipFailedVideo, slideshowPlaybackAction(true, SlideshowVideoPhase.Failed, true, 3))
        assertEquals(SlideshowPlaybackAction.Wait, slideshowPlaybackAction(true, SlideshowVideoPhase.Ended, false, 3))
    }

    @Test fun oneVideoCanPlayAndEndsWithoutLooping() {
        assertEquals(SlideshowPlaybackAction.PlayVideo, slideshowPlaybackAction(true, ready, true, 1))
        assertEquals(SlideshowPlaybackAction.Stop, slideshowPlaybackAction(true, SlideshowVideoPhase.Ended, true, 1))
        assertEquals(SlideshowPlaybackAction.Stop, slideshowPlaybackAction(true, SlideshowVideoPhase.Failed, true, 1))
        assertEquals(SlideshowPlaybackAction.Wait, slideshowPlaybackAction(false, ready, true, 1))
    }

    @Test fun videoProgressUsesRealDurationAndClampsUnknownBounds() {
        assertEquals(.5f, slideshowVideoProgress(500, 1000), .001f)
        assertEquals(0f, slideshowVideoProgress(500, -1), 0f)
        assertEquals(0f, slideshowVideoProgress(-500, 1000), 0f)
        assertEquals(1f, slideshowVideoProgress(2000, 1000), 0f)
    }
}
