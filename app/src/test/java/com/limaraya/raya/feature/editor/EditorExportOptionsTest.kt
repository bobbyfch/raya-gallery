package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.NormalizedCrop
import org.junit.Assert.assertEquals
import org.junit.Test

class EditorExportOptionsTest {
    @Test fun smallCopiesDecodeOnlyTheRequestedEdgeUnlessTheFrameTrimsPixels() {
        val full = EditorState(rotationQuarters = 1)
        val story = full.copy(aspect = EditorCropAspect.Story)
        val zoom = full.copy(crop = NormalizedCrop(.25f, .25f, .75f, .75f))
        assertEquals(1280, editorExportDecodeEdge(full, 1280, 3600))
        assertEquals(3600, editorExportDecodeEdge(full, 0, 3600))
        assertEquals(1800, editorExportDecodeEdge(full, 2048, 1800))
        assertEquals(3600, editorExportDecodeEdge(story, 1280, 3600))
        assertEquals(1280, editorExportDecodeEdge(story.copy(fitWholePhoto = true), 1280, 3600))
        assertEquals(3600, editorExportDecodeEdge(zoom, 1280, 3600))
    }

    @Test fun smallCopyFallbackKeepsEnoughPixelsForTheLastResize() {
        val sample = decodeEditorFallback(
            limit = 1280,
            maxDecodePixels = 3600L * 3600,
            readBounds = { EditorPhotoSize(3200, 3000) },
            readPixels = { it },
        )
        assertEquals(2, sample)
    }

    @Test fun fullOrSmallSourceNeverUpscales() {
        assertEquals(2400 to 4000, editorExportDimensions(2400, 4000, 0))
        assertEquals(800 to 600, editorExportDimensions(800, 600, 1280))
    }

    @Test fun handlesWideAndTallCapsAndPreservesExactCropWhenPossible() {
        assertEquals(1280 to 640, editorExportDimensions(4000, 2000, 1280))
        assertEquals(1152 to 2048, editorExportDimensions(2250, 4000, 2048, true))
        assertEquals(1636 to 2045, editorExportDimensions(3200, 4000, 2048, true))
        assertEquals(1 to 1280, editorExportDimensions(1, 8000, 1280, true))
    }

    @Test fun outputFormatMetadataMatchesEncoderChoice() {
        assertEquals("image/jpeg", EditorExportFormat.Jpeg.mimeType)
        assertEquals("jpg", EditorExportFormat.Jpeg.extension)
        assertEquals("image/webp", EditorExportFormat.Webp.mimeType)
        assertEquals("webp", EditorExportFormat.Webp.extension)
    }
}
