package com.limaraya.raya.feature.viewer

import androidx.media3.common.Player
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaDocumentQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import java.io.ByteArrayInputStream
import org.junit.Assert.assertNull
import org.junit.Test

class RayaSubtitleTest {
    @Test fun pagerNeighborCannotConsumeSubtitleResult() {
        val owner = subtitlePickerOwner("content://videos/1")
        val neighbor = subtitlePickerOwner("content://videos/2")
        val queue = RayaDocumentQueue<String>()
            .begin(owner, "viewer", RayaDocumentKind.Open, null, authorized = true)
            .complete(RayaDocumentKind.Open, "captions.srt", "viewer")
        val (pending, rejected) = queue.consume(neighbor, queue.serial, "viewer", authorized = true)
        assertNull(rejected)
        val restored = subtitlePickerOwner("content://videos/1")
        assertEquals("captions.srt", pending.consume(restored, queue.serial, "viewer", true).second?.value)
    }

    @Test fun bufferingRetainsPlayIntentButEndedAndPausedDoNot() {
        assertTrue(videoPauseAction(true, Player.STATE_BUFFERING))
        assertTrue(videoPauseAction(true, Player.STATE_READY))
        assertFalse(videoPauseAction(false, Player.STATE_BUFFERING))
        assertFalse(videoPauseAction(false, Player.STATE_READY))
        assertFalse(videoPauseAction(true, Player.STATE_ENDED))
        assertFalse(videoPauseAction(true, Player.STATE_IDLE))
    }

    @Test fun probesActualBytesWithBoundedOverflowRead() {
        assertFalse(subtitleWithinBudget(ByteArrayInputStream(byteArrayOf()), limit = 16))
        assertTrue(subtitleWithinBudget(ByteArrayInputStream(ByteArray(16)), limit = 16))
        assertFalse(subtitleWithinBudget(ByteArrayInputStream(ByteArray(17)), limit = 16))
        val large = ByteArrayInputStream(ByteArray(80))
        assertFalse(subtitleWithinBudget(large, limit = 16))
        assertEquals(63, large.available()) // Reads exactly budget + one byte.
    }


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
