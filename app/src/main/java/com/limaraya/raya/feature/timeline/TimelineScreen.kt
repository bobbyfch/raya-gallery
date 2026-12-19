package com.limaraya.raya.feature.timeline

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
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.SelectionBar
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
    var shareItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var sortMenu by remember { mutableStateOf(false) }

    val launchRequest = rememberMediaRequestLauncher { ok ->
        if (ok) {
            vm.clearSelection()
            vm.reload()
        }
    }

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
                    "${items.size} item · lokal, tanpa internet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { sortMenu = true }) {
                    RayaIcon(R.drawable.ic_sort, contentDescription = "Urutkan")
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
                }
            }
            IconButton(onClick = onOpenSettings) {
                RayaIcon(R.drawable.ic_settings, contentDescription = "Pengaturan")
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
                FilterChip(
                    selected = filter == option,
                    onClick = { vm.setFilter(option) },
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
                    grouped = prefs.sortMode == SortMode.TanggalBaru ||
                        prefs.sortMode == SortMode.TanggalLama,
                    onColumnsChange = vm::setColumns,
                    favorites = prefs.favorites,
                    settings = prefs.settings,
                    selected = selected,
                    selectionMode = selected.isNotEmpty(),
                    onOpen = { item -> onOpenViewer(items, item) },
                    onToggleSelect = vm::toggleSelect,
                    onStartSelection = vm::startSelection,
                    onDragSelect = { anchor, current, isStart ->
                        vm.dragSelect(items, anchor, current, isStart)
                    },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    contentPadding = PaddingValues(
                        start = 2.dp, end = 2.dp, top = 2.dp, bottom = 110.dp,
                    ),
                    emptyContent = {
                        EmptyState(
                            title = when (filter) {
                                MediaFilter.Favorit -> "Belum ada favorit"
                                MediaFilter.Screenshot -> "Tidak ada screenshot"
                                MediaFilter.Video -> "Tidak ada video"
                                MediaFilter.Foto -> "Tidak ada foto"
                                MediaFilter.Semua -> "Belum ada media"
                            },
                            message = when (filter) {
                                MediaFilter.Favorit ->
                                    "Tandai foto dengan hati saat membukanya, " +
                                        "atau lewat seleksi banyak item."
                                else ->
                                    "Foto dan video di perangkat ini akan muncul di sini."
                            },
                        )
                    },
                )
                }
            }
            if (selected.isNotEmpty()) {
                SelectionBar(
                    count = selected.size,
                    onClose = vm::clearSelection,
                    onSelectAll = { vm.selectAll(items) },
                    onShare = { shareItems = vm.selectedItems(items) },
                    onFavorite = {
                        vm.setFavoritesFor(vm.selectedItems(items), favorite = true)
                        vm.clearSelection()
                    },
                    onTrash = {
                        val chosen = vm.selectedItems(items)
                        if (chosen.isNotEmpty()) {
                            launchRequest(trashRequest(context, chosen, trash = true))
                        }
                    },
                    onArchive = {
                        vm.setArchivedFor(vm.selectedItems(items), archived = true)
                        vm.clearSelection()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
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
