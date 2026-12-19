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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.limaraya.raya.data.pinchTargetColumns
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
    onDragSelect: (anchorFlatIndex: Int, currentFlatIndex: Int, isStart: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    contentPadding: PaddingValues = PaddingValues(2.dp),
    settings: RayaSettings = RayaSettings(),
    /** Item tujuan kembali dari viewer; grid scroll ke sana sebelum morph. */
    returnKey: String? = null,
    onReturnConsumed: () -> Unit = {},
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
    // Kembali dari viewer: pastikan thumbnail item yang terakhir dibuka
    // terkomposisi (scroll snap bila di luar layar) SEBELUM morph
    // shared-element berjalan. Dulu grid diam di posisi lama; sesudah
    // swipe foto di viewer, target morph tidak ada dan foto hilang di
    // tengah jalan lalu grid muncul melompat (glitch back laporan Bobby).
    LaunchedEffect(returnKey, entries) {
        val key = returnKey ?: return@LaunchedEffect
        val entryIndex = entries.indexOfFirst {
            it is GridEntry.Cell && it.item.key == key
        }
        if (entryIndex >= 0) {
            val visible = gridState.layoutInfo.visibleItemsInfo
                .any { it.index == entryIndex }
            if (!visible) {
                val viewportH = gridState.layoutInfo.viewportSize.height
                gridState.scrollToItem(entryIndex, -(viewportH / 3))
            }
        }
        onReturnConsumed()
    }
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

    // Satu lapisan gesture untuk grid: pinch kolom + drag-select.
    // Dulu drag-select adalah overlay full-screen DI ATAS sel sehingga
    // tap satu-satu dalam mode seleksi tidak pernah sampai ke sel
    // (bug laporan Bobby), dan pinch berebut event dengan scroll.
    val gestureModifier = rememberGridGestureModifier(
        columns = columns,
        minColumns = 2,
        maxColumns = 6,
        selectionMode = selectionMode,
        onColumnsChange = onColumnsChange,
        onPinchStep = {
            if (settings.haptics) {
                haptics.performHapticFeedback(
                    hapticType(settings.hapticIntensity, longPress = false),
                )
            }
        },
        onDragSelect = onDragSelect,
        flatIndexAt = { offset ->
            val info = gridState.layoutInfo.visibleItemsInfo.firstOrNull { itemInfo ->
                offset.x >= itemInfo.offset.x &&
                    offset.x < itemInfo.offset.x + itemInfo.size.width &&
                    offset.y >= itemInfo.offset.y &&
                    offset.y < itemInfo.offset.y + itemInfo.size.height
            }
            info?.let {
                (entries.getOrNull(it.index) as? GridEntry.Cell)?.flatIndex
            }
        },
        onDragEdge = { delta ->
            scope.launch { gridState.scrollBy(delta) }
        },
    )

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .then(gestureModifier),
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

        if (!selectionMode && entries.size > 60) {
            FastScrollHandle(
                gridState = gridState,
                entries = entries,
                items = items,
                onScrub = { targetIndex ->
                    scope.launch { gridState.scrollToItem(targetIndex) }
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
                    if (isSelected) t(", selected", ", terpilih") else ""
            }
            .combinedClickable(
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
                    if (!selectionMode) onStartSelection(item)
                    else onToggleSelect(item)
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
                        // Tinggi tetap 18dp di semua kolom: pill tidak
                        // pernah membengkak jadi lingkaran besar seperti
                        // screenshot Bobby, teks panjang dipotong elipsis.
                        Row(
                            Modifier
                                .height(18.dp)
                                .widthIn(max = 92.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            RayaIcon(
                                R.drawable.ic_auto_awesome,
                                contentDescription = null,
                                modifier = Modifier.size(10.dp),
                                tint = Color.White,
                            )
                            Text(
                                if (flags.aiName != null && flags.aiName != "AI") {
                                    "AI · ${flags.aiName}"
                                } else {
                                    "AI"
                                },
                                color = Color.White,
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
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

/**
 * Lapisan gesture grid (pinch kolom + drag-select) sebagai modifier pada
 * grid itu sendiri, dibaca di [PointerEventPass.Initial]:
 *
 * - Dua jari: pinch mengubah kolom dan event di-consume sebelum scroll
 *   atau sel sempat bereaksi, jadi pinch tidak ikut menggeser grid.
 * - Satu jari dalam mode seleksi: drag-select baru mulai sesudah jari
 *   melewati touch slop. Tap satu-satu di bawah slop tidak di-consume
 *   sama sekali, jadi klik sel (toggle) selalu sampai. Long-press lalu
 *   langsung menyapu tanpa angkat jari juga jalan: mode seleksi menyala
 *   di tengah gesture yang sama, sapuan berikutnya jadi drag-select
 *   dengan anchor sel yang di-long-press.
 * - Satu jari di luar mode seleksi: tidak pernah di-consume, scroll,
 *   tap, dan long-press sel berjalan seperti biasa.
 *
 * Semua nilai dibaca lewat rememberUpdatedState: pointerInput tidak
 * di-restart saat kolom/mode seleksi/daftar item berubah di tengah
 * gesture (restart di tengah pinch/sapuan adalah sumber lompatan).
 */
@Composable
internal fun rememberGridGestureModifier(
    columns: Int,
    minColumns: Int,
    maxColumns: Int,
    selectionMode: Boolean,
    onColumnsChange: (Int) -> Unit,
    onPinchStep: () -> Unit,
    onDragSelect: ((anchorFlatIndex: Int, currentFlatIndex: Int, isStart: Boolean) -> Unit)?,
    flatIndexAt: ((Offset) -> Int?)?,
    onDragEdge: ((Float) -> Unit)? = null,
): Modifier {
    val currentColumns by rememberUpdatedState(columns)
    val currentSelectionMode by rememberUpdatedState(selectionMode)
    val currentOnColumnsChange by rememberUpdatedState(onColumnsChange)
    val currentOnPinchStep by rememberUpdatedState(onPinchStep)
    val currentOnDragSelect by rememberUpdatedState(onDragSelect)
    val currentFlatIndexAt by rememberUpdatedState(flatIndexAt)
    val currentOnDragEdge by rememberUpdatedState(onDragEdge)
    return Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            var downId: PointerId? = null
            var downPos: Offset? = null
            var dragAnchor: Int? = null
            var dragSelecting = false
            var pinching = false
            var pinchStartDistance = 0f
            var pinchStartColumns = currentColumns
            var pinchLastSent = currentColumns
            // Sesudah pinch, jari yang tersisa tidak boleh tiba-tiba
            // memulai drag-select; tunggu semua jari terangkat.
            var suppressDragUntilUp = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                when {
                    pressed.size >= 2 -> {
                        val distance = hypot(
                            pressed[0].position.x - pressed[1].position.x,
                            pressed[0].position.y - pressed[1].position.y,
                        )
                        if (!pinching) {
                            pinching = true
                            pinchStartDistance = distance
                            pinchStartColumns = currentColumns
                            pinchLastSent = currentColumns
                            dragSelecting = false
                            dragAnchor = null
                            suppressDragUntilUp = true
                        } else if (pinchStartDistance > 0f) {
                            val target = pinchTargetColumns(
                                startColumns = pinchStartColumns,
                                pinchScale = distance / pinchStartDistance,
                                minColumns = minColumns,
                                maxColumns = maxColumns,
                            )
                            if (target != pinchLastSent) {
                                pinchLastSent = target
                                currentOnColumnsChange(target)
                                currentOnPinchStep()
                            }
                        }
                        pressed.forEach { it.consume() }
                    }
                    pressed.size == 1 -> {
                        val change = pressed[0]
                        if (pinching) {
                            pinching = false
                            pinchStartDistance = 0f
                        }
                        if (downId != change.id) {
                            downId = change.id
                            downPos = change.position
                            dragSelecting = false
                            dragAnchor = null
                        }
                        val start = downPos
                        val dragSelect = currentOnDragSelect
                        val indexAt = currentFlatIndexAt
                        if (!suppressDragUntilUp && currentSelectionMode &&
                            dragSelect != null && indexAt != null && start != null
                        ) {
                            if (!dragSelecting &&
                                (change.position - start).getDistance() >
                                viewConfiguration.touchSlop
                            ) {
                                val anchor = indexAt(start)
                                if (anchor != null) {
                                    dragSelecting = true
                                    dragAnchor = anchor
                                    dragSelect(
                                        anchor,
                                        indexAt(change.position) ?: anchor,
                                        true,
                                    )
                                }
                            } else if (dragSelecting) {
                                val anchor = dragAnchor
                                if (anchor != null) {
                                    indexAt(change.position)?.let { current ->
                                        dragSelect(anchor, current, false)
                                    }
                                }
                            }
                            if (dragSelecting) {
                                change.consume()
                                // Auto-scroll di tepi atas/bawah grid.
                                val edge = 90f
                                when {
                                    change.position.y < edge ->
                                        currentOnDragEdge?.invoke(-28f)
                                    change.position.y > size.height - edge ->
                                        currentOnDragEdge?.invoke(28f)
                                }
                            }
                        }
                    }
                    else -> {
                        pinching = false
                        pinchStartDistance = 0f
                        downId = null
                        downPos = null
                        dragSelecting = false
                        dragAnchor = null
                        suppressDragUntilUp = false
                    }
                }
            }
        }
    }
}

/**
 * Scrubber fast-scroll di tepi kanan. Thumb mengikuti posisi scroll
 * saat tidak diseret; label bulan mengikuti jari pada tinggi layar
 * sebenarnya (dulu offset label tetap 600px, meleset di layar tinggi).
 */
@Composable
private fun FastScrollHandle(
    gridState: LazyGridState,
    entries: List<GridEntry>,
    items: List<MediaItem>,
    onScrub: (entryIndex: Int) -> Unit,
    onMonthChange: () -> Unit = {},
) {
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    val scrolling by remember {
        derivedStateOf { gridState.isScrollInProgress }
    }
    val scrollFraction by remember(entries.size) {
        derivedStateOf {
            if (entries.size <= 1) {
                0f
            } else {
                (gridState.firstVisibleItemIndex.toFloat() /
                    (entries.size - 1)).coerceIn(0f, 1f)
            }
        }
    }
    val fraction = if (dragging) dragFraction else scrollFraction
    val label = remember(fraction, items) {
        if (items.isEmpty()) ""
        else monthLabel(items[(fraction * (items.size - 1)).roundToInt()
            .coerceIn(0, items.size - 1)].sortTimeMs)
    }
    // Tick haptic halus tiap label bulan berganti saat scrub.
    var lastLabel by remember { mutableStateOf("") }
    LaunchedEffect(label, dragging) {
        if (dragging && label.isNotEmpty() && lastLabel.isNotEmpty() &&
            label != lastLabel
        ) {
            onMonthChange()
        }
        lastLabel = label
    }
    AnimatedVisibility(
        visible = dragging || scrolling,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { containerHeightPx = it.height.toFloat() },
        ) {
            if (dragging && label.isNotEmpty()) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset {
                            IntOffset(
                                x = with(density) { (-44).dp.roundToPx() },
                                y = (fraction *
                                    (containerHeightPx -
                                        with(density) { 48.dp.toPx() }))
                                    .roundToInt().coerceAtLeast(0),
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
                                dragFraction =
                                    (offset.y / size.height).coerceIn(0f, 1f)
                                onScrub(
                                    (dragFraction * (entries.size - 1))
                                        .roundToInt(),
                                )
                            },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                            onDrag = { change, _ ->
                                change.consume()
                                dragFraction =
                                    (change.position.y / size.height)
                                        .coerceIn(0f, 1f)
                                onScrub(
                                    (dragFraction * (entries.size - 1))
                                        .roundToInt(),
                                )
                            },
                        )
                    },
            ) {
                // Thumb pendek yang posisinya mencerminkan fraction,
                // bukan batang tetap setengah layar.
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 4.dp)
                        .offset {
                            val thumbPx = with(density) { 56.dp.toPx() }
                            IntOffset(
                                x = 0,
                                y = (fraction *
                                    (containerHeightPx - thumbPx))
                                    .roundToInt().coerceAtLeast(0),
                            )
                        }
                        .width(5.dp)
                        .height(56.dp)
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
