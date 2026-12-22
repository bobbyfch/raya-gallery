package com.limaraya.raya.feature.timeline

import androidx.compose.ui.text.style.TextOverflow
import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.components.CenteredGalleryBar
import com.limaraya.raya.ui.components.galleryChrome
import com.limaraya.raya.data.I18n
import java.text.NumberFormat
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.limaraya.raya.ui.components.ScrollAwayHeader
import com.limaraya.raya.ui.components.rememberHeaderScrollState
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
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.Role
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.components.bottomChromeHeight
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
import com.limaraya.raya.data.galleryDateGrouping
import com.limaraya.raya.data.DateHeaderStyle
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
import com.limaraya.raya.ui.components.rememberGalleryDeletion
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
    onOpenSearch: () -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onSlideshow: (List<MediaItem>) -> Unit = {},
    onCollage: (List<MediaItem>) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val snapshot by vm.timelineSnapshot.collectAsStateWithLifecycle()
    val sourceItems by vm.items.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val scope = TimelineScope.from(prefs, filter)
    val prepared = snapshot
    val sourceReady = prepared != null && prepared.source === sourceItems && prepared.scope == scope
    val items = prepared?.takeIf {
        it.source === sourceItems && it.scope.sameVisibility(scope)
    }?.items.orEmpty()
    val countLocale = I18n.locale
    val momentTagline = remember(items.size, sourceReady, countLocale) {
        if (!sourceReady || items.isEmpty()) null else {
            val count = NumberFormat.getIntegerInstance(countLocale).format(items.size)
            val english = if (items.size == 1) "$count little moment worth celebrating"
            else "$count little moments worth celebrating"
            t(english, "$count momen yang patut dirayakan")
        }
    }
    val selected by vm.selected.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var shareItems by remember { mutableStateOf<PresentationSnapshot<List<MediaItem>>?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var openStack by remember { mutableStateOf<PresentationSnapshot<String>?>(null) }

    val dateSorted = prefs.sortMode == SortMode.TanggalBaru || prefs.sortMode == SortMode.TanggalLama
    val effectiveGroup = galleryDateGrouping(dateSorted, prefs.timelineGrouping, prefs.settings.dateHeader,
        prefs.columns, prefs.settings.groupByMonthPinchOut)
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

    val deleteItems = rememberGalleryDeletion(prefs.settings, { complete ->
        if (complete) vm.clearSelection()
        vm.reload()
    })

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
    val selectionActions = remember(vm, deleteItems, presentation) {
        listOf(
            SelectionAction(
                SelectionActionId.Bagikan, R.drawable.ic_raya_share_network_regular, t("Share", "Bagikan"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    shareItems = PresentationSnapshot(presentation, it)
                }
            },
            SelectionAction(
                SelectionActionId.Favorit, R.drawable.ic_raya_heart_fill, t("Favorites", "Favorit"),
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
                SelectionActionId.Hapus, R.drawable.ic_raya_trash_regular, t("Delete", "Hapus"),
                destructive = true,
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    deleteItems(it)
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

    val header = rememberHeaderScrollState()
    val bottomInset = bottomChromeHeight(prefs.settings.largeTouchTargets, prefs.settings.bottomBarLabels || selectedCount > 0,
        LocalDensity.current.fontScale * prefs.settings.fontScale) + 42.dp
    val refreshState = rememberPullToRefreshState()
    var topPx by remember { mutableStateOf(0) }
    val topGap = if (topPx == 0) 108.dp else with(LocalDensity.current) { topPx.toDp() } + 6.dp
    Box(Modifier.fillMaxSize().clipToBounds().nestedScroll(header)) {
        Box(Modifier.fillMaxSize()) {
            if ((loading || !sourceReady) && items.isEmpty()) {
                GalleryLoading(Modifier.fillMaxSize().padding(top = topGap, bottom = bottomInset))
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
                        start = 2.dp, end = 2.dp, top = topGap, bottom = bottomInset,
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
                                MediaFilter.Semua ->
                                    t("Photos and videos on this device will appear here.", "Foto dan video di perangkat ini akan muncul di sini.")
                                else ->
                                    t("Try another filter to see more moments.", "Coba filter lain untuk melihat momen lainnya.")
                            },
                        )
                    },
                )
                }
            }
        }
        ScrollAwayHeader(header, forceVisible = selectedCount > 0 || (loading && items.isEmpty())) {
            Column(
                Modifier.fillMaxWidth().onSizeChanged { topPx = it.height }
                    .galleryChrome(top = true, highContrast = prefs.settings.highContrast),
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = Bloom.gutter, end = Bloom.fine),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(vertical = Bloom.step)) {
                        Text(t("Moments", "Momen"), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        momentTagline?.let { tagline ->
                            Text(tagline, style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onOpenSearch, modifier = Modifier.size(Bloom.target)) {
                        RayaIcon(R.drawable.ic_raya_magnifying_glass_light, t("Search", "Cari"),
                            modifier = Modifier.size(Bloom.icon))
                    }
                    IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(Bloom.target)) {
                        RayaIcon(R.drawable.ic_raya_sliders_horizontal_light, t("Moments options", "Tampilan Momen"),
                            modifier = Modifier.size(Bloom.icon))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup()
                        .padding(horizontal = Bloom.compactGutter),
                    horizontalArrangement = Arrangement.spacedBy(Bloom.fine),
                ) {
                    MediaFilter.entries.filterNot { it == MediaFilter.Favorit }.forEach { option ->
                        val active = filter == option
                        Box(
                            Modifier.widthIn(min = Bloom.target).heightIn(min = Bloom.target)
                                .selectable(selected = active, role = Role.Tab, onClick = {
                                    if (!active) {
                                        vm.clearSelection()
                                        vm.setFilter(option)
                                    }
                                }).padding(horizontal = Bloom.step),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(option.label, style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1)
                            if (active) Box(Modifier.align(Alignment.BottomCenter).width(18.dp)
                                .height(2.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                        }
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
                    if (group != TimelineGrouping.None && prefs.settings.dateHeader == DateHeaderStyle.Sembunyi) {
                        vm.updateSettings { it.copy(dateHeader = DateHeaderStyle.Lengkap) }
                    }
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
            Text(t("Moments view", "Tampilan Momen"), style = MaterialTheme.typography.titleLarge)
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
