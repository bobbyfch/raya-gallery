package com.limaraya.raya.feature.collections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RangeSelectionSession
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.selectionMembership
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.DetailHero
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.RayaFullscreenDialogBars
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.favoriteSelectionActions

/**
 * Detail koleksi otomatis (satu orang / satu sumber AI): bentuknya sama
 * persis dengan detail album/koleksi/album pintar — hero sampul nyata,
 * judul, meta, lalu grid. Ketuk orang/label tidak lagi melompat langsung
 * ke viewer; viewer hanya terbuka dari foto di grid atau sampul hero.
 * Pola ini mengikuti Google Photos (wajah -> album orang) dan Apple
 * Photos (People and Pets -> koleksi orang itu).
 */
@Composable
internal fun AutoCollectionDetail(
    vm: RayaViewModel,
    title: String,
    kindLabel: String,
    description: String,
    items: List<MediaItem>,
    cover: MediaItem?,
    emptyTitle: String,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    menu: @Composable () -> Unit = {},
) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    var selected by remember(items) { mutableStateOf(emptySet<String>()) }
    var share by remember { mutableStateOf<List<MediaItem>?>(null) }
    val dragSession = remember(items) { RangeSelectionSession() }
    val selectedMedia = remember(items, selected) { items.filter { it.key in selected } }
    val back = { if (selected.isNotEmpty()) selected = emptySet() else onBack() }
    Dialog(
        onDismissRequest = back,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        RayaFullscreenDialogBars(MaterialTheme.colorScheme.background)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = back) {
                        RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back", "Kembali"))
                    }
                    Text(
                        if (selected.isEmpty()) title
                        else t("${selected.size} selected", "${selected.size} dipilih"),
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (selected.isEmpty()) menu()
                }
                if (items.isEmpty()) {
                    DetailHero(
                        title = title,
                        kindLabel = kindLabel,
                        items = items,
                        cover = null,
                        description = description,
                    )
                    Box(Modifier.weight(1f)) {
                        EmptyState(title = emptyTitle, message = description,
                            icon = R.drawable.ic_raya_folder_light)
                    }
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        MediaGrid(
                            items = items,
                            sharedOpenEnabled = false,
                            columns = prefs.columns,
                            grouped = false,
                            onColumnsChange = vm::setColumns,
                            favorites = prefs.favorites,
                            settings = prefs.settings,
                            selected = selected,
                            selectionMode = selected.isNotEmpty(),
                            onOpen = { item -> onOpenViewer(items, item) },
                            onToggleSelect = {
                                selected = if (it.key in selected) selected - it.key else selected + it.key
                            },
                            onStartSelection = { selected = selected + it.key },
                            onDragSelect = { anchor, current, start, forceAdd ->
                                if (anchor in items.indices && current in items.indices) {
                                    selected = dragSession.select(items, selected, anchor, current, start, forceAdd,
                                        keyOf = MediaItem::key)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            headerContent = {
                                DetailHero(
                                    title = title,
                                    kindLabel = kindLabel,
                                    items = items,
                                    cover = cover ?: items.firstOrNull(),
                                    description = description,
                                    onCoverClick = (cover ?: items.firstOrNull())
                                        ?.takeIf { selected.isEmpty() }
                                        ?.let { item -> { onOpenViewer(items, item) } },
                                )
                            },
                            contentPadding = PaddingValues(start = 3.dp, end = 3.dp, bottom = 110.dp),
                            emptyContent = {},
                        )
                        RouteSelectionBar(
                            state = if (selectedMedia.isEmpty()) null else SelectionBarState(
                                count = selectedMedia.size,
                                onClose = { selected = emptySet() },
                                currentItems = { selectedMedia },
                                actions = listOf(
                                    SelectionAction(
                                        SelectionActionId.Bagikan,
                                        R.drawable.ic_raya_share_network_regular,
                                        t("Share", "Bagikan"),
                                    ) { share = selectedMedia },
                                ) + favoriteSelectionActions(
                                    selectionMembership(selected, prefs.favorites),
                                ) { favorite ->
                                    vm.setFavoritesFor(selectedMedia, favorite)
                                    selected = emptySet()
                                } + listOf(
                                    SelectionAction(
                                        SelectionActionId.PilihSemua, R.drawable.ic_done_all,
                                        t("Select all", "Pilih semua"),
                                    ) { selected = items.mapTo(HashSet()) { it.key } },
                                ),
                            ),
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
        share?.let { batch ->
            ShareSheet(items = batch, defaultMode = prefs.shareMode, settings = prefs.settings,
                onDismiss = { share = null }, onShared = { selected = emptySet() })
        }
    }
}
