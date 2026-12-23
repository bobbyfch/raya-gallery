package com.limaraya.raya.feature.memories

import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.SlideshowStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlideshowMotionTest {
    @Test fun reducedAndOffAlwaysUseSimpleSlideWithoutOverridingSavedStyle() {
        SlideshowStyle.entries.forEach { style ->
            assertEquals(style, effectiveSlideshowStyle(style, MotionMode.Penuh))
            assertEquals(SlideshowStyle.Slide, effectiveSlideshowStyle(style, MotionMode.Ringan))
            assertEquals(SlideshowStyle.Slide, effectiveSlideshowStyle(style, MotionMode.Mati))
        }
    }

    @Test fun dissolveRequiresFullMotionAdjacentStillPhotosOnly() {
        val style = SlideshowStyle.Dissolve
        assertTrue(slideshowCanDissolve(style, MotionMode.Penuh, true, true, true))
        assertFalse(slideshowCanDissolve(style, MotionMode.Penuh, false, true, true))
        assertFalse(slideshowCanDissolve(style, MotionMode.Penuh, true, false, true))
        assertFalse(slideshowCanDissolve(style, MotionMode.Penuh, true, true, false))
        assertFalse(slideshowCanDissolve(style, MotionMode.Ringan, true, true, true))
        assertFalse(slideshowCanDissolve(style, MotionMode.Mati, true, true, true))
        assertFalse(slideshowCanDissolve(SlideshowStyle.PhotoPrints, MotionMode.Penuh, true, true, true))
    }

    @Test fun settledPhotoPrintIsFlatAndOffsetsStayBounded() {
        val flat = PhotoPrintPose(1f, 0f, 0f, 1f)
        assertEquals(flat, photoPrintPose(0f, false))
        assertEquals(flat, photoPrintPose(Float.NaN, false))
        assertEquals(flat, photoPrintPose(Float.POSITIVE_INFINITY, true))
        for (offset in listOf(-10f, -1f, -.5f, .5f, 1f, 10f)) {
            val pose = photoPrintPose(offset, false)
            assertTrue(pose.scale in .9f..1f)
            assertTrue(pose.rotation in -6f..6f)
            assertTrue(pose.dropFraction in 0f..0.07f)
            assertTrue(pose.alpha in .7f..1f)
            assertEquals(-pose.rotation, photoPrintPose(offset, true).rotation, .0001f)
        }
    }
}
