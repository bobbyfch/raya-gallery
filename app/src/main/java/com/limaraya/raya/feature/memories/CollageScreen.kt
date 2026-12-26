package com.limaraya.raya.feature.memories

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.provider.MediaStore
import android.util.LruCache
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.activity
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import com.limaraya.raya.data.FilmFilters
import com.limaraya.raya.data.lookPreviewAdjustments
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.CollageLayout
import com.limaraya.raya.data.CollageRatio
import com.limaraya.raya.data.CollageRecipe
import com.limaraya.raya.data.CollagePattern
import com.limaraya.raya.data.collagePhotoBoothLayout
import com.limaraya.raya.data.CollageRepeat
import com.limaraya.raya.data.COLLAGE_PATTERN_DEFAULT_SCALE
import com.limaraya.raya.data.COLLAGE_PATTERN_MIN_SCALE
import com.limaraya.raya.data.COLLAGE_PATTERN_MAX_SCALE
import com.limaraya.raya.data.collageBackgroundIds
import com.limaraya.raya.data.CollagePixelCell
import com.limaraya.raya.data.collagePhotoFrame
import com.limaraya.raya.data.photoPickerIdentity
import com.limaraya.raya.data.pickerSourcesCurrent
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.data.pickerSelection
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.collageLayouts
import com.limaraya.raya.data.collagePixelCells
import com.limaraya.raya.data.swapCollageSlots
import com.limaraya.raya.data.replaceCollageSlot
import com.limaraya.raya.data.FilmFilter
import com.limaraya.raya.data.t
import com.limaraya.raya.data.PhotoCompression
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.feature.editor.editorWorkspace
import com.limaraya.raya.feature.editor.editorPhotoSize
import com.limaraya.raya.feature.editor.editorExportLimit
import com.limaraya.raya.feature.editor.decodeEditorPhoto
import com.limaraya.raya.feature.editor.renderLookTile
import com.limaraya.raya.feature.editor.EditorLookPreviews
import com.limaraya.raya.feature.editor.LookTile
import com.limaraya.raya.feature.editor.LookTileColors
import com.limaraya.raya.feature.editor.LookTileSpec
import com.limaraya.raya.feature.editor.isCollageCellEditUri
import com.limaraya.raya.feature.editor.lookTileStripWidth
import com.limaraya.raya.feature.editor.partitionCollageCellKeys
import com.limaraya.raya.feature.editor.presetReferenceLabel
import com.limaraya.raya.feature.editor.presetDisplayName
import com.limaraya.raya.feature.tools.openSavedMedia
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.RayaPhotoPicker
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaSegmented
import com.limaraya.raya.ui.components.rippleClip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val collageBackgrounds = listOf(
    Triple("White", "Putih", Color.White),
    Triple("Black", "Hitam", Color.Black),
    Triple("Sky", "Langit", Color(0xFF2948B8)),
    Triple("Burgundy", "Burgundi", Color(0xFF7A2E3F)),
    Triple("Olive", "Zaitun", Color(0xFF6B7248)),
    Triple("Cream", "Krem", Color(0xFFF3EAD8)),
)

private const val MAX_PHOTOS = 9
private enum class CollageTab { Layout, Style, Photo }
private data class CollageReceipt(val uri: Uri, val size: Long?)
private data class CollageImport(val uri: Uri, val attempt: Int, val bitmap: Bitmap?)
private class CollagePatternAccessException : Exception()

private fun canReadPattern(context: Context, uri: Uri): Boolean =
    runCatching { context.contentResolver.openInputStream(uri)?.use { true } ?: false }.getOrDefault(false)

@Composable
fun CollageScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    archivedItems: List<MediaItem> = emptyList(),
    initialPhotos: List<MediaItem> = emptyList(),
    // Editor foto penuh untuk satu sel, mode CollageCell: mesin sama
    // seperti editor mandiri, tapi Selesai menerapkan hasil internal
    // ke sel ini dan kembali ke kolase utuh. Tanpa Export per foto dan
    // tanpa salinan di album; ekspor tetap kolase finalnya. Caller
    // melaporkan item internal hasil edit lewat parameter di bawah.
    onEditPhoto: (MediaItem) -> Unit = {},
    editedSlotIdentity: String? = null,
    editedItem: MediaItem? = null,
    editedItems: List<MediaItem> = emptyList(),
    onEditedItemApplied: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var includeArchive by rememberSaveable { mutableStateOf(false) }
    val availableArchive = remember(archivedItems) { archivedItems.filterNot { it.isVideo || it.trashed } }
    val photos = remember(items, initialPhotos, availableArchive, includeArchive, editedItems) {
        (items.asSequence() + initialPhotos.asSequence() + editedItems.asSequence() +
            if (includeArchive) availableArchive.asSequence() else emptySequence())
            .filterNot { it.isVideo || it.trashed }.distinctBy { it.photoPickerIdentity() }.toList()
    }
    val photosByKey = remember(photos) { photos.associateBy { it.photoPickerIdentity() } }
    var selectedKeys by rememberSaveable { mutableStateOf(ArrayList(initialPhotos.take(MAX_PHOTOS).map { it.photoPickerIdentity() })) }
    var fitKeys by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var slotLooks by rememberSaveable { mutableStateOf(hashMapOf<String, String>()) }
    // Saveable so opening the photo editor (entry above this one) and
    // coming back keeps order, undo, layout and every choice intact.
    var previousKeys by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var previousActive by rememberSaveable { mutableIntStateOf(0) }
    val selected = remember(selectedKeys, photosByKey) { pickerSelection(selectedKeys, photosByKey.keys, MAX_PHOTOS).mapNotNull(photosByKey::get) }
    var ratio by rememberSaveable { mutableStateOf(CollageRatio.Square) }
    var layoutId by rememberSaveable(selected.size) { mutableStateOf<String?>(null) }
    val templates = remember(selected.size, ratio) { collageLayouts(selected.size, ratio) }
    val layout = templates.firstOrNull { it.id == layoutId } ?: templates.firstOrNull()
    var activePhoto by rememberSaveable(selected.size) { mutableIntStateOf(0) }
    var gap by rememberSaveable { mutableFloatStateOf(2f) }
    var outerGap by rememberSaveable { mutableStateOf<Float?>(null) }
    var backgroundIndex by rememberSaveable { mutableIntStateOf(0) }
    var pattern by rememberSaveable { mutableStateOf<CollagePattern?>(null) }
    var patternScale by rememberSaveable { mutableFloatStateOf(COLLAGE_PATTERN_DEFAULT_SCALE) }
    var repeat by rememberSaveable { mutableStateOf(CollageRepeat.Grid) }
    // SAF grant stays session-local. Neither the URI nor photo content enters
    // reusable layouts; saved state only keeps it across the editor round-trip.
    var customUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val showPatterns = pattern != null || customUri != null
    var importAttempt by remember { mutableIntStateOf(0) }
    val importResult by produceState<CollageImport?>(null, customUri, importAttempt) {
        val request = customUri
        val attempt = importAttempt
        value = if (request == null) null else withContext(Dispatchers.IO) {
            CollageImport(request, attempt, try {
                decodeEditorPhoto(context, request, COLLAGE_CUSTOM_IMAGE_LIMIT)
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                null
            } catch (_: Exception) {
                null
            })
        }
    }
    val currentImport = importResult?.takeIf { it.uri == customUri && it.attempt == importAttempt }
    val pendingImport = customUri != null && currentImport == null
    val builtIn = remember(pattern) { pattern?.let(::collageBuiltInTile) }
    val backdrop = CollageBackdrop(
        color = collageBackgrounds[backgroundIndex.coerceIn(0, collageBackgrounds.lastIndex)].third.toArgb(),
        tile = if (customUri != null) currentImport?.bitmap else builtIn,
        scale = patternScale,
        repeat = repeat,
    )
    var tab by rememberSaveable { mutableStateOf(CollageTab.Layout) }
    var showingPhotos by rememberSaveable { mutableStateOf(selected.size < 2 && photos.size >= 2) }
    var saving by remember { mutableStateOf(false) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var receipt by remember { mutableStateOf<CollageReceipt?>(null) }
    val patternPickerHost = LocalRayaDocumentPicker.current
    // Local-only pattern pick via the broker (LocalImage keeps
    // EXTRA_LOCAL_ONLY); saving/content-scheme checks stay here.
    RayaPickerResultEffect("collage-pattern") { returned ->
        val result = returned.activity
        val uri = result?.uri
        if (result?.resultCode == Activity.RESULT_OK && !saving && uri?.scheme == "content") {
            customUri = uri
            importAttempt++
            pattern = null
            status = null
        }
    }
    val recipeStore = remember(context.applicationContext) { CollageRecipeStore(context) }
    var savedRecipe by remember(selected.size) { mutableStateOf<CollageRecipe?>(null) }
    var recipeNotice by remember(selected.size) { mutableStateOf<String?>(null) }
    var recipeBusy by remember { mutableStateOf(false) }
    var recipeReady by remember(selected.size) { mutableStateOf(false) }
    val scopeReview = LocalMediaScopeReview.current
    val latestSelected by rememberUpdatedState(selected)
    val latestReview by rememberUpdatedState(scopeReview)
    LaunchedEffect(scopeReview) { if (scopeReview) exportJob?.cancel() }
    LaunchedEffect(photosByKey, selectedKeys) {
        val valid = pickerSelection(selectedKeys, photosByKey.keys, MAX_PHOTOS)
        if (valid != selectedKeys) {
            exportJob?.cancel()
            previousKeys = arrayListOf()
            val keys = valid.mapNotNull(photosByKey::get).mapTo(hashSetOf()) { it.key }
            fitKeys = ArrayList(fitKeys.filter { it in keys })
            slotLooks = HashMap(slotLooks.filterKeys { it in keys })
            selectedKeys = ArrayList(valid)
            status = t("Some photos are no longer available.", "Beberapa foto tidak lagi tersedia.")
        }
    }
    val latestCount by rememberUpdatedState(selected.size)
    LaunchedEffect(recipeStore, selected.size) {
        savedRecipe = withContext(Dispatchers.IO) { recipeStore.load(selected.size) }
        recipeReady = true
    }
    // Kembali dari editor mode sel: hasil internal mengambil selnya.
    // Urutan, tata letak dan jumlah tetap; look sel dilepas karena
    // hasil edit sudah membawa render editor, pilihan muat utuh ikut.
    var appliedItemKey by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(editedSlotIdentity, editedItem, photos, selectedKeys) {
        val slot = editedSlotIdentity ?: return@LaunchedEffect
        val copy = editedItem ?: return@LaunchedEffect
        if (copy.key == appliedItemKey) return@LaunchedEffect
        if (photos.none { it.key == copy.key }) return@LaunchedEffect
        val replaced = replaceCollageSlot(selectedKeys, slot, copy.photoPickerIdentity())
        appliedItemKey = copy.key
        if (replaced == null) {
            onEditedItemApplied()
            return@LaunchedEffect
        }
        if (replaced != selectedKeys) {
            val oldKey = slot.substringBefore('\u001f')
            if (oldKey in fitKeys) fitKeys = ArrayList((fitKeys - oldKey + copy.key).distinct())
            slotLooks = HashMap(slotLooks - oldKey)
            previousKeys = arrayListOf()
            selectedKeys = ArrayList(replaced)
            status = null
        }
        onEditedItemApplied()
    }
    // One small decode of the active photo feeds every filter thumbnail,
    // through the editor's own preview cache. Kept across tab switches;
    // only the latest photo is retained.
    var lookCache by remember { mutableStateOf<Pair<String, EditorLookPreviews>?>(null) }
    val activeItem = selected.getOrNull(activePhoto)
    LaunchedEffect(tab, activeItem?.photoPickerIdentity()) {
        val item = activeItem ?: return@LaunchedEffect
        if (tab != CollageTab.Photo || lookCache?.first == item.photoPickerIdentity()) return@LaunchedEffect
        val previews = try {
            withContext(collagePreviewWorkers) {
                EditorLookPreviews(decodeEditorPhoto(context, item.uri, COLLAGE_LOOK_SOURCE_EDGE))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: OutOfMemoryError) {
            EditorLookPreviews(null)
        } catch (_: Exception) {
            EditorLookPreviews(null)
        }
        lookCache = item.photoPickerIdentity() to previews
    }
    val lookPreviews = lookCache?.takeIf { it.first == activeItem?.photoPickerIdentity() }?.second
    BackHandler(enabled = saving) {}
    if (scopeReview) return

    fun editPhoto(index: Int) {
        if (saving) return
        val item = selected.getOrNull(index) ?: return
        activePhoto = index
        onEditPhoto(item)
    }

    fun swap(from: Int, to: Int) {
        if (saving || from !in selected.indices || to !in selected.indices || from == to) return
        previousKeys = ArrayList(selectedKeys)
        previousActive = activePhoto
        selectedKeys = ArrayList(swapCollageSlots(selected.map { it.photoPickerIdentity() }, from, to))
        activePhoto = to
        status = null
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = !saving) {
                RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back", "Kembali"))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    t("Collage", "Kolase"),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    t("${selected.size}/$MAX_PHOTOS photos", "${selected.size}/$MAX_PHOTOS foto"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (layout != null) IconButton(onClick = { showingPhotos = true }, enabled = !saving) {
                RayaIcon(R.drawable.ic_raya_images_light, t("Change photos", "Ubah foto"))
            }
            RayaPrimaryButton(
                label = if (saving) t("Saving…", "Menyimpan…") else t("Save", "Simpan"),
                enabled = layout != null && !saving && !pendingImport,
                onClick = {
                    val template = layout ?: return@RayaPrimaryButton
                    if (saving) return@RayaPrimaryButton
                    saving = true
                    status = null
                    val export = selected
                    val exportedFit = fitKeys.toSet()
                    val exportedLooks = slotLooks.toMap()
                    val format = ratio
                    val border = gap
                    val exportedMargin = outerGap
                    val exportBackdrop = backdrop
                    val exportedPatternUri = customUri.takeIf { currentImport?.bitmap != null }
                    exportJob = scope.launch {
                        try {
                            val uri = withContext(Dispatchers.IO) {
                                if (exportedPatternUri != null && !canReadPattern(context, exportedPatternUri))
                                    throw CollagePatternAccessException()
                                renderAndSaveCollage(context, export, template, format, border, exportedMargin, exportBackdrop, exportedFit, exportedLooks) {
                                    if (exportedPatternUri != null && !canReadPattern(context, exportedPatternUri))
                                        throw CollagePatternAccessException()
                                    !latestReview && export.map { it.photoPickerIdentity() } == latestSelected.map { it.photoPickerIdentity() } &&
                                        collageSourcesCurrent(context, export)
                                }
                            }
                            receipt = CollageReceipt(uri, PhotoCompression.describe(context, uri).size)
                            onSaved()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: CollagePatternAccessException) {
                            customUri = null
                            status = t("Pattern access was lost. Pick it again or save with the solid background.",
                                "Akses pola terputus. Pilih ulang atau simpan dengan latar warna.")
                        } catch (_: OutOfMemoryError) {
                            status = t("Not enough memory to save this collage.", "Memori tidak cukup untuk menyimpan kolase.")
                        } catch (_: Exception) {
                            status = t(
                                "Couldn't save. Check that the photos are still available.",
                                "Gagal menyimpan. Pastikan semua foto masih bisa dibuka.",
                            )
                        } finally {
                            saving = false
                        }
                    }
                },
            )
        }

        if (availableArchive.isNotEmpty()) {
            RayaChoiceChip(
                label = t("Include archive", "Sertakan arsip"),
                selected = includeArchive,
                onClick = {
                    if (includeArchive) {
                        val seeded = initialPhotos.mapTo(hashSetOf()) { it.photoPickerIdentity() }
                        val archivedKeys = availableArchive.map { it.photoPickerIdentity() }.filterNot { it in seeded }.toSet()
                        previousKeys = arrayListOf()
                        selectedKeys = ArrayList(selectedKeys.filterNot { it in archivedKeys })
                    }
                    includeArchive = !includeArchive
                },
                enabled = !saving,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        receipt?.let { saved ->
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(t("Collage saved", "Kolase tersimpan"), style = MaterialTheme.typography.labelLarge)
                        Text(
                            listOfNotNull("Pictures/Raya", saved.size?.let(::formatSize)).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    RayaSecondaryButton(
                        label = t("Open", "Buka"),
                        onClick = { openSavedMedia(context, saved.uri, "image/jpeg") },
                        enabled = !saving,
                    )
                    IconButton(onClick = { receipt = null }) {
                        RayaIcon(R.drawable.ic_raya_x_regular, t("Dismiss save receipt", "Tutup info penyimpanan"))
                    }
                }
            }
        }

        if (photos.size < 2) {
            EmptyState(
                title = t("Need two photos", "Butuh dua foto"),
                message = t("Add another photo to start a collage.", "Tambahkan foto untuk mulai membuat kolase."),
                modifier = Modifier.weight(1f),
                icon = R.drawable.ic_dashboard,
            )
            return@Column
        }
        if (layout == null) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                RayaIcon(R.drawable.ic_dashboard, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                Text(t("Start with two photos", "Mulai dengan dua foto"),
                    Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                RayaPrimaryButton(
                    label = t("Choose photos", "Pilih foto"),
                    onClick = { showingPhotos = true },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        } else {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val preview: @Composable (Modifier) -> Unit = { modifier ->
                    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val previewWidth = minOf(maxWidth, maxHeight * ratio.aspect)
                            if (previewWidth >= 16.dp) CollagePreview(
                                selected, layout, ratio, gap, outerGap, backdrop, activePhoto, saving, previewWidth, fitKeys, slotLooks,
                                onSelect = { activePhoto = it },
                                onSwap = ::swap,
                                onEdit = ::editPhoto,
                            )
                        }
                    }
                }
                val controls: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier.background(MaterialTheme.colorScheme.surface)) {
                        CollageModeBar(tab, saving, onSelect = { tab = it })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(
                            Modifier.fillMaxWidth().weight(1f).clipToBounds().verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            when (tab) {
                                CollageTab.Layout -> {
                                    CollageLayoutsPanel(
                                        ratio, layout, templates, saving,
                                        onBooth = if (selected.size in 2..4) {
                                            {
                                                collagePhotoBoothLayout(selected.size)?.let {
                                                    ratio = CollageRatio.Booth
                                                    layoutId = it.id
                                                    gap = 3f
                                                    outerGap = 6f
                                                    pattern = null
                                                    customUri = null
                                                    backgroundIndex = 0
                                                    status = null
                                                }
                                            }
                                        } else null,
                                        onRatio = { ratio = it; status = null },
                                        onLayout = { layoutId = it.id; status = null },
                                    )
                                    recipeNotice?.let {
                                        Text(it, style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                CollageTab.Style -> CollageStylesPanel(
                                    gap = gap, outerGap = outerGap, backgroundIndex = backgroundIndex, saving = saving,
                                    showPatterns = showPatterns, pattern = pattern, scale = patternScale, repeat = repeat,
                                    customSelected = customUri != null, customTile = currentImport?.bitmap,
                                    pendingImport = pendingImport,
                                    onMode = { enabled ->
                                        if (enabled && !showPatterns) pattern = CollagePattern.BloomBlue
                                        if (!enabled) { pattern = null; customUri = null }
                                        status = null
                                    },
                                    onGap = { gap = it; status = null },
                                    onOuterGap = { outerGap = it; status = null },
                                    onBackground = { backgroundIndex = it; pattern = null; customUri = null; status = null },
                                    onPattern = {
                                        pattern = it; customUri = null; status = null
                                        if (it == CollagePattern.Washi || it == CollagePattern.Scallop) {
                                            gap = maxOf(gap, 2.5f)
                                            outerGap = maxOf(outerGap ?: gap, 6f)
                                        }
                                    },
                                    onScale = { patternScale = it; status = null },
                                    onRepeat = { repeat = it; status = null },
                                    onImport = {
                                        if (patternPickerHost?.launch("collage-pattern",
                                                RayaDocumentKind.LocalImage) != true)
                                            status = t("No local photo picker is available.", "Pemilih foto lokal tidak tersedia.")
                                    },
                                    onRemoveImport = { customUri = null; status = null },
                                )
                                CollageTab.Photo -> {
                                    val key = selected.getOrNull(activePhoto)?.key
                                    if (key != null) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RayaChoiceChip(
                                                label = t("Fill", "Isi"),
                                                selected = key !in fitKeys,
                                                enabled = !saving,
                                                onClick = { fitKeys = ArrayList(fitKeys - key) },
                                            )
                                            RayaChoiceChip(
                                                label = t("Fit", "Muat utuh"),
                                                selected = key in fitKeys,
                                                enabled = !saving,
                                                onClick = { fitKeys = ArrayList((fitKeys + key).distinct()) },
                                            )
                                            Spacer(Modifier.weight(1f))
                                            TextButton(
                                                onClick = { editPhoto(activePhoto) }, enabled = !saving,
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                RayaIcon(R.drawable.ic_raya_pencil_simple_light, null, Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(t("Edit photo", "Edit foto"))
                                            }
                                        }
                                        // Tile yang sama persis dengan strip preset
                                        // editor (LookTile): ukuran seragam, label
                                        // dua baris, ring terpilih sama, snap scroll.
                                        // Isinya foto terpilih yang dirender tiap look.
                                        val tileColors = MaterialTheme.colorScheme.let { colors ->
                                            LookTileColors(
                                                container = colors.surfaceContainer,
                                                preview = colors.surfaceContainerHigh,
                                                label = colors.onSurface,
                                                selectedLabel = colors.primary,
                                                reference = colors.onSurfaceVariant,
                                                ring = colors.primary,
                                                hairline = colors.outlineVariant,
                                                checkContainer = colors.primary,
                                                checkTint = colors.onPrimary,
                                            )
                                        }
                                        val tileWidth = lookTileStripWidth(LocalDensity.current.fontScale)
                                        val lookStrip = rememberLazyListState()
                                        LazyRow(
                                            state = lookStrip,
                                            flingBehavior = rememberSnapFlingBehavior(lookStrip),
                                            horizontalArrangement = Arrangement.spacedBy(LookTileSpec.gapDp.dp),
                                            modifier = Modifier.selectableGroup(),
                                        ) {
                                            item(key = "original") {
                                                val name = t("Original", "Asli")
                                                LookTile(
                                                    previews = lookPreviews, filter = null, name = name,
                                                    selected = key !in slotLooks, colors = tileColors,
                                                    modifier = Modifier.width(tileWidth),
                                                    tileEdge = COLLAGE_LOOK_TILE_EDGE,
                                                    enabled = !saving, description = name,
                                                ) { slotLooks = HashMap(slotLooks - key) }
                                            }
                                            // Use the active Camera Lab catalog, retaining a selected historical ID.
                                            val lookIds = (FilmFilters.activeAnalogIds + listOfNotNull(slotLooks[key])).distinct()
                                            lookIds.forEach { id ->
                                                item(key = id) {
                                                    val filter = FilmFilters.byId(id)
                                                    val name = filter?.let(::presetDisplayName)
                                                        ?: FilmFilters.displayCode(id)
                                                    LookTile(
                                                        previews = lookPreviews, filter = filter, name = name,
                                                        selected = slotLooks[key] == id, colors = tileColors,
                                                        modifier = Modifier.width(tileWidth),
                                                        tileEdge = COLLAGE_LOOK_TILE_EDGE,
                                                        enabled = !saving,
                                                        description = if (filter == null) name else
                                                            listOfNotNull(name, presetReferenceLabel(filter))
                                                                .joinToString(", "),
                                                    ) { slotLooks = HashMap(slotLooks + (key to id)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (tab == CollageTab.Photo) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(t("Photo", "Foto") + " ${activePhoto + 1}",
                                    Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                                TextButton(onClick = { swap(activePhoto, activePhoto - 1) }, enabled = !saving && activePhoto > 0) {
                                    Text(t("Earlier", "Majukan"))
                                }
                                TextButton(onClick = { swap(activePhoto, activePhoto + 1) }, enabled = !saving && activePhoto < selected.lastIndex) {
                                    Text(t("Later", "Mundurkan"))
                                }
                            }
                            if (tab == CollageTab.Photo && previousKeys.isNotEmpty()) {
                                TextButton(onClick = {
                                    selectedKeys = ArrayList(pickerSelection(previousKeys, photosByKey.keys, MAX_PHOTOS))
                                    activePhoto = previousActive
                                    previousKeys = arrayListOf()
                                    status = null
                                }, enabled = !saving) { Text(t("Undo reorder", "Urungkan urutan")) }
                            }
                            status?.let {
                                Text(it, color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            }
                        }
                        if (tab == CollageTab.Layout) {
                            // Persistent recipe actions belong outside the scrolling inspector.
                            // They must remain above the OS navigation bar, even on short windows.
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            // Reapply ratio, layout, gap and background only. Photo order,
                            // crops and looks remain exactly as selected in this session.
                            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    enabled = !saving && !recipeBusy && recipeReady,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    onClick = {
                                        val presetPattern = pattern.takeIf { customUri == null }
                                        val recipe = CollageRecipe(
                                            selected.size, ratio, layout.id, gap,
                                            collageBackgroundIds[backgroundIndex.coerceIn(0, collageBackgroundIds.lastIndex)],
                                            presetPattern,
                                            if (presetPattern != null) patternScale else COLLAGE_PATTERN_DEFAULT_SCALE,
                                            if (presetPattern != null) repeat else CollageRepeat.Grid,
                                            outerGap,
                                        )
                                        val customOmitted = customUri != null
                                        recipeBusy = true
                                        scope.launch {
                                            try {
                                                val ok = withContext(Dispatchers.IO) { recipeStore.save(recipe) }
                                                if (latestCount == recipe.count) {
                                                    if (ok) savedRecipe = recipe
                                                    recipeNotice = if (ok && customOmitted) t(
                                                        "Layout saved with its solid background. Your pattern image stays in this collage.",
                                                        "Tata letak tersimpan dengan latar warna. Foto pola hanya dipakai di kolase ini.",
                                                    ) else if (ok) t("Layout saved for ${recipe.count} photos", "Tata letak disimpan untuk ${recipe.count} foto")
                                                    else t("Could not save layout", "Gagal menyimpan tata letak")
                                                }
                                            } finally { recipeBusy = false }
                                        }
                                    },
                                ) {
                                    Text(if (savedRecipe == null) t("Save layout", "Simpan tata letak")
                                        else t("Update layout", "Perbarui tata letak"), textAlign = TextAlign.Center)
                                }
                                TextButton(
                                    enabled = !saving && !recipeBusy && recipeReady && savedRecipe != null,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    onClick = {
                                        savedRecipe?.takeIf { it.count == selected.size }?.let { recipe ->
                                            ratio = recipe.ratio
                                            layoutId = recipe.layoutId
                                            gap = recipe.gap
                                            outerGap = recipe.outerGap
                                            backgroundIndex = collageBackgroundIds.indexOf(recipe.backgroundId).coerceAtLeast(0)
                                            pattern = recipe.pattern
                                            patternScale = recipe.patternScale
                                            repeat = recipe.repeat
                                            customUri = null
                                            recipeNotice = t("Saved layout applied", "Tata letak tersimpan diterapkan")
                                            status = null
                                        }
                                    },
                                ) { Text(t("Use saved layout", "Pakai tata letak"), textAlign = TextAlign.Center) }
                            }
                        }
                    }
                }
                val layoutPolicy = editorWorkspace(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
                if (layoutPolicy.sideBySide) {
                    Row(Modifier.fillMaxSize()) {
                        preview(Modifier.weight(1f).fillMaxHeight())
                        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                        controls(Modifier.width(layoutPolicy.inspectorWidth.dp).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        preview(Modifier.weight(1f).fillMaxWidth())
                        val controlsHeight = layoutPolicy.controlsHeight(if (tab == CollageTab.Photo) 340f else 268f)
                        // Stacked controls cap like the editor's bottom
                        // panel instead of stretching sliders across a
                        // tablet portrait window.
                        controls(
                            Modifier.widthIn(max = 640.dp).fillMaxWidth()
                                .height(controlsHeight.dp)
                                .align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
        }
    }
    if (showingPhotos) RayaPhotoPicker(
        // Berkas internal sel hasil edit bukan foto perpustakaan: hanya
        // tampil di pemilih selama sel itu masih bagian kolase ini,
        // supaya pilihan yang ada tidak hilang saat mengubah foto.
        photos = remember(photos, selectedKeys) {
            photos.filter {
                !isCollageCellEditUri(it.key) || it.photoPickerIdentity() in selectedKeys
            }
        },
        existing = selected.map { it.photoPickerIdentity() },
        title = t("Choose photos", "Pilih foto"),
        minimum = 2,
        maximum = MAX_PHOTOS,
        onDismiss = { showingPhotos = false },
        onApply = { chosen ->
            val keys = chosen.mapTo(hashSetOf()) { it.key }
            selectedKeys = ArrayList(chosen.map { it.photoPickerIdentity() })
            fitKeys = ArrayList(fitKeys.filter { it in keys })
            slotLooks = HashMap(slotLooks.filterKeys { it in keys })
            previousKeys = arrayListOf()
            showingPhotos = false
            status = null
        },
    )
}

@Composable
private fun CollageModeBar(tab: CollageTab, saving: Boolean, onSelect: (CollageTab) -> Unit) {
    RayaSegmented(
        options = listOf(
            CollageTab.Layout to t("Layout", "Tata letak"),
            CollageTab.Style to t("Style", "Gaya"),
            CollageTab.Photo to t("Photo", "Foto"),
        ),
        selected = tab,
        enabled = !saving,
        onSelect = onSelect,
        modifier = Modifier.padding(horizontal = 8.dp),
        icons = mapOf(
            CollageTab.Layout to R.drawable.ic_raya_grid_four_light,
            CollageTab.Style to R.drawable.ic_raya_sliders_horizontal_regular,
            CollageTab.Photo to R.drawable.ic_raya_image_regular,
        ),
    )
}

@Composable
private fun CollageLayoutsPanel(
    ratio: CollageRatio,
    layout: CollageLayout,
    templates: List<CollageLayout>,
    saving: Boolean,
    onBooth: (() -> Unit)?,
    onRatio: (CollageRatio) -> Unit,
    onLayout: (CollageLayout) -> Unit,
) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onBooth != null) RayaChoiceChip(
            label = t("Photo booth", "Bilik foto"),
            selected = ratio == CollageRatio.Booth,
            enabled = !saving,
            onClick = { onBooth() },
        )
        CollageRatio.entries.filter { it != CollageRatio.Booth }.forEach { option ->
            RayaChoiceChip(
                label = "${option.x}:${option.y}",
                selected = option == ratio,
                enabled = !saving,
                onClick = { onRatio(option) },
            )
        }
    }
    val layoutStrip = rememberLazyListState()
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        state = layoutStrip,
        flingBehavior = rememberSnapFlingBehavior(layoutStrip),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(templates.size, key = { templates[it].id }) { position ->
            val candidate = templates[position]
            val active = candidate.id == layout.id
            val shape = RoundedCornerShape(10.dp)
            val colors = MaterialTheme.colorScheme
            Box(
                Modifier.size(56.dp).clip(shape)
                    .background(if (active) colors.secondaryContainer else colors.surfaceContainer)
                    .border(if (active) 2.dp else 1.dp, if (active) colors.primary else colors.outlineVariant, shape)
                    .selectable(active, enabled = !saving, role = Role.RadioButton) { onLayout(candidate) }
                    .semantics { contentDescription = t("Layout", "Tata letak") + " ${position + 1}" },
                contentAlignment = Alignment.Center,
            ) {
                val outline = colors.onSurfaceVariant.copy(alpha = 0.5f)
                CollageSlots(candidate, 4f, Modifier.widthIn(max = if (ratio == CollageRatio.Booth) 14.dp else 36.dp).fillMaxWidth().aspectRatio(if (ratio == CollageRatio.Booth) ratio.aspect else 1f)) {
                    candidate.cells.forEach { Box(Modifier.background(outline, RoundedCornerShape(1.dp))) }
                }
            }
        }
    }
}

@Composable
private fun CollageStylesPanel(
    gap: Float,
    outerGap: Float?,
    backgroundIndex: Int,
    saving: Boolean,
    showPatterns: Boolean,
    pattern: CollagePattern?,
    scale: Float,
    repeat: CollageRepeat,
    customSelected: Boolean,
    customTile: Bitmap?,
    pendingImport: Boolean,
    onMode: (Boolean) -> Unit,
    onGap: (Float) -> Unit,
    onOuterGap: (Float?) -> Unit,
    onBackground: (Int) -> Unit,
    onPattern: (CollagePattern) -> Unit,
    onScale: (Float) -> Unit,
    onRepeat: (CollageRepeat) -> Unit,
    onImport: () -> Unit,
    onRemoveImport: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(t("Spacing", "Jarak"), style = MaterialTheme.typography.labelLarge)
        val number = java.text.NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }
        Text("${number.format(gap)}%", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    }
    Slider(value = gap, onValueChange = onGap, valueRange = 0f..4f, enabled = !saving,
        modifier = Modifier.semantics { contentDescription = t("Photo spacing", "Jarak foto") })
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(t("Outer margin", "Tepi luar"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        RayaChoiceChip(
            label = t("Follow spacing", "Ikuti jarak"),
            selected = outerGap == null,
            enabled = !saving,
            onClick = { onOuterGap(if (outerGap == null) gap else null) },
        )
    }
    if (outerGap != null) Slider(
        outerGap, { onOuterGap(it) }, valueRange = 0f..6f, enabled = !saving,
        modifier = Modifier.semantics { contentDescription = t("Outer margin", "Tepi luar") },
    )
    Text(t("Background", "Latar"), style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 3.dp).semantics { heading() })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
        RayaChoiceChip(
            label = t("Color", "Warna"),
            selected = !showPatterns,
            enabled = !saving,
            onClick = { onMode(false) },
        )
        RayaChoiceChip(
            label = t("Pattern", "Pola"),
            selected = showPatterns,
            enabled = !saving,
            onClick = { onMode(true) },
        )
    }
    if (!showPatterns) {
        val colorStrip = rememberLazyListState()
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
            state = colorStrip,
            flingBehavior = rememberSnapFlingBehavior(colorStrip),
        ) {
            items(collageBackgrounds.size, key = { collageBackgroundIds[it] }) { index ->
                val (en, id, color) = collageBackgrounds[index]
                CollageStyleSwatch(t(en, id), CollageBackdrop(color.toArgb()),
                    chosen = pattern == null && !customSelected && index == backgroundIndex,
                    enabled = !saving, onClick = { onBackground(index) })
            }
        }
    } else {
        val patternStrip = rememberLazyListState()
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
            state = patternStrip,
            flingBehavior = rememberSnapFlingBehavior(patternStrip),
        ) {
            item("import-pattern") {
                CollageStyleSwatch(
                    t("Image", "Gambar"), CollageBackdrop(colors.surfaceContainer.toArgb(), customTile),
                    chosen = customSelected, enabled = !saving, importAction = customTile == null, onClick = onImport)
            }
            items(CollagePattern.entries.size, key = { CollagePattern.entries[it].id }) { index ->
                val option = CollagePattern.entries[index]
                val bitmap = remember(option) { collageBuiltInTile(option) }
                CollageStyleSwatch(t(option.english, option.indonesian), CollageBackdrop(colors.surface.toArgb(), bitmap),
                    chosen = pattern == option && !customSelected, enabled = !saving, onClick = { onPattern(option) })
            }
        }
        if (pendingImport || (customSelected && customTile == null)) Text(
            if (pendingImport) t("Opening pattern…", "Membuka pola…")
            else t("Image unavailable. Using the solid color.", "Gambar tidak bisa dibuka. Latar warna dipakai."),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = colors.onSurfaceVariant,
        )
        if (pattern != null || customTile != null) {
            Text(t("Pattern size", "Ukuran pola"), style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp))
            Slider(scale, onScale, valueRange = COLLAGE_PATTERN_MIN_SCALE..COLLAGE_PATTERN_MAX_SCALE,
                enabled = !saving,
                modifier = Modifier.semantics { contentDescription = t("Pattern size", "Ukuran pola") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
                RayaChoiceChip(
                    label = t("Tile", "Ulang"),
                    selected = repeat == CollageRepeat.Grid,
                    enabled = !saving,
                    onClick = { onRepeat(CollageRepeat.Grid) },
                )
                RayaChoiceChip(
                    label = t("Mirror edges", "Cermin"),
                    selected = repeat == CollageRepeat.Mirror,
                    enabled = !saving,
                    onClick = { onRepeat(CollageRepeat.Mirror) },
                )
            }
        }
        if (customSelected) TextButton(onClick = onRemoveImport, enabled = !saving) {
            Text(t("Remove image", "Lepas gambar"))
        }
    }
    if (gap == 0f && (outerGap ?: 0f) == 0f && (pattern != null || customTile != null)) Text(
        t("Increase spacing or the outer margin to show the pattern.", "Besarkan jarak atau tepi luar agar pola terlihat."),
        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
    )
}

@Composable
private fun CollageStyleSwatch(
    label: String,
    backdrop: CollageBackdrop,
    chosen: Boolean,
    enabled: Boolean,
    importAction: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.width(74.dp).heightIn(min = 64.dp).rippleClip(shape)
            .selectable(chosen, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.size(54.dp).clip(shape).collageBackdrop(backdrop, swatch = true)
                .border(if (chosen) 2.dp else 1.dp, if (chosen) colors.primary else colors.outline, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (importAction) RayaIcon(R.drawable.ic_raya_images_light, null, Modifier.size(21.dp), tint = colors.onSurfaceVariant)
            if (chosen) Box(
                Modifier.align(Alignment.BottomEnd).padding(4.dp).size(18.dp).background(colors.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(R.drawable.ic_check, null, Modifier.size(11.dp), tint = colors.onPrimary)
            }
        }
        // Slot label dua baris tetap: swatch sebaris sama tinggi
        // berapa pun panjang namanya.
        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private const val COLLAGE_LOOK_SOURCE_EDGE = 256
private const val COLLAGE_LOOK_TILE_EDGE = 80

@Composable
private fun NumberBadge(number: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(23.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(number.toString(), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CollageSlots(
    layout: CollageLayout,
    gap: Float,
    modifier: Modifier,
    outerGap: Float? = null,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth.coerceAtLeast(1)
        val height = constraints.maxHeight.coerceAtLeast(1)
        val areas = collagePixelCells(layout, width, height, gap, outerGap)
        val measured = measurables.mapIndexed { i, measurable ->
            val area = areas[i]
            measurable.measure(Constraints.fixed(area.right - area.left, area.bottom - area.top))
        }
        layout(width, height) {
            measured.forEachIndexed { i, child -> child.place(areas[i].left, areas[i].top) }
        }
    }
}

@Composable
private fun CollagePreview(
    photos: List<MediaItem>, layout: CollageLayout, ratio: CollageRatio,
    gap: Float, outerGap: Float?, backdrop: CollageBackdrop, active: Int, saving: Boolean, maxWidth: Dp,
    fitKeys: List<String>, slotLooks: Map<String, String>,
    onSelect: (Int) -> Unit, onSwap: (Int, Int) -> Unit, onEdit: (Int) -> Unit,
) {
    var dragFrom by remember(layout.id) { mutableIntStateOf(-1) }
    var dragTarget by remember(layout.id) { mutableIntStateOf(-1) }
    // Read inside graphicsLayer (draw phase): following the finger never
    // recomposes cells, re-decodes bitmaps or re-applies filters.
    val dragOffset = remember(layout.id) { mutableStateOf(Offset.Zero) }
    val latestSwap by rememberUpdatedState(onSwap)
    CollageSlots(
        layout = layout,
        gap = gap,
        outerGap = outerGap,
        modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth().aspectRatio(ratio.aspect)
            .collageBackdrop(backdrop)
            .pointerInput(layout.id, photos, ratio, gap, outerGap, saving) {
                if (saving) return@pointerInput
                // Geometry belongs to this drag, not to the lifetime of the
                // pointer modifier (which survives window and layout resizing).
                var dragSize = size
                var regions = collagePixelCells(layout, dragSize.width.coerceAtLeast(1), dragSize.height.coerceAtLeast(1), gap, outerGap)
                fun hit(point: Offset): Int = regions.indexOfFirst {
                    point.x >= it.left && point.x < it.right && point.y >= it.top && point.y < it.bottom
                }
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { point ->
                            dragOffset.value = Offset.Zero
                            dragSize = size
                            regions = collagePixelCells(layout, dragSize.width.coerceAtLeast(1), dragSize.height.coerceAtLeast(1), gap, outerGap)
                            dragFrom = hit(point)
                            dragTarget = dragFrom
                        },
                        onDrag = { change, dragAmount ->
                            if (dragSize != size) {
                                dragFrom = -1
                                dragTarget = -1
                                dragOffset.value = Offset.Zero
                            } else if (dragFrom >= 0) {
                                change.consume()
                                dragOffset.value += dragAmount
                                dragTarget = hit(change.position)
                            }
                        },
                        onDragEnd = {
                            if (dragSize == size && dragFrom >= 0 && dragTarget >= 0 && dragFrom != dragTarget)
                                latestSwap(dragFrom, dragTarget)
                            dragFrom = -1
                            dragTarget = -1
                            dragOffset.value = Offset.Zero
                        },
                        onDragCancel = {
                            dragFrom = -1
                            dragTarget = -1
                            dragOffset.value = Offset.Zero
                        },
                    )
                } finally {
                    dragFrom = -1
                    dragTarget = -1
                    dragOffset.value = Offset.Zero
                }
            },
    ) {
        photos.forEachIndexed { index, item ->
            val isActive = index == active || index == dragTarget
            Box(
                Modifier
                    .zIndex(if (index == dragFrom) 1f else 0f)
                    .then(
                        if (index == dragFrom) Modifier.graphicsLayer {
                            translationX = dragOffset.value.x
                            translationY = dragOffset.value.y
                            scaleX = 1.03f
                            scaleY = 1.03f
                            shadowElevation = 12f
                        } else Modifier
                    )
                    .selectable(isActive, enabled = !saving, role = Role.Button) { onSelect(index) }
                    .semantics {
                        contentDescription = t("Photo", "Foto") + " ${index + 1}: ${item.name}"
                        customActions = if (saving) emptyList() else buildList {
                            add(CustomAccessibilityAction(t("Edit photo", "Edit foto")) { onEdit(index); true })
                            if (index > 0) add(CustomAccessibilityAction(t("Move earlier", "Majukan")) { onSwap(index, index - 1); true })
                            if (index < photos.lastIndex) add(CustomAccessibilityAction(t("Move later", "Mundurkan")) { onSwap(index, index + 1); true })
                        }
                    },
            ) {
                CollageCellPreview(
                    item = item, fit = item.key in fitKeys, lookId = slotLooks[item.key],
                )
                if (isActive) Box(Modifier.fillMaxSize().border(2.dp, MaterialTheme.colorScheme.primary))
                NumberBadge(index + 1, Modifier.align(Alignment.BottomEnd).padding(5.dp))
                if (index == active && !saving) Box(
                    Modifier.align(Alignment.TopEnd).size(48.dp).rippleClip(CircleShape)
                        .clickable(role = Role.Button) { onEdit(index) }
                        .semantics { contentDescription = t("Edit photo", "Edit foto") + " ${index + 1}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(36.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.92f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        RayaIcon(R.drawable.ic_raya_pencil_simple_light, null, Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }
}

private const val COLLAGE_PREVIEW_EDGE = 512
private val collagePreviewWorkers = Dispatchers.IO.limitedParallelism(2)

internal data class RenderedCollageCell(val bitmap: Bitmap, val destination: CollagePixelCell)

/**
 * Filtered cell bitmaps, bounded. Dragging, spacing sliders and slot swaps
 * reuse these instead of decoding and re-filtering per frame; a resize
 * keeps showing the previous bitmap (scaled by layout) until the exact
 * size renders once the size settles. Nothing here is recycled while a
 * cell may still draw it; eviction only drops the reference.
 */
private object CollageCellCache {
    private const val BUDGET_BYTES = 24 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(BUDGET_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private fun prefix(item: MediaItem, fit: Boolean, lookId: String?): String =
        "${item.photoPickerIdentity()}|${if (fit) 1 else 0}|${lookId.orEmpty()}|"

    fun get(item: MediaItem, fit: Boolean, lookId: String?, width: Int, height: Int): Bitmap? =
        cache.get(prefix(item, fit, lookId) + "${width}x$height")

    /** Any size of the same photo/fit/look, as a no-blink placeholder. */
    fun fallback(item: MediaItem, fit: Boolean, lookId: String?): Bitmap? {
        val wanted = prefix(item, fit, lookId)
        return cache.snapshot().entries.lastOrNull { it.key.startsWith(wanted) }?.value
    }

    fun put(item: MediaItem, fit: Boolean, lookId: String?, width: Int, height: Int, bitmap: Bitmap) {
        cache.put(prefix(item, fit, lookId) + "${width}x$height", bitmap)
    }
}

@Composable
private fun CollageCellPreview(item: MediaItem, fit: Boolean, lookId: String?) {
    val context = LocalContext.current.applicationContext
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    val frameSize = remember(bounds) {
        if (bounds.width > 0 && bounds.height > 0) {
            editorPhotoSize(bounds.width, bounds.height, COLLAGE_PREVIEW_EDGE)
        } else null
    }
    // Keyed by photo only: fit/look changes keep the old bitmap on screen
    // until its replacement renders, never a white/transparent blink.
    var shown by remember(item.photoPickerIdentity()) {
        mutableStateOf(CollageCellCache.fallback(item, fit, lookId))
    }
    var failed by remember(item.photoPickerIdentity()) { mutableStateOf(false) }
    var renderedFor by remember(item.photoPickerIdentity()) { mutableStateOf<String?>(null) }
    LaunchedEffect(item.photoPickerIdentity(), fit, lookId, frameSize) {
        val size = frameSize ?: return@LaunchedEffect
        CollageCellCache.get(item, fit, lookId, size.width, size.height)?.let {
            shown = it
            failed = false
            renderedFor = "$fit|${lookId.orEmpty()}"
            return@LaunchedEffect
        }
        // Spacing/drag resizes arrive per frame; layout scales the bitmap
        // already shown, and the exact render runs once the size settles.
        // A fit/look change renders at once, still over the old bitmap.
        if (shown != null && renderedFor == "$fit|${lookId.orEmpty()}") delay(140)
        try {
            val rendered = withContext(collagePreviewWorkers) {
                renderCollageCell(context, item.uri, size.width, size.height, fit, lookId)
            }
            CollageCellCache.put(item, fit, lookId, size.width, size.height, rendered.bitmap)
            shown = rendered.bitmap
            failed = false
            renderedFor = "$fit|${lookId.orEmpty()}"
        } catch (error: CancellationException) {
            throw error
        } catch (_: OutOfMemoryError) {
            if (shown == null) failed = true
        } catch (_: Exception) {
            if (shown == null) failed = true
        }
    }
    val imageBitmap = remember(shown) { shown?.asImageBitmap() }
    Box(
        Modifier.fillMaxSize().onSizeChanged { bounds = it }.clipToBounds()
            .then(
                if (shown == null) Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            imageBitmap != null -> Image(
                bitmap = imageBitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                // The renderer already cropped or fit the exact source frame;
                // during a resize this only scales the cached bitmap.
                contentScale = ContentScale.Fit,
            )
            failed -> Text(t("Preview unavailable", "Pratinjau tidak tersedia"),
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.background(MaterialTheme.colorScheme.surface).padding(4.dp))
            else -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        }
    }
}

/** One renderer for preview and export, including the Camera Lab's LUT and finish pass. */
internal suspend fun renderCollageCell(
    context: Context, uri: Uri, cellWidth: Int, cellHeight: Int, fit: Boolean, lookId: String?,
): RenderedCollageCell {
    coroutineContext.ensureActive()
    val edge = minOf(maxOf(cellWidth, cellHeight) * 2, editorExportLimit(Runtime.getRuntime().maxMemory()))
    val source = decodeEditorPhoto(context, uri, edge)
    try {
        val frame = collagePhotoFrame(source.width, source.height, cellWidth, cellHeight, fit)
        val crop = Rect(frame.source.left, frame.source.top, frame.source.right, frame.source.bottom)
        val dest = frame.destination
        val adjustments = lookPreviewAdjustments(FilmFilters.byId(lookId))
        val rendered = renderLookTile(source, crop, dest.right - dest.left, dest.bottom - dest.top, adjustments, lutSize = 33)
        return RenderedCollageCell(rendered, dest)
    } finally {
        source.recycle()
    }
}

/**
 * Sumber ekspor kolase masih sah: foto perpustakaan diperiksa ke
 * MediaStore seperti biasa, sel hasil edit internal cukup diperiksa
 * berkas cache privatnya masih ada. Sel internal tidak pernah
 * menuntut baris MediaStore, karena memang tidak dibuatkan salinan.
 */
internal suspend fun collageSourcesCurrent(context: Context, photos: List<MediaItem>): Boolean {
    val (cellKeys, _) = partitionCollageCellKeys(photos.map { it.key })
    val cells = photos.filter { it.key in cellKeys }
    val library = photos.filterNot { it.key in cellKeys }
    if (cells.any { item ->
            val path = item.uri.path ?: return@any true
            !java.io.File(path).let { it.isFile && it.length() > 0 }
        }
    ) return false
    return library.isEmpty() || pickerSourcesCurrent(context, library)
}

/** Preview and JPEG share exact center-crop/fit geometry and the nonlinear look renderer. */
private suspend fun renderAndSaveCollage(
    context: Context,
    photos: List<MediaItem>,
    layout: CollageLayout,
    ratio: CollageRatio,
    gap: Float,
    outerGap: Float?,
    backdrop: CollageBackdrop,
    fitKeys: Set<String>,
    slotLooks: Map<String, String>,
    authorizePublish: suspend () -> Boolean,
): Uri {
    check(layout.cells.size == photos.size)
    val (width, height) = ratio.outputSize()
    val regions = collagePixelCells(layout, width, height, gap, outerGap)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        canvas.paintCollageBackdrop(width, height, backdrop)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        photos.forEachIndexed { index, item ->
            coroutineContext.ensureActive()
            val region = regions[index]
            val cell = renderCollageCell(
                context, item.uri, region.right - region.left, region.bottom - region.top,
                fit = item.key in fitKeys, lookId = slotLooks[item.key],
            )
            try {
                val dest = cell.destination
                canvas.drawBitmap(cell.bitmap, (region.left + dest.left).toFloat(),
                    (region.top + dest.top).toFloat(), paint)
            } finally {
                cell.bitmap.recycle()
            }
        }
        coroutineContext.ensureActive()
        return saveToMediaStore(context, bitmap, authorizePublish = authorizePublish)
    } finally {
        bitmap.recycle()
    }
}

internal suspend fun saveToMediaStore(
    context: Context, bitmap: Bitmap, namePrefix: String = "Raya-Kolase",
    authorizePublish: suspend () -> Boolean = { true },
): Uri {
    require(namePrefix.matches(Regex("[A-Za-z0-9-]{1,40}")))
    val resolver = context.contentResolver
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$namePrefix-$stamp.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Raya")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(
        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
        values,
    ) ?: throw IllegalStateException(
        t(
            "MediaStore refused the new file.",
            "MediaStore menolak berkas baru.",
        ),
    )
    try {
        val stream = resolver.openOutputStream(uri)
            ?: throw IllegalStateException(
                t(
                    "Couldn't open the destination file.",
                    "Tidak bisa membuka berkas tujuan.",
                ),
            )
        stream.use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) {
                throw IllegalStateException(
                    t(
                        "Couldn't write the collage JPEG.",
                        "Gagal menulis JPEG kolase.",
                    ),
                )
            }
        }
        coroutineContext.ensureActive()
        check(authorizePublish()) { "Source photos changed" }
        coroutineContext.ensureActive()
        val done = ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }
        if (resolver.update(uri, done, null, null) <= 0) {
            throw IllegalStateException(
                t(
                    "MediaStore refused to publish the collage.",
                    "MediaStore menolak menerbitkan kolase.",
                ),
            )
        }
        return uri
    } catch (e: Throwable) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
    }
}
