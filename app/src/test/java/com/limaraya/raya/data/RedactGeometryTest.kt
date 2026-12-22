package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactGeometryTest {
    @Test fun reverseDragClampsToImageAndRejectsZeroArea() {
        assertEquals(RedactBox(0f, .2f, .8f, 1f),
            RedactBox.from(RedactPoint(.8f, 1.2f), RedactPoint(-.2f, .2f)))
        assertNull(RedactBox.from(RedactPoint(.2f, .2f), RedactPoint(.2f, .8f)))
        assertNull(RedactBox.from(RedactPoint(Float.NaN, 0f), RedactPoint(1f, 1f)))
    }

    @Test fun exportedBoundsRoundOutwardAndIncludeSafetyPixel() {
        val box = RedactBox(.103f, .201f, .704f, .807f)
        assertEquals(RedactPixelBox(9, 19, 72, 82), box.pixelBounds(100, 100))
        assertEquals(RedactPixelBox(0, 0, 100, 200), RedactBox(0f, 0f, 1f, 1f).pixelBounds(100, 200))
        assertEquals(RedactPixelBox(0, 0, 1, 1), box.pixelBounds(1, 1))
    }

    @Test fun previewAndTouchRoundTripAtEachZoomAndViewport() {
        val points = listOf(RedactPoint(0f, 0f), RedactPoint(.17f, .88f), RedactPoint(1f, 1f))
        for ((screenW, screenH) in listOf(320 to 480, 1080 to 2400, 1000 to 400, 1300 to 900))
            for ((imageW, imageH) in listOf(1080 to 2400, 8192 to 300, 256 to 256))
                for (zoom in listOf(1f, 2f, 4f))
                    for (pan in listOf(RedactPoint(0f, 0f), RedactPoint(-1f, 1f), RedactPoint(1f, -1f))) {
                        val viewport = redactViewport(screenW, screenH, imageW, imageH, zoom, pan)!!
                        for (point in points) {
                            val screen = viewport.screen(point)
                            val actual = viewport.normalize(screen.x, screen.y, clamp = true)!!
                            assertEquals(point.x, actual.x, .0001f)
                            assertEquals(point.y, actual.y, .0001f)
                        }
                        val hit = RedactBox(.137f, .243f, .661f, .799f)
                        val pixel = hit.pixelBounds(imageW, imageH)
                        assertTrue(pixel.left <= hit.left * imageW)
                        assertTrue(pixel.top <= hit.top * imageH)
                        assertTrue(pixel.right >= hit.right * imageW)
                        assertTrue(pixel.bottom >= hit.bottom * imageH)
                    }
    }

    @Test fun letterboxIsNotImageAndPanNeverExposesExtraCanvas() {
        val v = redactViewport(400, 400, 100, 200)!!
        assertEquals(100, v.left)
        assertNull(v.normalize(1f, 50f))
        assertNotNull(v.normalize(100f, 50f))
        val pan = redactViewport(400, 400, 100, 200, 4f, RedactPoint(1f, -1f))!!
        assertTrue(pan.left <= 0 && pan.top <= 0)
        assertTrue(pan.left + pan.width >= 400 && pan.top + pan.height >= 400)
        assertEquals(RedactPoint(1f, -1f), pan.panBy(RedactPoint(0f, 0f), 10_000f, -10_000f))
    }

    @Test fun moveResizeUndoInputsNeverAllowInvertedRectangles() {
        val original = RedactBox(.2f, .2f, .6f, .5f)
        val moved = original.move(1f, -1f)
        assertEquals(1f, moved.right, .0001f)
        assertEquals(0f, moved.top, .0001f)
        assertEquals(original.right - original.left, moved.right - moved.left, .0001f)
        val shrunk = original.resizeTo(RedactHandle.TopLeft, RedactPoint(1f, 1f))
        assertTrue(shrunk.left < shrunk.right && shrunk.top < shrunk.bottom)
        assertEquals(original.right, shrunk.right)
        val enlarged = original.resizeTo(RedactHandle.BottomRight, RedactPoint(1.5f, 1.5f))
        assertEquals(1f, enlarged.right)
        assertEquals(1f, enlarged.bottom)
        val viewport = redactViewport(400, 400, 100, 100)!!
        val corner = viewport.screen(RedactPoint(.2f, .2f))
        assertEquals(RedactHandle.TopLeft, viewport.handleAt(original, corner.x, corner.y, 10f))
    }

    @Test fun sourceMemoryLimitIsBoundedAndSmallImagesNeverUpscale() {
        assertEquals(1080 to 2400, redactDecodeSize(1080, 2400))
        for ((w, h) in listOf(100_000 to 600, 8000 to 6000, 20000 to 20000, Int.MAX_VALUE to 1)) {
            val (tw, th) = redactDecodeSize(w, h)
            assertTrue(tw > 0 && th > 0)
            assertTrue(tw <= REDACT_MAX_EDGE && th <= REDACT_MAX_EDGE)
            assertTrue(tw.toLong() * th <= REDACT_MAX_PIXELS)
            assertTrue(tw <= w && th <= h)
        }
    }
}
