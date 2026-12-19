package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorPhotoSourceTest {
    @Test fun aBoundsOnlyProbeStillProceedsToDecodePixels() {
        val order = mutableListOf<String>()
        val result = decodeEditorFallback(
            limit = 1600,
            readBounds = {
                order += "bounds"
                EditorPhotoSize(8000, 6000)
            },
            readPixels = { sample ->
                order += "pixels:$sample"
                "bitmap"
            },
        )
        assertEquals("bitmap", result)
        assertEquals(listOf("bounds", "pixels:4"), order)
    }

    @Test fun corruptBoundsNeverReachPixelDecode() {
        var decoded = false
        val result = decodeEditorFallback(
            limit = 1600,
            readBounds = { EditorPhotoSize(-1, -1) },
            readPixels = { decoded = true; "bitmap" },
        )
        assertNull(result)
        assertFalse(decoded)
    }

    @Test fun previewKeepsAspectAndNeverUpscalesSmallPhotos() {
        assertEquals(EditorPhotoSize(1600, 1200), editorPhotoSize(8000, 6000, 1600))
        assertEquals(EditorPhotoSize(1200, 1600), editorPhotoSize(6000, 8000, 1600))
        assertEquals(EditorPhotoSize(1, 1600), editorPhotoSize(1, 8000, 1600))
        assertEquals(EditorPhotoSize(1200, 800), editorPhotoSize(1200, 800, 1600))
    }
    @Test fun exportLimitScalesWithHeapAndIsBounded() {
        assertTrue(editorExportLimit(128L * 1024 * 1024) < editorExportLimit(256L * 1024 * 1024))
        assertEquals(6000, editorExportLimit(1024L * 1024 * 1024))
    }

    @Test fun straightenUsesTheSameCoverInLandscapeAndPortrait() {
        assertEquals(1f, editorStraightenCover(4000f, 3000f, 0f), 0.001f)
        val landscape = editorStraightenCover(4000f, 2000f, 12f)
        assertTrue(landscape > 1.3f)
        assertEquals(landscape, editorStraightenCover(2000f, 4000f, -12f), 0.001f)
    }

}
