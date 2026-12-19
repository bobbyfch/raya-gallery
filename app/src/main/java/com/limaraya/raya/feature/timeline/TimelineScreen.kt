package com.limaraya.raya.feature.timeline

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.components.GlassSurface
import com.limaraya.raya.ui.components.rememberBackdropState
import com.limaraya.raya.ui.components.backdropSource
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.TimelineScope
import com.limaraya.raya.data.BurstFrame
import com.limaraya.raya.data.findBurstStacks
import com.limaraya.raya.data.MediaFilter
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.SortMode
import com.limaraya.raya.data.TimelineGrouping
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.PresentationSnapshot
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.RegisterSelection
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
import com.limaraya.raya.ui.components.trashRequest
import java.time.ZoneId
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    vm: RayaViewModel,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSearch: () -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onSlideshow: (List<MediaItem>) -> Unit = {},
    onCollage: (List<MediaItem>) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val context = LocalContext.current
    val snapshot by vm.timelineSnapshot.collectAsStateWithLifecycle()
    val sourceItems by vm.items.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val scope = TimelineScope.from(prefs, filter)
    val prepared = snapshot
    val sourceReady = prepared != null && prepared.source === sourceItems && prepared.scope == scope
    val items = prepared?.takeIf { it.scope.sameVisibility(scope) }?.items.orEmpty()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var shareItems by remember { mutableStateOf<PresentationSnapshot<List<MediaItem>>?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var appMenu by remember { mutableStateOf(false) }
    var openStack by remember { mutableStateOf<PresentationSnapshot<String>?>(null) }

    val dateSorted = prefs.sortMode == SortMode.TanggalBaru || prefs.sortMode == SortMode.TanggalLama
    val timelineGroup = prefs.timelineGrouping ?: when {
        prefs.settings.dateHeader == com.limaraya.raya.data.DateHeaderStyle.Sembunyi -> TimelineGrouping.None
        prefs.settings.dateHeader == com.limaraya.raya.data.DateHeaderStyle.Ringkas ||
            prefs.settings.groupByMonthPinchOut && prefs.columns <= 2 -> TimelineGrouping.Month
        else -> TimelineGrouping.Day
    }
    val effectiveGroup = if (dateSorted) timelineGroup else TimelineGrouping.None
    androidx.compose.runtime.LaunchedEffect(filter) {
        if (filter == MediaFilter.Favorit) vm.setFilter(MediaFilter.Semua)
    }
    val burstEnabled = prefs.settings.stackBursts && dateSorted &&
        filter in listOf(MediaFilter.Semua, MediaFilter.Foto)
    val zone = ZoneId.systemDefault()
    val stackEpoch = remember(items, burstEnabled, effectiveGroup, zone) { Any() }
    val stackSnapshot by produceState<Pair<Any, List<List<MediaItem>>>?>(null, stackEpoch) {
        value = stackEpoch to if (burstEnabled) withContext(Dispatchers.Default) {
            val frames = items.mapIndexed { index, item ->
                if (index % 256 == 0) coroutineContext.ensureActive()
                BurstFrame(
                    name = item.name,
                    folder = if (item.relativePath.isNotBlank()) {
                        "${item.bucketId}:${item.relativePath}"
                    } else if (item.bucketId != 0L) {
                        item.bucketId.toString()
                    } else "",
                    sortTimeMs = item.sortTimeMs,
                    capturedMs = item.dateTakenMs,
                    dateBucket = if (effectiveGroup == TimelineGrouping.None) 0L
                        else effectiveGroup.bucket(item.sortTimeMs, zone),
                    width = item.width,
                    height = item.height,
                    isPhoto = !item.isVideo && !item.isScreenshot && !item.isAnimated && !item.trashed,
                )
            }
            findBurstStacks(frames).map { range -> items.subList(range.first, range.last + 1) }
        } else emptyList()
    }
    val stacks = stackSnapshot?.takeIf { it.first === stackEpoch }?.second.orEmpty()
    val stackLookup = remember(stacks) {
        stacks.associateBy { it.first().key }
    }
    val coverForHidden = remember(stacks) {
        buildMap {
            stacks.forEach { stack ->
                val cover = stack.first().key
                for (index in 1..stack.lastIndex) put(stack[index].key, cover)
            }
        }
    }
    // Never hide a photo already marked before stacking (e.g. when a
    // MediaStore refresh adds another shot at the start of a sequence).
    val exposed = remember(selected, coverForHidden) {
        if (selected.isEmpty()) emptySet() else selected.mapNotNullTo(mutableSetOf(), coverForHidden::get)
    }
    val collapsedStacks = remember(stackLookup, exposed) { stackLookup.filterKeys { it !in exposed } }
    val collapsedCounts = remember(collapsedStacks) { collapsedStacks.mapValues { it.value.size } }
    val visibleItems = remember(items, coverForHidden, exposed) {
        if (coverForHidden.isEmpty()) items else items.filter { item ->
            val cover = coverForHidden[item.key]
            cover == null || cover in exposed
        }
    }
    val interactionsReady = sourceReady && (!burstEnabled || stackSnapshot?.first === stackEpoch)
    val presentation = remember(prepared, scope, stackEpoch) { Any() }
    val returnKey = vm.pendingReturnKey?.takeIf { interactionsReady }
        ?.let { key -> coverForHidden[key]?.takeUnless { it in exposed } ?: key }

    val launchRequest = rememberMediaRequestLauncher { ok ->
        if (ok) {
            vm.clearSelection()
            vm.reload()
        }
    }

    // Seleksi didaftarkan ke bar bawah tunggal di Home: bar yang sama
    // bermorph jadi selection bar, tidak ada bar kedua menumpuk.
    // Handler stabil, membaca daftar terbaru lewat rememberUpdatedState.
    val latestItems by androidx.compose.runtime.rememberUpdatedState(visibleItems)
    val latestPresentation by androidx.compose.runtime.rememberUpdatedState(
        presentation.takeIf { interactionsReady },
    )
    fun currentItems(): List<MediaItem>? =
        latestItems.takeIf {
            presentation === latestPresentation &&
                prepared?.source === vm.items.value &&
                scope == TimelineScope.from(vm.prefs.value, vm.filter.value)
        }
    val selectedCount = remember(visibleItems, selected, interactionsReady) {
        if (!interactionsReady || selected.isEmpty()) 0 else visibleItems.count { it.key in selected }
    }
    val latestOnSlideshow by androidx.compose.runtime
        .rememberUpdatedState(onSlideshow)
    val latestOnCollage by androidx.compose.runtime
        .rememberUpdatedState(onCollage)
    val selectionActions = remember(vm, context, launchRequest, presentation) {
        listOf(
            SelectionAction(
                SelectionActionId.Bagikan, R.drawable.ic_share, t("Share", "Bagikan"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    shareItems = PresentationSnapshot(presentation, it)
                }
            },
            SelectionAction(
                SelectionActionId.Favorit, R.drawable.ic_favorite, t("Favorites", "Favorit"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    vm.setFavoritesFor(it, favorite = true)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Arsip, R.drawable.ic_archive, t("Archive", "Arsip"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    vm.setArchivedFor(it, archived = true)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Hapus, R.drawable.ic_delete, t("Delete", "Hapus"),
                destructive = true,
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    launchRequest(trashRequest(context, it, trash = true))
                }
            },
            SelectionAction(
                SelectionActionId.PilihSemua, R.drawable.ic_done_all,
                t("Select all", "Pilih semua"),
            ) { currentItems()?.let(vm::selectAll) },
            SelectionAction(
                SelectionActionId.Slideshow, R.drawable.ic_slideshow,
                t("Slideshow", "Slideshow"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    latestOnSlideshow(it)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Kolase, R.drawable.ic_dashboard, t("Collage", "Kolase"),
            ) {
                currentItems()?.let(vm::selectedItems)?.filterNot { it.isVideo }
                    ?.takeIf { it.isNotEmpty() }?.let {
                        latestOnCollage(it)
                        vm.clearSelection()
                    }
            },
        )
    }
    val stableOnClose = remember(vm) { { vm.clearSelection() } }
    val currentSelection = remember(vm, presentation) {
        { currentItems()?.let(vm::selectedItems).orEmpty() }
    }
    RegisterSelection(
        state = if (selectedCount == 0) {
            null
        } else {
            SelectionBarState(
                count = selectedCount,
                onClose = stableOnClose,
                actions = selectionActions,
                currentItems = currentSelection,
            )
        },
        onSelectionChange = onSelectionChange,
    )

    val topBackdrop = rememberBackdropState()
    val refreshState = rememberPullToRefreshState()
    var topPx by remember { mutableStateOf(0) }
    val topGap = if (topPx == 0) 116.dp else with(LocalDensity.current) { topPx.toDp() } + 16.dp
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().backdropSource(topBackdrop)) {
            if ((loading || !sourceReady) && items.isEmpty()) {
                GalleryLoading(Modifier.fillMaxSize().padding(top = topGap, bottom = 104.dp))
            } else {
                // Tarik ke bawah = refresh manual; refresh otomatis dari
                // ContentObserver tidak memunculkan indikator ini.
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = vm::refresh,
                    modifier = Modifier.fillMaxSize(),
                    state = refreshState,
                    indicator = { PullToRefreshDefaults.Indicator(refreshState, refreshing, Modifier.align(Alignment.TopCenter).padding(top = topGap)) },
                ) {
                MediaGrid(
                    items = visibleItems,
                    columns = prefs.columns,
                    grouped = dateSorted,
                    grouping = effectiveGroup,
                    onColumnsChange = vm::setColumns,
                    favorites = prefs.favorites,
                    settings = prefs.settings,
                    selected = if (interactionsReady) selected else emptySet(),
                    selectionMode = selectedCount > 0,
                    interactionEnabled = interactionsReady,
                    interactionScope = presentation,
                    onOpen = { item ->
                        currentItems()?.let {
                            if (item.key in collapsedStacks) {
                                openStack = PresentationSnapshot(presentation, item.key)
                            } else onOpenViewer(it, item)
                        }
                    },
                    onToggleSelect = { if (currentItems() != null) vm.toggleSelect(it) },
                    onStartSelection = { if (currentItems() != null) vm.startSelection(it) },
                    onDragSelect = { anchor, current, isStart, forceAdd ->
                        currentItems()?.let { vm.dragSelect(it, anchor, current, isStart, forceAdd) }
                    },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    returnKey = returnKey,
                    onReturnConsumed = { vm.pendingReturnKey = null },
                    stackCounts = collapsedCounts,
                    contentPadding = PaddingValues(
                        start = 2.dp, end = 2.dp, top = topGap, bottom = 104.dp,
                    ),
                    emptyContent = {
                        EmptyState(
                            title = when (filter) {
                                MediaFilter.Favorit -> t("No favorites yet", "Belum ada favorit")
                                MediaFilter.Screenshot -> t("No screenshots", "Tidak ada screenshot")
                                MediaFilter.Video -> t("No videos", "Tidak ada video")
                                MediaFilter.Foto -> t("No photos", "Tidak ada foto")
                                MediaFilter.Semua -> t("No media yet", "Belum ada media")
                            },
                            message = when (filter) {
                                MediaFilter.Favorit ->
                                    t("Mark photos with a heart when you open them, ", "Tandai foto dengan hati saat membukanya, ") +
                                        t("or through multi-select.", "atau lewat seleksi banyak item.")
                                else ->
                                    t("Photos and videos on this device will appear here.", "Foto dan video di perangkat ini akan muncul di sini.")
                            },
                        )
                    },
                )
                }
            }
        }
        GlassSurface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                .onSizeChanged { topPx = it.height },
            cornerRadius = 27.dp, contentPadding = 4.dp,
            backdrop = topBackdrop.takeUnless { prefs.settings.highContrast },
                solid = prefs.settings.highContrast,
        ) {
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 2.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prefs.settings.showMotif) {
                        FlowerMotif(Modifier.size(30.dp))
                        Spacer(Modifier.size(10.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Raya",
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (sourceReady) t("${items.size} items", "${items.size} item")
                            else t("Updating…", "Memperbarui…"),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onOpenSearch) {
                        RayaIcon(R.drawable.ic_search, contentDescription = t("Search", "Cari"))
                    }
                    IconButton(onClick = { sortMenu = true }) {
                        RayaIcon(R.drawable.ic_tune, contentDescription = t("Timeline options", "Tampilan Timeline"))
                    }
                    Box {
                        IconButton(onClick = { appMenu = true }) {
                            RayaIcon(R.drawable.ic_app_menu, contentDescription = t("App menu", "Menu aplikasi"))
                        }
                        DropdownMenu(expanded = appMenu, onDismissRequest = { appMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(t("Settings", "Pengaturan")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_settings, null) },
                                onClick = { appMenu = false; onOpenSettings() },
                            )
                            DropdownMenuItem(
                                text = { Text(t("About Raya", "Tentang Raya")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_info, null) },
                                onClick = { appMenu = false; onOpenAbout() },
                            )
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MediaFilter.entries.filterNot { it == MediaFilter.Favorit }.forEach { option ->
                        val chipInteraction = remember(option) {
                            androidx.compose.foundation.interaction
                                .MutableInteractionSource()
                        }
                        FilterChip(
                            selected = filter == option,
                            onClick = {
                                if (filter != option) {
                                    vm.clearSelection()
                                    vm.setFilter(option)
                                }
                            },
                            interactionSource = chipInteraction,
                            modifier = Modifier.pressScale(chipInteraction),
                            label = { Text(option.label) },
                            leadingIcon = {
                                RayaIcon(
                                    when (option) {
                                        MediaFilter.Semua -> R.drawable.ic_grid_view
                                        MediaFilter.Foto -> R.drawable.ic_photo
                                        MediaFilter.Video -> R.drawable.ic_movie
                                        MediaFilter.Favorit -> R.drawable.ic_favorite
                                        MediaFilter.Screenshot -> R.drawable.ic_screenshot_monitor
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                            },
                        )
                    }
                }

            }
        }
        if (sortMenu) {
            TimelineOptions(
                sort = prefs.sortMode,
                group = effectiveGroup,
                stackBursts = prefs.settings.stackBursts,
                onSort = vm::setSortMode,
                onGroup = { group ->
                    if (group != TimelineGrouping.None && !dateSorted) vm.setSortMode(SortMode.TanggalBaru)
                    vm.setTimelineGrouping(group)
                },
                onStack = { enabled -> vm.updateSettings { it.copy(stackBursts = enabled) } },
                onDismiss = { sortMenu = false },
            )
        }
    }

    openStack?.currentFor(presentation)?.let { key ->
        val stack = collapsedStacks[key]
        if (interactionsReady && stack != null) {
            BurstStackDialog(stack, onDismiss = { openStack = null }) { chosen ->
                openStack = null
                if (currentItems() != null) onOpenViewer(stack, chosen)
            }
        }
    }

    if (interactionsReady) shareItems?.currentFor(presentation)?.let { chosen ->
        ShareSheet(
            items = chosen,
            defaultMode = prefs.shareMode,
            settings = prefs.settings,
            onDismiss = { shareItems = null },
            onShared = { vm.clearSelection() },
        )
    }
}

@Composable
private fun BurstStackDialog(
    stack: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (MediaItem) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Burst photos", "Foto beruntun")) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("Done", "Selesai")) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    t("Choose a photo to view or favorite.", "Pilih foto untuk dilihat atau difavoritkan."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(72.dp),
                    modifier = Modifier.fillMaxWidth().height(if (stack.size <= 3) 90.dp else 220.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(stack, key = { it.key }) { frame ->
                        MediaThumb(
                            frame,
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                                .clickable(onClickLabel = t("Open photo", "Buka foto")) { onOpen(frame) },
                            contentDescription = frame.name,
                            animateGif = false,
                        )
                    }
                }
            }
        },
    )
}


@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TimelineOptions(
    sort: SortMode, group: TimelineGrouping, stackBursts: Boolean,
    onSort: (SortMode) -> Unit, onGroup: (TimelineGrouping) -> Unit,
    onStack: (Boolean) -> Unit, onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(t("Timeline view", "Tampilan Timeline"), style = MaterialTheme.typography.titleLarge)
            Text(t("Sort by", "Urutkan"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SortMode.entries.forEach { option ->
                    FilterChip(selected = sort == option, onClick = { onSort(option) }, label = { Text(option.label) })
                }
            }
            Text(t("Group by", "Kelompokkan"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TimelineGrouping.entries.forEach { option ->
                    val label = when (option) {
                        TimelineGrouping.Day -> t("Day", "Hari")
                        TimelineGrouping.Month -> t("Month", "Bulan")
                        TimelineGrouping.Year -> t("Year", "Tahun")
                        TimelineGrouping.None -> t("None", "Tanpa grup")
                    }
                    FilterChip(selected = group == option, onClick = { onGroup(option) }, label = { Text(label) })
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("Stack burst photos", "Tumpuk foto beruntun"), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium)
                Switch(checked = stackBursts, onCheckedChange = onStack,
                    modifier = Modifier.semantics { contentDescription = t("Stack burst photos", "Tumpuk foto beruntun") })
            }

        }
    }
}
