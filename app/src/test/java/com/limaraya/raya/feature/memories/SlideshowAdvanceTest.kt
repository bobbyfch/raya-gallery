package com.limaraya.raya.feature.memories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SlideshowAdvanceTest {
    @Test fun offAndReducedMotionStillAdvanceToTheNextPhoto() {
        assertEquals(SlideshowAdvance(1, false), slideshowAdvance(0, 3, false))
        assertEquals(SlideshowAdvance(2, false), slideshowAdvance(1, 3, false))
        assertEquals(SlideshowAdvance(0, false), slideshowAdvance(2, 3, false))
    }

    @Test fun fullMotionAnimatesForwardButSnapsTheWrap() {
        assertEquals(SlideshowAdvance(1, true), slideshowAdvance(0, 3, true))
        assertEquals(SlideshowAdvance(0, false), slideshowAdvance(2, 3, true))
        assertNull(slideshowAdvance(0, 1, true))
        assertNull(slideshowAdvance(-1, 3, false))
    }
}
