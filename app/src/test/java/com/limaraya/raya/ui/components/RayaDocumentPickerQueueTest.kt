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
        host.launchTransport = { _, _ -> }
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

    @Test fun multipleOctetAndActivityTransportsShareOnePendingSlot() {
        val pending = idle.begin("batch-tone", "Home", RayaDocumentKind.VisualMultiple, null, true, maxItems = 24)
        assertEquals(24, pending.pending!!.maxItems)
        // One pending op globally: a tree pick cannot replace a multi-pick.
        assertSame(pending, pending.begin("device-album-parent", "Albums", RayaDocumentKind.Tree, null, true))
        // Wrong-transport callbacks never satisfy the pending request.
        assertSame(pending, pending.complete(RayaDocumentKind.Tree, "content://tree", "Home"))
        assertSame(pending, pending.complete(RayaDocumentKind.Octet, "content://lut", "Home"))
        val returned = pending.complete(RayaDocumentKind.VisualMultiple, "content://a", "Home")
        assertEquals("content://a", returned.result("batch-tone", "Home", true)?.value)
        assertNull(returned.result("redact", "Home", true))
        val tree = idle.begin("album-removal-tree", "Albums", RayaDocumentKind.Tree, null, true)
        assertNull(tree.complete(RayaDocumentKind.LocalImage, "content://img", "Albums").returned)
        assertNotNull(tree.complete(RayaDocumentKind.Tree, "content://tree", "Albums").returned)
    }

    @Test fun hostMultipleAndTreeResultsCarryCapFlagsAndResultCode() {
        val host = RayaDocumentPickerHostState()
        var unlocked = true
        var origin: String? = "Albums"
        host.contextChanged(origin, true, { origin }, { unlocked })
        var launchedParams: RayaDocumentLaunchParams? = null
        host.launchTransport = { _, params -> launchedParams = params }
        // Multi-pick below the platform minimum is refused before transport.
        assertFalse(host.launch("redact", RayaDocumentKind.VisualMultiple, maxItems = 1))
        assertTrue(host.launch("redact", RayaDocumentKind.VisualMultiple, maxItems = 6))
        assertEquals(6, launchedParams!!.maxItems)
        // Busy across transports while the multi-pick is in flight.
        assertFalse(host.launch("device-album-parent", RayaDocumentKind.Tree, treeFlags = 3, localOnly = true))
        host.completeMultiple(emptyList())
        val multiToken = host.pendingToken!!
        unlocked = false
        assertNull(host.consume("redact", multiToken))
        unlocked = true
        assertEquals(emptyList<Any>(), host.consume("redact", multiToken)?.uris)

        assertTrue(host.launch("device-album-parent", RayaDocumentKind.Tree,
            treeFlags = 3, localOnly = true))
        assertEquals(3, launchedParams!!.treeFlags)
        assertTrue(launchedParams!!.localOnly)
        val treeToken = host.pendingToken!!
        host.completeActivity(-1, null, 2)
        val activity = host.consume("device-album-parent", treeToken)?.activity
        assertEquals(-1, activity?.resultCode)
        assertEquals(2, activity?.flags)
        assertNull(activity?.uri)

        // Cancelled tree request: late activity callback interrupts, frees
        // transport, and never delivers to a replacement owner.
        assertTrue(host.launch("album-removal-tree", RayaDocumentKind.Tree, treeFlags = 3))
        host.cancelOwner("album-removal-tree")
        assertFalse(host.launch("collage-pattern", RayaDocumentKind.LocalImage))
        host.completeActivity(-1, null, 3)
        assertTrue(host.interrupted)
        assertNull(host.result("album-removal-tree"))
        assertTrue(host.launch("collage-pattern", RayaDocumentKind.LocalImage))
        host.completeActivity(0, null, 0)
        assertEquals(0, host.consume("collage-pattern", host.pendingToken!!)?.activity?.resultCode)
    }

    @Test fun hostOctetExportDraftBindsToToken() {
        val host = RayaDocumentPickerHostState()
        var origin: String? = "Editor"
        host.contextChanged(origin, true, { origin }, { true })
        host.launchTransport = { _, _ -> }
        assertTrue(host.launchWithDraft("editor-lut", RayaDocumentKind.Octet,
            name = "Raya-Color.cube", draftPayload = "snapshot"))
        val token = host.pendingToken!!
        host.complete(RayaDocumentKind.Octet, null)
        val returned = host.consume("editor-lut", token)
        assertNull(returned?.uri)
        assertEquals("snapshot", host.takeDraft<String>("editor-lut", token))
    }

    @Test fun consentTransportReturnsOnlyResultCodeAndSharesThePendingSlot() {
        val pending = idle.begin("vault-delete", "Vault", RayaDocumentKind.Consent, null, true)
        // One pending op globally, and no other transport's callback can
        // satisfy a consent request (or vice versa).
        assertSame(pending, pending.begin("vault-export", "Vault", RayaDocumentKind.Octet, null, true))
        assertSame(pending, pending.complete(RayaDocumentKind.Octet, "content://x", "Vault"))
        assertSame(pending, pending.complete(RayaDocumentKind.Tree, "content://x", "Vault"))
        val returned = pending.complete(RayaDocumentKind.Consent, "ok", "Vault")
        // Result waits for auth like every transport; expiry drops it.
        assertNull(returned.result("vault-delete", "Vault", false))
        assertEquals("ok", returned.result("vault-delete", "Vault", true)?.value)
        assertNull(returned.cancel(token = pending.pending!!.token)
            .result("vault-delete", "Vault", true))
        // A cancelled consent frees the slot only when its late callback
        // arrives, and that callback never reaches a replacement owner.
        val cancelled = pending.cancel(owner = "vault-delete")
        assertSame(cancelled, cancelled.begin("vault-import", "Vault", RayaDocumentKind.Open, null, true))
        val late = cancelled.complete(RayaDocumentKind.Consent, "ok", "Vault")
        assertNull(late.result("vault-delete", "Vault", true))
        assertTrue(late.interrupted)
        assertNotNull(late.begin("vault-import", "Vault", RayaDocumentKind.Open, null, true).pending)
    }

    @Test fun consentIsReachableOnlyThroughLaunchConsent() {
        val host = RayaDocumentPickerHostState()
        var origin: String? = "Vault"
        host.contextChanged(origin, true, { origin }, { true })
        host.launchTransport = { _, _ -> }
        // The generic launch cannot start a consent without a request. A
        // callback with no transport is an orphan redelivery after process
        // death: it must surface as an interruption, never drop silently.
        assertFalse(host.launch("vault-delete", RayaDocumentKind.Consent))
        assertNull(host.pendingToken)
        host.completeConsent(-1)
        assertNull(host.pendingToken)
        assertTrue(host.interrupted)
    }

    @Test fun secretDraftPayloadsAreWipedUnlessHandedOut() {
        val slot = RayaDocumentDraftSlot()
        val handedOut = "secret".toCharArray()
        slot.put("vault-export", 1L, handedOut)
        assertSame(handedOut, slot.take<CharArray>("vault-export", 1L, true))
        assertEquals("secret", String(handedOut))

        val refused = "secret".toCharArray()
        slot.put("vault-export", 2L, refused)
        assertNull(slot.take<CharArray>("vault-export", 2L, false))
        assertTrue(refused.all { it == '\u0000' })

        val expired = "secret".toCharArray()
        slot.put("vault-export", 3L, expired)
        slot.clearForToken(3L)
        assertTrue(expired.all { it == '\u0000' })

        val replaced = byteArrayOf(1, 2, 3)
        slot.put("vault-export", 4L, replaced)
        slot.put("vault-export", 5L, "next")
        assertTrue(replaced.all { it == 0.toByte() })
        slot.clearForOwner("vault-export")
    }

    @Test fun sessionDraftIsAuthOriginBoundAndWipedOnExpiryAndClear() {
        var now = 0L
        val store = RayaSessionDraftStore { now }
        var wipes = 0
        // New entries require auth + origin.
        assertFalse(store.put("redact-tools", "Home|Tools", false, 1_000, "draft",
            { wipes++ }, "expired", clearOnResultExpiry = false))
        assertFalse(store.put("redact-tools", null, true, 1_000, "draft",
            { wipes++ }, "expired", clearOnResultExpiry = false))
        assertTrue(store.put("redact-tools", "Home|Tools", true, 1_000, "draft",
            { wipes++ }, "expired", clearOnResultExpiry = false))
        assertNull(store.peek<String>("redact-tools", "Home|Tools", false))
        assertNull(store.peek<String>("redact-tools", "Home|Albums", true))
        assertEquals("draft", store.peek<String>("redact-tools", "Home|Tools", true))
        // Update while locked (receipt deposit) keeps the same entry and
        // does not wipe the live payload it replaces by identity.
        val payload = StringBuilder("receipt")
        assertTrue(store.put("redact-tools", "Home|Tools", false, 1_000, payload,
            { wipes++ }, "expired", clearOnResultExpiry = false))
        assertEquals(1, wipes) // replaced "draft" payload wiped once
        now = 1_001
        assertNull(store.peek<StringBuilder>("redact-tools", "Home|Tools", true))
        assertEquals(listOf("expired"), store.sweepExpired())
        assertEquals(2, wipes)
        assertFalse(store.has("redact-tools"))
        // Explicit clear wipes too.
        assertTrue(store.put("batch-rename", "Home|Tools", true, 1_000, "x",
            { wipes++ }, null, clearOnResultExpiry = true))
        store.clear("batch-rename")
        assertEquals(3, wipes)
    }

    @Test fun reopenRegistryWaitsForAuthAndDiesOnResultExpiry() {
        var now = 0L
        val host = RayaDocumentPickerHostState { now }
        var unlocked = true
        var origin: String? = "Home|Tools"
        host.contextChanged(origin, true, { origin }, { unlocked })
        host.launchTransport = { _, _ -> }
        assertTrue(host.putSessionDraft("batch-rename", "session"))
        host.markReopen("batch-rename")
        assertTrue(host.reopenWaiting("batch-rename"))
        // Locked: neither reopen nor draft restore is visible.
        unlocked = false
        host.contextChanged(origin, false, { origin }, { unlocked })
        assertFalse(host.reopenWaiting("batch-rename"))
        assertNull(host.peekSessionDraft<String>("batch-rename"))
        // Unlock at the same origin: dialog reopens with its session.
        unlocked = true
        host.contextChanged(origin, true, { origin }, { unlocked })
        assertTrue(host.reopenWaiting("batch-rename"))
        assertEquals("session", host.peekSessionDraft<String>("batch-rename"))
        // A waiting consent result expiring clears reopen + session so a
        // stale dialog never resurrects; the receipt notice remains.
        assertTrue(host.launch("batch-rename", RayaDocumentKind.Open,
            mimeTypes = arrayOf("*/*")))
        host.complete(RayaDocumentKind.Open, null)
        host.expire(host.pendingToken!!)
        assertFalse(host.reopenWaiting("batch-rename"))
        assertFalse(host.hasSessionDraft("batch-rename"))
        assertTrue(host.interrupted)
    }

    @Test fun redactDraftSurvivesPickerResultExpiry() {
        val host = RayaDocumentPickerHostState()
        var origin: String? = "Home|Tools"
        host.contextChanged(origin, true, { origin }, { true })
        host.launchTransport = { _, _ -> }
        assertTrue(host.putSessionDraft("redact-tools", "draft",
            clearOnResultExpiry = false))
        host.markReopen("redact-tools")
        assertTrue(host.launch("redact", RayaDocumentKind.VisualMultiple, maxItems = 6))
        host.completeMultiple(emptyList())
        host.expire(host.pendingToken!!)
        // Picker result expired (explicit interruption), edits remain.
        assertTrue(host.interrupted)
        assertTrue(host.reopenWaiting("redact-tools"))
        assertEquals("draft", host.peekSessionDraft<String>("redact-tools"))
        host.clearSession("redact-tools")
        assertFalse(host.reopenWaiting("redact-tools"))
        assertFalse(host.hasSessionDraft("redact-tools"))
    }
}
