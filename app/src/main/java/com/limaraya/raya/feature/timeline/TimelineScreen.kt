package com.limaraya.raya.feature.timeline

import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaFilter
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.SortMode
import com.limaraya.raya.data.TimelineGrouping
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.RegisterSelection
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.WovenPattern
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
import com.limaraya.raya.ui.components.trashRequest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    vm: RayaViewModel,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onOpenSettings: () -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onSlideshow: (List<MediaItem>) -> Unit = {},
    onCollage: (List<MediaItem>) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val context = LocalContext.current
    val items by vm.timelineItems.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val shareItemsState = remember { mutableStateOf<List<MediaItem>?>(null) }
    var shareItems by shareItemsState
    var sortMenu by remember { mutableStateOf(false) }

    val launchRequest = rememberMediaRequestLauncher { ok ->
        if (ok) {
            vm.clearSelection()
            vm.reload()
        }
    }

    // Seleksi didaftarkan ke bar bawah tunggal di Home: bar yang sama
    // bermorph jadi selection bar, tidak ada bar kedua menumpuk.
    // Handler stabil, membaca daftar terbaru lewat rememberUpdatedState.
    val latestItems by androidx.compose.runtime.rememberUpdatedState(items)
    val latestOnSlideshow by androidx.compose.runtime
        .rememberUpdatedState(onSlideshow)
    val latestOnCollage by androidx.compose.runtime
        .rememberUpdatedState(onCollage)
    val selectionActions = remember(vm, context, launchRequest) {
        listOf(
            SelectionAction(
                SelectionActionId.Bagikan, R.drawable.ic_share, t("Share", "Bagikan"),
            ) { shareItemsState.value = vm.selectedItems(latestItems) },
            SelectionAction(
                SelectionActionId.Favorit, R.drawable.ic_favorite, t("Favorites", "Favorit"),
            ) {
                vm.setFavoritesFor(vm.selectedItems(latestItems), favorite = true)
                vm.clearSelection()
            },
            SelectionAction(
                SelectionActionId.Arsip, R.drawable.ic_archive, t("Archive", "Arsip"),
            ) {
                vm.setArchivedFor(vm.selectedItems(latestItems), archived = true)
                vm.clearSelection()
            },
            SelectionAction(
                SelectionActionId.Hapus, R.drawable.ic_delete, t("Delete", "Hapus"),
                destructive = true,
            ) {
                val chosen = vm.selectedItems(latestItems)
                if (chosen.isNotEmpty()) {
                    launchRequest(trashRequest(context, chosen, trash = true))
                }
            },
            SelectionAction(
                SelectionActionId.PilihSemua, R.drawable.ic_done_all,
                t("Select all", "Pilih semua"),
            ) { vm.selectAll(latestItems) },
            SelectionAction(
                SelectionActionId.Slideshow, R.drawable.ic_slideshow,
                t("Slideshow", "Slideshow"),
            ) {
                latestOnSlideshow(vm.selectedItems(latestItems))
                vm.clearSelection()
            },
            SelectionAction(
                SelectionActionId.Kolase, R.drawable.ic_dashboard, t("Collage", "Kolase"),
            ) {
                latestOnCollage(
                    vm.selectedItems(latestItems).filter { !it.isVideo },
                )
                vm.clearSelection()
            },
        )
    }
    val stableOnClose = remember(vm) { { vm.clearSelection() } }
    RegisterSelection(
        state = if (selected.isEmpty()) {
            null
        } else {
            SelectionBarState(
                count = selected.size,
                onClose = stableOnClose,
                actions = selectionActions,
            )
        },
        onSelectionChange = onSelectionChange,
    )

    val dateSorted = prefs.sortMode == SortMode.TanggalBaru || prefs.sortMode == SortMode.TanggalLama
    val timelineGroup = prefs.timelineGrouping ?: when {
        prefs.settings.dateHeader == com.limaraya.raya.data.DateHeaderStyle.Sembunyi -> TimelineGrouping.None
        prefs.settings.dateHeader == com.limaraya.raya.data.DateHeaderStyle.Ringkas ||
            prefs.settings.groupByMonthPinchOut && prefs.columns <= 2 -> TimelineGrouping.Month
        else -> TimelineGrouping.Day
    }
    val effectiveGroup = if (dateSorted) timelineGroup else TimelineGrouping.None
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp, top = 10.dp),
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
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    t("${items.size} items", "${items.size} item"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { sortMenu = true }) {
                    RayaIcon(R.drawable.ic_sort, contentDescription = t("Sort", "Urutkan"))
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    SortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label) },
                            leadingIcon = {
                                if (prefs.sortMode == mode) {
                                    RayaIcon(
                                        R.drawable.ic_check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            onClick = {
                                vm.setSortMode(mode)
                                sortMenu = false
                            },
                        )
                    }
                    androidx.compose.material3.HorizontalDivider()
                    Text(
                        t("Group by", "Kelompokkan"),
                        Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    TimelineGrouping.entries.forEach { group ->
                        DropdownMenuItem(
                            text = { Text(when (group) {
                                TimelineGrouping.Day -> t("Day", "Hari")
                                TimelineGrouping.Month -> t("Month", "Bulan")
                                TimelineGrouping.Year -> t("Year", "Tahun")
                                TimelineGrouping.None -> t("No grouping", "Tanpa kelompok")
                            }) },
                            leadingIcon = {
                                if (effectiveGroup == group) {
                                    RayaIcon(R.drawable.ic_check, null, Modifier.size(18.dp))
                                }
                            },
                            onClick = {
                                if (group != TimelineGrouping.None && !dateSorted) {
                                    vm.setSortMode(SortMode.TanggalBaru)
                                }
                                vm.setTimelineGrouping(group)
                                sortMenu = false
                            },
                        )
                    }
                }
            }
            IconButton(onClick = onOpenSettings) {
                RayaIcon(R.drawable.ic_settings, contentDescription = t("Settings", "Pengaturan"))
            }
        }
        if (prefs.settings.showMotif) {
            WovenPattern(
                Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .padding(horizontal = 18.dp),
                alpha = 0.10f,
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MediaFilter.entries.forEach { option ->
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

        Box(Modifier.weight(1f)) {
            if (loading && items.isEmpty()) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                // Tarik ke bawah = refresh manual; refresh otomatis dari
                // ContentObserver tidak memunculkan indikator ini.
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = vm::refresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                MediaGrid(
                    items = items,
                    columns = prefs.columns,
                    grouped = dateSorted,
                    grouping = effectiveGroup,
                    onColumnsChange = vm::setColumns,
                    favorites = prefs.favorites,
                    settings = prefs.settings,
                    selected = selected,
                    selectionMode = selected.isNotEmpty(),
                    onOpen = { item -> onOpenViewer(items, item) },
                    onToggleSelect = vm::toggleSelect,
                    onStartSelection = vm::startSelection,
                    onDragSelect = { anchor, current, isStart, forceAdd ->
                        vm.dragSelect(items, anchor, current, isStart, forceAdd)
                    },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    returnKey = vm.pendingReturnKey,
                    onReturnConsumed = { vm.pendingReturnKey = null },
                    contentPadding = PaddingValues(
                        start = 2.dp, end = 2.dp, top = 2.dp, bottom = 104.dp,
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
    }

    shareItems?.let { chosen ->
        ShareSheet(
            items = chosen,
            defaultMode = prefs.shareMode,
            settings = prefs.settings,
            onDismiss = { shareItems = null },
            onShared = { vm.clearSelection() },
        )
    }
}
