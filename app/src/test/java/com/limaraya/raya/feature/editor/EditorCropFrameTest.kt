package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.NormalizedCrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorCropFrameTest {
    private val focalSubject = NormalizedCrop(0.33f, 0.24f, 0.61f, 0.68f)

    @Test fun aspectChangeKeepsCenterAndZoomWhenThereIsRoom() {
        val result = fitEditorCrop(focalSubject, EditorCropAspect.Story, 4f / 3f, 0)
        assertEquals((focalSubject.left + focalSubject.right) / 2f,
            (result.left + result.right) / 2f, 0.00001f)
        assertEquals((focalSubject.top + focalSubject.bottom) / 2f,
            (result.top + result.bottom) / 2f, 0.00001f)
        assertEquals(focalSubject.width * focalSubject.height, result.width * result.height, 0.00001f)
        assertEquals(9f / 16f, (4f / 3f) * result.width / result.height, 0.00001f)
    }

    @Test fun ratioStaysLockedAcrossNinetyDegreeTurnsAndSourceResolutions() {
        for (rotation in 0..3) {
            for ((w, h) in listOf(1293 to 1600, 3239 to 4007, 1500 to 750)) {
                for (ratio in listOf(EditorCropAspect.Story, EditorCropAspect.Portrait, EditorCropAspect.Widescreen)) {
                    val rect = editorPixelCrop(w, h, focalSubject, ratio, rotation)
                    val rotated = rotation % 2 == 1
                    val savedW = if (rotated) rect.bottom - rect.top else rect.right - rect.left
                    val savedH = if (rotated) rect.right - rect.left else rect.bottom - rect.top
                    assertEquals(ratio.width * savedH, ratio.height * savedW)
                    assertTrue(rect.left >= 0 && rect.top >= 0 && rect.right <= w && rect.bottom <= h)
                }
            }
        }
    }

    @Test fun edgeSubjectStaysOnImageAndTinyImageNeverProducesEmptyCrop() {
        val crop = NormalizedCrop(0.83f, 0f, 1f, 0.21f)
        val rect = editorPixelCrop(1001, 463, crop, EditorCropAspect.Widescreen, 2)
        assertTrue(rect.right <= 1001 && rect.top >= 0)
        assertTrue((rect.left + rect.right) / 2f > 800f)
        val tiny = editorPixelCrop(2, 3, crop, EditorCropAspect.Story, 1)
        assertTrue(tiny.right > tiny.left && tiny.bottom > tiny.top)
    }

    @Test fun freeKeepsExistingFrameAndOriginalKeepsSourceShape() {
        assertEquals(focalSubject, fitEditorCrop(focalSubject, EditorCropAspect.Free, 4f / 3f, 1))
        val result = fitEditorCrop(focalSubject, EditorCropAspect.Original, 4f / 3f, 1)
        assertEquals(result.width, result.height, 0.00001f)
    }
}

class EditorCropHandleTest {
    private val full = NormalizedCrop(0f, 0f, 1f, 1f)

    @Test fun handleHitZonesCoverCornersAndEdges() {
        assertEquals(EditorCropHandle.TopLeft, editorCropHandleAt(0.01f, 0.01f, 0.1f, 0.1f))
        assertEquals(EditorCropHandle.BottomRight, editorCropHandleAt(0.99f, 0.99f, 0.1f, 0.1f))
        assertEquals(EditorCropHandle.Left, editorCropHandleAt(0.01f, 0.5f, 0.1f, 0.1f))
        assertEquals(EditorCropHandle.Bottom, editorCropHandleAt(0.5f, 0.99f, 0.1f, 0.1f))
        assertEquals(null, editorCropHandleAt(0.5f, 0.5f, 0.1f, 0.1f))
    }

    @Test fun freeCornerDragFromFullFrameActuallyShrinks() {
        val result = dragEditorCrop(full, EditorCropHandle.BottomRight, -0.25f, -0.5f, 0, false, false)
        assertEquals(0f, result.left, 0.0001f)
        assertEquals(0f, result.top, 0.0001f)
        assertEquals(0.75f, result.right, 0.0001f)
        assertEquals(0.5f, result.bottom, 0.0001f)
    }

    @Test fun freeEdgeDragMovesOnlyThatEdge() {
        val crop = NormalizedCrop(0.2f, 0.2f, 0.8f, 0.8f)
        val result = dragEditorCrop(crop, EditorCropHandle.Left, 0.5f, 0f, 0, false, false)
        assertEquals(0.5f, result.left, 0.0001f)
        assertEquals(0.8f, result.right, 0.0001f)
        assertEquals(0.2f, result.top, 0.0001f)
        assertEquals(0.8f, result.bottom, 0.0001f)
    }

    @Test fun dragClampsInsidePhotoAndKeepsMinimum() {
        val result = dragEditorCrop(full, EditorCropHandle.TopLeft, 5f, 5f, 0, false, false)
        assertTrue(result.width >= 0.04f - 0.0001f && result.height >= 0.04f - 0.0001f)
        assertTrue(result.left >= 0f && result.top >= 0f && result.right <= 1f && result.bottom <= 1f)
        val expanded = dragEditorCrop(
            NormalizedCrop(0.4f, 0.4f, 0.6f, 0.6f),
            EditorCropHandle.BottomRight, 5f, 5f, 0, false, false,
        )
        assertEquals(1f, expanded.right, 0.0001f)
        assertEquals(1f, expanded.bottom, 0.0001f)
    }

    @Test fun lockedCornerDragKeepsRatioAndAnchor() {
        val crop = NormalizedCrop(0.25f, 0.25f, 0.75f, 0.5f) // ratio 2
        val result = dragEditorCrop(crop, EditorCropHandle.BottomRight, -0.5f, 0f, 0, false, true)
        assertEquals(0.25f, result.left, 0.0001f)
        assertEquals(0.25f, result.top, 0.0001f)
        assertEquals(2f, result.width / result.height, 0.001f)
    }

    @Test fun thinCropAtEveryEdgeDragsWithoutThrowing() {
        // Panorama/screenshot panjang aspek 1:1 menghasilkan crop setipis
        // 0,01 menempel tepi; menarik handle-nya dulu melempar
        // IllegalArgumentException dari rentang coerce kosong.
        val thin = listOf(
            NormalizedCrop(0f, 0.2f, 0.01f, 0.8f),
            NormalizedCrop(0.99f, 0.2f, 1f, 0.8f),
            NormalizedCrop(0.2f, 0f, 0.8f, 0.01f),
            NormalizedCrop(0.2f, 0.99f, 0.8f, 1f),
        )
        for (crop in thin) for (handle in EditorCropHandle.entries)
            for (lock in listOf(false, true)) for (rotation in 0..3)
                for (flipped in listOf(false, true)) {
                    val result = dragEditorCrop(crop, handle, 0.3f, -0.3f, rotation, flipped, lock)
                    assertTrue("$crop $handle lock=$lock rot=$rotation flip=$flipped -> $result",
                        result.left >= 0f && result.top >= 0f && result.right <= 1f &&
                            result.bottom <= 1f && result.width > 0f && result.height > 0f)
                }
    }

    @Test fun rotationAndFlipRoundTripDrag() {
        for (rotation in 0..3) {
            for (flipped in listOf(false, true)) {
                val crop = NormalizedCrop(0.2f, 0.3f, 0.8f, 0.9f)
                val result = dragEditorCrop(crop, EditorCropHandle.BottomRight, -0.2f, -0.2f, rotation, flipped, false)
                assertTrue("rot=$rotation flip=$flipped $result",
                    result.left >= 0f && result.top >= 0f && result.right <= 1f && result.bottom <= 1f &&
                        result.width > 0f && result.height > 0f)
                // Menarik sudut tampil ke dalam selalu mengecilkan luas.
                assertTrue("rot=$rotation flip=$flipped $result",
                    result.width * result.height < crop.width * crop.height)
            }
        }
    }
}
