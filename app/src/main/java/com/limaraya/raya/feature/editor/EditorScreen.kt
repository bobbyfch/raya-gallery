package com.limaraya.raya.feature.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.FilmFilter
import com.limaraya.raya.data.FilmFilters
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.NormalizedCrop
import com.limaraya.raya.data.centeredCropForAspect
import com.limaraya.raya.data.clampCrop
import com.limaraya.raya.data.colorMatrixFor
import com.limaraya.raya.data.detectAiSource
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException

/**
 * Editor foto dasar non-destruktif: hasil selalu salinan baru di
 * Pictures/Raya, original tidak disentuh. Preview memakai bitmap
 * downsample; ekspor decode dimensi penuh (dibatasi 6000px sisi
 * terpanjang demi memori) lalu crop/rotate/flip/straighten, matriks
 * warna, vignette, grain, dan sharpen konvolusi diterapkan di bitmap.
 *
 * Metadata salinan jujur: GPS/EXIF kamera tidak diwarisi; bila sumber
 * terdeteksi AI, provenance-nya ditulis di deskripsi EXIF salinan
 * supaya edit tidak dipakai menghapus asal-usul.
 */
private data class EditorState(
    val adj: EditAdjustments = EditAdjustments(),
    val crop: NormalizedCrop = NormalizedCrop(0f, 0f, 1f, 1f),
    val aspect: Float? = null,
    val rotationQuarters: Int = 0,
    val flipped: Boolean = false,
    val straightenDeg: Float = 0f,
)

private enum class EditorTab { Adjust, Filters, Crop }

private val EditCanvas = Color(0xFF0F1116)
private val EditPanel = Color(0xFF1A1E26)
private val EditBorder = Color(0xFF343A49)
private val EditInk = Color(0xFFF2F4FA)
private val EditMuted = Color(0xFFB0B7C8)
private val EditBlue = Color(0xFFABC3FF)
private val EditBlueInk = Color(0xFF142857)

@Composable
fun EditorScreen(vm: RayaViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val item = vm.editorItem
    if (item == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val scope = rememberCoroutineScope()
    var state by remember(item.key) { mutableStateOf(EditorState()) }
    var committed by remember(item.key) { mutableStateOf(EditorState()) }
    var history by remember(item.key) { mutableStateOf<List<EditorState>>(emptyList()) }
    var redoStack by remember(item.key) { mutableStateOf<List<EditorState>>(emptyList()) }
    var showDiscard by remember { mutableStateOf(false) }
    val dirty = state != EditorState()
    var tab by remember { mutableStateOf(EditorTab.Adjust) }
    var comparing by remember(item.key) { mutableStateOf(false) }
    var holdingOriginal by remember(item.key) { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    fun commit(next: EditorState) {
        comparing = false
        if (next != committed) {
            history = (history + committed).takeLast(30)
            redoStack = emptyList()
            committed = next
        }
        state = next
    }
    fun requestBack() {
        if (dirty) showDiscard = true else onBack()
    }
    androidx.activity.compose.BackHandler { requestBack() }
    fun preview(next: EditorState) { comparing = false; state = next }

    var decodeAttempt by remember(item.key) { mutableStateOf(0) }
    val photo by produceState<EditorPhotoLoad>(EditorPhotoLoad.Loading, item.key, decodeAttempt) {
        value = EditorPhotoLoad.Loading
        value = withTimeoutOrNull(12_000) {
            withContext(Dispatchers.IO) {
                try {
                    EditorPhotoLoad.Ready(decodeEditorPhoto(context, item.uri, 1600))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: EditorPhotoException) {
                    EditorPhotoLoad.Failed(e.issue)
                } catch (_: Exception) {
                    EditorPhotoLoad.Failed(PhotoLoadIssue.Unsupported)
                }
            }
        } ?: EditorPhotoLoad.Failed(null)
    }
    val bitmap = (photo as? EditorPhotoLoad.Ready)?.bitmap

    BoxWithConstraints(Modifier.fillMaxSize().background(EditCanvas)) {
        val showOverflow = maxWidth >= 360.dp
        val sideBySide = (maxWidth >= 540.dp && maxWidth > maxHeight) || maxWidth >= 840.dp
        val controlsHeight = if (tab == EditorTab.Filters) {
            (maxHeight * 0.40f).coerceIn(252.dp, 308.dp)
        } else {
            (maxHeight * 0.34f).coerceIn(206.dp, 264.dp)
        }
        val previewPane: @Composable (Modifier) -> Unit = { pane ->
            Column(pane, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = bitmap
                    if (bmp == null) {
                        when (val load = photo) {
                            EditorPhotoLoad.Loading -> CircularProgressIndicator(Modifier.size(24.dp), color = EditBlue)
                            is EditorPhotoLoad.Failed -> Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    when (load.issue) {
                                        PhotoLoadIssue.Access -> t("Photo access lost", "Akses foto terputus")
                                        PhotoLoadIssue.Unsupported -> t("Can’t open this photo", "Foto ini tidak bisa dibuka")
                                        null -> t("Photo took too long to open", "Foto terlalu lama dibuka")
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EditInk,
                                )
                                TextButton(
                                    onClick = { decodeAttempt++ },
                                    colors = ButtonDefaults.textButtonColors(contentColor = EditBlue),
                                ) {
                                    Text(t("Retry", "Coba lagi"))
                                }
                            }
                            is EditorPhotoLoad.Ready -> Unit
                        }
                    } else {
                        EditorPreview(
                            bitmap = bmp,
                            state = if (comparing || holdingOriginal) EditorState() else state,
                            cropMode = tab == EditorTab.Crop && !(comparing || holdingOriginal),
                            onCropChange = { preview(state.copy(crop = it)) },
                            onCropCommit = { commit(state.copy(crop = it)) },
                            onCompare = { holdingOriginal = it },
                        )
                    }
                }
                if (bitmap != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            status ?: if (comparing || holdingOriginal) t("Original", "Asli") else "",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = EditMuted,
                        )
                        TextButton(
                            enabled = dirty && tab != EditorTab.Crop,
                            onClick = { comparing = !comparing },
                            colors = ButtonDefaults.textButtonColors(contentColor = EditBlue, disabledContentColor = EditMuted.copy(alpha = 0.48f)),
                        ) {
                            Text(if (comparing) t("Show edit", "Lihat hasil") else t("Compare", "Bandingkan"))
                        }
                    }
                }
            }
        }
        val toolsPane: @Composable (Modifier) -> Unit = { pane ->
            Surface(
                modifier = pane.padding(horizontal = if (sideBySide) 8.dp else 0.dp),
                shape = if (sideBySide) RoundedCornerShape(18.dp) else RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                color = EditPanel,
                contentColor = EditInk,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(top = 10.dp, bottom = 4.dp),
                    ) {
                        when (tab) {
                            EditorTab.Adjust -> AdjustPanel(
                                adj = state.adj,
                                onPreview = { preview(state.copy(adj = it)) },
                                onCommit = { commit(state.copy(adj = it)) },
                            )
                            EditorTab.Filters -> FiltersPanel(
                                bitmap = bitmap,
                                adj = state.adj,
                                onSelect = { filter ->
                                    commit(
                                        state.copy(
                                            adj = state.adj.copy(
                                                filterId = filter?.id,
                                                filterIntensity = 1f,
                                            ),
                                        ),
                                    )
                                },
                                onIntensityPreview = {
                                    preview(state.copy(adj = state.adj.copy(filterIntensity = it)))
                                },
                                onIntensityCommit = {
                                    commit(state.copy(adj = state.adj.copy(filterIntensity = it)))
                                },
                            )
                            EditorTab.Crop -> CropPanel(
                                state = state,
                                imageAspect = bitmap?.let { it.width.toFloat() / it.height } ?: 1f,
                                onCommit = { commit(it) },
                                onPreview = { preview(it) },
                            )
                        }
                    }
                    HorizontalDivider(color = EditBorder)
                    EditorDock(tab = tab, onSelect = {
                        comparing = false
                        holdingOriginal = false
                        tab = it
                    })
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { requestBack() }) {
                    RayaIcon(R.drawable.ic_close, contentDescription = t("Close editor", "Tutup editor"), tint = EditInk)
                }
                Text(
                    t("Edit", "Edit"),
                    color = EditInk,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    enabled = history.isNotEmpty(),
                    onClick = {
                        comparing = false
                        redoStack = redoStack + committed
                        committed = history.last()
                        state = committed
                        history = history.dropLast(1)
                    },
                ) {
                    RayaIcon(R.drawable.ic_undo, contentDescription = t("Undo", "Urungkan"), tint = if (history.isEmpty()) EditMuted.copy(alpha = 0.4f) else EditInk)
                }
                IconButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        comparing = false
                        history = (history + committed).takeLast(30)
                        committed = redoStack.last()
                        state = committed
                        redoStack = redoStack.dropLast(1)
                    },
                ) {
                    RayaIcon(R.drawable.ic_redo, contentDescription = t("Redo", "Ulangi"), tint = if (redoStack.isEmpty()) EditMuted.copy(alpha = 0.4f) else EditInk)
                }
                if (showOverflow) Box {
                    IconButton(onClick = { showMore = true }) {
                        RayaIcon(R.drawable.ic_more_vert, contentDescription = t("More edit options", "Opsi edit lain"), tint = EditInk)
                    }
                    DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                        DropdownMenuItem(
                            text = { Text(t("Reset all edits", "Atur ulang semua editan")) },
                            enabled = dirty,
                            onClick = { showMore = false; commit(EditorState()) },
                        )
                    }
                }
                Button(
                    enabled = bitmap != null && !saving,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditBlue,
                        contentColor = EditBlueInk,
                        disabledContainerColor = EditBorder,
                        disabledContentColor = EditMuted,
                    ),
                    onClick = {
                        saving = true
                        status = null
                        val snapshot = state
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { saveEdited(context, item, snapshot) }
                            }
                            saving = false
                            if (result.isSuccess) {
                                vm.reload()
                                status = t(
                                    "Copy saved to Pictures/Raya.",
                                    "Salinan tersimpan di Pictures/Raya.",
                                )
                            } else {
                                status = t(
                                    "Couldn’t save the copy.",
                                    "Salinan gagal disimpan.",
                                )
                            }
                        }
                    },
                ) {
                    Text(if (saving) t("Saving…", "Menyimpan…") else t("Save copy", "Simpan salinan"), maxLines = 1)
                }
            }

            if (bitmap == null) {
                previewPane(Modifier.weight(1f).fillMaxWidth())
            } else if (sideBySide) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    previewPane(Modifier.weight(1f).fillMaxHeight())
                    toolsPane(Modifier.widthIn(max = 400.dp).weight(0.8f).fillMaxHeight().padding(bottom = 8.dp))
                }
            } else {
                previewPane(Modifier.weight(1f).fillMaxWidth())
                toolsPane(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth()
                        .height(controlsHeight).align(Alignment.CenterHorizontally),
                )
            }
        }
    }
    if (showDiscard) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text(t("Discard edits?", "Buang editan?")) },
            text = {
                Text(
                    t(
                        "Your original stays unchanged.",
                        "Foto asli tetap utuh.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { showDiscard = false; onBack() }) {
                    Text(t("Discard", "Buang"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) {
                    Text(t("Keep editing", "Lanjut edit"))
                }
            },
        )
    }
}

@Composable
private fun EditorDock(tab: EditorTab, onSelect: (EditorTab) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 8.dp)) {
        listOf(
            Triple(EditorTab.Adjust, R.drawable.ic_tune, t("Adjust", "Setel")),
            Triple(EditorTab.Filters, R.drawable.ic_sparkles_editor, t("Looks", "Filter")),
            Triple(EditorTab.Crop, R.drawable.ic_crop_editor, t("Crop", "Potong")),
        ).forEach { (value, icon, label) ->
            val selected = value == tab
            Column(
                Modifier.weight(1f).height(57.dp)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(value) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                RayaIcon(icon, contentDescription = null, tint = if (selected) EditBlue else EditMuted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(3.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) EditBlue else EditMuted,
                )
            }
        }
    }
}

@Composable
private fun ToolUnderline(label: String, selected: Boolean, modified: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.height(48.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            if (modified) "$label •" else label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) EditBlue else EditMuted,
        )
        Spacer(Modifier.height(4.dp))
        Box(Modifier.width(14.dp).height(2.dp).background(if (selected) EditBlue else Color.Transparent))
    }
}

@Composable
private fun EditorPreview(
    bitmap: Bitmap,
    state: EditorState,
    cropMode: Boolean,
    onCropChange: (NormalizedCrop) -> Unit,
    onCropCommit: (NormalizedCrop) -> Unit,
    onCompare: (Boolean) -> Unit,
) {
    val rotated = state.rotationQuarters % 2 != 0
    val cropAspect = (state.crop.width * bitmap.width) /
        max(1f, state.crop.height * bitmap.height)
    val displayAspect = if (rotated) 1f / cropAspect else cropAspect
    val matrix = remember(state.adj) { colorMatrixFor(state.adj) }
    val currentCrop by rememberUpdatedState(state.crop)
    val currentRotation by rememberUpdatedState(state.rotationQuarters)
    val currentFlip by rememberUpdatedState(state.flipped)
    val currentOnCropChange by rememberUpdatedState(onCropChange)
    val currentOnCropCommit by rememberUpdatedState(onCropCommit)
    val currentOnCompare by rememberUpdatedState(onCompare)
    val grainSeed = remember(bitmap) { Random(bitmap.width * 31 + bitmap.height) }
    val grainPoints = remember(bitmap) {
        List(900) { Offset(grainSeed.nextFloat(), grainSeed.nextFloat()) }
    }
    Box(
        Modifier
            .aspectRatio(displayAspect.coerceIn(0.01f, 100f))
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black)
            .pointerInput(cropMode) {
                if (cropMode) {
                    awaitEachGesture {
                        awaitFirstDown()
                        var crop = currentCrop
                        val initialCrop = crop
                        var changed = false
                        var canceled = false
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.any { it.isConsumed }) {
                                canceled = true
                                break
                            }
                            val pan = event.calculatePan()
                            val zoom = event.calculateZoom().takeIf { it > 0f } ?: 1f
                            if ((pan != Offset.Zero || zoom != 1f) && size.width > 0 && size.height > 0) {
                                val lower = max(0.04f / crop.width, 0.04f / crop.height).coerceAtMost(1f)
                                val upper = min(1f / crop.width, 1f / crop.height).coerceAtLeast(lower)
                                val scale = (1f / zoom).coerceIn(lower, upper)
                                val newW = crop.width * scale
                                val newH = crop.height * scale
                                val px = pan.x / size.width
                                val py = pan.y / size.height
                                val (dx, dy) = when (currentRotation) {
                                    1 -> py to -px
                                    2 -> -px to -py
                                    3 -> -py to px
                                    else -> px to py
                                }
                                val cx = (crop.left + crop.right) / 2f -
                                    dx * (if (currentFlip) -1f else 1f) * crop.width
                                val cy = (crop.top + crop.bottom) / 2f - dy * crop.height
                                crop = clampCrop(
                                    NormalizedCrop(cx - newW / 2f, cy - newH / 2f, cx + newW / 2f, cy + newH / 2f),
                                    minSize = 0.01f,
                                )
                                changed = changed || crop != initialCrop
                                currentOnCropChange(crop)
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (changed && !canceled) currentOnCropCommit(crop)
                        else if (changed) currentOnCropChange(initialCrop)
                    }
                } else {
                    detectTapGestures(
                        onPress = {
                            currentOnCompare(true)
                            try {
                                tryAwaitRelease()
                            } finally {
                                currentOnCompare(false)
                            }
                        },
                    )
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val src = Rect(
                (state.crop.left * bitmap.width).roundToInt(),
                (state.crop.top * bitmap.height).roundToInt(),
                (state.crop.right * bitmap.width).roundToInt(),
                (state.crop.bottom * bitmap.height).roundToInt(),
            )
            val straightenScale = editorStraightenCover(
                src.width().coerceAtLeast(1).toFloat(),
                src.height().coerceAtLeast(1).toFloat(),
                state.straightenDeg,
            )
            with(drawContext.canvas) {
                save()
                translate(size.width / 2f, size.height / 2f)
                rotate(state.rotationQuarters * 90f + state.straightenDeg)
                scale(
                    (if (state.flipped) -1f else 1f) * straightenScale,
                    straightenScale,
                )
                val w = if (rotated) size.height else size.width
                val h = if (rotated) size.width else size.height
                drawImage(
                    image = bitmap.asImageBitmap(),
                    srcOffset = androidx.compose.ui.unit.IntOffset(src.left, src.top),
                    srcSize = androidx.compose.ui.unit.IntSize(
                        max(1, src.width()), max(1, src.height()),
                    ),
                    dstOffset = androidx.compose.ui.unit.IntOffset(
                        (-w / 2f).roundToInt(), (-h / 2f).roundToInt(),
                    ),
                    dstSize = androidx.compose.ui.unit.IntSize(
                        w.roundToInt(), h.roundToInt(),
                    ),
                    colorFilter = ColorFilter.colorMatrix(
                        androidx.compose.ui.graphics.ColorMatrix(matrix),
                    ),
                )
                restore()
            }
            // Vignette
            val vignette = max(
                state.adj.vignette,
                (FilmFilters.byId(state.adj.filterId)?.vignette ?: 0f) *
                    state.adj.filterIntensity,
            )
            if (vignette > 0.01f) {
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.55f * vignette),
                        ),
                        center = center,
                        radius = max(size.width, size.height) * 0.72f,
                    ),
                )
            }
            // Grain deterministik
            val grain = max(
                state.adj.grain,
                (FilmFilters.byId(state.adj.filterId)?.grain ?: 0f) *
                    state.adj.filterIntensity,
            )
            if (grain > 0.01f) {
                grainPoints.forEachIndexed { index, point ->
                    drawCircle(
                        color = if (index % 2 == 0) {
                            Color.White.copy(alpha = 0.16f * grain)
                        } else {
                            Color.Black.copy(alpha = 0.16f * grain)
                        },
                        radius = 1.1f,
                        center = Offset(point.x * size.width, point.y * size.height),
                    )
                }
            }
            if (cropMode) {
                val thirdW = size.width / 3f
                val thirdH = size.height / 3f
                for (i in 1..2) {
                    drawLine(
                        Color.White.copy(alpha = 0.55f),
                        Offset(thirdW * i, 0f), Offset(thirdW * i, size.height),
                        strokeWidth = 1f,
                    )
                    drawLine(
                        Color.White.copy(alpha = 0.55f),
                        Offset(0f, thirdH * i), Offset(size.width, thirdH * i),
                        strokeWidth = 1f,
                    )
                }
                drawRect(
                    Color.White.copy(alpha = 0.8f),
                    style = Stroke(width = 2f),
                )
            }
        }
    }
}

@Composable
private fun AdjustSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onPreview: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    valueText: (Float) -> String = { "${(it * 100).roundToInt()}%" },
) {
    var dragValue by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) dragValue = value }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(0.82f), style = MaterialTheme.typography.bodyMedium, color = EditInk)
        Slider(
            value = dragValue,
            onValueChange = {
                dragging = true
                dragValue = it
                onPreview(it)
            },
            onValueChangeFinished = {
                dragging = false
                onCommit(dragValue)
            },
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = EditBlue, activeTrackColor = EditBlue, inactiveTrackColor = EditBorder),
            modifier = Modifier.weight(1f),
        )
        Text(
            valueText(dragValue),
            Modifier.padding(start = 6.dp).width(44.dp),
            style = MaterialTheme.typography.bodySmall,
            color = EditMuted,
        )
    }
}

@Composable
private fun AdjustPanel(
    adj: EditAdjustments,
    onPreview: (EditAdjustments) -> Unit,
    onCommit: (EditAdjustments) -> Unit,
) {
    val rows: List<Triple<String, Float, (EditAdjustments, Float) -> EditAdjustments>> =
        listOf(
            Triple(t("Brightness", "Kecerahan"), adj.brightness) { a, v -> a.copy(brightness = v) },
            Triple(t("Contrast", "Kontras"), adj.contrast) { a, v -> a.copy(contrast = v) },
            Triple(t("Saturation", "Saturasi"), adj.saturation) { a, v -> a.copy(saturation = v) },
            Triple(t("Warmth", "Kehangatan"), adj.warmth) { a, v -> a.copy(warmth = v) },
            Triple(t("Tint", "Tint"), adj.tint) { a, v -> a.copy(tint = v) },
            Triple(t("Highlights", "Highlight"), adj.highlights) { a, v -> a.copy(highlights = v) },
            Triple(t("Shadows", "Bayangan"), adj.shadows) { a, v -> a.copy(shadows = v) },
            Triple(t("Sharpness", "Ketajaman"), adj.sharpness) { a, v -> a.copy(sharpness = v) },
            Triple(t("Fade", "Pudar"), adj.fade) { a, v -> a.copy(fade = v) },
            Triple("Vignette", adj.vignette) { a, v -> a.copy(vignette = v) },
            Triple("Grain", adj.grain) { a, v -> a.copy(grain = v) },
        )
    var active by remember { mutableIntStateOf(0) }
    val (label, value, update) = rows[active.coerceIn(0, rows.lastIndex)]
    val unitRange = label == "Vignette" || label == "Grain" ||
        label == t("Fade", "Pudar")
    LazyRow(
        Modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        items(rows.indices.toList()) { index ->
            val (name, v) = rows[index]
            ToolUnderline(name, selected = index == active, modified = v != 0f) { active = index }
        }
    }
    Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "${(value * 100).roundToInt()}",
            style = MaterialTheme.typography.titleMedium,
            color = EditBlue,
        )
        TextButton(
            enabled = value != 0f,
            onClick = { onCommit(update(adj, 0f)) },
        ) { Text(t("Reset", "Reset"), color = if (value != 0f) EditBlue else EditMuted.copy(alpha = 0.48f)) }
    }
    var dragValue by remember(active) { mutableFloatStateOf(value) }
    var dragging by remember(active) { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) dragValue = value }
    Slider(
        value = dragValue,
        onValueChange = { v ->
            dragging = true
            dragValue = if (!unitRange && abs(v) < 0.03f) 0f else v
            onPreview(update(adj, dragValue))
        },
        onValueChangeFinished = {
            dragging = false
            onCommit(update(adj, dragValue))
        },
        valueRange = if (unitRange) 0f..1f else -1f..1f,
        colors = SliderDefaults.colors(thumbColor = EditBlue, activeTrackColor = EditBlue, inactiveTrackColor = EditBorder),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(48.dp),
    )
}

@Composable
private fun FiltersPanel(
    bitmap: Bitmap?,
    adj: EditAdjustments,
    onSelect: (FilmFilter?) -> Unit,
    onIntensityPreview: (Float) -> Unit,
    onIntensityCommit: (Float) -> Unit,
) {
    val defaultFamily = t("Curated", "Pilihan")
    val legacyFamily = t("Archive", "Arsip")
    val groups = remember(defaultFamily, legacyFamily) {
        listOf(defaultFamily) + FilmFilters.editorFamilies + legacyFamily
    }
    val selectedFilter = FilmFilters.byId(adj.filterId)
    var family by remember(groups) {
        val selectedFamily = selectedFilter?.family
        mutableStateOf(
            when {
                selectedFamily == null -> defaultFamily
                FilmFilters.isLegacyFamily(selectedFamily) -> legacyFamily
                selectedFamily in groups -> selectedFamily
                else -> defaultFamily
            },
        )
    }
    var familyMenu by remember { mutableStateOf(false) }
    val activeIndex = groups.indexOf(family).coerceAtLeast(0)
    val prints = remember(family, groups) {
        when (family) {
            defaultFamily -> FilmFilters.curatedIds.mapNotNull(FilmFilters::byId)
            legacyFamily -> FilmFilters.all.filter { FilmFilters.isLegacyFamily(it.family) }
            else -> FilmFilters.byFamily(family)
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            TextButton(
                onClick = { familyMenu = true },
                colors = ButtonDefaults.textButtonColors(contentColor = EditBlue),
            ) {
                Text(family, maxLines = 1, overflow = TextOverflow.Ellipsis)
                RayaIcon(R.drawable.ic_keyboard_arrow_down, null, Modifier.size(18.dp), EditBlue)
            }
            DropdownMenu(expanded = familyMenu, onDismissRequest = { familyMenu = false }) {
                groups.forEach { group ->
                    DropdownMenuItem(
                        text = { Text(group) },
                        onClick = { family = group; familyMenu = false },
                    )
                }
            }
        }
        Text(
            "${activeIndex + 1} / ${groups.size}",
            style = MaterialTheme.typography.labelMedium,
            color = EditMuted,
        )
        IconButton(enabled = activeIndex > 0, onClick = { family = groups[activeIndex - 1] }) {
            RayaIcon(
                R.drawable.ic_arrow_back,
                contentDescription = t("Previous looks group", "Grup filter sebelumnya"),
                tint = if (activeIndex > 0) EditInk else EditMuted.copy(alpha = 0.48f),
            )
        }
        IconButton(enabled = activeIndex < groups.lastIndex, onClick = { family = groups[activeIndex + 1] }) {
            RayaIcon(
                R.drawable.ic_arrow_back,
                contentDescription = t("Next looks group", "Grup filter berikutnya"),
                modifier = Modifier.graphicsLayer { rotationZ = 180f },
                tint = if (activeIndex < groups.lastIndex) EditInk else EditMuted.copy(alpha = 0.48f),
            )
        }
    }
    androidx.compose.runtime.key(family) {
        LazyRow(
            Modifier.fillMaxWidth().selectableGroup(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "original") {
                FilterThumb(bitmap, null, adj.filterId == null, t("Original", "Asli")) { onSelect(null) }
            }
            items(prints, key = { it.id }) { filter ->
                FilterThumb(bitmap, filter, adj.filterId == filter.id, filter.name) { onSelect(filter) }
            }
        }
    }
    if (selectedFilter != null) {
        AdjustSlider(
            label = t("Strength", "Intensitas"),
            value = adj.filterIntensity,
            range = 0f..1f,
            onPreview = onIntensityPreview,
            onCommit = onIntensityCommit,
        )
    }
}

@Composable
private fun FilterThumb(
    bitmap: Bitmap?,
    filter: FilmFilter?,
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val corner = RoundedCornerShape(8.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(72.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Box(
            Modifier.fillMaxWidth().height(68.dp).clip(corner).background(EditBorder),
        ) {
            if (bitmap != null) {
                val matrix = remember(filter?.id) {
                    colorMatrixFor(EditAdjustments(filterId = filter?.id, filterIntensity = 1f))
                }
                Canvas(Modifier.fillMaxSize()) {
                    val side = min(bitmap.width, bitmap.height)
                    drawImage(
                        image = bitmap.asImageBitmap(),
                        srcOffset = androidx.compose.ui.unit.IntOffset(
                            (bitmap.width - side) / 2, (bitmap.height - side) / 2,
                        ),
                        srcSize = androidx.compose.ui.unit.IntSize(side, side),
                        dstSize = androidx.compose.ui.unit.IntSize(
                            size.width.roundToInt(), size.height.roundToInt(),
                        ),
                        colorFilter = ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(matrix)),
                    )
                }
            }
            if (selected) {
                Box(Modifier.fillMaxSize().border(2.dp, EditBlue, corner))
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(4.dp).size(16.dp)
                        .clip(RoundedCornerShape(50)).background(EditBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    RayaIcon(R.drawable.ic_check, null, Modifier.size(12.dp), EditBlueInk)
                }
            }
        }
        Text(
            label,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) EditBlue else EditMuted,
        )
    }
}

@Composable
private fun CropPanel(
    state: EditorState,
    imageAspect: Float,
    onCommit: (EditorState) -> Unit,
    onPreview: (EditorState) -> Unit,
) {
    val options: List<Pair<String, Float?>> = listOf(
        t("Free", "Bebas") to null,
        "1:1" to 1f,
        "4:5" to (4f / 5f),
        "3:2" to (3f / 2f),
        "16:9" to (16f / 9f),
        t("Original", "Asli") to imageAspect,
    ).distinctBy { it.second }
    LazyRow(
        Modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(options) { (label, aspect) ->
            ToolUnderline(label, selected = state.aspect == aspect) {
                onCommit(state.copy(aspect = aspect, crop = centeredCropForAspect(imageAspect, aspect)))
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val textColors = ButtonDefaults.textButtonColors(contentColor = EditBlue)
        TextButton(
            colors = textColors,
            onClick = { onCommit(state.copy(rotationQuarters = (state.rotationQuarters + 1) % 4)) },
        ) { Text(t("Rotate 90°", "Putar 90°")) }
        TextButton(colors = textColors, onClick = { onCommit(state.copy(flipped = !state.flipped)) }) {
            Text(t("Flip", "Balik"))
        }
        TextButton(colors = textColors, onClick = {
            onCommit(
                state.copy(
                    crop = NormalizedCrop(0f, 0f, 1f, 1f),
                    aspect = null,
                    rotationQuarters = 0,
                    flipped = false,
                    straightenDeg = 0f,
                ),
            )
        }) { Text(t("Reset crop", "Reset potong")) }
    }
    AdjustSlider(
        label = t("Straighten", "Luruskan"),
        value = state.straightenDeg / 15f,
        range = -1f..1f,
        valueText = { "${(it * 15f).roundToInt()}°" },
        onPreview = { onPreview(state.copy(straightenDeg = it * 15f)) },
        onCommit = { onCommit(state.copy(straightenDeg = it * 15f)) },
    )
}

private sealed interface EditorPhotoLoad {
    data object Loading : EditorPhotoLoad
    data class Ready(val bitmap: Bitmap) : EditorPhotoLoad
    data class Failed(val issue: PhotoLoadIssue?) : EditorPhotoLoad
}

private fun saveEdited(context: Context, item: MediaItem, state: EditorState): String {
    val source = decodeEditorPhoto(
        context, item.uri, editorExportLimit(Runtime.getRuntime().maxMemory()),
    )
    val cropRect = Rect(
        (state.crop.left * source.width).roundToInt().coerceIn(0, source.width - 1),
        (state.crop.top * source.height).roundToInt().coerceIn(0, source.height - 1),
        (state.crop.right * source.width).roundToInt().coerceIn(1, source.width),
        (state.crop.bottom * source.height).roundToInt().coerceIn(1, source.height),
    )
    val width = cropRect.width().coerceAtLeast(1)
    val height = cropRect.height().coerceAtLeast(1)
    val rotated = state.rotationQuarters % 2 != 0
    val out = Bitmap.createBitmap(
        if (rotated) height else width,
        if (rotated) width else height,
        Bitmap.Config.ARGB_8888,
    )
    try {
        val canvas = AndroidCanvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(colorMatrixFor(state.adj)))
        }
        val zoom = editorStraightenCover(width.toFloat(), height.toFloat(), state.straightenDeg)
        canvas.save()
        try {
            canvas.drawColor(android.graphics.Color.BLACK)
            canvas.translate(out.width / 2f, out.height / 2f)
            canvas.rotate(state.rotationQuarters * 90f + state.straightenDeg)
            canvas.scale((if (state.flipped) -1f else 1f) * zoom, zoom)
            canvas.drawBitmap(
                source,
                cropRect,
                RectF(-width / 2f, -height / 2f, width / 2f, height / 2f),
                paint,
            )
        } finally {
            canvas.restore()
            source.recycle()
        }
        val filter = FilmFilters.byId(state.adj.filterId)
        val vignette = max(
            state.adj.vignette,
            (filter?.vignette ?: 0f) * state.adj.filterIntensity,
        )
        if (vignette > 0.01f) {
            val radius = max(out.width, out.height) * 0.72f
            val gradient = android.graphics.RadialGradient(
                out.width / 2f, out.height / 2f, radius,
                intArrayOf(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.argb(
                        (140 * vignette).roundToInt(), 0, 0, 0,
                    ),
                ),
                floatArrayOf(0.55f, 1f),
                android.graphics.Shader.TileMode.CLAMP,
            )
            canvas.drawRect(
                RectF(0f, 0f, out.width.toFloat(), out.height.toFloat()),
                Paint().apply { shader = gradient },
            )
        }
        val grain = max(
            state.adj.grain,
            (filter?.grain ?: 0f) * state.adj.filterIntensity,
        )
        if (grain > 0.01f) {
            val random = Random(out.width * 31 + out.height)
            val grainPaint = Paint().apply { style = Paint.Style.FILL }
            val dots = (out.width.toLong() * out.height / 900).toInt().coerceIn(2000, 60000)
            repeat(dots) {
                val alpha = (42 * grain * random.nextFloat()).roundToInt()
                grainPaint.color = if (random.nextBoolean()) {
                    android.graphics.Color.argb(alpha, 255, 255, 255)
                } else {
                    android.graphics.Color.argb(alpha, 0, 0, 0)
                }
                canvas.drawCircle(
                    random.nextFloat() * out.width,
                    random.nextFloat() * out.height,
                    max(1f, out.width / 900f),
                    grainPaint,
                )
            }
        }
        if (abs(state.adj.sharpness) > 0.01f) sharpenInPlace(out, state.adj.sharpness)

        val name = "raya-edit-${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Raya")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("MediaStore insert failed")
        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!out.compress(Bitmap.CompressFormat.JPEG, 95, stream)) {
                    error("JPEG encode failed")
                }
            } ?: error("cannot open output")
            // Provenance jujur: tanpa GPS/EXIF kamera warisan; sumber AI
            // dicatat di deskripsi supaya tidak terhapus diam-diam.
            val aiName = runCatching {
                resolver.openInputStream(item.uri)?.use { input ->
                    val header = ByteArray(256 * 1024)
                    var total = 0
                    while (total < header.size) {
                        val read = input.read(header, total, header.size - total)
                        if (read <= 0) break
                        total += read
                    }
                    detectAiSource(header, total)?.displayName
                }
            }.getOrNull()
            runCatching {
                resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                    val exif = ExifInterface(pfd.fileDescriptor)
                    exif.setAttribute(
                        ExifInterface.TAG_SOFTWARE, "Raya Gallery",
                    )
                    exif.setAttribute(
                        ExifInterface.TAG_IMAGE_DESCRIPTION,
                        if (aiName != null) {
                            "Edited copy. Original was AI-generated ($aiName)."
                        } else {
                            "Edited copy made with Raya Gallery."
                        },
                    )
                    exif.saveAttributes()
                }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        return name
    } finally {
        if (!source.isRecycled) source.recycle()
        out.recycle()
    }
}

/** Keep just three original rows and one output row, regardless of photo height. */
private fun sharpenInPlace(src: Bitmap, amount: Float) {
    val width = src.width
    val height = src.height
    if (width < 3 || height < 3) return
    var previous = IntArray(width)
    var current = IntArray(width)
    var next = IntArray(width)
    val result = IntArray(width)
    src.getPixels(previous, 0, width, 0, 0, width, 1)
    src.getPixels(current, 0, width, 0, 1, width, 1)
    src.getPixels(next, 0, width, 0, 2, width, 1)
    val k = amount * 1.2f
    val shifts = intArrayOf(16, 8, 0)
    for (y in 1 until height - 1) {
        result[0] = current[0]
        result[width - 1] = current[width - 1]
        for (x in 1 until width - 1) {
            val center = current[x]
            var pixel = center and 0xFF000000.toInt()
            for (shift in shifts) {
                val redGreenOrBlue = (center ushr shift) and 0xFF
                val mean = (
                    ((previous[x] ushr shift) and 0xFF) +
                    ((next[x] ushr shift) and 0xFF) +
                    ((current[x - 1] ushr shift) and 0xFF) +
                    ((current[x + 1] ushr shift) and 0xFF)
                ) / 4f
                val sharpened = (redGreenOrBlue + (redGreenOrBlue - mean) * k)
                    .roundToInt().coerceIn(0, 255)
                pixel = pixel or (sharpened shl shift)
            }
            result[x] = pixel
        }
        src.setPixels(result, 0, width, 0, y, width, 1)
        val spare = previous
        previous = current
        current = next
        next = spare
        if (y + 2 < height) src.getPixels(next, 0, width, 0, y + 2, width, 1)
    }
}
