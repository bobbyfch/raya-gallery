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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.BatchToneClipboard
import com.limaraya.raya.data.applyToneFinish
import com.limaraya.raya.data.FilmFilter
import com.limaraya.raya.data.FilmFilters
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PhotoVersions
import com.limaraya.raya.data.PhotoVersionOperation
import com.limaraya.raya.data.NormalizedCrop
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
    val aspect: EditorCropAspect = EditorCropAspect.Free,
    val rotationQuarters: Int = 0,
    val flipped: Boolean = false,
    val straightenDeg: Float = 0f,
)

private enum class EditorTab { Adjust, Filters, Crop }

private val EditCanvas = Color(0xFF101012)
private val EditPanel = Color(0xFF202023)
private val EditBorder = Color(0xFF353539)
private val EditInk = Color(0xFFF5F4F1)
private val EditMuted = Color(0xFFACA9A5)
private val EditBlue = Color(0xFFBACBFF)

private sealed interface EditFocus {
    data object Strength : EditFocus
}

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
    var tab by remember(item.key) { mutableStateOf(EditorTab.Filters) }
    var focus by remember(item.key) { mutableStateOf<EditFocus?>(null) }
    var baseline by remember(item.key) { mutableStateOf<EditorState?>(null) }
    var comparing by remember(item.key) { mutableStateOf(false) }
    var holdingOriginal by remember(item.key) { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var saving by remember(item.key) { mutableStateOf(false) }
    var savedState by remember(item.key) { mutableStateOf<EditorState?>(null) }
    var status by remember(item.key) { mutableStateOf<String?>(null) }
    val panelState = rememberSaveableStateHolder()
    val shelfStore = remember(context.applicationContext) { PresetShelfStore(context) }
    var shelf by remember(shelfStore) { mutableStateOf(shelfStore.load()) }

    fun commit(next: EditorState) {
        comparing = false
        if (next != committed) {
            history = (history + committed).takeLast(30)
            redoStack = emptyList()
            committed = next
        }
        state = next
    }
    fun endFocus(keep: Boolean) {
        if (keep) commit(state)
        else baseline?.let { state = it }
        comparing = false
        focus = null
        baseline = null
    }
    fun openFocus(next: EditFocus) {
        baseline = state
        comparing = false
        focus = next
    }
    fun undo() {
        if (history.isEmpty()) return
        comparing = false
        holdingOriginal = false
        redoStack = redoStack + committed
        committed = history.last()
        state = committed
        history = history.dropLast(1)
    }
    fun redo() {
        if (redoStack.isEmpty()) return
        comparing = false
        holdingOriginal = false
        history = (history + committed).takeLast(30)
        committed = redoStack.last()
        state = committed
        redoStack = redoStack.dropLast(1)
    }
    fun requestBack() {
        if (focus != null) endFocus(keep = false)
        else if (dirty && state != savedState) showDiscard = true
        else onBack()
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
        val sideBySide = (maxWidth >= 540.dp && maxWidth > maxHeight) || maxWidth >= 840.dp
        val inlineHistory = maxWidth >= 300.dp
        val compactToolbar = maxWidth < 360.dp
        val controlsHeight = when (tab) {
            EditorTab.Crop -> 200.dp
            EditorTab.Adjust -> 200.dp
            EditorTab.Filters -> if (focus != null) 146.dp else 204.dp
        }.coerceAtMost((maxHeight * 0.49f).coerceAtLeast(130.dp))
        val previewPane: @Composable (Modifier) -> Unit = { pane ->
            Column(pane, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 2.dp),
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
                                FilledTonalButton(
                                    onClick = { decodeAttempt++ },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = EditPanel,
                                        contentColor = EditBlue,
                                    ),
                                ) {
                                    RayaIcon(R.drawable.ic_editor_retry, null, Modifier.size(17.dp), EditBlue)
                                    Spacer(Modifier.width(7.dp))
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
                        FilledTonalButton(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 5.dp),
                            onClick = { comparing = !comparing },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xDB17191F),
                                contentColor = if (comparing || holdingOriginal) EditBlue else EditInk,
                            ),
                        ) {
                            val beforeShown = comparing || holdingOriginal
                            val label = if (beforeShown) t("After", "Hasil") else t("Before", "Asli")
                            CompareGlyph(
                                tint = if (beforeShown) EditBlue else EditInk,
                                description = if (beforeShown) t("Show edited photo", "Lihat hasil edit")
                                else t("Compare with original", "Bandingkan dengan foto asli"),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                status?.let {
                    Text(
                        it,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = EditMuted,
                    )
                }
            }
        }
        val toolsPane: @Composable (Modifier) -> Unit = { pane ->
            Column(
                pane.background(EditCanvas),
                verticalArrangement = Arrangement.Bottom,
            ) {
                HorizontalDivider(color = EditBorder)
                Column(
                    Modifier.fillMaxWidth().weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    when (focus) {
                        EditFocus.Strength -> {
                            val code = state.adj.filterId?.let(FilmFilters::displayCode).orEmpty()
                            EditorDial(
                                label = "$code · ${t("Strength", "Intensitas")}",
                                cue = FilmFilters.byId(state.adj.filterId)?.let { t(it.descriptionEn, it.descriptionId) },
                                value = state.adj.filterIntensity,
                                range = 0f..1f,
                                onChange = { preview(state.copy(adj = state.adj.copy(filterIntensity = it))) },
                                valueText = { "${(it * 100).roundToInt()}%" },
                            )
                        }
                        null -> when (tab) {
                            EditorTab.Adjust -> panelState.SaveableStateProvider("adjust") {
                                AdjustPanel(
                                    adj = state.adj,
                                    onPreview = { preview(state.copy(adj = it)) },
                                    onCommit = { commit(state.copy(adj = it)) },
                                )
                            }
                            EditorTab.Filters -> panelState.SaveableStateProvider("presets") {
                                FiltersPanel(
                                    bitmap = bitmap,
                                    adj = state.adj,
                                    shelf = shelf,
                                    onToggleFavorite = { id -> shelf = shelfStore.toggleFavorite(id) },
                                    onStrength = { openFocus(EditFocus.Strength) },
                                    onSelect = { filter ->
                                        if (filter != null && filter.id == state.adj.filterId) {
                                            openFocus(EditFocus.Strength)
                                        } else {
                                            if (filter != null) shelf = shelfStore.select(filter.id)
                                            commit(
                                                state.copy(
                                                    adj = state.adj.copy(filterId = filter?.id, filterIntensity = 1f),
                                                ),
                                            )
                                        }
                                    },
                                )
                            }
                            EditorTab.Crop -> CropPanel(
                                state = state,
                                imageAspect = bitmap?.let { it.width.toFloat() / it.height } ?: 1f,
                                onCommit = { commit(it) },
                                onPreview = { preview(it) },
                            )
                        }
                    }
                }
                HorizontalDivider(color = EditBorder)
                if (focus != null) {
                    Row(
                        Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = { endFocus(keep = false) }) {
                            RayaIcon(R.drawable.ic_close, t("Cancel adjustment", "Batal setelan"), tint = EditInk)
                        }
                        IconButton(onClick = { endFocus(keep = true) }) {
                            RayaIcon(R.drawable.ic_check, t("Apply adjustment", "Terapkan setelan"), tint = EditBlue)
                        }
                    }
                } else {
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
                val code = state.adj.filterId?.let(FilmFilters::displayCode)
                Spacer(Modifier.weight(1f))
                if (!compactToolbar) {
                    Text(
                        if (comparing || holdingOriginal) t("Original", "Asli") else code.orEmpty(),
                        color = EditMuted,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
                if (inlineHistory && focus == null) {
                    IconButton(enabled = history.isNotEmpty() && !saving, onClick = ::undo) {
                        RayaIcon(
                            R.drawable.ic_undo, t("Undo", "Urungkan"),
                            tint = if (history.isNotEmpty() && !saving) EditInk else EditMuted.copy(alpha = 0.45f),
                        )
                    }
                    IconButton(enabled = redoStack.isNotEmpty() && !saving, onClick = ::redo) {
                        RayaIcon(
                            R.drawable.ic_redo, t("Redo", "Ulangi"),
                            tint = if (redoStack.isNotEmpty() && !saving) EditInk else EditMuted.copy(alpha = 0.45f),
                        )
                    }
                }
                if (focus == null) Box {
                    IconButton(enabled = !saving, onClick = { showMore = true }) {
                        RayaIcon(R.drawable.ic_more_vert, contentDescription = t("More", "Lainnya"), tint = EditInk)
                    }
                    DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                        if (!inlineHistory) {
                            DropdownMenuItem(
                                text = { Text(t("Undo", "Urungkan")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_undo, null) },
                                enabled = history.isNotEmpty(),
                                onClick = { showMore = false; undo() },
                            )
                            DropdownMenuItem(
                                text = { Text(t("Redo", "Ulangi")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_redo, null) },
                                enabled = redoStack.isNotEmpty(),
                                onClick = { showMore = false; redo() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(t("Copy tone for batch", "Salin tone untuk foto lain")) },
                            leadingIcon = { RayaIcon(R.drawable.ic_native_copy, null) },
                            enabled = bitmap != null && state.adj != EditAdjustments(),
                            onClick = {
                                showMore = false
                                BatchToneClipboard.copy(state.adj)
                                status = t("Tone copied", "Tone disalin")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(t("Reset all edits", "Atur ulang semua editan")) },
                            leadingIcon = { RayaIcon(R.drawable.ic_editor_retry, null) },
                            enabled = dirty,
                            onClick = { showMore = false; commit(EditorState()) },
                        )
                    }
                }
                val canSave = bitmap != null && !saving && focus == null && state != savedState
                FilledTonalButton(
                    enabled = canSave,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = EditPanel,
                        contentColor = EditBlue,
                        disabledContainerColor = EditPanel,
                        disabledContentColor = EditMuted.copy(alpha = 0.45f),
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
                                savedState = snapshot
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
                    if (saving) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = EditBlue, strokeWidth = 2.dp)
                    } else {
                        RayaIcon(
                            R.drawable.ic_native_copy,
                            null,
                            modifier = Modifier.size(16.dp),
                            tint = if (canSave) EditBlue else EditMuted.copy(alpha = 0.45f),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (saving) t("Saving…", "Menyimpan…") else t("Save copy", "Simpan"),
                        maxLines = 1,
                        fontWeight = FontWeight.SemiBold,
                    )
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
            Triple(EditorTab.Crop, R.drawable.ic_crop_editor, t("Crop", "Potong")),
            Triple(EditorTab.Adjust, R.drawable.ic_tune, t("Adjust", "Setel")),
            Triple(EditorTab.Filters, R.drawable.ic_sparkles_editor, t("Filters", "Filter")),
        ).forEach { (value, icon, label) ->
            val selected = value == tab
            Column(
                Modifier.weight(1f).height(52.dp)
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
private fun CompareGlyph(tint: Color, description: String) {
    Canvas(Modifier.size(22.dp).semantics { contentDescription = description }) {
        val u = size.width / 20f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        drawRect(tint, p(2f, 4f), Size(16f * u, 12f * u), style = Stroke(1.35f * u))
        drawLine(tint, p(10f, 2f), p(10f, 18f), 1.35f * u)
        drawRect(tint.copy(alpha = 0.48f), p(11f, 5f), Size(6f * u, 10f * u))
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
    val pixelCrop = remember(bitmap, state.crop, state.aspect, state.rotationQuarters) {
        editorPixelCrop(bitmap.width, bitmap.height, state.crop, state.aspect, state.rotationQuarters)
    }
    val pixelWidth = pixelCrop.right - pixelCrop.left
    val pixelHeight = pixelCrop.bottom - pixelCrop.top
    val cropAspect = pixelWidth.toFloat() / pixelHeight.toFloat()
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
            .clipToBounds()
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
            val src = Rect(pixelCrop.left, pixelCrop.top, pixelCrop.right, pixelCrop.bottom)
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

private enum class AdjustmentTool(val en: String, val id: String, val positiveOnly: Boolean = false) {
    Light("Brightness", "Kecerahan"),
    Contrast("Contrast", "Kontras"),
    Color("Saturation", "Saturasi"),
    Warmth("Warmth", "Suhu"),
    Tint("Tint", "Rona"),
    Highlights("Highlights", "Sorotan"),
    Shadows("Shadows", "Bayangan"),
    Sharpen("Sharpness", "Ketajaman"),
    Fade("Fade", "Pudar", true),
    Vignette("Vignette", "Vinyet", true),
    Grain("Grain", "Grain", true);

    fun label(): String = t(en, id)
    val range: ClosedFloatingPointRange<Float> get() = if (positiveOnly) 0f..1f else -1f..1f

    fun value(a: EditAdjustments): Float = when (this) {
        Light -> a.brightness
        Contrast -> a.contrast
        Color -> a.saturation
        Warmth -> a.warmth
        Tint -> a.tint
        Highlights -> a.highlights
        Shadows -> a.shadows
        Sharpen -> a.sharpness
        Fade -> a.fade
        Vignette -> a.vignette
        Grain -> a.grain
    }

    fun update(a: EditAdjustments, v: Float): EditAdjustments = when (this) {
        Light -> a.copy(brightness = v)
        Contrast -> a.copy(contrast = v)
        Color -> a.copy(saturation = v)
        Warmth -> a.copy(warmth = v)
        Tint -> a.copy(tint = v)
        Highlights -> a.copy(highlights = v)
        Shadows -> a.copy(shadows = v)
        Sharpen -> a.copy(sharpness = v)
        Fade -> a.copy(fade = v)
        Vignette -> a.copy(vignette = v)
        Grain -> a.copy(grain = v)
    }
}

@Composable
private fun EditorDial(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    valueText: (Float) -> String,
    cue: String? = null,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = EditInk, style = MaterialTheme.typography.labelLarge)
            Text(valueText(value), color = EditBlue, style = MaterialTheme.typography.labelMedium)
        }
        if (cue != null) {
            Text(
                cue,
                color = EditMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            colors = SliderDefaults.colors(
                thumbColor = EditBlue, activeTrackColor = EditBlue, inactiveTrackColor = EditBorder,
            ),
        )
    }
}

private enum class AdjustmentGroup(val tools: List<AdjustmentTool>) {
    Tone(listOf(AdjustmentTool.Light, AdjustmentTool.Contrast, AdjustmentTool.Highlights, AdjustmentTool.Shadows)),
    Color(listOf(AdjustmentTool.Color, AdjustmentTool.Warmth, AdjustmentTool.Tint)),
    Detail(listOf(AdjustmentTool.Sharpen, AdjustmentTool.Fade, AdjustmentTool.Grain, AdjustmentTool.Vignette));

    fun label(): String = when (this) {
        Tone -> t("Tone", "Tone")
        Color -> t("Color", "Warna")
        Detail -> t("Detail", "Detail")
    }
}

@Composable
private fun AdjustPanel(
    adj: EditAdjustments,
    onPreview: (EditAdjustments) -> Unit,
    onCommit: (EditAdjustments) -> Unit,
) {
    var groupName by rememberSaveable { mutableStateOf(AdjustmentGroup.Tone.name) }
    var toolName by rememberSaveable { mutableStateOf(AdjustmentTool.Light.name) }
    val group = AdjustmentGroup.entries.firstOrNull { it.name == groupName } ?: AdjustmentGroup.Tone
    val active = group.tools.firstOrNull { it.name == toolName } ?: group.tools.first()
    Row(
        Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        AdjustmentGroup.entries.forEach { category ->
            ToolUnderline(category.label(), selected = category == group) {
                groupName = category.name
                toolName = category.tools.first().name
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        group.tools.forEach { tool ->
            val selected = tool == active
            val changed = tool.value(adj) != 0f
            Column(
                Modifier.weight(1f).height(51.dp)
                    .selectable(selected = selected, role = Role.Tab, onClick = { toolName = tool.name }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AdjustmentGlyph(tool, if (selected || changed) EditBlue else EditInk)
                Spacer(Modifier.height(3.dp))
                Text(
                    tool.label(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected || changed) EditBlue else EditMuted,
                )
            }
        }
    }
    androidx.compose.runtime.key(active) {
        AdjustSlider(
            label = active.label(),
            value = active.value(adj),
            range = active.range,
            valueText = {
                val value = (it * 100).roundToInt()
                if (value > 0) "+$value" else value.toString()
            },
            onPreview = { onPreview(active.update(adj, it)) },
            onCommit = { onCommit(active.update(adj, it)) },
        )
    }
}

@Composable
private fun AdjustmentGlyph(tool: AdjustmentTool, tint: Color) {
    Canvas(Modifier.size(21.dp)) {
        val u = size.width / 20f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(tint, p(x1, y1), p(x2, y2), 1.45f * u)
        }
        val stroke = Stroke(1.45f * u)
        when (tool) {
            AdjustmentTool.Light -> {
                drawCircle(tint, 3.6f * u, p(10f, 10f), style = stroke)
                line(10f, 1f, 10f, 4f); line(10f, 16f, 10f, 19f)
                line(1f, 10f, 4f, 10f); line(16f, 10f, 19f, 10f)
                line(3.6f, 3.6f, 5.5f, 5.5f); line(14.5f, 14.5f, 16.4f, 16.4f)
                line(3.6f, 16.4f, 5.5f, 14.5f); line(14.5f, 5.5f, 16.4f, 3.6f)
            }
            AdjustmentTool.Contrast -> {
                drawCircle(tint, 7f * u, p(10f, 10f), style = stroke)
                drawArc(tint, -90f, 180f, true, p(3f, 3f), Size(14f * u, 14f * u))
            }
            AdjustmentTool.Color -> {
                val drop = Path().apply {
                    moveTo(10f * u, 2.2f * u)
                    cubicTo(5.8f * u, 6.7f * u, 3.8f * u, 10.2f * u, 3.8f * u, 12.5f * u)
                    cubicTo(3.8f * u, 20f * u, 16.2f * u, 20f * u, 16.2f * u, 12.5f * u)
                    cubicTo(16.2f * u, 10.2f * u, 14.2f * u, 6.7f * u, 10f * u, 2.2f * u)
                    close()
                }
                drawPath(drop, tint, style = stroke)
                drawCircle(tint, 1.8f * u, p(10f, 13f))
            }
            AdjustmentTool.Warmth -> {
                line(8f, 4f, 8f, 13f); line(12f, 4f, 12f, 13f)
                drawArc(tint, 180f, 180f, false, p(8f, 2f), Size(4f * u, 4f * u), style = stroke)
                drawArc(tint, -36f, 252f, false, p(5.6f, 11f), Size(8.8f * u, 8.8f * u), style = stroke)
                line(10f, 8f, 10f, 16f)
            }
            AdjustmentTool.Tint -> {
                drawCircle(tint, 5.1f * u, p(7.2f, 10f), style = stroke)
                drawCircle(tint, 5.1f * u, p(12.8f, 10f), style = stroke)
            }
            AdjustmentTool.Highlights -> {
                drawArc(tint, 180f, 180f, false, p(5f, 8f), Size(10f * u, 10f * u), style = stroke)
                line(3f, 13f, 17f, 13f); line(10f, 2f, 10f, 5.5f)
                line(3f, 5f, 5f, 7f); line(15f, 7f, 17f, 5f)
            }
            AdjustmentTool.Shadows -> {
                val moon = Path().apply {
                    moveTo(11f * u, 2.5f * u)
                    cubicTo(1f * u, 1.5f * u, 0f, 15f * u, 8.3f * u, 17.5f * u)
                    cubicTo(12.1f * u, 18.5f * u, 15.2f * u, 17f * u, 17.6f * u, 13f * u)
                    cubicTo(10.9f * u, 15f * u, 8.7f * u, 11.5f * u, 11f * u, 2.5f * u)
                    close()
                }
                drawPath(moon, tint, style = stroke)
            }
            AdjustmentTool.Sharpen -> {
                line(10f, 2f, 18f, 17f); line(18f, 17f, 2f, 17f); line(2f, 17f, 10f, 2f)
            }
            AdjustmentTool.Fade -> {
                for (i in 0..4) line(3f + i * 1.5f, 4f + i * 3f, 17f - i * 1.5f, 4f + i * 3f)
            }
            AdjustmentTool.Vignette -> {
                drawRect(tint, p(2f, 3f), Size(16f * u, 14f * u), style = stroke)
                drawOval(tint, p(5f, 6f), Size(10f * u, 8f * u), style = stroke)
            }
            AdjustmentTool.Grain -> {
                for (y in 0..2) for (x in 0..2) {
                    drawCircle(tint, 1.15f * u, p(5f + x * 5f, 5f + y * 5f))
                }
            }
        }
    }
}

@Composable
private fun FiltersPanel(
    bitmap: Bitmap?,
    adj: EditAdjustments,
    shelf: PresetShelf,
    onToggleFavorite: (String) -> Unit,
    onStrength: () -> Unit,
    onSelect: (FilmFilter?) -> Unit,
) {
    val defaultFamily = "featured"
    val legacyFamily = "archive"
    val allFamily = "all"
    val favoritesFamily = "favorites"
    val recentFamily = "recent"
    val quickGroups = remember { listOf(defaultFamily, favoritesFamily, recentFamily, allFamily) }
    val cameraGroups = FilmFilters.cameraFamilies
    val moodGroups = remember {
        FilmFilters.editorFamilies.filterNot { it in cameraGroups } + legacyFamily
    }
    val groups = remember { quickGroups + cameraGroups + moodGroups }
    var savedFamily by rememberSaveable { mutableStateOf(defaultFamily) }
    val family = savedFamily.takeIf { it in groups } ?: defaultFamily
    var familyMenu by remember { mutableStateOf(false) }
    val prints = remember(family, shelf) {
        when (family) {
            defaultFamily -> FilmFilters.curatedIds.mapNotNull(FilmFilters::byId)
            favoritesFamily -> shelf.favorites.mapNotNull(FilmFilters::byId)
            recentFamily -> shelf.recent.mapNotNull(FilmFilters::byId)
            legacyFamily -> FilmFilters.all.filter { FilmFilters.isLegacyFamily(it.family) }
            allFamily -> FilmFilters.all.filterNot { FilmFilters.isLegacyFamily(it.family) }
            else -> FilmFilters.byFamily(family)
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            TextButton(
                modifier = Modifier.semantics {
                    contentDescription = t("Preset category", "Kategori preset") + ": " + presetFamilyLabel(family)
                },
                contentPadding = PaddingValues(horizontal = 10.dp),
                onClick = { familyMenu = true },
                colors = ButtonDefaults.textButtonColors(contentColor = EditInk),
            ) {
                Text(
                    presetFamilyLabel(family), modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                RayaIcon(R.drawable.ic_keyboard_arrow_down, null, Modifier.size(18.dp), EditMuted)
            }
        }
        val selectedId = adj.filterId
        if (selectedId != null) {
            val isFavorite = selectedId in shelf.favorites
            IconButton(onClick = { onToggleFavorite(selectedId) }) {
                RayaIcon(
                    if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_outline,
                    if (isFavorite) t("Remove preset from favorites", "Hapus preset dari favorit")
                    else t("Favorite preset", "Favoritkan preset"),
                    modifier = Modifier.size(20.dp),
                    tint = if (isFavorite) EditBlue else EditInk,
                )
            }
            TextButton(
                contentPadding = PaddingValues(horizontal = 6.dp),
                onClick = onStrength,
                colors = ButtonDefaults.textButtonColors(contentColor = EditBlue),
            ) {
                RayaIcon(
                    R.drawable.ic_tune,
                    t("Adjust preset strength", "Atur intensitas preset"),
                    modifier = Modifier.size(16.dp),
                    tint = EditBlue,
                )
                Spacer(Modifier.width(5.dp))
                Text("${(adj.filterIntensity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    if (familyMenu) {
        PresetFamilySheet(
            family = family,
            quickGroups = quickGroups,
            cameraGroups = cameraGroups,
            moodGroups = moodGroups,
            onSelect = { savedFamily = it; familyMenu = false },
            onDismiss = { familyMenu = false },
        )
    }
    androidx.compose.runtime.key(family) {
        Row(
            Modifier.fillMaxWidth().selectableGroup().padding(start = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            FilterThumb(bitmap, null, adj.filterId == null, "00") { onSelect(null) }
            if (prints.isEmpty()) {
                Text(
                    if (family == favoritesFamily) t("No favorites yet", "Belum ada favorit")
                    else t("No recent presets", "Belum ada preset terakhir"),
                    Modifier.align(Alignment.CenterVertically).padding(horizontal = 8.dp),
                    color = EditMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
            } else {
                LazyRow(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    items(prints, key = { it.id }) { filter ->
                        FilterThumb(bitmap, filter, adj.filterId == filter.id, FilmFilters.displayCode(filter.id)) { onSelect(filter) }
                    }
                }
            }
        }
    }
    val selected = FilmFilters.byId(adj.filterId)
    val cue = if (selected != null && prints.any { it.id == selected.id }) {
        t(selected.descriptionEn, selected.descriptionId)
    } else if (family in FilmFilters.cameraFamilies) {
        t("Raya interpretations, not factory profiles", "Interpretasi Raya, bukan profil resmi")
    } else null
    if (cue != null) {
        Text(
            cue,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = EditMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PresetFamilySheet(
    family: String,
    quickGroups: List<String>,
    cameraGroups: List<String>,
    moodGroups: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val listHeight = (LocalConfiguration.current.screenHeightDp * .50f).coerceIn(120f, 400f).dp
    val sections = listOf(
        t("Library", "Koleksi") to quickGroups,
        t("Camera looks", "Gaya kamera") to cameraGroups,
        t("More styles", "Gaya lain") to moodGroups,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = EditPanel,
        contentColor = EditInk,
    ) {
        Text(
            t("Preset categories", "Kategori preset"),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 6.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = listHeight).selectableGroup(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        ) {
            sections.forEachIndexed { index, (title, families) ->
                item(key = "section-$index") {
                    Text(
                        title,
                        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = EditMuted,
                    )
                }
                items(families, key = { it }) { group ->
                    val selected = group == family
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
                            .background(if (selected) EditBlue.copy(alpha = .14f) else Color.Transparent)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(group) })
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            presetFamilyLabel(group),
                            modifier = Modifier.weight(1f),
                            color = if (selected) EditBlue else EditInk,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (selected) RayaIcon(R.drawable.ic_check, null, Modifier.size(18.dp), EditBlue)
                    }
                }
            }
        }
    }
}

private fun presetFamilyLabel(group: String): String = when (group) {
    "featured" -> t("Featured", "Pilihan")
    "favorites" -> t("Favorites", "Favorit")
    "recent" -> t("Recent", "Terakhir dipakai")
    "all" -> t("All filters", "Semua filter")
    "archive" -> t("Archive", "Arsip")
    "iPhone-inspired" -> t("iPhone-inspired", "Terinspirasi iPhone")
    "Fuji-inspired" -> t("Fuji-inspired", "Terinspirasi Fuji")
    "Kodak-inspired" -> t("Kodak-inspired", "Terinspirasi Kodak")
    "Pocket CCD" -> t("Pocket CCD", "CCD Saku")
    "Instant & Flash" -> t("Instant & Flash", "Instan & Flash")
    else -> group
}

@Composable
private fun FilterThumb(
    bitmap: Bitmap?,
    filter: FilmFilter?,
    selected: Boolean,
    code: String,
    onClick: () -> Unit,
) {
    val edge = RoundedCornerShape(3.dp)
    val description = if (filter == null) {
        t("00, original", "00, asli")
    } else {
        val cue = t(filter.descriptionEn, filter.descriptionId)
        val label = "$code, ${filter.name}, $cue"
        if (selected) t("$label, tap again for strength", "$label, ketuk lagi untuk intensitas") else label
    }
    Column(
        modifier = Modifier.width(61.dp).clip(edge)
            .border(1.dp, if (selected) EditBlue else EditBorder, edge)
            .semantics { contentDescription = description }
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(54.dp).background(EditPanel)) {
            if (bitmap != null) {
                val matrix = remember(filter?.id) {
                    colorMatrixFor(EditAdjustments(filterId = filter?.id, filterIntensity = 1f))
                }
                val image = remember(bitmap) { bitmap.asImageBitmap() }
                Canvas(Modifier.fillMaxSize()) {
                    val side = min(bitmap.width, bitmap.height)
                    drawImage(
                        image = image,
                        srcOffset = androidx.compose.ui.unit.IntOffset(
                            (bitmap.width - side) / 2, (bitmap.height - side) / 2,
                        ),
                        srcSize = androidx.compose.ui.unit.IntSize(side, side),
                        dstSize = androidx.compose.ui.unit.IntSize(
                            size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1),
                        ),
                        colorFilter = ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(matrix)),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(28.dp)
                .background(if (selected) EditBlue else EditPanel),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (filter == null) t("Original", "Asli") else code,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) EditCanvas else EditInk,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CropPanel(
    state: EditorState,
    imageAspect: Float,
    onCommit: (EditorState) -> Unit,
    onPreview: (EditorState) -> Unit,
) {
    LazyRow(
        Modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(EditorCropAspect.entries, key = { it.name }) { aspect ->
            val label = when (aspect) {
                EditorCropAspect.Free -> t("Free", "Bebas")
                EditorCropAspect.Original -> t("Original", "Asli")
                else -> aspect.label
            }
            ToolUnderline(label, selected = state.aspect == aspect) {
                if (aspect != state.aspect) {
                    onCommit(
                        state.copy(
                            aspect = aspect,
                            crop = fitEditorCrop(state.crop, aspect, imageAspect, state.rotationQuarters),
                        ),
                    )
                }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = {
            val rotated = (state.rotationQuarters + 1) % 4
            onCommit(
                state.copy(
                    rotationQuarters = rotated,
                    crop = fitEditorCrop(state.crop, state.aspect, imageAspect, rotated),
                ),
            )
        }) {
            RayaIcon(R.drawable.ic_editor_rotate, t("Rotate 90°", "Putar 90°"), tint = EditInk)
        }
        IconButton(onClick = { onCommit(state.copy(flipped = !state.flipped)) }) {
            RayaIcon(
                R.drawable.ic_editor_flip,
                if (state.flipped) t("Undo horizontal flip", "Batalkan balik horizontal") else t("Flip horizontally", "Balik horizontal"),
                tint = if (state.flipped) EditBlue else EditInk,
            )
        }
        val adjusted = state.aspect != EditorCropAspect.Free || state.rotationQuarters != 0 || state.flipped ||
            state.straightenDeg != 0f || state.crop != NormalizedCrop(0f, 0f, 1f, 1f)
        IconButton(enabled = adjusted, onClick = {
            onCommit(
                state.copy(
                    crop = NormalizedCrop(0f, 0f, 1f, 1f),
                    aspect = EditorCropAspect.Free,
                    rotationQuarters = 0,
                    flipped = false,
                    straightenDeg = 0f,
                ),
            )
        }) {
            RayaIcon(R.drawable.ic_editor_retry, t("Reset crop", "Atur ulang potongan"), tint = if (adjusted) EditInk else EditMuted.copy(alpha = 0.45f))
        }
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
    val crop = editorPixelCrop(source.width, source.height, state.crop, state.aspect, state.rotationQuarters)
    val cropRect = Rect(crop.left, crop.top, crop.right, crop.bottom)
    val cropped = cropRect.width() != source.width || cropRect.height() != source.height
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
        applyToneFinish(out, canvas, state.adj)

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
            check(resolver.update(uri, values, null, null) == 1) { "MediaStore publish failed" }
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        val otherEdit = state.adj != EditAdjustments() || state.rotationQuarters != 0 || state.flipped || state.straightenDeg != 0f
        val operation = when {
            cropped && otherEdit -> PhotoVersionOperation.CropAndEdit
            cropped -> PhotoVersionOperation.Crop
            else -> PhotoVersionOperation.Edit
        }
        val ratio = state.aspect.takeIf { cropped && it.width > 0 && it.height > 0 &&
            out.width.toLong() * it.height == out.height.toLong() * it.width }?.label
        PhotoVersions.record(context, item.uri, uri, operation, "JPEG", ratio)
        return name
    } finally {
        if (!source.isRecycled) source.recycle()
        out.recycle()
    }
}
