package com.limaraya.raya.feature.collections

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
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
import com.limaraya.raya.ui.components.DetailOverlayBar
import com.limaraya.raya.ui.components.rememberDetailHeroState
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaFullscreenDialogBars
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.favoriteSelectionActions

/** Satu chip filter detail: label + hitungan, grid menampilkan [items]. */
internal data class DetailFilter(val label: String, val items: List<MediaItem>)

/**
 * Detail koleksi otomatis satu sumber AI: bentuknya sama persis dengan
 * detail album/koleksi (hero sampul, satu judul, meta satu baris, lalu
 * grid; bar atas hanya kembali melayang, tanpa judul dobel). Ketuk label
 * tidak melompat langsung ke viewer; viewer hanya dari foto di grid/sampul.
 */
@Composable
internal fun AutoCollectionDetail(
    vm: RayaViewModel,
    title: String,
    kindLabel: String,
    metaSuffix: String,
    items: List<MediaItem>,
    cover: MediaItem?,
    filters: List<DetailFilter> = emptyList(),
    emptyTitle: String,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    menu: @Composable () -> Unit = {},
) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    var selected by remember(items) { mutableStateOf(emptySet<String>()) }
    var share by remember { mutableStateOf<List<MediaItem>?>(null) }
    // Filter aksi (Semua/Dihasilkan/Diedit/Tidak pasti): hero dan meta
    // tetap total gabungan, grid/viewer/seleksi mengikuti filter aktif.
    var filterIndex by remember(title) { mutableStateOf(0) }
    val visible = if (filters.size < 2) items
        else filters.getOrNull(filterIndex.coerceIn(filters.indices))?.items ?: items
    val heroState = rememberDetailHeroState(title)
    val dragSession = remember(visible) { RangeSelectionSession() }
    val selectedMedia = remember(visible, selected) { visible.filter { it.key in selected } }
    val back = { if (selected.isNotEmpty()) selected = emptySet() else onBack() }
    Dialog(
        onDismissRequest = back,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        RayaFullscreenDialogBars(MaterialTheme.colorScheme.background)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                Column(Modifier.fillMaxSize()) {
                if (items.isEmpty()) {
                    DetailHero(
                        title = title,
                        kindLabel = kindLabel,
                        items = items,
                        cover = null,
                        metaSuffix = metaSuffix,
                    )
                    Box(Modifier.weight(1f)) {
                        EmptyState(title = emptyTitle,
                            message = t("Grouped from metadata hints.",
                                "Dikelompokkan dari petunjuk metadata."),
                            icon = R.drawable.ic_raya_folder_light)
                    }
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        MediaGrid(
                            items = visible,
                            sharedOpenEnabled = false,
                            columns = prefs.columns,
                            grouped = false,
                            onColumnsChange = vm::setColumns,
                            favorites = prefs.favorites,
                            settings = prefs.settings,
                            selected = selected,
                            selectionMode = selected.isNotEmpty(),
                            onOpen = { item -> onOpenViewer(visible, item) },
                            onToggleSelect = {
                                selected = if (it.key in selected) selected - it.key else selected + it.key
                            },
                            onStartSelection = { selected = selected + it.key },
                            onDragSelect = { anchor, current, start, forceAdd ->
                                if (anchor in visible.indices && current in visible.indices) {
                                    selected = dragSession.select(visible, selected, anchor, current, start, forceAdd,
                                        keyOf = MediaItem::key)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            headerContent = {
                              Column {
                                DetailHero(
                                    title = title,
                                    kindLabel = kindLabel,
                                    items = items,
                                    cover = cover ?: items.firstOrNull(),
                                    metaSuffix = metaSuffix,
                                    state = heroState,
                                    onItemClick = if (selected.isEmpty()) {
                                        { item -> onOpenViewer(items, item) }
                                    } else null,
                                )
                                if (filters.size >= 2) Row(
                                    Modifier.fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    filters.forEachIndexed { index, filter ->
                                        RayaChoiceChip(
                                            label = "${filter.label} ${filter.items.size}",
                                            selected = index == filterIndex.coerceIn(filters.indices),
                                            onClick = {
                                                filterIndex = index
                                                selected = emptySet()
                                            },
                                        )
                                    }
                                }
                              }
                            },
                            onHeaderScrollPx = heroState::onScroll,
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
                                    ) { selected = visible.mapTo(HashSet()) { it.key } },
                                ),
                            ),
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
                }
                DetailOverlayBar(
                    onBack = back,
                    modifier = Modifier.align(Alignment.TopStart),
                    heroState = heroState,
                ) {
                    if (selected.isEmpty()) menu()
                }
            }
        }
        share?.let { batch ->
            ShareSheet(items = batch, defaultMode = prefs.shareMode, settings = prefs.settings,
                onDismiss = { share = null }, onShared = { selected = emptySet() })
        }
    }
}
