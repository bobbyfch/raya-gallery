package com.limaraya.raya.feature.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPictureInPictureTest {
    @Test fun `aspect ratio is bounded even for extreme media`() {
        assertEquals(1778, pictureInPictureAspectUnits(1920, 1080))
        assertEquals(563, pictureInPictureAspectUnits(1080, 1920))
        assertEquals(1000, pictureInPictureAspectUnits(100, 100))
        assertEquals(420, pictureInPictureAspectUnits(1, Int.MAX_VALUE))
        assertEquals(2380, pictureInPictureAspectUnits(Int.MAX_VALUE, 1))
        assertEquals(1778, pictureInPictureAspectUnits(0, 0))
    }

    @Test fun `auto PiP only allows active playing unprotected supported video`() {
        assertTrue(videoAutoPictureInPictureAllowed(true, true, false, false, true))
        assertFalse(videoAutoPictureInPictureAllowed(false, true, false, false, true))
        assertFalse(videoAutoPictureInPictureAllowed(true, false, false, false, true))
        assertFalse(videoAutoPictureInPictureAllowed(true, true, true, false, true))
        assertFalse(videoAutoPictureInPictureAllowed(true, true, false, true, true))
        assertFalse(videoAutoPictureInPictureAllowed(true, true, false, false, false))
    }
}
