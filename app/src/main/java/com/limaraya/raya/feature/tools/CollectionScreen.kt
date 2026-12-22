package com.limaraya.raya.feature.tools

import com.limaraya.raya.data.t
import com.limaraya.raya.feature.collections.BatchTagDialog
import com.limaraya.raya.feature.collections.BatchFileEditDialog

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.CenteredGalleryBar
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberGalleryDeletion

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
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    BackHandler(enabled = selected.isNotEmpty()) { vm.clearSelection() }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var shareItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var tagItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var fileEditItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    val deleteItems = rememberGalleryDeletion(prefs.settings, { complete ->
        if (complete) vm.clearSelection()
        vm.reload()
    })
    val selectedItems = remember(items, selected) { vm.selectedItems(items) }

    Column(Modifier.fillMaxSize()) {
        CenteredGalleryBar(
            highContrast = prefs.settings.highContrast,
            start = {
                IconButton(onClick = onBack) {
                    RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back", "Kembali"))
                }
            },
            end = {
                if (selectedItems.isEmpty() && items.isNotEmpty()) {
                    IconButton(onClick = { items.filterNot { it.trashed }.takeIf { it.isNotEmpty() }?.let(onSlideshow) }) {
                        RayaIcon(R.drawable.ic_play_arrow, t("Play all", "Putar semua"))
                    }
                }
            },
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (items.isNotEmpty()) {
            Text(
                t("${items.size} items · $subtitle", "${items.size} item · $subtitle"),
                Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
                    onDragSelect = { anchor, current, isStart, forceAdd ->
                        vm.dragSelect(items, anchor, current, isStart, forceAdd)
                    },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    contentPadding = PaddingValues(
                        start = 2.dp, end = 2.dp, top = 2.dp,
                        bottom = if (selected.isNotEmpty()) 110.dp else 24.dp,
                    ),
                    emptyContent = {
                        EmptyState(
                            title = emptyTitle,
                            message = emptyMessage,
                            icon = collectionAction?.icon ?: R.drawable.ic_raya_image_regular,
                        )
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
                                SelectionActionId.Bagikan, R.drawable.ic_raya_share_network_regular,
                                t("Share", "Bagikan"),
                            ) { shareItems = selectedItems },
                            collectionAction,
                            SelectionAction(
                                SelectionActionId.Tags, R.drawable.ic_raya_pencil_simple_light,
                                t("Add tags", "Tambah tag"),
                            ) { selectedItems.takeIf { it.isNotEmpty() }?.let { tagItems = it } },
                            SelectionAction(
                                SelectionActionId.BatchFileEdit, R.drawable.ic_native_edit,
                                t("Batch file edits", "Edit file sekaligus"),
                            ) { selectedItems.takeIf { it.isNotEmpty() }?.let { fileEditItems = it } },
                            SelectionAction(
                                SelectionActionId.Hapus, R.drawable.ic_raya_trash_regular,
                                t("Delete", "Hapus"), destructive = true,
                            ) {
                                deleteItems(selectedItems)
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
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
    fileEditItems?.let { batch ->
        BatchFileEditDialog(vm, batch, onDismiss = { fileEditItems = null }, onApplied = { fileEditItems = null; vm.clearSelection() })
    }
    tagItems?.let { batch ->
        BatchTagDialog(vm, batch, onDismiss = { tagItems = null }, onApplied = { tagItems = null; vm.clearSelection() })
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
