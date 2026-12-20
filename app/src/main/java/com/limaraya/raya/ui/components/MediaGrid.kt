package com.limaraya.raya.ui.components

import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.limaraya.raya.R
import com.limaraya.raya.data.DateHeaderStyle
import com.limaraya.raya.data.GridLayoutMode
import com.limaraya.raya.data.BadgeFlags
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.scanBadgeFlags
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.dayLabel
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.data.TimelineGrouping
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.adaptiveGridColumns
import kotlinx.coroutines.ensureActive
import com.limaraya.raya.data.monthLabel
import com.limaraya.raya.data.pinchTargetColumns
import com.limaraya.raya.data.scrubFractionAfterDrag
import com.limaraya.raya.data.scrubTargetIndex
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt

private sealed interface GridEntry {
    data class Header(val label: String, val beforeKey: String) : GridEntry
    data class Cell(val item: MediaItem, val flatIndex: Int) : GridEntry
}

@OptIn(ExperimentalFoundationApi::class)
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
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    contentPadding: PaddingValues = PaddingValues(2.dp),
    settings: RayaSettings = RayaSettings(),
    /** Item tujuan kembali dari viewer; grid scroll ke sana sebelum morph. */
    returnKey: String? = null,
    onReturnConsumed: () -> Unit = {},
    stackCounts: Map<String, Int> = emptyMap(),
    interactionEnabled: Boolean = true,
    // Distinguishes different scopes even if they contain the same ordered media.
    interactionScope: Any? = null,
    collectionAdded: Set<String> = emptySet(),
    collectionLinked: Set<String> = emptySet(),
    emptyContent: @Composable () -> Unit,
) {
    if (items.isEmpty()) {
        emptyContent()
        return
    }
    val group = grouping ?: when {
        !grouped || settings.dateHeader == DateHeaderStyle.Sembunyi -> TimelineGrouping.None
        settings.dateHeader == DateHeaderStyle.Ringkas ||
            settings.groupByMonthPinchOut && columns <= 2 -> TimelineGrouping.Month
        else -> TimelineGrouping.Day
    }
    val locale = I18n.locale
    val zone = java.time.ZoneId.systemDefault()
    val mediaEpoch = remember(items, group, locale, zone, interactionScope) { Any() }
    val prepared by produceState<PresentationSnapshot<List<GridEntry>>?>(null, mediaEpoch) {
        val rows = withContext(Dispatchers.Default) {
            val out = ArrayList<GridEntry>(items.size + 16)
            var lastBucket: Long? = null
            items.forEachIndexed { index, item ->
                if (index % 256 == 0) coroutineContext.ensureActive()
                if (group != TimelineGrouping.None) {
                    val bucket = group.bucket(item.sortTimeMs, zone)
                    if (bucket != lastBucket) {
                        lastBucket = bucket
                        val label = when (group) {
                            TimelineGrouping.Day -> dayLabel(item.sortTimeMs)
                            TimelineGrouping.Month -> monthLabel(item.sortTimeMs)
                            TimelineGrouping.Year -> bucket.toString()
                            TimelineGrouping.None -> ""
                        }
                        out += GridEntry.Header(label, item.key)
                    }
                }
                out += GridEntry.Cell(item, index)
            }
            out
        }
        value = PresentationSnapshot(mediaEpoch, rows)
    }
    val entries = prepared?.value.orEmpty()
    val presentedGeneration = prepared?.generation
    val readyGeneration = mediaEpoch.takeIf {
        interactionEnabled && prepared?.currentFor(mediaEpoch) != null
    }
    val currentReadyGeneration by rememberUpdatedState(readyGeneration)
    val scrubRequests = remember(readyGeneration) { Channel<Int>(Channel.CONFLATED) }
    val gridState = rememberLazyGridState()
    LaunchedEffect(scrubRequests) {
        if (readyGeneration == null) return@LaunchedEffect
        for (index in scrubRequests) {
            // Last request wins when a rapid swipe emits several updates per frame.
            if (readyGeneration.matchesPresentation(currentReadyGeneration)) {
                gridState.requestScrollToItem(index)
            }
        }
    }
    // Kembali dari viewer: pastikan thumbnail item yang terakhir dibuka
    // terkomposisi (scroll snap bila di luar layar) SEBELUM morph
    // shared-element berjalan. Dulu grid diam di posisi lama; sesudah
    // swipe foto di viewer, target morph tidak ada dan foto hilang di
    // tengah jalan lalu grid muncul melompat (glitch back laporan Bobby).
    LaunchedEffect(returnKey, readyGeneration) {
        val key = returnKey ?: return@LaunchedEffect
        if (!readyGeneration.matchesPresentation(currentReadyGeneration)) return@LaunchedEffect
        val entryIndex = entries.indexOfFirst {
            it is GridEntry.Cell && it.item.key == key
        }
        if (entryIndex >= 0) {
            val visible = gridState.layoutInfo.visibleItemsInfo
                .any { it.index == entryIndex && it.key == key }
            if (!visible) {
                val viewportH = gridState.layoutInfo.viewportSize.height
                gridState.scrollToItem(entryIndex, -(viewportH / 3))
            }
        }
        if (entryIndex >= 0 && readyGeneration.matchesPresentation(currentReadyGeneration)) {
            onReturnConsumed()
        }
    }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current

    // Ukuran decode thumbnail = lebar sel grid (dibucket ke kelipatan 64px
    // agar pinch ganti kolom tidak mengacak kunci cache berlebihan).
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    var measuredWidthPx by remember { mutableIntStateOf(0) }
    val containerWidthDp = if (measuredWidthPx > 0) measuredWidthPx / density.density
        else configuration.screenWidthDp.toFloat()
    val displayColumns = adaptiveGridColumns(columns, containerWidthDp.toInt())
    val horizontalPadDp = contentPadding.calculateStartPadding(layoutDirection).value +
        contentPadding.calculateEndPadding(layoutDirection).value
    val cellSizePx = remember(
        displayColumns, settings.thumbSpacingDp, containerWidthDp,
        density.density, horizontalPadDp,
    ) {
        val cellDp = (containerWidthDp - horizontalPadDp -
            settings.thumbSpacingDp * (displayColumns - 1)) / displayColumns
        (ceil(cellDp * density.density / 64f) * 64).toInt().coerceIn(128, 1024)
    }

    // Callback stabil untuk sel: lambda pemanggil berubah tiap recompose
    // (menangkap daftar item), trampoline ini tidak, sehingga GridCell
    // yang parameternya sama bisa di-skip Compose.
    val currentOnOpen by rememberUpdatedState(onOpen)
    val currentOnToggleSelect by rememberUpdatedState(onToggleSelect)
    val currentOnStartSelection by rememberUpdatedState(onStartSelection)
    val stableOnOpen: (MediaItem) -> Unit = remember(presentedGeneration) {
        { item ->
            if (presentedGeneration.matchesPresentation(currentReadyGeneration)) currentOnOpen(item)
        }
    }
    val stableOnToggleSelect: (MediaItem) -> Unit = remember(presentedGeneration) {
        { item ->
            if (presentedGeneration.matchesPresentation(currentReadyGeneration)) currentOnToggleSelect(item)
        }
    }
    val hold = remember { GridHold() }
    val stableOnHold: (MediaItem, Boolean) -> Unit = remember(presentedGeneration) {
        { item, wasSelecting ->
            if (presentedGeneration.matchesPresentation(currentReadyGeneration)) {
                hold.note(item.key, !wasSelecting)
                if (!wasSelecting) currentOnStartSelection(item)
            }
        }
    }
    LaunchedEffect(gridState, entries, readyGeneration, displayColumns, cellSizePx) {
        if (readyGeneration == null) return@LaunchedEffect
        val prefetched = LinkedHashSet<Int>()
        var previousFirst = -1
        var reversed = false
        snapshotFlow {
            val visible = gridState.layoutInfo.visibleItemsInfo
            visible.firstOrNull()?.index to visible.lastOrNull()?.index
        }.distinctUntilChanged().collectLatest { (first, last) ->
            if (first == null || last == null) return@collectLatest
            if (previousFirst >= 0 && first != previousFirst) reversed = first < previousFirst
            previousFirst = first
            // Cancel obsolete work during fast flings. Visible tiles load normally.
            delay(60)
            val limit = displayColumns.coerceAtMost(8)
            val window = if (reversed) maxOf(0, first - limit) until first
                else (last + 1) until minOf(entries.size, last + 1 + limit)
            val loader = SingletonImageLoader.get(context)
            val queue = window.mapNotNull { i ->
                val cell = entries.getOrNull(i) as? GridEntry.Cell
                if (cell == null || cell.item.isVideo || cell.item.isAnimated || cell.item.needsExternalDecoder ||
                    i in prefetched
                ) null else i to cell.item
            }
            for ((i, item) in queue) {
                val request = ImageRequest.Builder(context)
                    .data(item.uri)
                    .size(cellSizePx, cellSizePx)
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .memoryCacheKey(thumbMemoryCacheKey(item.uri, cellSizePx))
                    .diskCacheKey("thumb-${item.uri}")
                    .build()
                if (loader.execute(request) is SuccessResult) {
                    if (prefetched.size >= 128) prefetched.remove(prefetched.first())
                    prefetched += i
                }
            }
        }
    }

    val hitCell: (Offset) -> GridEntry.Cell? = hit@{ offset ->
        if (!readyGeneration.matchesPresentation(currentReadyGeneration)) return@hit null
        val layout = gridState.layoutInfo
        val y = offset.y + layout.viewportStartOffset
        layout.visibleItemsInfo.firstOrNull { info ->
            offset.x >= info.offset.x && offset.x < info.offset.x + info.size.width &&
                y >= info.offset.y && y < info.offset.y + info.size.height
        }?.let { info ->
            // The layout can still report the previous frame's indices after rows update.
            (entries.getOrNull(info.index) as? GridEntry.Cell)?.takeIf { it.item.key == info.key }
        }
    }
    var edgeDrag by remember { mutableStateOf<GridEdgeDrag?>(null) }
    val currentHitCell by rememberUpdatedState(hitCell)
    val currentDragSelect by rememberUpdatedState(onDragSelect)
    LaunchedEffect(gridState, readyGeneration, edgeDrag?.anchor) {
        if (readyGeneration == null || edgeDrag?.epoch !== readyGeneration) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val drag = edgeDrag ?: break
            if (!drag.epoch.matchesPresentation(currentReadyGeneration)) break
            if (gridState.scrollBy(drag.delta) == 0f) continue
            if (!drag.epoch.matchesPresentation(currentReadyGeneration)) break
            val target = currentHitCell(drag.position)?.flatIndex ?: continue
            if (target != hold.lastTarget) {
                hold.lastTarget = target
                currentDragSelect(drag.anchor, target, false, drag.forceAdd)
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
        flatIndexAt = { hitCell(it)?.flatIndex },
        keyAt = { hitCell(it)?.item?.key },
        hold = hold,
        gestureEpoch = readyGeneration,
        onDragEdge = { edgeDrag = it },
    )

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(displayColumns),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { measuredWidthPx = it.width }
                .then(gestureModifier),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(settings.thumbSpacingDp.dp),
            verticalArrangement = Arrangement.spacedBy(settings.thumbSpacingDp.dp),
        ) {
            items(
                entries,
                key = { entry ->
                    when (entry) {
                        is GridEntry.Header -> "header-${entry.beforeKey}"
                        is GridEntry.Cell -> entry.item.key
                    }
                },
                span = { entry ->
                    if (entry is GridEntry.Header) GridItemSpan(maxLineSpan)
                    else GridItemSpan(1)
                },
                contentType = { entry ->
                    if (entry is GridEntry.Header) "header" else "cell"
                },
            ) { entry ->
                when (entry) {
                    is GridEntry.Header -> Text(
                        entry.label,
                        Modifier
                            .animateItem()
                            .semantics { heading() }
                            .padding(start = 14.dp, top = 20.dp, bottom = 8.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    is GridEntry.Cell -> GridCell(
                        modifier = Modifier.animateItem(),
                        item = entry.item,
                        stackCount = stackCounts[entry.item.key] ?: 1,
                        isSelected = entry.item.key in selected,
                        isFavorite = settings.badgeFavorite &&
                            entry.item.key in favorites,
                        selectionMode = selectionMode,
                        interactionEnabled = readyGeneration != null && entry.item.key !in collectionAdded,
                        alreadyInCollection = entry.item.key in collectionAdded,
                        fromLinkedAlbum = entry.item.key in collectionLinked,
                        settings = settings,
                        cellSizePx = cellSizePx,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        onOpen = stableOnOpen,
                        onToggleSelect = stableOnToggleSelect,
                        onStartSelection = stableOnHold,
                    )
                }
            }
        }

        if (!selectionMode && readyGeneration != null && entries.size > 60) {
            FastScrollHandle(
                gridState = gridState,
                entries = entries,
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
    }
}

/**
 * Satu sel grid. Parameter semuanya stabil/primitif (MediaItem @Immutable,
 * boolean, settings data class) sehingga Compose melewati recompose sel
 * yang tidak berubah — mis. saat seleksi bergeser atau item baru masuk.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridCell(
    modifier: Modifier,
    item: MediaItem,
    stackCount: Int,
    isSelected: Boolean,
    isFavorite: Boolean,
    selectionMode: Boolean,
    interactionEnabled: Boolean,
    alreadyInCollection: Boolean,
    fromLinkedAlbum: Boolean,
    settings: RayaSettings,
    cellSizePx: Int,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onOpen: (MediaItem) -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onStartSelection: (MediaItem, Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val motionMode = LocalMotionMode.current
    val inset by animateDpAsState(
        if (isSelected) 10.dp else 0.dp,
        animationSpec = when (motionMode) {
            MotionMode.Mati -> snap()
            MotionMode.Ringan -> tween(90)
            MotionMode.Penuh -> tween(220)
        },
        label = "selectInset",
    )
    Box(
        modifier
            .aspectRatio(
                if (settings.gridLayout == GridLayoutMode.Mosaic) {
                    when ((item.id % 5).toInt()) {
                        0 -> 0.75f
                        1 -> 1.25f
                        else -> 1f
                    }
                } else {
                    1f
                },
            )
            .semantics {
                role = Role.Button
                this.selected = isSelected
                contentDescription = item.name +
                    (if (stackCount > 1 && !selectionMode) {
                        t(", $stackCount burst photos", ", $stackCount foto beruntun")
                    } else "") + when {
                        isSelected -> t(", selected", ", terpilih")
                        alreadyInCollection -> t(", already added", ", sudah ditambahkan")
                        fromLinkedAlbum -> t(", included through an album", ", masuk lewat album")
                        else -> ""
                    }
            }
            .combinedClickable(
                enabled = interactionEnabled,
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
                onLongClick = {
                    if (settings.haptics) {
                        haptics.performHapticFeedback(hapticType(settings.hapticIntensity, longPress = true))
                    }
                    onStartSelection(item, selectionMode)
                },
            ),
    ) {
        val sharedModifier =
            if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                with(sharedTransitionScope) {
                    Modifier.sharedBounds(
                        rememberSharedContentState(key = "media-${item.key}"),
                        animatedVisibilityScope = animatedVisibilityScope,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        // ScaleToBounds: konten diskalakan ke bounds,
                        // bukan di-remeasure (Crop grid vs Fit viewer
                        // dulu melompat di tengah morph).
                        resizeMode = SharedTransitionScope.ResizeMode
                            .scaleToBounds(),
                        boundsTransform = { _, _ ->
                            androidx.compose.animation.core.spring(
                                dampingRatio = 0.9f,
                                stiffness = androidx.compose.animation.core
                                    .Spring.StiffnessMediumLow,
                            )
                        },
                    )
                }
            } else {
                Modifier
            }
        MediaThumb(
            item = item,
            modifier = Modifier
                .fillMaxSize()
                .padding(inset)
                .clip(
                    RoundedCornerShape(
                        if (isSelected) 14.dp else settings.thumbCornerDp.dp,
                    ),
                )
                .then(sharedModifier),
            cornerRadius = if (isSelected) 14 else settings.thumbCornerDp,
            showDurationBadge = settings.badgeDuration,
            showFormatBadge = settings.badgeFormat,
            sizePx = cellSizePx,
            animateGif = settings.gifAutoplay,
        )
        if (!selectionMode && (settings.badgeGps || settings.badgeAi)) {
            val context = LocalContext.current
            val flags by produceState(BadgeFlags(), item.key, item.sizeBytes) {
                value = scanBadgeFlags(context, item)
            }
            val showGps = settings.badgeGps && flags.gps
            val showAi = settings.badgeAi && flags.ai
            if (showGps || showAi) {
                // Pill kecil translusen di kiri atas: AI dengan nama
                // sumbernya, GPS ikon saja. Dulu lingkaran merah besar
                // mendominasi tiap thumbnail.
                androidx.compose.foundation.layout.Row(
                    Modifier.align(Alignment.TopStart).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showAi) {
                        Text(
                            "AI",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                            color = Color.White,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                    if (showGps) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.58f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            RayaIcon(
                                R.drawable.ic_location_on,
                                contentDescription = t("Has GPS location", "Ada lokasi GPS"),
                                modifier = Modifier.size(10.dp),
                                tint = Color(0xFFFFB4A2),
                            )
                        }
                    }
                }
            }
        }
        if (stackCount > 1 && !selectionMode) {
            Text(
                "×$stackCount",
                Modifier.align(Alignment.BottomStart).padding(4.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        if (isFavorite && !selectionMode) {
            RayaIcon(
                R.drawable.ic_favorite,
                contentDescription = t("Favorites", "Favorit"),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(16.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
        if (selectionMode) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(23.dp)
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

internal class GridHold {
    var lastTarget: Int? = null
    private var downKey: String? = null
    var key: String? = null
        private set
    var forceAdd = false
        private set

    fun begin(itemKey: String?) {
        downKey = itemKey
        lastTarget = null
        key = null
        forceAdd = false
    }

    fun note(itemKey: String, add: Boolean) {
        if (itemKey != downKey) return
        key = itemKey
        forceAdd = add
    }
}

internal data class GridEdgeDrag(
    val anchor: Int, val position: Offset, val delta: Float, val forceAdd: Boolean, val epoch: Any?,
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
    keyAt: ((Offset) -> String?)? = null,
    hold: GridHold? = null,
    gestureEpoch: Any? = null,
    onDragEdge: ((GridEdgeDrag?) -> Unit)? = null,
): Modifier {
    val currentColumns by rememberUpdatedState(columns)
    val currentOnColumnsChange by rememberUpdatedState(onColumnsChange)
    val currentOnPinchStep by rememberUpdatedState(onPinchStep)
    val currentOnDragSelect by rememberUpdatedState(onDragSelect)
    val currentFlatIndexAt by rememberUpdatedState(flatIndexAt)
    val currentKeyAt by rememberUpdatedState(keyAt)
    val currentOnDragEdge by rememberUpdatedState(onDragEdge)
    return Modifier.pointerInput(hold, gestureEpoch) {
        try {
            awaitPointerEventScope {
                var downId: PointerId? = null
                var start = Offset.Zero
                var anchor: Int? = null
                var startingKey: String? = null
                var dragging = false
                var pinchDistance: Float? = null
                var pinchColumns = currentColumns
                var pinchLastSent = currentColumns
                var pinchUntilAllUp = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.size >= 2) {
                        val distance = (pressed[0].position - pressed[1].position).getDistance()
                        val initialDistance = pinchDistance
                        if (initialDistance == null) {
                            currentOnDragEdge?.invoke(null)
                            pinchDistance = distance
                            pinchColumns = currentColumns
                            pinchLastSent = currentColumns
                            pinchUntilAllUp = true
                        } else if (initialDistance > 0f) {
                            val target = pinchTargetColumns(
                                pinchColumns, distance / initialDistance, minColumns, maxColumns,
                            )
                            if (target != pinchLastSent) {
                                pinchLastSent = target
                                currentOnColumnsChange(target)
                                currentOnPinchStep()
                            }
                        }
                        pressed.forEach { it.consume() }
                        continue
                    }
                    if (pressed.isEmpty()) {
                        if (dragging || pinchUntilAllUp) event.changes.forEach { it.consume() }
                        currentOnDragEdge?.invoke(null)
                        downId = null
                        anchor = null
                        startingKey = null
                        dragging = false
                        pinchDistance = null
                        pinchUntilAllUp = false
                        hold?.begin(null)
                        continue
                    }
                    val change = pressed.single()
                    if (pinchUntilAllUp) {
                        change.consume()
                        continue
                    }
                    if (downId != change.id) {
                        if (change.previousPressed) continue
                        downId = change.id
                        start = change.position
                        anchor = currentFlatIndexAt?.invoke(start)
                        startingKey = currentKeyAt?.invoke(start)
                        dragging = false
                        hold?.begin(startingKey)
                        continue
                    }
                    val from = anchor ?: continue
                    val armed = hold != null && hold.key != null && hold.key == startingKey
                    if (!armed ||
                        !dragging && (change.position - start).getDistance() <=
                            viewConfiguration.touchSlop
                    ) continue

                    change.consume()
                    val activeHold = hold ?: continue
                    val forceAdd = activeHold.forceAdd
                    val target = currentFlatIndexAt?.invoke(change.position) ?: activeHold.lastTarget ?: from
                    if (target != activeHold.lastTarget) {
                        currentOnDragSelect?.invoke(from, target, !dragging, forceAdd)
                        activeHold.lastTarget = target
                    }
                    dragging = true
                    val edge = minOf(56.dp.toPx(), size.height / 4f)
                    val guard = 12.dp.toPx()
                    val delta = when {
                        change.position.y < edge -> -18.dp.toPx()
                        change.position.y > size.height - edge -> 18.dp.toPx()
                        else -> 0f
                    }
                    currentOnDragEdge?.invoke(if (delta == 0f) null else GridEdgeDrag(
                        from,
                        Offset(change.position.x, change.position.y.coerceIn(guard, maxOf(guard, size.height - guard))),
                        delta,
                        forceAdd,
                        gestureEpoch,
                    ))
                }
            }
        } finally {
            hold?.begin(null)
            currentOnDragEdge?.invoke(null)
        }
    }
}

@Composable
private fun FastScrollHandle(
    gridState: LazyGridState,
    entries: List<GridEntry>,
    onScrub: (entryIndex: Int) -> Unit,
    onMonthChange: () -> Unit = {},
) {
    val density = LocalDensity.current
    val currentOnScrub by rememberUpdatedState(onScrub)
    val thumbHeight = 56.dp
    val thumbHeightPx = with(density) { thumbHeight.toPx() }
    var dragging by remember { mutableStateOf(false) }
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
    val scrollFraction by remember(gridState, entries.size) {
        derivedStateOf {
            val maxFirst = (gridState.layoutInfo.totalItemsCount -
                gridState.layoutInfo.visibleItemsInfo.count { it.index >= gridState.firstVisibleItemIndex })
                .coerceAtLeast(1)
            (gridState.firstVisibleItemIndex.toFloat() / maxFirst).coerceIn(0f, 1f)
        }
    }
    val fraction = if (dragging) dragFraction else scrollFraction
    val trackPx = (containerHeightPx - thumbHeightPx).coerceAtLeast(0f)
    val label = if (!dragging) "" else remember(fraction, entries) {
        val index = scrubTargetIndex(fraction, entries.size)
        val cell = (entries.getOrNull(index) as? GridEntry.Cell)
            ?: (entries.getOrNull(index + 1) as? GridEntry.Cell)
        cell?.item?.let { monthLabel(it.sortTimeMs) }.orEmpty()
    }
    var lastLabel by remember { mutableStateOf("") }
    LaunchedEffect(label, dragging) {
        if (dragging && label.isNotEmpty() && lastLabel.isNotEmpty() && label != lastLabel) {
            onMonthChange()
        }
        lastLabel = label
    }
    AnimatedVisibility(
        visible = (dragging || scrolling || keepVisible) && entries.size > 1,
        enter = fadeIn(),
        exit = fadeOut(),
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
                            IntOffset((-48).dp.roundToPx(), (fraction * trackPx).roundToInt())
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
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
                            currentOnScrub(scrubTargetIndex(progress, entries.size))
                            true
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
                        .width(5.dp)
                        .height(thumbHeight)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            MaterialTheme.colorScheme.onSurface.copy(
                                alpha = if (dragging) 0.55f else 0.28f,
                            ),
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
