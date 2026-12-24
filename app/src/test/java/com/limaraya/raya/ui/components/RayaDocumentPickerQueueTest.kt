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

    @Test fun draftSlotHandsOutOnlyExactAuthorizedMatchAndAlwaysClears() {
        val slot = RayaDocumentDraftSlot()
        slot.put("collection-backup", 7L, "payload")
        assertNull(slot.take<String>("other", 7L, true))
        // The mismatched take cleared the slot instead of orphaning it.
        assertNull(slot.take<String>("collection-backup", 7L, true))
        slot.put("collection-backup", 8L, "payload")
        assertNull(slot.take<String>("collection-backup", 7L, true))
        slot.put("collection-backup", 9L, "payload")
        assertNull(slot.take<String>("collection-backup", 9L, false))
        assertNull(slot.take<String>("collection-backup", 9L, true))
        slot.put("collection-package:1", 10L, "payload")
        assertEquals("payload", slot.take<String>("collection-package:1", 10L, true))
        assertNull(slot.take<String>("collection-package:1", 10L, true))
    }

    @Test fun draftSlotClearsByOwnerAndTokenOnly() {
        val slot = RayaDocumentDraftSlot()
        slot.put("collection-backup", 7L, "payload")
        slot.clearForOwner("other")
        slot.clearForToken(8L)
        assertEquals("payload", slot.take<String>("collection-backup", 7L, true))
        slot.put("collection-backup", 9L, "payload")
        slot.clearForToken(9L)
        assertNull(slot.take<String>("collection-backup", 9L, true))
        slot.put("collection-backup", 11L, "payload")
        slot.clearForOwner("collection-backup")
        assertNull(slot.take<String>("collection-backup", 11L, true))
    }

    @Test fun hostDraftSurvivesLockAndDiesOnCancelExpireAndOriginChange() {
        val host = RayaDocumentPickerHostState()
        var unlocked = true
        var origin: String? = "You"
        host.contextChanged(origin, true, { origin }, { unlocked })
        host.launchTransport = { _, _, _ -> }
        assertTrue(host.launchWithDraft("collection-backup", RayaDocumentKind.Json,
            name = "Raya-collections.json", draftPayload = "bytes"))
        val token = host.pendingToken!!
        assertTrue(host.hasPendingOrReturned("collection-backup"))
        assertFalse(host.hasPendingOrReturned("other"))
        // Immediate lock: payload must not be handed out while locked, and a
        // refused second launch must not disturb the stored draft.
        unlocked = false
        assertFalse(host.launchWithDraft("other", RayaDocumentKind.Zip,
            name = "x.zip", draftPayload = "other"))
        unlocked = true
        assertEquals("bytes", host.takeDraft<String>("collection-backup", token))
        assertNull(host.takeDraft<String>("collection-backup", token))
        host.complete(RayaDocumentKind.Json, null)
        assertNotNull(host.consume("collection-backup", token))

        assertTrue(host.launchWithDraft("collection-package:1", RayaDocumentKind.Zip,
            name = "Raya-keepsake.zip", draftPayload = "snapshot"))
        val packageToken = host.pendingToken!!
        host.cancelOwner("collection-package:1")
        assertNull(host.takeDraft<String>("collection-package:1", packageToken))
        assertFalse(host.hasPendingOrReturned("collection-package:1"))

        // Transport still occupied by the cancelled request until its late
        // callback arrives; only then can a replacement launch.
        host.complete(RayaDocumentKind.Zip, null)
        assertTrue(host.launchWithDraft("collection-backup", RayaDocumentKind.Json,
            name = "Raya-collections.json", draftPayload = "bytes"))
        val expiring = host.pendingToken!!
        host.expire(expiring)
        assertNull(host.takeDraft<String>("collection-backup", expiring))

        host.complete(RayaDocumentKind.Json, null)
        assertTrue(host.launchWithDraft("collection-backup", RayaDocumentKind.Json,
            name = "Raya-collections.json", draftPayload = "bytes"))
        val moved = host.pendingToken!!
        origin = "Albums"
        host.contextChanged(origin, true, { origin }, { unlocked })
        assertNull(host.takeDraft<String>("collection-backup", moved))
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
