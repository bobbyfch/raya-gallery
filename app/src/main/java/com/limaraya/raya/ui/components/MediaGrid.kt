package com.limaraya.raya.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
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
import com.limaraya.raya.data.localDayBucket
import com.limaraya.raya.data.monthLabel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

private sealed interface GridEntry {
    data class Header(val label: String) : GridEntry
    data class Cell(val item: MediaItem, val flatIndex: Int) : GridEntry
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGrid(
    items: List<MediaItem>,
    columns: Int,
    grouped: Boolean,
    onColumnsChange: (Int) -> Unit,
    favorites: Set<String>,
    selected: Set<String>,
    selectionMode: Boolean,
    onOpen: (MediaItem) -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onStartSelection: (MediaItem) -> Unit,
    onDragSelect: (anchorFlatIndex: Int, currentFlatIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    contentPadding: PaddingValues = PaddingValues(2.dp),
    settings: RayaSettings = RayaSettings(),
    emptyContent: @Composable () -> Unit,
) {
    if (items.isEmpty()) {
        emptyContent()
        return
    }
    val entries = remember(items, grouped, settings.dateHeader, settings.groupByMonthPinchOut, columns) {
        val out = ArrayList<GridEntry>(items.size + 16)
        var lastLabel: String? = null
        var lastDayBucket = Long.MIN_VALUE
        items.forEachIndexed { index, item ->
            if (grouped && settings.dateHeader != DateHeaderStyle.Sembunyi) {
                // Label hanya dihitung saat hari berganti, bukan per item
                // (sebelumnya dayLabel() membuat Calendar+formatter ribuan
                // kali untuk membangun daftar ini).
                val bucket = localDayBucket(item.sortTimeMs)
                if (bucket != lastDayBucket) {
                    lastDayBucket = bucket
                    val label = when {
                        settings.groupByMonthPinchOut && columns <= 2 ->
                            monthLabel(item.sortTimeMs)
                        settings.dateHeader == DateHeaderStyle.Ringkas ->
                            monthLabel(item.sortTimeMs)
                        else -> dayLabel(item.sortTimeMs)
                    }
                    if (label != lastLabel) {
                        out += GridEntry.Header(label)
                        lastLabel = label
                    }
                }
            }
            out += GridEntry.Cell(item, index)
        }
        out
    }
    val gridState = rememberLazyGridState()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Ukuran decode thumbnail = lebar sel grid (dibucket ke kelipatan 64px
    // agar pinch ganti kolom tidak mengacak kunci cache berlebihan).
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val horizontalPadDp = contentPadding.calculateStartPadding(layoutDirection).value +
        contentPadding.calculateEndPadding(layoutDirection).value
    val cellSizePx = remember(
        columns, settings.thumbSpacingDp, configuration.screenWidthDp,
        density.density, horizontalPadDp,
    ) {
        val cellDp = (configuration.screenWidthDp - horizontalPadDp -
            settings.thumbSpacingDp * (columns - 1)) / columns
        (ceil(cellDp * density.density / 64f) * 64).toInt().coerceIn(128, 1024)
    }

    // Callback stabil untuk sel: lambda pemanggil berubah tiap recompose
    // (menangkap daftar item), trampoline ini tidak, sehingga GridCell
    // yang parameternya sama bisa di-skip Compose.
    val currentOnOpen by rememberUpdatedState(onOpen)
    val currentOnToggleSelect by rememberUpdatedState(onToggleSelect)
    val currentOnStartSelection by rememberUpdatedState(onStartSelection)
    val stableOnOpen = remember { { item: MediaItem -> currentOnOpen(item) } }
    val stableOnToggleSelect = remember { { item: MediaItem -> currentOnToggleSelect(item) } }
    val stableOnStartSelection = remember { { item: MediaItem -> currentOnStartSelection(item) } }

    // Prefetch thumbnail beberapa baris sesudah area terlihat, pada ukuran
    // decode yang sama persis dengan sel (kunci cache sama). Sebelumnya:
    // 36 request TANPA ukuran (decode resolusi asli!) dan entries.drop()
    // menyalin ribuan entri pada tiap emisi scroll.
    LaunchedEffect(gridState, columns, entries, cellSizePx) {
        var prefetchedThrough = -1
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (lastVisible == null) return@collect
                val end = minOf(entries.size, lastVisible + 1 + columns * 4)
                if (end - 1 <= prefetchedThrough) return@collect
                val start = if (prefetchedThrough >= lastVisible) {
                    prefetchedThrough + 1
                } else {
                    lastVisible + 1
                }
                val loader = SingletonImageLoader.get(context)
                for (i in start until end) {
                    val entry = entries[i]
                    if (entry is GridEntry.Cell) {
                        loader.enqueue(
                            ImageRequest.Builder(context)
                                .data(entry.item.uri)
                                .size(cellSizePx, cellSizePx)
                                .scale(Scale.FILL)
                                .precision(Precision.INEXACT)
                                .memoryCacheKey(
                                    thumbMemoryCacheKey(entry.item.uri, cellSizePx),
                                )
                                .diskCacheKey("thumb-${entry.item.uri}")
                                .build(),
                        )
                    }
                }
                prefetchedThrough = end - 1
            }
    }

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .pinchColumns(columns, onColumnsChange) {
                    if (settings.haptics) {
                        haptics.performHapticFeedback(hapticType(settings.hapticIntensity, longPress = false))
                    }
                },
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(settings.thumbSpacingDp.dp),
            verticalArrangement = Arrangement.spacedBy(settings.thumbSpacingDp.dp),
            userScrollEnabled = !selectionMode,
        ) {
            items(
                entries,
                key = { entry ->
                    when (entry) {
                        is GridEntry.Header -> "header-${entry.label}"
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
                            .padding(start = 14.dp, top = 20.dp, bottom = 8.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    is GridEntry.Cell -> GridCell(
                        modifier = Modifier.animateItem(),
                        item = entry.item,
                        isSelected = entry.item.key in selected,
                        isFavorite = settings.badgeFavorite &&
                            entry.item.key in favorites,
                        selectionMode = selectionMode,
                        settings = settings,
                        cellSizePx = cellSizePx,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        onOpen = stableOnOpen,
                        onToggleSelect = stableOnToggleSelect,
                        onStartSelection = stableOnStartSelection,
                    )
                }
            }
        }

        if (selectionMode) {
            DragSelectOverlay(
                gridState = gridState,
                entries = entries,
                onDragSelect = onDragSelect,
            )
        }

        if (!selectionMode && entries.size > 60) {
            FastScrollHandle(
                gridState = gridState,
                entries = entries,
                items = items,
                onScrub = { targetIndex ->
                    scope.launch { gridState.scrollToItem(targetIndex) }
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
    isSelected: Boolean,
    isFavorite: Boolean,
    selectionMode: Boolean,
    settings: RayaSettings,
    cellSizePx: Int,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onOpen: (MediaItem) -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onStartSelection: (MediaItem) -> Unit,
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
                    if (isSelected) ", terpilih" else ""
            }
            .combinedClickable(
                onClick = {
                    if (selectionMode) onToggleSelect(item)
                    else onOpen(item)
                },
                onLongClick = {
                    if (settings.haptics) {
                        haptics.performHapticFeedback(hapticType(settings.hapticIntensity, longPress = true))
                    }
                    if (!selectionMode) onStartSelection(item)
                    else onToggleSelect(item)
                },
            ),
    ) {
        val sharedModifier =
            if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                with(sharedTransitionScope) {
                    Modifier.sharedElement(
                        rememberSharedContentState(key = "media-${item.key}"),
                        animatedVisibilityScope = animatedVisibilityScope,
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
        )
        if (!selectionMode && (settings.badgeGps || settings.badgeAi)) {
            val context = LocalContext.current
            val flags by produceState(BadgeFlags(), item.key, item.sizeBytes) {
                value = scanBadgeFlags(context, item)
            }
            val showGps = settings.badgeGps && flags.gps
            val showAi = settings.badgeAi && flags.ai
            if (showGps || showAi) {
                androidx.compose.foundation.layout.Row(
                    Modifier.align(Alignment.TopStart).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (showGps) {
                        Box(
                            Modifier.size(18.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                            contentAlignment = Alignment.Center,
                        ) {
                            RayaIcon(
                                R.drawable.ic_location_on,
                                contentDescription = "Ada lokasi GPS",
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onError,
                            )
                        }
                    }
                    if (showAi) {
                        Box(
                            Modifier.size(18.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                            contentAlignment = Alignment.Center,
                        ) {
                            RayaIcon(
                                R.drawable.ic_shield,
                                contentDescription = "Berlabel AI/C2PA",
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onError,
                            )
                        }
                    }
                }
            }
        }
        if (isFavorite && !selectionMode) {
            RayaIcon(
                R.drawable.ic_favorite,
                contentDescription = "Favorit",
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
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    RayaIcon(
                        R.drawable.ic_check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

/** Sapu jari saat mode seleksi: memilih rentang dari titik awal ke posisi jari. */
@Composable
private fun DragSelectOverlay(
    gridState: LazyGridState,
    entries: List<GridEntry>,
    onDragSelect: (anchorFlatIndex: Int, currentFlatIndex: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var anchor by remember { mutableStateOf<Int?>(null) }
    // Selalu pakai callback terbaru (daftar item bisa berganti saat reload);
    // pointerInput tidak di-restart hanya karena lambda berubah.
    val currentOnDragSelect by rememberUpdatedState(onDragSelect)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(entries) {
                fun flatIndexAt(offset: Offset): Int? {
                    val info = gridState.layoutInfo.visibleItemsInfo.firstOrNull { itemInfo ->
                        offset.x >= itemInfo.offset.x &&
                            offset.x < itemInfo.offset.x + itemInfo.size.width &&
                            offset.y >= itemInfo.offset.y &&
                            offset.y < itemInfo.offset.y + itemInfo.size.height
                    } ?: return null
                    return (entries.getOrNull(info.index) as? GridEntry.Cell)?.flatIndex
                }
                detectDragGestures(
                    onDragStart = { offset ->
                        anchor = flatIndexAt(offset)
                        anchor?.let { currentOnDragSelect(it, it) }
                    },
                    onDragEnd = { anchor = null },
                    onDragCancel = { anchor = null },
                    onDrag = { change, _ ->
                        change.consume()
                        val a = anchor ?: return@detectDragGestures
                        flatIndexAt(change.position)?.let { current ->
                            currentOnDragSelect(a, current)
                        }
                        // Auto-scroll di tepi atas/bawah.
                        val edge = 90f
                        when {
                            change.position.y < edge ->
                                scope.launch { gridState.scrollByCompat(-28f) }
                            change.position.y > size.height - edge ->
                                scope.launch { gridState.scrollByCompat(28f) }
                        }
                    },
                )
            },
    )
}

private suspend fun LazyGridState.scrollByCompat(delta: Float) {
    // scrollBy dari foundation gesture; dibungkus agar impor jelas.
    scrollBy(delta)
}

@Composable
private fun FastScrollHandle(
    gridState: LazyGridState,
    entries: List<GridEntry>,
    items: List<MediaItem>,
    onScrub: (entryIndex: Int) -> Unit,
) {
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(0f) }
    val scrolling by remember {
        derivedStateOf { gridState.isScrollInProgress }
    }
    val label = remember(fraction, items) {
        if (items.isEmpty()) ""
        else monthLabel(items[(fraction * (items.size - 1)).roundToInt()
            .coerceIn(0, items.size - 1)].sortTimeMs)
    }
    AnimatedVisibility(
        visible = dragging || scrolling,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize()) {
            if (dragging && label.isNotEmpty()) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset {
                            IntOffset(
                                x = with(density) { (-44).dp.roundToPx() },
                                y = (fraction * 600).roundToInt(),
                            )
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
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(30.dp)
                    .pointerInput(entries) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                dragging = true
                                fraction = (offset.y / size.height).coerceIn(0f, 1f)
                                onScrub((fraction * (entries.size - 1)).roundToInt())
                            },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                            onDrag = { change, _ ->
                                change.consume()
                                fraction = (change.position.y / size.height)
                                    .coerceIn(0f, 1f)
                                onScrub((fraction * (entries.size - 1)).roundToInt())
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .width(5.dp)
                        .fillMaxHeight(0.55f)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                        ),
                )
            }
        }
    }
}

/** Pinch dua jari mengubah kolom grid; scroll satu jari tidak terganggu. */
private fun Modifier.pinchColumns(
    columns: Int,
    onColumnsChange: (Int) -> Unit,
    onStep: () -> Unit,
): Modifier = pointerInput(columns) {
    var lastDistance = 0f
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val a = pressed[0].position
                val b = pressed[1].position
                val distance = hypot(a.x - b.x, a.y - b.y)
                if (lastDistance > 0f) {
                    val ratio = distance / lastDistance
                    when {
                        ratio > 1.28f && columns > 2 -> {
                            onColumnsChange(columns - 1)
                            onStep()
                            lastDistance = distance
                        }
                        ratio < 0.78f && columns < 6 -> {
                            onColumnsChange(columns + 1)
                            onStep()
                            lastDistance = distance
                        }
                    }
                } else {
                    lastDistance = distance
                }
                pressed.forEach { it.consume() }
            } else {
                lastDistance = 0f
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
