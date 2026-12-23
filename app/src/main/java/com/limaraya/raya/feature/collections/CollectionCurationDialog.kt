package com.limaraya.raya.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Scale
import com.limaraya.raya.data.CollectionKind
import com.limaraya.raya.data.CurationChoice
import com.limaraya.raya.data.CurationState
import com.limaraya.raya.data.MAX_CURATION_ITEMS
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaCollection
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.curationCandidates
import com.limaraya.raya.data.curationKeepers
import com.limaraya.raya.data.curationSwipeChoice
import com.limaraya.raya.data.galleryImageModel
import com.limaraya.raya.data.normalizedCollectionName
import com.limaraya.raya.data.rawCacheSuffix
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogPrimary
import com.limaraya.raya.ui.components.RayaDialogSecondary
import com.limaraya.raya.ui.components.thumbnailRevisionKey
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Explicit, scoped review of an already selected collection batch. No photos
 * are removed, edited, duplicated, marked favorite or moved by this dialog. */
@Composable
internal fun CollectionCurationDialog(
    collection: RayaCollection,
    selectedMedia: List<MediaItem>,
    existingNames: List<String>,
    sourceReady: Boolean,
    sourceStillCurrent: () -> Boolean,
    onCreated: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { RayaCollectionsStore(context.applicationContext) }
    val currentScope by rememberUpdatedState(sourceStillCurrent)
    val ready by rememberUpdatedState(sourceReady)
    val items = remember(selectedMedia) {
        if (selectedMedia.size <= MAX_CURATION_ITEMS) curationCandidates(selectedMedia) else emptyList()
    }
    var state by remember(items) { mutableStateOf(CurationState(items.size)) }
    var savingStage by remember(items) { mutableStateOf(false) }
    var confirmDiscard by remember(items) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var title by remember(collection.id) {
        val suffix = t(" · Picks", " · Pilihan")
        mutableStateOf(collection.name.take(64 - suffix.length).trimEnd() + suffix)
    }
    val normalized = normalizedCollectionName(title)
    val duplicate = normalized != null && existingNames.any { it.equals(normalized, ignoreCase = true) }
    val displayedIndex = state.nextIndex
    val visiblePhoto = items.getOrNull(displayedIndex)
    var previewSettled by remember(visiblePhoto?.key, visiblePhoto?.thumbnailRevisionKey()) { mutableStateOf(false) }
    val current = sourceReady && currentScope()
    val excluded = selectedMedia.size - items.size

    fun allow(): Boolean {
        if (busy || !ready || !currentScope()) {
            status = t("The selection changed. Review the source again.", "Pilihan berubah. Periksa kembali koleksi asal.")
            return false
        }
        return true
    }
    fun decide(expectedKey: String?, choice: CurationChoice) {
        // A second tap/swipe from the same frame must not decide the next,
        // not-yet-displayed photo before Compose updates the preview. A drag
        // from a disposed photo is rejected by its immutable key too.
        if (expectedKey != null && items.getOrNull(state.nextIndex)?.key == expectedKey &&
            allow() && !savingStage && !confirmDiscard && state.nextIndex == displayedIndex &&
            (choice == CurationChoice.Skip || previewSettled)) {
            state = state.decide(choice)
            status = null
        }
    }
    fun requestClose() {
        if (!busy) {
            if (state.reviewed == 0) onDismiss()
            else confirmDiscard = true
        }
    }

    RayaDialog(
        title = t("Curate a shortlist", "Kurasi pilihan"),
        onDismissRequest = ::requestClose,
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                if (current) Text(collection.name, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (confirmDiscard) {
                    Text(t("Discard this review? All original media and collections stay unchanged.",
                        "Buang kurasi ini? Semua media asli dan koleksi tetap utuh."))
                } else if (!sourceReady) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("Checking gallery access…", "Memeriksa akses galeri…"))
                } else if (!current) {
                    Text(t("The selected collection changed. Close and select media again.",
                        "Pilihan koleksi berubah. Tutup lalu pilih media kembali."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (items.isEmpty()) {
                    Text(t("Select up to 2,000 supported photos in a collection to review.",
                        "Pilih hingga 2.000 foto yang didukung dalam koleksi untuk ditinjau."))
                } else if (savingStage || state.finished) {
                    Text(t("${state.kept} selected to keep · ${state.reviewed - state.kept} skipped",
                        "${state.kept} dipilih · ${state.reviewed - state.kept} dilewati"),
                        style = MaterialTheme.typography.titleMedium)
                    if (!state.finished) Text(t("${items.size - state.reviewed} unreviewed photos won’t be included.",
                        "${items.size - state.reviewed} foto yang belum ditinjau tidak akan disertakan."))
                    if (state.kept > 0) {
                        OutlinedTextField(value = title, onValueChange = { if (it.length <= 64) title = it },
                            label = { Text(t("New collection name", "Nama koleksi baru")) },
                            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                            isError = duplicate || (title.isNotBlank() && normalized == null),
                            supportingText = if (duplicate) ({ Text(t("Name already in use", "Nama sudah dipakai")) }) else null)
                        Text(t("The new collection references chosen photos. No files are copied or moved.",
                            "Koleksi baru menautkan foto pilihan. Tidak ada berkas yang disalin atau dipindah."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else Text(t("Nothing to save yet. Undo a choice or close.", "Belum ada yang disimpan. Batalkan satu pilihan atau tutup."))
                } else if (visiblePhoto != null) {
                    Text(t("Photo ${state.nextIndex + 1} of ${items.size} · ${state.kept} kept",
                        "Foto ${state.nextIndex + 1} dari ${items.size} · ${state.kept} dipilih"),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    LinearProgressIndicator(progress = { state.reviewed.toFloat() / items.size }, modifier = Modifier.fillMaxWidth())
                    CurationPhotoPreview(visiblePhoto, enabled = !busy && current,
                        onChoice = ::decide,
                        onSettled = { mediaKey, settled ->
                            if (mediaKey == items.getOrNull(state.nextIndex)?.key) previewSettled = settled
                        })
                    Text(visiblePhoto.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(t("Swipe right to keep, left to skip. Nothing is deleted.",
                        "Geser kanan untuk memilih, kiri untuk melewati. Tidak ada yang dihapus."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (excluded > 0 && items.isNotEmpty()) Text(t("$excluded non-photo or unsupported items are outside this review.",
                    "$excluded item bukan foto atau tidak didukung, sehingga tidak ikut ditinjau."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                status?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        actions = {
            if (confirmDiscard) {
                RayaDialogPrimary(t("Discard review", "Buang kurasi"), onClick = onDismiss, enabled = !busy)
                RayaDialogSecondary(t("Continue reviewing", "Lanjutkan kurasi"), onClick = { confirmDiscard = false })
            } else if (!current || items.isEmpty()) {
                RayaDialogSecondary(t("Close", "Tutup"), onClick = ::requestClose, enabled = !busy)
            } else if (savingStage || state.finished) {
                if (state.kept > 0) RayaDialogPrimary(
                    t("Save ${state.kept} photos", "Simpan ${state.kept} foto"),
                    enabled = !busy && normalized != null && !duplicate,
                    onClick = {
                        val name = normalized
                        val keepers = curationKeepers(items, state)
                        if (name != null && keepers.isNotEmpty() && allow()) {
                            busy = true
                            scope.launch {
                                try {
                                    if (!ready || !currentScope()) { status = t("Selection changed.", "Pilihan berubah."); return@launch }
                                    val id = store.createWithItems(name, keepers, kind = collection.kind)
                                    if (id == null) status = t("Collection couldn’t be saved. Try another name or retry.",
                                        "Koleksi gagal disimpan. Coba nama lain atau ulangi.")
                                    else if (ready && currentScope()) onCreated(id)
                                    else {
                                        // References are already safely saved; do not navigate through stale scope.
                                        onDismiss()
                                        android.widget.Toast.makeText(context, t("Collection saved. Open it again after access review.", "Koleksi tersimpan. Buka kembali setelah pemeriksaan akses."), android.widget.Toast.LENGTH_LONG).show()
                                    }
                                } catch (error: CancellationException) { throw error }
                                catch (_: Exception) { status = t("Couldn’t save collection.", "Koleksi gagal disimpan.") }
                                finally { busy = false }
                            }
                        }
                    },
                )
                if (!state.finished) RayaDialogSecondary(t("Resume review", "Lanjutkan kurasi"), enabled = !busy,
                    onClick = { if (allow()) savingStage = false })
                else RayaDialogSecondary(t("Undo last choice", "Batalkan pilihan terakhir"), enabled = !busy && state.reviewed > 0,
                    onClick = { if (allow()) { state = state.undo(); savingStage = false } })
                RayaDialogSecondary(t("Close", "Tutup"), enabled = !busy, onClick = ::requestClose)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Bloom.step)) {
                    OutlinedButton(onClick = { decide(visiblePhoto?.key, CurationChoice.Skip) }, enabled = !busy && current,
                        modifier = Modifier.weight(1f).heightIn(min = Bloom.target)) { Text(t("Skip", "Lewati")) }
                    Button(onClick = { decide(visiblePhoto?.key, CurationChoice.Keep) }, enabled = !busy && current && previewSettled,
                        modifier = Modifier.weight(1f).heightIn(min = Bloom.target)) { Text(t("Keep", "Pilih")) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Bloom.step)) {
                    OutlinedButton(onClick = { if (allow()) state = state.undo() }, enabled = !busy && state.reviewed > 0,
                        modifier = Modifier.weight(1f).heightIn(min = Bloom.target)) { Text(t("Undo", "Urungkan")) }
                    OutlinedButton(onClick = { if (allow()) savingStage = true }, enabled = !busy && state.kept > 0,
                        modifier = Modifier.weight(1f).heightIn(min = Bloom.target)) { Text(t("Finish", "Selesai")) }
                }
                RayaDialogSecondary(t("Close", "Tutup"), onClick = ::requestClose, enabled = !busy)
            }
        },
    )
}

@Composable
private fun CurationPhotoPreview(
    item: MediaItem,
    enabled: Boolean,
    onChoice: (String, CurationChoice) -> Unit,
    onSettled: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val threshold = with(density) { 72.dp.toPx() }
    var displacement by remember(item.key, item.thumbnailRevisionKey()) { mutableFloatStateOf(0f) }
    val latestChoice by rememberUpdatedState(onChoice)
    val latestSettled by rememberUpdatedState(onSettled)
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp).aspectRatio(4f / 3f)
            .clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(item.key, item.thumbnailRevisionKey(), enabled, threshold) {
                if (enabled) detectHorizontalDragGestures(
                    onDragStart = { displacement = 0f },
                    onHorizontalDrag = { change, delta ->
                        change.consume()
                        displacement = (displacement + delta).coerceIn(-threshold * 2, threshold * 2)
                    },
                    onDragCancel = { displacement = 0f },
                    onDragEnd = {
                        val choice = curationSwipeChoice(displacement, threshold)
                        displacement = 0f
                        choice?.let { latestChoice(item.key, it) }
                    },
                ) else displacement = 0f
            },
        contentAlignment = Alignment.Center,
    ) {
        val tier = with(density) { maxWidth.roundToPx() }.coerceIn(256, 1024)
        val request = remember(item.uri, item.thumbnailRevisionKey(), item.rawCacheSuffix(), tier) {
            ImageRequest.Builder(context).data(item.galleryImageModel(tier))
                .size(tier, tier).scale(Scale.FIT).precision(Precision.EXACT).crossfade(false)
                .memoryCacheKey("curate:${item.uri}:$tier${item.thumbnailRevisionKey()}${item.rawCacheSuffix()}")
                .diskCacheKey("curate:${item.uri}${item.thumbnailRevisionKey()}")
                .apply { if (item.isAnimated) decoderFactory(BitmapFactoryDecoder.Factory()) }
                .build()
        }
        var loading by remember(request) { mutableStateOf(true) }
        var failed by remember(request) { mutableStateOf(false) }
        AsyncImage(
            model = request,
            contentDescription = t("Review photo: ${item.name}", "Tinjau foto: ${item.name}"),
            modifier = Modifier.fillMaxSize().graphicsLayer { translationX = displacement },
            contentScale = ContentScale.Fit,
            onLoading = { loading = true; failed = false; latestSettled(item.key, false) },
            onSuccess = { loading = false; failed = false; latestSettled(item.key, true) },
            onError = { loading = false; failed = true; latestSettled(item.key, false) },
        )
        if (loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        if (failed) Text(t("Preview unavailable", "Pratinjau tidak tersedia"),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
