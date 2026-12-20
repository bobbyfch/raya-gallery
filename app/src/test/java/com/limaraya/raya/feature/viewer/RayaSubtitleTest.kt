package com.limaraya.raya.feature.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RayaSubtitleTest {
    @Test fun recognizesRequestedFormatsEvenWhenProviderReportsGenericText() {
        assertEquals("application/x-subrip", rayaSubtitleMime("scene.ID.SRT", "text/plain"))
        assertEquals("text/vtt", rayaSubtitleMime("movie.vtt", null))
        assertEquals("text/x-ssa", rayaSubtitleMime("movie.ass", "application/octet-stream"))
        assertEquals("text/x-ssa", rayaSubtitleMime("movie.ssa", null))
        assertEquals("application/ttml+xml", rayaSubtitleMime("movie.ttml", "text/xml"))
    }

    @Test fun usesSpecificProviderMimeOnlyWhenNameHasNoExtension() {
        assertEquals("text/vtt", rayaSubtitleMime("123", "Text/VTT; charset=UTF-8"))
        assertNull(rayaSubtitleMime("subtitle.txt", "text/vtt"))
        assertNull(rayaSubtitleMime("movie.srt.apk", "application/x-subrip"))
        assertNull(rayaSubtitleMime("123", "text/plain"))
    }
}
