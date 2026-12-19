package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaInfoUiTest {
    @Test
    fun sourceLabelDistinguishesUnverifiedFilenameFromMetadata() {
        assertNull(mediaAiSourceLabel(null, null, null))
        assertNull(mediaAiSourceLabel("  ", AiConfidence.Tinggi, "header"))
        assertEquals("Possible AI · Example", mediaAiSourceLabel("Example", AiConfidence.Rendah, "file name"))
        assertEquals("Possible AI · Example", mediaAiSourceLabel("Example", AiConfidence.Tinggi, "file name"))
        assertEquals("Possible AI", mediaAiSourceLabel("AI", null, null))
        assertEquals("AI label", mediaAiSourceLabel("AI", AiConfidence.Sedang, "header"))
        assertEquals("AI label · Example", mediaAiSourceLabel("Example", AiConfidence.Tinggi, "claim_generator"))
    }

    @Test
    fun technicalLineDoesNotInventMissingInformation() {
        assertEquals("2.4 MB · 2000 × 1200 · JPEG", mediaInfoSummary("2.4 MB", 2000, 1200, "JPEG", null))
        assertEquals("MP4 · 0:24", mediaInfoSummary(null, 1200, 0, "MP4", "0:24"))
        assertEquals("", mediaInfoSummary(" ", 0, 0, null, " "))
    }

    @Test
    fun savedEditsUseSameBoundsAndNormalizationAsLocalStorage() {
        assertEquals(
            MediaInfoEdits(setOf("garden", "film"), 4, "notes"),
            mediaInfoEdits("garden, film, garden, , ", 4, " notes  "),
        )
        val many = (1..40).joinToString(",") { "${it}-" + "x".repeat(70) }
        val bounded = mediaInfoEdits(many, 99, "x".repeat(2200))
        assertEquals(32, bounded.tags.size)
        assertEquals(64, bounded.tags.first().length)
        assertEquals(5, bounded.rating)
        assertEquals(2000, bounded.caption.length)
        assertEquals(0, mediaInfoEdits("", -1, "").rating)
    }
}
