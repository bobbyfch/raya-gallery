package com.limaraya.raya.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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

internal enum class RayaDocumentKind { Open, Json, Zip, VisualImage, VisualVideo, AudioContent }

internal data class RayaDocumentRequest(
    val token: Long,
    val owner: String,
    val origin: String,
    val kind: RayaDocumentKind,
    val fingerprint: String? = null,
)
internal data class RayaDocumentReturned<T>(val request: RayaDocumentRequest, val value: T?)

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
    fun begin(owner: String, origin: String?, kind: RayaDocumentKind, fingerprint: String?, authorized: Boolean): RayaDocumentQueue<T> {
        if (!authorized || origin == null || transport != null || pending != null) return this
        val request = RayaDocumentRequest(serial + 1, owner, origin, kind, fingerprint)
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

/** Activity-composition lifetime only, mounted above AppLockScreen. No
 * rememberSaveable, URI persistence, provider read/write, preview or callback
 * invoking application work here. Consumers must be mounted below auth. */
internal class RayaDocumentPickerHostState {
    private var queue by mutableStateOf(RayaDocumentQueue<Uri>())
    private var authorized by mutableStateOf(false)
    // Dynamic checks read the actual root lock/navigation state on Main,
    // rather than relying only on the next successful recomposition.
    private var authorizationProbe: () -> Boolean = { false }
    private var originProbe: () -> String? = { null }
    internal var launchTransport: ((RayaDocumentRequest, String?, Array<String>?) -> Unit)? = null

    val pendingToken: Long? get() = queue.pending?.token
    val hasReturned: Boolean get() = queue.returned != null
    val interrupted: Boolean get() = queue.interrupted
    val busy: Boolean get() = queue.transport != null || queue.pending != null

    fun contextChanged(origin: String?, authorized: Boolean, originProbe: () -> String?, authorizationProbe: () -> Boolean) {
        this.authorized = authorized
        this.originProbe = originProbe
        this.authorizationProbe = authorizationProbe
        queue = queue.withOrigin(origin)
    }
    private fun currentOrigin(): String? = originProbe()
    private fun isAuthorized(): Boolean = authorized && authorizationProbe()
    fun canProcess(request: RayaDocumentRequest): Boolean = isAuthorized() && request.origin == currentOrigin()
    fun launch(owner: String, kind: RayaDocumentKind, name: String? = null,
        mimeTypes: Array<String>? = null, fingerprint: String? = null): Boolean {
        val next = queue.begin(owner, currentOrigin(), kind, fingerprint, isAuthorized())
        val request = next.pending ?: return false
        if (next === queue) return false
        val launch = launchTransport ?: return false
        queue = next
        return try { launch(request, name, mimeTypes); true }
        catch (_: Exception) {
            queue = queue.cancel(token = request.token, report = false).copy(transport = null)
            false
        }
    }
    fun completeVisual(uri: Uri?) {
        val kind = queue.transport?.kind ?: return
        if (kind == RayaDocumentKind.VisualImage || kind == RayaDocumentKind.VisualVideo)
            complete(kind, uri)
    }
    fun complete(kind: RayaDocumentKind, uri: Uri?) {
        queue = queue.complete(kind, uri?.takeIf { it.scheme == "content" }, currentOrigin())
    }
    fun result(owner: String): RayaDocumentReturned<Uri>? = queue.result(owner, currentOrigin(), isAuthorized())
    fun consume(owner: String, token: Long): RayaDocumentReturned<Uri>? {
        val (next, value) = queue.consume(owner, token, currentOrigin(), isAuthorized())
        queue = next
        return value
    }
    fun cancelOwner(owner: String) { queue = queue.cancel(owner = owner) }
    fun expire(token: Long) { queue = queue.cancel(token = token) }
    fun acknowledgeInterruption() { queue = queue.copy(interrupted = false) }
}

internal val LocalRayaDocumentPicker = staticCompositionLocalOf<RayaDocumentPickerHostState?> { null }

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
    SideEffect {
        host.contextChanged(currentOrigin, currentlyAuthorized, origin, authorized)
        host.launchTransport = { request, name, mimeTypes ->
            when (request.kind) {
                RayaDocumentKind.Open -> open.launch(checkNotNull(mimeTypes))
                RayaDocumentKind.Json -> json.launch(checkNotNull(name))
                RayaDocumentKind.Zip -> zip.launch(checkNotNull(name))
                RayaDocumentKind.VisualImage -> visual.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                RayaDocumentKind.VisualVideo -> visual.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                RayaDocumentKind.AudioContent -> audio.launch(checkNotNull(mimeTypes).first())
            }
        }
    }
    val token = host.pendingToken
    val returned = host.hasReturned
    LaunchedEffect(token, returned) {
        if (token != null) {
            delay(if (returned) 120_000L else 900_000L)
            host.expire(token)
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
    onResult: (RayaDocumentReturned<Uri>) -> Unit,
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
): RayaDocumentReturned<Uri>? {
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
    LaunchedEffect(interrupted) {
        if (interrupted) {
            host.acknowledgeInterruption()
            Toast.makeText(context, t(
                "Couldn't finish. Try again; the output file may be empty.",
                "Belum selesai. Coba lagi; file hasil mungkin masih kosong.",
            ), Toast.LENGTH_LONG).show()
        }
    }
}
