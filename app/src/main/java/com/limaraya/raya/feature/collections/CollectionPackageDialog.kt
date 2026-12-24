package com.limaraya.raya.feature.collections

import androidx.compose.runtime.LaunchedEffect
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.components.RayaDocumentValue
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaDocumentReturned
import com.limaraya.raya.ui.components.consumeRayaDocument
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import android.text.format.Formatter
import com.limaraya.raya.data.CollectionPackageMode
import com.limaraya.raya.data.CollectionPackageProgress
import com.limaraya.raya.data.CollectionPackageStale
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.MAX_KEEPSAKE_ITEMS
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaCollection
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.exportCollectionPackage
import com.limaraya.raya.data.packageOriginalBytes
import com.limaraya.raya.data.supportsVoid
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogPrimary
import com.limaraya.raya.ui.components.RayaDialogSecondary
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first

internal class CollectionPackageSession(
    val collection: RayaCollection,
    val items: List<MediaItem>,
    val selectedKeys: Set<String>,
) {
    var status: String? = null
    var done: Boolean = false
    var mode: CollectionPackageMode = CollectionPackageMode.VoidStills
    var includeStory: Boolean = false
}
private data class PendingPackage(
    val collection: RayaCollection,
    val items: List<MediaItem>,
    val captions: Map<String, String>,
    val settings: RayaSettings,
    val mode: CollectionPackageMode,
    val includeStory: Boolean,
)

/** Open ONLY from a current, explicit collection media selection. The caller must
 * keep the selection's projection revision and deny if any selected media falls
 * outside the current visible library/membership. */
@Composable
internal fun CollectionPackageDialog(
    collection: RayaCollection,
    selectedMedia: List<MediaItem>,
    itemMeta: Map<String, ItemMeta>,
    settings: RayaSettings,
    sourceReady: Boolean,
    sourceStillCurrent: () -> Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentReady by rememberUpdatedState(sourceReady)
    val currentCollection by rememberUpdatedState(collection)
    val currentSettings by rememberUpdatedState(settings)
    val currentScope by rememberUpdatedState(sourceStillCurrent)
    val sessionHost = LocalRayaDocumentPicker.current
    val sessionOwner = "collection-package:" + collection.id
    val session = remember {
        sessionHost?.peekSessionDraft<CollectionPackageSession>(sessionOwner)
            ?.takeIf { it.items.map(MediaItem::key) == selectedMedia.map(MediaItem::key) }
            ?: CollectionPackageSession(collection, selectedMedia,
                selectedMedia.mapTo(HashSet()) { it.key })
    }
    fun saveSession() {
        sessionHost?.putSessionDraft(sessionOwner, session)
        sessionHost?.markReopen(sessionOwner)
    }
    var mode by remember { mutableStateOf(session.mode) }
    var includeStory by remember { mutableStateOf(session.includeStory) }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(session.done) }
    var progress by remember { mutableStateOf<CollectionPackageProgress?>(null) }
    var status by remember { mutableStateOf(session.status) }
    var work by remember { mutableStateOf<Job?>(null) }

    val items = remember(selectedMedia) { selectedMedia.distinctBy { it.key } }
    val selectedCaptions = remember(items, itemMeta) {
        items.mapNotNull { item -> itemMeta[item.key]?.caption?.takeIf { it.isNotBlank() }
            ?.let { item.key to it } }.toMap()
    }
    // Reuse immutable derived lists/maps at each streaming scope check instead
    // of rebuilding them thousands of times for large original videos.
    val currentItems by rememberUpdatedState(items)
    val currentCaptions by rememberUpdatedState(selectedCaptions)
    val safeCount = remember(items) { items.count(::supportsVoid) }
    val originalBytes = remember(items) { packageOriginalBytes(items.map { it.sizeBytes }) }
    val estimatedSize = Formatter.formatFileSize(context, originalBytes)
    val validSelection = items.size in 1..MAX_KEEPSAKE_ITEMS && items.none {
        it.trashed || it.uri.scheme != "content" || it.uri.authority != "media"
    }
    fun stillCurrent(snapshot: PendingPackage): Boolean =
        currentScope() && snapshot.collection == currentCollection &&
            snapshot.items == currentItems &&
            (!snapshot.includeStory || snapshot.captions == currentCaptions) &&
            (snapshot.mode == CollectionPackageMode.Originals || snapshot.settings == currentSettings)
    fun stale() {
        status = t("Selection or access changed. Select the media again.",
            "Pilihan atau akses berubah. Pilih ulang medianya.")
        session.status = status; saveSession()
    }

    val documentHost = LocalRayaDocumentPicker.current
    val documentOwner = "collection-package:" + collection.id
    // Disposal (immediate lock) must not cancel the broker request or lose
    // the package snapshot: both live above the gate until the owner
    // returns. Only an explicit user dismiss cancels a pending/returned
    // request.
    fun dismiss() {
        if (busy) return
        val host = documentHost
        if (host != null && host.hasPendingOrReturned(documentOwner))
            host.cancelOwner(documentOwner)
        host?.clearSession(documentOwner)
        onDismiss()
    }
    fun receiveDocument(document: RayaDocumentReturned<RayaDocumentValue>) {
        val host = documentHost ?: return
        // Taking first also clears the draft when the picker was cancelled.
        val request = host.takeDraft<PendingPackage>(documentOwner, document.request.token)
        val uri = document.uri ?: return
        if (request == null) {
            status = t("Package details are no longer available, so nothing was written. The chosen file may be empty; export again.",
                "Detail paket sudah tidak tersedia, jadi tidak ada yang ditulis. Berkas pilihan mungkin kosong; ekspor kembali.")
            session.status = status; saveSession()
        } else if (!host.canProcess(document.request)) {
            stale()
        } else {
            busy = true
            status = null
            progress = null
            work = scope.launch {
                try {
                    // Activity results can arrive before ON_RESUME. Wait for the
                    // resumed permission review and its refreshed projection, not
                    // the old library that happened to exist before SAF.
                    val ready = withTimeoutOrNull(15_000L) {
                        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
                        withFrameNanos { }
                        snapshotFlow { currentReady }.first { it }
                    } == true
                    if (!ready || !host.canProcess(document.request) || !stillCurrent(request)) { stale(); return@launch }
                    val result = exportCollectionPackage(context, uri, request.collection, request.items,
                        request.captions, request.includeStory, request.mode, request.settings,
                        stillCurrent = { withContext(Dispatchers.Main.immediate) { host.canProcess(document.request) && stillCurrent(request) } },
                        onProgress = { next ->
                            if (next.processed % 5 == 0 || next.processed == next.total)
                                scope.launch { progress = next }
                        })
                    done = true
                    status = t("Package saved: ${result.written} items, ${result.skipped} skipped. Originals untouched.",
                        "Paket tersimpan: ${result.written} item, ${result.skipped} dilewati. Berkas asli tetap utuh.")
                    session.done = true; session.status = status; saveSession()
                } catch (error: CancellationException) {
                    status = t("Export cancelled. An incomplete ZIP may remain; do not use it.",
                        "Ekspor dibatalkan. ZIP belum lengkap mungkin tersisa; jangan gunakan.")
                    session.status = status; saveSession()
                    documentHost?.depositReceipt(status!!)
                    throw error
                } catch (_: CollectionPackageStale) {
                    status = t("Library access changed. Export stopped; an incomplete ZIP may remain.",
                        "Akses galeri berubah. Ekspor dihentikan; ZIP belum lengkap mungkin tersisa.")
                    session.status = status; saveSession()
                } catch (_: Exception) {
                    status = t("Couldn’t finish the package. An incomplete ZIP may remain.",
                        "Paket gagal diselesaikan. ZIP belum lengkap mungkin tersisa.")
                    session.status = status; saveSession()
                } finally {
                    busy = false
                }
            }
        }
    }

    val returnedDocument = documentHost?.result(documentOwner)
    LaunchedEffect(returnedDocument?.request?.token) {
        val host = documentHost ?: return@LaunchedEffect
        val token = returnedDocument?.request?.token ?: return@LaunchedEffect
        consumeRayaDocument(host, documentOwner, token, lifecycle)?.let(::receiveDocument)
    }

    RayaDialog(
        title = t("Keepsake package", "Titip Kenangan"),
        onDismissRequest = { dismiss() },
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                if (!sourceReady || !currentScope()) {
                    Text(status ?: if (!sourceReady) t("Checking current media access…", "Memeriksa akses media…")
                        else t("Selection or access changed. Select the media again.",
                            "Pilihan atau akses berubah. Pilih ulang medianya."))
                    return@Column
                }
                Text(collection.name, style = MaterialTheme.typography.titleMedium)
                Text(t("${items.size} selected · $estimatedSize original size",
                    "${items.size} dipilih · $estimatedSize ukuran asli"))
                if (!validSelection) Text(t("Select 1–2,000 visible items for a package.", "Pilih 1–2.000 item yang terlihat untuk satu paket."),
                    color = MaterialTheme.colorScheme.error)
                if (!done) {
                    Row(Modifier.fillMaxWidth().selectable(selected = mode == CollectionPackageMode.VoidStills,
                        enabled = !busy, role = Role.RadioButton, onClick = { mode = CollectionPackageMode.VoidStills }),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = mode == CollectionPackageMode.VoidStills, onClick = null, enabled = !busy)
                        Column(Modifier.weight(1f)) {
                            Text(t("Privacy-first photos", "Foto lebih privat"))
                            Text(t("Up to $safeCount photos can be cleaned. Videos, animations and failed copies are skipped.",
                                "Hingga $safeCount foto bisa dibersihkan. Video, animasi dan salinan gagal dilewati."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth().selectable(selected = mode == CollectionPackageMode.Originals,
                        enabled = !busy, role = Role.RadioButton, onClick = { mode = CollectionPackageMode.Originals }),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = mode == CollectionPackageMode.Originals, onClick = null, enabled = !busy)
                        Column(Modifier.weight(1f)) {
                            Text(t("Original media", "Media asli"))
                            Text(t("Videos and animations included. Location, device info, audio and other file details remain.",
                                "Video dan animasi ikut. Lokasi, info perangkat, audio dan info file lainnya tetap ada."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth().toggleable(value = includeStory, enabled = !busy,
                        role = Role.Checkbox, onValueChange = { includeStory = it }),
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeStory, onCheckedChange = null, enabled = !busy)
                        Text(t("Include collection name, story and written captions in the manifest",
                            "Sertakan nama koleksi, cerita dan keterangan tulisan di manifest"))
                    }
                    Text(
                        if (mode == CollectionPackageMode.VoidStills)
                            t("ZIP size may vary. Visible text and watermarks remain.",
                                "Ukuran ZIP bisa berbeda. Teks dan tanda pada foto tetap ada.")
                        else t("Only ZIP entry names are neutral. Original embedded metadata is not removed.",
                            "Hanya nama berkas di ZIP yang dinetralisasi. Metadata tertanam asli tidak dihapus."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(t("Saved to your chosen location. Your storage app may sync it.",
                        "Tersimpan di lokasi pilihanmu. Aplikasi penyimpananmu mungkin menyinkronkannya."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (busy) {
                    val state = progress
                    if (state == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else {
                        LinearProgressIndicator(progress = { state.processed.toFloat() / state.total.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth())
                        Text(t("${state.processed}/${state.total} checked · ${state.written} saved · ${state.skipped} skipped",
                            "${state.processed}/${state.total} diperiksa · ${state.written} tersimpan · ${state.skipped} dilewati"),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                status?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        actions = {
            if (!done) RayaDialogPrimary(t("Choose where to save ZIP", "Pilih lokasi simpan ZIP"),
                enabled = !busy && sourceReady && validSelection && currentScope() &&
                    (mode == CollectionPackageMode.Originals || safeCount > 0),
                onClick = {
                    val request = PendingPackage(collection, items,
                        if (includeStory) selectedCaptions else emptyMap(), settings, mode, includeStory)
                    if (!stillCurrent(request)) stale()
                    else if (documentHost?.launchWithDraft(documentOwner, RayaDocumentKind.Zip,
                            name = "Raya-keepsake.zip", draftPayload = request) != true) {
                        status = t("Document picker unavailable or busy.", "Pemilih berkas tidak tersedia atau sedang digunakan.")
                    } else {
                        session.mode = mode; session.includeStory = includeStory
                        session.status = null; session.done = false; saveSession()
                    }
                })
            if (busy) RayaDialogSecondary(t("Cancel export", "Batal ekspor"), onClick = { work?.cancel() })
            RayaDialogSecondary(t("Close", "Tutup"), enabled = !busy, onClick = { dismiss() })
        },
    )
}
