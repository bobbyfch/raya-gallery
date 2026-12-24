package com.limaraya.raya.ui.components

import org.junit.Assert.*
import org.junit.Test

class RayaDocumentPickerQueueTest {
    private val idle = RayaDocumentQueue<String>()

    @Test fun resultCanArriveLockedButCannotBeConsumedUntilAuthenticated() {
        val pending = idle.begin("settings", "Settings", RayaDocumentKind.Open, null, true)
        val result = pending.complete(RayaDocumentKind.Open, "content://example", "Settings")
        val token = pending.pending!!.token
        assertNull(result.result("settings", "Settings", false))
        assertNull(result.consume("settings", token, "Settings", false).second)
        assertNull(result.consume("other", token, "Settings", true).second)
        val (consumed, value) = result.consume("settings", token, "Settings", true)
        assertEquals("content://example", value?.value)
        assertNull(consumed.pending)
        assertNull(consumed.consume("settings", token, "Settings", true).second)
    }

    @Test fun cancelledRequestCannotBeReplacedUntilItsLateCallbackArrives() {
        val pending = idle.begin("collections", "You", RayaDocumentKind.Zip, null, true)
        val cancelled = pending.cancel(owner = "collections")
        assertTrue(cancelled.interrupted)
        assertNull(cancelled.pending)
        assertSame(cancelled, cancelled.begin("settings", "Settings", RayaDocumentKind.Open, null, true))
        val oldReturned = cancelled.complete(RayaDocumentKind.Zip, "content://old", "Settings")
        assertNull(oldReturned.result("collections", "You", true))
        val replacement = oldReturned.begin("settings", "Settings", RayaDocumentKind.Open, null, true)
        assertNotEquals(pending.pending!!.token, replacement.pending!!.token)
        assertNull(replacement.complete(RayaDocumentKind.Zip, "content://late", "Settings").returned)
    }

    @Test fun changedOriginAndExpiryInvalidateWithoutReadingResult() {
        val pending = idle.begin("settings", "Settings:1", RayaDocumentKind.Json, "hash", true)
        assertSame(idle, idle.begin("settings", "Settings:1", RayaDocumentKind.Json, "hash", false))
        assertNull(pending.withOrigin("Settings:2").pending)
        val returned = pending.complete(RayaDocumentKind.Json, "content://output", "Settings:1")
        val expired = returned.cancel(token = pending.pending!!.token)
        assertNull(expired.result("settings", "Settings:1", true))
        assertTrue(expired.interrupted)
    }
    @Test fun authorizationProbeRejectsBeforeNextComposition() {
        val host = RayaDocumentPickerHostState()
        var unlocked = true
        var origin = "Settings"
        host.contextChanged(origin, true, { origin }, { unlocked })
        val request = RayaDocumentRequest(1, "settings", "Settings", RayaDocumentKind.Open)
        assertTrue(host.canProcess(request))
        unlocked = false
        assertFalse(host.canProcess(request))
        unlocked = true
        origin = "Albums"
        assertFalse(host.canProcess(request))
    }

    @Test fun visualAndAudioKindsAreBoundToTheirOwner() {
        val pending = idle.begin("compress-photo", "Home", RayaDocumentKind.VisualImage, null, true)
        // A late document callback must not satisfy a visual request.
        assertSame(pending, pending.complete(RayaDocumentKind.Open, "content://doc", "Home"))
        val returned = pending.complete(RayaDocumentKind.VisualImage, "content://img", "Home")
        assertEquals("content://img", returned.result("compress-photo", "Home", true)?.value)
        assertNull(returned.result("compress-video", "Home", true))
        val audio = idle.begin("voice-story", "Viewer", RayaDocumentKind.AudioContent, null, true)
        assertNull(audio.complete(RayaDocumentKind.VisualVideo, "content://v", "Viewer").returned)
    }
}
