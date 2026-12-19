package com.limaraya.raya.feature.albums

import com.limaraya.raya.ui.components.GlassSurface
import com.limaraya.raya.ui.components.rememberBackdropState
import com.limaraya.raya.ui.components.backdropSource
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.ui.layout.onSizeChanged
import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.data.evalSmartAlbum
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
import com.limaraya.raya.ui.components.deleteRequest
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
import com.limaraya.raya.ui.components.trashRequest
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    vm: RayaViewModel,
    visibleLibraryItems: List<MediaItem>,
    onOpenAlbum: (Long) -> Unit,
    onOpenVault: () -> Unit,
    onAddAlbumToVault: ((Album) -> Unit)? = null,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit = { _, _ -> },
    onSlideshow: (List<MediaItem>) -> Unit = {},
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
    val smartAlbums by vm.smartAlbums.collectAsStateWithLifecycle()
    val itemMeta by vm.itemMeta.collectAsStateWithLifecycle()
    var editedSmart by remember { mutableStateOf<SmartAlbum?>(null) }
    var openSmartId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteSmartId by rememberSaveable { mutableStateOf<String?>(null) }
    val startSmart: (SmartAlbumTemplate?) -> Unit = { template ->
        editedSmart = SmartAlbum(
            UUID.randomUUID().toString(), template?.title.orEmpty(), template?.query.orEmpty(),
        )
    }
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

        val smartColumns = if (albumWidth >= 600 && density.fontScale <= 1.3f) 2 else 1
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
        val refreshState = rememberPullToRefreshState()
        var topPx by remember { mutableStateOf(0) }
        val topGap = if (topPx == 0) 74.dp else with(density) { topPx.toDp() } + 16.dp
        Box(Modifier.fillMaxSize()) {
            PullToRefreshBox(isRefreshing = refreshing, onRefresh = vm::refresh,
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
                            if (loading) {
                                Box(Modifier.fillMaxWidth().heightIn(min = 80.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            } else {
                                Text(
                                    t("No photo or video folders.", "Belum ada folder foto atau video."),
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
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
                                RayaIcon(R.drawable.ic_photo_album, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(folder.label, style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(t("Empty folder", "Folder kosong"), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (prefs.settings.showSmartAlbums && smartAlbums.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "smart-header") {
                            AlbumSectionTitle(t("Smart albums", "Album pintar"))
                        }
                        items(
                            smartAlbums.chunked(smartColumns),
                            key = { batch -> "smart-${batch.first().id}" },
                            span = { GridItemSpan(maxLineSpan) },
                        ) { batch ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                batch.forEach { smart ->
                                    androidx.compose.runtime.key(smart.id) {
                                        SmartAlbumTile(
                                            smart = smart,
                                            modifier = Modifier.weight(1f),
                                            onOpen = { openSmartId = smart.id },
                                            onEdit = { editedSmart = smart },
                                            onDelete = { deleteSmartId = smart.id },
                                        )
                                    }
                                }
                                repeat(smartColumns - batch.size) { Spacer(Modifier.weight(1f)) }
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
            GlassSurface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                    .onSizeChanged { topPx = it.height },
                cornerRadius = 27.dp, contentPadding = 4.dp,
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
                    IconButton(onClick = onOpenVault) {
                        RayaIcon(R.drawable.ic_shield, t("Vault", "Brankas"))
                    }
                    AlbumSortMenu(
                        selected = prefs.albumSort,
                        onSelect = { sort -> vm.updatePrefs { it.setAlbumSort(sort) } },
                        onOrganize = { organizerTarget = null; organizingFolders = true },
                    )
                    AlbumCreateMenu(prefs.settings.showSmartAlbums, { creatingDeviceAlbum = true }, startSmart)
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
    val currentSmart = smartAlbums.firstOrNull { it.id == openSmartId }
    currentSmart?.let { smart ->
        SmartAlbumContents(
            smart = smart,
            allItems = visibleLibraryItems,
            itemMeta = itemMeta,
            onDismiss = { openSmartId = null },
            onEdit = { editedSmart = smart },
            onDelete = { deleteSmartId = smart.id },
            onOpen = { results, item ->
                openSmartId = null
                onOpenViewer(results, item)
            },
            onSlideshow = { results ->
                openSmartId = null
                onSlideshow(results)
            },
        )
    }
    editedSmart?.let { draft ->
        androidx.compose.runtime.key(draft.id) {
            SmartAlbumEditor(
                draft = draft,
                editing = smartAlbums.any { it.id == draft.id },
                allItems = visibleLibraryItems,
                itemMeta = itemMeta,
                onDismiss = { editedSmart = null },
                onSave = {
                    vm.saveSmartAlbum(it)
                    editedSmart = null
                },
            )
        }
    }
    smartAlbums.firstOrNull { it.id == deleteSmartId }?.let { smart ->
        AlertDialog(
            onDismissRequest = { deleteSmartId = null },
            title = { Text(t("Delete smart album?", "Hapus album pintar?")) },
            text = { Text(t("Photos and videos stay on your device.", "Foto dan video tetap ada di perangkat.")) },
            dismissButton = { TextButton(onClick = { deleteSmartId = null }) { Text(t("Cancel", "Batal")) } },
            confirmButton = {
                TextButton(onClick = {
                    if (openSmartId == smart.id) openSmartId = null
                    deleteSmartId = null
                    vm.deleteSmartAlbum(smart.id)
                }) { Text(t("Delete", "Hapus"), color = MaterialTheme.colorScheme.error) }
            },
        )
    }
}

private enum class SmartAlbumTemplate(val query: String) {
    RecentVideos("video minggu ini"), Screenshots("screenshot"), LargeFiles(">50mb");

    val title: String
        get() = when (this) {
            RecentVideos -> t("Last 7 days · Videos", "7 hari terakhir · Video")
            Screenshots -> t("Screenshots", "Tangkapan layar")
            LargeFiles -> t("50 MB or more", "Minimal 50 MB")
        }

    val icon: Int
        get() = when (this) {
            RecentVideos -> R.drawable.ic_movie
            Screenshots -> R.drawable.ic_screenshot_monitor
            LargeFiles -> R.drawable.ic_photo_album
        }
}

private fun displaySmartRule(query: String): String =
    SmartAlbumTemplate.entries.firstOrNull { query.equals(it.query, ignoreCase = true) }?.title ?: query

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
            RayaIcon(R.drawable.ic_sort, t("Album options", "Opsi album"))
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
                        { RayaIcon(R.drawable.ic_check, t("Selected", "Terpilih")) }
                    } else null,
                    onClick = { expanded = false; onSelect(sort) },
                )
            }
        }
    }
}

@Composable
private fun AlbumCreateMenu(showSmart: Boolean, onCreateFolder: () -> Unit, onCreate: (SmartAlbumTemplate?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(48.dp),
        ) {
            RayaIcon(R.drawable.raya_smart_add, t("New album", "Album baru"),
                tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(t("New device folder", "Folder baru di perangkat")) },
                leadingIcon = { RayaIcon(R.drawable.ic_photo_album, null) },
                onClick = { expanded = false; onCreateFolder() },
            )
            if (showSmart) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(t("New smart album", "Album pintar baru")) },
                    leadingIcon = { RayaIcon(R.drawable.raya_smart_album, null) },
                    onClick = { expanded = false; onCreate(null) },
                )
                androidx.compose.material3.HorizontalDivider()
                SmartAlbumTemplate.entries.forEach { template ->
                    DropdownMenuItem(
                        text = { Text(template.title) },
                        leadingIcon = { RayaIcon(template.icon, null) },
                        onClick = { expanded = false; onCreate(template) },
                    )
                }
            }

        }
    }
}

@Composable
private fun SmartAlbumTile(
    smart: SmartAlbum,
    modifier: Modifier,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).heightIn(min = 68.dp).semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(t("Edit album", "Edit album")) { onEdit(); true },
                        CustomAccessibilityAction(t("Delete album", "Hapus album")) { onDelete(); true },
                    )
                }.combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = t("Album options", "Opsi album"),
                    onLongClick = { menu = true },
                    onClick = onOpen,
                ).padding(vertical = 10.dp, horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RayaIcon(R.drawable.raya_smart_album, null, Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(smart.name, style = MaterialTheme.typography.titleSmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(displaySmartRule(smart.query), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box { SmartAlbumMenu(menu, { menu = false }, onEdit, onDelete) }
        }
    }
}

@Composable
private fun SmartAlbumMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSlideshow: (() -> Unit)? = null,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(t("Edit album", "Edit album")) },
            leadingIcon = { RayaIcon(R.drawable.ic_tune, null) },
            onClick = { onDismiss(); onEdit() },
        )
        if (onSlideshow != null) {
            DropdownMenuItem(
                text = { Text(t("Slideshow", "Tayangan foto")) },
                leadingIcon = { RayaIcon(R.drawable.ic_slideshow, null) },
                onClick = { onDismiss(); onSlideshow() },
            )
        }
        DropdownMenuItem(
            text = { Text(t("Delete album", "Hapus album")) },
            leadingIcon = { RayaIcon(R.drawable.ic_delete, null) },
            onClick = { onDismiss(); onDelete() },
        )
    }
}

@Composable
private fun SmartAlbumEditor(
    draft: SmartAlbum,
    editing: Boolean,
    allItems: List<MediaItem>,
    itemMeta: Map<String, ItemMeta>,
    onDismiss: () -> Unit,
    onSave: (SmartAlbum) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(draft.name) }
    var query by rememberSaveable { mutableStateOf(draft.query) }
    val rule = query.trim()
    val count by produceState<Int?>(null, rule, allItems, itemMeta) {
        value = null
        if (rule.isNotBlank()) {
            delay(250)
            value = withContext(Dispatchers.Default) { evalSmartAlbum(rule, allItems, itemMeta).size }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing) t("Edit album", "Edit album") else t("New smart album", "Album pintar baru")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(100) },
                    label = { Text(t("Name", "Nama")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(250) },
                    label = { Text(t("Search rule", "Filter pencarian")) }, singleLine = true,
                    placeholder = { Text(t("e.g. screenshot or >50mb", "Mis. screenshot atau >50mb")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    count?.let { t("$it matching items", "$it item cocok") }
                        ?: if (rule.isNotBlank()) t("Checking…", "Memeriksa…")
                        else t("Matches update automatically.", "Hasil diperbarui otomatis."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = rule.isNotBlank() && name.isNotBlank(),
                onClick = { onSave(draft.copy(name = name.trim(), query = rule)) },
            ) { Text(t("Save", "Simpan")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) } },
    )
}

@Composable
private fun SmartAlbumContents(
    smart: SmartAlbum,
    allItems: List<MediaItem>,
    itemMeta: Map<String, ItemMeta>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onSlideshow: (List<MediaItem>) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val revision = remember(smart.query, allItems, itemMeta) { Any() }
    val latest by produceState<Pair<Any, List<MediaItem>>?>(null, revision) {
        value = withContext(Dispatchers.Default) { revision to evalSmartAlbum(smart.query, allItems, itemMeta) }
    }
    val output = latest?.takeIf { it.first === revision }?.second
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        RayaIcon(R.drawable.ic_arrow_back, t("Back", "Kembali"))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(smart.name, Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(displaySmartRule(smart.query),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            RayaIcon(R.drawable.ic_tune, t("Album options", "Opsi album"))
                        }
                        SmartAlbumMenu(
                            menu, { menu = false }, onEdit, onDelete,
                            onSlideshow = output?.takeIf { it.isNotEmpty() }?.let { items ->
                                { onSlideshow(items) }
                            },
                        )
                    }
                }
                val results = output
                if (results == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else if (results.isEmpty()) {
                    EmptyState(
                        title = t("No matches yet", "Belum ada yang cocok"),
                        message = t("Edit the search rule to include more.", "Edit filter untuk menampilkan lebih banyak."),
                        icon = R.drawable.raya_smart_album,
                    )
                } else {
                    val thumbnailPx = with(LocalDensity.current) { 128.dp.roundToPx() }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 104.dp),
                            modifier = Modifier.widthIn(max = 1080.dp).fillMaxSize(),
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(results, key = { it.key }) { item ->
                                MediaThumb(
                                    item = item,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(role = Role.Button) { onOpen(results, item) },
                                    contentDescription = item.name,
                                    cornerRadius = 8,
                                    sizePx = thumbnailPx,
                                )
                            }
                        }
                    }
                }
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
                            if (pin) R.drawable.ic_push_pin else R.drawable.ic_visibility_off,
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
                        leadingIcon = { RayaIcon(R.drawable.ic_push_pin, null) },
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
    val context = LocalContext.current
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
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                RayaIcon(R.drawable.ic_arrow_back, contentDescription = t("Back", "Kembali"))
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
                        RayaIcon(R.drawable.ic_more_vert, t("Album actions", "Aksi album"))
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
                                SelectionActionId.Bagikan, R.drawable.ic_share,
                                t("Share", "Bagikan"),
                            ) { shareItems = selectedItems },
                            SelectionAction(
                                SelectionActionId.Favorit,
                                R.drawable.ic_favorite, t("Favorites", "Favorit"),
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
                                SelectionActionId.Hapus, R.drawable.ic_delete,
                                t("Move to Trash", "Ke Sampah"), destructive = true,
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
    var confirmEmpty by remember { mutableStateOf(false) }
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
                .padding(start = 4.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                RayaIcon(R.drawable.ic_arrow_back, contentDescription = t("Back", "Kembali"))
            }
            Column(Modifier.weight(1f)) {
                Text(t("Trash", "Sampah"), style = MaterialTheme.typography.titleLarge)
                Text(
                    t("Android permanently deletes items automatically (±30 days)", "Item dihapus permanen otomatis oleh Android (±30 hari)"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (trashed.isNotEmpty()) {
                TextButton(onClick = {
                    if (prefs.settings.confirmPermanentDelete) {
                        confirmEmpty = true
                    } else if (trashed.isNotEmpty()) {
                        launchRequest(deleteRequest(context, trashed))
                    }
                }) {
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
                                R.drawable.ic_restore_from_trash, t("Restore", "Pulihkan"),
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
                                launchRequest(deleteRequest(context, chosen))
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

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text(t("Empty trash?", "Kosongkan sampah?")) },
            text = {
                Text(
                    t(
                        "${trashed.size} items will be deleted permanently " +
                            "and cannot be undone.",
                        "${trashed.size} item akan dihapus permanen dan " +
                            "tidak bisa dikembalikan.",
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEmpty = false
                        if (trashed.isNotEmpty()) {
                            launchRequest(deleteRequest(context, trashed))
                        }
                    },
                ) { Text(t("Delete permanently", "Hapus permanen")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
}
