package com.limaraya.raya.feature.memories

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.provider.MediaStore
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material3.FilterChip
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
import com.limaraya.raya.data.collageBackgroundIds
import com.limaraya.raya.data.CollagePixelCell
import com.limaraya.raya.data.collagePhotoFrame
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.collageLayouts
import com.limaraya.raya.data.collagePixelCells
import com.limaraya.raya.data.swapCollageSlots
import com.limaraya.raya.data.t
import com.limaraya.raya.data.PhotoCompression
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.feature.editor.editorWorkspace
import com.limaraya.raya.feature.editor.editorPhotoSize
import com.limaraya.raya.feature.editor.editorExportLimit
import com.limaraya.raya.feature.editor.decodeEditorPhoto
import com.limaraya.raya.feature.editor.renderLookTile
import com.limaraya.raya.feature.tools.openSavedMedia
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val collageBackgrounds = listOf(
    Triple("White", "Putih", Color.White),
    Triple("Black", "Hitam", Color.Black),
    Triple("Artistic Blue", "Biru Artistik", Color(0xFF2948B8)),
    Triple("Burgundy", "Burgundi", Color(0xFF7A2E3F)),
    Triple("Olive", "Zaitun", Color(0xFF6B7248)),
    Triple("Cream", "Krem", Color(0xFFF3EAD8)),
)

private const val MAX_PHOTOS = 9
private enum class CollageTab { Layout, Style, Photo }
private data class CollageOrder(val keys: ArrayList<String>, val active: Int)
private data class CollageReceipt(val uri: Uri, val size: Long?)

@Composable
fun CollageScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    archivedItems: List<MediaItem> = emptyList(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var includeArchive by rememberSaveable { mutableStateOf(false) }
    val availableArchive = remember(archivedItems) { archivedItems.filterNot { it.isVideo || it.trashed } }
    val photos = remember(items, availableArchive, includeArchive) {
        (items.asSequence() + if (includeArchive) availableArchive.asSequence() else emptySequence())
            .filterNot { it.isVideo || it.trashed }.distinctBy { it.key }.toList()
    }
    val photosByKey = remember(photos) { photos.associateBy { it.key } }
    var selectedKeys by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var fitKeys by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var slotLooks by rememberSaveable { mutableStateOf(hashMapOf<String, String>()) }
    var previousOrder by remember { mutableStateOf<CollageOrder?>(null) }
    val selected = remember(selectedKeys, photosByKey) { selectedKeys.mapNotNull(photosByKey::get) }
    var ratio by rememberSaveable { mutableStateOf(CollageRatio.Square) }
    var layoutId by rememberSaveable(selected.size) { mutableStateOf<String?>(null) }
    val templates = remember(selected.size, ratio) { collageLayouts(selected.size, ratio) }
    val layout = templates.firstOrNull { it.id == layoutId } ?: templates.firstOrNull()
    var activePhoto by rememberSaveable(selected.size) { mutableIntStateOf(0) }
    var gap by rememberSaveable { mutableFloatStateOf(2f) }
    var backgroundIndex by rememberSaveable { mutableIntStateOf(0) }
    val background = collageBackgrounds[backgroundIndex.coerceIn(0, collageBackgrounds.lastIndex)].third
    var tab by rememberSaveable { mutableStateOf(CollageTab.Layout) }
    var showingPhotos by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var receipt by remember { mutableStateOf<CollageReceipt?>(null) }
    val recipeStore = remember(context.applicationContext) { CollageRecipeStore(context) }
    var savedRecipe by remember(selected.size) { mutableStateOf<CollageRecipe?>(null) }
    var recipeNotice by remember(selected.size) { mutableStateOf<String?>(null) }
    var recipeBusy by remember { mutableStateOf(false) }
    var recipeReady by remember(selected.size) { mutableStateOf(false) }
    val latestCount by rememberUpdatedState(selected.size)
    LaunchedEffect(recipeStore, selected.size) {
        savedRecipe = withContext(Dispatchers.IO) { recipeStore.load(selected.size) }
        recipeReady = true
    }
    BackHandler(enabled = saving) {}

    fun swap(from: Int, to: Int) {
        if (saving || from !in selected.indices || to !in selected.indices || from == to) return
        previousOrder = CollageOrder(ArrayList(selectedKeys), activePhoto)
        selectedKeys = ArrayList(swapCollageSlots(selected.map { it.key }, from, to))
        activePhoto = to
        status = null
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = !saving) {
                RayaIcon(R.drawable.ic_arrow_back, t("Back", "Kembali"))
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
            Button(
                enabled = layout != null && !saving,
                onClick = {
                    val template = layout ?: return@Button
                    if (saving) return@Button
                    saving = true
                    status = null
                    val export = selected
                    val exportedFit = fitKeys.toSet()
                    val exportedLooks = slotLooks.toMap()
                    val format = ratio
                    val border = gap
                    val color = background
                    scope.launch {
                        try {
                            val uri = withContext(Dispatchers.IO) {
                                renderAndSaveCollage(context, export, template, format, border, color, exportedFit, exportedLooks)
                            }
                            receipt = CollageReceipt(uri, PhotoCompression.describe(context, uri).size)
                            onSaved()
                        } catch (e: CancellationException) {
                            throw e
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
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else Text(t("Save", "Simpan"))
            }
        }

        if (availableArchive.isNotEmpty()) {
            FilterChip(
                selected = includeArchive,
                onClick = {
                    if (includeArchive) {
                        val archivedKeys = availableArchive.mapTo(hashSetOf(), MediaItem::key)
                        previousOrder = null
                        selectedKeys = ArrayList(selectedKeys.filterNot { it in archivedKeys })
                    }
                    includeArchive = !includeArchive
                },
                enabled = !saving,
                label = { Text(t("Include archive", "Sertakan arsip")) },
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
                    TextButton(onClick = { openSavedMedia(context, saved.uri, "image/jpeg") }, enabled = !saving) {
                        Text(t("Open", "Buka"))
                    }
                    IconButton(onClick = { receipt = null }) {
                        RayaIcon(R.drawable.ic_close, t("Dismiss save receipt", "Tutup info penyimpanan"))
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
                Button(onClick = { showingPhotos = true }, modifier = Modifier.padding(top = 10.dp)) {
                    Text(t("Choose photos", "Pilih foto"))
                }
            }
        } else {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val preview: @Composable (Modifier) -> Unit = { modifier ->
                    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val previewWidth = minOf(maxWidth, maxHeight * ratio.aspect)
                            if (previewWidth >= 16.dp) CollagePreview(
                                selected, layout, ratio, gap, background, activePhoto, saving, previewWidth, fitKeys, slotLooks,
                                onSelect = { activePhoto = it },
                                onSwap = ::swap,
                            )
                        }
                    }
                }
                val controls: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier.background(MaterialTheme.colorScheme.surface)) {
                        CollageModeBar(tab, saving, onSelect = { tab = it })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(
                            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            when (tab) {
                                CollageTab.Layout -> {
                                    CollageLayoutsPanel(
                                        ratio, layout, templates, saving,
                                        onRatio = { ratio = it; status = null },
                                        onLayout = { layoutId = it.id; status = null },
                                    )
                                    // Reapply ratio, layout, gap and background only. Photo order,
                                    // crops and looks remain exactly as selected in this session.
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            enabled = !saving && !recipeBusy && recipeReady,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                val recipe = CollageRecipe(selected.size, ratio, layout.id, gap,
                                                    collageBackgroundIds[backgroundIndex.coerceIn(0, collageBackgroundIds.lastIndex)])
                                                recipeBusy = true
                                                scope.launch {
                                                    try {
                                                        val ok = withContext(Dispatchers.IO) { recipeStore.save(recipe) }
                                                        if (latestCount == recipe.count) {
                                                            if (ok) savedRecipe = recipe
                                                            recipeNotice = if (ok) t("Layout saved for ${recipe.count} photos", "Tata letak disimpan untuk ${recipe.count} foto")
                                                            else t("Could not save layout", "Gagal menyimpan tata letak")
                                                        }
                                                    } finally { recipeBusy = false }
                                                }
                                            },
                                        ) {
                                            Text(if (savedRecipe == null) t("Save layout", "Simpan tata letak")
                                                else t("Update saved layout", "Perbarui tata letak"))
                                        }
                                        TextButton(
                                            enabled = !saving && !recipeBusy && recipeReady && savedRecipe != null,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                savedRecipe?.takeIf { it.count == selected.size }?.let { recipe ->
                                                    ratio = recipe.ratio
                                                    layoutId = recipe.layoutId
                                                    gap = recipe.gap
                                                    backgroundIndex = collageBackgroundIds.indexOf(recipe.backgroundId).coerceAtLeast(0)
                                                    recipeNotice = t("Saved layout applied", "Tata letak tersimpan diterapkan")
                                                    status = null
                                                }
                                            },
                                        ) { Text(t("Use saved layout", "Pakai tata letak")) }
                                    }
                                    recipeNotice?.let {
                                        Text(it, style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                CollageTab.Style -> CollageStylesPanel(
                                    gap, backgroundIndex, saving,
                                    onGap = { gap = it; status = null },
                                    onBackground = { backgroundIndex = it; status = null },
                                )
                                CollageTab.Photo -> {
                                    val key = selected.getOrNull(activePhoto)?.key
                                    if (key != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(key !in fitKeys, { fitKeys = ArrayList(fitKeys - key) },
                                                label = { Text(t("Fill", "Isi")) }, enabled = !saving)
                                            FilterChip(key in fitKeys, { fitKeys = ArrayList((fitKeys + key).distinct()) },
                                                label = { Text(t("Fit", "Muat utuh")) }, enabled = !saving)
                                        }
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            item {
                                                FilterChip(key !in slotLooks, { slotLooks = HashMap(slotLooks - key) },
                                                    label = { Text("00", Modifier.semantics { contentDescription = t("Original", "Asli") }) }, enabled = !saving)
                                            }
                                            // Use the active Camera Lab catalog, retaining a selected historical ID.
                                            val lookIds = (FilmFilters.activeAnalogIds + listOfNotNull(slotLooks[key])).distinct()
                                            lookIds.forEach { id ->
                                                item(key = id) {
                                                    FilterChip(slotLooks[key] == id, { slotLooks = HashMap(slotLooks + (key to id)) },
                                                        label = { Text(FilmFilters.displayCode(id)) }, enabled = !saving)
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
                            if (tab == CollageTab.Photo && previousOrder != null) {
                                TextButton(onClick = {
                                    previousOrder?.let {
                                        selectedKeys = ArrayList(it.keys)
                                        activePhoto = it.active
                                        previousOrder = null
                                        status = null
                                    }
                                }, enabled = !saving) { Text(t("Undo reorder", "Urungkan urutan")) }
                            }
                            status?.let {
                                Text(it, color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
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
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        preview(Modifier.weight(1f).fillMaxWidth())
                        val controlsHeight = layoutPolicy.controlsHeight(if (tab == CollageTab.Photo) 285f else 235f)
                        controls(Modifier.fillMaxWidth().height(controlsHeight.dp))
                    }
                }
            }
        }
    }
    if (showingPhotos) CollagePhotoSheet(
        photos = photos,
        existing = selected.map { it.key },
        onDismiss = { showingPhotos = false },
        onApply = { chosen ->
            selectedKeys = ArrayList(chosen)
            fitKeys = ArrayList(fitKeys.filter { it in chosen })
            slotLooks = HashMap(slotLooks.filterKeys { it in chosen })
            previousOrder = null
            showingPhotos = false
            status = null
        },
    )
}

@Composable
private fun CollageModeBar(tab: CollageTab, saving: Boolean, onSelect: (CollageTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 6.dp)) {
        listOf(
            Triple(CollageTab.Layout, R.drawable.ic_raya_grid_four_light, t("Layout", "Tata letak")),
            Triple(CollageTab.Style, R.drawable.ic_raya_sliders_horizontal_regular, t("Style", "Gaya")),
            Triple(CollageTab.Photo, R.drawable.ic_raya_image_regular, t("Photo", "Foto")),
        ).forEach { (value, icon, label) ->
            val active = value == tab
            val ink = if (active) colors.primary else colors.onSurfaceVariant
            Column(
                Modifier.weight(1f).heightIn(min = 52.dp)
                    .selectable(active, enabled = !saving, role = Role.Tab, onClick = { onSelect(value) })
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                RayaIcon(icon, null, Modifier.size(20.dp), ink)
                Text(label, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Box(Modifier.padding(top = 4.dp).height(2.dp).width(16.dp)
                    .background(if (active) colors.primary else Color.Transparent))
            }
        }
    }
}

@Composable
private fun CollageLayoutsPanel(
    ratio: CollageRatio,
    layout: CollageLayout,
    templates: List<CollageLayout>,
    saving: Boolean,
    onRatio: (CollageRatio) -> Unit,
    onLayout: (CollageLayout) -> Unit,
) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CollageRatio.entries.forEach { option ->
            FilterChip(option == ratio, { onRatio(option) }, label = { Text("${option.x}:${option.y}") }, enabled = !saving)
        }
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                CollageSlots(candidate, 4f, Modifier.widthIn(max = 36.dp).fillMaxWidth().aspectRatio(1f)) {
                    candidate.cells.forEach { Box(Modifier.background(outline, RoundedCornerShape(1.dp))) }
                }
            }
        }
    }
}

@Composable
private fun CollageStylesPanel(
    gap: Float,
    backgroundIndex: Int,
    saving: Boolean,
    onGap: (Float) -> Unit,
    onBackground: (Int) -> Unit,
) {
    Text(t("Spacing", "Jarak"), style = MaterialTheme.typography.labelLarge)
    Slider(value = gap, onValueChange = onGap, valueRange = 0f..4f, enabled = !saving,
        modifier = Modifier.semantics { contentDescription = t("Photo spacing", "Jarak foto") })
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        collageBackgrounds.forEachIndexed { index, (en, id, color) ->
            val chosen = index == backgroundIndex
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(color)
                    .border(if (chosen) 3.dp else 1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .selectable(chosen, enabled = !saving, role = Role.RadioButton) { onBackground(index) }
                    .semantics { contentDescription = t(en, id) },
                contentAlignment = Alignment.Center,
            ) {
                if (chosen) RayaIcon(
                    R.drawable.ic_check, null, Modifier.size(20.dp),
                    tint = if (color == Color.White || color == collageBackgrounds.last().third) Color.Black else Color.White,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollagePhotoSheet(
    photos: List<MediaItem>,
    existing: List<String>,
    onDismiss: () -> Unit,
    onApply: (List<String>) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf(ArrayList(existing)) }
    val orderByKey = remember(draft) { draft.withIndex().associate { (order, key) -> key to order } }
    val photosByKey = remember(photos) { photos.associateBy { it.key } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.88f).padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t("Photos", "Foto"), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    Text(t("${draft.size}/$MAX_PHOTOS selected · min. 2", "${draft.size}/$MAX_PHOTOS dipilih · min. 2"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) }
                Button(onClick = { onApply(draft) }, enabled = draft.size >= 2) { Text(t("Done", "Selesai")) }
            }
            if (draft.isNotEmpty()) LazyRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(draft.size, key = { draft[it] }) { position ->
                    val key = draft[position]
                    val item = photosByKey[key]
                    if (item != null) {
                        val shape = MaterialTheme.shapes.small
                        Box(Modifier.size(54.dp).clip(shape).clickable(
                            role = Role.Button,
                            onClickLabel = t("Remove from collage", "Keluarkan dari kolase"),
                        ) { draft = ArrayList(draft - key) }.semantics { contentDescription = item.name }) {
                            MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, animateGif = false)
                            RayaIcon(R.drawable.ic_close, null, Modifier.align(Alignment.TopEnd).padding(2.dp)
                                .background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp).size(14.dp))
                        }
                    }
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(84.dp), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(photos, key = { it.key }) { item ->
                    val order = orderByKey[item.key]
                    val shape = MaterialTheme.shapes.small
                    Box(
                        Modifier.aspectRatio(1f).clip(shape)
                            .selectable(order != null, enabled = order != null || draft.size < MAX_PHOTOS, role = Role.Checkbox) {
                                draft = ArrayList(if (order != null) draft - item.key else draft + item.key)
                            }.semantics { contentDescription = item.name },
                    ) {
                        MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, animateGif = false)
                        if (order != null) {
                            Box(Modifier.fillMaxSize().border(2.dp, MaterialTheme.colorScheme.primary, shape))
                            NumberBadge(order + 1, Modifier.align(Alignment.TopEnd).padding(5.dp))
                        }
                    }
                }
            }
        }
    }
}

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
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth.coerceAtLeast(1)
        val height = constraints.maxHeight.coerceAtLeast(1)
        val areas = collagePixelCells(layout, width, height, gap)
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
    gap: Float, background: Color, active: Int, saving: Boolean, maxWidth: Dp,
    fitKeys: List<String>, slotLooks: Map<String, String>,
    onSelect: (Int) -> Unit, onSwap: (Int, Int) -> Unit,
) {
    var dragFrom by remember(layout.id) { mutableIntStateOf(-1) }
    var dragTarget by remember(layout.id) { mutableIntStateOf(-1) }
    val latestSwap by rememberUpdatedState(onSwap)
    CollageSlots(
        layout = layout,
        gap = gap,
        modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth().aspectRatio(ratio.aspect)
            .background(background)
            .pointerInput(layout.id, photos, ratio, gap, saving) {
                if (saving) return@pointerInput
                // Geometry belongs to this drag, not to the lifetime of the
                // pointer modifier (which survives window and layout resizing).
                var dragSize = size
                var regions = collagePixelCells(layout, dragSize.width.coerceAtLeast(1), dragSize.height.coerceAtLeast(1), gap)
                fun hit(point: Offset): Int = regions.indexOfFirst {
                    point.x >= it.left && point.x < it.right && point.y >= it.top && point.y < it.bottom
                }
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { point ->
                            dragSize = size
                            regions = collagePixelCells(layout, dragSize.width.coerceAtLeast(1), dragSize.height.coerceAtLeast(1), gap)
                            dragFrom = hit(point)
                            dragTarget = dragFrom
                        },
                        onDrag = { change, _ ->
                            if (dragSize != size) {
                                dragFrom = -1
                                dragTarget = -1
                            } else if (dragFrom >= 0) {
                                change.consume()
                                dragTarget = hit(change.position)
                            }
                        },
                        onDragEnd = {
                            if (dragSize == size && dragFrom >= 0 && dragTarget >= 0 && dragFrom != dragTarget)
                                latestSwap(dragFrom, dragTarget)
                            dragFrom = -1
                            dragTarget = -1
                        },
                        onDragCancel = { dragFrom = -1; dragTarget = -1 },
                    )
                } finally {
                    dragFrom = -1
                    dragTarget = -1
                }
            },
    ) {
        photos.forEachIndexed { index, item ->
            val isActive = index == active || index == dragTarget
            Box(
                Modifier
                    .selectable(isActive, enabled = !saving, role = Role.Button) { onSelect(index) }
                    .semantics {
                        contentDescription = t("Photo", "Foto") + " ${index + 1}: ${item.name}"
                        customActions = if (saving) emptyList() else buildList {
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
            }
        }
    }
}

private const val COLLAGE_PREVIEW_EDGE = 512
private val collagePreviewWorkers = Dispatchers.IO.limitedParallelism(2)

internal data class RenderedCollageCell(val bitmap: Bitmap, val destination: CollagePixelCell)
private data class CollagePreviewResult(val cell: RenderedCollageCell? = null, val failed: Boolean = false)

@Composable
private fun CollageCellPreview(item: MediaItem, fit: Boolean, lookId: String?) {
    val context = LocalContext.current.applicationContext
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    val frameSize = remember(bounds) {
        if (bounds.width > 0 && bounds.height > 0) {
            editorPhotoSize(bounds.width, bounds.height, COLLAGE_PREVIEW_EDGE)
        } else null
    }
    // Don't flash the previous photo/look while the replacement is loading.
    val preview = key(item.key, item.generationModified, item.dateModifiedSec, frameSize, fit, lookId) {
        produceState(CollagePreviewResult()) {
            val size = frameSize ?: return@produceState
            value = try {
                CollagePreviewResult(withContext(collagePreviewWorkers) {
                    renderCollageCell(context, item.uri, size.width, size.height, fit, lookId)
                })
            } catch (error: CancellationException) {
                throw error
            } catch (_: OutOfMemoryError) {
                CollagePreviewResult(failed = true)
            } catch (_: Exception) {
                CollagePreviewResult(failed = true)
            }
        }.value
    }
    Box(
        Modifier.fillMaxSize().onSizeChanged { bounds = it }.clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val rendered = preview.cell
        when {
            rendered != null -> Image(
                bitmap = rendered.bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                // The renderer already cropped or fit the exact source frame.
                contentScale = ContentScale.Fit,
            )
            preview.failed -> Text(t("Preview unavailable", "Pratinjau tidak tersedia"),
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.background(MaterialTheme.colorScheme.surface).padding(3.dp))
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

/** Preview and JPEG share exact center-crop/fit geometry and the nonlinear look renderer. */
private suspend fun renderAndSaveCollage(
    context: Context,
    photos: List<MediaItem>,
    layout: CollageLayout,
    ratio: CollageRatio,
    gap: Float,
    background: Color,
    fitKeys: Set<String>,
    slotLooks: Map<String, String>,
): Uri {
    check(layout.cells.size == photos.size)
    val (width, height) = ratio.outputSize()
    val regions = collagePixelCells(layout, width, height, gap)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        canvas.drawColor(background.toArgb())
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
        return saveToMediaStore(context, bitmap)
    } finally {
        bitmap.recycle()
    }
}

internal suspend fun saveToMediaStore(
    context: Context, bitmap: Bitmap, namePrefix: String = "Raya-Kolase",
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
