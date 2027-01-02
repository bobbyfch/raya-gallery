package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.removePoint
import com.limaraya.raya.data.movePoint
import com.limaraya.raya.data.canonicalPoints
import com.limaraya.raya.data.GradeCurve
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.provider.MediaStore
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.data.EditorColorLuts
import com.limaraya.raya.data.ImportedLuts
import com.limaraya.raya.data.ImportedLutLimit
import com.limaraya.raya.data.editorInputColorMatrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.rippleClip
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.EDITOR_CANVAS_NEUTRAL
import com.limaraya.raya.data.EditorCanvasFit
import com.limaraya.raya.data.editorCanvasFit
import com.limaraya.raya.data.autoPhotoTune
import com.limaraya.raya.data.blendAutoPhotoTune
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.BatchToneClipboard
import com.limaraya.raya.data.applyToneFinish
import com.limaraya.raya.data.drawToneDecorations
import com.limaraya.raya.data.ColorGrade
import com.limaraya.raya.data.colorGradeCurveLut
import com.limaraya.raya.data.GradeBand
import com.limaraya.raya.data.applyEditorColorInPlace
import com.limaraya.raya.data.applyHighlightFinishInPlace
import com.limaraya.raya.data.sharpenInPlace
import com.limaraya.raya.data.effectiveFilmGrain
import com.limaraya.raya.data.applyLook
import com.limaraya.raya.data.retuneLook
import com.limaraya.raya.data.SmartLookRecommendation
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
import com.limaraya.raya.ui.components.ChromeCircleButton
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaEditorExitDialog
import com.limaraya.raya.feature.tools.openSavedMedia
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException

private enum class EditorTab { Preset, Adjust, Grade, Crop, Film }

private val EditCanvas = Color(0xFF111111)
private val EditPanel = Color(0xFF1B1B1B)
private val EditBorder = Color(0xFF333333)
private val EditInk = Color(0xFFF5F5F5)
private val EditMuted = Color(0xFFB2B2B2)
private val EditBlue = Color(0xFF8195E7)
// Editor canvas is always dark, so its floating circles use the panel
// colour at chrome alpha with a white hairline instead of the theme surface.
private val EditChromeContainer = EditPanel.copy(alpha = Bloom.chromeAlphaDark)
private val EditChromeHairline = Color.White.copy(alpha = 0.10f)

// Tile look editor memakai komponen bersama LookTile; hanya warnanya
// yang khas editor gelap. Kolase memakai warna tema di komponen sama.
private val EditorLookTileColors = LookTileColors(
    container = EditCanvas,
    preview = EditPanel,
    label = EditInk,
    selectedLabel = EditBlue,
    reference = EditMuted,
    ring = EditBlue,
    hairline = EditBorder,
    checkContainer = EditBlue,
    checkTint = EditCanvas,
)

private fun editorLookDescription(
    filter: FilmFilter?, name: String, selected: Boolean, strip: Boolean,
): String {
    if (filter == null) return name
    val label = listOfNotNull(name, presetReferenceLabel(filter)).joinToString(", ")
    return if (selected && strip) t("$label, tap again for strength", "$label, ketuk lagi untuk intensitas")
    else label
}

private val LocalEditorHaptics = staticCompositionLocalOf { false }

private sealed interface EditFocus {
    data object Strength : EditFocus
    data object Auto : EditFocus
}

/**
 * Editor foto dasar non-destruktif, satu mesin untuk dua workflow
 * (lihat [EditorMode]). Mandiri: hasil selalu salinan baru di
 * Pictures/Raya lewat Export, original tidak disentuh. Mode sel
 * kolase: tanpa Export, Selesai menerapkan hasil ke sel kolase lewat
 * cache privat aplikasi dan kembali ke kolase utuh; ekspor yang
 * terlihat tetap kolase finalnya. Preview memakai bitmap downsample;
 * render hasil decode dimensi penuh (dibatasi 6000px sisi terpanjang
 * demi memori) lalu crop/rotate/flip/straighten, matriks warna,
 * vignette, grain, dan sharpen konvolusi diterapkan di bitmap.
 *
 * Metadata salinan mandiri jujur: GPS/EXIF kamera tidak diwarisi;
 * bila sumber terdeteksi AI, provenance-nya ditulis di deskripsi EXIF
 * salinan supaya edit tidak dipakai menghapus asal-usul.
 */
@Composable
internal fun EditorScreen(
    vm: RayaViewModel,
    smartEditorSuggestions: Boolean = true,
    mode: EditorMode = EditorMode.Standalone,
    onBack: () -> Unit,
    // Mode sel kolase saja: item internal hasil edit untuk sel asal.
    // Tidak pernah dipanggil di mode mandiri.
    onAppliedToCell: (MediaItem) -> Unit = {},
) {
    val chrome = editorChromePolicy(mode)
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
    var showDiscard by remember(item.key) { mutableStateOf(false) }
    var draftWriteFailed by remember(item.key) { mutableStateOf(false) }
    var autoDraftFailed by remember(item.key) { mutableStateOf(false) }
    var draftReadFailed by remember(item.key) { mutableStateOf(false) }
    var draftSession by remember(item.key) { mutableStateOf<EditorDraftStore.Session?>(null) }
    var draftCandidate by remember(item.key) { mutableStateOf<EditorDraft?>(null) }
    var draftReady by remember(item.key) { mutableStateOf(false) }
    var closing by remember(item.key) { mutableStateOf(false) }
    val dirty = state != EditorState()
    val copiedTone by BatchToneClipboard.tone.collectAsState()
    val editorPrefs by vm.prefs.collectAsState()
    var tab by rememberSaveable(item.key) { mutableStateOf(EditorTab.Preset) }
    var lightCurves by rememberSaveable(item.key) { mutableStateOf(false) }
    var gradeMode by rememberSaveable(item.key) { mutableStateOf(GradeMode.Balance) }
    var filmEffects by rememberSaveable(item.key) { mutableStateOf(true) }
    var focus by remember(item.key) { mutableStateOf<EditFocus?>(null) }
    var baseline by remember(item.key) { mutableStateOf<EditorState?>(null) }
    var autoTarget by remember(item.key) { mutableStateOf<EditAdjustments?>(null) }
    var autoStrength by remember(item.key) { mutableStateOf(.75f) }
    var comparing by remember(item.key) { mutableStateOf(false) }
    var holdingOriginal by remember(item.key) { mutableStateOf(false) }
    var pickingWhiteBalance by remember(item.key) { mutableStateOf(false) }
    var whiteBalanceHint by remember(item.key) { mutableStateOf<String?>(null) }
    var showMore by remember { mutableStateOf(false) }
    var confirmRemoveLut by remember(item.key) { mutableStateOf<String?>(null) }
    var importOpenOnSelect by remember(item.key) { mutableStateOf(0) }
    var showRecipes by rememberSaveable(item.key) { mutableStateOf(false) }
    var showVariants by rememberSaveable(item.key) { mutableStateOf(false) }
    val reviewingVariantScope = com.limaraya.raya.ui.components.LocalMediaScopeReview.current
    LaunchedEffect(reviewingVariantScope) { if (reviewingVariantScope) showVariants = false }
    var showExport by rememberSaveable(item.key) { mutableStateOf(false) }
    var saving by remember(item.key) { mutableStateOf(false) }
    var savedState by remember(item.key) { mutableStateOf<EditorState?>(null) }
    var status by remember(item.key) { mutableStateOf<String?>(null) }
    var exported by remember(item.key) { mutableStateOf<Pair<Uri, String>?>(null) }
    val panelState = rememberSaveableStateHolder()
    val shelfStore = remember(context.applicationContext) { PresetShelfStore(context) }
    var shelf by remember(shelfStore) { mutableStateOf(shelfStore.load()) }

    LaunchedEffect(item.key) {
        val (session, recovery) = withContext(Dispatchers.IO) {
            val session = EditorDraftStore.open(context, item)
            session to session?.load()
        }
        draftReadFailed = recovery == EditorDraftLoad.Unavailable
        // Continue editing safely, but leave the unreadable prior draft
        // untouched (including on exit or successful export).
        draftSession = session.takeUnless { draftReadFailed }
        val recoveredDraft = (recovery as? EditorDraftLoad.Loaded)?.draft
        draftCandidate = recoveredDraft
        if (recoveredDraft != null) {
            showRecipes = false
            showVariants = false
            showExport = false
        }
        draftReady = true
    }
    LaunchedEffect(draftSession, draftReady, draftCandidate, committed, history, redoStack, savedState, closing) {
        val session = draftSession ?: return@LaunchedEffect
        if (!draftReady || draftCandidate != null || closing) return@LaunchedEffect
        // Save only committed gestures, not every slider tick or crop drag.
        val snapshot = when (committed) {
            EditorState(), savedState -> null
            else -> EditorDraft(committed, history, redoStack)
        }
        val current = currentCoroutineContext()
        val saved = withContext(Dispatchers.IO) { session.save(snapshot) { current.ensureActive() } }
        autoDraftFailed = snapshot != null && !saved
    }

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
        autoTarget = null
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
    fun exitEditor() {
        if (closing) return
        closing = true
        val session = draftSession
        if (session == null) onBack()
        else scope.launch {
            withContext(Dispatchers.IO) { session.discard(close = true) }
            onBack()
        }
    }
    fun saveDraftAndExit() {
        val session = draftSession ?: return
        if (closing) return
        closing = true
        draftWriteFailed = false
        val snapshot = if (state != committed) EditorDraft(state, history + committed, emptyList())
            else EditorDraft(committed, history, redoStack)
        scope.launch {
            val current = currentCoroutineContext()
            val saved = withContext(Dispatchers.IO) {
                val latest = EditorDraftStore.open(context, item)
                session.isSameSourceAs(latest) &&
                    session.save(snapshot, closeAfterSave = true) { current.ensureActive() }
            }
            if (saved) {
                showDiscard = false
                onBack()
            } else {
                draftWriteFailed = true
                closing = false
            }
        }
    }
    fun requestBack() {
        if (saving || closing) return
        if (!draftReady || draftCandidate != null) onBack() // Leave an undecided recovery intact.
        else if (focus != null) endFocus(keep = false)
        else if (dirty && state != savedState) {
            draftWriteFailed = false
            showDiscard = true
        } else exitEditor()
    }
    com.limaraya.raya.ui.components.ActiveRouteBackHandler { requestBack() }
    fun preview(next: EditorState) { comparing = false; state = next }

    /**
     * Selesai di mode sel kolase: render dengan mesin yang sama persis
     * seperti Export mandiri, tapi hasilnya berkas internal cache
     * privat untuk sel asal, bukan salinan MediaStore. Sesudah
     * diterapkan langsung kembali; kolase di bawah utuh.
     */
    fun applyToCell() {
        if (mode != EditorMode.CollageCell || saving || closing || focus != null) return
        if (!collageApplyNeedsRender(dirty)) {
            exitEditor()
            return
        }
        saving = true
        status = null
        exported = null
        val snapshot = state
        scope.launch {
            try {
                val cellItem = withContext(Dispatchers.IO) {
                    renderCollageCellEdit(context, item, snapshot) { ensureActive() }
                }
                savedState = snapshot
                onAppliedToCell(cellItem)
                exitEditor()
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                status = t("Not enough memory to apply. Try a smaller crop.",
                    "Memori tidak cukup untuk menerapkan. Coba crop lebih kecil.")
            } catch (_: Exception) {
                status = t("Couldn't apply to the collage cell. Your edit is still here.",
                    "Gagal menerapkan ke sel kolase. Editanmu masih ada.")
            } finally {
                saving = false
            }
        }
    }

    fun useImportedFilter(filter: FilmFilter) {
        shelf = shelfStore.select(filter.id)
        val manual = retuneLook(state.adj, 0f)
        commit(state.copy(adj = manual.copy(filterId = filter.id, filterIntensity = 1f)))
        tab = EditorTab.Preset
        importOpenOnSelect++
    }

    val lutPickerHost = LocalRayaDocumentPicker.current
    // LUT import/export ride the broker above the lock gate; the export
    // snapshot is the draft payload, so an immediate lock cannot lose it.
    RayaPickerResultEffect("editor-lut") { returned ->
        val host = lutPickerHost ?: return@RayaPickerResultEffect
        when (returned.request.kind) {
            RayaDocumentKind.Open -> {
                val uri = returned.uri
                if (uri != null) {
                    saving = true
                    exported = null
                    status = null
                    scope.launch {
                        try {
                            val filter = withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(uri)?.buffered()?.use { ImportedLuts.add(it) }
                                    ?: error("Cannot read LUT")
                            }
                            useImportedFilter(filter)
                            status = t("LUT imported", "LUT diimpor")
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: ImportedLutLimit) {
                            status = t("LUT library is full. Remove a LUT first.", "LUT Saya penuh. Hapus satu LUT dulu.")
                        } catch (_: IllegalArgumentException) {
                            status = t("Use a valid 3D .cube file.", "Pakai file 3D .cube yang valid.")
                        } catch (_: Exception) {
                            status = t("Couldn’t import this LUT.", "LUT ini tidak bisa diimpor.")
                        } finally {
                            saving = false
                        }
                    }
                }
            }
            RayaDocumentKind.Octet -> {
                val snapshot = host.takeDraft<EditAdjustments>("editor-lut", returned.request.token)
                val uri = returned.uri
                if (uri != null && snapshot == null) {
                    status = t("LUT data is no longer available, so nothing was written. The chosen file may be empty; export again.",
                        "Data LUT sudah tidak tersedia, jadi tidak ada yang ditulis. Berkas pilihan mungkin kosong; ekspor kembali.")
                } else if (uri != null && snapshot != null) {
                    saving = true
                    exported = null
                    status = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                val table = EditorColorLuts.colored(snapshot)
                                context.contentResolver.openOutputStream(uri)?.buffered()?.use {
                                    table.writeTo(it, "Raya Color")
                                } ?: error("Cannot write LUT")
                            }
                            status = t("LUT exported", "LUT diekspor")
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            status = t("Couldn’t export this LUT.", "LUT ini tidak bisa diekspor.")
                        } finally {
                            saving = false
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    confirmRemoveLut?.let { id ->
        RayaAlertDialog(
            editor = true,
            onDismissRequest = { confirmRemoveLut = null },
            title = { Text(t("Remove LUT?", "Hapus LUT?")) },
            text = { Text(t("Existing photos are unchanged. Drafts using this LUT will keep their manual edits.", "Foto asli tidak berubah. Edit manual pada draf tetap tersimpan.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemoveLut = null
                    scope.launch {
                        val manual = retuneLook(state.adj, 0f)
                        if (withContext(Dispatchers.IO) { ImportedLuts.remove(id) }) {
                            if (state.adj.filterId == id) commit(state.copy(adj = manual.copy(filterId = null, filterIntensity = 1f)))
                            status = t("LUT removed", "LUT dihapus")
                        }
                    }
                }) { Text(t("Remove", "Hapus")) }
            },
            dismissButton = { TextButton(onClick = { confirmRemoveLut = null }) { Text(t("Cancel", "Batal")) } },
        )
    }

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
                } catch (_: OutOfMemoryError) {
                    EditorPhotoLoad.Failed(PhotoLoadIssue.Memory)
                } catch (_: Exception) {
                    EditorPhotoLoad.Failed(PhotoLoadIssue.Unsupported)
                }
            }
        } ?: EditorPhotoLoad.Failed(null)
    }
    // A slow metadata lookup shouldn't delay decoding the image.
    val decodedBitmap = (photo as? EditorPhotoLoad.Ready)?.bitmap
    val bitmap = decodedBitmap.takeIf { draftReady && draftCandidate == null }
    fun startAutoEnhance() {
        val source = bitmap ?: return
        if (saving || closing || focus != null) return
        val scale = 36f / maxOf(source.width, source.height)
        val width = (source.width * scale).roundToInt().coerceIn(1, source.width)
        val height = (source.height * scale).roundToInt().coerceIn(1, source.height)
        val tiny = Bitmap.createScaledBitmap(source, width, height, true)
        val pixels = try {
            IntArray(width * height).also { tiny.getPixels(it, 0, width, 0, 0, width, height) }
        } finally {
            if (tiny !== source) tiny.recycle()
        }
        val target = autoPhotoTune(pixels, state.adj)
        if (target == state.adj) {
            exported = null
            status = t("No automatic adjustment suggested", "Tidak ada setelan otomatis yang disarankan")
            return
        }
        status = null
        exported = null
        pickingWhiteBalance = false
        whiteBalanceHint = null
        holdingOriginal = false
        openFocus(EditFocus.Auto)
        autoTarget = target
        autoStrength = .75f
        preview(state.copy(adj = blendAutoPhotoTune(state.adj, target, autoStrength)))
    }

    val lookPreviews = remember(decodedBitmap) { EditorLookPreviews(decodedBitmap) }

    CompositionLocalProvider(LocalEditorHaptics provides editorPrefs.settings.haptics) {
    BoxWithConstraints(Modifier.fillMaxSize().background(EditCanvas).navigationBarsPadding()) {
        val fontScale = LocalDensity.current.fontScale
        val layout = editorWorkspace(maxWidth.value, maxHeight.value, fontScale)
        // The portrait panel is measured to its content, with a cap for longer
        // tool lists. Don't reserve a fixed fraction of the screen for empty
        // controls; the preview gets every dp the current tool doesn't need.
        val controlsHeight = layout.controlsHeight(
            requested = if (focus != null) 176f + (fontScale - 1f).coerceAtLeast(0f) * 60f
                else Float.POSITIVE_INFINITY,
        ).dp
        val previewPane: @Composable (Modifier) -> Unit = { pane ->
            Column(pane, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = bitmap ?: decodedBitmap.takeIf { draftCandidate != null }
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
                                        PhotoLoadIssue.Memory -> t("Not enough memory to open photo", "Memori tidak cukup untuk membuka foto")
                                        PhotoLoadIssue.Unsupported -> if (item.rawFormat != null) {
                                            t("Can’t edit this RAW file", "Berkas RAW ini belum bisa diedit")
                                        } else t("Can’t open this photo", "Foto ini tidak bisa dibuka")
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
                                    RayaIcon(R.drawable.ic_raya_arrow_counter_clockwise_regular, null, Modifier.size(17.dp), EditBlue)
                                    Spacer(Modifier.width(7.dp))
                                    Text(t("Retry", "Coba lagi"))
                                }
                            }
                            is EditorPhotoLoad.Ready -> if (!draftReady) {
                                CircularProgressIndicator(Modifier.size(24.dp), color = EditBlue)
                            } else Unit
                        }
                    } else {
                        EditorPreview(
                            bitmap = bmp,
                            state = if (comparing || holdingOriginal) EditorState() else state,
                            cropMode = tab == EditorTab.Crop && focus == null && !(comparing || holdingOriginal || state.fitRatio != null || state.perspective),
                            onCropChange = { preview(state.copy(crop = it)) },
                            onCropCommit = { commit(state.copy(crop = it)) },
                            onCropCancel = { initial, previewed ->
                                // Roll back only the preview this gesture
                                // still owns, not a later reset/new crop.
                                if (state.crop == previewed) preview(state.copy(crop = initial))
                            },
                            onCompare = { holdingOriginal = it },
                            onNeutralSample = if (pickingWhiteBalance && !(comparing || holdingOriginal)) { pixels ->
                                val base = state.adj.copy(warmth = 0f, tint = 0f)
                                val result = editorWhiteBalance(pixels, colorMatrixFor(base),
                                    colorMatrixFor(base.copy(warmth = 1f)), colorMatrixFor(base.copy(tint = 1f)))
                                if (result != null) {
                                    commit(state.copy(adj = state.adj.copy(warmth = result.warmth, tint = result.tint)))
                                    pickingWhiteBalance = false
                                    whiteBalanceHint = null
                                } else whiteBalanceHint = t("Try a neutral midtone", "Coba area netral yang tidak terlalu gelap atau terang")
                            } else null,
                        )
                        if (pickingWhiteBalance) {
                            TextButton(onClick = {
                                pickingWhiteBalance = false
                                whiteBalanceHint = null
                            }, modifier = Modifier.align(Alignment.TopCenter)) {
                                Text(whiteBalanceHint ?: t("Tap a neutral area · Cancel", "Ketuk area netral · Batal"),
                                    color = Color.White, modifier = Modifier.background(Color(0xC0000000)).padding(6.dp))
                            }
                        }
                        if (comparing || holdingOriginal) Surface(
                            Modifier.align(Alignment.TopStart).padding(12.dp),
                            color = EditCanvas,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(t("Original", "Asli"), Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall, color = EditInk)
                        }
                    }
                }
                if (mode == EditorMode.CollageCell) Text(
                    t("Editing one collage photo. Done applies it to its cell.",
                        "Mengedit satu foto kolase. Selesai menerapkan ke selnya."),
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall, color = EditMuted,
                )
                (status ?: when {
                    draftReadFailed && mode == EditorMode.CollageCell ->
                        t("Couldn't open your previous draft. It's untouched; Done still applies this edit to the cell.",
                            "Draf lama tidak bisa dibuka, tapi tetap utuh. Selesai tetap menerapkan edit ini ke sel.")
                    draftReadFailed -> t("Couldn't open your previous draft. It's untouched; save a copy of this edit.",
                        "Draf lama tidak bisa dibuka, tapi tetap utuh. Simpan salinan edit ini.")
                    autoDraftFailed && mode == EditorMode.CollageCell ->
                        t("Draft recovery could not be saved. Tap Done to apply this edit to the collage cell.",
                            "Draf pemulihan gagal disimpan. Ketuk Selesai untuk menerapkan edit ini ke sel kolase.")
                    autoDraftFailed -> t("Draft recovery could not be saved. Export a copy to preserve your work.",
                        "Draf pemulihan gagal disimpan. Ekspor salinan untuk menyimpan hasil edit.")
                    else -> null
                })?.let { label ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f).padding(vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium, color = EditMuted)
                        exported?.let { (uri, mime) ->
                            TextButton(onClick = { openSavedMedia(context, uri, mime) }) {
                                Text(t("Open copy", "Buka salinan"), color = EditBlue)
                            }
                        }
                    }
                }
            }
        }
        val selectTab: (EditorTab) -> Unit = {
            pickingWhiteBalance = false
            whiteBalanceHint = null
            comparing = false
            holdingOriginal = false
            tab = it
        }
        val toolsPane: @Composable (Modifier) -> Unit = { pane ->
            val panelScroll = androidx.compose.runtime.key(tab, focus, lightCurves, gradeMode, filmEffects) { rememberScrollState() }
            Column(
                pane.background(EditPanel),
                verticalArrangement = Arrangement.Bottom,
            ) {
                if (!layout.sideBySide) HorizontalDivider(color = EditBorder)
                if (focus == null && !layout.shortLandscape) EditorDock(tab = tab, onSelect = selectTab)
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = layout.sideBySide)
                        .verticalScroll(panelScroll),
                    verticalArrangement = if (focus == null) Arrangement.Top else Arrangement.Center,
                ) {
                    when (focus) {
                        EditFocus.Auto -> {
                            EditorDial(
                                label = t("Auto Enhance", "Sempurnakan otomatis"),
                                cue = null,
                                value = autoStrength,
                                range = 0f..1f,
                                onChange = { amount ->
                                    val base = baseline
                                    val tuned = autoTarget
                                    if (base != null && tuned != null) {
                                        autoStrength = amount
                                        preview(base.copy(adj = blendAutoPhotoTune(base.adj, tuned, amount)))
                                    }
                                },
                                valueText = { "${(it * 100).roundToInt()}%" },
                            )
                        }
                        EditFocus.Strength -> {
                            val name = FilmFilters.byId(state.adj.filterId)?.let(::presetDisplayName).orEmpty()
                            EditorDial(
                                label = "$name · ${t("Strength", "Intensitas")}",
                                cue = null,
                                value = state.adj.filterIntensity,
                                range = 0f..1f,
                                onChange = { preview(state.copy(adj = retuneLook(committed.adj, it))) },
                                valueText = { "${(it * 100).roundToInt()}%" },
                            )
                        }
                        null -> when (tab) {
                            EditorTab.Film -> panelState.SaveableStateProvider("film") {
                                EditorPanelSwitch(t("Film", "Film"), R.drawable.ic_raya_image_regular, t("Detail", "Detail"), R.drawable.ic_raya_sliders_horizontal_regular, !filmEffects) {
                                    filmEffects = !it
                                }
                                if (filmEffects) FilmPanel(
                                    state = state.adj,
                                    onPreview = { preview(state.copy(adj = it)) },
                                    onCommit = { commit(state.copy(adj = it)) },
                                    spacious = layout.spaciousInspector,
                                ) else AdjustPanel(
                                    adj = state.adj, group = AdjustmentGroup.Detail,
                                    spacious = layout.spaciousInspector,
                                    onPreview = { preview(state.copy(adj = it)) },
                                    onCommit = { commit(state.copy(adj = it)) },
                                    onPickNeutral = {},
                                )
                            }
                            EditorTab.Adjust -> panelState.SaveableStateProvider("adjust") {
                                EditorPanelSwitch(t("Light", "Cahaya"), R.drawable.ic_raya_sun_regular, t("Curves", "Kurva"), R.drawable.ic_raya_curve, lightCurves) {
                                    lightCurves = it
                                }
                                if (lightCurves) GradePanel(
                                    grade = state.adj.colorGrade,
                                    mode = GradeMode.Curves,
                                    shortLandscape = layout.shortLandscape,
                                    onPreview = { preview(state.copy(adj = state.adj.copy(colorGrade = it))) },
                                    onCommit = { commit(state.copy(adj = state.adj.copy(colorGrade = it))) },
                                ) else AdjustPanel(
                                    group = AdjustmentGroup.Tone,
                                    adj = state.adj,
                                    spacious = layout.spaciousInspector,
                                    onPreview = { preview(state.copy(adj = it)) },
                                    onCommit = { commit(state.copy(adj = it)) },
                                    onPickNeutral = {
                                        comparing = false
                                        pickingWhiteBalance = true
                                        whiteBalanceHint = null
                                    },
                                )
                            }
                            EditorTab.Grade -> panelState.SaveableStateProvider("grade") {
                                EditorGradeSwitch(gradeMode) {
                                    pickingWhiteBalance = false
                                    gradeMode = it
                                }
                                if (gradeMode == GradeMode.Balance) AdjustPanel(
                                    adj = state.adj, group = AdjustmentGroup.Color,
                                    spacious = layout.spaciousInspector,
                                    onPreview = { preview(state.copy(adj = it)) },
                                    onCommit = { commit(state.copy(adj = it)) },
                                    onPickNeutral = {
                                        comparing = false
                                        pickingWhiteBalance = true
                                        whiteBalanceHint = null
                                    },
                                ) else GradePanel(
                                    grade = state.adj.colorGrade,
                                    mode = gradeMode,
                                    shortLandscape = layout.shortLandscape,
                                    spacious = layout.spaciousInspector,
                                    onPreview = { preview(state.copy(adj = state.adj.copy(colorGrade = it))) },
                                    onCommit = { commit(state.copy(adj = state.adj.copy(colorGrade = it))) },
                                )
                            }
                            EditorTab.Preset -> panelState.SaveableStateProvider("presets") {
                                FiltersPanel(
                                    bitmap = bitmap,
                                    lookPreviews = lookPreviews,
                                    smartEditorSuggestions = smartEditorSuggestions,
                                    adj = state.adj,
                                    shelf = shelf,
                                    openImported = importOpenOnSelect,
                                    spacious = layout.spaciousInspector,
                                    onToggleFavorite = { id -> shelf = shelfStore.toggleFavorite(id) },
                                    onStrength = { openFocus(EditFocus.Strength) },
                                    onSelect = { filter, strength ->
                                        if (filter != null && filter.id == state.adj.filterId) {
                                            openFocus(EditFocus.Strength)
                                        } else {
                                            if (filter != null) shelf = shelfStore.select(filter.id)
                                            commit(
                                                state.copy(
                                                    adj = if (ImportedLuts.byId(filter?.id) != null) {
                                                        retuneLook(state.adj, 0f).copy(filterId = filter?.id, filterIntensity = strength)
                                                    } else applyLook(state.adj, filter, strength),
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
                if (focus != null) {
                    HorizontalDivider(color = EditBorder)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ChromeCircleButton(
                            icon = R.drawable.ic_raya_x_regular,
                            contentDescription = t("Cancel adjustment", "Batal setelan"),
                            onClick = { endFocus(keep = false) },
                            tint = EditInk,
                            containerColor = EditChromeContainer,
                            borderColor = EditChromeHairline,
                        )
                        TextButton(
                            onClick = { endFocus(keep = true) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = EditBlue),
                        ) {
                            RayaIcon(R.drawable.ic_raya_check_regular, null, Modifier.size(18.dp), EditBlue)
                            Spacer(Modifier.width(6.dp))
                            Text(t("Apply", "Terapkan"))
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().background(EditCanvas).padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChromeCircleButton(
                        icon = if (chrome.backReturnsToCollage) R.drawable.ic_arrow_back
                        else R.drawable.ic_raya_x_regular,
                        contentDescription = if (chrome.backReturnsToCollage)
                            t("Back to collage", "Kembali ke kolase")
                        else t("Close editor", "Tutup editor"),
                        onClick = { requestBack() },
                        enabled = !saving && !closing,
                        tint = EditInk,
                        containerColor = EditChromeContainer,
                        borderColor = EditChromeHairline,
                    )
                    if (focus == null) ChromeCircleButton(
                        icon = R.drawable.ic_raya_sparkle_regular,
                        contentDescription = t("Auto Enhance", "Sempurnakan otomatis"),
                        onClick = ::startAutoEnhance,
                        enabled = bitmap != null && !saving && !closing,
                        tint = if (bitmap != null && !saving && !closing) EditBlue else EditMuted.copy(alpha = .45f),
                        containerColor = EditChromeContainer,
                        borderColor = EditChromeHairline,
                    )
                    if (bitmap != null) ChromeCircleButton(
                        onClick = { comparing = !comparing },
                        modifier = Modifier.semantics { selected = comparing },
                        containerColor = EditChromeContainer,
                        borderColor = EditChromeHairline,
                    ) {
                        Box(Modifier.fillMaxSize().semantics {
                            contentDescription = if (comparing) t("Show edited photo", "Lihat hasil edit")
                            else t("Compare with original", "Bandingkan dengan foto asli")
                        }, contentAlignment = Alignment.Center) {
                            CompareGlyph(if (comparing || holdingOriginal) EditBlue else EditInk)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (layout.inlineHistory && focus == null) {
                        ChromeCircleButton(
                            icon = R.drawable.ic_raya_arrow_u_up_left_regular,
                            contentDescription = t("Undo", "Urungkan"),
                            onClick = ::undo,
                            enabled = history.isNotEmpty() && !saving,
                            tint = if (history.isNotEmpty() && !saving) EditInk else EditMuted.copy(alpha = 0.45f),
                            containerColor = EditChromeContainer,
                            borderColor = EditChromeHairline,
                        )
                        ChromeCircleButton(
                            icon = R.drawable.ic_raya_arrow_u_up_right_regular,
                            contentDescription = t("Redo", "Ulangi"),
                            onClick = ::redo,
                            enabled = redoStack.isNotEmpty() && !saving,
                            tint = if (redoStack.isNotEmpty() && !saving) EditInk else EditMuted.copy(alpha = 0.45f),
                            containerColor = EditChromeContainer,
                            borderColor = EditChromeHairline,
                        )
                    }
                    if (focus == null) Box {
                        ChromeCircleButton(
                            icon = R.drawable.ic_raya_dots_three_light,
                            contentDescription = t("More", "Lainnya"),
                            onClick = { showMore = true },
                            enabled = !saving,
                            tint = EditInk,
                            containerColor = EditChromeContainer,
                            borderColor = EditChromeHairline,
                        )
                        RayaDropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                            if (!layout.inlineHistory) {
                                RayaDropdownMenuItem(
                                    text = { Text(t("Undo", "Urungkan")) },
                                    leadingIcon = { RayaIcon(R.drawable.ic_raya_arrow_u_up_left_regular, null) },
                                    enabled = history.isNotEmpty(),
                                    onClick = { showMore = false; undo() },
                                )
                                RayaDropdownMenuItem(
                                    text = { Text(t("Redo", "Ulangi")) },
                                    leadingIcon = { RayaIcon(R.drawable.ic_raya_arrow_u_up_right_regular, null) },
                                    enabled = redoStack.isNotEmpty(),
                                    onClick = { showMore = false; redo() },
                                )
                            }
                            RayaDropdownMenuItem(
                                text = { Text(t("Saved recipes", "Resep tersimpan")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_notebook_light, null) },
                                enabled = bitmap != null,
                                onClick = { showMore = false; showRecipes = true },
                            )
                            if (draftSession?.verifiedSource != null && item.id >= 0) {
                                RayaDropdownMenuItem(
                                    text = { Text(t("Edit variations", "Variasi edit")) },
                                    leadingIcon = { RayaIcon(R.drawable.ic_raya_stack_light, null) },
                                    enabled = bitmap != null && draftReady && draftCandidate == null && !reviewingVariantScope,
                                    onClick = { showMore = false; showVariants = true },
                                )
                            }
                            RayaDropdownMenuItem(
                                text = { Text(t("Import LUT", "Impor LUT")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_folder_light, null) },
                                enabled = bitmap != null,
                                onClick = {
                                    showMore = false
                                    if (lutPickerHost?.launch("editor-lut", RayaDocumentKind.Open,
                                            mimeTypes = arrayOf("*/*")) != true)
                                        status = t("The file picker is unavailable.", "Pemilih file tidak tersedia.")
                                },
                            )
                            // Menu ekspor berkas hanya di mode mandiri;
                            // mode sel kolase tidak mengekspor apa pun.
                            if (chrome.showExportMenuItems) RayaDropdownMenuItem(
                                text = { Text(t("Export color as LUT", "Ekspor warna sebagai LUT")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_sliders_horizontal_regular, null) },
                                enabled = bitmap != null,
                                onClick = {
                                    showMore = false
                                    val lookName = FilmFilters.byId(state.adj.filterId)
                                        ?.let(::presetDisplayName)
                                        ?.replace(Regex("[^A-Za-z0-9]+"), "-")?.trim('-')
                                        ?.takeIf { it.isNotEmpty() }
                                    if (lutPickerHost?.launchWithDraft("editor-lut", RayaDocumentKind.Octet,
                                            name = lookName?.let { "Raya-$it.cube" } ?: "Raya-Color.cube",
                                            draftPayload = state.adj) != true)
                                        status = t("The file picker is unavailable.", "Pemilih file tidak tersedia.")
                                },
                            )
                            if (ImportedLuts.byId(state.adj.filterId) != null) {
                                RayaDropdownMenuItem(
                                    text = { Text(t("Remove this LUT", "Hapus LUT ini")) },
                                    leadingIcon = { RayaIcon(R.drawable.ic_raya_trash_light, null) },
                                    onClick = { showMore = false; confirmRemoveLut = state.adj.filterId },
                                )
                            }
                            RayaDropdownMenuItem(
                                text = { Text(t("Copy tone for batch", "Salin tone untuk foto lain")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_copy_light, null) },
                                enabled = bitmap != null && state.adj != EditAdjustments(),
                                onClick = {
                                    showMore = false
                                    BatchToneClipboard.copy(state.adj)
                                    exported = null
                                    status = t("Tone copied", "Tone disalin")
                                },
                            )
                            RayaDropdownMenuItem(
                                text = { Text(t("Paste tone", "Tempel tone")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_sliders_horizontal_regular, null) },
                                enabled = bitmap != null && copiedTone != null,
                                onClick = {
                                    showMore = false
                                    copiedTone?.let { tone ->
                                        commit(state.copy(adj = tone.copy(
                                            timestamp = state.adj.timestamp, timestampText = state.adj.timestampText,
                                        )))
                                        exported = null
                                        status = t("Tone applied", "Tone ditempel")
                                    }
                                },
                            )
                            RayaDropdownMenuItem(
                                text = { Text(t("Reset all edits", "Atur ulang semua editan")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_arrow_counter_clockwise_regular, null) },
                                enabled = dirty,
                                onClick = { showMore = false; commit(EditorState()) },
                            )
                        }
                    }
                    val canSave = bitmap != null && !saving && !closing && focus == null
                    // Aksi utama mengikuti mode: Export salinan di mode
                    // mandiri, Selesai menerapkan ke sel di mode kolase.
                    val primaryLabel = when {
                        saving && mode == EditorMode.CollageCell -> t("Applying…", "Menerapkan…")
                        saving -> t("Saving…", "Menyimpan…")
                        mode == EditorMode.CollageCell -> t("Done", "Selesai")
                        else -> t("Export", "Ekspor")
                    }
                    val primaryDescription = if (mode == EditorMode.CollageCell)
                        t("Done, apply to collage cell", "Selesai, terapkan ke sel kolase")
                    else primaryLabel
                    val primaryIcon = if (mode == EditorMode.CollageCell)
                        R.drawable.ic_raya_check_regular else R.drawable.ic_raya_copy_light
                    val onPrimary: () -> Unit = {
                        if (chrome.primaryAction == EditorPrimaryAction.ApplyToCell) applyToCell()
                        else showExport = true
                    }
                    if (layout.iconOnlyExport) ChromeCircleButton(
                        onClick = onPrimary,
                        enabled = canSave,
                        modifier = Modifier.semantics { contentDescription = primaryDescription },
                        containerColor = EditChromeContainer,
                        borderColor = EditChromeHairline,
                    ) {
                        if (saving) CircularProgressIndicator(Modifier.size(14.dp), color = EditBlue, strokeWidth = 2.dp)
                        else RayaIcon(primaryIcon, null, Modifier.size(22.dp),
                            if (canSave) EditBlue else EditMuted.copy(alpha = .45f))
                    } else Button(
                        enabled = canSave,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditBlue,
                            contentColor = EditCanvas,
                            disabledContainerColor = EditPanel,
                            disabledContentColor = EditMuted.copy(alpha = 0.45f),
                        ),
                        onClick = onPrimary,
                        modifier = Modifier.heightIn(min = 48.dp)
                            .semantics { contentDescription = primaryDescription },
                    ) {
                        if (saving) {
                            CircularProgressIndicator(Modifier.size(14.dp), color = EditCanvas, strokeWidth = 2.dp)
                        } else {
                            RayaIcon(
                                primaryIcon,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = if (canSave) EditCanvas else EditMuted.copy(alpha = 0.45f),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            primaryLabel,
                            maxLines = 1,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (bitmap == null) {
                previewPane(Modifier.weight(1f).fillMaxWidth())
            } else if (layout.sideBySide) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    if (layout.shortLandscape && focus == null) {
                        // A horizontal dock below the image leaves the inspector's
                        // scarce vertical area for adjustments rather than navigation.
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            previewPane(Modifier.weight(1f).fillMaxWidth())
                            EditorDock(tab = tab, iconOnly = true, onSelect = selectTab)
                        }
                    } else previewPane(Modifier.weight(1f).fillMaxHeight())
                    Box(Modifier.width(1.dp).fillMaxHeight().background(EditBorder))
                    toolsPane(Modifier.width(layout.inspectorWidth.dp).fillMaxHeight())
                }
            } else {
                previewPane(Modifier.weight(1f).fillMaxWidth())
                toolsPane(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth()
                        .heightIn(max = controlsHeight).align(Alignment.CenterHorizontally),
                )
            }
        }
    }
    }
    if (chrome.showExport && showExport && bitmap != null) EditorExportSheet(
        onDismiss = { showExport = false },
        onExport = export@{ options ->
            if (saving || closing || !showExport) return@export
            showExport = false
            saving = true
            status = null
            exported = null
            val snapshot = state
            scope.launch {
                try {
                    val uri = withContext(Dispatchers.IO) {
                        saveEdited(context, item, snapshot, options) { ensureActive() }
                    }
                    savedState = snapshot
                    exported = uri to options.format.mimeType
                    status = t("Copy saved", "Salinan tersimpan")
                    vm.reload()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: OutOfMemoryError) {
                    status = t("Not enough memory to save. Try a smaller size.", "Memori tidak cukup. Coba ukuran lebih kecil.")
                } catch (_: Exception) {
                    status = t("Couldn’t save the copy.", "Salinan gagal disimpan.")
                } finally {
                    saving = false
                }
            }
        },
    )
    if (showRecipes && bitmap != null) EditorRecipeDialog(
        current = state.adj,
        onApply = { recipe ->
            commit(state.copy(adj = recipe.copy(timestamp = state.adj.timestamp, timestampText = state.adj.timestampText)))
        },
        onDismiss = { showRecipes = false },
    )
    val variantSource = draftSession?.verifiedSource
    if (showVariants && bitmap != null && variantSource != null && item.id >= 0 &&
        draftReady && draftCandidate == null && !reviewingVariantScope && !closing && !saving) {
        SavedLookVariantsDialog(
            item = item, source = variantSource, current = state,
            onApply = { snapshot ->
                // Explicit Apply is a normal, undoable edit. Never clear or
                // replace a separate pending recovery draft silently.
                if (draftSession?.verifiedSource == variantSource && draftReady &&
                    draftCandidate == null && !reviewingVariantScope && !closing && !saving) {
                    commit(snapshot)
                    showVariants = false
                }
            },
            onDismiss = { showVariants = false },
        )
    }
    draftCandidate?.takeIf { decodedBitmap != null }?.let { draft ->
        RayaAlertDialog(
            editor = true,
            onDismissRequest = { if (!closing) onBack() },
            title = { Text(t("Resume your edit?", "Lanjut editan?")) },
            text = { Text(t("Your unsaved edit is here, including Undo and Redo.",
                "Edit yang belum disimpan masih ada, termasuk riwayat Urungkan dan Ulangi.")) },
            confirmButton = {
                TextButton(enabled = !closing, onClick = {
                    state = draft.state
                    committed = draft.state
                    history = draft.history
                    redoStack = draft.redo
                    draftCandidate = null
                }) { Text(t("Resume", "Lanjut")) }
            },
            dismissButton = {
                TextButton(
                    enabled = !closing,
                    onClick = {
                        closing = true
                        scope.launch {
                            val session = draftSession
                            withContext(Dispatchers.IO) { session?.discard() }
                            draftCandidate = null
                            closing = false
                        }
                    },
                ) { Text(t("Start over", "Mulai ulang")) }
            },
        )
    }
    if (showDiscard) {
        RayaEditorExitDialog(
            canKeepDraft = draftSession != null,
            saving = closing,
            draftWriteFailed = draftWriteFailed,
            onKeepEditing = { showDiscard = false },
            onKeepDraft = { saveDraftAndExit() },
            onDiscard = { showDiscard = false; exitEditor() },
        )
    }
}

@Composable
private fun EditorDock(tab: EditorTab, iconOnly: Boolean = false, onSelect: (EditorTab) -> Unit) {
    val tabs = listOf(
        Triple(EditorTab.Preset, R.drawable.ic_raya_images_light, t("Presets", "Preset")),
        Triple(EditorTab.Adjust, R.drawable.ic_raya_sun_regular, t("Light", "Cahaya")),
        Triple(EditorTab.Grade, R.drawable.ic_raya_palette_light, t("Color", "Warna")),
        Triple(EditorTab.Film, R.drawable.ic_raya_image_regular, t("Effects", "Efek")),
        Triple(EditorTab.Crop, R.drawable.ic_raya_crop_regular, t("Crop", "Potong")),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        // 310dp = five 62dp tiles; the longest label plus its padding
        // fits one tile at 100% text, so a 320dp tablet inspector shows
        // every tab instead of scrolling the dock.
        val fits = if (iconOnly) maxWidth >= 248.dp else maxWidth >= (310 * fontScale.coerceAtLeast(1f)).dp
        val tile: @Composable (Triple<EditorTab, Int, String>, Modifier) -> Unit = { item, modifier ->
            val (value, icon, label) = item
            val selected = value == tab
            Box(
                modifier.heightIn(min = 52.dp)
                    .padding(horizontal = if (fits) 2.dp else 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .rippleClip()
                        .background(if (selected) EditBlue.copy(alpha = .16f) else Color.Transparent)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(value) })
                        .semantics { contentDescription = label }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    RayaIcon(icon, null, Modifier.size(22.dp), if (selected) EditBlue else EditMuted)
                    if (!iconOnly) Text(
                        label, style = MaterialTheme.typography.labelSmall,
                        color = if (selected) EditBlue else EditMuted,
                        modifier = Modifier.clearAndSetSemantics {},
                        maxLines = 1, softWrap = false,
                    )
                }
            }
        }
        if (fits) {
            Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 4.dp)) {
                tabs.forEach { item -> tile(item, Modifier.weight(1f)) }
            }
        } else {
            // Natural-width labels at 200% text scale instead of splitting or clipping
            // one word across five fixed-width columns.
            val strip = rememberLazyListState()
            LaunchedEffect(tab) {
                val index = tabs.indexOfFirst { it.first == tab }
                if (index >= 0 && strip.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset >= 0 &&
                        it.offset + it.size <= strip.layoutInfo.viewportEndOffset }) {
                    strip.scrollToItem(index)
                }
            }
            LazyRow(Modifier.fillMaxWidth().selectableGroup(), state = strip,
                contentPadding = PaddingValues(horizontal = 4.dp)) {
                items(tabs, key = { it.first.name }) { item -> tile(item, Modifier.widthIn(min = 48.dp)) }
            }
        }
    }
}

@Composable
private fun CompareGlyph(tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 20f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        drawRect(tint, p(2f, 4f), Size(16f * u, 12f * u), style = Stroke(1.35f * u))
        drawLine(tint, p(10f, 2f), p(10f, 18f), 1.35f * u)
        drawRect(tint.copy(alpha = 0.48f), p(11f, 5f), Size(6f * u, 10f * u))
    }
}

/** Icon-first tool target; active sliders supply the full readable label below. */
@Composable
private fun EditorToolIcon(
    label: String,
    selected: Boolean,
    modified: Boolean = false,
    showLabel: Boolean = false,
    stackLabel: Boolean = false,
    onClick: () -> Unit,
    glyph: @Composable (Color) -> Unit,
) {
    Box(
        Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (selected || modified) EditBlue else EditMuted
        val pill = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).rippleClip()
            .background(if (selected) EditBlue.copy(alpha = .16f) else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = label }
        val caption: @Composable () -> Unit = {
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = if (selected) EditBlue else EditMuted, maxLines = 1, softWrap = false,
                modifier = Modifier.clearAndSetSemantics {})
        }
        if (showLabel && stackLabel) {
            Column(
                pill.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                glyph(tint)
                Spacer(Modifier.height(3.dp))
                caption()
            }
        } else {
            Row(
                pill.padding(horizontal = if (showLabel) 10.dp else 0.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                glyph(tint)
                if (showLabel) {
                    Spacer(Modifier.width(5.dp))
                    caption()
                }
            }
        }
        if (modified && !selected) Box(
            Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 7.dp)
                .size(4.dp).clip(CircleShape).background(EditBlue),
        )
    }
}

@Composable
private fun ToolPill(label: String, selected: Boolean, modified: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (modified) "$label •" else label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) EditBlue else EditMuted,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.heightIn(min = 48.dp).rippleClip()
                .background(if (selected) EditBlue.copy(alpha = .16f) else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
        )
    }
}

private data class AdvancedPreviewResult(val bitmap: Bitmap? = null, val pending: Boolean = false, val failed: Boolean = false)
private val editorPreviewWorker = Dispatchers.Default.limitedParallelism(1)

@Composable
private fun EditorPreview(
    bitmap: Bitmap,
    state: EditorState,
    cropMode: Boolean,
    onCropChange: (NormalizedCrop) -> Unit,
    onCropCommit: (NormalizedCrop) -> Unit,
    onCropCancel: (NormalizedCrop, NormalizedCrop) -> Unit,
    onCompare: (Boolean) -> Unit,
    onNeutralSample: ((IntArray) -> Unit)? = null,
) {
    val pixelCrop = remember(bitmap, state.crop, state.pixelAspect, state.rotationQuarters) {
        editorPixelCrop(bitmap.width, bitmap.height, state.crop, state.pixelAspect, state.rotationQuarters)
    }
    val sourceCrop = remember(pixelCrop) { Rect(pixelCrop.left, pixelCrop.top, pixelCrop.right, pixelCrop.bottom) }
    val frame = remember(sourceCrop, state.fitRatio, state.rotationQuarters) {
        editorCanvasFit(sourceCrop.width(), sourceCrop.height(), state.fitRatio, state.rotationQuarters, maxEdge = 960)
    }
    val displayAspect = frame.width.toFloat() / frame.height
    val matrix = remember(state.adj) { colorMatrixFor(state.adj) }
    val matrixKey = remember(matrix) { matrix.toList() }
    val hasAdvanced = (state.adj.filterId != null) || !state.adj.colorGrade.isIdentity || state.adj.glow > 0f || state.adj.halation > 0f || abs(state.adj.sharpness) > 0.01f
    val previewGeometry = listOf(state.crop, state.aspect, state.rotationQuarters, state.flipped, state.straightenDeg, state.fitRatio, state.horizontalPerspective, state.verticalPerspective)
    // No key() reset: produceState keeps its value across producer restarts,
    // so crop/slider drags keep the previous advanced bitmap on screen
    // (debounced 48ms) instead of blinking back to the matrix preview.
    val advanced = produceState(
        AdvancedPreviewResult(), bitmap, previewGeometry, matrixKey,
        state.adj.filterId, state.adj.filterIntensity, state.adj.colorGrade,
        state.adj.glow, state.adj.halation, state.adj.sharpness,
    ) {
        if (!hasAdvanced) {
            value = AdvancedPreviewResult()
            return@produceState
        }
        value = value.copy(pending = true, failed = false)
        delay(48)
        value = try {
            AdvancedPreviewResult(withContext(editorPreviewWorker) {
                renderAdvancedPreview(bitmap, sourceCrop, frame, state)
            })
        } catch (e: CancellationException) {
            throw e
        } catch (_: OutOfMemoryError) {
            value.copy(pending = false, failed = true)
        } catch (_: Exception) {
            value.copy(pending = false, failed = true)
        }
    }.value
    val currentCrop by rememberUpdatedState(state.crop)
    val currentRotation by rememberUpdatedState(state.rotationQuarters)
    val currentFlip by rememberUpdatedState(state.flipped)
    val currentAspect by rememberUpdatedState(state.aspect)
    val currentOnCropChange by rememberUpdatedState(onCropChange)
    val currentOnCropCommit by rememberUpdatedState(onCropCommit)
    val currentOnCropCancel by rememberUpdatedState(onCropCancel)
    val currentOnCompare by rememberUpdatedState(onCompare)
    val currentSample by rememberUpdatedState(onNeutralSample)
    val sampleEnabled = onNeutralSample != null
    val sampleAtCurrentFrame by rememberUpdatedState<(Float, Float) -> IntArray>({ x, y ->
        sampleEditorFrame(bitmap, sourceCrop, frame, state.rotationQuarters, state.flipped,
            state.straightenDeg, state.horizontalPerspective, state.verticalPerspective, x, y)
    })
    val matrixPaint = remember(matrix) { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix(matrix))
    } }
    Box(
        Modifier
            .aspectRatio(displayAspect.coerceIn(0.01f, 100f))
            .semantics {
                contentDescription = if (cropMode) t("Crop preview. Drag corners or edges to resize, drag inside to move, pinch to zoom.", "Pratinjau crop. Tarik sudut atau sisi untuk mengubah ukuran, geser bagian dalam untuk memindah, cubit untuk zoom.") else t("Photo preview", "Pratinjau foto")
            }
            .clipToBounds()
            .background(Color.Black)
            .pointerInput(cropMode, sampleEnabled) {
                if (sampleEnabled) {
                    detectTapGestures(onTap = { point ->
                        if (size.width > 0 && size.height > 0) {
                            currentSample?.invoke(sampleAtCurrentFrame(point.x / size.width, point.y / size.height))
                        }
                    })
                } else if (cropMode) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var crop = currentCrop
                        // Handle sudut/sisi: zona sentuh minimal 44dp di tepi kotak.
                        var handle = if (size.width > 0 && size.height > 0) {
                            editorCropHandleAt(
                                down.position.x / size.width,
                                down.position.y / size.height,
                                (44.dp.toPx() / size.width).coerceAtMost(0.25f),
                                (44.dp.toPx() / size.height).coerceAtMost(0.25f),
                            )
                        } else null
                        var lastPosition = down.position
                        val initialCrop = crop
                        var changed = false
                        var completed = false
                        try {
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.any { it.isConsumed }) {
                                    break
                                }
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size > 1) handle = null
                                val activeHandle = handle
                                if (activeHandle != null && pressed.size == 1 &&
                                    size.width > 0 && size.height > 0
                                ) {
                                    val position = pressed.first().position
                                    val delta = position - lastPosition
                                    lastPosition = position
                                    if (delta != Offset.Zero) {
                                        crop = dragEditorCrop(
                                            crop, activeHandle,
                                            delta.x / size.width, delta.y / size.height,
                                            currentRotation, currentFlip,
                                            lockAspect = currentAspect != EditorCropAspect.Free,
                                        )
                                        changed = changed || crop != initialCrop
                                        currentOnCropChange(crop)
                                    }
                                    event.changes.forEach { it.consume() }
                                    if (event.changes.none { it.pressed }) {
                                        if (changed) currentOnCropCommit(crop)
                                        completed = true
                                        break
                                    }
                                    continue
                                }
                                if (pressed.size == 1) lastPosition = pressed.first().position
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
                                if (event.changes.none { it.pressed }) {
                                    if (changed) currentOnCropCommit(crop)
                                    completed = true
                                    break
                                }
                            } while (true)
                        } finally {
                            // Compose can cancel the coroutine itself (e.g.
                            // resizing or predictive back), not only deliver
                            // a consumed pointer event. Undo only this
                            // gesture's preview if it is still current.
                            if (!completed && changed)
                                currentOnCropCancel(initialCrop, crop)
                        }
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
            val rendered = advanced.bitmap.takeIf { hasAdvanced }
            if (rendered != null) {
                drawImage(rendered.asImageBitmap(),
                    dstSize = androidx.compose.ui.unit.IntSize(size.width.roundToInt(), size.height.roundToInt()))
            } else {
                val target = drawContext.canvas.nativeCanvas
                val saved = target.save()
                try {
                    target.scale(size.width / frame.width, size.height / frame.height)
                    target.drawColor(if (frame.padded || state.perspective) EDITOR_CANVAS_NEUTRAL else android.graphics.Color.BLACK)
                    drawEditorFramedBitmap(target, bitmap, sourceCrop, frame, state.rotationQuarters, state.flipped,
                        state.straightenDeg, state.horizontalPerspective, state.verticalPerspective, matrixPaint)
                } finally { target.restoreToCount(saved) }
            }
            drawToneDecorations(
                drawContext.canvas.nativeCanvas,
                RectF(0f, 0f, size.width, size.height),
                state.adj,
            )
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
                // Handle sudut (L) dan sisi (pil) yang bisa ditarik.
                val handleLen = 28.dp.toPx().coerceAtMost(minOf(size.width, size.height) / 3f)
                val handleStroke = 4.dp.toPx()
                val handleColor = Color.White
                fun corner(x: Float, y: Float, sx: Float, sy: Float) {
                    drawLine(handleColor, Offset(x, y), Offset(x + sx * handleLen, y), handleStroke)
                    drawLine(handleColor, Offset(x, y), Offset(x, y + sy * handleLen), handleStroke)
                }
                corner(0f, 0f, 1f, 1f)
                corner(size.width, 0f, -1f, 1f)
                corner(0f, size.height, 1f, -1f)
                corner(size.width, size.height, -1f, -1f)
                val pillW = 36.dp.toPx()
                val pillH = 6.dp.toPx()
                drawRoundRect(handleColor, Offset(size.width / 2f - pillW / 2f, 0f),
                    androidx.compose.ui.geometry.Size(pillW, pillH),
                    androidx.compose.ui.geometry.CornerRadius(pillH / 2f, pillH / 2f))
                drawRoundRect(handleColor, Offset(size.width / 2f - pillW / 2f, size.height - pillH),
                    androidx.compose.ui.geometry.Size(pillW, pillH),
                    androidx.compose.ui.geometry.CornerRadius(pillH / 2f, pillH / 2f))
                drawRoundRect(handleColor, Offset(0f, size.height / 2f - pillW / 2f),
                    androidx.compose.ui.geometry.Size(pillH, pillW),
                    androidx.compose.ui.geometry.CornerRadius(pillH / 2f, pillH / 2f))
                drawRoundRect(handleColor, Offset(size.width - pillH, size.height / 2f - pillW / 2f),
                    androidx.compose.ui.geometry.Size(pillH, pillW),
                    androidx.compose.ui.geometry.CornerRadius(pillH / 2f, pillH / 2f))
            }
        }
        var showPreviewWait by remember { mutableStateOf(false) }
        LaunchedEffect(advanced.pending, hasAdvanced) {
            showPreviewWait = false
            if (hasAdvanced && advanced.pending) {
                delay(180)
                showPreviewWait = true
            }
        }
        if (hasAdvanced && (showPreviewWait || advanced.failed)) {
            Surface(Modifier.align(Alignment.BottomEnd).padding(8.dp), color = EditCanvas,
                shape = RoundedCornerShape(6.dp)) {
                Text(
                    if (advanced.failed) t("Full preview unavailable", "Pratinjau penuh tidak tersedia")
                    else t("Updating preview…", "Memperbarui pratinjau…"),
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall, color = EditInk,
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
    neutral: Float = 0f,
    displayScale: Float = 100f,
) {
    var dragValue by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    var exactInput by remember(label) { mutableStateOf<String?>(null) }
    val enabledHaptics = LocalEditorHaptics.current
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(value) { if (!dragging) dragValue = value }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = EditInk)
            TextButton(
                onClick = {
                    val number = dragValue * displayScale
                    exactInput = if (number == number.roundToInt().toFloat()) number.roundToInt().toString()
                        else String.format(java.util.Locale.ROOT, "%.3f", number).trimEnd('0').trimEnd('.')
                },
                contentPadding = PaddingValues(horizontal = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = EditBlue),
                modifier = Modifier.semantics { contentDescription =
                    t("Set $label precisely", "Atur $label dengan presisi") + " · " + valueText(dragValue) },
            ) { Text(valueText(dragValue), style = MaterialTheme.typography.labelMedium, color = EditBlue) }
            IconButton(
                enabled = dragValue != neutral,
                onClick = { dragging = false; dragValue = neutral; onCommit(neutral) },
            ) {
                RayaIcon(R.drawable.ic_raya_arrow_counter_clockwise_regular, t("Reset $label", "Atur ulang $label"),
                    Modifier.size(18.dp), if (dragValue != neutral) EditBlue else EditMuted.copy(alpha = .45f))
            }
        }
        Slider(
            value = dragValue,
            onValueChange = {
                dragging = true
                val snapped = editorNeutralSnap(it, range, neutral)
                if (enabledHaptics && snapped == neutral && dragValue != neutral) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                if (snapped != dragValue) {
                    dragValue = snapped
                    onPreview(snapped)
                }
            },
            onValueChangeFinished = {
                dragging = false
                onCommit(dragValue)
            },
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = EditBlue, activeTrackColor = EditBlue, inactiveTrackColor = EditBorder),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
    exactInput?.let { input ->
        val valid = editorPrecisionValue(input, displayScale, range)
        RayaAlertDialog(
            editor = true,
            onDismissRequest = { exactInput = null },
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { exactInput = it.take(16) },
                    label = { Text(t("Exact value", "Nilai presisi")) },
                    supportingText = { Text(valueText(range.start) + " – " + valueText(range.endInclusive)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = input.isNotBlank() && valid == null,
                )
            },
            confirmButton = {
                TextButton(enabled = valid != null, onClick = {
                    valid?.let { next ->
                        dragging = false
                        dragValue = next
                        onCommit(next)
                        exactInput = null
                    }
                }) { Text(t("Apply", "Terapkan")) }
            },
            dismissButton = { TextButton(onClick = { exactInput = null }) { Text(t("Cancel", "Batal")) } },
        )
    }
}

private enum class AdjustmentTool(val en: String, val id: String, val positiveOnly: Boolean = false) {
    Exposure("Exposure", "Eksposur"),
    Light("Brightness", "Terang"),
    Contrast("Contrast", "Kontras"),
    Color("Saturation", "Saturasi"),
    Warmth("Warmth", "Suhu"),
    Tint("Tint", "Rona"),
    Highlights("Highlights", "Sorotan"),
    Shadows("Shadows", "Bayangan"),
    Whites("Whites", "Putih"),
    Blacks("Blacks", "Hitam"),
    Red("Red", "Merah"),
    Green("Green", "Hijau"),
    Blue("Blue", "Biru"),
    Sharpen("Sharpness", "Tajam"),
    Fade("Fade", "Pudar", true),
    Vignette("Vignette", "Vinyet", true);

    fun label(): String = t(en, id)
    val range: ClosedFloatingPointRange<Float> get() = if (positiveOnly) 0f..1f else -1f..1f

    fun value(a: EditAdjustments): Float = when (this) {
        Exposure -> a.exposure
        Whites -> a.whites
        Blacks -> a.blacks
        Red -> a.redBalance
        Green -> a.greenBalance
        Blue -> a.blueBalance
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
    }

    fun update(a: EditAdjustments, v: Float): EditAdjustments = when (this) {
        Exposure -> a.copy(exposure = v)
        Whites -> a.copy(whites = v)
        Blacks -> a.copy(blacks = v)
        Red -> a.copy(redBalance = v)
        Green -> a.copy(greenBalance = v)
        Blue -> a.copy(blueBalance = v)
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
    }
}

private suspend fun renderAdvancedPreview(
    source: Bitmap, rect: Rect, frame: EditorCanvasFit, state: EditorState,
): Bitmap {
    val bitmap = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
    val coroutine = currentCoroutineContext()
    try {
        val canvas = AndroidCanvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(editorInputColorMatrix(state.adj)))
        }
        canvas.drawColor(if (frame.padded || state.perspective) EDITOR_CANVAS_NEUTRAL else android.graphics.Color.BLACK)
        drawEditorFramedBitmap(canvas, source, rect, frame, state.rotationQuarters, state.flipped,
            state.straightenDeg, state.horizontalPerspective, state.verticalPerspective, paint)
        applyEditorColorInPlace(bitmap, state.adj) { coroutine.ensureActive() }
        if (abs(state.adj.sharpness) > 0.01f) sharpenInPlace(bitmap, state.adj.sharpness) { coroutine.ensureActive() }
        applyHighlightFinishInPlace(bitmap, state.adj) { coroutine.ensureActive() }
        coroutine.ensureActive()
        return bitmap
    } catch (e: Throwable) {
        bitmap.recycle()
        throw e
    }
}

private enum class FilmGroup(val en: String, val id: String, val icon: Int) {
    Grain("Grain", "Grain", R.drawable.ic_raya_grain),
    Leak("Light leak", "Bocor cahaya", R.drawable.ic_raya_light_leak),
    Finish("Glow", "Pendar", R.drawable.ic_raya_sparkle_regular),
    Stamp("Date stamp", "Cap tanggal", R.drawable.ic_raya_calendar_blank_regular),
    Border("Border", "Bingkai", R.drawable.ic_raya_image_square_light);

    fun label() = t(en, id)
}

private enum class FilmControl(
    val en: String,
    val id: String,
    val range: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    GrainAmount("Amount", "Intensitas"),
    GrainSize("Size", "Ukuran"),
    GrainRoughness("Roughness", "Tekstur"),
    LeakAmount("Amount", "Intensitas"),
    LeakColor("Color", "Warna", -1f..1f),
    Glow("Glow", "Pendar"),
    Halation("Halation", "Halasi"),
    BorderWidth("Width", "Tebal");

    fun label() = t(en, id)
    fun value(a: EditAdjustments) = when (this) {
        GrainAmount -> effectiveFilmGrain(a)
        GrainSize -> a.grainSize
        GrainRoughness -> a.grainRoughness
        LeakAmount -> a.lightLeak
        LeakColor -> a.lightLeakColor
        Glow -> a.glow
        Halation -> a.halation
        BorderWidth -> a.border
    }

    fun change(a: EditAdjustments, value: Float) = when (this) {
        GrainAmount -> a.copy(grain = value, grainOverride = value)
        GrainSize -> a.copy(grainSize = value)
        GrainRoughness -> a.copy(grainRoughness = value)
        LeakAmount -> a.copy(lightLeak = value)
        LeakColor -> a.copy(lightLeakColor = value)
        Glow -> a.copy(glow = value)
        Halation -> a.copy(halation = value)
        BorderWidth -> a.copy(border = value)
    }
}

@Composable
private fun FilmPanel(
    state: EditAdjustments,
    onPreview: (EditAdjustments) -> Unit,
    onCommit: (EditAdjustments) -> Unit,
    spacious: Boolean = false,
) {
    var groupName by rememberSaveable { mutableStateOf(FilmGroup.Grain.name) }
    var controlName by rememberSaveable(groupName) { mutableStateOf("") }
    val group = FilmGroup.entries.firstOrNull { it.name == groupName } ?: FilmGroup.Grain
    val controls = when (group) {
        FilmGroup.Grain -> listOf(FilmControl.GrainAmount, FilmControl.GrainSize, FilmControl.GrainRoughness)
        FilmGroup.Leak -> listOf(FilmControl.LeakAmount, FilmControl.LeakColor)
        FilmGroup.Finish -> listOf(FilmControl.Glow, FilmControl.Halation)
        FilmGroup.Stamp -> emptyList()
        FilmGroup.Border -> listOf(FilmControl.BorderWidth)
    }
    val groupStrip = rememberLazyListState()
    LaunchedEffect(group) {
        val index = FilmGroup.entries.indexOf(group)
        if (groupStrip.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset >= 0 &&
                it.offset + it.size <= groupStrip.layoutInfo.viewportEndOffset }) groupStrip.scrollToItem(index)
    }
    LazyRow(
        Modifier.fillMaxWidth().selectableGroup(),
        state = groupStrip,
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        items(FilmGroup.entries, key = { it.name }) { value ->
            EditorToolIcon(value.label(), selected = value == group, modified = when (value) {
                FilmGroup.Grain -> effectiveFilmGrain(state) > 0f
                FilmGroup.Leak -> state.lightLeak > 0f
                FilmGroup.Finish -> state.glow > 0f || state.halation > 0f
                FilmGroup.Stamp -> state.timestamp && !state.timestampText.isNullOrBlank()
                FilmGroup.Border -> state.border > 0f
            }, showLabel = true, stackLabel = true, onClick = { groupName = value.name }) { tint ->
                RayaIcon(value.icon, null, Modifier.size(21.dp), tint)
            }
        }
    }
    if (group == FilmGroup.Stamp) {
        FilmStampRow(state, onCommit)
        return
    }
    val selected = controls.firstOrNull { it.name == controlName } ?: controls.first()
    if (!spacious && (controls.size > 1 || group == FilmGroup.Leak)) {
        LazyRow(
            Modifier.fillMaxWidth().selectableGroup(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(controls, key = { it.name }) { control ->
                ToolPill(control.label(), selected = control == selected) { controlName = control.name }
            }
            if (group == FilmGroup.Leak) item("side") {
                IconButton(onClick = { onCommit(state.copy(lightLeakSide = if (state.lightLeakSide > 0f) -1f else 1f)) }) {
                    RayaIcon(R.drawable.ic_raya_flip_horizontal_regular,
                        if (state.lightLeakSide > 0f) t("Switch light leak to left", "Pindahkan bocor cahaya ke kiri")
                        else t("Switch light leak to right", "Pindahkan bocor cahaya ke kanan"),
                        Modifier.size(20.dp), EditBlue)
                }
            }
        }
    }
    val activeControls = if (spacious) controls else listOf(selected)
    activeControls.forEach { control ->
        androidx.compose.runtime.key(control) {
            AdjustSlider(
                label = if (group == FilmGroup.Finish) control.label() else "${group.label()} · ${control.label()}",
                value = control.value(state),
                range = control.range,
                valueText = { "${(it * 100).roundToInt()}%" },
                neutral = if (control == FilmControl.GrainSize || control == FilmControl.GrainRoughness) .5f else 0f,
                onPreview = { onPreview(control.change(state, it)) },
                onCommit = { onCommit(control.change(state, it)) },
            )
        }
    }
    if (spacious && group == FilmGroup.Leak) TextButton(onClick = {
        onCommit(state.copy(lightLeakSide = if (state.lightLeakSide > 0f) -1f else 1f))
    }, modifier = Modifier.padding(horizontal = 12.dp)) {
        RayaIcon(R.drawable.ic_raya_flip_horizontal_regular, null, Modifier.size(20.dp), EditBlue)
        Spacer(Modifier.width(6.dp))
        Text(if (state.lightLeakSide > 0f) t("Switch light leak to left", "Pindahkan bocor cahaya ke kiri")
            else t("Switch light leak to right", "Pindahkan bocor cahaya ke kanan"), color = EditBlue)
    }
}

@Composable
private fun FilmStampRow(state: EditAdjustments, onCommit: (EditAdjustments) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    val applied = state.timestampText?.takeIf { state.timestamp && it.isNotBlank() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilledTonalButton(
            onClick = { draft = applied.orEmpty(); editing = true },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = EditBlue.copy(alpha = .14f), contentColor = EditInk),
        ) {
            RayaIcon(R.drawable.ic_raya_calendar_blank_regular, null, Modifier.size(16.dp), EditBlue)
            Spacer(Modifier.width(8.dp))
            Text(applied ?: t("Add a date", "Tambahkan tanggal"))
        }
        if (applied != null) IconButton(onClick = { onCommit(state.copy(timestamp = false, timestampText = null)) }) {
            RayaIcon(R.drawable.ic_raya_x_regular, t("Remove date stamp", "Hapus cap tanggal"), tint = EditInk)
        }
    }
    if (editing) {
        val exact = editorFilmDate(draft)
        RayaAlertDialog(
            editor = true,
            onDismissRequest = { editing = false },
            title = { Text(t("Date stamp", "Cap tanggal")) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.filter { char -> char in '0'..'9' || char == '-' }.take(10) },
                    singleLine = true,
                    label = { Text(t("Date (YYYY-MM-DD)", "Tanggal (TTTT-BB-HH)")) },
                    isError = draft.length == 10 && exact == null,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = exact != null,
                    onClick = {
                        if (exact != null) {
                            onCommit(state.copy(timestamp = true, timestampText = exact))
                            editing = false
                        }
                    },
                ) { Text(t("Apply", "Terapkan")) }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text(t("Cancel", "Batal")) } },
        )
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
            TextButton(
                onClick = { onChange(range.endInclusive) },
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.semantics { contentDescription = valueText(value) + ". " + t("Reset strength", "Atur ulang intensitas") },
            ) { Text("${valueText(value)} ↺", color = EditBlue, style = MaterialTheme.typography.labelMedium) }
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
    Tone(listOf(AdjustmentTool.Exposure, AdjustmentTool.Light, AdjustmentTool.Contrast, AdjustmentTool.Highlights,
        AdjustmentTool.Shadows, AdjustmentTool.Whites, AdjustmentTool.Blacks)),
    Color(listOf(AdjustmentTool.Color, AdjustmentTool.Warmth, AdjustmentTool.Tint, AdjustmentTool.Red,
        AdjustmentTool.Green, AdjustmentTool.Blue)),
    Detail(listOf(AdjustmentTool.Sharpen, AdjustmentTool.Fade, AdjustmentTool.Vignette));

}

@Composable
private fun EditorPanelSwitch(first: String, firstIcon: Int, second: String, secondIcon: Int, secondSelected: Boolean, onChange: (Boolean) -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 8.dp)) {
            EditorToolIcon(first, !secondSelected, showLabel = true, onClick = { onChange(false) }) { tint ->
                RayaIcon(firstIcon, null, Modifier.size(20.dp), tint)
            }
            EditorToolIcon(second, secondSelected, showLabel = true, onClick = { onChange(true) }) { tint ->
                RayaIcon(secondIcon, null, Modifier.size(20.dp), tint)
            }
        }
    }
}

@Composable
private fun AdjustPanel(
    adj: EditAdjustments,
    group: AdjustmentGroup,
    onPreview: (EditAdjustments) -> Unit,
    onCommit: (EditAdjustments) -> Unit,
    onPickNeutral: () -> Unit,
    spacious: Boolean = false,
) {
    var toolName by rememberSaveable(group) { mutableStateOf(group.tools.first().name) }
    val active = group.tools.firstOrNull { it.name == toolName } ?: group.tools.first()
    if (spacious) {
        if (group == AdjustmentGroup.Color) TextButton(
            onClick = onPickNeutral,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            RayaIcon(R.drawable.ic_raya_pipette, null, Modifier.size(20.dp), EditBlue)
            Spacer(Modifier.width(6.dp))
            Text(t("White balance picker", "Pipet keseimbangan putih"), color = EditBlue)
        }
    } else {
        val toolStrip = rememberLazyListState()
        LaunchedEffect(active) {
            val index = group.tools.indexOf(active) + if (group == AdjustmentGroup.Color) 1 else 0
            if (toolStrip.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset >= 0 &&
                    it.offset + it.size <= toolStrip.layoutInfo.viewportEndOffset }) toolStrip.scrollToItem(index)
        }
        LazyRow(
            Modifier.fillMaxWidth().selectableGroup(),
            state = toolStrip,
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (group == AdjustmentGroup.Color) item("white-balance") {
                IconButton(onClick = onPickNeutral, modifier = Modifier.size(48.dp)) {
                    RayaIcon(R.drawable.ic_raya_pipette, t("White balance picker", "Pipet keseimbangan putih"),
                        Modifier.size(20.dp), EditBlue)
                }
            }
            items(group.tools, key = { it.name }) { tool ->
                EditorToolIcon(tool.label(), tool == active, modified = tool.value(adj) != 0f,
                    showLabel = true, stackLabel = true, onClick = { toolName = tool.name }) { tint ->
                    AdjustmentGlyph(tool, tint)
                }
            }
        }
    }
    (if (spacious) group.tools else listOf(active)).forEach { tool ->
        androidx.compose.runtime.key(tool) {
            AdjustSlider(
                label = tool.label(),
                value = tool.value(adj),
                range = tool.range,
                displayScale = if (tool == AdjustmentTool.Exposure) 1f else 100f,
                valueText = {
                    if (tool == AdjustmentTool.Exposure) String.format(java.util.Locale.getDefault(), "%+.2f EV", it)
                    else {
                        val value = (it * 100).roundToInt()
                        if (value > 0) "+$value" else value.toString()
                    }
                },
                neutral = 0f,
                onPreview = { onPreview(tool.update(adj, it)) },
                onCommit = { onCommit(tool.update(adj, it)) },
            )
        }
    }
}

private enum class GradeMode { Balance, Split, Hsl, Curves }

@Composable
private fun EditorGradeSwitch(mode: GradeMode, onSelect: (GradeMode) -> Unit) {
    // Balance, split tone and HSL are peer tools. No intermediary "Color grading"
    // navigation level is required before selecting the actual color tool.
    val groups = listOf(
        Triple(GradeMode.Balance, R.drawable.ic_raya_sliders_horizontal_regular, t("Balance", "Keseimbangan")),
        Triple(GradeMode.Split, R.drawable.ic_raya_light_leak, t("Split tone", "Rona terpisah")),
        Triple(GradeMode.Hsl, R.drawable.ic_raya_palette_light, "HSL"),
    )
    val strip = rememberLazyListState()
    LaunchedEffect(mode) {
        val index = groups.indexOfFirst { it.first == mode }
        if (index >= 0 && strip.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset >= 0 &&
                it.offset + it.size <= strip.layoutInfo.viewportEndOffset }) {
            strip.scrollToItem(index)
        }
    }
    LazyRow(Modifier.fillMaxWidth().selectableGroup(), state = strip,
        contentPadding = PaddingValues(horizontal = 8.dp)) {
        items(groups, key = { it.first.name }) { (value, icon, label) ->
            EditorToolIcon(label, mode == value, showLabel = true, onClick = { onSelect(value) }) { tint ->
                RayaIcon(icon, null, Modifier.size(18.dp), tint)
            }
        }
    }
}

@Composable
private fun GradePanel(
    grade: ColorGrade,
    mode: GradeMode,
    onPreview: (ColorGrade) -> Unit,
    onCommit: (ColorGrade) -> Unit,
    shortLandscape: Boolean = false,
    spacious: Boolean = false,
) {
    if (mode == GradeMode.Balance) return
    var targetIndex by rememberSaveable(mode) { mutableStateOf(0) }
    var selectedField by rememberSaveable(mode) { mutableStateOf(0) }
    var fieldMenu by remember { mutableStateOf(false) }
    val targetLabels = when (mode) {
        GradeMode.Split -> listOf(t("Shadows", "Bayangan"), t("Midtones", "Tengah"), t("Highlights", "Sorotan"))
        GradeMode.Hsl -> listOf(t("Red", "Merah"), t("Yellow", "Kuning"), t("Green", "Hijau"),
            "Cyan", t("Blue", "Biru"), "Magenta")
        GradeMode.Curves -> listOf("RGB", "R", "G", "B")
        GradeMode.Balance -> emptyList()
    }
    val target = targetIndex.coerceIn(targetLabels.indices)
    val fields = when (mode) {
        GradeMode.Split -> listOf(t("Amount", "Intensitas"), t("Hue", "Rona"))
        GradeMode.Hsl -> listOf(t("Hue", "Rona"), t("Saturation", "Saturasi"), t("Lightness", "Terang"))
        else -> emptyList()
    }
    val field = if (fields.isEmpty()) 0 else selectedField.coerceIn(fields.indices)
    val targetStrip = rememberLazyListState()
    LaunchedEffect(mode, target) {
        if (targetStrip.layoutInfo.visibleItemsInfo.none { it.index == target && it.offset >= 0 &&
                it.offset + it.size <= targetStrip.layoutInfo.viewportEndOffset }) {
            targetStrip.scrollToItem(target)
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            Modifier.weight(1f).selectableGroup(), state = targetStrip,
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
            items(targetLabels, key = { it }) { label ->
                val index = targetLabels.indexOf(label)
                if (mode == GradeMode.Hsl) {
                    val swatch = listOf(0xFFEF7474, 0xFFF2D15E, 0xFF7BC488, 0xFF63C7C8, 0xFF7B9BEF, 0xFFD889CC)[index]
                    EditorToolIcon(label, index == target, onClick = { targetIndex = index }) {
                        Box(Modifier.size(17.dp).clip(CircleShape).background(Color(swatch)))
                    }
                } else if (mode == GradeMode.Split) {
                    val icon = when (index) {
                        0 -> AdjustmentTool.Shadows
                        1 -> AdjustmentTool.Contrast
                        else -> AdjustmentTool.Highlights
                    }
                    EditorToolIcon(label, index == target, showLabel = true, stackLabel = true, onClick = { targetIndex = index }) { tint ->
                        AdjustmentGlyph(icon, tint)
                    }
                } else ToolPill(label, selected = index == target) { targetIndex = index }
            }
        }
        // On compact windows, combine channel and parameter selection on one
        // rail so the actual adjustment is immediately below it.
        if (!spacious && mode != GradeMode.Curves) Box {
            TextButton(
                onClick = { fieldMenu = true },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.widthIn(max = 128.dp).heightIn(min = 48.dp)
                    .semantics { contentDescription = t("Color parameter", "Parameter warna") + ": " + fields[field] },
                colors = ButtonDefaults.textButtonColors(contentColor = EditBlue),
            ) {
                Text(fields[field], style = MaterialTheme.typography.labelMedium, maxLines = 2)
            }
            RayaDropdownMenu(expanded = fieldMenu, onDismissRequest = { fieldMenu = false }) {
                fields.forEachIndexed { index, label ->
                    RayaDropdownMenuItem(
                        text = { Text(label) },
                        onClick = { selectedField = index; fieldMenu = false },
                    )
                }
            }
        }
    }
    if (mode == GradeMode.Curves) {
        val curve = when (target) { 0 -> grade.master; 1 -> grade.red; 2 -> grade.green; else -> grade.blue }
        fun update(value: GradeCurve) = when (target) {
            0 -> grade.copy(master = value)
            1 -> grade.copy(red = value)
            2 -> grade.copy(green = value)
            else -> grade.copy(blue = value)
        }
        androidx.compose.runtime.key(target) {
            PointCurvePanel(curve, target, { onPreview(update(it)) }, { onCommit(update(it)) }, shortLandscape)
        }
        return
    }
    val wheel = when (target) { 0 -> grade.shadows; 1 -> grade.midtones; else -> grade.highlights }
    val band = GradeBand.entries[target.coerceIn(0, GradeBand.entries.lastIndex)]
    val bandGrade = grade.band(band)
    fun update(parameter: Int, value: Float): ColorGrade = when (mode) {
        GradeMode.Split -> {
            val updated = if (parameter == 0) wheel.copy(amount = value) else wheel.copy(hue = value)
            when (target) {
                0 -> grade.copy(shadows = updated)
                1 -> grade.copy(midtones = updated)
                else -> grade.copy(highlights = updated)
            }
        }
        GradeMode.Hsl -> grade.withBand(band, when (parameter) {
            0 -> bandGrade.copy(hueShift = value)
            1 -> bandGrade.copy(saturation = value)
            else -> bandGrade.copy(lightness = value)
        })
        else -> grade
    }
    (if (spacious) fields.indices.toList() else listOf(field)).forEach { parameter ->
        val value = when (mode) {
            GradeMode.Split -> if (parameter == 0) wheel.amount else wheel.hue
            GradeMode.Hsl -> when (parameter) {
                0 -> bandGrade.hueShift; 1 -> bandGrade.saturation; else -> bandGrade.lightness
            }
            else -> 0f
        }
        val range = when (mode) {
            GradeMode.Split -> if (parameter == 0) 0f..1f else 0f..359f
            GradeMode.Hsl -> if (parameter == 0) -180f..180f else -1f..1f
            else -> 0f..1f
        }
        val degrees = mode == GradeMode.Split && parameter == 1 || mode == GradeMode.Hsl && parameter == 0
        androidx.compose.runtime.key(mode, target, parameter) {
            AdjustSlider(
                label = "${targetLabels[target]} · ${fields[parameter]}",
                value = value,
                range = range,
                displayScale = if (degrees) 1f else 100f,
                valueText = { if (degrees) "${it.roundToInt()}°" else "${(it * 100).roundToInt()}%" },
                neutral = 0f,
                onPreview = { onPreview(update(parameter, it)) },
                onCommit = { onCommit(update(parameter, it)) },
            )
        }
    }
}

@Composable
private fun PointCurvePanel(
    curve: GradeCurve,
    channel: Int,
    onPreview: (GradeCurve) -> Unit,
    onCommit: (GradeCurve) -> Unit,
    shortLandscape: Boolean = false,
) {
    var selected by rememberSaveable { mutableStateOf(0) }
    val latestCurve by rememberUpdatedState(curve)
    val preview by rememberUpdatedState(onPreview)
    val commit by rememberUpdatedState(onCommit)
    val points = remember(curve) { curve.canonicalPoints() }
    val lut = remember(curve) { colorGradeCurveLut(curve) }
    val ink = when (channel) {
        1 -> Color(0xFFFF9898)
        2 -> Color(0xFF9FDDAD)
        3 -> Color(0xFF99BCFF)
        else -> EditBlue
    }
    val point = points.firstOrNull { it.input == selected } ?: points.first()
    Canvas(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(if (shortLandscape) 88.dp else 140.dp)
        .background(EditPanel, RoundedCornerShape(8.dp))
        .semantics { contentDescription = t("Tone curve; use point controls below", "Kurva nada; kontrol titik ada di bawah") }
        .pointerInput(channel) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val original = latestCurve
                val originalSelected = selected
                val controls = original.canonicalPoints()
                val inset = 12.dp.toPx()
                val w = (size.width - 2f * inset).coerceAtLeast(1f)
                val h = (size.height - 2f * inset).coerceAtLeast(1f)
                fun at(x: Int, y: Int) = Offset(inset + w * x / 255f, inset + h * (255 - y) / 255f)
                fun input(pos: Offset) = ((pos.x - inset) * 255f / w).roundToInt().coerceIn(0, 255)
                fun output(pos: Offset) = (255f - (pos.y - inset) * 255f / h).roundToInt().coerceIn(0, 255)
                val hit = controls.minByOrNull { (at(it.input, it.output) - down.position).getDistance() }
                    ?.takeIf { (at(it.input, it.output) - down.position).getDistance() <= 23.dp.toPx() }
                val x = hit?.input ?: input(down.position).coerceIn(1, 254)
                if (hit == null && controls.size >= 18) return@awaitEachGesture
                val start = if (hit != null) original else original.withPoint(x, output(down.position))
                var changed = start
                selected = x
                if (start != original) preview(start)
                down.consume()
                var completed = false
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (pointer.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                        if (!pointer.pressed) {
                            if (changed != original) commit(changed)
                            completed = true
                            break
                        }
                        if (pointer.position != down.position || changed != start) {
                            val normalized = start.canonicalPoints()
                            val index = normalized.indexOfFirst { it.input == x }
                            val nextX = if (index <= 0 || index == normalized.lastIndex) x else
                                input(pointer.position).coerceIn(normalized[index - 1].input + 1, normalized[index + 1].input - 1)
                            changed = start.movePoint(x, nextX, output(pointer.position))
                            selected = nextX
                            preview(changed)
                        }
                        pointer.consume()
                    }
                } finally {
                    // If the gesture was cancelled, never save a partial edit.
                    if (!completed && changed != original) {
                        selected = originalSelected
                        preview(original)
                    }
                }
            }
        }) {
        val inset = 12.dp.toPx()
        val w = (size.width - 2f * inset).coerceAtLeast(1f)
        val h = (size.height - 2f * inset).coerceAtLeast(1f)
        fun at(x: Int, y: Int) = Offset(inset + w * x / 255f, inset + h * (255 - y) / 255f)
        for (step in 0..4) {
            val tick = (step * 255 / 4f).roundToInt()
            drawLine(EditBorder, at(tick, 0), at(tick, 255), 1.dp.toPx())
            drawLine(EditBorder, at(0, tick), at(255, tick), 1.dp.toPx())
        }
        drawLine(EditMuted, at(0, 0), at(255, 255), 1.dp.toPx())
        val line = Path().apply {
            val start = at(0, lut[0])
            moveTo(start.x, start.y)
            for (x in 1..255) at(x, lut[x]).let { lineTo(it.x, it.y) }
        }
        drawPath(line, ink, style = Stroke(2.dp.toPx()))
        points.forEach {
            drawCircle(EditCanvas, 6.dp.toPx(), at(it.input, it.output))
            drawCircle(if (it == point) ink else EditInk, 4.dp.toPx(), at(it.input, it.output))
        }
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp)) {
        items(points, key = { it.input }) { node ->
            ToolPill("${node.input}:${node.output}", selected = node == point) { selected = node.input }
        }
        item("add") {
            TextButton(enabled = points.size < 18, onClick = {
                val (left, right) = points.zipWithNext().maxBy { (a, b) -> b.input - a.input }
                val x = (left.input + right.input) / 2
                selected = x
                onCommit(curve.withPoint(x, lut[x]))
            }) { Text(t("Add", "Tambah"), color = EditBlue) }
        }
        item("delete") {
            TextButton(enabled = curve.points.any { it.input == point.input }, onClick = {
                onCommit(curve.removePoint(point.input))
            }) { Text(t("Remove point", "Hapus titik"), color = EditBlue) }
        }
        item("reset") {
            TextButton(enabled = curve.points.isNotEmpty(), onClick = {
                selected = 0
                onCommit(GradeCurve())
            }) { Text(t("Reset channel", "Reset kanal"), color = EditBlue) }
        }
    }
    androidx.compose.runtime.key(point.input) {
        AdjustSlider(
            label = t("Point output", "Keluaran titik"),
            value = point.output.toFloat(), range = 0f..255f,
            displayScale = 1f,
            valueText = { it.roundToInt().toString() }, neutral = point.input.toFloat(),
            onPreview = { onPreview(curve.withPoint(point.input, it.roundToInt())) },
            onCommit = { onCommit(curve.withPoint(point.input, it.roundToInt())) },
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
            AdjustmentTool.Exposure -> {
                drawRect(tint, p(2f, 2f), Size(16f * u, 16f * u), style = stroke)
                line(5f, 7f, 10f, 7f); line(7.5f, 4.5f, 7.5f, 9.5f)
                line(10f, 13f, 15f, 13f)
            }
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
            AdjustmentTool.Whites, AdjustmentTool.Blacks -> {
                val y = if (tool == AdjustmentTool.Whites) 4f else 11f
                drawRect(tint, p(3f, y), Size(14f * u, 5f * u), style = stroke)
                line(4f, 18f - y / 2f, 16f, 18f - y / 2f)
            }
            AdjustmentTool.Red, AdjustmentTool.Green, AdjustmentTool.Blue -> {
                val index = when (tool) {
                    AdjustmentTool.Red -> 0
                    AdjustmentTool.Green -> 1
                    else -> 2
                }
                repeat(3) { i ->
                    drawCircle(tint.copy(alpha = if (i == index) 1f else .30f), 2f * u, p(5f + i * 5, 10f))
                }
            }
        }
    }
}

@Composable
private fun FiltersPanel(
    bitmap: Bitmap?,
    lookPreviews: EditorLookPreviews,
    smartEditorSuggestions: Boolean,
    adj: EditAdjustments,
    shelf: PresetShelf,
    openImported: Int,
    onToggleFavorite: (String) -> Unit,
    onStrength: () -> Unit,
    onSelect: (FilmFilter?, Float) -> Unit,
    spacious: Boolean = false,
) {
    val imports by ImportedLuts.filters.collectAsState()
    val primary = remember(smartEditorSuggestions, imports.isNotEmpty()) {
        (if (imports.isNotEmpty()) listOf(PRESET_IMPORTED) else emptyList()) +
            (if (smartEditorSuggestions) listOf(PRESET_SUGGESTED, PRESET_FAVORITES, PRESET_RECENT)
            else listOf(PRESET_FAVORITES, PRESET_RECENT))
    }
    var savedFamily by rememberSaveable { mutableStateOf(PRESET_ALL) }
    LaunchedEffect(openImported) { if (openImported > 0) savedFamily = PRESET_IMPORTED }
    val family = migratePresetBrowserGroup(savedFamily)
        .takeUnless { !smartEditorSuggestions && it == PRESET_SUGGESTED } ?: PRESET_ALL
    var familyMenu by remember { mutableStateOf(false) }
    var targetPreset by rememberSaveable { mutableStateOf<String?>(null) }
    val suggested by produceState<List<SmartLookRecommendation>?>(
        lookPreviews.savedSuggestions, lookPreviews, bitmap, smartEditorSuggestions, family,
    ) {
        if (smartEditorSuggestions && family == PRESET_SUGGESTED && bitmap != null) {
            value = lookPreviews.suggestions()
        }
    }
    val recommendation = remember(suggested) { suggested.orEmpty().associateBy(SmartLookRecommendation::filterId) }
    val prints = remember(family, shelf, suggested, imports) {
        filtersForShelf(family, shelf, suggested.orEmpty().map(SmartLookRecommendation::filterId))
    }
    val brandSelected = family != PRESET_ALL && family !in primary
    val shelfStrip = rememberLazyListState()
    val visibleShelves = listOf(PRESET_ALL) + primary
    LaunchedEffect(family, visibleShelves) {
        val index = visibleShelves.indexOf(family)
        if (index >= 0 && shelfStrip.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset >= 0 &&
                it.offset + it.size <= shelfStrip.layoutInfo.viewportEndOffset }) {
            shelfStrip.scrollToItem(index)
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(Modifier.weight(1f).selectableGroup(), state = shelfStrip,
            verticalAlignment = Alignment.CenterVertically) {
            items(visibleShelves, key = { it }) { shelfId ->
                ToolPill(if (shelfId == PRESET_ALL) t("All", "Semua") else presetFamilyLabel(shelfId),
                    selected = family == shelfId) { savedFamily = shelfId }
            }
        }
        // A fixed-width icon leaves the complete secondary rail scrollable at
        // every text scale. Its semantic name remains the catalog action.
        IconButton(onClick = { familyMenu = true }) {
            RayaIcon(R.drawable.ic_raya_magnifying_glass_light,
                t("Browse and search presets", "Jelajahi dan cari preset"), Modifier.size(21.dp),
                if (brandSelected) EditBlue else EditInk)
        }
    }
    if (familyMenu) {
        PresetFamilySheet(
            family = family,
            lookPreviews = lookPreviews,
            currentFilterId = adj.filterId,
            currentStrength = adj.filterIntensity,
            onFilter = { filter ->
                targetPreset = filter.id
                savedFamily = if (ImportedLuts.byId(filter.id) != null) PRESET_IMPORTED
                    else presetCategoryForSelection(filter.id)
                familyMenu = false
                // Search opens the requested result; when it's already applied, don't reopen Strength.
                if (filter.id != adj.filterId) onSelect(filter, 1f)
            },
            onDismiss = { familyMenu = false },
        )
    }
    androidx.compose.runtime.key(family) {
        if (spacious && prints.isNotEmpty()) {
            val grid = rememberLazyGridState()
            LaunchedEffect(targetPreset, prints) {
                val target = targetPreset ?: return@LaunchedEffect
                val index = prints.indexOfFirst { it.id == target }
                if (index >= 0) grid.scrollToItem(index + 1)
                targetPreset = null
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(
                    (92f * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)).dp),
                state = grid,
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item("original") {
                    val name = t("Original", "Asli")
                    LookTile(
                        previews = lookPreviews, filter = null, name = name,
                        selected = adj.filterId == null, colors = EditorLookTileColors,
                        modifier = Modifier.fillMaxWidth(), tileEdge = 128,
                        showReference = true,
                        description = editorLookDescription(null, name, adj.filterId == null, strip = false),
                    ) { onSelect(null, 1f) }
                }
                gridItems(prints, key = { it.id }) { filter ->
                    val selected = adj.filterId == filter.id
                    val strength = if (family == PRESET_SUGGESTED) recommendation[filter.id]?.strength ?: 1f else 1f
                    val name = presetDisplayName(filter)
                    LookTile(
                        previews = lookPreviews, filter = filter, name = name,
                        selected = selected, colors = EditorLookTileColors,
                        modifier = Modifier.fillMaxWidth(), tileEdge = 128,
                        strength = if (selected) adj.filterIntensity else strength,
                        referenceLabel = presetReferenceLabel(filter), showReference = true,
                        description = editorLookDescription(filter, name, selected, strip = false),
                    ) { onSelect(filter, strength) }
                }
            }
        } else {
            val strip = rememberLazyListState()
            LaunchedEffect(targetPreset, prints) {
                val target = targetPreset ?: return@LaunchedEffect
                val index = prints.indexOfFirst { it.id == target }
                // Tile Asli adalah item pertama strip yang sama.
                if (index >= 0) strip.scrollToItem(index + 1)
                targetPreset = null
            }
            // Satu strip snap untuk semua tile termasuk Asli: lebar dan
            // tinggi persis sama, tidak ada tile pertama yang lebih kecil
            // atau terpisah dari aliran scroll.
            val tileWidth = lookTileStripWidth(LocalDensity.current.fontScale)
            LazyRow(
                Modifier.fillMaxWidth().selectableGroup().padding(bottom = 4.dp),
                state = strip,
                flingBehavior = rememberSnapFlingBehavior(strip),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(LookTileSpec.gapDp.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item(key = "original") {
                    val name = t("Original", "Asli")
                    LookTile(
                        previews = lookPreviews, filter = null, name = name,
                        selected = adj.filterId == null, colors = EditorLookTileColors,
                        modifier = Modifier.width(tileWidth),
                        description = editorLookDescription(null, name, adj.filterId == null, strip = true),
                    ) { onSelect(null, 1f) }
                }
                if (prints.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            when (family) {
                                PRESET_FAVORITES -> t("No favorite filters", "Belum ada filter favorit")
                                PRESET_RECENT -> t("No filters used yet", "Belum ada filter dipakai")
                                PRESET_IMPORTED -> t("No imported LUTs", "Belum ada LUT impor")
                                PRESET_SUGGESTED -> if (suggested == null) t("Reading photo…", "Membaca foto…")
                                    else t("The original works best.", "Foto asli lebih cocok.")
                                else -> t("No filters", "Tidak ada filter")
                            },
                            Modifier.width(180.dp).padding(horizontal = 8.dp),
                            color = EditMuted,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                } else {
                    items(prints, key = { it.id }) { filter ->
                        val selected = adj.filterId == filter.id
                        val strength = if (family == PRESET_SUGGESTED) recommendation[filter.id]?.strength ?: 1f else 1f
                        val name = presetDisplayName(filter)
                        LookTile(
                            previews = lookPreviews, filter = filter, name = name,
                            selected = selected, colors = EditorLookTileColors,
                            modifier = Modifier.width(tileWidth),
                            strength = if (selected) adj.filterIntensity else strength,
                            description = editorLookDescription(filter, name, selected, strip = true),
                        ) { onSelect(filter, strength) }
                    }
                }
            }
        }
    }
    val selected = FilmFilters.byId(adj.filterId)
    if (selected != null) Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            listOfNotNull(presetDisplayName(selected), presetReferenceLabel(selected)).joinToString(" · "),
            modifier = Modifier.weight(1f),
            color = EditInk, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
        )
        val favorite = selected.id in shelf.favorites
        IconButton(onClick = { onToggleFavorite(selected.id) }) {
            RayaIcon(
                if (favorite) R.drawable.ic_raya_heart_fill else R.drawable.ic_raya_heart_light,
                if (favorite) t("Unfavorite preset", "Hapus dari favorit") else t("Favorite preset", "Favoritkan preset"),
                Modifier.size(20.dp), if (favorite) EditBlue else EditInk,
            )
        }
        TextButton(
            onClick = onStrength,
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                contentDescription = t("Filter strength", "Intensitas filter")
            },
            colors = ButtonDefaults.textButtonColors(contentColor = EditBlue),
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) { Text("${(adj.filterIntensity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PresetFamilySheet(
    family: String,
    lookPreviews: EditorLookPreviews,
    currentFilterId: String?,
    currentStrength: Float,
    onFilter: (FilmFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { BrandPinStore(context) }
    var pins by remember(store) { mutableStateOf(store.load()) }
    val initialGroup = migratePresetBrowserGroup(family)
        .takeUnless { it in listOf(PRESET_FAVORITES, PRESET_RECENT, PRESET_SUGGESTED) } ?: PRESET_ALL
    var browsing by rememberSaveable(family) { mutableStateOf(initialGroup) }
    val categoryStrip = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf("") }
    val imports by ImportedLuts.filters.collectAsState()
    val needle = query.trim()
    val matchedBrand = presetBrowseFamilies.firstOrNull {
        it.equals(needle, ignoreCase = true) || (it == "Fujifilm" && needle.equals("Fuji", ignoreCase = true))
    }
    val groups = (presetBrowserGroups + pins.filterNot { it == "Studio" }.sortedBy { it.lowercase(java.util.Locale.ROOT) }).distinct()
    LaunchedEffect(browsing, groups, needle.isEmpty()) {
        if (needle.isEmpty()) {
            val index = groups.indexOf(browsing)
            if (index >= 0 && categoryStrip.layoutInfo.visibleItemsInfo.none { it.index == index }) {
                categoryStrip.scrollToItem((index - 1).coerceAtLeast(0))
            }
        }
    }
    val results = remember(needle, browsing, imports) {
        if (needle.isNotEmpty()) searchPresetCatalog(needle, ::presetFamilyLabel)
        else filtersForShelf(browsing, PresetShelf(), emptyList())
    }
    val config = LocalConfiguration.current
    val compact = config.screenHeightDp < 420 && config.screenWidthDp >= 500
    val fontScale = LocalDensity.current.fontScale
    val listHeight = (config.screenHeightDp * if (compact) .76f else .61f).coerceIn(145f, 560f).dp
    val search: @Composable (Modifier) -> Unit = { modifier ->
        TextField(
            value = query,
            onValueChange = { query = it.take(60) },
            modifier = modifier,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = {
                RayaIcon(R.drawable.ic_raya_magnifying_glass_light, null, Modifier.size(19.dp), EditMuted)
            },
            placeholder = { Text(t("Code, brand, or model", "Kode, merek, atau model"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    if (matchedBrand != null) {
                        val pinned = matchedBrand in pins
                        IconButton(onClick = { pins = store.toggle(matchedBrand) }) {
                            RayaIcon(if (pinned) R.drawable.ic_raya_push_pin_fill else R.drawable.ic_push_pin,
                                if (pinned) t("Unpin brand", "Lepas sematan merek") else t("Pin brand", "Sematkan merek"),
                                Modifier.size(18.dp), if (pinned) EditBlue else EditMuted)
                        }
                    } else IconButton(onClick = { query = "" }) {
                        RayaIcon(R.drawable.ic_raya_x_regular, t("Clear search", "Hapus pencarian"),
                            Modifier.size(18.dp), EditMuted)
                    }
                }
            } else null,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = EditCanvas, unfocusedContainerColor = EditCanvas,
                focusedTextColor = EditInk, unfocusedTextColor = EditInk,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedPlaceholderColor = EditMuted, unfocusedPlaceholderColor = EditMuted,
            ),
        )
    }
    val closeButton: @Composable () -> Unit = {
        IconButton(onClick = onDismiss) {
            RayaIcon(R.drawable.ic_raya_x_regular, t("Close presets", "Tutup preset"),
                Modifier.size(20.dp), EditMuted)
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = if (compact) 640.dp else 680.dp,
        containerColor = EditPanel,
        contentColor = EditInk,
        dragHandle = if (compact) null else ({ BottomSheetDefaults.DragHandle() }),
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().heightIn(max = minOf(maxHeight, config.screenHeightDp.dp))) {
                if (compact && fontScale < 1.5f) {
                    // The old title/search/category stack consumed nearly the entire
                    // 320dp landscape window. Keep the title and search on one line.
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(t("Camera Lab", "Lab Kamera"), color = EditInk,
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        search(Modifier.weight(1f))
                        closeButton()
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t("Camera Lab", "Lab Kamera"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                            color = EditInk, fontWeight = FontWeight.Medium)
                        closeButton()
                    }
                    search(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
                }
                if (needle.isEmpty()) LazyRow(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    state = categoryStrip,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(groups, key = { it }) { group ->
                        FilterChip(
                            selected = browsing == group,
                            onClick = { browsing = group },
                            border = null,
                            shape = RoundedCornerShape(18.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = EditCanvas, labelColor = EditMuted,
                                selectedContainerColor = EditBlue.copy(alpha = .19f), selectedLabelColor = EditInk,
                            ),
                            label = { Text(if (group == PRESET_ALL) t("All", "Semua") else presetFamilyLabel(group)) },
                        )
                    }
                }
                if (results.isEmpty()) {
                    Text(
                        if (needle.isEmpty() && browsing == PRESET_IMPORTED)
                            t("Import a .cube file from the editor menu.", "Impor file .cube lewat menu editor.")
                        else t("No matching presets", "Preset tidak ditemukan"),
                        Modifier.padding(20.dp), color = EditMuted,
                    )
                } else androidx.compose.runtime.key(needle, browsing) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive((88f * fontScale.coerceIn(1f, 1.8f)).dp),
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = listHeight),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        gridItems(results, key = { it.id }) { filter ->
                            val selected = filter.id == currentFilterId
                            val name = presetDisplayName(filter)
                            LookTile(
                                previews = lookPreviews, filter = filter, name = name,
                                selected = selected, colors = EditorLookTileColors,
                                modifier = Modifier.fillMaxWidth(), tileEdge = 128,
                                strength = if (selected) currentStrength else 1f,
                                referenceLabel = presetReferenceLabel(filter), showReference = true,
                                description = editorLookDescription(filter, name, selected, strip = false),
                            ) { onFilter(filter) }
                        }
                    }
                }
            }
        }
    }
}

private fun presetFamilyLabel(group: String): String = when (group) {
    PRESET_SUGGESTED -> t("For This Photo", "Untuk Foto Ini")
    PRESET_FAVORITES -> t("Favorites", "Favorit")
    PRESET_RECENT -> t("Recent", "Terakhir")
    PRESET_IMPORTED -> t("My LUTs", "LUT Saya")
    PRESET_CITIES -> t("Cities", "Kota")
    PRESET_CINEMA -> t("Cinema", "Sinema")
    PRESET_FILM -> "Film"
    PRESET_CAMERAS -> t("Cameras", "Kamera")
    PRESET_STUDIO -> "Studio"
    PRESET_ALL -> t("All filters", "Semua filter")
    "shelf:Film" -> "Film"
    "shelf:RetroDigital" -> t("Retro Digital", "Digital Retro")
    "shelf:Flagship" -> "Flagship"
    "shelf:Studio" -> "Studio"
    "shelf:Originals" -> "Film Lab"
    "iPhone-inspired" -> t("iPhone-inspired", "Terinspirasi iPhone")
    "Fuji-inspired" -> "Fujifilm"
    "Kodak-inspired" -> "Kodak"
    "Leika" -> t("Leica-inspired", "Terinspirasi Leica")
    "Ricoh GR reference" -> t("Ricoh GR-inspired", "Terinspirasi Ricoh GR")
    "Agpa" -> t("Agfa-inspired", "Terinspirasi Agfa")
    "Ilpord" -> t("Ilford-inspired", "Terinspirasi Ilford")
    "Sinestill" -> t("CineStill-inspired", "Terinspirasi CineStill")
    "Polaris" -> t("Instant-film looks", "Gaya film instan")
    "Pocket CCD" -> t("Pocket CCD", "CCD Saku")
    "Instant & Flash" -> t("Instant & Flash", "Instan & Flash")
    "Canon-inspired" -> t("Canon-inspired", "Terinspirasi Canon")
    "Nikon-inspired" -> t("Nikon-inspired", "Terinspirasi Nikon")
    "Sony-inspired" -> t("Sony-inspired", "Terinspirasi Sony")
    "Panasonic-inspired" -> t("Panasonic-inspired", "Terinspirasi Panasonic")
    "OM-inspired" -> t("OM-inspired", "Terinspirasi OM")
    "Pentax-inspired" -> t("Pentax-inspired", "Terinspirasi Pentax")
    "Sigma-inspired" -> t("Sigma-inspired", "Terinspirasi Sigma")
    "App Camera" -> t("App Camera", "Kamera Aplikasi")
    else -> group
}

@Composable
private fun CropPanel(
    state: EditorState,
    imageAspect: Float,
    onCommit: (EditorState) -> Unit,
    onPreview: (EditorState) -> Unit,
) {
    var geometryTool by rememberSaveable { mutableStateOf("angle") }
    val fullCrop = NormalizedCrop(0f, 0f, 1f, 1f)
    if (state.perspective || state.fitRatio != null) {
        Text(
            t(
                "Crop handles pause while perspective or fit-whole-photo is on. Turn it off to drag the crop.",
                "Pegangan crop berhenti selama perspektif atau muat foto utuh aktif. Matikan untuk menarik crop.",
            ),
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodySmall, color = EditMuted,
        )
    }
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
            ToolPill(label, selected = state.aspect == aspect) {
                if (aspect != state.aspect) {
                    onCommit(
                        state.copy(
                            aspect = aspect,
                            fitWholePhoto = state.fitWholePhoto && aspect.width > 0 && aspect.height > 0,
                            crop = if (state.fitWholePhoto) fullCrop else fitEditorCrop(state.crop, aspect, imageAspect, state.rotationQuarters),
                        ),
                    )
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        listOf("angle" to t("Straighten", "Luruskan"),
            "h" to t("Horizontal perspective", "Perspektif mendatar"),
            "v" to t("Vertical perspective", "Perspektif tegak")).forEach { (tool, label) ->
            val selected = geometryTool == tool
            EditorToolIcon(label, selected, onClick = { geometryTool = tool }) { tint ->
                CropGeometryGlyph(tool, tint)
            }
        }
        Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(24.dp).background(EditBorder))
        IconButton(onClick = {
            val rotated = (state.rotationQuarters + 1) % 4
            onCommit(
                state.copy(
                    rotationQuarters = rotated,
                    crop = if (state.fitWholePhoto) fullCrop else fitEditorCrop(state.crop, state.aspect, imageAspect, rotated),
                ),
            )
        }) {
            RayaIcon(R.drawable.ic_raya_arrow_clockwise_regular, t("Rotate 90°", "Putar 90°"), tint = EditInk)
        }
        IconButton(onClick = { onCommit(state.copy(flipped = !state.flipped)) }) {
            RayaIcon(
                R.drawable.ic_raya_flip_horizontal_regular,
                if (state.flipped) t("Undo horizontal flip", "Batalkan balik horizontal") else t("Flip horizontally", "Balik horizontal"),
                tint = if (state.flipped) EditBlue else EditInk,
            )
        }
        if (state.aspect.width > 0 && state.aspect.height > 0) {
            val fit = state.fitWholePhoto
            Box(
                Modifier.size(48.dp).semantics { contentDescription = t("Fit whole photo", "Muat foto utuh") }
                    .selectable(selected = fit, role = Role.RadioButton, onClick = {
                        onCommit(state.copy(
                            fitWholePhoto = !fit,
                            crop = if (!fit) fullCrop else fitEditorCrop(fullCrop, state.aspect, imageAspect, state.rotationQuarters),
                        ))
                    }),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(R.drawable.ic_raya_image_regular, null, tint = if (fit) EditBlue else EditInk)
            }
        }
        val adjusted = state.aspect != EditorCropAspect.Free || state.rotationQuarters != 0 || state.flipped ||
            state.straightenDeg != 0f || state.crop != fullCrop || state.fitWholePhoto || state.perspective
        IconButton(enabled = adjusted, onClick = {
            onCommit(
                state.copy(
                    crop = NormalizedCrop(0f, 0f, 1f, 1f),
                    aspect = EditorCropAspect.Free,
                    rotationQuarters = 0,
                    flipped = false,
                    straightenDeg = 0f, fitWholePhoto = false, horizontalPerspective = 0f, verticalPerspective = 0f,
                ),
            )
        }) {
            RayaIcon(R.drawable.ic_raya_arrow_counter_clockwise_regular, t("Reset crop", "Atur ulang potongan"), tint = if (adjusted) EditInk else EditMuted.copy(alpha = 0.45f))
        }
    }
    when (geometryTool) {
        "h" -> AdjustSlider(t("Horizontal perspective", "Perspektif mendatar"), state.horizontalPerspective, -1f..1f,
            onPreview = { onPreview(state.copy(horizontalPerspective = it)) },
            onCommit = { onCommit(state.copy(horizontalPerspective = it)) })
        "v" -> AdjustSlider(t("Vertical perspective", "Perspektif tegak"), state.verticalPerspective, -1f..1f,
            onPreview = { onPreview(state.copy(verticalPerspective = it)) },
            onCommit = { onCommit(state.copy(verticalPerspective = it)) })
        else -> AdjustSlider(t("Straighten", "Luruskan"), state.straightenDeg / 15f, -1f..1f,
            displayScale = 15f,
            valueText = { "${(it * 15f).roundToInt()}°" },
            onPreview = { onPreview(state.copy(straightenDeg = it * 15f)) },
            onCommit = { onCommit(state.copy(straightenDeg = it * 15f)) })
    }
}

@Composable
private fun CropGeometryGlyph(tool: String, tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val unit = size.width / 24f
        fun at(x: Int, y: Int) = Offset(x * unit, y * unit)
        val corners = when (tool) {
            "h" -> listOf(at(3, 3), at(21, 7), at(21, 17), at(3, 21))
            "v" -> listOf(at(7, 3), at(17, 3), at(21, 21), at(3, 21))
            else -> listOf(at(4, 8), at(19, 5), at(21, 16), at(6, 19))
        }
        corners.indices.forEach { i -> drawLine(tint, corners[i], corners[(i + 1) % 4], strokeWidth = unit * 1.7f) }
        if (tool == "angle") drawLine(tint, at(3, 22), at(22, 22), strokeWidth = unit * 1.3f)
    }
}

private sealed interface EditorPhotoLoad {
    data object Loading : EditorPhotoLoad
    data class Ready(val bitmap: Bitmap) : EditorPhotoLoad
    data class Failed(val issue: PhotoLoadIssue?) : EditorPhotoLoad
}

private class RenderedEdit(val bitmap: Bitmap, val cropped: Boolean, val padded: Boolean)

/**
 * Mesin render editor yang sama untuk Export mandiri dan Selesai sel
 * kolase: decode, crop/rotate/flip/straighten/perspektif, matriks
 * warna, lalu tone finish. Pemanggil memiliki bitmap hasil dan wajib
 * me-recycle-nya; bitmap sumber selalu dibersihkan di sini.
 */
private fun renderEditedBitmap(
    context: Context, item: MediaItem, state: EditorState, options: EditorExportOptions, checkCancelled: () -> Unit,
): RenderedEdit {
    checkCancelled()
    val heapLimit = editorExportLimit(Runtime.getRuntime().maxMemory())
    val decodeEdge = editorExportDecodeEdge(state, options.maxEdge, heapLimit)
    val source = decodeEditorPhoto(context, item.uri, decodeEdge, fallbackBudgetEdge = heapLimit)
    val crop = editorPixelCrop(source.width, source.height, state.crop, state.pixelAspect, state.rotationQuarters)
    val cropRect = Rect(crop.left, crop.top, crop.right, crop.bottom)
    val cropped = cropRect.width() != source.width || cropRect.height() != source.height
    val width = cropRect.width().coerceAtLeast(1)
    val height = cropRect.height().coerceAtLeast(1)
    val rotated = state.rotationQuarters % 2 != 0
    val cap = options.maxEdge.takeIf { it > 0 }?.coerceAtMost(heapLimit) ?: heapLimit
    val frame = if (state.fitRatio != null) {
        editorCanvasFit(width, height, state.fitRatio, state.rotationQuarters, maxEdge = cap)
    } else {
        val (scaledWidth, scaledHeight) = editorExportDimensions(width, height, cap,
            exactRatio = state.aspect.width > 0 && state.aspect.height > 0)
        val w = if (rotated) scaledHeight else scaledWidth
        val h = if (rotated) scaledWidth else scaledHeight
        EditorCanvasFit(w, h, 0, 0, w, h)
    }
    val out = try {
        Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
    } catch (e: Throwable) {
        source.recycle()
        throw e
    }
    try {
        val canvas = AndroidCanvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(editorInputColorMatrix(state.adj)))
        }
        try {
            canvas.drawColor(if (frame.padded || state.perspective) EDITOR_CANVAS_NEUTRAL else android.graphics.Color.BLACK)
            drawEditorFramedBitmap(canvas, source, cropRect, frame, state.rotationQuarters, state.flipped,
                state.straightenDeg, state.horizontalPerspective, state.verticalPerspective, paint)
        } finally {
            source.recycle()
        }
        applyToneFinish(out, canvas, state.adj, checkCancelled = checkCancelled)
        checkCancelled()
        return RenderedEdit(out, cropped, frame.padded)
    } catch (e: Throwable) {
        out.recycle()
        throw e
    }
}

/**
 * Selesai mode sel kolase: render yang sama, tujuan akhir cache
 * privat aplikasi. Tanpa MediaStore, tanpa Pictures/Raya, tanpa
 * catatan versi foto, jadi album tidak berubah sama sekali.
 */
private fun renderCollageCellEdit(
    context: Context, item: MediaItem, state: EditorState, checkCancelled: () -> Unit,
): MediaItem {
    val rendered = renderEditedBitmap(
        context, item, state,
        EditorExportOptions(EditorExportFormat.Jpeg, maxEdge = 0, quality = 96, keepCameraDate = false),
        checkCancelled,
    )
    try {
        checkCancelled()
        val now = System.currentTimeMillis()
        val file = writeCollageCellEdit(
            context.cacheDir, now, java.util.UUID.randomUUID().toString().take(8),
        ) { stream -> rendered.bitmap.compress(Bitmap.CompressFormat.JPEG, 96, stream) }
        return collageCellMediaItem(file, item.name, rendered.bitmap.width, rendered.bitmap.height, now)
    } finally {
        rendered.bitmap.recycle()
    }
}

/** Export mode mandiri: salinan baru yang terlihat di Pictures/Raya. */
private fun saveEdited(
    context: Context, item: MediaItem, state: EditorState, options: EditorExportOptions, checkCancelled: () -> Unit,
): Uri {
    val rendered = renderEditedBitmap(context, item, state, options, checkCancelled)
    val out = rendered.bitmap
    val cropped = rendered.cropped
    try {
        checkCancelled()
        val format = options.format
        val encoder = when (format) {
            EditorExportFormat.Jpeg -> Bitmap.CompressFormat.JPEG
            EditorExportFormat.Webp -> Bitmap.CompressFormat.WEBP_LOSSY
        }
        val name = "raya-edit-${System.currentTimeMillis()}.${format.extension}"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Raya")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("MediaStore insert failed")
        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!out.compress(encoder, options.quality.coerceIn(40, 100), stream)) {
                    error("Photo encode failed")
                }
            } ?: error("cannot open output")
            checkCancelled()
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
            val cameraDate = if (options.keepCameraDate) runCatching {
                resolver.openInputStream(item.uri)?.use { input ->
                    ExifInterface(input).getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                        ?.trim()?.takeIf { it.matches(Regex("[0-9]{4}:[0-9]{2}:[0-9]{2} [0-9]{2}:[0-9]{2}:[0-9]{2}")) }
                }
            }.getOrNull() else null
            checkCancelled()
            // saveAttributes rewrites the file. Even optional metadata failures can leave
            // partial bytes, so let the pending-row cleanup handle any failed rewrite.
            resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                exif.setAttribute(
                    ExifInterface.TAG_SOFTWARE, "Raya Gallery",
                )
                exif.setAttribute(
                    ExifInterface.TAG_IMAGE_DESCRIPTION,
                    if (aiName != null) {
                        "Edited copy. Source metadata mentions $aiName."
                    } else {
                        "Edited copy made with Raya Gallery."
                    },
                )
                cameraDate?.let { exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, it) }
                exif.saveAttributes()
            } ?: error("Could not write output metadata")
            checkCancelled()
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            // Tanggal kamera juga jadi DATE_TAKEN supaya urutan galeri
            // mengikuti waktu foto, bukan waktu ekspor.
            check(resolver.update(uri, values, null, null) == 1) { "MediaStore publish failed" }
            // DATE_TAKEN terpisah dari publish: tanggal EXIF rusak
            // (0000:00:00) tidak boleh menggagalkan seluruh simpan.
            cameraDate?.let { date ->
                val taken = runCatching {
                    java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.ROOT)
                        .apply { isLenient = false }.parse(date)?.time
                }.getOrNull()
                if (taken != null && taken > 0) runCatching {
                    val dateValues = android.content.ContentValues().apply {
                        put(MediaStore.Images.Media.DATE_TAKEN, taken)
                    }
                    resolver.update(uri, dateValues, null, null)
                }
            }
        } catch (e: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        val otherEdit = state.adj != EditAdjustments() || state.rotationQuarters != 0 || state.flipped || state.straightenDeg != 0f || state.perspective || rendered.padded
        val operation = when {
            cropped && otherEdit -> PhotoVersionOperation.CropAndEdit
            cropped -> PhotoVersionOperation.Crop
            else -> PhotoVersionOperation.Edit
        }
        val ratio = state.aspect.takeIf { (cropped || rendered.padded) && it.width > 0 && it.height > 0 &&
            out.width.toLong() * it.height == out.height.toLong() * it.width }?.label
        PhotoVersions.record(context, item.uri, uri, operation, format.label.uppercase(java.util.Locale.ROOT), ratio)
        return uri
    } finally {
        out.recycle()
    }
}
