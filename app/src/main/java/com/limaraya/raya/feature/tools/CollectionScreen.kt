package com.limaraya.raya.feature.tools

import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
import com.limaraya.raya.ui.components.trashRequest

/**
 * Halaman koleksi dari Tools (Favorit / Arsip): grid penuh dengan
 * seleksi + selection bar rute yang sama seperti album detail.
 * Dulu Favorit hanya chip filter dan Arsip hanya dialog daftar nama;
 * sekarang keduanya halaman sungguhan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionScreen(
    vm: RayaViewModel,
    title: String,
    subtitle: String,
    emptyTitle: String,
    emptyMessage: String,
    items: List<MediaItem>,
    /** Aksi khas koleksi, mis. t("Remove from archive", "Keluarkan dari arsip"). */
    collectionAction: SelectionAction?,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onSlideshow: (List<MediaItem>) -> Unit,
    onCollage: (List<MediaItem>) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val context = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    BackHandler(enabled = selected.isNotEmpty()) { vm.clearSelection() }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var shareItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    val launchRequest = rememberMediaRequestLauncher { ok ->
        if (ok) {
            vm.clearSelection()
            vm.reload()
        }
    }
    val selectedItems = remember(items, selected) { vm.selectedItems(items) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                RayaIcon(R.drawable.ic_arrow_back, contentDescription = t("Back", "Kembali"))
            }
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    t("${items.size} items · $subtitle", "${items.size} item · $subtitle"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Box(Modifier.weight(1f)) {
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                MediaGrid(
                    items = items,
                    columns = prefs.columns,
                    grouped = false,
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
                        start = 2.dp, end = 2.dp, top = 2.dp,
                        bottom = if (selected.isNotEmpty()) 110.dp else 24.dp,
                    ),
                    emptyContent = {
                        EmptyState(title = emptyTitle, message = emptyMessage)
                    },
                )
            }
            RouteSelectionBar(
                state = if (selectedItems.isEmpty()) {
                    null
                } else {
                    SelectionBarState(
                        count = selectedItems.size,
                        onClose = vm::clearSelection,
                        actions = listOfNotNull(
                            SelectionAction(
                                SelectionActionId.Bagikan, R.drawable.ic_share,
                                t("Share", "Bagikan"),
                            ) { shareItems = selectedItems },
                            collectionAction,
                            SelectionAction(
                                SelectionActionId.Hapus, R.drawable.ic_delete,
                                t("Delete", "Hapus"), destructive = true,
                            ) {
                                launchRequest(
                                    trashRequest(
                                        context, selectedItems, trash = true,
                                    ),
                                )
                            },
                            SelectionAction(
                                SelectionActionId.PilihSemua,
                                R.drawable.ic_done_all, t("Select all", "Pilih semua"),
                            ) { vm.selectAll(items) },
                            SelectionAction(
                                SelectionActionId.Slideshow,
                                R.drawable.ic_slideshow, t("Slideshow", "Slideshow"),
                            ) {
                                onSlideshow(selectedItems)
                                vm.clearSelection()
                            },
                            SelectionAction(
                                SelectionActionId.Kolase,
                                R.drawable.ic_dashboard, t("Collage", "Kolase"),
                            ) {
                                onCollage(selectedItems.filter { !it.isVideo })
                                vm.clearSelection()
                            },
                        ),
                    )
                },
                hapticsEnabled = prefs.settings.haptics,
                hapticIntensity = prefs.settings.hapticIntensity,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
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
