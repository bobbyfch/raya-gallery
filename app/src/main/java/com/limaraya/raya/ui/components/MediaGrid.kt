package com.limaraya.raya.ui.components

import com.limaraya.raya.data.t
import com.limaraya.raya.data.galleryDateGrouping
import com.limaraya.raya.data.GridLayoutMode
import com.limaraya.raya.data.EditorialBlock
import com.limaraya.raya.data.MosaicTile
import com.limaraya.raya.data.mosaicShape
import com.limaraya.raya.data.mosaicGeometry
import com.limaraya.raya.data.planEditorialMosaic
import com.limaraya.raya.data.planOriginalAspectRows
import com.limaraya.raya.data.galleryTileWidthDp
import com.limaraya.raya.data.compactGridBadges
import com.limaraya.raya.data.headerLabel
import com.limaraya.raya.data.monthLabel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.runtime.compositionLocalOf
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.font.FontWeight
import com.limaraya.raya.ui.theme.Bloom
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import com.limaraya.raya.R
import com.limaraya.raya.data.BadgeFlags
import com.limaraya.raya.data.BadgeRevisionKey
import com.limaraya.raya.data.BadgeDiskRequest
import com.limaraya.raya.data.BadgeObservationDisk
import com.limaraya.raya.data.cacheBadgeObservation
import com.limaraya.raya.data.AiCollectionsCache
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.scanBadgeFlags
import com.limaraya.raya.data.badgeRevisionKey
import com.limaraya.raya.data.cachedBadgeFlags
import com.limaraya.raya.data.knownBadgeFlags
import com.limaraya.raya.data.thumbnailAiDetection
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.GalleryPreviewPolicy
import com.limaraya.raya.data.GroupedGridIndex
import com.limaraya.raya.data.GalleryPerformanceMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.TimelineGrouping
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.adaptiveGridColumns
import kotlinx.coroutines.ensureActive
import com.limaraya.raya.data.stablePinchTargetColumns
import com.limaraya.raya.data.samePinchPair
import com.limaraya.raya.data.scrubFractionAfterDrag
import com.limaraya.raya.data.scrubTargetIndex
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.joinAll
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalSharedTransitionApi::class)
internal val LocalGalleryMorphScope = compositionLocalOf<SharedTransitionScope?> { null }
internal val LocalGalleryMorphKey = compositionLocalOf<String?> { null }
/** False during permission/source review or for a different return destination. */
internal val LocalGalleryReturnReady = compositionLocalOf { true }
internal val LocalGalleryReturnIndex = compositionLocalOf<Int?> { null }
internal val LocalGalleryPreviewReturnKey = compositionLocalOf<String?> { null }

/** Header sudah lewat sepenuhnya; cukup besar untuk fraksi kolaps 1. */
private const val HEADER_PAST_SCROLL_PX = 100_000f

private interface IndexedGridRows {
    fun rowForFlat(index: Int): Int
}

private sealed interface GridEntry {
    data class Header(val label: String, val beforeKey: String) : GridEntry
    data class Cell(val item: MediaItem, val flatIndex: Int) : GridEntry
    class Mosaic(val block: EditorialBlock, val source: List<MediaItem>) : GridEntry {
        fun cell(tile: MosaicTile) = Cell(source[block.start + tile.offset], block.start + tile.offset)
    }
}

private fun GridEntry.firstCell(): GridEntry.Cell? = when (this) {
    is GridEntry.Cell -> this
    is GridEntry.Mosaic -> cell(block.tiles.first())
    is GridEntry.Header -> null
}

private fun GridEntry.entryKey(): String = when (this) {
    is GridEntry.Header -> "header-${beforeKey}"
    is GridEntry.Cell -> item.key
    is GridEntry.Mosaic -> "mosaic-${source[block.start].key}"
}

private data class ReflowAnchor(
    val libraryEpoch: Any, val layout: Triple<GridLayoutMode, Int, TimelineGrouping>, val key: String, val flatIndex: Int,
)
private class ReflowAnchorHolder { var last: ReflowAnchor? = null }

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MediaGrid(
    items: List<MediaItem>,
    columns: Int,
    grouped: Boolean,
    grouping: TimelineGrouping? = null,
    onColumnsChange: (Int) -> Unit,
    favorites: Set<String>,
    selected: Set<String>,
    selectionMode: Boolean,
    onOpen: (MediaItem) -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onStartSelection: (MediaItem) -> Unit,
    onDragSelect: (anchorFlatIndex: Int, currentFlatIndex: Int, isStart: Boolean, forceAdd: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") sharedTransitionScope: SharedTransitionScope? = null,
    @Suppress("UNUSED_PARAMETER") animatedVisibilityScope: AnimatedVisibilityScope? = null,
    contentPadding: PaddingValues = PaddingValues(2.dp),
    settings: RayaSettings = RayaSettings(),
    /** Item tujuan kembali dari viewer; grid scroll ke sana sebelum morph. */
    returnKey: String? = null,
    onReturnConsumed: () -> Unit = {},
    stackCounts: Map<String, Int> = emptyMap(),
    onScrollingChanged: ((Boolean) -> Unit)? = null,
    interactionEnabled: Boolean = true,
    // Distinguishes different scopes even if they contain the same ordered media.
    interactionScope: Any? = null,
    collectionAdded: Set<String> = emptySet(),
    collectionLinked: Set<String> = emptySet(),
    showBackToTop: Boolean = false,
    sharedOpenEnabled: Boolean = true,
    onTopReached: () -> Unit = {},
    onLeadingDepthChanged: ((Float) -> Unit)? = null,
    /** Header full-span (hero detail) yang ikut scroll bersama grid. */
    headerContent: (@Composable () -> Unit)? = null,
    /**
     * Jarak header sudah tergeser ke atas (px) untuk parallax/kolaps hero.
     * Ditulis sebagai satu float per perubahan layout; pembaca wajib
     * membacanya di graphicsLayer agar tidak ada rekomposisi per frame.
     * Header sudah lewat sepenuhnya dilaporkan sebagai nilai besar.
     */
    onHeaderScrollPx: ((Float) -> Unit)? = null,
    emptyContent: @Composable () -> Unit,
) {
    val returnReady = LocalGalleryReturnReady.current
    val returnIndexHint = LocalGalleryReturnIndex.current
    val previewReturnKey = LocalGalleryPreviewReturnKey.current.takeIf { sharedOpenEnabled }
    val openIntent = LocalGalleryOpenIntent.current
    val restoreKey = returnKey ?: previewReturnKey
    if (items.isEmpty()) {
        LaunchedEffect(returnKey, interactionEnabled, returnReady) {
            if (returnKey != null && interactionEnabled && returnReady) onReturnConsumed()
        }
        // Hero kosong tidak scroll: reset kolaps agar bar judul tidak basi.
        LaunchedEffect(onHeaderScrollPx) { onHeaderScrollPx?.invoke(0f) }
        if (headerContent != null) {
            Column(Modifier.fillMaxSize()) {
                headerContent()
                Box(Modifier.weight(1f)) { emptyContent() }
            }
        } else emptyContent()
        return
    }
    val group = grouping ?: galleryDateGrouping(grouped, null, settings.dateHeader,
        columns, settings.groupByMonthPinchOut)
    val locale = I18n.locale
    val zone = java.time.ZoneId.systemDefault()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    var measuredWidthPx by remember { mutableIntStateOf(0) }
    val containerWidthDp = if (measuredWidthPx > 0) measuredWidthPx / density.density
        else configuration.screenWidthDp.toFloat()
    val displayColumns = adaptiveGridColumns(columns, containerWidthDp.toInt())
    val horizontalPadDp = contentPadding.calculateStartPadding(layoutDirection).value +
        contentPadding.calculateEndPadding(layoutDirection).value
    val tileWidthDp = galleryTileWidthDp(containerWidthDp, horizontalPadDp, settings.thumbSpacingDp, displayColumns)
    val compactThumbnailBadges = compactGridBadges(tileWidthDp, density.fontScale)
    val cellSizePx = remember(
        displayColumns, settings.thumbSpacingDp, containerWidthDp,
        density.density, horizontalPadDp,
    ) {
        (ceil(tileWidthDp * density.density / 64f) * 64).toInt().coerceIn(128, 1024)
    }
    val editorial = settings.gridLayout != GridLayoutMode.Grid
    val layoutKey = Triple(settings.gridLayout, if (editorial) displayColumns else 0, group)
    val libraryEpoch = remember(items, interactionScope) { Any() }
    val sourceEpoch = remember(libraryEpoch, group, locale, zone) { Any() }
    val mediaEpoch = remember(sourceEpoch, layoutKey) { Any() }
    val flatPresentation = remember(items, mediaEpoch, group) {
        if (group == TimelineGrouping.None && !editorial) SourcePresentationSnapshot<List<MediaItem>, List<GridEntry>>(items, mediaEpoch,
            object : AbstractList<GridEntry>(), IndexedGridRows {
                override fun rowForFlat(index: Int): Int = index
                override val size: Int get() = items.size
                override fun get(index: Int): GridEntry = GridEntry.Cell(items[index], index)
            }) else null
    }
    val groupedPresentation by produceState<SourcePresentationSnapshot<List<MediaItem>, List<GridEntry>>?>(null, mediaEpoch) {
        if (group == TimelineGrouping.None && !editorial) {
            value = null
            return@produceState
        }
        val rows: List<GridEntry> = withContext(Dispatchers.Default) {
            val starts = ArrayList<Int>()
            var lastBucket: Long? = null
            items.forEachIndexed { index, item ->
                if (index % 256 == 0) coroutineContext.ensureActive()
                val bucket = if (group == TimelineGrouping.None) 0L else group.bucket(item.sortTimeMs, zone)
                if (bucket != lastBucket) {
                    lastBucket = bucket
                    starts += index
                }
            }
            if (editorial) {
                val plans = ArrayList<GridEntry>()
                val flatRows = IntArray(items.size)
                val workerContext = coroutineContext
                for ((index, start) in starts.withIndex()) {
                    workerContext.ensureActive()
                    val end = starts.getOrNull(index + 1) ?: items.size
                    if (group != TimelineGrouping.None)
                        plans += GridEntry.Header(group.headerLabel(items[start].sortTimeMs, zone), items[start].key)
                    val blocks = if (settings.gridLayout == GridLayoutMode.OriginalAspect)
                        planOriginalAspectRows(start, end, displayColumns, { flat ->
                            val item = items[flat]
                            if (item.width > 0 && item.height > 0) item.width.toFloat() / item.height else 1f
                        }, { workerContext.ensureActive() })
                    else planEditorialMosaic(start, end, displayColumns, { flat ->
                        val item = items[flat]
                        mosaicShape(item.width, item.height, item.isScreenshot, item.needsExternalDecoder)
                    }, { workerContext.ensureActive() }, aspectAt = { flat ->
                        val item = items[flat]
                        if (item.width > 0 && item.height > 0) {
                            item.width.toFloat() / item.height
                        } else 1f
                    })
                    for (block in blocks) {
                        val row = plans.size
                        plans += GridEntry.Mosaic(block, items)
                        for (flat in block.start until block.start + block.count) flatRows[flat] = row
                    }
                }
                object : AbstractList<GridEntry>(), IndexedGridRows {
                    override fun rowForFlat(index: Int): Int = flatRows[index]
                    override val size: Int get() = plans.size
                    override fun get(index: Int): GridEntry = plans[index]
                }
            } else {
                val index = GroupedGridIndex(items.size, starts.toIntArray())
                val headings = starts.associateWith { start ->
                    coroutineContext.ensureActive()
                    group.headerLabel(items[start].sortTimeMs, zone)
                }
                object : AbstractList<GridEntry>(), IndexedGridRows {
                    override fun rowForFlat(flat: Int): Int = index.rowOfFlatIndex(flat)
                    override val size: Int get() = index.size
                    override fun get(row: Int): GridEntry {
                        val flat = index.flatIndexAt(row)
                        if (flat >= 0) return GridEntry.Cell(items[flat], flat)
                        val item = items[-flat - 1]
                        return GridEntry.Header(headings.getValue(-flat - 1), item.key)
                    }
                }
            }
        }
        value = SourcePresentationSnapshot(items, mediaEpoch, rows)
    }
    val prepared = flatPresentation ?: groupedPresentation
    // A regroup may reuse the old presentation; an input-list change must
    // never render removed, trashed, or newly inaccessible thumbnails.
    val entries = prepared?.visibleFor(items).orEmpty()
    val presentedGeneration = prepared?.generation
    val readyGeneration = mediaEpoch.takeIf {
        interactionEnabled && prepared?.currentFor(items, mediaEpoch) != null
    }
    val currentReadyGeneration by rememberUpdatedState(readyGeneration)
    val headerOffset = if (headerContent != null) 1 else 0
    val scrubRequests = remember(readyGeneration) { Channel<Int>(Channel.CONFLATED) }
    val gridState = rememberLazyGridState()
    val anchorHolder = remember { ReflowAnchorHolder() }
    // Mode/density changes repack only the presentation. Keep the same
    // first visible media anchored; the underlying chronological list is untouched.
    LaunchedEffect(gridState, readyGeneration, layoutKey) {
        if (readyGeneration == null) return@LaunchedEffect
        val previous = anchorHolder.last
        if (returnKey == null && previous != null && previous.libraryEpoch === libraryEpoch &&
            previous.layout != layoutKey && items.getOrNull(previous.flatIndex)?.key == previous.key) {
            (entries as? IndexedGridRows)?.rowForFlat(previous.flatIndex)?.let { row ->
                gridState.requestScrollToItem(row + headerOffset)
            }
        }
        snapshotFlow { gridState.firstVisibleItemIndex }.distinctUntilChanged().collectLatest { row ->
            if (!readyGeneration.matchesPresentation(currentReadyGeneration)) return@collectLatest
            val cell = entries.getOrNull(row - headerOffset)?.firstCell()
                ?: entries.getOrNull(row + 1 - headerOffset)?.firstCell()
            cell?.let { anchorHolder.last = ReflowAnchor(libraryEpoch, layoutKey, it.item.key, it.flatIndex) }
        }
    }
    val currentOnLeadingDepthChanged by rememberUpdatedState(onLeadingDepthChanged)
    if (onLeadingDepthChanged != null) LaunchedEffect(gridState) {
        snapshotFlow { leadingGridDepthPx(gridState.layoutInfo) }
            .collectLatest { currentOnLeadingDepthChanged?.invoke(it) }
    }
    val currentOnHeaderScrollPx by rememberUpdatedState(onHeaderScrollPx)
    if (onHeaderScrollPx != null && headerContent != null) {
        val headerTopPadPx = with(density) {
            contentPadding.calculateTopPadding().toPx()
        }
        LaunchedEffect(gridState, headerTopPadPx) {
            snapshotFlow {
                val info = gridState.layoutInfo
                val header = info.visibleItemsInfo.firstOrNull { it.index == 0 }
                when {
                    header != null -> (headerTopPadPx - header.offset.y).coerceAtLeast(0f)
                    info.visibleItemsInfo.isNotEmpty() -> HEADER_PAST_SCROLL_PX
                    else -> 0f
                }
            }.distinctUntilChanged().collectLatest {
                currentOnHeaderScrollPx?.invoke(it)
            }
        }
    }
    val currentOnScrollingChanged by rememberUpdatedState(onScrollingChanged)
    if (onScrollingChanged != null) LaunchedEffect(gridState) {
        try {
            snapshotFlow { gridState.isScrollInProgress }.collectLatest { currentOnScrollingChanged?.invoke(it) }
        } finally {
            currentOnScrollingChanged?.invoke(false)
        }
    }
    LaunchedEffect(scrubRequests) {
        if (readyGeneration == null) return@LaunchedEffect
        for (index in scrubRequests) {
            // Last request wins when a rapid swipe emits several updates per frame.
            if (readyGeneration.matchesPresentation(currentReadyGeneration)) {
                gridState.requestScrollToItem(index + headerOffset)
            }
        }
    }
    // Kembali dari viewer: pastikan thumbnail item yang terakhir dibuka
    // terkomposisi (scroll snap bila di luar layar) saat viewer ditutup.
    // Pertahankan posisi foto terakhir meski morph per-thumbnail dihapus.
    LaunchedEffect(restoreKey, returnKey, readyGeneration, returnReady) {
        val key = restoreKey ?: return@LaunchedEffect
        if (!returnReady || !readyGeneration.matchesPresentation(currentReadyGeneration)) return@LaunchedEffect
        // The settled pager index is usually identical to this grid's source.
        // Validate its key before using it; filters, stacks and reordering may
        // require the existing off-main lookup.
        val flatIndex = returnIndexHint?.takeIf { items.getOrNull(it)?.key == key }
            ?: withContext(Dispatchers.Default) { items.indexOfFirst { it.key == key } }
        val entryIndex = if (flatIndex < 0) -1 else
            (entries as? IndexedGridRows)?.rowForFlat(flatIndex) ?: -1
        if (!readyGeneration.matchesPresentation(currentReadyGeneration)) return@LaunchedEffect
        if (entryIndex >= 0) {
            val entry = entries.getOrNull(entryIndex)
            val layout = gridState.layoutInfo
            val visible = layout.visibleItemsInfo.firstOrNull { it.index == entryIndex + headerOffset && it.key == entry?.entryKey() }
            val tileRect = if (entry is GridEntry.Mosaic && visible != null) {
                val geometry = mosaicGeometry(entry.block, visible.size.width,
                    (settings.thumbSpacingDp * density.density).roundToInt(), layoutDirection == LayoutDirection.Rtl)
                geometry.rects.getOrNull(flatIndex - entry.block.start)
            } else null
            val tileVisible = visible != null && (tileRect == null ||
                visible.offset.y + tileRect.y < layout.viewportEndOffset &&
                    visible.offset.y + tileRect.y + tileRect.height > layout.viewportStartOffset)
            if (!tileVisible) {
                val viewportH = layout.viewportSize.height
                val offset = (tileRect?.y ?: 0) - viewportH / 3
                gridState.requestScrollToItem(entryIndex + headerOffset, offset)
            }
        }
        if (returnKey != null && readyGeneration.matchesPresentation(currentReadyGeneration)) {
            onReturnConsumed()
        }
    }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current

    // Ukuran decode thumbnail = lebar sel grid (dibucket ke kelipatan 64px
    // agar pinch ganti kolom tidak mengacak kunci cache berlebihan).

    val powerSave = rememberGalleryPowerSave()
    val activeRoute = LocalRouteActive.current
    val previewPolicy = remember(settings.galleryPerformance, powerSave, cellSizePx) {
        GalleryPreviewPolicy.resolve(settings.galleryPerformance, powerSave, cellSizePx)
    }
    val mosaicWidthPx = ((containerWidthDp - horizontalPadDp).coerceAtLeast(1f) * density.density).roundToInt()
    val mosaicGapPx = (settings.thumbSpacingDp * density.density).roundToInt()
    fun blockTilePolicy(widthPx: Int, heightPx: Int): GalleryPreviewPolicy {
        val px = (ceil(maxOf(widthPx, heightPx) / 64f) * 64).toInt().coerceIn(128, 1024)
        return GalleryPreviewPolicy.resolve(settings.galleryPerformance, powerSave, px)
    }
    val settled = rememberGallerySettled(gridState)
    val badgeStates = remember(libraryEpoch) { GridBadgeStates() }
    val badgeWorkNormal = activeRoute && !powerSave && settings.galleryPerformance != GalleryPerformanceMode.BatterySaver
    // Only the selected still photo is registered with the transition engine.
    // No shared-element nodes for the thousands of other grid thumbnails.
    val morphKey = LocalGalleryMorphKey.current.takeIf { sharedOpenEnabled && LocalMotionMode.current == MotionMode.Penuh }
    val morphScope = LocalGalleryMorphScope.current

    // Callback stabil untuk sel: lambda pemanggil berubah tiap recompose
    // (menangkap daftar item), trampoline ini tidak, sehingga GridCell
    // yang parameternya sama bisa di-skip Compose.
    val currentOnOpen by rememberUpdatedState(onOpen)
    val currentOpenIntent by rememberUpdatedState(openIntent.takeIf { sharedOpenEnabled })
    val currentOnToggleSelect by rememberUpdatedState(onToggleSelect)
    val currentOnStartSelection by rememberUpdatedState(onStartSelection)
    val stableOnOpen: (MediaItem) -> Unit = remember(presentedGeneration) {
        { item ->
            if (presentedGeneration.matchesPresentation(currentReadyGeneration)) {
                val intent = currentOpenIntent
                if (intent != null) intent.dispatch(item.key) { currentOnOpen(item) }
                else currentOnOpen(item)
            }
        }
    }
    val stableOnToggleSelect: (MediaItem) -> Unit = remember(presentedGeneration) {
        { item ->
            if (presentedGeneration.matchesPresentation(currentReadyGeneration)) currentOnToggleSelect(item)
        }
    }
    val hold = remember { GridHold() }
    val currentOnMarkSingle by rememberUpdatedState(onDragSelect)
    val stableOnHold: (MediaItem, Int, Boolean) -> Unit = remember(presentedGeneration) {
        { item, flatIndex, wasSelecting ->
            if (presentedGeneration.matchesPresentation(currentReadyGeneration) &&
                items.getOrNull(flatIndex)?.key == item.key) {
                if (wasSelecting) currentOnMarkSingle(flatIndex, flatIndex, true, true)
                else currentOnStartSelection(item)
            }
        }
    }
    LaunchedEffect(gridState, entries, readyGeneration, displayColumns, previewPolicy, activeRoute, mosaicWidthPx, mosaicGapPx) {
        if (readyGeneration == null || !previewPolicy.prefetch || !activeRoute) return@LaunchedEffect
        val prefetched = LinkedHashSet<String>()
        var previousFirst = -1
        var reversed = false
        snapshotFlow {
            val visible = gridState.layoutInfo.visibleItemsInfo
            Triple(visible.firstOrNull()?.index, visible.lastOrNull()?.index, gridState.isScrollInProgress)
        }.distinctUntilChanged().collectLatest { (first, last, scrolling) ->
            if (first == null || last == null) return@collectLatest
            if (previousFirst >= 0 && first != previousFirst) reversed = first < previousFirst
            previousFirst = first
            // Never compete with visible image decoder jobs during a drag or
            // fling. Prefetch only a small row after browsing becomes idle.
            if (scrolling) return@collectLatest
            delay(180)
            val limit = displayColumns.coerceAtMost(4)
            // Layout indices include the detail hero row; entry indices do not.
            val firstEntry = gridEntryIndexForLayoutIndex(first, headerOffset)
            val lastEntry = gridEntryIndexForLayoutIndex(last, headerOffset)
            val window = if (reversed) maxOf(0, firstEntry - limit) until maxOf(0, firstEntry)
                else (lastEntry + 1) until minOf(entries.size, lastEntry + 1 + limit)
            val loader = SingletonImageLoader.get(context)
            val queue = window.asSequence().flatMap { index ->
                when (val entry = entries.getOrNull(index)) {
                    is GridEntry.Cell -> sequenceOf(Triple(entry.item, previewPolicy, false))
                    is GridEntry.Mosaic -> {
                        val geometry = mosaicGeometry(entry.block, mosaicWidthPx, mosaicGapPx)
                        entry.block.tiles.asSequence().map { tile ->
                            val rect = geometry.rects[tile.offset]
                            Triple(entry.cell(tile).item, blockTilePolicy(rect.width, rect.height), entry.block.aspectRatios != null)
                        }
                    }
                    else -> emptySequence()
                }
            }.filter { (item, _, _) -> !item.isVideo && !item.isAnimated && !item.needsExternalDecoder &&
                item.rawFormat == null && item.key !in prefetched }.take(limit).toList()
            for ((item, policy, fit) in queue) {
                if (!readyGeneration.matchesPresentation(currentReadyGeneration) || gridState.isScrollInProgress) break
                val request = buildMediaThumbRequest(context, item, policy.settledSize, false, fit = fit)
                if (loader.execute(request) is SuccessResult) {
                    if (prefetched.size >= 128) prefetched.remove(prefetched.first())
                    prefetched += item.key
                }
            }
        }
    }

    // A single viewport-owned queue instead of one scroll observer and
    // semaphore waiter per composed thumbnail. Visible cached labels update
    // independently; no scans or disk writes during a drag or fling.
    LaunchedEffect(gridState, readyGeneration, activeRoute, selectionMode,
        settings.badgeAi, badgeWorkNormal) {
        if (readyGeneration == null || !activeRoute || selectionMode || !settings.badgeAi) return@LaunchedEffect
        val versions = BadgeObservationDisk.prepare(context.applicationContext)
        snapshotFlow {
            if (gridState.isScrollInProgress) null else gridState.layoutInfo.visibleItemsInfo
                .map { it.index }
        }.distinctUntilChanged().collectLatest { visible ->
            if (visible == null || !readyGeneration.matchesPresentation(currentReadyGeneration)) return@collectLatest
            val requests = visible.asSequence().flatMap { index ->
                when (val entry = entries.getOrNull(gridEntryIndexForLayoutIndex(index, headerOffset))) {
                    is GridEntry.Cell -> sequenceOf(entry.item)
                    is GridEntry.Mosaic -> entry.block.tiles.asSequence().map { entry.cell(it).item }
                    else -> emptySequence()
                }
            }.distinctBy { it.key }.mapNotNull { item ->
                val request = gridBadgeRequest(item)
                request.disk.takeUnless { request.filenameAi }
            }.toList()
            if (requests.isEmpty()) return@collectLatest
            requests.forEach { request -> badgeStates.publish(request.key, knownBadgeFlags(request.key)) }
            val indexed = AiCollectionsCache.restoreBadges(context.applicationContext, requests, versions)
            if (!readyGeneration.matchesPresentation(currentReadyGeneration) || gridState.isScrollInProgress) return@collectLatest
            requests.forEach { request ->
                indexed[request.key]?.let {
                    cacheBadgeObservation(request.item, it)
                    badgeStates.publish(request.key, it)
                }
            }
            val viewportOnly = requests.filter { it.key !in indexed }
            val misses = viewportOnly.filter { cachedBadgeFlags(it.key) == null }
            val restored = BadgeObservationDisk.restore(misses, versions)
            if (!readyGeneration.matchesPresentation(currentReadyGeneration) || gridState.isScrollInProgress) return@collectLatest
            misses.forEach { request ->
                val key = request.key
                restored[key]?.let { cacheBadgeObservation(request.item, it) }
                badgeStates.publish(key, knownBadgeFlags(key))
            }
            val pending = misses.filter { cachedBadgeFlags(it.key) == null }
            if (pending.isEmpty()) {
                BadgeObservationDisk.record(context.applicationContext, viewportOnly, versions)
                return@collectLatest
            }
            delay(if (badgeWorkNormal) 80L else 500L)
            val permits = if (badgeWorkNormal) idleBadgeScans else powerSaveBadgeScans
            val workerCount = if (badgeWorkNormal) 2 else 1
            for (batch in pending.chunked(workerCount)) {
                if (!readyGeneration.matchesPresentation(currentReadyGeneration) || gridState.isScrollInProgress) break
                coroutineScope {
                    batch.map { request ->
                        launch {
                            val flags = permits.withPermit {
                                if (!readyGeneration.matchesPresentation(currentReadyGeneration) || gridState.isScrollInProgress) null
                                else scanBadgeFlags(context, request.item)
                            }
                            if (flags != null && readyGeneration.matchesPresentation(currentReadyGeneration) &&
                                !gridState.isScrollInProgress) badgeStates.publish(request.key, flags)
                        }
                    }.joinAll()
                }
            }
            if (readyGeneration.matchesPresentation(currentReadyGeneration) && !gridState.isScrollInProgress) {
                BadgeObservationDisk.record(context.applicationContext, viewportOnly, versions)
            }
        }
    }

    val leftContentPaddingPx = with(density) {
        contentPadding.calculateLeftPadding(layoutDirection).roundToPx()
    }
    val hitCell: (Offset) -> GridEntry.Cell? = hit@{ offset ->
        if (!readyGeneration.matchesPresentation(currentReadyGeneration)) return@hit null
        val layout = gridState.layoutInfo
        layout.visibleItemsInfo.firstOrNull { info ->
            gridCellContainsTouch(
                x = offset.x, y = offset.y,
                leftPaddingPx = leftContentPaddingPx,
                viewportStartOffset = layout.viewportStartOffset,
                itemX = info.offset.x, itemY = info.offset.y,
                itemWidth = info.size.width, itemHeight = info.size.height,
            )
        }?.let { info ->
            // The layout can still report the previous frame's indices after rows update.
            // Layout indices include the detail hero row; entry indices do not.
            val entry = entries.getOrNull(gridEntryIndexForLayoutIndex(info.index, headerOffset))
                ?.takeIf { it.entryKey() == info.key }
            when (entry) {
                is GridEntry.Cell -> entry
                is GridEntry.Mosaic -> {
                    val localX = offset.x - leftContentPaddingPx - info.offset.x
                    val localY = offset.y + layout.viewportStartOffset - info.offset.y
                    val geometry = mosaicGeometry(entry.block, info.size.width,
                        (settings.thumbSpacingDp * density.density).roundToInt(), layoutDirection == LayoutDirection.Rtl)
                    val tile = geometry.rects.indexOfFirst { it.contains(localX, localY) }
                    entry.block.tiles.getOrNull(tile)?.let(entry::cell)
                }
                else -> null
            }
        }
    }
    // Position and velocity may change at 120Hz. Only start/end/direction
    // participate in composition; the frame loop reads the latest sample.
    val gestureEpoch = remember(libraryEpoch, activeRoute, interactionEnabled) { Any() }
    val currentGestureEpoch by rememberUpdatedState(gestureEpoch)
    val edgeDrag = remember { GridEdgeDragSample() }
    var edgeDragDirection by remember { mutableIntStateOf(0) }
    val currentHitCell by rememberUpdatedState(hitCell)
    val currentDragSelect by rememberUpdatedState(onDragSelect)
    val anchorKeyAt: (Int) -> String? = { index ->
        items.getOrNull(index)?.key?.takeUnless { it in collectionAdded }
    }
    val liveAnchorKeyAt by rememberUpdatedState(anchorKeyAt)
    LaunchedEffect(gridState, readyGeneration, edgeDragDirection) {
        if (readyGeneration == null || edgeDragDirection == 0) return@LaunchedEffect
        var previousFrame = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            val elapsed = ((frame - previousFrame) / 1_000_000_000f).coerceIn(0f, .05f)
            previousFrame = frame
            val drag = edgeDrag.latest ?: break
            if (hold.contact !== drag.contact || hold.anchor != drag.anchor) break
            // Auto-scroll may continue with a stationary finger and no pointer events.
            if (!hold.validateAnchor(liveAnchorKeyAt(drag.anchor))) break
            if (!readyGeneration.matchesPresentation(currentReadyGeneration) ||
                drag.epoch !== currentGestureEpoch) {
                // Presentation refreshed mid-sweep: wait for the detector's
                // next sample under the new epoch instead of killing the
                // autoscroll (and with it the marking range) for this contact.
                delay(16)
                previousFrame = withFrameNanos { it }
                continue
            }
            // Integrate elapsed time rather than pixels per frame (120Hz would
            // otherwise select twice as fast as 60Hz). Back off at content bounds.
            if (gridState.scrollBy(drag.velocityPxPerSecond * elapsed) == 0f) {
                delay(80)
                previousFrame = withFrameNanos { it }
                continue
            }
            // scrollBy suspends; a lift/cancel during it must not select one
            // more photo, nor should the next contact inherit this range.
            val liveDrag = edgeDrag.latest ?: break
            if (!readyGeneration.matchesPresentation(currentReadyGeneration) ||
                liveDrag.epoch !== currentGestureEpoch ||
                hold.anchor != drag.anchor || liveDrag.anchor != drag.anchor ||
                hold.contact !== drag.contact || liveDrag.contact !== drag.contact) continue
            if (!hold.validateAnchor(liveAnchorKeyAt(liveDrag.anchor))) break
            val target = currentHitCell(liveDrag.position)?.flatIndex ?: continue
            if (target != hold.lastTarget) {
                hold.lastTarget = target
                currentDragSelect(liveDrag.anchor, target, false, liveDrag.forceAdd)
            }
        }
    }
    val gestureModifier = rememberGridGestureModifier(
        columns = columns,
        minColumns = 2,
        maxColumns = 6,
        selectionMode = selectionMode,
        onColumnsChange = onColumnsChange,
        onPinchStep = {
            if (settings.haptics) haptics.performHapticFeedback(
                hapticType(settings.hapticIntensity, longPress = false),
            )
        },
        onDragSelect = { a, b, start, force ->
            if (readyGeneration.matchesPresentation(currentReadyGeneration)) {
                onDragSelect(a, b, start, force)
            }
        },
        flatIndexAt = { point ->
            if (!activeRoute) null else hitCell(point)?.takeIf { it.item.key !in collectionAdded }?.flatIndex
        },
        anchorKeyAt = anchorKeyAt,
        onMarkHold = {
            if (settings.haptics) haptics.performHapticFeedback(
                hapticType(settings.hapticIntensity, longPress = true),
            )
        },
        hold = hold,
        gestureEpoch = gestureEpoch,
        enabled = activeRoute && interactionEnabled,
        onDragEdge = {
            edgeDrag.latest = it
            edgeDragDirection = when {
                it == null -> 0
                it.velocityPxPerSecond > 0f -> 1
                else -> -1
            }
        },
    )

    // Only Moments opts in. A binary derived state avoids recomposing the grid
    // at every pixel of scroll; the idle delay keeps the action away from gestures.
    val motion = LocalMotionMode.current
    val farFromTop by remember(gridState, showBackToTop) {
        derivedStateOf {
            showBackToTop && gridState.firstVisibleItemIndex >= maxOf(12, gridState.layoutInfo.visibleItemsInfo.size * 2)
        }
    }
    var showTopAction by remember { mutableStateOf(false) }
    var topRequested by remember(readyGeneration) { mutableStateOf(false) }
    val currentOnTopReached by rememberUpdatedState(onTopReached)
    var scrubbing by remember { mutableStateOf(false) }
    LaunchedEffect(showBackToTop, activeRoute, readyGeneration, selectionMode, returnKey,
        farFromTop, settled, scrubbing, topRequested) {
        showTopAction = false
        if (showBackToTop && activeRoute && readyGeneration != null && !selectionMode &&
            returnKey == null && farFromTop && settled && !scrubbing && !topRequested) {
            delay(800)
            showTopAction = true
        }
    }
    LaunchedEffect(topRequested, readyGeneration, selectionMode, returnKey, activeRoute, motion, scrubbing) {
        if (!topRequested) return@LaunchedEffect
        try {
            if (!activeRoute || readyGeneration == null || selectionMode || returnKey != null || scrubbing) return@LaunchedEffect
            // Animate a short distance only. Jump directly across long libraries to
            // avoid a flood of thumbnail requests, and always snap in Reduced/Off.
            if (motion == MotionMode.Penuh &&
                gridState.firstVisibleItemIndex <= gridState.layoutInfo.visibleItemsInfo.size * 3) {
                gridState.animateScrollToItem(0)
            } else gridState.scrollToItem(0)
            if (readyGeneration.matchesPresentation(currentReadyGeneration)) currentOnTopReached()
        } finally { topRequested = false }
    }
    val renderCell: @Composable (GridEntry.Cell, GalleryPreviewPolicy, Boolean, Boolean, Boolean) -> Unit =
        { entry, policy, compact, fixedTile, originalAspect ->
            GridCell(
                modifier = Modifier,
                item = entry.item,
                flatIndex = entry.flatIndex,
                stackCount = stackCounts[entry.item.key] ?: 1,
                isSelected = entry.item.key in selected,
                isFavorite = entry.item.key in favorites,
                compactThumbnailBadges = compact,
                selectionMode = selectionMode,
                interactionEnabled = readyGeneration != null && entry.item.key !in collectionAdded,
                alreadyInCollection = entry.item.key in collectionAdded,
                fromLinkedAlbum = entry.item.key in collectionLinked,
                settings = settings,
                previewPolicy = policy,
                badgeStates = badgeStates,
                morphScope = morphScope.takeIf { entry.item.key == morphKey && !selectionMode &&
                    entry.item.id >= 0 && !entry.item.isAnimated &&
                    entry.item.rawFormat == null && !entry.item.needsExternalDecoder },
                animateGif = badgeWorkNormal && settled && settings.gifGridAutoplay && entry.item.isAnimated,
                gridState = gridState,
                onOpen = stableOnOpen,
                onToggleSelect = stableOnToggleSelect,
                onStartSelection = stableOnHold,
                fixedTile = fixedTile,
                originalAspect = originalAspect,
            )
        }
    Box(modifier.fillMaxSize()) {
        if (entries.isEmpty()) {
            // Keep the state remembered so the new presentation can resume at
            // the last visible item; never animate removed media away.
            GalleryLoading(Modifier.fillMaxSize().padding(contentPadding), skeletonColumns = displayColumns)
        } else LazyVerticalGrid(
            columns = GridCells.Fixed(displayColumns),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { measuredWidthPx = it.width }
                .onPreviewKeyEvent { event ->
                    val selectAll = event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.A
                    if (selectAll && activeRoute && interactionEnabled &&
                        readyGeneration.matchesPresentation(currentReadyGeneration) && items.isNotEmpty()) {
                        if (event.nativeKeyEvent.repeatCount == 0) currentDragSelect(0, items.lastIndex, true, true)
                        true
                    } else false
                }
                .then(gestureModifier),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(settings.thumbSpacingDp.dp),
            verticalArrangement = Arrangement.spacedBy(settings.thumbSpacingDp.dp),
        ) {
            if (headerContent != null) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "detail-hero", contentType = "hero") {
                    headerContent()
                }
            }
            items(
                entries,
                key = { entry -> entry.entryKey() },
                span = { entry ->
                    if (entry is GridEntry.Cell) GridItemSpan(1) else GridItemSpan(maxLineSpan)
                },
                contentType = { entry ->
                    when (entry) {
                        is GridEntry.Header -> "header"
                        is GridEntry.Cell -> "cell"
                        is GridEntry.Mosaic -> "editorial-block"
                    }
                },
            ) { entry ->
                when (entry) {
                    is GridEntry.Header -> GridDateHeading(entry.label)
                    is GridEntry.Cell -> renderCell(entry, previewPolicy, compactThumbnailBadges, false, false)
                    is GridEntry.Mosaic -> {
                        val geometry = remember(entry.block, mosaicWidthPx, mosaicGapPx) {
                            mosaicGeometry(entry.block, mosaicWidthPx, mosaicGapPx)
                        }
                        EditorialMosaicLayout(entry.block, settings.thumbSpacingDp, Modifier.fillMaxWidth()) { tile ->
                            val rect = geometry.rects[tile.offset]
                            renderCell(entry.cell(tile), blockTilePolicy(rect.width, rect.height),
                                compactGridBadges(rect.width / density.density, density.fontScale), true, entry.block.aspectRatios != null)
                        }
                    }
                }
            }
        }

        if (!selectionMode && readyGeneration != null && items.size > 60) {
            FastScrollHandle(
                gridState = gridState,
                entries = entries,
                headerOffset = headerOffset,
                onDraggingChanged = { scrubbing = it },
                onScrub = { targetIndex ->
                    if (readyGeneration.matchesPresentation(currentReadyGeneration)) {
                        scrubRequests.trySend(targetIndex)
                    }
                },
                onMonthChange = {
                    if (settings.haptics) {
                        haptics.performHapticFeedback(
                            hapticType(settings.hapticIntensity, longPress = false),
                        )
                    }
                },
            )
        }
        val minTopActionHeight = with(density) { (contentPadding.calculateBottomPadding() + 56.dp).roundToPx() }
        val topActionFits by remember(gridState, showBackToTop, minTopActionHeight) {
            derivedStateOf { showBackToTop && gridState.layoutInfo.viewportSize.height >= minTopActionHeight }
        }
        if (showBackToTop && showTopAction && farFromTop && topActionFits && settled &&
            !selectionMode && !topRequested && !scrubbing &&
            activeRoute && returnKey == null && readyGeneration != null) {
            FilledTonalIconButton(
                onClick = { topRequested = true },
                modifier = Modifier.align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = contentPadding.calculateBottomPadding() + 8.dp)
                    .size(48.dp),
            ) {
                RayaIcon(R.drawable.ic_raya_caret_down_regular, t("Go to top", "Ke paling atas"),
                    Modifier.size(24.dp).rotate(180f), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

/**
 * Satu sel grid. Parameter semuanya stabil/primitif (MediaItem @Immutable,
 * boolean, settings data class) sehingga Compose melewati recompose sel
 * yang tidak berubah — mis. saat seleksi bergeser atau item baru masuk.
 */
// Header/EXIF scanning is ancillary to thumbnail presentation. Keep the
// total concurrent browse scans small, including when two grids are stacked.
private val idleBadgeScans = Semaphore(2)
private val powerSaveBadgeScans = Semaphore(1)

private data class GridBadgeRequest(val disk: BadgeDiskRequest, val filenameAi: Boolean)

private fun gridBadgeRequest(item: MediaItem): GridBadgeRequest {
    val filenameAi = thumbnailAiDetection(null, item.name) != null
    return GridBadgeRequest(BadgeDiskRequest(item, badgeRevisionKey(item)), filenameAi)
}

/** Listener entries exist only while a cell is composed. Publish touches that
 * cell's state, never the entire grid or the authoritative media list. */
private class GridBadgeStates {
    private val listeners = mutableMapOf<BadgeRevisionKey, MutableSet<MutableState<BadgeFlags>>>()

    fun attach(key: BadgeRevisionKey, state: MutableState<BadgeFlags>) {
        listeners.getOrPut(key) { mutableSetOf() }.add(state)
        state.value = knownBadgeFlags(key)
    }

    fun detach(key: BadgeRevisionKey, state: MutableState<BadgeFlags>) {
        listeners[key]?.let { targets ->
            targets.remove(state)
            if (targets.isEmpty()) listeners.remove(key)
        }
    }

    fun publish(key: BadgeRevisionKey, flags: BadgeFlags) {
        listeners[key]?.forEach { it.value = flags }
    }
}

@Composable
private fun rememberViewportBadgeFlags(states: GridBadgeStates, key: BadgeRevisionKey): BadgeFlags {
    val state = remember(states, key) { mutableStateOf(knownBadgeFlags(key)) }
    DisposableEffect(states, key) {
        states.attach(key, state)
        onDispose { states.detach(key, state) }
    }
    return state.value
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun GridCell(
    modifier: Modifier,
    item: MediaItem,
    flatIndex: Int,
    stackCount: Int,
    isSelected: Boolean,
    isFavorite: Boolean,
    compactThumbnailBadges: Boolean,
    selectionMode: Boolean,
    interactionEnabled: Boolean,
    alreadyInCollection: Boolean,
    fromLinkedAlbum: Boolean,
    settings: RayaSettings,
    previewPolicy: GalleryPreviewPolicy,
    badgeStates: GridBadgeStates,
    animateGif: Boolean,
    morphScope: SharedTransitionScope?,
    gridState: LazyGridState,
    onOpen: (MediaItem) -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onStartSelection: (MediaItem, Int, Boolean) -> Unit,
    fixedTile: Boolean = false,
    originalAspect: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier
            .then(if (fixedTile) Modifier.fillMaxSize() else Modifier.aspectRatio(1f))
            .semantics {
                role = Role.Button
                if (interactionEnabled) onLongClick(
                    label = if (item.isVideo) t("Mark video", "Tandai video") else t("Mark photo", "Tandai foto"),
                ) {
                    if (settings.haptics) {
                        haptics.performHapticFeedback(hapticType(settings.hapticIntensity, longPress = true))
                    }
                    onStartSelection(item, flatIndex, selectionMode)
                    true
                }
                if (selectionMode || isSelected) this.selected = isSelected
                contentDescription = item.name +
                    (if (stackCount > 1) {
                        t(", cover of $stackCount photos, selection affects cover only", ", sampul $stackCount foto, seleksi hanya sampul")
                    } else "") + when {
                        alreadyInCollection -> t(", already added", ", sudah ditambahkan")
                        fromLinkedAlbum -> t(", included through an album", ", masuk lewat album")
                        else -> ""
                    }
            }
            .combinedClickable(
                enabled = interactionEnabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = {
                    if (selectionMode) {
                        if (settings.haptics) {
                            haptics.performHapticFeedback(
                                hapticType(settings.hapticIntensity, longPress = false),
                            )
                        }
                        onToggleSelect(item)
                    } else {
                        onOpen(item)
                    }
                },
            ),
    ) {
        // Only the selected tile is enrolled in the shared transition.
        val previewSize = previewPolicy.settledSize
        val playAnimated = animateGif && !selectionMode && LocalMotionMode.current == MotionMode.Penuh
        val morphModifier = if (morphScope != null) Modifier.galleryMediaMorph(
            scope = morphScope,
            visibility = LocalNavAnimatedContentScope.current,
            mediaKey = item.key,
        ) else Modifier
        val isAi = if (!selectionMode && settings.badgeAi) {
            val request = remember(item) { gridBadgeRequest(item) }
            if (request.filenameAi) true else rememberViewportBadgeFlags(badgeStates, request.disk.key).ai
        } else false
        MediaThumb(
            item = item,
            modifier = Modifier
                .fillMaxSize()
                // Immediate selected state, with a layer only for selected
                // cells. No Animatable allocated for every thumbnail.
                .then(if (isSelected) Modifier.graphicsLayer {
                    scaleX = .90f
                    scaleY = .90f
                } else Modifier)
                .clip(
                    RoundedCornerShape(
                        if (isSelected) 14.dp else settings.thumbCornerDp.dp,
                    ),
                ),
            cornerRadius = if (isSelected) 14 else settings.thumbCornerDp,
            showDurationBadge = settings.badgeDuration,
            showFormatBadge = settings.badgeFormat,
            showVideoQualityBadge = settings.badgeVideoQuality,
            sizePx = previewSize,
            placeholderSizePx = previewPolicy.movingSize.takeIf { it < previewSize } ?: 0,
            animateGif = playAnimated,
            compactDuration = compactThumbnailBadges,
            thumbnailStackCount = stackCount,
            contentScale = if (originalAspect) ContentScale.Fit else ContentScale.Crop,
            identityAi = isAi,
            identityFavorite = !selectionMode && settings.badgeFavorite && isFavorite,
            selectionIndicatorVisible = selectionMode,
            imageModifier = morphModifier,
        )
        if (selectionMode) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Black.copy(alpha = 0.45f)
                        },
                    )
                    .border(
                        1.5.dp,
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.85f)
                        },
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected || alreadyInCollection || fromLinkedAlbum) {
                    RayaIcon(
                        when {
                            isSelected -> R.drawable.ic_check
                            alreadyInCollection -> R.drawable.ic_check
                            else -> R.drawable.ic_raya_folder_light
                        },
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White,
                    )
                }
            }
        }
    }
}

internal class GridEdgeDragSample { var latest: GridEdgeDrag? = null }

internal data class GridEdgeDrag(
    val anchor: Int, val position: Offset, val velocityPxPerSecond: Float, val forceAdd: Boolean,
    val epoch: Any?, val contact: Any,
)

@Composable
internal fun rememberGridGestureModifier(
    columns: Int,
    minColumns: Int,
    maxColumns: Int,
    @Suppress("UNUSED_PARAMETER") selectionMode: Boolean,
    onColumnsChange: (Int) -> Unit,
    onPinchStep: () -> Unit,
    onDragSelect: ((Int, Int, Boolean, Boolean) -> Unit)?,
    flatIndexAt: ((Offset) -> Int?)?,
    hold: GridHold? = null,
    gestureEpoch: Any? = null,
    onDragEdge: ((GridEdgeDrag?) -> Unit)? = null,
    onMarkHold: (() -> Unit)? = null,
    anchorKeyAt: ((Int) -> String?)? = null,
    enabled: Boolean = true,
): Modifier {
    val currentColumns by rememberUpdatedState(columns)
    val currentOnColumnsChange by rememberUpdatedState(onColumnsChange)
    val currentOnPinchStep by rememberUpdatedState(onPinchStep)
    val currentOnDragSelect by rememberUpdatedState(onDragSelect)
    val currentFlatIndexAt by rememberUpdatedState(flatIndexAt)
    val currentAnchorKeyAt by rememberUpdatedState(anchorKeyAt)
    val currentOnDragEdge by rememberUpdatedState(onDragEdge)
    val currentOnMarkHold by rememberUpdatedState(onMarkHold)
    val currentGestureEpoch by rememberUpdatedState(gestureEpoch)
    // The epoch only tags edge-autoscroll samples; it must not key the
    // detector. A library/scope refresh mid-contact would otherwise restart
    // pointerInput, end the hold in finally, and silently kill an in-flight
    // marking sweep (the new detector ignores the already-pressed finger).
    // The anchor key captured at DOWN protects against an index being
    // reused by another photo while the detector remains alive.
    return Modifier.pointerInput(hold, enabled) {
        if (!enabled) return@pointerInput
        try {
            awaitPointerEventScope {
                var downId: PointerId? = null
                var movement = Offset.Zero
                var dragging = false
                var pinchDistance: Float? = null
                var pinchColumns = currentColumns
                var pinchLastSent = currentColumns
                var pinchUntilAllUp = false
                var pinchFirst = 0L
                var pinchSecond = 0L
                var pinchValid = true
                var scrollWon = false
                var pendingAnchor: Int? = null
                var holdDeadline = 0L
                var waitMillis = viewConfiguration.longPressTimeoutMillis

                fun armMarking() {
                    val anchor = pendingAnchor ?: return
                    pendingAnchor = null
                    val active = hold ?: return
                    if (!active.validateAnchor(currentAnchorKeyAt?.invoke(anchor))) return
                    if (active.note(anchor, true) != GridHoldResult.Armed) return
                    active.lastTarget = anchor
                    currentOnDragSelect?.invoke(anchor, anchor, true, true)
                    currentOnMarkHold?.invoke()
                }

                while (true) {
                    // This same Initial-pass detector owns the timeout and the
                    // full swipe. Neither cell click nor parent scroll can race
                    // to start drag after the hold has armed.
                    val event = if (pendingAnchor != null && waitMillis > 0L) {
                        withTimeoutOrNull(waitMillis) { awaitPointerEvent(PointerEventPass.Initial) }
                    } else awaitPointerEvent(PointerEventPass.Initial)
                    if (event == null) {
                        armMarking()
                        continue
                    }
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.size >= 2) {
                        val first = pressed[0].id.value
                        val second = pressed[1].id.value
                        if (!pinchUntilAllUp) {
                            pendingAnchor = null
                            currentOnDragEdge?.invoke(null)
                            pinchUntilAllUp = true
                            dragging = false
                            pinchFirst = first
                            pinchSecond = second
                            // A second finger cancels a marking stroke; it
                            // cannot convert marking to a column pinch.
                            pinchValid = pressed.size == 2 && hold?.anchor == null && !scrollWon
                            hold?.reject()
                            pinchColumns = currentColumns
                            pinchLastSent = currentColumns
                        } else if (pressed.size != 2 || !samePinchPair(pinchFirst, pinchSecond, first, second)) {
                            // A third/replacement finger must not jump the grid density.
                            pinchValid = false
                        }
                        if (pinchValid) {
                            val distance = (pressed[0].position - pressed[1].position).getDistance()
                            val initialDistance = pinchDistance
                            if (initialDistance == null) pinchDistance = distance
                            else if (initialDistance > 0f) {
                                val target = stablePinchTargetColumns(
                                    pinchColumns, pinchLastSent, distance / initialDistance, minColumns, maxColumns,
                                )
                                if (target != pinchLastSent) {
                                    pinchLastSent = target
                                    currentOnColumnsChange(target)
                                    currentOnPinchStep()
                                }
                            }
                        }
                        pressed.forEach { it.consume() }
                        continue
                    }
                    if (pressed.isEmpty()) {
                        if (hold?.anchor != null || hold?.invalidated == true || dragging || pinchUntilAllUp) event.changes.forEach { it.consume() }
                        pendingAnchor = null
                        currentOnDragEdge?.invoke(null)
                        downId = null
                        dragging = false
                        pinchDistance = null
                        pinchUntilAllUp = false
                        pinchValid = true
                        scrollWon = false
                        hold?.end()
                        continue
                    }
                    val change = pressed.single()
                    if (pinchUntilAllUp) {
                        // Keep ownership until every finger lifts; a new pair
                        // during the remaining contact cannot restart zoom.
                        pinchValid = false
                        change.consume()
                        continue
                    }
                    if (downId != change.id) {
                        if (change.previousPressed) continue
                        downId = change.id
                        movement = Offset.Zero
                        dragging = false
                        scrollWon = false
                        pendingAnchor = if (hold != null && !change.isConsumed) currentFlatIndexAt?.invoke(change.position) else null
                        hold?.begin(pendingAnchor?.let { currentAnchorKeyAt?.invoke(it) })
                        waitMillis = viewConfiguration.longPressTimeoutMillis
                        holdDeadline = change.uptimeMillis + waitMillis
                        continue
                    }
                    val activeHold = hold ?: continue
                    if (activeHold.invalidated) {
                        change.consume()
                        continue
                    }
                    // Use physical pointer deltas, not positions shifted by chrome relayout.
                    movement += change.position - change.previousPosition
                    if (scrollWon) continue
                    if (activeHold.anchor == null) {
                        waitMillis = holdDeadline - change.uptimeMillis
                        if (pendingAnchor != null && waitMillis <= 0 && !change.isConsumed) armMarking()
                        if (activeHold.anchor == null) {
                            // The Initial pass sees input before the child scroller.
                            // Check Final as well so a sibling/parent that consumed
                            // movement cannot leave a live marking timeout behind.
                            val consumedInFinal = if (pendingAnchor != null && !change.isConsumed &&
                                movement.getDistance() <= viewConfiguration.touchSlop &&
                                change.position != change.previousPosition
                            ) {
                                awaitPointerEvent(PointerEventPass.Final).changes.any {
                                    it.id == change.id && it.isConsumed
                                }
                            } else false
                            if (change.isConsumed || consumedInFinal || movement.getDistance() > viewConfiguration.touchSlop) {
                                scrollWon = true
                                pendingAnchor = null
                                activeHold.reject()
                            }
                            continue
                        }
                    }
                    val from = activeHold.anchor ?: continue
                    change.consume()
                    if (!activeHold.validateAnchor(currentAnchorKeyAt?.invoke(from))) {
                        currentOnDragEdge?.invoke(null)
                        continue
                    }
                    if (!dragging && movement == Offset.Zero) continue
                    val forceAdd = activeHold.forceAdd
                    val target = currentFlatIndexAt?.invoke(change.position) ?: activeHold.lastTarget ?: from
                    if (target != activeHold.lastTarget) {
                        currentOnDragSelect?.invoke(from, target, false, forceAdd)
                        activeHold.lastTarget = target
                    }
                    dragging = true
                    val edge = minOf(56.dp.toPx(), size.height / 4f)
                    val guard = 12.dp.toPx()
                    val velocity = edgeDragVelocity(change.position.y, size.height.toFloat(), edge, 960.dp.toPx())
                    currentOnDragEdge?.invoke(if (velocity == 0f) null else GridEdgeDrag(
                        from,
                        Offset(change.position.x, change.position.y.coerceIn(guard, maxOf(guard, size.height - guard))),
                        velocity,
                        forceAdd,
                        currentGestureEpoch,
                        activeHold.contact ?: continue,
                    ))
                }
            }
        } finally {
            hold?.end()
            currentOnDragEdge?.invoke(null)
        }
    }
}

@Composable
private fun FastScrollHandle(
    gridState: LazyGridState,
    entries: List<GridEntry>,
    headerOffset: Int = 0,
    onScrub: (entryIndex: Int) -> Unit,
    onDraggingChanged: (Boolean) -> Unit = {},
    onMonthChange: () -> Unit = {},
) {
    val density = LocalDensity.current
    val currentOnScrub by rememberUpdatedState(onScrub)
    val thumbHeight = 56.dp
    val thumbHeightPx = with(density) { thumbHeight.toPx() }
    var dragging by remember { mutableStateOf(false) }
    val currentOnDraggingChanged by rememberUpdatedState(onDraggingChanged)
    LaunchedEffect(dragging) { currentOnDraggingChanged(dragging) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { currentOnDraggingChanged(false) }
    }
    var keepVisible by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableStateOf(0f) }
    val scrolling by remember(gridState) {
        derivedStateOf { gridState.isScrollInProgress }
    }
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) {
            keepVisible = true
        } else {
            delay(750)
            keepVisible = false
        }
    }
    val scrollFraction by remember(gridState, entries.size, headerOffset) {
        derivedStateOf {
            // Entry space, not layout space: the detail hero row is not an entry.
            val firstEntry = gridEntryIndexForLayoutIndex(gridState.firstVisibleItemIndex, headerOffset)
                .coerceAtLeast(0)
            val maxFirst = (entries.size -
                gridState.layoutInfo.visibleItemsInfo.count { it.index >= gridState.firstVisibleItemIndex })
                .coerceAtLeast(1)
            (firstEntry.toFloat() / maxFirst).coerceIn(0f, 1f)
        }
    }
    val fraction = if (dragging) dragFraction else scrollFraction
    val trackPx = (containerHeightPx - thumbHeightPx).coerceAtLeast(0f)
    val label = if (!dragging) "" else remember(fraction, entries) {
        val index = scrubTargetIndex(fraction, entries.size)
        val cell = entries.getOrNull(index)?.firstCell()
            ?: entries.getOrNull(index + 1)?.firstCell()
        cell?.item?.let { monthLabel(it.sortTimeMs) }.orEmpty()
    }
    var lastLabel by remember { mutableStateOf("") }
    LaunchedEffect(label, dragging) {
        if (dragging && label.isNotEmpty() && lastLabel.isNotEmpty() && label != lastLabel) {
            onMonthChange()
        }
        lastLabel = label
    }
    val motion = LocalMotionMode.current
    // Local thumb emphasis while scrubbing; hit target stays 48dp wide.
    val thumbWidthDp by animateFloatAsState(
        targetValue = if (dragging) 8f else 5f,
        animationSpec = motionEffectsSpec(motion),
        label = "fastScrollThumbWidth",
    )
    val thumbAlpha by animateFloatAsState(
        targetValue = if (dragging) 0.8f else 0.55f,
        animationSpec = motionEffectsSpec(motion),
        label = "fastScrollThumbAlpha",
    )
    AnimatedVisibility(
        visible = (dragging || scrolling || keepVisible) && entries.size > 1,
        enter = fadeIn(motionEffectsSpec(motion)),
        exit = fadeOut(motionEffectsSpec(motion)),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { containerHeightPx = it.height.toFloat() },
        ) {
            if (label.isNotEmpty()) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset {
                            // Centre the capsule on the 56dp thumb.
                            IntOffset((-48).dp.roundToPx(), (fraction * trackPx).roundToInt() + 11.dp.roundToPx())
                        }
                        .clip(PillShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .border(
                            0.5.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                            PillShape,
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            // Only the visible thumb has a hit target. The rest of the last
            // column remains owned by the normal grid taps and swipes.
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, (fraction * trackPx).roundToInt()) }
                    .size(width = 48.dp, height = thumbHeight)
                    .semantics {
                        contentDescription = t("Fast scroll", "Gulir cepat")
                        progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                        setProgress { progress ->
                            if (!progress.isFinite() || entries.isEmpty()) false else {
                                currentOnScrub(scrubTargetIndex(progress, entries.size))
                                true
                            }
                        }
                    }
                    .pointerInput(entries, trackPx) {
                        try {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragFraction = scrollFraction
                                    dragging = true
                                },
                                onDragEnd = { dragging = false },
                                onDragCancel = { dragging = false },
                                onVerticalDrag = { change, delta ->
                                    change.consume()
                                    dragFraction = scrubFractionAfterDrag(dragFraction, delta, trackPx)
                                    currentOnScrub(scrubTargetIndex(dragFraction, entries.size))
                                },
                            )
                        } finally {
                            dragging = false
                        }
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier
                        .padding(end = 4.dp)
                        .width(thumbWidthDp.dp)
                        .height(thumbHeight)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            MaterialTheme.colorScheme.onSurface.copy(alpha = thumbAlpha),
                        ),
                )
            }
        }
    }
}

/** Intensitas haptic 1=halus, 2=sedang, 3=kuat (setting hapticIntensity). */
internal fun hapticType(intensity: Int, longPress: Boolean): HapticFeedbackType =
    when (intensity.coerceIn(1, 3)) {
        1 -> if (longPress) HapticFeedbackType.TextHandleMove else HapticFeedbackType.TextHandleMove
        3 -> HapticFeedbackType.LongPress
        else -> if (longPress) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
    }
