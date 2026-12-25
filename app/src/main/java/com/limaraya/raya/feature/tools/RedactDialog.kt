package com.limaraya.raya.feature.tools

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.uris
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.limaraya.raya.R
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaFullscreenDialogBars
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaPhotoPicker
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

private enum class RedactTool { Draw, Adjust }
private data class RedactPick(val key: String, val uri: Uri, val item: MediaItem?)
private data class RedactPreview(val source: RedactSource, val regions: List<RedactRegion>, val bitmap: Bitmap)
private fun MediaItem.redactPick() = RedactPick(
    if (id >= 0) photoPickerIdentity() else uri.toString(), uri, takeIf { id >= 0 }
)
private fun MediaItem.redactEligible() = !isVideo && !isGif && !trashed && !needsExternalDecoder && uri.scheme == "content"

/**
 * Redact draft held above the lock gate in the broker session slot
 * (owner + origin bound, auth-bound restore, 30-minute expiry refreshed
 * on every edit). Snapshot/prepared files live only in this workspace;
 * explicit dismiss or expiry wipes them via [wipe]. Never written to a
 * new plaintext draft on disk.
 */
private class RedactDraftState(val workspace: RedactWorkspace) {
    var picks: List<RedactPick> = emptyList()
    var activeKey: String? = null
    var edits: Map<String, RedactEdits> = emptyMap()
    var snapshots: Map<String, RedactSnapshot> = emptyMap()
    var prepared: Map<String, RedactPrepared> = emptyMap()
    var saved: Map<String, Uri> = emptyMap()
    var selected: Int? = null
    var shape: RedactShape = RedactShape.Rectangle
    var effect: RedactEffect = RedactEffect.Solid
    var strength: Int = 70
    var brushSize: Int = 22
    var tool: RedactTool = RedactTool.Draw
    var message: String? = null
    fun wipe() { workspace.close() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RedactDialog(
    items: List<MediaItem> = emptyList(),
    initialItems: List<MediaItem> = emptyList(),
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {},
    reopenOwner: String = "redact-tools",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val available = remember(items) { items.filter { it.redactEligible() }.associateBy { it.photoPickerIdentity() } }
    val pickerHost = LocalRayaDocumentPicker.current
    val initial = remember { initialItems.filter { it.redactEligible() }.map { it.redactPick() }.distinctBy { it.key }.take(REDACT_MAX_PHOTOS) }
    // Restore the draft held above the gate after a lock disposed this
    // dialog; peek is auth + origin bound, so a locked or moved restore
    // fails closed to a fresh draft.
    val draft = remember {
        pickerHost?.peekSessionDraft<RedactDraftState>(reopenOwner)
            ?: RedactDraftState(RedactWorkspace(context.applicationContext)).also {
                it.picks = initial
                it.activeKey = initial.firstOrNull()?.key
            }
    }
    val workspace = draft.workspace
    val stop = remember { AtomicBoolean(false) }
    // Dispose (lock) must not wipe the draft workspace; explicit dismiss
    // and broker expiry own the wipe.
    DisposableEffect(workspace) { onDispose { stop.set(true) } }
    var picks by remember { mutableStateOf(draft.picks) }
    var activeKey by remember { mutableStateOf(draft.activeKey) }
    var edits by remember { mutableStateOf(draft.edits) }
    var snapshots by remember { mutableStateOf(draft.snapshots) }
    var prepared by remember { mutableStateOf(draft.prepared) }
    var saved by remember { mutableStateOf(draft.saved) }
    var source by remember { mutableStateOf<RedactSource?>(null) }
    var preview by remember { mutableStateOf<RedactPreview?>(null) }
    var loading by remember { mutableStateOf(false) }
    var rendering by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var stopping by remember { mutableStateOf(false) }
    var interacting by remember { mutableStateOf(false) }
    var showingPicker by remember { mutableStateOf(picks.isEmpty() && available.isNotEmpty()) }
    var confirmClose by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf(draft.message) }
    var progress by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(draft.selected) }
    var shape by remember { mutableStateOf(draft.shape) }
    var effect by remember { mutableStateOf(draft.effect) }
    var strength by remember { mutableIntStateOf(draft.strength) }
    var brushSize by remember { mutableIntStateOf(draft.brushSize) }
    var tool by remember { mutableStateOf(draft.tool) }
    var transform by remember { mutableStateOf(RedactTransform()) }
    val reviewing = LocalMediaScopeReview.current
    val currentPick = picks.firstOrNull { it.key == activeKey }
    val document = activeKey?.let(edits::get) ?: RedactEdits()
    val regions = document.regions
    val selectedRegion = selected?.let(regions::getOrNull)
    val image = source
    val matchingPreview = preview?.takeIf { it.source === image && it.regions == regions }
    val visiblePreview = preview?.takeIf { it.source === image }?.bitmap ?: image?.bitmap
    val currentSaved = activeKey?.let(saved::get)
    val currentPrepared = activeKey?.let(prepared::get)
    val busy = running || loading || interacting
    val ready = image != null && matchingPreview != null && !rendering && !busy && regions.isNotEmpty()

    fun clearPrepared(key: String) {
        prepared[key]?.file?.delete()
        prepared = prepared - key
        saved = saved - key // previously saved copies remain in the gallery
    }
    fun setDocument(next: RedactEdits, index: Int?) {
        val key = activeKey ?: return
        if (next != document) {
            clearPrepared(key)
            edits = edits + (key to next)
        }
        selected = index?.takeIf { it in next.regions.indices }
        message = null
    }
    fun commit(next: List<RedactRegion>, index: Int?) = setDocument(document.commit(next), index)
    fun editSelected(change: (RedactRegion) -> RedactRegion) {
        val index = selected ?: return
        val original = regions.getOrNull(index) ?: return
        commit(regions.toMutableList().apply { this[index] = change(original) }, index)
    }
    fun switchTo(key: String?) {
        if (key == activeKey) return
        source = null
        preview = null
        activeKey = key
        selected = null
        tool = RedactTool.Draw
        transform = RedactTransform()
        message = null
    }
    fun replacePicks(next: List<RedactPick>) {
        val retained = next.distinctBy { it.uri }.take(REDACT_MAX_PHOTOS)
        val keys = retained.mapTo(hashSetOf()) { it.key }
        val removed = picks.map { it.key }.filter { it !in keys }
        for (key in removed) {
            snapshots[key]?.file?.delete()
            prepared[key]?.file?.delete()
        }
        snapshots = snapshots.filterKeys { it in keys }
        prepared = prepared.filterKeys { it in keys }
        edits = edits.filterKeys { it in keys }
        saved = saved.filterKeys { it in keys }
        picks = retained
        if (activeKey?.let { it in keys } != true) switchTo(retained.firstOrNull()?.key)
    }
    // Keep the above-gate draft current on every edit; each sync also
    // refreshes the 30-minute expiry and the reopen registration, so an
    // unlock reopens this dialog with picks/edits/snapshots intact.
    LaunchedEffect(picks, activeKey, edits, snapshots, prepared, saved, selected,
        shape, effect, strength, brushSize, tool, message) {
        draft.picks = picks; draft.activeKey = activeKey; draft.edits = edits
        draft.snapshots = snapshots; draft.prepared = prepared; draft.saved = saved
        draft.selected = selected; draft.shape = shape; draft.effect = effect
        draft.strength = strength; draft.brushSize = brushSize; draft.tool = tool
        draft.message = message
        if (picks.isNotEmpty()) {
            pickerHost?.putSessionDraft(reopenOwner, draft, wipe = draft::wipe,
                expiryNotice = t(
                    "The redact draft expired and was deleted. Originals are unchanged.",
                    "Draft sensor kedaluwarsa dan sudah dihapus. Foto asli tetap utuh.",
                ), clearOnResultExpiry = false)
            pickerHost?.markReopen(reopenOwner)
        }
    }
    // Picker result and draft both survive an immediate lock above the
    // gate; a returned pick merges into the restored picks.
    RayaPickerResultEffect("redact") { returned ->
        val uris = returned.uris
        if (uris.isNotEmpty()) {
            replacePicks(picks + uris.map { RedactPick(it.toString(), it, null) })
            showingPicker = false
        }
    }
    fun pickExternal() {
        val launched = pickerHost?.launch(
            "redact", RayaDocumentKind.VisualMultiple, maxItems = REDACT_MAX_PHOTOS,
        ) == true
        if (!launched) message = t("Couldn't open the photo picker.", "Pemilih foto gagal dibuka.")
    }
    fun dismiss() {
        // Explicit dismiss wipes the draft and its snapshot/prepared files.
        pickerHost?.clearSession(reopenOwner)
        pickerHost?.cancelOwner("redact")
        draft.wipe()
        onDismiss()
    }
    fun choosePhoto() {
        if (available.isNotEmpty()) showingPicker = true else pickExternal()
    }
    fun requestClose() {
        if (running) return
        if (picks.any { (edits[it.key]?.regions?.isNotEmpty() == true) && it.key !in saved }) confirmClose = true
        else dismiss()
    }
    suspend fun permitted(pick: RedactPick): Boolean {
        if (pick.item != null) return pickerSourcesCurrent(context.applicationContext, listOf(pick.item))
        return withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openAssetFileDescriptor(pick.uri, "r")?.use { true } == true }
                .getOrDefault(false)
        }
    }

    // A changed/revoked MediaStore row cannot silently retain a reviewed draft.
    LaunchedEffect(available, reviewing, picks.map { it.key }) {
        if (reviewing) {
            stop.set(true)
            dismiss()
        } else {
            val valid = picks.filter { it.item == null || it.key in available }
            if (valid.size != picks.size) {
                stop.set(true)
                replacePicks(valid)
                message = t("Some photos are no longer available.", "Beberapa foto tidak lagi tersedia.")
            }
        }
    }
    if (reviewing) return

    LaunchedEffect(activeKey, retry) {
        source = null
        preview = null
        val pick = currentPick ?: return@LaunchedEffect
        loading = true
        try {
            if (!permitted(pick)) throw SecurityException()
            val snapshot = snapshots[pick.key]
            if (snapshot == null) {
                val opened = RedactMedia.open(context.applicationContext, pick.uri, workspace)
                snapshots = snapshots + (pick.key to opened.snapshot)
                source = opened.source
            } else source = RedactMedia.reopen(snapshot)
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: RedactUnsupported) { message = t("Choose a still photo.", "Pilih foto biasa, bukan animasi.") }
        catch (_: SecurityException) { message = t("Choose the photo again to restore access.", "Pilih ulang foto agar bisa diakses.") }
        catch (_: RedactStorage) { message = t("Not enough storage.", "Ruang penyimpanan tidak cukup.") }
        catch (_: OutOfMemoryError) { message = t("Try a smaller photo.", "Coba foto berukuran lebih kecil.") }
        catch (_: Exception) { message = t("Couldn't open this photo.", "Foto ini gagal dibuka.") }
        finally { loading = false }
    }
    LaunchedEffect(source, regions) {
        val active = source ?: return@LaunchedEffect
        rendering = true
        try {
            val bitmap = RedactMedia.render(active, regions)
            preview = RedactPreview(active, regions, bitmap)
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: OutOfMemoryError) { message = t("Not enough memory for the preview.", "Memori tidak cukup untuk pratinjau.") }
        catch (_: Exception) { message = t("Preview failed. Please undo and try again.", "Pratinjau gagal. Urungkan lalu coba lagi.") }
        finally { rendering = false }
    }

    fun share(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Redacted photo", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(com.limaraya.raya.ui.components.chooserWithGrant(context, intent, null, listOf(uri))) }
            .onFailure { message = t("Open the Raya album to share.", "Buka album Raya untuk membagikan.") }
    }

    fun startReview(publishImmediately: Boolean) {
        val pick = currentPick ?: return
        val displayed = matchingPreview ?: return
        if (!ready || pick.key in saved) return
        running = true
        stop.set(false)
        stopping = false
        message = null
        progress = 0
        scope.launch {
            try {
                if (!permitted(pick)) throw SecurityException()
                val copy = currentPrepared ?: RedactMedia.prepare(displayed.bitmap, workspace, stop::get)
                prepared = prepared + (pick.key to copy)
                if (publishImmediately) {
                    if (!permitted(pick)) throw SecurityException()
                    val uri = RedactMedia.publish(context.applicationContext, copy, stop::get)
                    saved = saved + (pick.key to uri)
                    prepared = prepared - pick.key
                    copy.file.delete()
                    onSaved()
                }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: RedactStopped) { message = t("Canceled.", "Dibatalkan.") }
            catch (_: SecurityException) {
                clearPrepared(pick.key)
                message = t("Photo access changed. Choose again.", "Akses foto berubah. Pilih ulang.")
            }
            catch (_: RedactStorage) { message = t("Free some storage and try again.", "Kosongkan penyimpanan lalu coba lagi.") }
            catch (_: OutOfMemoryError) { message = t("Not enough memory to save.", "Memori tidak cukup untuk menyimpan.") }
            catch (_: Exception) { message = t("Couldn't save a verified copy.", "Salinan gagal diperiksa atau disimpan.") }
            finally { running = false; stopping = false }
        }
    }

    fun saveReviewed() {
        val queue = picks.mapNotNull { pick -> prepared[pick.key]?.let { pick to it } }
        if (queue.isEmpty() || busy) return
        stop.set(false)
        running = true
        stopping = false
        progress = 0
        message = null
        scope.launch {
            var count = 0
            var failed = 0
            try {
                for ((pick, copy) in queue) {
                    if (stop.get()) throw RedactStopped()
                    try {
                        if (!permitted(pick)) throw SecurityException()
                        val uri = RedactMedia.publish(context.applicationContext, copy, stop::get)
                        saved = saved + (pick.key to uri)
                        prepared = prepared - pick.key
                        copy.file.delete()
                        count++
                    } catch (cancel: CancellationException) { throw cancel }
                    catch (stopped: RedactStopped) { throw stopped }
                    catch (_: SecurityException) { clearPrepared(pick.key); failed++ }
                    catch (_: Exception) { failed++ }
                    progress++
                }
                message = if (failed == 0) t("$count copies saved.", "$count salinan tersimpan.")
                    else t("$count saved · $failed failed.", "$count tersimpan · $failed gagal.")
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: RedactStopped) { message = t("$count saved; export stopped.", "$count tersimpan; proses dihentikan.") }
            finally {
                running = false; stopping = false
                if (count > 0) onSaved()
            }
        }
    }

    val controls: @Composable (Modifier) -> Unit = { modifier ->
        RedactDock(
            modifier, regions, selected, selectedRegion, tool, shape, effect, strength, brushSize,
            enabled = image != null && !busy,
            onShape = { shape = it; tool = RedactTool.Draw; selected = null },
            onAdjust = { tool = RedactTool.Adjust; if (selected == null) selected = regions.lastIndex.takeIf { regions.isNotEmpty() } },
            onEffect = {
                effect = it
                if (tool == RedactTool.Adjust) editSelected { region -> region.copy(effect = it) }
            },
            onStrength = {
                strength = it
                if (tool == RedactTool.Adjust) editSelected { region -> region.copy(strength = it) }
            },
            onBrushSize = { brushSize = it },
            onAdd = {
                if (regions.size < REDACT_MAX_BOXES) {
                    val box = RedactBox(.30f, .42f, .70f, .58f)
                    val region = if (shape == RedactShape.Brush)
                        image?.let { redactBrush(listOf(RedactPoint(.38f, .5f), RedactPoint(.62f, .5f)),
                            it.bitmap.width, it.bitmap.height, min(it.bitmap.width, it.bitmap.height) * .06f, effect, strength) }
                    else RedactRegion(box, shape, effect, strength)
                    if (region != null) { commit(regions + region, regions.size); tool = RedactTool.Adjust }
                }
            },
            onSelect = { selected = it; tool = RedactTool.Adjust },
            onDelete = {
                selected?.let { index -> commit(regions.filterIndexed { i, _ -> i != index }, null) }
            },
            onNudge = { dx, dy -> editSelected { it.copy(box = it.box.move(dx, dy)) } },
            onScale = { factor -> editSelected { it.copy(box = it.box.scale(factor)) } },
        )
    }
    val canvas: @Composable (Modifier) -> Unit = { modifier ->
        if (image != null && visiblePreview != null) Box(modifier) {
            RedactCanvas(
                image.bitmap, visiblePreview, regions, selected, transform, tool, shape, effect, strength,
                brushSize, !running && !loading,
                onTransform = { transform = it }, onInteraction = { interacting = it },
                onSelect = { selected = it; if (it != null) tool = RedactTool.Adjust },
                onAdd = { region -> commit(regions + region, regions.size) },
                onEdit = { index, region -> if (index in regions.indices)
                    commit(regions.toMutableList().apply { this[index] = region }, index) },
                modifier = Modifier.fillMaxSize(),
            )
            if (rendering) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        }
    }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !running,
            dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        RayaFullscreenDialogBars(MaterialTheme.colorScheme.surface)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::requestClose, enabled = !running) {
                        RayaIcon(R.drawable.ic_raya_x_regular, t("Close", "Tutup"))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(t("Redact", "Sensor foto"), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (image != null) Text(t("${regions.size} areas", "${regions.size} area"),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { setDocument(document.undoStep(), null) }, enabled = !busy && document.undo.isNotEmpty()) {
                        RayaIcon(R.drawable.ic_undo, t("Undo", "Urungkan"))
                    }
                    IconButton(onClick = { setDocument(document.redoStep(), null) }, enabled = !busy && document.redo.isNotEmpty()) {
                        RayaIcon(R.drawable.ic_redo, t("Redo", "Ulangi"))
                    }
                    IconButton(onClick = ::choosePhoto, enabled = !busy) {
                        RayaIcon(R.drawable.ic_raya_images_light, t("Choose photos", "Pilih foto"))
                    }
                }
                if (picks.size > 1) LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(picks, key = { it.key }) { pick ->
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(if (pick.key == activeKey) 2.dp else 0.dp,
                                if (pick.key == activeKey) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(8.dp))
                            .selectable(pick.key == activeKey, enabled = !busy, role = Role.Button) { switchTo(pick.key) }
                            .semantics { contentDescription = pick.item?.name ?: t("Photo ${picks.indexOf(pick) + 1}", "Foto ${picks.indexOf(pick) + 1}") },
                            contentAlignment = Alignment.Center) {
                            pick.item?.let { MediaThumb(it, Modifier.fillMaxSize(), contentDescription = null) }
                                ?: Text((picks.indexOf(pick) + 1).toString())
                            if (pick.key in prepared || pick.key in saved) Surface(
                                Modifier.align(Alignment.TopEnd).padding(3.dp),
                                shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary,
                            ) { RayaIcon(R.drawable.ic_raya_check_regular, t("Reviewed", "Ditinjau"),
                                Modifier.padding(3.dp).size(14.dp), MaterialTheme.colorScheme.onPrimary) }
                        }
                    }
                }

                if (image == null) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (loading) {
                                CircularProgressIndicator(Modifier.size(28.dp))
                                Text(t("Opening photo…", "Membuka foto…"))
                            } else {
                                RayaIcon(R.drawable.ic_raya_shield_check_light, null, Modifier.size(44.dp))
                                Text(t("Hide private details", "Tutup detail pribadi"), style = MaterialTheme.typography.titleMedium)
                                Button(onClick = { if (currentPick != null) retry++ else choosePhoto() }) {
                                    Text(if (currentPick != null) t("Try again", "Coba lagi") else t("Choose photos", "Pilih foto"))
                                }
                                if (currentPick != null) TextButton(onClick = ::choosePhoto) { Text(t("Other photos", "Foto lain")) }
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        val wide = maxWidth >= 580.dp && maxWidth > maxHeight
                        val availableHeight = maxHeight
                        if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            canvas(Modifier.weight(1f).fillMaxHeight())
                            controls(Modifier.weight(.7f).fillMaxHeight().verticalScroll(rememberScrollState()))
                        } else Column(Modifier.fillMaxSize()) {
                            canvas(Modifier.weight(1f).fillMaxWidth())
                            controls(Modifier.fillMaxWidth().heightIn(max = availableHeight * .49f)
                                .verticalScroll(rememberScrollState()))
                        }
                    }
                }
                if (image != null) Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (regions.any { it.effect != RedactEffect.Solid })
                        Text(t("For passwords, QR codes and private numbers, use solid cover.", "Untuk sandi, QR dan nomor pribadi, pakai blok hitam."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    else Text(if (image.resized) t("Photo reduced to fit memory. Original unchanged.", "Foto diperkecil. Foto asli tetap utuh.")
                        else t("PNG copy · Original unchanged", "Salinan PNG · Foto asli tetap utuh"),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (running) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (stopping) t("Stopping…", "Menghentikan…")
                                else if (progress > 0) t("$progress processed", "$progress diproses")
                                else t("Preparing copy…", "Menyiapkan salinan…"), Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { stop.set(true); stopping = true }, enabled = !stopping) { Text(t("Cancel", "Batal")) }
                        }
                    } else if (picks.size > 1) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { startReview(false) },
                                enabled = ready && currentPrepared == null && currentSaved == null,
                                modifier = Modifier.weight(1f),
                            ) { Text(if (currentSaved != null) t("Saved", "Tersimpan") else if (currentPrepared != null) t("Ready ✓", "Siap ✓") else t("Mark ready", "Tandai siap")) }
                            Button(onClick = ::saveReviewed, enabled = !busy && prepared.isNotEmpty(), modifier = Modifier.weight(1f)) {
                                Text(t("Save ${prepared.size}", "Simpan ${prepared.size}"))
                            }
                        }
                        currentSaved?.let { uri -> TextButton(onClick = { share(uri) }, modifier = Modifier.fillMaxWidth()) {
                            Text(t("Share saved photo", "Bagikan foto tersimpan"))
                        } }
                    } else if (currentSaved != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { openSavedMedia(context, currentSaved, "image/png") }, modifier = Modifier.weight(1f)) {
                                Text(t("Open", "Buka"))
                            }
                            Button(onClick = { share(currentSaved) }, modifier = Modifier.weight(1f)) { Text(t("Share", "Bagikan")) }
                        }
                    } else Button(onClick = { startReview(true) }, enabled = ready, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Save redacted copy", "Simpan salinan tersensor"))
                    }
                }
                message?.let { Text(it, Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
    if (showingPicker && !running) RayaPhotoPicker(
        photos = remember(available) { available.values.toList() }, existing = picks.mapNotNull { it.item?.photoPickerIdentity() },
        title = t("Choose photos", "Pilih foto"), minimum = 1, maximum = REDACT_MAX_PHOTOS,
        onDismiss = { showingPicker = false },
        onBrowseSystem = { showingPicker = false; pickExternal() },
        onApply = { chosen ->
            replacePicks(chosen.map { it.redactPick() })
            showingPicker = false
        },
    )
    if (confirmClose) RayaAlertDialog(
        onDismissRequest = { confirmClose = false },
        title = { Text(t("Discard edits?", "Buang edit?")) },
        text = { Text(t("Unsaved edits will be lost. Originals are unchanged.", "Edit yang belum disimpan akan hilang. Foto asli tetap utuh.")) },
        confirmButton = { TextButton(onClick = ::dismiss) { Text(t("Discard", "Buang")) } },
        dismissButton = { TextButton(onClick = { confirmClose = false }) { Text(t("Continue editing", "Lanjut edit")) } },
    )
}

private fun RedactShape.label() = when (this) {
    RedactShape.Rectangle -> t("Box", "Kotak")
    RedactShape.Oval -> t("Oval", "Oval")
    RedactShape.Brush -> t("Brush", "Kuas")
}
private fun RedactEffect.label() = when (this) {
    RedactEffect.Solid -> t("Solid", "Hitam")
    RedactEffect.Mosaic -> t("Mosaic", "Mozaik")
    RedactEffect.Blur -> t("Blur", "Blur")
}

@Composable
private fun DockChoice(
    label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit,
    graphic: @Composable (Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (!enabled) colors.onSurface.copy(alpha = .38f) else if (selected) colors.onSecondaryContainer else colors.onSurface
    Column(
        Modifier.widthIn(min = 58.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        graphic(tint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

@Composable
private fun ShapeGlyph(shape: RedactShape, tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = 3.dp.toPx()
        when (shape) {
            RedactShape.Rectangle -> drawRect(tint, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = stroke)
            RedactShape.Oval -> drawOval(tint, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = stroke)
            RedactShape.Brush -> drawPath(Path().apply {
                moveTo(size.width * .15f, size.height * .72f)
                quadraticBezierTo(size.width * .4f, size.height * .06f, size.width * .55f, size.height * .48f)
                quadraticBezierTo(size.width * .68f, size.height * .9f, size.width * .85f, size.height * .28f)
            }, tint, style = Stroke(3.1.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}
@Composable
private fun EffectGlyph(effect: RedactEffect, tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val a = 3.dp.toPx()
        when (effect) {
            RedactEffect.Solid -> drawRect(tint, Offset(a, a), Size(size.width - 2*a, size.height - 2*a))
            RedactEffect.Mosaic -> {
                val cell = (size.width - 2*a)/3
                for (y in 0..2) for (x in 0..2) drawRect(tint.copy(alpha = tint.alpha * if ((x+y)%2==0) 1f else .5f),
                    Offset(a + x*cell, a + y*cell), Size(cell-.6.dp.toPx(), cell-.6.dp.toPx()))
            }
            RedactEffect.Blur -> for (i in 1..4) drawCircle(tint.copy(alpha = tint.alpha * .18f), size.minDimension * (.1f + i * .07f))
        }
    }
}

@Composable
private fun RedactDock(
    modifier: Modifier, regions: List<RedactRegion>, selected: Int?, selectedRegion: RedactRegion?,
    tool: RedactTool, shape: RedactShape, effect: RedactEffect, strength: Int, brushSize: Int, enabled: Boolean,
    onShape: (RedactShape) -> Unit, onAdjust: () -> Unit, onEffect: (RedactEffect) -> Unit,
    onStrength: (Int) -> Unit, onBrushSize: (Int) -> Unit, onAdd: () -> Unit, onSelect: (Int) -> Unit,
    onDelete: () -> Unit, onNudge: (Float, Float) -> Unit, onScale: (Float) -> Unit,
) {
    val activeEffect = if (tool == RedactTool.Adjust) selectedRegion?.effect ?: effect else effect
    val activeStrength = if (tool == RedactTool.Adjust) selectedRegion?.strength ?: strength else strength
    var slide by remember(activeStrength, selected, tool) { mutableStateOf(activeStrength.toFloat()) }
    var brushSlide by remember(brushSize) { mutableStateOf(brushSize.toFloat()) }
    var more by remember { mutableStateOf(false) }
    Column(modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            items(RedactShape.entries, key = { it.name }) { option ->
                DockChoice(option.label(), tool == RedactTool.Draw && shape == option, enabled, { onShape(option) }) {
                    ShapeGlyph(option, it)
                }
            }
            item {
                DockChoice(t("Adjust", "Atur"), tool == RedactTool.Adjust, enabled && regions.isNotEmpty(), onAdjust) {
                    RayaIcon(R.drawable.ic_native_move, null, Modifier.size(22.dp), it)
                }
            }
            item {
                DockChoice(t("Add", "Tambah"), false, enabled && regions.size < REDACT_MAX_BOXES, onAdd) {
                    RayaIcon(R.drawable.ic_raya_plus_regular, null, Modifier.size(22.dp), it)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            items(RedactEffect.entries, key = { it.name }) { option ->
                DockChoice(option.label(), activeEffect == option, enabled, { onEffect(option) }) { EffectGlyph(option, it) }
            }
        }
        if (activeEffect != RedactEffect.Solid) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Strength", "Kekuatan"), style = MaterialTheme.typography.labelSmall)
            Slider(value = slide, onValueChange = { slide = it }, onValueChangeFinished = { onStrength(slide.roundToInt()) },
                valueRange = 1f..100f, enabled = enabled, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
            Text(slide.roundToInt().toString(), style = MaterialTheme.typography.labelSmall)
        }
        if (shape == RedactShape.Brush && tool == RedactTool.Draw) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Brush size", "Ukuran kuas"), style = MaterialTheme.typography.labelSmall)
            Slider(value = brushSlide, onValueChange = { brushSlide = it }, onValueChangeFinished = { onBrushSize(brushSlide.roundToInt()) },
                valueRange = 8f..60f, enabled = enabled, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
            Text(brushSlide.roundToInt().toString(), style = MaterialTheme.typography.labelSmall)
        }
        if (tool == RedactTool.Adjust && regions.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onSelect(((selected ?: 0) + regions.size - 1) % regions.size) }, enabled = enabled) {
                Text("‹", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { contentDescription = t("Previous area", "Area sebelumnya") })
            }
            Text(t("Area ${(selected ?: 0) + 1}/${regions.size}", "Area ${(selected ?: 0) + 1}/${regions.size}"),
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { onSelect(((selected ?: 0) + 1) % regions.size) }, enabled = enabled) {
                Text("›", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { contentDescription = t("Next area", "Area berikutnya") })
            }
            IconButton(onClick = onDelete, enabled = enabled && selectedRegion != null) {
                RayaIcon(R.drawable.ic_raya_trash_regular, t("Remove area", "Hapus area"))
            }
            Box {
                IconButton(onClick = { more = true }, enabled = enabled && selectedRegion != null) {
                    RayaIcon(R.drawable.ic_raya_dots_three_vertical_light, t("Adjust area", "Atur area"))
                }
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    listOf(t("Left", "Kiri") to RedactPoint(-.025f, 0f), t("Right", "Kanan") to RedactPoint(.025f, 0f),
                        t("Up", "Atas") to RedactPoint(0f, -.025f), t("Down", "Bawah") to RedactPoint(0f, .025f)).forEach { (label, delta) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { onNudge(delta.x, delta.y); more = false })
                    }
                    DropdownMenuItem(text = { Text(t("Smaller", "Perkecil")) }, onClick = { onScale(.8f); more = false })
                    DropdownMenuItem(text = { Text(t("Larger", "Perbesar")) }, onClick = { onScale(1.25f); more = false })
                }
            }
        }
    }
}

/** A single gesture owns drawing until a second pointer joins, then owns pan/pinch until lift. */
@Composable
private fun RedactCanvas(
    source: Bitmap, rendered: Bitmap, regions: List<RedactRegion>, selected: Int?, transform: RedactTransform,
    tool: RedactTool, shape: RedactShape, effect: RedactEffect, strength: Int, brushSize: Int, enabled: Boolean,
    onTransform: (RedactTransform) -> Unit, onInteraction: (Boolean) -> Unit, onSelect: (Int?) -> Unit,
    onAdd: (RedactRegion) -> Unit, onEdit: (Int, RedactRegion) -> Unit,
    modifier: Modifier = Modifier,
) {
    val image = remember(rendered) { rendered.asImageBitmap() }
    val latestRegions by rememberUpdatedState(regions)
    val latestSelected by rememberUpdatedState(selected)
    val latestTransform by rememberUpdatedState(transform)
    val latestTool by rememberUpdatedState(tool)
    val latestShape by rememberUpdatedState(shape)
    val latestEffect by rememberUpdatedState(effect)
    val latestStrength by rememberUpdatedState(strength)
    val latestBrush by rememberUpdatedState(brushSize)
    val latestInteraction by rememberUpdatedState(onInteraction)
    val latestTransformChange by rememberUpdatedState(onTransform)
    val latestSelect by rememberUpdatedState(onSelect)
    val latestAdd by rememberUpdatedState(onAdd)
    val latestEdit by rememberUpdatedState(onEdit)
    var draft by remember(source) { mutableStateOf<RedactRegion?>(null) }
    var draftIndex by remember(source) { mutableStateOf<Int?>(null) }
    val gesture = if (!enabled) Modifier else Modifier.pointerInput(source) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            var local = latestTransform
            val start = down.position
            val viewport = redactViewport(size.width, size.height, source.width, source.height, local.zoom, local.pan)
                ?: return@awaitEachGesture
            val first = viewport.normalize(start.x, start.y)
            val existing = latestRegions
            val selection = latestSelected?.takeIf { it in existing.indices }
            val mode = latestTool
            val shapeMode = latestShape
            val effectMode = latestEffect
            val strengthMode = latestStrength
            val brushDiameter = (latestBrush.dp.toPx() * source.width / viewport.width).coerceAtLeast(1f)
            val handle = if (mode == RedactTool.Adjust && selection != null)
                viewport.handleAt(existing[selection].box, start.x, start.y, 24.dp.toPx()) else null
            val hit = first?.let { point -> existing.indexOfLast { it.box.contains(point) }.takeIf { it >= 0 } }
            val editIndex = if (mode == RedactTool.Adjust) if (handle != null) selection else hit else null
            val initial = editIndex?.let(existing::getOrNull)
            val path = ArrayList<RedactPoint>()
            if (first != null) path += first
            var moved = false
            var pinching = false
            var cancelled = false
            var final: RedactRegion? = null
            latestInteraction(true)
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.any { it.isConsumed }) { cancelled = true; break }
                    val pressed = event.changes.count { it.pressed }
                    if (pressed > 1) pinching = true
                    if (pinching) {
                        draft = null
                        draftIndex = null
                        final = null
                        val old = event.calculateCentroid(useCurrent = false)
                        val next = event.calculateCentroid(useCurrent = true)
                        if (pressed > 1 && old.x.isFinite() && old.y.isFinite() && next.x.isFinite() && next.y.isFinite()) {
                            local = redactPinch(size.width, size.height, source.width, source.height, local,
                                RedactPoint(old.x, old.y), RedactPoint(next.x, next.y), event.calculateZoom())
                            latestTransformChange(local)
                        }
                        event.changes.forEach { it.consume() }
                        if (pressed == 0) break
                        continue
                    }
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) { cancelled = true; break }
                    val delta = change.position - start
                    if (delta.getDistance() >= viewConfiguration.touchSlop) moved = true
                    if (moved) {
                        val point = viewport.normalize(change.position.x, change.position.y, clamp = true)
                        if (point != null) {
                            final = if (mode == RedactTool.Adjust) initial?.let { region ->
                                region.copy(box = if (handle != null) region.box.resizeTo(handle, point)
                                else region.box.move(delta.x / viewport.width, delta.y / viewport.height))
                            } else if (first != null && existing.size < REDACT_MAX_BOXES) {
                                if (shapeMode == RedactShape.Brush) {
                                    if (path.lastOrNull() != point) {
                                        if (path.size < REDACT_MAX_BRUSH_POINTS) path += point
                                        else path[path.lastIndex] = point
                                    }
                                    redactBrush(path, source.width, source.height, brushDiameter, effectMode, strengthMode)
                                } else RedactBox.from(first, point)?.let { RedactRegion(it, shapeMode, effectMode, strengthMode) }
                            } else null
                            draft = final
                            draftIndex = editIndex
                        }
                        change.consume()
                    }
                    if (!change.pressed) break
                }
                if (!cancelled && !pinching) {
                    if (moved && final != null) {
                        val completed = final
                        if (completed != null) {
                            if (editIndex != null) latestEdit(editIndex, completed)
                            else if (mode == RedactTool.Draw) latestAdd(completed)
                        }
                    } else if (!moved && hit != null) latestSelect(hit)
                    else if (!moved && mode == RedactTool.Draw && first != null &&
                        shapeMode == RedactShape.Brush && existing.size < REDACT_MAX_BOXES) {
                        redactBrush(listOf(first), source.width, source.height, brushDiameter, effectMode, strengthMode)?.let(latestAdd)
                    } else if (mode == RedactTool.Adjust) latestSelect(null)
                }
            } finally {
                draft = null; draftIndex = null
                latestInteraction(false)
            }
        }
    }
    Canvas(modifier.clipToBounds().background(Color(0xff17191c)).then(gesture)
        .semantics { contentDescription = t("Photo. Drag to cover, tap to choose an area, pinch to zoom.", "Foto. Tarik untuk menutup, ketuk area, cubit untuk zoom.") }) {
        val view = redactViewport(size.width.roundToInt(), size.height.roundToInt(), source.width, source.height,
            transform.zoom, transform.pan) ?: return@Canvas
        clipRect {
            drawImage(image, dstOffset = IntOffset(view.left, view.top), dstSize = IntSize(view.width, view.height))
            fun pathFor(region: RedactRegion): Path {
                val box = region.box
                val lt = view.screen(RedactPoint(box.left, box.top))
                val rb = view.screen(RedactPoint(box.right, box.bottom))
                return Path().apply {
                    when (region.shape) {
                        RedactShape.Rectangle -> addRect(Rect(lt.x, lt.y, rb.x, rb.y))
                        RedactShape.Oval -> addOval(Rect(lt.x, lt.y, rb.x, rb.y))
                        RedactShape.Brush -> {
                            val points = region.brushPoints.map { view.screen(region.brushPoint(it)) }
                            moveTo(points[0].x, points[0].y)
                            for (point in points.drop(1)) lineTo(point.x, point.y)
                        }
                    }
                }
            }
            draft?.let { region ->
                val color = if (region.effect == RedactEffect.Solid) Color.Black else Color.White.copy(alpha = .35f)
                val path = pathFor(region)
                if (region.shape == RedactShape.Brush) {
                    val diameter = (region.brushRatio * min(
                        (region.box.right-region.box.left)*view.width, (region.box.bottom-region.box.top)*view.height
                    )).coerceAtLeast(2f)
                    if (region.brushPoints.size == 1) {
                        val point = view.screen(region.brushPoint(region.brushPoints[0]))
                        drawCircle(color, diameter/2, Offset(point.x, point.y))
                    } else drawPath(path, color, style = Stroke(diameter, cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else drawPath(path, color)
            }
            val region = if (draftIndex != null) draft else selected?.let(regions::getOrNull)
            if (tool == RedactTool.Adjust && region != null) {
                val box = region.box
                val a = view.screen(RedactPoint(box.left, box.top))
                val b = view.screen(RedactPoint(box.right, box.bottom))
                drawRect(Color.White, Offset(a.x,a.y), Size(b.x-a.x,b.y-a.y), style = Stroke(2.dp.toPx()))
                RedactHandle.entries.forEach { handle ->
                    val point = view.screen(RedactPoint(if (handle.left) box.left else box.right,
                        if (handle.top) box.top else box.bottom))
                    drawCircle(Color.Black, 7.dp.toPx(), Offset(point.x,point.y))
                    drawCircle(Color.White, 5.dp.toPx(), Offset(point.x,point.y))
                }
            }
        }
    }
}
