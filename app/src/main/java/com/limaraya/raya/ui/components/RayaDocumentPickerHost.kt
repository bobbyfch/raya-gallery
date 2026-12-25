package com.limaraya.raya.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import com.limaraya.raya.data.t
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal enum class RayaDocumentKind {
    Open, Json, Zip, Octet, VisualImage, VisualVideo, VisualMultiple, AudioContent, LocalImage, Tree, Consent,
}

internal data class RayaDocumentRequest(
    val token: Long,
    val owner: String,
    val origin: String,
    val kind: RayaDocumentKind,
    val fingerprint: String? = null,
    val maxItems: Int = 0,
)
internal data class RayaDocumentReturned<T>(val request: RayaDocumentRequest, val value: T?)

/** Result payloads by transport. Held above the lock gate only until the
 * owner consumes under auth or the returned expiry interrupts explicitly. */
internal sealed interface RayaDocumentValue {
    data class Single(val uri: Uri?) : RayaDocumentValue
    data class Multiple(val uris: List<Uri>) : RayaDocumentValue
    data class Activity(val resultCode: Int, val uri: Uri?, val flags: Int) : RayaDocumentValue
}

internal val RayaDocumentReturned<RayaDocumentValue>.uri: Uri?
    get() = (value as? RayaDocumentValue.Single)?.uri
internal val RayaDocumentReturned<RayaDocumentValue>.uris: List<Uri>
    get() = (value as? RayaDocumentValue.Multiple)?.uris.orEmpty()
internal val RayaDocumentReturned<RayaDocumentValue>.activity: RayaDocumentValue.Activity?
    get() = value as? RayaDocumentValue.Activity

/** Launch-only parameters; never retained in the queue/request. The broker
 * builds every intent itself, so consumers cannot inject arbitrary intents
 * above the lock gate. */
internal data class RayaDocumentLaunchParams(
    val name: String? = null,
    val mimeTypes: Array<String>? = null,
    val maxItems: Int = 0,
    val initialUri: Uri? = null,
    val treeFlags: Int = 0,
    val localOnly: Boolean = false,
    // Consent only: handed to the launcher synchronously at launch and
    // never retained in the queue, a draft, or any persistent state. The
    // result that comes back is just the resultCode.
    val intentSenderRequest: IntentSenderRequest? = null,
)

/** No auth state, URI grant, media or document bytes in the request itself.
 * Transport remains occupied until its own callback, even after cancellation;
 * a late response must never be mistaken for a replacement request. */
internal data class RayaDocumentQueue<T>(
    val serial: Long = 0L,
    val transport: RayaDocumentRequest? = null,
    val pending: RayaDocumentRequest? = null,
    val returned: RayaDocumentReturned<T>? = null,
    val interrupted: Boolean = false,
) {
    fun begin(owner: String, origin: String?, kind: RayaDocumentKind, fingerprint: String?, authorized: Boolean, maxItems: Int = 0): RayaDocumentQueue<T> {
        if (!authorized || origin == null || transport != null || pending != null) return this
        val request = RayaDocumentRequest(serial + 1, owner, origin, kind, fingerprint, maxItems)
        return copy(serial = request.token, transport = request, pending = request)
    }

    fun complete(kind: RayaDocumentKind, value: T?, origin: String?): RayaDocumentQueue<T> {
        val request = transport ?: return this
        if (request.kind != kind) return this
        val idle = copy(transport = null)
        return if (pending == request && request.origin == origin)
            idle.copy(returned = RayaDocumentReturned(request, value))
        else idle.copy(pending = null, returned = null, interrupted = idle.interrupted || pending != null)
    }

    fun cancel(owner: String? = null, token: Long? = null, report: Boolean = true): RayaDocumentQueue<T> {
        val request = pending ?: return this
        if (owner != null && owner != request.owner || token != null && token != request.token) return this
        return copy(pending = null, returned = null, interrupted = interrupted || report)
    }

    fun withOrigin(origin: String?): RayaDocumentQueue<T> =
        if (pending != null && pending.origin != origin) cancel() else this

    fun result(owner: String, origin: String?, authorized: Boolean): RayaDocumentReturned<T>? =
        returned?.takeIf { authorized && it.request.owner == owner && it.request.origin == origin && it.request == pending }

    fun consume(owner: String, token: Long, origin: String?, authorized: Boolean): Pair<RayaDocumentQueue<T>, RayaDocumentReturned<T>?> {
        val result = result(owner, origin, authorized)?.takeIf { it.request.token == token } ?: return this to null
        return copy(pending = null, returned = null) to result
    }
}

/**
 * Single opaque in-memory draft bound to one picker request (owner + token),
 * held above the lock gate so an immediate lock disposing the requesting
 * dialog cannot lose the payload the returned URI must be filled with.
 * The payload is never composed, previewed or logged. Taking always clears
 * the slot; the payload is handed out only on an exact owner + token match
 * while authorized, so a stale or locked take fails closed instead of
 * leaving private bytes orphaned in memory.
 */
internal class RayaDocumentDraftSlot {
    private var owner: String? = null
    private var token: Long = 0L
    private var payload: Any? = null

    fun put(owner: String, token: Long, payload: Any) {
        wipe(this.payload)
        this.owner = owner
        this.token = token
        this.payload = payload
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> take(owner: String, token: Long, authorized: Boolean): T? {
        val value = payload
        val matches = authorized && this.owner == owner && this.token == token
        this.owner = null; this.token = 0L; this.payload = null
        // A handed-out payload is the consumer's to wipe after use; a
        // refused take must not leave secret bytes orphaned in memory.
        if (!matches) wipe(value)
        return if (matches) value as T? else null
    }

    fun clearForOwner(owner: String) { if (this.owner == owner) clear() }
    fun clearForToken(token: Long) { if (payload != null && this.token == token) clear() }
    fun clear() { wipe(payload); owner = null; token = 0L; payload = null }

    private fun wipe(value: Any?) {
        when (value) {
            is CharArray -> value.fill('\u0000')
            is ByteArray -> value.fill(0)
        }
    }
}

/**
 * Opaque in-memory session drafts above the lock gate (wave 5): a dialog
 * disposed by an immediate lock keeps its draft/receipt here, bound to
 * owner + origin, handed back only below auth, wiped on explicit dismiss
 * or expiry. Payloads are never composed, previewed, logged or written to
 * disk by the broker; [wipe] lets the owner delete private temp files.
 * An existing entry may be updated while locked (a coroutine cancelled by
 * the lock depositing its receipt), but a new entry requires auth.
 */
internal class RayaSessionDraftStore(private val nowMs: () -> Long) {
    internal class Entry(
        val origin: String?,
        var expiresAtMs: Long,
        var payload: Any,
        var wipe: () -> Unit,
        var expiryNotice: String?,
        val clearOnResultExpiry: Boolean,
    )
    private val entries = mutableMapOf<String, Entry>()

    fun put(owner: String, origin: String?, authorized: Boolean, ttlMs: Long,
            payload: Any, wipe: () -> Unit, expiryNotice: String?,
            clearOnResultExpiry: Boolean): Boolean {
        val existing = entries[owner]
        if (existing == null && (!authorized || origin == null)) return false
        if (existing != null && existing.origin != origin) {
            if (!authorized || origin == null) return false
            existing.wipe()
            entries.remove(owner)
        } else if (existing != null && existing.payload !== payload) {
            existing.wipe()
        }
        entries[owner] = Entry(origin, nowMs() + ttlMs, payload, wipe, expiryNotice, clearOnResultExpiry)
        return true
    }
    @Suppress("UNCHECKED_CAST")
    fun <T> peek(owner: String, origin: String?, authorized: Boolean): T? {
        if (!authorized) return null
        val entry = entries[owner] ?: return null
        if (entry.origin != origin || nowMs() >= entry.expiresAtMs) return null
        return entry.payload as T?
    }
    fun has(owner: String): Boolean = entries.containsKey(owner)
    fun survivesResultExpiry(owner: String): Boolean =
        entries[owner]?.clearOnResultExpiry == false
    fun clear(owner: String) { entries.remove(owner)?.wipe() }
    fun clearIfResultExpiry(owner: String) {
        // Session owners may carry a parent suffix (batch-file-date-albums)
        // while the broker request owner is the bare consent owner.
        entries.keys.filter { it == owner || it.startsWith("$owner-") }
            .filter { entries[it]?.clearOnResultExpiry == true }
            .forEach { clear(it) }
    }
    /** Wipe expired entries; returns their expiry notices. */
    fun sweepExpired(): List<String> {
        val now = nowMs()
        val expired = entries.filterValues { now >= it.expiresAtMs }
        expired.keys.forEach { entries.remove(it) }
        expired.values.forEach { it.wipe() }
        return expired.values.mapNotNull { it.expiryNotice }
    }
}

/** Activity-composition lifetime only, mounted above AppLockScreen. No
 * rememberSaveable, URI persistence, provider read/write, preview or callback
 * invoking application work here. Consumers must be mounted below auth. */
internal class RayaDocumentPickerHostState(
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private var queue by mutableStateOf(RayaDocumentQueue<RayaDocumentValue>())
    private var authorized by mutableStateOf(false)
    // Dynamic checks read the actual root lock/navigation state on Main,
    // rather than relying only on the next successful recomposition.
    private var authorizationProbe: () -> Boolean = { false }
    private var originProbe: () -> String? = { null }
    internal var launchTransport: ((RayaDocumentRequest, RayaDocumentLaunchParams) -> Unit)? = null
    private val draft = RayaDocumentDraftSlot()
    // Partial-operation receipt bound to the pending consent token (counts
    // only, never names/URIs). If the result is interrupted or expires
    // before its consumer can run below auth, the interruption notice
    // reports these counts instead of a generic failure.
    private var receiptToken: Long = 0L
    private var receiptText: String? = null
    private var interruptedReceipt by mutableStateOf<String?>(null)
    // Receipt deposited by a consumer whose coroutine was cancelled by a
    // lock/dispose mid-operation; shown once below auth, then cleared.
    private var depositedReceipt by mutableStateOf<String?>(null)
    // Opaque held operation state (e.g. a chunked deletion awaiting the
    // user's explicit continue tap), bound to owner + origin so a lock
    // disposing the consumer does not lose it, and a different origin
    // never resurrects it. Never composed above the gate.
    private val held = mutableMapOf<String, Pair<String?, Any>>()
    private val sessionDrafts = RayaSessionDraftStore(nowMs)
    // Reopen registry: owner -> (origin, expiry). Marked while a dialog's
    // result/receipt/draft is waiting, cleared on explicit dismiss, so the
    // parent screen reopens the dialog below auth after an unlock instead
    // of the result expiring silently behind a toast.
    private var reopen by mutableStateOf<Map<String, Pair<String?, Long>>>(emptyMap())

    val pendingToken: Long? get() = queue.pending?.token
    /** Owner whose system UI is on screen right now, if any. Consumers use
     * this to know when an expected system dialog has actually finished,
     * including after a lock disposed and recomposed them. */
    val transportOwner: String? get() = queue.transport?.owner
    val hasReturned: Boolean get() = queue.returned != null
    val interrupted: Boolean get() = queue.interrupted
    val noticeReceipt: String? get() = depositedReceipt ?: interruptedReceipt
    val busy: Boolean get() = queue.transport != null || queue.pending != null

    fun contextChanged(origin: String?, authorized: Boolean, originProbe: () -> String?, authorizationProbe: () -> Boolean) {
        this.authorized = authorized
        this.originProbe = originProbe
        this.authorizationProbe = authorizationProbe
        sweepExpiredSessions()
        val pendingToken = queue.pending?.token
        queue = queue.withOrigin(origin)
        // Origin change interrupted the request; its draft must not outlive it.
        if (pendingToken != null && queue.pending == null) {
            draft.clearForToken(pendingToken)
            captureReceipt(pendingToken)
        }
    }
    private fun currentOrigin(): String? = originProbe()
    private fun isAuthorized(): Boolean = authorized && authorizationProbe()
    fun canProcess(request: RayaDocumentRequest): Boolean = isAuthorized() && request.origin == currentOrigin()
    fun launch(owner: String, kind: RayaDocumentKind, name: String? = null,
        mimeTypes: Array<String>? = null, fingerprint: String? = null, maxItems: Int = 0,
        initialUri: Uri? = null, treeFlags: Int = 0, localOnly: Boolean = false): Boolean =
        launchInternal(owner, kind, RayaDocumentLaunchParams(name, mimeTypes, maxItems, initialUri, treeFlags, localOnly),
            fingerprint, draftPayload = null)

    /**
     * Launch with an opaque payload the consumer needs when the result
     * returns (e.g. export bytes). The payload is bound to the new request's
     * owner + token in the draft slot before the picker opens, so it survives
     * the requesting dialog being disposed by an immediate lock; it is
     * cleared if the launch itself fails. A refused launch (busy, locked,
     * no origin) leaves any existing draft untouched.
     */
    fun launchWithDraft(owner: String, kind: RayaDocumentKind, name: String? = null,
        mimeTypes: Array<String>? = null, fingerprint: String? = null, maxItems: Int = 0,
        initialUri: Uri? = null, treeFlags: Int = 0, localOnly: Boolean = false,
        draftPayload: Any): Boolean =
        launchInternal(owner, kind, RayaDocumentLaunchParams(name, mimeTypes, maxItems, initialUri, treeFlags, localOnly),
            fingerprint, draftPayload)

    /**
     * Launch a system consent dialog (e.g. MediaStore delete) above the
     * lock gate. The [IntentSenderRequest] is launch-only: it is passed to
     * the launcher synchronously and never stored in the queue, the draft
     * slot, or disk, so process death mid-consent cannot replay it. Only
     * the resultCode returns, as [RayaDocumentValue.Activity]. An optional
     * opaque [draftPayload] binds to owner + token like [launchWithDraft].
     */
    fun launchConsent(owner: String, request: IntentSenderRequest,
        fingerprint: String? = null, draftPayload: Any? = null,
        receipt: String? = null): Boolean =
        launchInternal(owner, RayaDocumentKind.Consent,
            RayaDocumentLaunchParams(intentSenderRequest = request), fingerprint, draftPayload, receipt)

    private fun launchInternal(owner: String, kind: RayaDocumentKind, params: RayaDocumentLaunchParams,
        fingerprint: String?, draftPayload: Any?, receipt: String? = null): Boolean {
        if (kind == RayaDocumentKind.VisualMultiple && params.maxItems < 2) return false
        // Consent is reachable only through launchConsent with a real
        // request, and no other transport may smuggle one in.
        if ((kind == RayaDocumentKind.Consent) != (params.intentSenderRequest != null)) return false
        val next = queue.begin(owner, currentOrigin(), kind, fingerprint, isAuthorized(), params.maxItems)
        val request = next.pending ?: return false
        if (next === queue) return false
        val launch = launchTransport ?: return false
        queue = next
        if (draftPayload != null) draft.put(owner, request.token, draftPayload)
        receiptToken = request.token
        receiptText = receipt
        return try { launch(request, params); true }
        catch (_: Exception) {
            draft.clearForToken(request.token)
            if (receiptToken == request.token) { receiptToken = 0L; receiptText = null }
            queue = queue.cancel(token = request.token, report = false).copy(transport = null)
            false
        }
    }

    /**
     * Take the draft bound to a consumed result. Call only below the
     * authentication return; the payload is handed out only while authorized
     * with an exact owner + token match, and the slot is cleared either way.
     */
    fun <T> takeDraft(owner: String, token: Long): T? = draft.take(owner, token, isAuthorized())

    fun hasPendingOrReturned(owner: String): Boolean = queue.pending?.owner == owner
    fun completeVisual(uri: Uri?) {
        val kind = queue.transport?.kind ?: return markOrphan()
        if (kind == RayaDocumentKind.VisualImage || kind == RayaDocumentKind.VisualVideo)
            complete(kind, uri)
    }
    fun complete(kind: RayaDocumentKind, uri: Uri?) =
        completeValue(kind, RayaDocumentValue.Single(uri?.takeIf { it.scheme == "content" }))

    fun completeMultiple(uris: List<Uri>) {
        val request = queue.transport ?: return markOrphan()
        if (request.kind != RayaDocumentKind.VisualMultiple) return
        val capped = uris.filter { it.scheme == "content" }
            .let { if (request.maxItems > 0) it.take(request.maxItems) else it }
        completeValue(request.kind, RayaDocumentValue.Multiple(capped))
    }

    /** StartActivity transports (LocalImage/Tree): the pending transport kind
     * decides, and resultCode/flags reach the consumer for its own grant
     * checks. Non-content URIs never cross. */
    fun completeActivity(resultCode: Int, uri: Uri?, flags: Int) {
        val kind = queue.transport?.kind ?: return markOrphan()
        if (kind != RayaDocumentKind.LocalImage && kind != RayaDocumentKind.Tree) return
        completeValue(kind, RayaDocumentValue.Activity(
            resultCode, uri?.takeIf { it.scheme == "content" }, flags))
    }

    /** Consent transports report only the resultCode; there is no URI or
     * grant for a consumer to read, and the request is already gone. */
    fun completeConsent(resultCode: Int) {
        val kind = queue.transport?.kind ?: return markOrphan()
        if (kind != RayaDocumentKind.Consent) return
        completeValue(kind, RayaDocumentValue.Activity(resultCode, null, 0))
    }

    /** Orphan callback: the process died while the system UI was open
     * and Android redelivered the result to a fresh broker with no
     * pending request. Never drop it silently; the interruption notice
     * below auth says it did not finish. */
    private fun markOrphan() { queue = queue.copy(interrupted = true) }

    private fun completeValue(kind: RayaDocumentKind, value: RayaDocumentValue) {
        if (queue.transport == null) return markOrphan()
        val pendingToken = queue.pending?.token
        queue = queue.complete(kind, value, currentOrigin())
        // A completion that interrupts instead of returning (origin moved,
        // request cancelled meanwhile) must not leave its draft behind.
        if (pendingToken != null && queue.pending == null) {
            draft.clearForToken(pendingToken)
            captureReceipt(pendingToken)
        }
    }
    private fun captureReceipt(token: Long) {
        if (receiptToken == token) {
            receiptText?.let { interruptedReceipt = it }
            receiptToken = 0L
            receiptText = null
        }
    }
    /** Deposit an explicit partial receipt from a consumer cancelled by a
     * lock/dispose. Shown once below auth by the interruption notice. */
    fun depositReceipt(text: String) {
        depositedReceipt = listOfNotNull(depositedReceipt, text).joinToString("\n")
    }
    fun putHeld(owner: String, payload: Any) { held[owner] = currentOrigin() to payload }
    @Suppress("UNCHECKED_CAST")
    fun <T> peekHeld(owner: String): T? {
        if (!isAuthorized()) return null
        val entry = held[owner] ?: return null
        return if (entry.first == currentOrigin()) entry.second as T? else null
    }
    fun clearHeld(owner: String) { held.remove(owner) }
    fun result(owner: String): RayaDocumentReturned<RayaDocumentValue>? = queue.result(owner, currentOrigin(), isAuthorized())
    fun consume(owner: String, token: Long): RayaDocumentReturned<RayaDocumentValue>? {
        val (next, value) = queue.consume(owner, token, currentOrigin(), isAuthorized())
        queue = next
        if (value != null && receiptToken == token) { receiptToken = 0L; receiptText = null }
        return value
    }
    /** Store/update an opaque session draft above the gate. New entries
     * require auth + origin; updates to an existing entry are allowed
     * while locked so a cancelled operation can deposit its receipt. */
    fun putSessionDraft(owner: String, payload: Any, ttlMs: Long = 1_800_000L,
                        wipe: () -> Unit = {}, expiryNotice: String? = null,
                        clearOnResultExpiry: Boolean = true): Boolean =
        sessionDrafts.put(owner, currentOrigin(), isAuthorized(), ttlMs, payload, wipe,
            expiryNotice, clearOnResultExpiry)
    fun <T> peekSessionDraft(owner: String): T? =
        sessionDrafts.peek(owner, currentOrigin(), isAuthorized())
    fun hasSessionDraft(owner: String): Boolean = sessionDrafts.has(owner)
    fun clearSessionDraft(owner: String) { sessionDrafts.clear(owner) }
    fun markReopen(owner: String, ttlMs: Long = 1_800_000L) {
        if (!isAuthorized() || currentOrigin() == null) return
        reopen = reopen + (owner to (currentOrigin() to nowMs() + ttlMs))
    }
    fun reopenWaiting(owner: String): Boolean {
        if (!isAuthorized()) return false
        val entry = reopen[owner] ?: return false
        return entry.first == currentOrigin() && nowMs() < entry.second
    }
    fun clearReopen(owner: String) { if (owner in reopen) reopen = reopen - owner }
    /** First waiting reopen owner with [prefix] (e.g. collection-package:),
     * for parents that do not know the exact owner suffix. */
    fun reopenWaitingOwner(prefix: String): String? =
        reopen.keys.firstOrNull { it.startsWith(prefix) && reopenWaiting(it) }
    /** Explicit dismiss of a waiting dialog: registry + draft die together. */
    fun clearSession(owner: String) { clearReopen(owner); sessionDrafts.clear(owner) }
    /** Wipe expired drafts/reopen entries; expiry is an explicit notice,
     * never a silent loss. Called on a timer above the gate and whenever
     * auth/origin context changes. */
    fun sweepExpiredSessions() {
        sessionDrafts.sweepExpired().forEach { depositReceipt(it) }
        val now = nowMs()
        val live = reopen.filterValues { now < it.second }
        if (live.size != reopen.size) reopen = live
    }
    fun cancelOwner(owner: String) {
        val pendingToken = queue.pending?.takeIf { it.owner == owner }?.token
        queue = queue.cancel(owner = owner)
        draft.clearForOwner(owner)
        clearSession(owner)
        if (pendingToken != null && queue.pending == null) captureReceipt(pendingToken)
    }
    fun expire(token: Long) {
        val owner = queue.pending?.takeIf { it.token == token }?.owner
        queue = queue.cancel(token = token)
        draft.clearForToken(token)
        if (owner != null && queue.pending == null) {
            // The waiting result is gone: do not reopen a stale dialog.
            // Drafts that outlive a picker result (Redact edits) opt out.
            reopen.keys.filter { it == owner || it.startsWith("$owner-") }
                .filter { !sessionDrafts.survivesResultExpiry(it) }
                .forEach { clearReopen(it) }
            sessionDrafts.clearIfResultExpiry(owner)
        }
        if (queue.pending == null) captureReceipt(token)
    }
    fun acknowledgeInterruption() {
        queue = queue.copy(interrupted = false)
        interruptedReceipt = null
        depositedReceipt = null
    }
}

internal val LocalRayaDocumentPicker = staticCompositionLocalOf<RayaDocumentPickerHostState?> { null }

/** PickMultipleVisualMedia with the limit chosen per request: the platform
 * contract bakes maxItems into registration, so delegate intent creation and
 * result parsing to a per-launch instance to keep each consumer's exact cap
 * (and the photo-picker fallback intent) without registering per consumer. */
internal class RayaPickMultipleVisualMedia : ActivityResultContract<Int, List<Uri>>() {
    override fun createIntent(context: Context, input: Int): Intent =
        ActivityResultContracts.PickMultipleVisualMedia(input).createIntent(
            context,
            // Ordered selection: picker yang mendukung (Android 14+
            // lewat SDK extension, bawaan Android 16+) menampilkan
            // nomor urut dan mengembalikan urutan pilihan pengguna,
            // penting untuk kolase/batch; picker lama mengabaikannya.
            PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly)
                .setOrderedSelection(true)
                .build(),
        )
    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        // Same shape as the platform contract: clipData wins, single data
        // otherwise, cancelled/empty yields no items. The broker caps to the
        // request's maxItems, so parsing must not cap here.
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clip = intent.clipData
        if (clip != null) return List(clip.itemCount) { clip.getItemAt(it).uri }.filterNotNull()
        return listOfNotNull(intent.data)
    }
}

@Composable
internal fun rememberRayaDocumentPickerHost(
    origin: () -> String?, authorized: () -> Boolean,
): RayaDocumentPickerHostState {
    // Read snapshot values during composition for reactivity, but retain probes
    // for lifecycle events occurring before Compose reaches the lock return.
    val currentOrigin = origin()
    val currentlyAuthorized = authorized()
    val host = remember { RayaDocumentPickerHostState() }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        host.complete(RayaDocumentKind.Open, it)
    }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        host.complete(RayaDocumentKind.Json, it)
    }
    val zip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) {
        host.complete(RayaDocumentKind.Zip, it)
    }
    // Visual/audio pickers live above the lock gate too: immediate auto-lock
    // disposes the requesting screen, but the result must survive until the
    // user re-authenticates and the owner recomposes (RC2 P1).
    val visual = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        host.completeVisual(it)
    }
    val audio = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        host.complete(RayaDocumentKind.AudioContent, it)
    }
    val octet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        host.complete(RayaDocumentKind.Octet, it)
    }
    val visualMultiple = rememberLauncherForActivityResult(RayaPickMultipleVisualMedia()) {
        host.completeMultiple(it)
    }
    val activity = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        host.completeActivity(it.resultCode, it.data?.data, it.data?.flags ?: 0)
    }
    val consent = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()) {
        host.completeConsent(it.resultCode)
    }
    SideEffect {
        host.contextChanged(currentOrigin, currentlyAuthorized, origin, authorized)
        host.launchTransport = { request, params ->
            when (request.kind) {
                RayaDocumentKind.Open -> open.launch(checkNotNull(params.mimeTypes))
                RayaDocumentKind.Json -> json.launch(checkNotNull(params.name))
                RayaDocumentKind.Zip -> zip.launch(checkNotNull(params.name))
                RayaDocumentKind.Octet -> octet.launch(checkNotNull(params.name))
                RayaDocumentKind.VisualImage -> visual.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                RayaDocumentKind.VisualVideo -> visual.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                RayaDocumentKind.VisualMultiple -> visualMultiple.launch(params.maxItems)
                RayaDocumentKind.AudioContent -> audio.launch(checkNotNull(params.mimeTypes).first())
                // Local-only document pick: same intent the collage pattern
                // import built below the gate, now broker-built above it.
                RayaDocumentKind.LocalImage -> activity.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                    putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
                RayaDocumentKind.Tree -> activity.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    if (params.localOnly) putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    params.initialUri?.let { putExtra(DocumentsContract.EXTRA_INITIAL_URI, it) }
                    addFlags(params.treeFlags)
                })
                RayaDocumentKind.Consent -> consent.launch(checkNotNull(params.intentSenderRequest))
            }
        }
    }
    val token = host.pendingToken
    val returned = host.hasReturned
    LaunchedEffect(token, returned) {
        if (token != null) {
            // Returned results wait up to 5 minutes for re-authentication and
            // the owner recomposing; browsing the picker itself gets longer.
            delay(if (returned) 300_000L else 900_000L)
            host.expire(token)
        }
    }
    // Session drafts/reopen entries expire above the gate too, so private
    // temp files are wiped even if the user never unlocks again.
    LaunchedEffect(host) {
        while (true) {
            delay(15_000L)
            host.sweepExpiredSessions()
        }
    }
    return host
}

/**
 * Owner-side result delivery for simple picker consumers. Call only below the
 * authentication return; the callback runs after the resumed frame settles,
 * and only while origin + authorization still match the request.
 */
@Composable
internal fun RayaPickerResultEffect(
    owner: String,
    onResult: (RayaDocumentReturned<RayaDocumentValue>) -> Unit,
) {
    val host = LocalRayaDocumentPicker.current ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(onResult)
    val returned = host.result(owner)
    LaunchedEffect(returned?.request?.token) {
        val token = returned?.request?.token ?: return@LaunchedEffect
        val result = consumeRayaDocument(host, owner, token, lifecycle) ?: return@LaunchedEffect
        if (host.canProcess(result.request)) latest(result)
    }
}

/** Call only below the authentication return. Do not read the selected URI
 * before the result is consumed and the resumed frame/auth has settled. */
internal suspend fun consumeRayaDocument(
    host: RayaDocumentPickerHostState, owner: String, token: Long, lifecycle: Lifecycle,
): RayaDocumentReturned<RayaDocumentValue>? {
    val ready = withTimeoutOrNull(15_000L) {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        withFrameNanos { }
        true
    } ?: false
    return if (ready) host.consume(owner, token) else { host.expire(token); null }
}

@Composable
internal fun RayaDocumentInterruptionNotice(host: RayaDocumentPickerHostState) {
    val context = LocalContext.current
    val interrupted = host.interrupted
    val receipt = host.noticeReceipt
    LaunchedEffect(interrupted, receipt) {
        if (interrupted || receipt != null) {
            host.acknowledgeInterruption()
            Toast.makeText(context, receipt ?: t(
                "Couldn't finish. Try again; the output file may be empty.",
                "Belum selesai. Coba lagi; file hasil mungkin masih kosong.",
            ), Toast.LENGTH_LONG).show()
        }
    }
}
