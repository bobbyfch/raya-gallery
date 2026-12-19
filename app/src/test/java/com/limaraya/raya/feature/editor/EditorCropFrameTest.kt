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
