package com.limaraya.raya.feature.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var comparing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    fun commit(next: EditorState) {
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
    fun preview(next: EditorState) { state = next }

    val bitmap by produceState<Bitmap?>(null, item.key) {
        value = withContext(Dispatchers.IO) { decodeOriented(context, item, 1600) }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sideBySide = maxWidth >= 540.dp && maxWidth > maxHeight
        val controlsHeight = (maxHeight * 0.38f).coerceIn(160.dp, 280.dp)
        val previewPane: @Composable (Modifier) -> Unit = { pane ->
            Column(pane, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = bitmap
                    if (bmp == null) {
                        CircularProgressIndicator()
                    } else {
                        EditorPreview(
                            bitmap = bmp,
                            state = if (comparing) EditorState() else state,
                            cropMode = tab == EditorTab.Crop,
                            onCropChange = { preview(state.copy(crop = it)) },
                            onCropCommit = { commit(state.copy(crop = it)) },
                            onCompare = { comparing = it },
                        )
                    }
                }
                Text(
                    if (comparing) {
                        t("Original", "Asli")
                    } else {
                        t("Hold to see original", "Tahan untuk lihat versi asli")
                    },
                    Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                status?.let {
                    Text(
                        it,
                        Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        val toolsPane: @Composable (Modifier) -> Unit = { pane ->
            Column(pane) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        EditorTab.Adjust to t("Adjust", "Setel"),
                        EditorTab.Filters to t("Filters", "Filter"),
                        EditorTab.Crop to t("Crop", "Potong"),
                    ).forEach { (value, label) ->
                        FilterChip(
                            modifier = Modifier.weight(1f),
                            selected = tab == value,
                            onClick = { tab = value },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                    IconButton(enabled = dirty, onClick = { commit(EditorState()) }) {
                        RayaIcon(R.drawable.ic_history, contentDescription = t("Reset edits", "Atur ulang editan"))
                    }
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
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
                                            grain = filter?.grain ?: state.adj.grain,
                                            vignette = filter?.vignette ?: state.adj.vignette,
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
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 10.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { requestBack() }) {
                    RayaIcon(R.drawable.ic_arrow_back, contentDescription = t("Back", "Kembali"))
                }
                Text(
                    t("Edit photo", "Edit foto"),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    enabled = history.isNotEmpty(),
                    onClick = {
                        redoStack = redoStack + committed
                        committed = history.last()
                        state = committed
                        history = history.dropLast(1)
                    },
                ) {
                    RayaIcon(R.drawable.ic_undo, contentDescription = t("Undo", "Urungkan"))
                }
                IconButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        history = (history + committed).takeLast(30)
                        committed = redoStack.last()
                        state = committed
                        redoStack = redoStack.dropLast(1)
                    },
                ) {
                    RayaIcon(R.drawable.ic_redo, contentDescription = t("Redo", "Ulangi"))
                }
                Button(
                    enabled = bitmap != null && !saving,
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
                    Text(if (saving) t("Saving…", "Menyimpan…") else t("Save copy", "Simpan"))
                }
            }

            if (sideBySide) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    previewPane(Modifier.weight(1f).fillMaxHeight())
                    toolsPane(Modifier.widthIn(max = 440.dp).weight(1f).fillMaxHeight())
                }
            } else {
                previewPane(Modifier.weight(1f).fillMaxWidth())
                toolsPane(Modifier.widthIn(max = 640.dp).fillMaxWidth().height(controlsHeight).align(Alignment.CenterHorizontally))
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
    val grainSeed = remember(bitmap) { Random(bitmap.width * 31 + bitmap.height) }
    val grainPoints = remember(bitmap) {
        List(900) { Offset(grainSeed.nextFloat(), grainSeed.nextFloat()) }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(displayAspect.coerceIn(0.4f, 2.6f))
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black)
            .pointerInput(cropMode) {
                if (cropMode) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val crop = state.crop
                        val scale = if (zoom == 0f) 1f else 1f / zoom
                        val newW = (crop.width * scale).coerceIn(0.12f, 1f)
                        val newH = (crop.height * scale).coerceIn(0.12f, 1f)
                        val cx = (crop.left + crop.right) / 2f -
                            pan.x / size.width * crop.width
                        val cy = (crop.top + crop.bottom) / 2f -
                            pan.y / size.height * crop.height
                        onCropChange(
                            clampCrop(
                                NormalizedCrop(
                                    cx - newW / 2f, cy - newH / 2f,
                                    cx + newW / 2f, cy + newH / 2f,
                                ),
                            ),
                        )
                    }
                } else {
                    detectTapGestures(
                        onPress = {
                            onCompare(true)
                            tryAwaitRelease()
                            onCompare(false)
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
            val straightenScale = 1f + abs(sin(Math.toRadians(state.straightenDeg.toDouble()))).toFloat() * 0.6f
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
    LaunchedEffect(cropMode) {
        if (!cropMode) onCropCommit(state.crop)
    }
}

@Composable
private fun AdjustSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onPreview: (Float) -> Unit,
    onCommit: (Float) -> Unit,
) {
    var dragValue by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) dragValue = value }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(0.82f), style = MaterialTheme.typography.bodyMedium)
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
            modifier = Modifier.weight(1f),
        )
        Text(
            "${(dragValue * 100).roundToInt()}",
            Modifier.width(36.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AdjustPanel(
    adj: EditAdjustments,
    onPreview: (EditAdjustments) -> Unit,
    onCommit: (EditAdjustments) -> Unit,
) {
    // Satu alat aktif + satu slider besar (pola Snapseed/Lightroom),
    // bukan dinding slider. Titik di chip = alat sudah diubah.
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
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEachIndexed { index, (name, v, _) ->
            FilterChip(
                selected = index == active,
                onClick = { active = index },
                label = { Text(if (v != 0f) "$name •" else name) },
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "${(value * 100).roundToInt()}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        TextButton(
            enabled = value != 0f,
            onClick = { onCommit(update(adj, 0f)) },
        ) { Text(t("Reset", "Atur ulang")) }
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
        modifier = Modifier.fillMaxWidth().height(48.dp),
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
    var family by remember {
        mutableStateOf(
            FilmFilters.byId(adj.filterId)?.family ?: FilmFilters.families.first(),
        )
    }
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilmFilters.families.forEach { fam ->
            FilterChip(
                selected = family == fam,
                onClick = { family = fam },
                label = { Text(fam) },
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilterThumb(
            bitmap = bitmap,
            filter = null,
            selected = adj.filterId == null,
            label = t("Original", "Asli"),
        ) { onSelect(null) }
        FilmFilters.byFamily(family).forEach { filter ->
            FilterThumb(
                bitmap = bitmap,
                filter = filter,
                selected = adj.filterId == filter.id,
                label = filter.name,
            ) { onSelect(filter) }
        }
    }
    val selected = FilmFilters.byId(adj.filterId)
    if (selected != null) {
        Spacer(Modifier.height(10.dp))
        AdjustSlider(
            label = t("Intensity", "Intensitas"),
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(76.dp),
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onClick),
        ) {
            if (bitmap != null) {
                val matrix = remember(filter?.id) {
                    colorMatrixFor(
                        EditAdjustments(filterId = filter?.id, filterIntensity = 1f),
                    )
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
                        colorFilter = ColorFilter.colorMatrix(
                            androidx.compose.ui.graphics.ColorMatrix(matrix),
                        ),
                    )
                }
            }
            if (selected) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Transparent)
                        .padding(2.dp),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRoundRect(
                            color = Color.White,
                            style = Stroke(width = 3f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            fontSize = 11.sp,
            maxLines = 2,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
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
    Text(
        t(
            "Drag the photo to move the crop, pinch to zoom it.",
            "Seret foto untuk menggeser potongan, cubit untuk zoom.",
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val options: List<Pair<String, Float?>> = listOf(
            t("Free", "Bebas") to null,
            "1:1" to 1f,
            "4:5" to 4f / 5f,
            "3:2" to 3f / 2f,
            "16:9" to 16f / 9f,
            t("Original", "Asli") to imageAspect,
        )
        options.forEach { (label, aspect) ->
            FilterChip(
                selected = state.aspect == aspect,
                onClick = {
                    onCommit(
                        state.copy(
                            aspect = aspect,
                            crop = centeredCropForAspect(imageAspect, aspect),
                        ),
                    )
                },
                label = { Text(label) },
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            onCommit(state.copy(rotationQuarters = (state.rotationQuarters + 1) % 4))
        }) { Text(t("Rotate 90°", "Putar 90°")) }
        Button(onClick = { onCommit(state.copy(flipped = !state.flipped)) }) {
            Text(t("Flip", "Balik"))
        }
        TextButton(onClick = {
            onCommit(
                state.copy(
                    crop = NormalizedCrop(0f, 0f, 1f, 1f),
                    aspect = null,
                    straightenDeg = 0f,
                ),
            )
        }) { Text(t("Reset crop", "Atur ulang potongan")) }
    }
    AdjustSlider(
        label = t("Straighten", "Luruskan"),
        value = state.straightenDeg / 15f,
        range = -1f..1f,
        onPreview = { onPreview(state.copy(straightenDeg = it * 15f)) },
        onCommit = { onCommit(state.copy(straightenDeg = it * 15f)) },
    )
}

/** Decode + terapkan orientasi EXIF, sisi terpanjang dibatasi [maxSide]. */
private fun decodeOriented(context: Context, item: MediaItem, maxSide: Int): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(item.uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    } ?: return null
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = resolver.openInputStream(item.uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    } ?: return null
    val orientation = runCatching {
        resolver.openInputStream(item.uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f); matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f); matrix.postScale(-1f, 1f)
        }
        else -> return raw
    }
    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    if (rotated !== raw) raw.recycle()
    return rotated
}

private fun saveEdited(context: Context, item: MediaItem, state: EditorState): String {
    val source = decodeOriented(context, item, 6000)
        ?: error("cannot decode source")
    val cropRect = Rect(
        (state.crop.left * source.width).roundToInt().coerceIn(0, source.width - 1),
        (state.crop.top * source.height).roundToInt().coerceIn(0, source.height - 1),
        (state.crop.right * source.width).roundToInt().coerceIn(1, source.width),
        (state.crop.bottom * source.height).roundToInt().coerceIn(1, source.height),
    )
    val cropped = Bitmap.createBitmap(
        source, cropRect.left, cropRect.top,
        max(1, cropRect.width()), max(1, cropRect.height()),
    )
    // Transform geometri: rotate kuartal + flip + straighten.
    val matrix = Matrix()
    if (state.flipped) matrix.postScale(-1f, 1f)
    matrix.postRotate(state.rotationQuarters * 90f + state.straightenDeg)
    val transformed = if (matrix.isIdentity) {
        cropped
    } else {
        Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)
    }
    // Matriks warna + vignette + grain dalam satu pass canvas.
    val out = Bitmap.createBitmap(
        transformed.width, transformed.height, Bitmap.Config.ARGB_8888,
    )
    val canvas = AndroidCanvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix(colorMatrixFor(state.adj)))
    }
    canvas.drawBitmap(transformed, 0f, 0f, paint)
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
    val sharpened = if (abs(state.adj.sharpness) > 0.01f) {
        sharpen(out, state.adj.sharpness)
    } else {
        out
    }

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
            if (!sharpened.compress(Bitmap.CompressFormat.JPEG, 95, stream)) {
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
}

/** Sharpen/soften konvolusi 3x3; amount -1..1. */
private fun sharpen(src: Bitmap, amount: Float): Bitmap {
    val width = src.width
    val height = src.height
    if (width < 3 || height < 3) return src
    val pixels = IntArray(width * height)
    src.getPixels(pixels, 0, width, 0, 0, width, height)
    val out = pixels.copyOf()
    val k = amount * 0.6f
    for (y in 1 until height - 1) {
        for (x in 1 until width - 1) {
            val i = y * width + x
            val center = pixels[i]
            val neighbors = intArrayOf(
                pixels[i - width], pixels[i + width],
                pixels[i - 1], pixels[i + 1],
            )
            var result = center
            for (shift in intArrayOf(16, 8, 0)) {
                val c = (center shr shift) and 0xFF
                val avg = neighbors.sumOf { (it shr shift) and 0xFF } / 4f
                val value = (c + (c - avg) * k * 2f).roundToInt().coerceIn(0, 255)
                result = (result and (0xFF shl shift).inv()) or (value shl shift)
            }
            out[i] = result
        }
    }
    return Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888)
}
