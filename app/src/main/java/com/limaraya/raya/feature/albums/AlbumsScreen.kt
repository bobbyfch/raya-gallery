package com.limaraya.raya.feature.albums

import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.components.GlassSurface
import com.limaraya.raya.ui.components.rememberBackdropState
import com.limaraya.raya.ui.components.backdropSource
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.limaraya.raya.ui.components.ScrollAwayHeader
import com.limaraya.raya.ui.components.rememberHeaderScrollState
import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.Album
import com.limaraya.raya.data.selectionFolders
import com.limaraya.raya.data.SelectionFolder
import com.limaraya.raya.data.DeviceAlbumsStore
import com.limaraya.raya.data.AlbumSort
import com.limaraya.raya.data.AlbumOrderEntry
import com.limaraya.raya.data.sortedAlbumIds
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.hapticType
import com.limaraya.raya.ui.components.rememberGridGestureModifier
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberGalleryDeletion
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
import com.limaraya.raya.ui.components.trashRequest
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    vm: RayaViewModel,
    onOpenAlbum: (Long) -> Unit,
    onAddAlbumToVault: ((Album) -> Unit)? = null,
) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val allItems by vm.items.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val deviceStore = remember(context.applicationContext) { DeviceAlbumsStore(context.applicationContext) }
    val createdFolders by deviceStore.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    val emptyCreatedFolders = androidx.compose.runtime.produceState(emptyList<SelectionFolder>(), allItems, createdFolders) {
        value = withContext(Dispatchers.Default) {
            val known = selectionFolders(allItems).mapTo(HashSet()) { it.volume to it.path }
            createdFolders.filterNot { (it.volume to it.path) in known }
        }
    }.value
    var creatingDeviceAlbum by rememberSaveable { mutableStateOf(false) }
    var organizingFolders by rememberSaveable { mutableStateOf(false) }
    var organizerTarget by remember { mutableStateOf<SelectionFolder?>(null) }
    val sorted = remember(albums, prefs.albumSort, prefs.albumOrder) {
        val byId = albums.associateBy(Album::bucketId)
        val entries = albums.map { album ->
            AlbumOrderEntry(album.bucketId, album.name, album.cover?.sortTimeMs ?: 0L,
                album.count, album.pinned)
        }
        sortedAlbumIds(entries, prefs.albumSort, prefs.albumOrder).mapNotNull(byId::get)
    }
    val visible = remember(sorted) { sorted.filterNot(Album::hidden) }
    val hidden = remember(sorted) { sorted.filter(Album::hidden) }
    val gridState = rememberLazyGridState()
    var dragPoint by remember { mutableStateOf<Offset?>(null) }
    var dropTarget by remember { mutableStateOf<Long?>(null) }

    fun move(source: Long, target: Long, section: List<Long>) {
        vm.updatePrefs { it.moveAlbum(section, source, target) }
    }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Ukuran decode cover album = lebar sel album (bucket 64px).
        val albumWidth = maxWidth.value
        val density = LocalDensity.current
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val handleWidthPx = with(density) { 48.dp.roundToPx() }
        val maxAlbumColumns = ((albumWidth - 16) / 64).toInt().coerceIn(1, 5)
        val albumColumns = prefs.settings.albumColumns.coerceIn(1, maxAlbumColumns)
        val coverSizePx = remember(albumColumns, albumWidth, density.density) {
            val cellDp = (albumWidth - 32f - 16f * (albumColumns - 1)) /
                albumColumns
            (ceil(cellDp * density.density / 64f) * 64).toInt().coerceIn(128, 1024)
        }
        // Limit the displayed columns without overwriting the saved preference on resize.
        val haptics = LocalHapticFeedback.current
        val albumPinchModifier = rememberGridGestureModifier(
            columns = albumColumns,
            minColumns = 1,
            maxColumns = maxAlbumColumns,
            selectionMode = false,
            onColumnsChange = vm::setAlbumColumns,
            onPinchStep = {
                if (prefs.settings.haptics) {
                    haptics.performHapticFeedback(
                        hapticType(prefs.settings.hapticIntensity, longPress = false),
                    )
                }
            },
            onDragSelect = null,
            flatIndexAt = null,
        )
        // Callback stabil agar AlbumCell yang tak berubah bisa di-skip.
        val onTogglePin = remember(vm) { { bucketId: Long -> vm.togglePinAlbum(bucketId) } }
        val onToggleHide = remember(vm) { { bucketId: Long -> vm.toggleHideAlbum(bucketId) } }

        val orderedMode = prefs.albumSort == AlbumSort.Custom
        fun keyId(key: Any): Long? = when (key) {
            is Long -> key
            is String -> if (key.startsWith("hidden-")) key.removePrefix("hidden-").toLongOrNull() else null
            else -> null
        }
        fun onDragBegin(id: Long, handlePoint: Offset) {
            val cell = gridState.layoutInfo.visibleItemsInfo.firstOrNull { keyId(it.key) == id } ?: return
            dragPoint = Offset(
                cell.offset.x + (if (rtl) 0 else cell.size.width - handleWidthPx) + handlePoint.x,
                cell.offset.y + handlePoint.y,
            )
            dropTarget = null
        }
        fun onDragging(delta: Offset, source: Long, allowed: Set<Long>) {
            val point = (dragPoint ?: return) + delta
            dragPoint = point
            dropTarget = gridState.layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { cell ->
                val id = keyId(cell.key)
                id?.takeIf {
                    it != source && it in allowed &&
                        point.x >= cell.offset.x && point.x < cell.offset.x + cell.size.width &&
                        point.y >= cell.offset.y && point.y < cell.offset.y + cell.size.height
                }
            }
        }
        fun endDrag(id: Long, section: List<Long>, commit: Boolean) {
            val target = dropTarget
            dragPoint = null
            dropTarget = null
            if (commit && target != null) move(id, target, section)
        }

        val topBackdrop = rememberBackdropState()
        val header = rememberHeaderScrollState()
        val refreshState = rememberPullToRefreshState()
        var topPx by remember { mutableStateOf(0) }
        val topGap = if (topPx == 0) 74.dp else with(density) { topPx.toDp() } + 6.dp
        Box(Modifier.fillMaxSize().clipToBounds().nestedScroll(header)) {
            val coldLoading = loading && albums.isEmpty() && emptyCreatedFolders.isEmpty()
            if (coldLoading) {
                GalleryLoading(Modifier.fillMaxSize().padding(top = topGap, bottom = 104.dp),
                    t("Loading albums", "Memuat album"))
            } else PullToRefreshBox(isRefreshing = refreshing, onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize().backdropSource(topBackdrop), state = refreshState,
                indicator = { PullToRefreshDefaults.Indicator(refreshState, refreshing,
                    Modifier.align(Alignment.TopCenter).padding(top = topGap)) },
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(albumColumns),
                    state = gridState,
                    userScrollEnabled = dragPoint == null,
                    modifier = Modifier.fillMaxSize().then(albumPinchModifier),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topGap, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (albums.isEmpty() && emptyCreatedFolders.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "albums-empty") {
                            Text(
                                t("No albums yet.", "Belum ada album."),
                                modifier = Modifier.padding(vertical = 10.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (orderedMode && albums.size > 1) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "custom-order-hint") {
                            Text(
                                t("Drag a handle or hold an album to move it.", "Geser pegangan atau tahan album untuk memindahkannya."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(visible, key = { it.bucketId }) { album ->
                        val section = remember(visible, album.pinned) {
                            visible.filter { it.pinned == album.pinned }.map(Album::bucketId)
                        }
                        AlbumCell(album, coverSizePx, onOpenAlbum, onTogglePin, onToggleHide, onAddAlbumToVault,
                            if (orderedMode) AlbumReorder(
                                section, dropTarget == album.bucketId, ::onDragBegin, ::onDragging, ::endDrag, ::move
                            ) else null)
                    }
                    items(emptyCreatedFolders, key = { folder -> "created:${folder.volume}:${folder.path}" }) { folder ->
                        Surface(
                            onClick = { organizerTarget = folder; organizingFolders = true },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RayaIcon(R.drawable.ic_raya_folder_light, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(folder.label, style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(t("Empty folder", "Folder kosong"), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (hidden.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "hidden-header") {
                            AlbumSectionTitle(t("Hidden from timeline", "Disembunyikan dari timeline"), Modifier.padding(top = 8.dp))
                        }
                        items(hidden, key = { "hidden-${it.bucketId}" }) { album ->
                            val section = remember(hidden, album.pinned) {
                                hidden.filter { it.pinned == album.pinned }.map(Album::bucketId)
                            }
                            AlbumCell(album, coverSizePx, onOpenAlbum, onTogglePin, onToggleHide, onAddAlbumToVault,
                                if (orderedMode) AlbumReorder(
                                    section, dropTarget == album.bucketId, ::onDragBegin, ::onDragging, ::endDrag, ::move
                                ) else null)
                        }
                    }
                }
            }
            ScrollAwayHeader(header, forceVisible = coldLoading || dragPoint != null) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth().onSizeChanged { topPx = it.height },
                    cornerRadius = 0.dp, contentPadding = 4.dp, elevation = 0.dp, softEdge = true,
                    backdrop = topBackdrop.takeUnless { prefs.settings.highContrast },
                    solid = prefs.settings.highContrast,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            t("Albums", "Album"),
                            Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        AlbumSortMenu(
                            selected = prefs.albumSort,
                            onSelect = { sort -> vm.updatePrefs { it.setAlbumSort(sort) } },
                            onOrganize = { organizerTarget = null; organizingFolders = true },
                        )
                        IconButton(onClick = { creatingDeviceAlbum = true }) {
                            RayaIcon(R.drawable.ic_raya_plus_light, t("New album", "Album baru"))
                        }
                    }
                }

            }
        }
    }
    if (creatingDeviceAlbum) CreateDeviceAlbumSheet(
        onDismiss = { creatingDeviceAlbum = false },
        onCreated = { folder ->
            creatingDeviceAlbum = false
            organizerTarget = folder
            vm.reload()
        },
    )
    if (organizingFolders) OrganizeFoldersSheet(
        libraryItems = allItems,
        savedFolders = createdFolders,
        onDismiss = { organizingFolders = false; organizerTarget = null },
        onChanged = { vm.reload() },
        initialTarget = organizerTarget,
    )
}

@Composable
private fun AlbumSectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

private val AlbumSort.label: String
    get() = when (this) {
        AlbumSort.Name -> t("Name (A–Z)", "Nama (A–Z)")
        AlbumSort.Newest -> t("Newest first", "Terbaru")
        AlbumSort.MostItems -> t("Most items", "Jumlah item")
        AlbumSort.Custom -> t("Custom order", "Urutan sendiri")
    }

@Composable
private fun AlbumSortMenu(selected: AlbumSort, onSelect: (AlbumSort) -> Unit, onOrganize: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp)) {
            RayaIcon(R.drawable.ic_raya_sort_ascending_light, t("Album options", "Opsi album"))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(t("Organize folders", "Rapikan folder")) },
                leadingIcon = { RayaIcon(R.drawable.ic_native_move, null) },
                onClick = { expanded = false; onOrganize() },
            )
            HorizontalDivider()
            Text(t("Sort folders", "Urutkan folder"), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium)
            AlbumSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(sort.label) },
                    trailingIcon = if (sort == selected) {
                        { RayaIcon(R.drawable.ic_raya_check_regular, t("Selected", "Terpilih")) }
                    } else null,
                    onClick = { expanded = false; onSelect(sort) },
                )
            }
        }
    }
}

private class AlbumReorder(
    val ids: List<Long>,
    val dropHere: Boolean,
    val begin: (Long, Offset) -> Unit,
    val drag: (Offset, Long, Set<Long>) -> Unit,
    val end: (Long, List<Long>, Boolean) -> Unit,
    val move: (Long, Long, List<Long>) -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCell(
    album: Album,
    coverSizePx: Int,
    onOpen: (Long) -> Unit,
    onTogglePin: (Long) -> Unit,
    onToggleHide: (Long) -> Unit,
    onAddAlbumToVault: ((Album) -> Unit)?,
    reorder: AlbumReorder?,
) {
    val id = album.bucketId
    var menu by remember { mutableStateOf(false) }
    val cellInteraction = remember(id) {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    val position = reorder?.ids?.indexOf(id) ?: -1
    val earlier = reorder?.ids?.getOrNull(position - 1)
    val later = if (position >= 0) reorder?.ids?.getOrNull(position + 1) else null
    val latestReorder by rememberUpdatedState(reorder)
    val allowedTargets = remember(reorder?.ids) { reorder?.ids.orEmpty().toSet() }
    val latestTargets by rememberUpdatedState(allowedTargets)
    val togglePinLabel = if (album.pinned) t("Unpin", "Lepas sematan") else t("Pin to top", "Sematkan di atas")
    val albumStatus = when {
        album.pinned && album.hidden -> t("Pinned, hidden from timeline", "Disematkan, disembunyikan dari timeline")
        album.pinned -> t("Pinned", "Disematkan")
        album.hidden -> t("Hidden from timeline", "Disembunyikan dari timeline")
        else -> null
    }
    val toggleHideLabel = if (album.hidden) t("Show in timeline", "Tampilkan di timeline")
        else t("Hide from timeline", "Sembunyikan dari timeline")
    val vaultLabel = t("Add album to Vault", "Simpan album ke Brankas")
    val earlierLabel = t("Move earlier", "Pindah lebih awal")
    val laterLabel = t("Move later", "Pindah lebih akhir")
    val shape = RoundedCornerShape(18.dp)

    Column(
        Modifier.fillMaxWidth()
            .pressScale(cellInteraction, pressedScale = 0.97f)
            .semantics {
                if (albumStatus != null) stateDescription = albumStatus
                customActions = buildList {
                    add(CustomAccessibilityAction(togglePinLabel) { onTogglePin(id); true })
                    add(CustomAccessibilityAction(toggleHideLabel) { onToggleHide(id); true })
                    if (onAddAlbumToVault != null && album.items.isNotEmpty()) {
                        add(CustomAccessibilityAction(vaultLabel) { onAddAlbumToVault(album); true })
                    }
                    if (reorder != null && earlier != null) {
                        add(CustomAccessibilityAction(earlierLabel) { reorder.move(id, earlier, reorder.ids); true })
                    }
                    if (reorder != null && later != null) {
                        add(CustomAccessibilityAction(laterLabel) { reorder.move(id, later, reorder.ids); true })
                    }
                }
            }
            .combinedClickable(
                interactionSource = cellInteraction,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onLongClickLabel = t("Album options", "Opsi album"),
                onClick = { onOpen(id) },
                onLongClick = { menu = true },
            ),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(shape)) {
            album.cover?.let { cover ->
                MediaThumb(
                    item = cover,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                    cornerRadius = 18,
                    sizePx = coverSizePx,
                )
            }
            if (reorder?.dropHere == true) {
                Box(Modifier.fillMaxSize().border(3.dp, MaterialTheme.colorScheme.primary, shape))
            }
            if (reorder != null && allowedTargets.size > 1) {
                Box(Modifier.align(Alignment.TopEnd).size(48.dp).pointerInput(id) {
                    detectDragGestures(
                        onDragStart = { point -> latestReorder?.begin?.invoke(id, point) },
                        onDragEnd = { latestReorder?.let { it.end(id, it.ids, true) } },
                        onDragCancel = { latestReorder?.let { it.end(id, it.ids, false) } },
                        onDrag = { change, delta ->
                            change.consume()
                            latestReorder?.drag?.invoke(delta, id, latestTargets)
                        },
                    )
                }, contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                            RayaIcon(R.drawable.raya_albums_drag, t("Reorder album", "Ubah urutan album"),
                                Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (album.pinned || album.hidden) {
                val pin = album.pinned
                Surface(
                    Modifier.align(Alignment.BottomStart).padding(6.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = if (pin) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                        RayaIcon(
                            if (pin) R.drawable.ic_raya_push_pin_fill else R.drawable.ic_visibility_off,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (pin) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Box(Modifier.align(Alignment.TopStart)) {
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(togglePinLabel) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_push_pin_fill, null) },
                        onClick = { onTogglePin(id); menu = false },
                    )
                    DropdownMenuItem(
                        text = { Text(toggleHideLabel) },
                        leadingIcon = { RayaIcon(R.drawable.ic_visibility_off, null) },
                        onClick = { onToggleHide(id); menu = false },
                    )
                    if (onAddAlbumToVault != null && album.items.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text(vaultLabel) },
                            leadingIcon = { RayaIcon(R.drawable.ic_shield, null) },
                            onClick = { menu = false; onAddAlbumToVault(album) },
                        )
                    }
                    if (reorder != null && earlier != null) {
                        DropdownMenuItem(text = { Text(earlierLabel) },
                            onClick = { reorder.move(id, earlier, reorder.ids); menu = false })
                    }
                    if (reorder != null && later != null) {
                        DropdownMenuItem(text = { Text(laterLabel) },
                            onClick = { reorder.move(id, later, reorder.ids); menu = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(album.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(t("${album.count} items", "${album.count} item"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    vm: RayaViewModel,
    bucketId: Long,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onSlideshow: (List<MediaItem>) -> Unit = {},
    onCollage: (List<MediaItem>) -> Unit = {},
    onTransfer: (List<MediaItem>) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    BackHandler(enabled = selected.isNotEmpty()) { vm.clearSelection() }
    val album = remember(albums, bucketId) {
        albums.firstOrNull { it.bucketId == bucketId }
    }
    val items = album?.items.orEmpty()
    val photos = remember(items) { items.filterNot(MediaItem::isVideo) }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var showAlbumActions by remember { mutableStateOf(false) }
    var shareItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    val deleteItems = rememberGalleryDeletion(prefs.settings, { complete ->
        if (complete) vm.clearSelection()
        vm.reload()
    })

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                RayaIcon(R.drawable.ic_raya_arrow_left_regular, contentDescription = t("Back", "Kembali"))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    album?.name ?: t("Album", "Album"),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    t("${album?.count ?: 0} items", "${album?.count ?: 0} item"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected.isEmpty() && items.isNotEmpty()) {
                Box {
                    IconButton(onClick = { showAlbumActions = true }) {
                        RayaIcon(R.drawable.ic_raya_dots_three_vertical_light, t("Album actions", "Aksi album"))
                    }
                    DropdownMenu(expanded = showAlbumActions, onDismissRequest = { showAlbumActions = false }) {
                        DropdownMenuItem(
                            text = { Text(t("Play slideshow", "Putar tayangan")) },
                            leadingIcon = { RayaIcon(R.drawable.ic_slideshow, null) },
                            onClick = { showAlbumActions = false; onSlideshow(items) },
                        )
                        if (photos.size >= 2) {
                            DropdownMenuItem(
                                text = { Text(t("Make collage", "Buat kolase")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_dashboard, null) },
                                onClick = { showAlbumActions = false; onCollage(photos) },
                            )
                        }
                    }
                }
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
                onDragSelect = { anchor, current, isStart, forceAdd ->
                    vm.dragSelect(items, anchor, current, isStart, forceAdd)
                },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                returnKey = vm.pendingReturnKey,
                onReturnConsumed = { vm.pendingReturnKey = null },
                contentPadding = PaddingValues(
                    start = 2.dp, end = 2.dp, top = 2.dp,
                    bottom = if (selected.isNotEmpty()) 104.dp else 24.dp,
                ),
                emptyContent = {
                    EmptyState(
                        title = t("Album is empty", "Album kosong"),
                        message = t("No media in this album.", "Tidak ada media di album ini."),
                    )
                },
            )
            }
            val selectedItems = remember(items, selected) {
                vm.selectedItems(items)
            }
            RouteSelectionBar(
                state = if (selectedItems.isEmpty()) {
                    null
                } else {
                    SelectionBarState(
                        count = selectedItems.size,
                        onClose = vm::clearSelection,
                        actions = listOf(
                            SelectionAction(
                                SelectionActionId.Bagikan, R.drawable.ic_raya_share_network_regular,
                                t("Share", "Bagikan"),
                            ) { shareItems = selectedItems },
                            SelectionAction(
                                SelectionActionId.Favorit,
                                R.drawable.ic_raya_heart_fill, t("Favorites", "Favorit"),
                            ) {
                                vm.setFavoritesFor(selectedItems, favorite = true)
                                vm.clearSelection()
                            },
                            SelectionAction(
                                SelectionActionId.Arsip, R.drawable.ic_archive,
                                t("Archive", "Arsip"),
                            ) {
                                vm.setArchivedFor(selectedItems, archived = true)
                                vm.clearSelection()
                            },
                            SelectionAction(
                                SelectionActionId.Hapus, R.drawable.ic_raya_trash_regular,
                                t("Delete", "Hapus"), destructive = true,
                            ) { deleteItems(selectedItems) },
                            SelectionAction(
                                SelectionActionId.PilihSemua,
                                R.drawable.ic_done_all, t("Select all", "Pilih semua"),
                            ) { vm.selectAll(items) },
                            SelectionAction(
                                SelectionActionId.PindahSalin,
                                R.drawable.ic_native_move,
                                t("Move or save", "Pindah atau simpan"),
                            ) { onTransfer(selectedItems.toList()) },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    vm: RayaViewModel,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val trashed by vm.trashed.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    BackHandler(enabled = selected.isNotEmpty()) { vm.clearSelection() }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val launchRequest = rememberMediaRequestLauncher { ok ->
        if (ok) {
            vm.clearSelection()
            vm.reload()
        }
    }

    val deleteItems = rememberGalleryDeletion(prefs.settings, { complete ->
        if (complete) vm.clearSelection()
        vm.reload()
    }, forcePermanent = true)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                RayaIcon(R.drawable.ic_raya_arrow_left_regular, contentDescription = t("Back", "Kembali"))
            }
            Column(Modifier.weight(1f)) {
                Text(t("Trash", "Sampah"), style = MaterialTheme.typography.titleLarge)
                Text(
                    t("Android sets how long items stay here.", "Android menentukan berapa lama item disimpan."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (trashed.isNotEmpty()) {
                TextButton(onClick = { deleteItems(trashed) }) {
                    Text(t("Empty", "Kosongkan"))
                }
            }
        }
        Box(Modifier.weight(1f)) {
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
            MediaGrid(
                items = trashed,
                columns = prefs.columns,
                grouped = false,
                onColumnsChange = vm::setColumns,
                favorites = emptySet(),
                settings = prefs.settings,
                selected = selected,
                selectionMode = selected.isNotEmpty(),
                onOpen = { item -> onOpenViewer(trashed, item) },
                onToggleSelect = vm::toggleSelect,
                onStartSelection = vm::startSelection,
                onDragSelect = { anchor, current, isStart, forceAdd ->
                    vm.dragSelect(trashed, anchor, current, isStart, forceAdd)
                },
                contentPadding = PaddingValues(
                    start = 2.dp, end = 2.dp, top = 2.dp,
                    bottom = if (selected.isNotEmpty()) 104.dp else 24.dp,
                ),
                emptyContent = {
                    EmptyState(
                        title = t("Trash is empty", "Sampah kosong"),
                        message = t("Items you delete stop here first.", "Item yang kamu hapus akan singgah di sini dulu."),
                    )
                },
            )
            }
            val chosen = remember(trashed, selected) { vm.selectedItems(trashed) }
            val daysLeft = remember(chosen) {
                chosen.minOfOrNull { it.trashExpiresSec }
                    ?.takeIf { it > 0 }
                    ?.let {
                        TimeUnit.SECONDS.toDays(
                            it - System.currentTimeMillis() / 1000,
                        ).coerceAtLeast(0)
                    }
            }
            RouteSelectionBar(
                state = if (chosen.isEmpty()) {
                    null
                } else {
                    SelectionBarState(
                        count = chosen.size,
                        onClose = vm::clearSelection,
                        subtitle = if (
                            daysLeft != null && prefs.settings.trashShowDaysLeft
                        ) {
                            t("±$daysLeft days left", "Sisa ±$daysLeft hari")
                        } else {
                            null
                        },
                        actions = listOf(
                            SelectionAction(
                                SelectionActionId.Pulihkan,
                                R.drawable.ic_raya_arrow_counter_clockwise_regular, t("Restore", "Pulihkan"),
                            ) {
                                launchRequest(
                                    trashRequest(context, chosen, trash = false),
                                )
                            },
                            SelectionAction(
                                SelectionActionId.HapusPermanen,
                                R.drawable.ic_delete_forever, t("Delete forever", "Hapus permanen"),
                                destructive = true,
                            ) {
                                deleteItems(chosen)
                            },
                            SelectionAction(
                                SelectionActionId.PilihSemua,
                                R.drawable.ic_done_all, t("Select all", "Pilih semua"),
                            ) { vm.selectAll(trashed) },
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
}
