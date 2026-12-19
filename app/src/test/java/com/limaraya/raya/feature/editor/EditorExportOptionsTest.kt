package com.limaraya.raya.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class EditorExportOptionsTest {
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
