package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import com.limaraya.raya.R
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.theme.Bloom

private enum class PickerTab { All, Photos, Videos, Screenshots, Albums }

private data class PickerSearchResult(
    val source: List<MediaItem>,
    val query: String,
    val matching: List<MediaItem>,
    val identities: List<String>,
) {
    val gestureEpoch = Any()
}

private class PickerLibraryIndex(
    val source: List<MediaItem>,
    val mediaType: PickerMediaType,
    val byIdentity: Map<String, MediaItem>,
) {
    // Built only on the worker when the album view is first opened.
    val albums by lazy {
        byIdentity.values.groupBy { it.photoPickerAlbumIdentity() }.entries.sortedWith(
            Comparator { a, b -> String.CASE_INSENSITIVE_ORDER.compare(a.value.first().bucketName, b.value.first().bucketName) }
        )
    }
}

private data class PickerTabProjection(
    val index: PickerLibraryIndex,
    val tab: PickerTab,
    val albumId: String?,
    val albums: List<Map.Entry<String, List<MediaItem>>>,
    val activeAlbum: Map.Entry<String, List<MediaItem>>?,
    val rows: List<MediaItem>,
    val identities: List<String>,
) {
    val gestureEpoch = Any()
}

private const val pickerSheetMaxWidth = 880

/** Own one Android window for the complete picker session, including indexing.
 * Replacing the loading dialog during an async result destroys its renderer
 * and may interrupt focus, motion and selection on slower graphics drivers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RayaPickerSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = pickerSheetMaxWidth.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
        content = content,
    )
}

@Composable
private fun PickerLoading(title: String, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().fillMaxHeight(.92f).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        BloomLoadingMark(com.limaraya.raya.ui.theme.LocalMotionMode.current)
        RayaSecondaryButton(t("Cancel", "Batal"), onClick = onDismiss)
    }
}

/**
 * Local, ordered media picker. The caller supplies the live visible
 * library; draft identities are reconciled on every scope change.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RayaPhotoPicker(
    photos: List<MediaItem>,
    existing: List<String>,
    title: String,
    minimum: Int,
    maximum: Int,
    onDismiss: () -> Unit,
    onApply: (List<MediaItem>) -> Unit,
    preferScreenshots: Boolean = false,
    mediaType: PickerMediaType = PickerMediaType.Photos,
    onBrowseSystem: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    var draft by rememberSaveable { mutableStateOf(ArrayList(existing)) }
    val defaultTab = when (mediaType) {
        PickerMediaType.Photos -> if (preferScreenshots) PickerTab.Screenshots else PickerTab.Photos
        PickerMediaType.Videos -> PickerTab.Videos
        PickerMediaType.All -> PickerTab.All
    }
    var tab by rememberSaveable(mediaType) { mutableStateOf(defaultTab) }
    var query by rememberSaveable { mutableStateOf("") }
    var albumId by rememberSaveable { mutableStateOf<String?>(null) }
    if (LocalMediaScopeReview.current) return
    // Index and filter large libraries off Main. Never expose a result from
    // the previous permission/library revision or clear draft while loading.
    val indexed by produceState<PickerLibraryIndex?>(null, photos, mediaType) {
        value = withContext(Dispatchers.Default) {
            val cancellation = currentCoroutineContext()
            val map = LinkedHashMap<String, MediaItem>()
            photos.forEachIndexed { index, item ->
                if ((index and 255) == 0) cancellation.ensureActive()
                if (mediaType.accepts(item)) map[item.photoPickerIdentity()] = item
            }
            cancellation.ensureActive()
            PickerLibraryIndex(photos, mediaType, map)
        }
    }
    val index = indexed?.takeIf { (it.source === photos || it.source == photos) && it.mediaType == mediaType }
    // A grid picker uses the available window, not the raw screen width.
    val pickerConfig = androidx.compose.ui.platform.LocalConfiguration.current
    val shortWide = pickerConfig.screenHeightDp < 480 && pickerConfig.screenWidthDp >= 600
    RayaPickerSheet(onDismiss) {
        if (index == null) {
            PickerLoading(title, onDismiss)
            return@RayaPickerSheet
        }
        val byIdentity = index.byIdentity
        val selection = remember(draft, byIdentity, maximum) { pickerSelection(draft, byIdentity.keys, maximum) }
        LaunchedEffect(selection) { if (draft != selection) draft = ArrayList(selection) }
        val order = remember(selection) { selection.withIndex().associate { it.value to it.index + 1 } }
        val requestedTab = tab
        val requestedAlbum = albumId
        val projected by produceState<PickerTabProjection?>(null, index, requestedTab, requestedAlbum) {
            value = withContext(Dispatchers.Default) {
                val albums = if (requestedTab == PickerTab.Albums) index.albums else emptyList()
                val active = if (requestedTab == PickerTab.Albums) albums.firstOrNull { it.key == requestedAlbum } else null
                val rows = when (requestedTab) {
                    PickerTab.All -> byIdentity.values.toList()
                    PickerTab.Photos -> byIdentity.values.filterNot { it.isVideo }
                    PickerTab.Videos -> byIdentity.values.filter { it.isVideo }
                    PickerTab.Screenshots -> byIdentity.values.filter { !it.isVideo && it.isScreenshot }
                    PickerTab.Albums -> active?.value.orEmpty()
                }
                currentCoroutineContext().ensureActive()
                PickerTabProjection(index, requestedTab, requestedAlbum, albums, active, rows, rows.map { it.photoPickerIdentity() })
            }
        }
        val projection = projected?.takeIf { it.index === index && it.tab == tab && it.albumId == albumId }
        val albums = projection?.albums.orEmpty()
        val activeAlbum = projection?.activeAlbum
        LaunchedEffect(albumId, projection) { if (projection != null && albumId != null && activeAlbum == null) albumId = null }
        val tabItems = projection?.rows.orEmpty()
        val requestedQuery = query
        val filtered by produceState<PickerSearchResult?>(null, projection, requestedQuery) {
            value = null
            if (projection != null && requestedQuery.isNotBlank()) {
                delay(120)
                val term = requestedQuery
                val result = withContext(Dispatchers.Default) {
                    val cancellation = currentCoroutineContext()
                    val matches = ArrayList<MediaItem>()
                    tabItems.forEachIndexed { index, item ->
                        if ((index and 255) == 0) cancellation.ensureActive()
                        if (pickerMatches(item.name, item.bucketName, item.relativePath, term)) matches.add(item)
                    }
                    PickerSearchResult(tabItems, term, matches, matches.map { it.photoPickerIdentity() })
                }
                value = result
            }
        }
        val matching = filtered?.takeIf { it.source === tabItems && it.query == query }
        val displayed = if (query.isBlank()) tabItems else matching?.matching.orEmpty()
        val displayedIds = if (query.isBlank()) projection?.identities.orEmpty() else matching?.identities.orEmpty()
        val filtering = projection == null || (query.isNotBlank() && matching == null)
        val shownAlbums = remember(albums, query) {
            if (query.isBlank()) albums else albums.filter {
                val cover = it.value.first()
                pickerMatches("", cover.bucketName, cover.relativePath, query)
            }
        }
        val noun = when (mediaType) {
            PickerMediaType.Photos -> t("photos", "foto")
            PickerMediaType.Videos -> t("videos", "video")
            PickerMediaType.All -> t("items", "item")
        }
        fun toggle(identity: String) {
            draft = if (maximum == 1 && identity !in selection && identity in byIdentity)
                arrayListOf(identity)
            else ArrayList(togglePickerSelection(selection, identity, byIdentity.keys, maximum))
        }
        Column(Modifier.fillMaxWidth().fillMaxHeight(.92f).padding(horizontal = Bloom.gutter)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (activeAlbum != null) IconButton(onClick = { albumId = null }) {
                    RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back to albums", "Kembali ke album"))
                }
                Column(Modifier.weight(1f)) {
                    Text(activeAlbum?.value?.firstOrNull()?.bucketName?.ifBlank { t("Album", "Album") } ?: title,
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(if (minimum > 1) t("${selection.size}/$maximum selected · min. $minimum", "${selection.size}/$maximum dipilih · min. $minimum") else t("${selection.size}/$maximum selected", "${selection.size}/$maximum dipilih"),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { RayaIcon(R.drawable.ic_raya_x_regular, t("Cancel", "Batal")) }
            }
            val tabChips: @Composable (Modifier) -> Unit = { chipsModifier ->
            LazyRow(chipsModifier, horizontalArrangement = Arrangement.spacedBy(Bloom.step)) {
                items(PickerTab.entries.filter {
                    when (it) {
                        PickerTab.All -> mediaType == PickerMediaType.All
                        PickerTab.Photos -> mediaType != PickerMediaType.Videos
                        PickerTab.Videos -> mediaType != PickerMediaType.Photos
                        PickerTab.Screenshots -> preferScreenshots && mediaType != PickerMediaType.Videos
                        PickerTab.Albums -> true
                    }
                }, key = { it.name }) { option ->
                    RayaChoiceChip(
                        label = when (option) {
                            PickerTab.All -> t("All media", "Semua media")
                            PickerTab.Photos -> t("Photos", "Foto")
                            PickerTab.Videos -> t("Videos", "Video")
                            PickerTab.Screenshots -> t("Screenshots", "Screenshot")
                            PickerTab.Albums -> t("Albums", "Album")
                        },
                        selected = tab == option,
                        onClick = { tab = option; albumId = null },
                    )
                }
            }
            }
            val searchPill: @Composable (Modifier) -> Unit = { searchModifier ->
                RayaSearchPill(
                    value = query,
                    onValueChange = { query = it.take(100) },
                    placeholder = if (tab == PickerTab.Albums && activeAlbum == null) {
                        t("Search albums", "Cari album")
                    } else {
                        t("Search media", "Cari media")
                    },
                    modifier = searchModifier,
                )
            }
            if (shortWide) {
                // 844×390dp: stacked chips + search leave ~140dp of grid.
                // One row returns a full row of photos to the sheet.
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                ) {
                    tabChips(Modifier.weight(1f))
                    searchPill(Modifier.width(280.dp))
                }
            } else {
                tabChips(Modifier)
                searchPill(Modifier)
            }
            if (maximum > 1 && selection.isNotEmpty()) LazyRow(
                modifier = Modifier.fillMaxWidth().height(60.dp).padding(vertical = Bloom.fine),
                horizontalArrangement = Arrangement.spacedBy(Bloom.step),
            ) {
                items(selection, key = { it }) { identity ->
                    byIdentity[identity]?.let { item ->
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)).clickable(
                            role = Role.Button, onClickLabel = t("Remove", "Keluarkan"),
                        ) { toggle(identity) }.semantics { contentDescription = item.name }) {
                            MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, animateGif = false)
                            RayaIcon(R.drawable.ic_raya_x_regular, null, Modifier.align(Alignment.TopEnd).padding(3.dp)
                                .background(colors.surface, CircleShape).padding(2.dp).size(14.dp))
                        }
                    }
                }
            }
            val browsingAlbums = tab == PickerTab.Albums && activeAlbum == null
            if (!browsingAlbums && !filtering && displayed.isNotEmpty() && maximum > 1) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Bloom.target),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        I18n.count(displayed.size, "result", "results", "hasil"),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    TextButton(
                        enabled = selection.size < maximum && displayedIds.any { it !in order },
                        onClick = {
                            draft = ArrayList(pickerAddSelection(selection, displayedIds, byIdentity.keys, maximum))
                        },
                    ) { Text(t("Select matching", "Pilih hasil")) }
                }
            }
            if (projection == null || (!browsingAlbums && filtering)) {
                GalleryLoading(Modifier.weight(1f).fillMaxWidth(), t("Loading media", "Memuat media"))
            } else if ((browsingAlbums && shownAlbums.isEmpty()) || (!browsingAlbums && displayed.isEmpty())) {
                EmptyState(
                    title = if (tab == PickerTab.Screenshots) {
                        t("No screenshots", "Tidak ada screenshot")
                    } else {
                        t("No matching media", "Tidak ada media yang cocok")
                    },
                    message = "",
                    icon = R.drawable.ic_raya_images_light,
                    compact = true,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    action = if (tab == PickerTab.Screenshots) {
                        {
                            RayaSecondaryButton(
                                t("Browse all photos", "Jelajahi semua foto"),
                                onClick = { tab = PickerTab.Photos; query = "" },
                            )
                        }
                    } else null,
                )
            } else key(tab, albumId) {
                val gridState = rememberLazyGridState()
                val hold = remember { GridHold() }
                var strokeStart by remember { mutableStateOf(emptyList<String>()) }
                val hitIndex: (androidx.compose.ui.geometry.Offset) -> Int? = { point ->
                    val layout = gridState.layoutInfo
                    layout.visibleItemsInfo.firstOrNull { info ->
                        info.index in displayedIds.indices && info.key == displayedIds[info.index] && gridCellContainsTouch(
                            point.x, point.y, 0, layout.viewportStartOffset,
                            info.offset.x, info.offset.y, info.size.width, info.size.height,
                        )
                    }?.index
                }
                val gestureEpoch = matching?.gestureEpoch ?: projection?.gestureEpoch
                val emptyEpoch = remember { Any() }
                val gridEpoch = gestureEpoch ?: emptyEpoch
                val currentGridEpoch by rememberUpdatedState(gridEpoch)
                val edgeDrag = remember { GridEdgeDragSample() }
                var edgeDragDirection by remember { mutableIntStateOf(0) }
                val latestHitIndex by rememberUpdatedState(hitIndex)
                val latestDisplayedIds by rememberUpdatedState(displayedIds)
                val latestAvailable by rememberUpdatedState(byIdentity.keys)
                LaunchedEffect(gridState, edgeDragDirection) {
                    if (edgeDragDirection == 0) return@LaunchedEffect
                    var previous = withFrameNanos { it }
                    while (true) {
                        val frame = withFrameNanos { it }
                        val drag = edgeDrag.latest ?: break
                        if (hold.contact !== drag.contact || hold.anchor != drag.anchor) break
                        if (drag.epoch !== currentGridEpoch) {
                            // Wait for the detector's next sample under the
                            // new epoch; do not kill the sweep mid-contact.
                            delay(16)
                            previous = withFrameNanos { it }
                            continue
                        }
                        val elapsed = ((frame - previous) / 1_000_000_000f).coerceIn(0f, .05f)
                        previous = frame
                        if (gridState.scrollBy(drag.velocityPxPerSecond * elapsed) == 0f) {
                            delay(80)
                            previous = withFrameNanos { it }
                            continue
                        }
                        val live = edgeDrag.latest ?: break
                        if (hold.contact !== drag.contact || live.contact !== drag.contact || hold.anchor != drag.anchor || live.anchor != drag.anchor || live.epoch !== currentGridEpoch) continue
                        val target = latestHitIndex(live.position) ?: continue
                        if (hold.lastTarget != target) {
                            hold.lastTarget = target
                            draft = ArrayList(pickerRangeSelection(strokeStart, latestDisplayedIds, live.anchor, target, latestAvailable, maximum))
                        }
                    }
                }
                val pickerColumns = RayaControlGeometry.pickerColumns(
                    minOf(pickerConfig.screenWidthDp, pickerSheetMaxWidth).toFloat() - 32f
                )
                val marking = if (!browsingAlbums && maximum > 1) rememberGridGestureModifier(
                    columns = pickerColumns, minColumns = pickerColumns, maxColumns = pickerColumns, selectionMode = selection.isNotEmpty(),
                    onColumnsChange = {}, onPinchStep = {},
                    onDragSelect = { anchor, target, start, _ ->
                        if (start) strokeStart = selection
                        draft = ArrayList(pickerRangeSelection(strokeStart, displayedIds, anchor, target, byIdentity.keys, maximum))
                    },
                    flatIndexAt = hitIndex, hold = hold, gestureEpoch = gridEpoch, onDragEdge = {
                        edgeDrag.latest = it
                        edgeDragDirection = when {
                            it == null -> 0
                            it.velocityPxPerSecond > 0f -> 1
                            else -> -1
                        }
                    },
                ) else Modifier
                LazyVerticalGrid(
                    columns = GridCells.Fixed(pickerColumns),
                    modifier = Modifier.weight(1f).then(marking),
                    state = gridState,
                    contentPadding = PaddingValues(vertical = Bloom.step),
                    horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                    verticalArrangement = Arrangement.spacedBy(Bloom.step),
                ) {
                    if (browsingAlbums) items(shownAlbums, key = { it.key }) { album ->
                        val cover = album.value.first()
                        Column(Modifier.clickable(role = Role.Button) { albumId = album.key }) {
                            MediaThumb(
                                cover,
                                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)),
                                contentDescription = null,
                                animateGif = false,
                                cornerRadius = 6,
                            )
                            RayaCardCaption(
                                cover.bucketName.ifBlank { t("Album", "Album") },
                                "${album.value.size} $noun",
                            )
                        }
                    } else items(displayed, key = { it.photoPickerIdentity() }) { item ->
                        val identity = item.photoPickerIdentity()
                        val position = order[identity]
                        val shape = RoundedCornerShape(6.dp)
                        Box(Modifier.aspectRatio(1f).clip(shape)
                            .selectable(position != null, enabled = maximum == 1 || position != null || selection.size < maximum, role = Role.Checkbox) { toggle(identity) }
                            .semantics { contentDescription = item.name }) {
                            MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, animateGif = false)
                            if (item.isVideo) {
                                RayaIcon(R.drawable.ic_play_arrow, t("Video", "Video"), Modifier.align(Alignment.BottomStart)
                                    .padding(4.dp).background(colors.surface.copy(alpha = .8f), CircleShape).padding(4.dp).size(16.dp))
                            }
                            if (position != null) {
                                Box(Modifier.fillMaxSize().border(2.dp, colors.primary, shape))
                                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp)
                                    .background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                                    Text(position.toString(), color = colors.onPrimary, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
            onBrowseSystem?.let { browse ->
                TextButton(onClick = browse, modifier = Modifier.align(Alignment.Start)) {
                    Text(t("Browse other sources", "Jelajahi sumber lain"))
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = Bloom.step),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Bloom.step),
            ) {
                RayaSecondaryButton(
                    label = t("Clear", "Hapus pilihan"),
                    onClick = { draft = arrayListOf() },
                    enabled = selection.isNotEmpty(),
                )
                RayaPrimaryButton(
                    label = if (selection.size == 1) when (mediaType) {
                        PickerMediaType.Photos -> t("Use 1 photo", "Gunakan 1 foto")
                        PickerMediaType.Videos -> t("Use 1 video", "Gunakan 1 video")
                        PickerMediaType.All -> t("Use 1 item", "Gunakan 1 item")
                    } else t("Use ${selection.size} $noun", "Gunakan ${selection.size} $noun"),
                    onClick = {
                        val chosen = pickerSelection(draft, byIdentity.keys, maximum).mapNotNull(byIdentity::get)
                        if (chosen.size in minimum..maximum) onApply(chosen)
                    },
                    enabled = selection.size in minimum..maximum,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}


/** Shared local picker host for URI-copy tools. External selections remain
 * available through each tool's Android Photo Picker contract. */
@Composable
internal fun RayaToolMediaPicker(
    showing: Boolean,
    items: List<MediaItem>,
    currentRevisions: List<String>,
    mediaType: PickerMediaType,
    maximum: Int,
    onDismiss: () -> Unit,
    onSelect: (List<MediaItem>) -> Unit,
    onBrowseSystem: () -> Unit,
) {
    if (!showing) return
    val existing = remember(currentRevisions) {
        currentRevisions.mapNotNull(::pickerLocalReferenceIdentity)
    }
    RayaPhotoPicker(
        photos = items, existing = existing, title = when (mediaType) {
            PickerMediaType.Photos -> t("Choose photos", "Pilih foto")
            PickerMediaType.Videos -> t("Choose videos", "Pilih video")
            PickerMediaType.All -> t("Choose media", "Pilih media")
        },
        minimum = 1, maximum = maximum, mediaType = mediaType,
        onDismiss = onDismiss,
        onApply = { selected ->
            onDismiss()
            onSelect(selected)
        },
        onBrowseSystem = {
            onDismiss()
            onBrowseSystem()
        },
    )
}
