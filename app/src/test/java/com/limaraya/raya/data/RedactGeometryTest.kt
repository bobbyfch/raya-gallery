package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun brushCoordinatesAndWidthStayBoundedWhenMovedOrResized() {
        val start = RedactPoint(.13f, .42f)
        val finish = RedactPoint(.81f, .44f)
        val brush = redactBrush(listOf(start, finish), 1000, 800, 32f, RedactEffect.Solid, 70)!!
        assertEquals(RedactShape.Brush, brush.shape)
        assertEquals(start.x, brush.brushPoint(brush.brushPoints.first()).x, .0001f)
        assertEquals(finish.y, brush.brushPoint(brush.brushPoints.last()).y, .0001f)
        assertTrue(brush.box.top < start.y && brush.box.bottom > finish.y)
        val moved = brush.copy(box = brush.box.move(.1f, -.1f))
        assertEquals(brush.brushPoints, moved.brushPoints)
        assertEquals(brush.brushRatio, moved.brushRatio)
        assertTrue(moved.brushPoint(moved.brushPoints.first()).y < start.y)
        val dot = redactBrush(listOf(RedactPoint(0f, 0f)), 100, 100, 10f, RedactEffect.Solid, 70)!!
        assertEquals(0f, dot.box.left)
        assertEquals(0f, dot.box.top)
        assertTrue(dot.box.right > 0f && dot.box.bottom > 0f)
        assertNull(redactBrush(emptyList(), 100, 100, 10f, RedactEffect.Solid, 70))
        assertNull(redactBrush(listOf(start), 100, 100, Float.NaN, RedactEffect.Solid, 70))
    }

    @Test fun opaqueRegionsAlwaysRenderAfterCosmeticsEvenIfAddedFirst() {
        val box = RedactBox(.2f, .2f, .8f, .8f)
        val solid = RedactRegion(box)
        val mosaic = solid.copy(effect = RedactEffect.Mosaic)
        val blur = solid.copy(effect = RedactEffect.Blur)
        assertEquals(listOf(mosaic, blur, solid), redactRenderOrder(listOf(solid, mosaic, blur)))
        val weak = redactEffectGrid(400, 300, 1)
        val strong = redactEffectGrid(400, 300, 100)
        assertTrue(strong.first < weak.first && strong.second < weak.second)
        assertEquals(1 to 1, redactEffectGrid(1, 1, 100))
        assertTrue(redactEffectGrid(8192, 2, 1).first <= 512)
    }

    @Test fun pinchKeepsTheCentroidAnchorAndBoundsExtremePanAndZoom() {
        val current = RedactTransform()
        val old = RedactPoint(120f, 160f)
        val next = RedactPoint(130f, 170f)
        val a = redactViewport(400, 400, 400, 400, current.zoom, current.pan)!!.normalize(old.x, old.y)!!
        val result = redactPinch(400, 400, 400, 400, current, old, next, 2f)
        val b = redactViewport(400, 400, 400, 400, result.zoom, result.pan)!!.normalize(next.x, next.y)!!
        assertEquals(2f, result.zoom)
        assertEquals(a.x, b.x, .005f)
        assertEquals(a.y, b.y, .005f)
        val extreme = redactPinch(400, 400, 400, 400, result, next, RedactPoint(10000f, -10000f), 100f)
        assertEquals(4f, extreme.zoom)
        assertEquals(1f, extreme.pan.x)
        assertEquals(-1f, extreme.pan.y)
        assertEquals(current, redactPinch(400, 400, 400, 400, current, old, next, Float.NaN))
    }

    @Test fun undoRedoAndNewEditPreserveWholeRegionsAndHistoryBound() {
        val region = RedactRegion(RedactBox(.2f, .2f, .8f, .8f), RedactShape.Oval, RedactEffect.Mosaic, 50)
        val edited = RedactEdits().commit(listOf(region))
        assertTrue(edited.undoStep().regions.isEmpty())
        assertEquals(listOf(region), edited.undoStep().redoStep().regions)
        val replaced = edited.undoStep().commit(listOf(region.copy(effect = RedactEffect.Solid)))
        assertTrue(replaced.redo.isEmpty())
        var history = edited
        repeat(100) { index -> history = history.commit(listOf(region.copy(strength = index + 1))) }
        assertTrue(history.undo.size <= 32)
        assertFalse(history.regions.isEmpty())
    }

}
