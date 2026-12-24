package com.limaraya.raya.feature.tools

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.limaraya.raya.ui.components.RayaFullscreenDialogBars
import com.limaraya.raya.R
import com.limaraya.raya.data.REDACT_MAX_BOXES
import com.limaraya.raya.data.RedactBox
import com.limaraya.raya.data.RedactHandle
import com.limaraya.raya.data.RedactMedia
import com.limaraya.raya.data.RedactPoint
import com.limaraya.raya.data.RedactSource
import com.limaraya.raya.data.RedactStopped
import com.limaraya.raya.data.RedactUnsupported
import com.limaraya.raya.data.pixelBounds
import com.limaraya.raya.data.redactViewport
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import java.io.FileNotFoundException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class RedactMode {
    Draw, Adjust, Pan;
    val label: String get() = when (this) {
        Draw -> t("Draw", "Gambar")
        Adjust -> t("Adjust", "Atur")
        Pan -> t("Pan", "Geser")
    }
}

@Composable
internal fun RedactDialog(onDismiss: () -> Unit, onSaved: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var interacting by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf<RedactSource?>(null) }
    var loading by remember { mutableStateOf(false) }
    var boxes by remember { mutableStateOf<List<RedactBox>>(emptyList()) }
    var history by remember { mutableStateOf<List<List<RedactBox>>>(emptyList()) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var mode by remember { mutableStateOf(RedactMode.Draw) }
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(RedactPoint(0f, 0f)) }
    var output by remember { mutableStateOf<Uri?>(null) }
    var running by remember { mutableStateOf(false) }
    var stopping by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val stop = remember { AtomicBoolean(false) }

    fun reset() {
        source = null
        interacting = false
        boxes = emptyList()
        history = emptyList()
        selected = null
        zoom = 1f
        pan = RedactPoint(0f, 0f)
        mode = RedactMode.Draw
        message = null
        output = null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { chosen ->
        if (chosen != null) {
            reset()
            uri = chosen
            revision++
            loading = true
        }
    }
    fun choosePhoto() {
        runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { message = t("Couldn't open your photo picker.", "Pemilih foto tidak bisa dibuka.") }
    }
    fun update(next: List<RedactBox>, pick: Int?) {
        if (next == boxes || next.size > REDACT_MAX_BOXES) return
        history = (history + listOf(boxes)).takeLast(32)
        boxes = next
        selected = pick?.takeIf { it in next.indices }
        message = null
    }
    fun changeSelected(transform: (RedactBox) -> RedactBox) {
        val index = selected ?: return
        if (index !in boxes.indices) return
        val next = boxes.toMutableList().apply { this[index] = transform(this[index]) }
        update(next, index)
    }

    LaunchedEffect(uri, revision) {
        val chosen = uri ?: return@LaunchedEffect
        loading = true
        try {
            source = RedactMedia.load(context.applicationContext, chosen)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: OutOfMemoryError) {
            message = t("This photo exceeds available memory. Choose a smaller photo.",
                "Memori tidak cukup. Pilih foto yang lebih kecil.")
        } catch (_: RedactUnsupported) {
            message = t("Choose a supported still photo, not animation or video.",
                "Pilih foto diam yang didukung, bukan animasi atau video.")
        } catch (_: SecurityException) {
            message = t("Photo access expired. Choose the photo again.", "Akses foto kedaluwarsa. Pilih ulang.")
        } catch (_: FileNotFoundException) {
            message = t("Photo is no longer available.", "Foto sudah tidak tersedia.")
        } catch (_: Exception) {
            message = t("Couldn't read the photo. Choose it again.", "Foto gagal dibaca. Pilih ulang.")
        } finally {
            loading = false
        }
    }

    val image = source
    val saved = output
    val enabled = image != null && !running && saved == null

    fun share(result: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, result)
            clipData = ClipData.newRawUri("Redacted photo", result)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, null)) }.onFailure {
            message = t("Open the copy in Pictures/Raya to share it.", "Buka salinan di Pictures/Raya untuk membagikannya.")
        }
    }

    val controls: @Composable (Modifier) -> Unit = { modifier ->
        RedactControls(
            modifier = modifier, boxes = boxes, selected = selected, mode = mode, zoom = zoom,
            interactive = !interacting,
            onMode = { mode = it },
            onZoom = {
                zoom = it
                if (it == 1f) { pan = RedactPoint(0f, 0f); if (mode == RedactMode.Pan) mode = RedactMode.Draw }
            },
            onSelect = { selected = it; mode = RedactMode.Adjust },
            onAdd = {
                if (boxes.size < REDACT_MAX_BOXES) {
                    update(boxes + RedactBox(.35f, .45f, .65f, .55f), boxes.size)
                    mode = RedactMode.Adjust
                }
            },
            onDelete = {
                val index = selected
                if (index != null && index in boxes.indices) {
                    val next = boxes.filterIndexed { i, _ -> i != index }
                    update(next, index.coerceAtMost(next.lastIndex).takeIf { next.isNotEmpty() })
                }
            },
            onNudge = { dx, dy -> changeSelected { it.move(dx / zoom, dy / zoom) } },
            onScale = { factor -> changeSelected { it.scale(factor) } },
            canUndo = history.isNotEmpty(),
            onUndo = {
                history.lastOrNull()?.let { last ->
                    history = history.dropLast(1)
                    boxes = last
                    selected = selected?.coerceAtMost(last.lastIndex)?.takeIf { last.isNotEmpty() }
                    message = null
                }
            },
            onClear = { update(emptyList(), null) },
        )
    }

    val preview: @Composable (Modifier) -> Unit = { modifier ->
        if (image != null) {
            RedactCanvas(
                source = image, boxes = boxes, selected = selected.takeIf { enabled && mode == RedactMode.Adjust },
                zoom = zoom, pan = pan, mode = mode, enabled = enabled,
                onPan = { pan = it }, onSelect = { selected = it },
                onInteraction = { interacting = it },
                onAdd = { box -> update(boxes + box, boxes.size) },
                onEdit = { index, box ->
                    if (index in boxes.indices) update(boxes.toMutableList().apply { this[index] = box }, index)
                },
                modifier = modifier,
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!running) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false,
            dismissOnBackPress = !running, dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        RayaFullscreenDialogBars(MaterialTheme.colorScheme.surface)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Redact", "Sensor foto"), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge)
                        if (image != null) Text(t("${boxes.size} covered areas · ${image.bitmap.width} × ${image.bitmap.height}",
                            "${boxes.size} area ditutup · ${image.bitmap.width} × ${image.bitmap.height}"),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (image != null && saved == null) TextButton(onClick = ::choosePhoto, enabled = !running && !interacting) {
                        Text(t("Change", "Ganti"))
                    }
                    IconButton(onClick = onDismiss, enabled = !running) {
                        RayaIcon(R.drawable.ic_raya_x_regular, t("Close", "Tutup"), Modifier.size(24.dp))
                    }
                }
                if (image == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (loading) {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                                Text(t("Opening photo…", "Membuka foto…"))
                            } else {
                                RayaIcon(R.drawable.ic_raya_shield_check_light, null, Modifier.size(48.dp))
                                Text(t("Hide private details before sharing", "Tutup detail pribadi sebelum berbagi"),
                                    style = MaterialTheme.typography.titleMedium)
                                Text(t("Cover private details. Save a new PNG without the original file info.",
                                    "Tutup detail pribadi. Simpan PNG baru tanpa info file asli."),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Button(onClick = ::choosePhoto, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Choose photo", "Pilih foto"))
                    }
                } else {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        val availableHeight = maxHeight
                        val wide = maxWidth >= 580.dp && maxWidth > availableHeight
                        if (wide) {
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                preview(Modifier.weight(1f).fillMaxHeight())
                                if (enabled) controls(Modifier.weight(.85f).fillMaxHeight().verticalScroll(rememberScrollState()))
                            }
                        } else {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                preview(Modifier.weight(1f).fillMaxWidth())
                                if (enabled) controls(Modifier.fillMaxWidth().heightIn(max = availableHeight * .48f)
                                    .verticalScroll(rememberScrollState()))
                            }
                        }
                    }
                    if (running) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(if (stopping) t("Stopping safely…", "Menghentikan dengan aman…")
                            else t("Saving redacted PNG…", "Menyimpan PNG tersensor…"),
                            style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { stop.set(true); stopping = true }, enabled = !stopping,
                            modifier = Modifier.fillMaxWidth()) { Text(t("Cancel export", "Batalkan ekspor")) }
                    } else if (saved != null) {
                        Text(t("Redacted copy saved in Pictures/Raya. Original unchanged.", "Salinan tersensor tersimpan di Pictures/Raya. Foto asli tidak diubah."),
                            style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = ::choosePhoto, modifier = Modifier.weight(1f)) { Text(t("Another photo", "Foto lain")) }
                            TextButton(onClick = { openSavedMedia(context, saved, "image/png") }, modifier = Modifier.weight(1f)) {
                                Text(t("Open", "Buka"))
                            }
                            Button(onClick = { share(saved) }, modifier = Modifier.weight(1f)) { Text(t("Share", "Bagikan")) }
                        }
                    } else {
                        Text(
                            if (image.resized) t("PNG is downscaled for memory safety. Check all private details before saving.",
                                "PNG diperkecil untuk keamanan memori. Periksa semua detail pribadi sebelum menyimpan.")
                            else t("PNG · Original unchanged · Check every private detail", "PNG · Foto asli aman · Periksa setiap detail pribadi"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            enabled = boxes.isNotEmpty() && !interacting, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            onClick = {
                                val snapshot = boxes.toList()
                                running = true
                                stop.set(false)
                                stopping = false
                                message = null
                                scope.launch {
                                    try {
                                        output = RedactMedia.save(context.applicationContext, image, snapshot, stop::get)
                                        zoom = 1f
                                        pan = RedactPoint(0f, 0f)
                                        onSaved()
                                    } catch (cancel: CancellationException) {
                                        throw cancel
                                    } catch (_: RedactStopped) {
                                        message = t("Export canceled.", "Ekspor dibatalkan.")
                                    } catch (_: OutOfMemoryError) {
                                        message = t("Not enough memory to save the copy.", "Memori tidak cukup untuk menyimpan.")
                                    } catch (_: Exception) {
                                        message = t("Couldn't save. Check free storage.", "Gagal menyimpan. Cek ruang penyimpanan.")
                                    } finally {
                                        running = false; stopping = false
                                    }
                                }
                            },
                        ) { Text(t("Save redacted copy", "Simpan salinan tersensor")) }
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RedactControls(
    modifier: Modifier,
    boxes: List<RedactBox>,
    selected: Int?,
    mode: RedactMode,
    zoom: Float,
    interactive: Boolean,
    onMode: (RedactMode) -> Unit,
    onZoom: (Float) -> Unit,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
    onDelete: () -> Unit,
    onNudge: (Float, Float) -> Unit,
    onScale: (Float) -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onClear: () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RedactMode.entries.forEach { option ->
                FilterChip(selected = mode == option, onClick = { onMode(option) },
                    enabled = interactive && (option != RedactMode.Pan || zoom > 1f),
                    label = { Text(option.label) })
            }
            listOf(1f, 2f, 4f).forEach { value ->
                FilterChip(selected = zoom == value, onClick = { onZoom(value) }, enabled = interactive,
                    label = { Text("${value.toInt()}×") })
            }
        }
        Text(when (mode) {
            RedactMode.Draw -> t("Drag over a detail to cover it.", "Tarik kotak di atas detail yang mau ditutup.")
            RedactMode.Adjust -> t("Drag a box or its corner to adjust.", "Geser kotak atau sudutnya untuk mengatur.")
            RedactMode.Pan -> t("Drag to look around the enlarged image.", "Geser untuk melihat bagian lain foto.")
        }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onAdd, enabled = interactive && boxes.size < REDACT_MAX_BOXES) { Text(t("＋ Box", "＋ Kotak")) }
            TextButton(onClick = onUndo, enabled = interactive && canUndo) { Text(t("Undo", "Urungkan")) }
            TextButton(onClick = onClear, enabled = interactive && boxes.isNotEmpty()) { Text(t("Clear", "Bersihkan")) }
        }
        if (boxes.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(boxes.indices.toList(), key = { it }) { index ->
                    FilterChip(selected = selected == index, onClick = { onSelect(index) }, enabled = interactive,
                        label = { Text(t("Box ${index + 1}", "Kotak ${index + 1}")) })
                }
            }
        }
        if (selected != null && selected in boxes.indices && mode == RedactMode.Adjust) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(Triple("←", -.025f, 0f), Triple("↑", 0f, -.025f),
                    Triple("↓", 0f, .025f), Triple("→", .025f, 0f)).forEachIndexed { index, (glyph, x, y) ->
                    val label = when (index) {
                        0 -> t("Move left", "Geser kiri")
                        1 -> t("Move up", "Geser atas")
                        2 -> t("Move down", "Geser bawah")
                        else -> t("Move right", "Geser kanan")
                    }
                    TextButton(onClick = { onNudge(x, y) }, enabled = interactive, modifier = Modifier.semantics { contentDescription = label }) { Text(glyph) }
                }
                TextButton(onClick = { onScale(.8f) }, enabled = interactive) { Text(t("Smaller", "Perkecil")) }
                TextButton(onClick = { onScale(1.25f) }, enabled = interactive) { Text(t("Larger", "Perbesar")) }
                TextButton(onClick = onDelete, enabled = interactive) { Text(t("Remove", "Hapus")) }
            }
        }
    }
}

@Composable
private fun RedactCanvas(
    source: RedactSource,
    boxes: List<RedactBox>,
    selected: Int?,
    zoom: Float,
    pan: RedactPoint,
    mode: RedactMode,
    enabled: Boolean,
    onPan: (RedactPoint) -> Unit,
    onInteraction: (Boolean) -> Unit,
    onSelect: (Int?) -> Unit,
    onAdd: (RedactBox) -> Unit,
    onEdit: (Int, RedactBox) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap = source.bitmap
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val latestBoxes by rememberUpdatedState(boxes)
    val latestSelection by rememberUpdatedState(selected)
    val latestPan by rememberUpdatedState(pan)
    val latestOnPan by rememberUpdatedState(onPan)
    val latestOnInteraction by rememberUpdatedState(onInteraction)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnAdd by rememberUpdatedState(onAdd)
    val latestOnEdit by rememberUpdatedState(onEdit)
    var draft by remember(bitmap, mode) { mutableStateOf<RedactBox?>(null) }
    var draftIndex by remember(bitmap, mode) { mutableStateOf<Int?>(null) }
    val gesture = if (!enabled) Modifier else Modifier.pointerInput(bitmap, mode, zoom) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            val start = down.position
            val startPan = latestPan
            val transform = redactViewport(size.width, size.height, bitmap.width, bitmap.height, zoom, startPan)
                ?: return@awaitEachGesture
            val first = transform.normalize(start.x, start.y)
            val existing = latestBoxes
            val current = latestSelection?.takeIf { it in existing.indices }
            val handle = if (mode == RedactMode.Adjust && current != null)
                transform.handleAt(existing[current], start.x, start.y, 24.dp.toPx()) else null
            val touched = if (mode == RedactMode.Adjust && first != null)
                existing.indexOfLast { it.contains(first) }.takeIf { it >= 0 } else null
            val editIndex = if (handle != null) current else touched
            val initial = editIndex?.let(existing::get)
            if (mode == RedactMode.Draw && (first == null || existing.size >= REDACT_MAX_BOXES)) return@awaitEachGesture
            if (mode == RedactMode.Adjust) latestOnSelect(editIndex)
            if (mode == RedactMode.Adjust && initial == null) return@awaitEachGesture
            if (mode == RedactMode.Pan && zoom <= 1f) return@awaitEachGesture

            var moved = false
            var cancelled = false
            var finalBox: RedactBox? = null
            latestOnInteraction(true)
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } > 1) { cancelled = true; break }
                    val point = event.changes.firstOrNull { it.id == down.id }
                    if (point == null) { cancelled = true; break }
                    if (point.isConsumed) { cancelled = true; break }
                    val delta = point.position - start
                    if (delta.getDistance() >= viewConfiguration.touchSlop) moved = true
                    if (moved) {
                        if (mode == RedactMode.Pan) {
                            latestOnPan(transform.panBy(startPan, delta.x, delta.y))
                        } else {
                            val normalized = transform.normalize(point.position.x, point.position.y, clamp = true)
                            if (normalized != null) {
                                finalBox = when (mode) {
                                    RedactMode.Draw -> first?.let { RedactBox.from(it, normalized) }
                                    RedactMode.Adjust -> initial?.let { original ->
                                        if (handle != null) original.resizeTo(handle, normalized)
                                        else original.move(delta.x / transform.width, delta.y / transform.height)
                                    }
                                    RedactMode.Pan -> null
                                }
                                draft = finalBox
                                draftIndex = editIndex
                            }
                        }
                        point.consume()
                    }
                    if (!point.pressed) break
                }
                if (moved && !cancelled) finalBox?.let { final ->
                    if (mode == RedactMode.Draw) latestOnAdd(final)
                    else if (editIndex != null) latestOnEdit(editIndex, final)
                }
            } finally {
                draft = null
                draftIndex = null
                latestOnInteraction(false)
            }
        }
    }

    Canvas(modifier.clipToBounds().background(Color(0xff202124)).then(gesture)
        .semantics { contentDescription = if (enabled) t("Photo redaction preview. Use Add box and adjustment controls to edit without dragging.",
            "Pratinjau sensor foto. Gunakan Tambah kotak dan kontrol Atur tanpa menarik.") else t("Redacted photo preview", "Pratinjau foto tersensor") }) {
        val viewport = redactViewport(size.width.roundToInt(), size.height.roundToInt(),
            bitmap.width, bitmap.height, zoom, pan) ?: return@Canvas
        val x = viewport.left.toFloat()
        val y = viewport.top.toFloat()
        val w = viewport.width.toFloat()
        val h = viewport.height.toFloat()
        clipRect {
            // Transparent originals are flattened on white in both preview and PNG.
            drawRect(Color.White, Offset(x, y), Size(w, h))
            drawImage(image, dstOffset = IntOffset(viewport.left, viewport.top),
                dstSize = IntSize(viewport.width, viewport.height))
            val visibleBoxes = boxes.mapIndexed { index, box ->
                if (draftIndex == index) draft ?: box else box
            } + listOfNotNull(draft.takeIf { draftIndex == null })
            visibleBoxes.forEach { box ->
                val bounds = box.pixelBounds(bitmap.width, bitmap.height)
                val left = x + bounds.left * w / bitmap.width
                val top = y + bounds.top * h / bitmap.height
                val right = x + bounds.right * w / bitmap.width
                val bottom = y + bounds.bottom * h / bitmap.height
                drawRect(Color.Black, Offset(left, top), Size(right - left, bottom - top))
            }
            // Handles are UI only, never encoded. Borders are drawn over the opaque fill.
            selected?.let { index ->
                visibleBoxes.getOrNull(index)?.let { box ->
                    val a = viewport.screen(RedactPoint(box.left, box.top))
                    val b = viewport.screen(RedactPoint(box.right, box.bottom))
                    drawRect(Color.White, Offset(a.x, a.y), Size(b.x - a.x, b.y - a.y), style = Stroke(2.dp.toPx()))
                    RedactHandle.entries.forEach { handle ->
                        val corner = viewport.screen(RedactPoint(if (handle.left) box.left else box.right,
                            if (handle.top) box.top else box.bottom))
                        drawCircle(Color.Black, 7.dp.toPx(), Offset(corner.x, corner.y))
                        drawCircle(Color.White, 5.dp.toPx(), Offset(corner.x, corner.y))
                    }
                }
            }
        }
    }
}
