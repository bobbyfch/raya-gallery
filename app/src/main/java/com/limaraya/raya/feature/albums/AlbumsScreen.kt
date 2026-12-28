package com.limaraya.raya.feature.albums

import com.limaraya.raya.feature.collections.BatchTagDialog
import com.limaraya.raya.feature.collections.BatchFileEditDialog
import com.limaraya.raya.feature.collections.BatchFileSession
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaReopenEffect
import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.components.PresentationSnapshot
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.components.CenteredGalleryBar
import com.limaraya.raya.ui.components.GalleryBarTitle
import com.limaraya.raya.feature.collections.ProfileDrawerButton
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.ChromeCircleButton
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import com.limaraya.raya.ui.components.GalleryScrollLayout
import com.limaraya.raya.ui.components.leadingGridDepthPx
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import com.limaraya.raya.ui.components.galleryBottomInset
import com.limaraya.raya.ui.components.rememberHeaderScrollState
import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import com.limaraya.raya.data.GalleryPreviewPolicy
import com.limaraya.raya.ui.components.rememberGalleryPowerSave
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api as Material3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.Album
import com.limaraya.raya.data.AlbumRemovalTarget
import com.limaraya.raya.data.physicalAlbumRemovalTarget
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.data.selectionFolders
import com.limaraya.raya.data.SelectionFolder
import com.limaraya.raya.data.AlbumCoverStore
import com.limaraya.raya.data.CoverChoice
import com.limaraya.raya.data.albumCoverOwners
import com.limaraya.raya.data.bucketCoverOwner
import com.limaraya.raya.data.collectionFolderKey
import com.limaraya.raya.data.coverIdentity
import com.limaraya.raya.data.folderCoverOwner
import com.limaraya.raya.data.folderCoverResets
import com.limaraya.raya.data.resolveAlbumCover
import com.limaraya.raya.data.DeviceAlbumsStore
import com.limaraya.raya.data.AlbumSort
import com.limaraya.raya.data.AlbumOrderEntry
import com.limaraya.raya.data.SearchMediaSource
import com.limaraya.raya.data.searchMediaSource
import com.limaraya.raya.data.sortedAlbumIds
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.DetailGlassPill
import com.limaraya.raya.ui.components.DetailHero
import com.limaraya.raya.ui.components.DetailOverlayBar
import com.limaraya.raya.ui.components.rememberDetailHeroState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.hapticType
import com.limaraya.raya.ui.components.rememberGridGestureModifier
import com.limaraya.raya.data.ALBUM_COVER_CORNER_DP
import com.limaraya.raya.data.ALBUM_GRID_EDGE_DP
import com.limaraya.raya.data.ALBUM_GRID_GAP_DP
import com.limaraya.raya.data.adaptiveAlbumColumnLimit
import com.limaraya.raya.data.adaptiveAlbumColumns
import com.limaraya.raya.data.compactGridBadges
import com.limaraya.raya.ui.components.AlbumCoverStatusBadge
import com.limaraya.raya.ui.components.AlbumGridCaption
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.feature.viewer.canComparePhotos
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.selectionMembership
import com.limaraya.raya.ui.components.favoriteSelectionActions
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberGalleryDeletion
import com.limaraya.raya.ui.components.rememberBrokerConsent
import com.limaraya.raya.ui.components.launchJournaled
import com.limaraya.raya.ui.components.clearJournal
import com.limaraya.raya.ui.components.consentBusyText
import com.limaraya.raya.ui.components.trashRequest
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    vm: RayaViewModel,
    onOpenAlbum: (Long) -> Unit,
    onAddAlbumToVault: ((Album) -> Unit)? = null,
    bottomDockVisible: Boolean = true,
    statusUnderlay: Boolean = false,
    embedded: Boolean = false,
    topInset: Dp = 0.dp,
    onOpenProfileDrawer: () -> Unit = {},
) {
    val snapshot by vm.albumSnapshot.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val allItems by vm.items.collectAsStateWithLifecycle()
    val prepared = snapshot?.takeIf {
        it.source === allItems && it.pinned == prefs.pinnedBuckets && it.hidden == prefs.hiddenBuckets
    }
    val albums = prepared?.albums.orEmpty()
    fun liveAlbum(id: Long): Album? {
        val livePrefs = vm.prefs.value
        return vm.albumSnapshot.value?.takeIf {
            it.source === vm.items.value && it.pinned == livePrefs.pinnedBuckets && it.hidden == livePrefs.hiddenBuckets
        }?.albums?.firstOrNull { it.bucketId == id }
    }
    val context = LocalContext.current
    val coverStore = remember(context.applicationContext) { AlbumCoverStore(context.applicationContext) }
    val albumCovers by coverStore.covers.collectAsStateWithLifecycle(initialValue = emptyMap())
    val trashedItems by vm.trashed.collectAsStateWithLifecycle()
    val libraryComplete by vm.libraryComplete.collectAsStateWithLifecycle()
    val coverScope = rememberCoroutineScope()
    var coverPickAlbumId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Reset tersimpan hanya atas bukti definitif (arsip/sampah/pindah/
    // id dipakai ulang). Absen saja tidak menghapus: SD belum terpasang
    // dan izin terbatas tidak bisa dibedakan dari terhapus/brankas,
    // render sudah jatuh ke sampul bawaan selama absen.
    LaunchedEffect(allItems, trashedItems, albumCovers, prefs.archived, libraryComplete) {
        if (albumCovers.isEmpty() || !libraryComplete) return@LaunchedEffect
        val resets = withContext(Dispatchers.Default) {
            folderCoverResets(
                albumCovers,
                allItems.map { it.coverIdentity(it.key in prefs.archived) },
                trashedItems.map { it.coverIdentity() },
                prefs.archived,
            )
        }
        if (resets.isNotEmpty()) coverStore.clearCovers(resets)
    }
    fun pickCover(album: Album) {
        if (liveAlbum(album.bucketId)?.items?.isNotEmpty() == true) {
            coverPickAlbumId = album.bucketId
        }
    }
    fun resetCover(album: Album) {
        val live = liveAlbum(album.bucketId) ?: return
        val owners = albumCoverOwners(live).filter { it in albumCovers }.toSet()
        if (owners.isNotEmpty()) coverScope.launch { coverStore.clearCovers(owners) }
    }
    val deviceStore = remember(context.applicationContext) { DeviceAlbumsStore(context.applicationContext) }
    val createdFolders by deviceStore.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    val foldersRevision = remember(allItems, createdFolders) { Any() }
    val preparedFolders by produceState<PresentationSnapshot<List<SelectionFolder>>?>(null, foldersRevision) {
        value = withContext(Dispatchers.Default) {
            // No need to walk the whole library when no empty folders were created in Raya.
            val remaining = if (createdFolders.isEmpty()) emptyList() else {
                val known = selectionFolders(allItems).mapTo(HashSet()) { it.volume to it.path }
                createdFolders.filterNot { (it.volume to it.path) in known }
            }
            PresentationSnapshot(foldersRevision, remaining)
        }
    }
    val emptyCreatedFolders = preparedFolders?.currentFor(foldersRevision).orEmpty()
    var creatingDeviceAlbum by rememberSaveable { mutableStateOf(false) }
    var organizingFolders by rememberSaveable { mutableStateOf(false) }
    var organizerTarget by remember { mutableStateOf<SelectionFolder?>(null) }
    var removalTarget by remember { mutableStateOf<AlbumRemovalTarget?>(null) }
    var removalError by remember { mutableStateOf(false) }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaReopenEffect("organize-folders", organizingFolders) { organizingFolders = true }
    listOf("album-removal-move", "album-removal-trash", "album-removal-tree").forEach { owner ->
        RayaReopenEffect(owner, removalTarget != null) {
            pickerHost?.peekSessionDraft<AlbumRemovalSession>(owner)
                ?.let { removalTarget = it.target }
        }
    }
    fun manageCurrent(album: Album) {
        val target = liveAlbum(album.bucketId)?.let(::physicalAlbumRemovalTarget)
        if (target != null) removalTarget = target else removalError = true
    }
    val sorted = remember(albums, prefs.albumSort, prefs.albumOrder) {
        val byId = albums.associateBy(Album::bucketId)
        val entries = albums.map { album ->
            AlbumOrderEntry(album.bucketId, album.name, album.cover?.sortTimeMs ?: 0L,
                album.count, album.pinned, isEssentialAlbum(album))
        }
        sortedAlbumIds(entries, prefs.albumSort, prefs.albumOrder).mapNotNull(byId::get)
    }
    val visible = remember(sorted) { sorted.filterNot(Album::hidden) }
    val hidden = remember(sorted) { sorted.filter(Album::hidden) }
    val reorderSections = remember(sorted) {
        sorted.groupBy { it.hidden to it.pinned }.mapValues { (_, albums) -> albums.map(Album::bucketId) }
    }
    val visiblePinned = remember(visible) { visible.takeWhile(Album::pinned) }
    val visibleRest = remember(visible) { visible.drop(visiblePinned.size) }
    val essentials = remember(visibleRest, prefs.albumSort) {
        if (prefs.albumSort == AlbumSort.Essential) visibleRest.filter(::isEssentialAlbum) else emptyList()
    }
    val otherAlbums = remember(visibleRest, essentials) {
        if (essentials.isEmpty()) visibleRest else visibleRest - essentials.toSet()
    }
    val gridState = rememberLazyGridState()
    var dragPoint by remember { mutableStateOf<Offset?>(null) }
    var dropTarget by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(prepared?.source) {
        dragPoint = null
        dropTarget = null
    }

    fun move(source: Long, target: Long, section: List<Long>) {
        if (liveAlbum(source) != null && liveAlbum(target) != null) {
            vm.updatePrefs { it.moveAlbum(section, source, target) }
        }
    }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Ukuran decode cover album = lebar sel album (bucket 64px).
        val albumWidth = maxWidth.value
        val density = LocalDensity.current
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val handleWidthPx = with(density) { 48.dp.roundToPx() }
        val maxAlbumColumns = adaptiveAlbumColumnLimit(albumWidth.toInt())
        val minAlbumColumns = adaptiveAlbumColumns(2, albumWidth.toInt(), maxHeight.value.toInt(), density.fontScale * prefs.settings.fontScale)
        val albumColumns = adaptiveAlbumColumns(
            prefs.settings.albumColumns, albumWidth.toInt(), maxHeight.value.toInt(), density.fontScale * prefs.settings.fontScale,
        )
        val cellDp = (albumWidth - ALBUM_GRID_EDGE_DP * 2 - ALBUM_GRID_GAP_DP * (albumColumns - 1)) / albumColumns
        val compactBadges = compactGridBadges(cellDp, density.fontScale)
        val coverSizePx = remember(albumColumns, albumWidth, density.density) {
            (ceil(cellDp * density.density / 64f) * 64).toInt().coerceIn(128, 1024)
        }
        val powerSave = rememberGalleryPowerSave()
        val coverPolicy = remember(prefs.settings.galleryPerformance, powerSave, coverSizePx) {
            GalleryPreviewPolicy.resolve(prefs.settings.galleryPerformance, powerSave, coverSizePx)
        }
        // Limit the displayed columns without overwriting the saved preference on resize.
        val haptics = LocalHapticFeedback.current
        val albumPinchModifier = rememberGridGestureModifier(
            columns = albumColumns,
            minColumns = minAlbumColumns,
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
        val openCurrent: (Long) -> Unit = { id -> if (liveAlbum(id) != null) onOpenAlbum(id) }
        val onTogglePin = remember(vm) { { bucketId: Long -> if (liveAlbum(bucketId) != null) vm.togglePinAlbum(bucketId) } }
        val onToggleHide = remember(vm) { { bucketId: Long -> if (liveAlbum(bucketId) != null) vm.toggleHideAlbum(bucketId) } }
        val vaultCurrent = onAddAlbumToVault?.let { action ->
            { album: Album -> liveAlbum(album.bucketId)?.let(action); Unit }
        }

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

        val header = rememberHeaderScrollState()
        LaunchedEffect(gridState, header) {
            snapshotFlow { leadingGridDepthPx(gridState.layoutInfo) }
                .collectLatest(header::setLeadingContentDepth)
        }
        val bottomInset = galleryBottomInset(bottomDockVisible, prefs.settings.largeTouchTargets, prefs.settings.bottomBarLabels)
        val refreshState = rememberPullToRefreshState()
        val coldLoading = prepared == null || (loading && albums.isEmpty() && emptyCreatedFolders.isEmpty())
        GalleryScrollLayout(
            state = header,
            statusUnderlay = statusUnderlay,
            highContrast = prefs.settings.highContrast,
            forceVisible = coldLoading || (albums.isEmpty() && emptyCreatedFolders.isEmpty()),
            header = {
                Box(Modifier.fillMaxWidth()) {
                    CenteredGalleryBar(
                        paintSurface = !statusUnderlay,
                        highContrast = prefs.settings.highContrast,
                        root = !embedded,
                        hasStart = !embedded,
                        start = { ProfileDrawerButton(onOpenProfileDrawer) },
                        end = {
                            AlbumSortMenu(
                                selected = prefs.albumSort,
                                onSelect = { sort -> vm.updatePrefs { it.setAlbumSort(sort) } },
                                onOrganize = { organizerTarget = null; organizingFolders = true },
                            )
                            IconButton(onClick = { creatingDeviceAlbum = true }) {
                                RayaIcon(R.drawable.ic_raya_plus_light, t("New album", "Album baru"))
                            }
                        },
                    ) {
                        if (!embedded) GalleryBarTitle(t("Albums", "Album"))
                    }
                }
            },
            body = { chromeInset ->
            Box(Modifier.fillMaxSize()) {
                if (coldLoading) {
                    GalleryLoading(Modifier.fillMaxSize().padding(top = chromeInset + topInset, bottom = bottomInset),
                        t("Loading albums", "Memuat album"))
                } else PullToRefreshBox(isRefreshing = refreshing, onRefresh = vm::refresh,
                    modifier = Modifier.fillMaxSize(), state = refreshState,
                    indicator = { PullToRefreshDefaults.Indicator(refreshState, refreshing,
                        Modifier.align(Alignment.TopCenter).padding(top = chromeInset + topInset)) },
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(albumColumns),
                        state = gridState,
                        userScrollEnabled = dragPoint == null,
                        modifier = Modifier.fillMaxSize().then(albumPinchModifier),
                        contentPadding = PaddingValues(start = ALBUM_GRID_EDGE_DP.dp, end = ALBUM_GRID_EDGE_DP.dp, top = Bloom.step + chromeInset + topInset, bottom = bottomInset),
                        horizontalArrangement = Arrangement.spacedBy(ALBUM_GRID_GAP_DP.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (albums.isEmpty() && emptyCreatedFolders.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "albums-empty") {
                                EmptyState(
                                    title = t("No albums yet", "Belum ada album"),
                                    message = "",
                                    icon = R.drawable.ic_raya_folder_light,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
                                    action = {
                                        RayaPrimaryButton(
                                            label = t("Create album", "Buat album"),
                                            onClick = { creatingDeviceAlbum = true },
                                            icon = R.drawable.ic_raya_plus_light,
                                        )
                                    },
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
                        if (visiblePinned.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "pinned-header") {
                                AlbumSectionTitle(t("Pinned", "Disematkan"))
                            }
                            items(visiblePinned, key = { it.bucketId }) { album ->
                                val section = reorderSections[false to true].orEmpty()
                                AlbumCell(album, coverPolicy, prefs.settings.badgeAlbumApp, compactBadges, openCurrent, onTogglePin, onToggleHide, vaultCurrent, ::manageCurrent, albumCovers, prefs.archived, ::pickCover, ::resetCover,
                                    if (orderedMode) AlbumReorder(
                                        section, dropTarget == album.bucketId, ::onDragBegin, ::onDragging, ::endDrag, ::move
                                    ) else null)
                            }
                        }
                        if (essentials.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "essentials-header") {
                                AlbumSectionTitle(t("Common albums", "Album utama"))
                            }
                            items(essentials, key = { it.bucketId }) { album ->
                                AlbumCell(album, coverPolicy, prefs.settings.badgeAlbumApp, compactBadges, openCurrent, onTogglePin, onToggleHide, vaultCurrent, ::manageCurrent, albumCovers, prefs.archived, ::pickCover, ::resetCover, null)
                            }
                        }
                        if ((visiblePinned.isNotEmpty() || essentials.isNotEmpty()) && (otherAlbums.isNotEmpty() || emptyCreatedFolders.isNotEmpty())) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "other-header") {
                                AlbumSectionTitle(t("Other albums", "Album lain"))
                            }
                        }
                        items(otherAlbums, key = { it.bucketId }) { album ->
                            val section = reorderSections[false to false].orEmpty()
                            AlbumCell(album, coverPolicy, prefs.settings.badgeAlbumApp, compactBadges, openCurrent, onTogglePin, onToggleHide, vaultCurrent, ::manageCurrent, albumCovers, prefs.archived, ::pickCover, ::resetCover,
                                if (orderedMode) AlbumReorder(
                                    section, dropTarget == album.bucketId, ::onDragBegin, ::onDragging, ::endDrag, ::move
                                ) else null)
                        }
                        items(emptyCreatedFolders, key = { folder -> "created:${folder.volume}:${folder.path}" }) { folder ->
                            EmptyAlbumCell(
                                folder = folder,
                                onOpen = { organizerTarget = folder; organizingFolders = true },
                                onRemove = {
                                    if (createdFolders.any { it.volume == folder.volume && it.path == folder.path }) {
                                        removalTarget = AlbumRemovalTarget(folder, emptyList())
                                    }
                                },
                            )
                        }
                        if (hidden.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "hidden-header") {
                                AlbumSectionTitle(t("Hidden from Moments", "Disembunyikan dari Momen"), Modifier.padding(top = 8.dp))
                            }
                            items(hidden, key = { "hidden-${it.bucketId}" }) { album ->
                                val section = reorderSections[true to album.pinned].orEmpty()
                                AlbumCell(album, coverPolicy, prefs.settings.badgeAlbumApp, compactBadges, openCurrent, onTogglePin, onToggleHide, vaultCurrent, ::manageCurrent, albumCovers, prefs.archived, ::pickCover, ::resetCover,
                                    if (orderedMode) AlbumReorder(
                                        section, dropTarget == album.bucketId, ::onDragBegin, ::onDragging, ::endDrag, ::move
                                    ) else null)
                            }
                        }
                    }
                }
            }
            },
        )
    }
    coverPickAlbumId?.let { albumId ->
        val album = liveAlbum(albumId)
        if (album == null) {
            LaunchedEffect(albumId) { coverPickAlbumId = null }
        } else {
            AlbumCoverPickerSheet(
                title = album.name,
                items = album.items.filter { !it.trashed && it.key !in prefs.archived },
                currentKey = resolveAlbumCover(album, albumCovers, prefs.archived)?.key,
                hasChoice = albumCoverOwners(album).any { it in albumCovers },
                onDismiss = { coverPickAlbumId = null },
                onPick = { item ->
                    val live = liveAlbum(albumId)
                    val member = live?.items?.firstOrNull { it.key == item.key }
                    if (live != null && member != null && member.key !in vm.prefs.value.archived) {
                        val owner = collectionFolderKey(member)?.let(::folderCoverOwner)
                            ?: bucketCoverOwner(live.bucketId)
                        coverScope.launch { coverStore.setCover(owner, member, live.items) }
                    }
                    coverPickAlbumId = null
                },
                onAutomatic = { resetCover(album); coverPickAlbumId = null },
            )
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
    removalTarget?.let { target ->
        val hideAction: (() -> Unit)? = target.bucketId?.takeIf { liveAlbum(it)?.hidden == false }?.let { id ->
            { if (liveAlbum(id)?.hidden == false) vm.toggleHideAlbum(id) }
        }
        AlbumRemovalDialog(target, allItems, createdFolders, onDismiss = { removalTarget = null },
            onChanged = { vm.reload() }, onHide = hideAction)
    }
    if (removalError) AlbumRemovalUnavailable { removalError = false }
}

@Composable
private fun AlbumSectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

private fun isEssentialAlbum(album: Album): Boolean =
    album.cover?.let(::searchMediaSource) in setOf(SearchMediaSource.Camera, SearchMediaSource.Screenshot, SearchMediaSource.Download)

private val AlbumSort.label: String
    get() = when (this) {
        AlbumSort.Essential -> t("Common albums first", "Album utama dulu")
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
        RayaDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RayaDropdownMenuItem(
                text = { Text(t("Organize folders", "Rapikan folder")) },
                leadingIcon = { RayaIcon(R.drawable.ic_raya_folder_light, null) },
                onClick = { expanded = false; onOrganize() },
            )
            HorizontalDivider()
            Text(t("Sort albums", "Urutkan album"), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium)
            AlbumSort.entries.forEach { sort ->
                RayaDropdownMenuItem(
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

@Composable
private fun EmptyAlbumCell(
    folder: SelectionFolder,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    var menu by remember(folder.volume, folder.path) { mutableStateOf(false) }
    val shape = RoundedCornerShape(ALBUM_COVER_CORNER_DP.dp)
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .combinedClickable(role = Role.Button, onClick = onOpen, onLongClick = { menu = true }),
            contentAlignment = Alignment.Center,
        ) {
            RayaIcon(
                R.drawable.ic_raya_folder_light,
                null,
                Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(Modifier.align(Alignment.TopEnd)) {
                IconButton(onClick = { menu = true }) {
                    RayaIcon(R.drawable.ic_raya_dots_three_light, t("Album actions", "Aksi album"))
                }
                RayaDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    RayaDropdownMenuItem(
                        text = { Text(t("Organize folder", "Rapikan folder")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_folder_light, null) },
                        onClick = { menu = false; onOpen() },
                    )
                    RayaDropdownMenuItem(
                        text = { Text(t("Remove empty album", "Hapus album kosong")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_trash_regular, null) },
                        destructive = true,
                        onClick = { menu = false; onRemove() },
                    )
                }
            }
        }
        AlbumGridCaption(folder.label, 0)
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
    coverPolicy: GalleryPreviewPolicy,
    showAppBadge: Boolean,
    compactBadges: Boolean,
    onOpen: (Long) -> Unit,
    onTogglePin: (Long) -> Unit,
    onToggleHide: (Long) -> Unit,
    onAddAlbumToVault: ((Album) -> Unit)?,
    onManageAlbum: (Album) -> Unit,
    covers: Map<String, CoverChoice>,
    archivedKeys: Set<String>,
    onPickCover: (Album) -> Unit,
    onResetCover: (Album) -> Unit,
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
        album.pinned && album.hidden -> t("Pinned, hidden from Moments", "Disematkan, disembunyikan dari Momen")
        album.pinned -> t("Pinned", "Disematkan")
        album.hidden -> t("Hidden from Moments", "Disembunyikan dari Momen")
        else -> null
    }
    val toggleHideLabel = if (album.hidden) t("Show in Moments", "Tampilkan di Momen")
        else t("Hide from Moments", "Sembunyikan dari Momen")
    val vaultLabel = t("Add album to Vault", "Simpan album ke Brankas")
    val manageLabel = t("Manage album", "Kelola album")
    val pickCoverLabel = t("Choose cover…", "Pilih sampul…")
    val automaticCoverLabel = t("Automatic cover", "Sampul otomatis")
    val hasCoverChoice = remember(album, covers) { albumCoverOwners(album).any { it in covers } }
    // Kartu daftar dan hero detail memakai resolusi yang sama.
    val resolvedCover = remember(album, covers, archivedKeys) {
        resolveAlbumCover(album, covers, archivedKeys)
    }
    val earlierLabel = t("Move earlier", "Pindah lebih awal")
    val laterLabel = t("Move later", "Pindah lebih akhir")
    val shape = RoundedCornerShape(ALBUM_COVER_CORNER_DP.dp)

    Column(
        Modifier.fillMaxWidth()
            .pressScale(cellInteraction, pressedScale = 0.97f)
            .semantics {
                if (albumStatus != null) stateDescription = albumStatus
                customActions = buildList {
                    add(CustomAccessibilityAction(togglePinLabel) { onTogglePin(id); true })
                    add(CustomAccessibilityAction(toggleHideLabel) { onToggleHide(id); true })
                    add(CustomAccessibilityAction(manageLabel) { onManageAlbum(album); true })
                    if (album.items.isNotEmpty()) {
                        add(CustomAccessibilityAction(pickCoverLabel) { onPickCover(album); true })
                    }
                    if (hasCoverChoice) {
                        add(CustomAccessibilityAction(automaticCoverLabel) { onResetCover(album); true })
                    }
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
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            val cover = resolvedCover
            if (cover == null) {
                RayaIcon(R.drawable.ic_raya_folder_light, null, Modifier.size(Bloom.icon), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val previewSize = coverPolicy.settledSize
                MediaThumb(
                    item = cover,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                    cornerRadius = ALBUM_COVER_CORNER_DP,
                    showDurationBadge = false,
                    sizePx = previewSize,
                    placeholderSizePx = coverPolicy.movingSize.takeIf { it < previewSize } ?: 0,
                    compactDuration = compactBadges,
                )
            }
            if (reorder?.dropHere == true) {
                Box(Modifier.fillMaxSize().border(3.dp, MaterialTheme.colorScheme.primary, shape))
            }
            if (reorder != null && allowedTargets.size > 1) {
                Box(Modifier.align(Alignment.TopEnd).size(48.dp).pointerInput(id) {
                    var active = false
                    try {
                        detectDragGestures(
                            onDragStart = { point ->
                                active = true
                                latestReorder?.begin?.invoke(id, point)
                            },
                            onDragEnd = {
                                active = false
                                latestReorder?.let { it.end(id, it.ids, true) }
                            },
                            onDragCancel = {
                                active = false
                                latestReorder?.let { it.end(id, it.ids, false) }
                            },
                            onDrag = { change, delta ->
                                change.consume()
                                latestReorder?.drag?.invoke(delta, id, latestTargets)
                            },
                        )
                    } finally {
                        if (active) latestReorder?.let { it.end(id, it.ids, false) }
                    }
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
            AlbumCoverStatusBadge(album.pinned, album.hidden, compactBadges)
            AlbumAppBadge(album, showAppBadge, compactBadges)
            Box(Modifier.align(Alignment.TopStart)) {
                RayaDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    RayaDropdownMenuItem(
                        text = { Text(togglePinLabel) },
                        leadingIcon = {
                            RayaIcon(
                                if (album.pinned) R.drawable.ic_push_pin else R.drawable.ic_raya_push_pin_fill,
                                null,
                            )
                        },
                        onClick = { onTogglePin(id); menu = false },
                    )
                    RayaDropdownMenuItem(
                        text = { Text(toggleHideLabel) },
                        leadingIcon = {
                            RayaIcon(
                                if (album.hidden) R.drawable.ic_raya_eye_regular else R.drawable.ic_visibility_off,
                                null,
                            )
                        },
                        onClick = { onToggleHide(id); menu = false },
                    )
                    RayaDropdownMenuItem(
                        text = { Text(manageLabel) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_sliders_horizontal_regular, null) },
                        onClick = { menu = false; onManageAlbum(album) },
                    )
                    if (album.items.isNotEmpty()) RayaDropdownMenuItem(
                        text = { Text(pickCoverLabel) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_image_square_light, null) },
                        onClick = { menu = false; onPickCover(album) },
                    )
                    if (hasCoverChoice) RayaDropdownMenuItem(
                        text = { Text(automaticCoverLabel) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_arrow_clockwise_regular, null) },
                        onClick = { menu = false; onResetCover(album) },
                    )
                    if (onAddAlbumToVault != null && album.items.isNotEmpty()) {
                        RayaDropdownMenuItem(
                            text = { Text(vaultLabel) },
                            leadingIcon = { RayaIcon(R.drawable.ic_raya_lock_key_light, null) },
                            onClick = { menu = false; onAddAlbumToVault(album) },
                        )
                    }
                    if (reorder != null && earlier != null) {
                        RayaDropdownMenuItem(text = { Text(earlierLabel) },
                            onClick = { reorder.move(id, earlier, reorder.ids); menu = false })
                    }
                    if (reorder != null && later != null) {
                        RayaDropdownMenuItem(text = { Text(laterLabel) },
                            onClick = { reorder.move(id, later, reorder.ids); menu = false })
                    }
                }
            }
        }
        AlbumGridCaption(album.name, album.count)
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
    onMetadataCopies: ((List<MediaItem>) -> Unit)? = null,
    onCompare: ((List<MediaItem>) -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    // Mode Pilih lokal: seleksi boleh kosong, ketuk foto menandai.
    var selecting by rememberSaveable(bucketId) { mutableStateOf(false) }
    val heroState = rememberDetailHeroState(bucketId)
    BackHandler(enabled = selecting || selected.isNotEmpty()) {
        selecting = false; vm.clearSelection()
    }
    // Album cards come from an asynchronous grouping flow. A fresh detail
    // projection is stamped against the actual source list so removed media
    // and queued destructive callbacks cannot cross a source refresh.
    val sourceItems by vm.items.collectAsStateWithLifecycle()
    val requestItems = sourceItems
    val presentation = remember(requestItems, bucketId) { Any() }
    // The album index already contains the sorted media. Do not scan the
    // complete library again on every tap; only accept the current source.
    val albumSnapshot by vm.albumSnapshot.collectAsStateWithLifecycle()
    val ready = albumSnapshot?.source === requestItems
    val items = if (ready) albumSnapshot?.albums?.firstOrNull { it.bucketId == bucketId }?.items.orEmpty()
        else emptyList()
    val currentPresentation by rememberUpdatedState(presentation)
    fun liveItems(): List<MediaItem>? = items.takeIf {
        ready && presentation === currentPresentation && vm.items.value === requestItems
    }
    fun selectedNow(): List<MediaItem> = liveItems()?.let(vm::selectedItems).orEmpty()
    val canCollage = remember(items) { items.asSequence().filterNot(MediaItem::isVideo).take(2).count() == 2 }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var showAlbumActions by remember { mutableStateOf(false) }
    var pickingCover by rememberSaveable(bucketId) { mutableStateOf(false) }
    val coverContext = LocalContext.current
    val coverStore = remember(coverContext.applicationContext) {
        AlbumCoverStore(coverContext.applicationContext)
    }
    val albumCovers by coverStore.covers.collectAsStateWithLifecycle(initialValue = emptyMap())
    val coverScope = rememberCoroutineScope()
    // Resolusi sampul di-cache: hero tidak memindai isi album tiap frame.
    val detailAlbum = remember(bucketId, items) {
        Album(bucketId, items.firstOrNull()?.bucketName.orEmpty(), items)
    }
    val heroCover = remember(detailAlbum, albumCovers, prefs.archived) {
        resolveAlbumCover(detailAlbum, albumCovers, prefs.archived)
    }
    val hasCoverChoice = remember(detailAlbum, albumCovers) {
        albumCoverOwners(detailAlbum).any { it in albumCovers }
    }
    fun setCoverFrom(item: MediaItem) {
        val live = liveItems() ?: return
        val member = live.firstOrNull { it.key == item.key } ?: return
        if (member.key in vm.prefs.value.archived) return
        val owner = collectionFolderKey(member)?.let(::folderCoverOwner)
            ?: bucketCoverOwner(bucketId)
        coverScope.launch { coverStore.setCover(owner, member, live) }
    }
    fun resetCover() {
        val live = liveItems() ?: return
        val owners = albumCoverOwners(Album(bucketId, "", live))
            .filter { it in albumCovers }.toSet()
        if (owners.isNotEmpty()) coverScope.launch { coverStore.clearCovers(owners) }
    }
    var removalTarget by remember { mutableStateOf<AlbumRemovalTarget?>(null) }
    var removalError by remember { mutableStateOf(false) }
    val removalContext = LocalContext.current
    val removalStore = remember(removalContext.applicationContext) { DeviceAlbumsStore(removalContext.applicationContext) }
    val removalFolders by removalStore.folders.collectAsStateWithLifecycle(initialValue = emptyList())

    var shareItems by remember { mutableStateOf<PresentationSnapshot<List<MediaItem>>?>(null) }
    var tagItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var fileEditItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaReopenEffect("batch-file-date-albums", fileEditItems != null) {
        pickerHost?.peekSessionDraft<BatchFileSession>("batch-file-date-albums")
            ?.let { fileEditItems = it.items }
    }
    listOf("album-removal-move", "album-removal-trash", "album-removal-tree").forEach { owner ->
        RayaReopenEffect(owner, removalTarget != null) {
            pickerHost?.peekSessionDraft<AlbumRemovalSession>(owner)
                ?.let { removalTarget = it.target }
        }
    }
    val deleteItems = rememberGalleryDeletion("gallery-delete-albums", prefs.settings, { complete ->
        if (complete) vm.clearSelection()
        vm.reload()
    })

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
            if (!ready) GalleryLoading(Modifier.fillMaxSize(), t("Loading album", "Memuat album")) else MediaGrid(
                items = items,
                columns = prefs.columns,
                grouped = false,
                onColumnsChange = vm::setColumns,
                favorites = prefs.favorites,
                    settings = prefs.settings,
                selected = selected,
                selectionMode = selecting || selected.isNotEmpty(),
                interactionScope = presentation,
                interactionEnabled = ready,
                onOpen = { item -> liveItems()?.let { onOpenViewer(it, item) } },
                onToggleSelect = { item -> if (liveItems() != null) vm.toggleSelect(item) },
                onStartSelection = { item -> if (liveItems() != null) vm.startSelection(item) },
                onDragSelect = { anchor, current, isStart, forceAdd ->
                    liveItems()?.let { vm.dragSelect(it, anchor, current, isStart, forceAdd) }
                },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                returnKey = vm.pendingReturnKey,
                onReturnConsumed = { vm.pendingReturnKey = null },
                headerContent = {
                    // Hero dan kartu daftar: resolusi sampul yang sama.
                    val cover = heroCover
                    DetailHero(
                        title = items.firstOrNull()?.bucketName ?: t("Album", "Album"),
                        kindLabel = t("Album", "Album"),
                        items = items,
                        cover = cover,
                        state = heroState,
                        onItemClick = if (!selecting && selected.isEmpty()) {
                            { item -> liveItems()?.let { onOpenViewer(it, item) } }
                        } else null,
                    )
                },
                onHeaderScrollPx = heroState::onScroll,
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
                        currentItems = ::selectedNow,
                        onClose = { selecting = false; vm.clearSelection() },
                        actions = listOf(
                            SelectionAction(
                                SelectionActionId.Bagikan, R.drawable.ic_raya_share_network_regular,
                                t("Share", "Bagikan"),
                            ) { selectedNow().takeIf { it.isNotEmpty() }?.let { shareItems = PresentationSnapshot(presentation, it) } },
                        ) + favoriteSelectionActions(
                            selectionMembership(selectedItems.mapTo(HashSet(), MediaItem::key), prefs.favorites),
                        ) { favorite ->
                            val current = selectedNow()
                            if (current.isNotEmpty() && current.mapTo(HashSet(), MediaItem::key) ==
                                selectedItems.mapTo(HashSet(), MediaItem::key)) {
                                vm.setFavoritesFor(current, favorite)
                                vm.clearSelection()
                            }
                        } + listOf(
                            SelectionAction(
                                SelectionActionId.Arsip, R.drawable.ic_archive,
                                t("Archive", "Arsipkan"),
                            ) {
                                selectedNow().takeIf { it.isNotEmpty() }?.let {
                                    vm.setArchivedFor(it, archived = true)
                                    vm.clearSelection()
                                }
                            },
                            SelectionAction(
                                SelectionActionId.Hapus, R.drawable.ic_raya_trash_regular,
                                t("Delete", "Hapus"), destructive = true,
                            ) { selectedNow().takeIf { it.isNotEmpty() }?.let(deleteItems) },
                            SelectionAction(
                                SelectionActionId.PilihSemua,
                                R.drawable.ic_done_all, t("Select all", "Pilih semua"),
                            ) { liveItems()?.let(vm::selectAll) },
                            SelectionAction(
                                SelectionActionId.Tags, R.drawable.ic_raya_pencil_simple_light,
                                t("Add tags", "Tambah tag"),
                            ) { selectedNow().takeIf { it.isNotEmpty() }?.let { tagItems = it } },
                            SelectionAction(
                                SelectionActionId.BatchFileEdit, R.drawable.ic_native_edit,
                                t("Batch file edits", "Edit file sekaligus"),
                            ) { selectedNow().takeIf { it.isNotEmpty() }?.let { fileEditItems = it } },
                            SelectionAction(
                                SelectionActionId.PindahSalin,
                                R.drawable.ic_native_move,
                                t("Move or save", "Pindah atau simpan"),
                            ) { selectedNow().takeIf { it.isNotEmpty() }?.let(onTransfer) },
                            SelectionAction(
                                SelectionActionId.Slideshow,
                                R.drawable.ic_slideshow, t("Slideshow", "Slideshow"),
                            ) {
                                selectedNow().takeIf { it.isNotEmpty() }?.let {
                                    onSlideshow(it)
                                    vm.clearSelection()
                                }
                            },
                            SelectionAction(
                                SelectionActionId.Kolase,
                                R.drawable.ic_dashboard, t("Collage", "Kolase"),
                            ) {
                                selectedNow().filterNot(MediaItem::isVideo).takeIf { it.isNotEmpty() }?.let {
                                    onCollage(it)
                                    vm.clearSelection()
                                }
                            },
                        ).filter { it.id != SelectionActionId.Kolase || selectedItems.any { item -> !item.isVideo } } +
                            listOfNotNull(
                                onMetadataCopies?.takeIf { selectedItems.any { !it.isVideo && !it.isGif } }?.let { callback ->
                                    SelectionAction(SelectionActionId.BersihkanMetadata, R.drawable.ic_shield,
                                        t("Remove metadata", "Bersihkan metadata")) {
                                        selectedNow().takeIf { it.any { item -> !item.isVideo && !item.isGif } }?.let(callback)
                                    }
                                },
                                selectedItems.singleOrNull()
                                    ?.takeIf { it.key !in prefs.archived }?.let { single ->
                                        SelectionAction(SelectionActionId.Sampul, R.drawable.ic_photo_album,
                                            t("Use as album cover", "Jadikan sampul album")) {
                                            selectedNow().singleOrNull()?.let { chosen ->
                                                setCoverFrom(chosen)
                                                selecting = false
                                                vm.clearSelection()
                                            }
                                        }
                                    },
                                onCompare?.takeIf { canComparePhotos(selectedItems) }?.let { callback ->
                                    SelectionAction(SelectionActionId.Bandingkan, R.drawable.ic_photo_album,
                                        t("Compare photos", "Bandingkan foto")) {
                                        selectedNow().takeIf(::canComparePhotos)?.let(callback)
                                    }
                                },
                            ),
                    )
                },
                hapticsEnabled = prefs.settings.haptics,
                hapticIntensity = prefs.settings.hapticIntensity,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        // Overlay melayang selalu terlihat di atas hero/grid; judul besar
        // di hero menyusut jadi pil kaca di bar ini saat hero lewat.
        DetailOverlayBar(
            onBack = {
                if (selecting || selected.isNotEmpty()) {
                    selecting = false; vm.clearSelection()
                } else onBack()
            },
            modifier = Modifier.align(Alignment.TopStart),
            heroState = heroState,
        ) {
            if (items.isNotEmpty()) DetailGlassPill(
                if (selecting || selected.isNotEmpty()) t("Cancel", "Batal") else t("Select", "Pilih"),
                onClick = {
                    if (selecting || selected.isNotEmpty()) {
                        selecting = false; vm.clearSelection()
                    } else selecting = true
                },
            )
            if (!selecting && selected.isEmpty() && items.isNotEmpty()) {
                Box {
                    ChromeCircleButton(
                        icon = R.drawable.ic_raya_dots_three_light,
                        contentDescription = t("Album actions", "Aksi album"),
                        onClick = { showAlbumActions = true },
                    )
                    RayaDropdownMenu(expanded = showAlbumActions, onDismissRequest = { showAlbumActions = false }) {
                        RayaDropdownMenuItem(
                            text = { Text(t("Play slideshow", "Putar tayangan")) },
                            leadingIcon = { RayaIcon(R.drawable.ic_slideshow, null) },
                            onClick = { showAlbumActions = false; liveItems()?.takeIf { it.isNotEmpty() }?.let(onSlideshow) },
                        )
                        RayaDropdownMenuItem(
                            text = { Text(t("Choose cover…", "Pilih sampul…")) },
                            leadingIcon = { RayaIcon(R.drawable.ic_raya_image_square_light, null) },
                            onClick = { showAlbumActions = false; if (liveItems()?.isNotEmpty() == true) pickingCover = true },
                        )
                        if (hasCoverChoice) {
                            RayaDropdownMenuItem(
                                text = { Text(t("Automatic cover", "Sampul otomatis")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_image_regular, null) },
                                onClick = { showAlbumActions = false; resetCover() },
                            )
                        }
                        RayaDropdownMenuItem(
                            text = { Text(t("Manage album", "Kelola album")) },
                            leadingIcon = { RayaIcon(R.drawable.ic_raya_trash_regular, null) },
                            onClick = {
                                showAlbumActions = false
                                val live = liveItems()
                                val current = vm.albumSnapshot.value?.albums?.firstOrNull { it.bucketId == bucketId }
                                val target = current?.takeIf { live != null && it.items === live }?.let(::physicalAlbumRemovalTarget)
                                if (target != null) removalTarget = target else removalError = true
                            },
                        )
                        if (canCollage) {
                            RayaDropdownMenuItem(
                                text = { Text(t("Make collage", "Buat kolase")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_dashboard, null) },
                                onClick = { showAlbumActions = false; liveItems()?.filterNot(MediaItem::isVideo)?.takeIf { it.size >= 2 }?.let(onCollage) },
                            )
                        }
                    }
                }
            }
        }
    }
    if (pickingCover) {
        val live = liveItems()
        if (live.isNullOrEmpty()) {
            LaunchedEffect(pickingCover) { pickingCover = false }
        } else {
            AlbumCoverPickerSheet(
                title = live.first().bucketName.ifBlank { t("Album", "Album") },
                items = live.filter { !it.trashed && it.key !in prefs.archived },
                currentKey = heroCover?.key,
                hasChoice = hasCoverChoice,
                onDismiss = { pickingCover = false },
                onPick = { item -> setCoverFrom(item); pickingCover = false },
                onAutomatic = { resetCover(); pickingCover = false },
            )
        }
    }
    fileEditItems?.let { batch ->
        BatchFileEditDialog(vm, batch, onDismiss = { fileEditItems = null },
            onApplied = { fileEditItems = null; vm.clearSelection() },
            reopenOwner = "batch-file-date-albums")
    }
    tagItems?.let { batch ->
        BatchTagDialog(vm, batch, onDismiss = { tagItems = null }, onApplied = { tagItems = null; vm.clearSelection() })
    }
    if (ready) shareItems?.currentFor(presentation)?.let { chosen ->
        ShareSheet(
            items = chosen,
            defaultMode = prefs.shareMode,
            settings = prefs.settings,
            onDismiss = { shareItems = null },
            onShared = { vm.clearSelection() },
        )
    }
    removalTarget?.let { target ->
        val hideAction: (() -> Unit)? = target.bucketId?.takeIf { it !in prefs.hiddenBuckets }?.let { id ->
            { if (vm.albumSnapshot.value?.albums?.any { it.bucketId == id } == true && id !in vm.prefs.value.hiddenBuckets) vm.toggleHideAlbum(id) }
        }
        AlbumRemovalDialog(target, sourceItems, removalFolders, onDismiss = { removalTarget = null },
            onChanged = { vm.reload() }, onHide = hideAction)
    }
    if (removalError) AlbumRemovalUnavailable { removalError = false }
}


/**
 * Pilih sampul dari isi album/koleksi sendiri. Ketuk langsung memasang
 * dan menutup; sampul aktif ditandai cek. Hanya anggota tampil yang
 * ditawarkan (arsip/sampah sudah disaring pemanggil), jadi pilihan
 * tidak pernah lahir dalam keadaan harus direset.
 */
@OptIn(Material3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun AlbumCoverPickerSheet(
    title: String,
    items: List<MediaItem>,
    currentKey: String?,
    hasChoice: Boolean,
    onDismiss: () -> Unit,
    onPick: (MediaItem) -> Unit,
    onAutomatic: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 780.dp)
                .padding(horizontal = Bloom.gutter, vertical = Bloom.step),
            verticalArrangement = Arrangement.spacedBy(Bloom.step),
        ) {
            Text(
                t("Choose cover", "Pilih sampul"),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (hasChoice) {
                TextButton(onClick = onAutomatic, modifier = Modifier.heightIn(min = Bloom.target)) {
                    RayaIcon(R.drawable.ic_raya_image_regular, null, Modifier.size(18.dp))
                    Text(
                        t("Automatic cover", "Sampul otomatis"),
                        Modifier.padding(start = 6.dp),
                    )
                }
            }
            if (items.isEmpty()) {
                Text(
                    t("No visible photos or videos to use as cover.",
                        "Tidak ada foto atau video tampil untuk dijadikan sampul."),
                    Modifier.padding(vertical = Bloom.step),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(96.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                    contentPadding = PaddingValues(bottom = Bloom.step),
                    horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                    verticalArrangement = Arrangement.spacedBy(Bloom.step),
                ) {
                    items(items, key = MediaItem::key) { item ->
                        val current = item.key == currentKey
                        Column(
                            Modifier.clip(MaterialTheme.shapes.medium)
                                .combinedClickable(
                                    role = Role.Button,
                                    onClickLabel = t("Use as cover", "Jadikan sampul"),
                                    onClick = { onPick(item) },
                                )
                                .semantics(mergeDescendants = true) {
                                    selected = current
                                    contentDescription = item.name
                                },
                        ) {
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(1f)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                MediaThumb(
                                    item = item,
                                    modifier = Modifier.fillMaxSize(),
                                    contentDescription = null,
                                    cornerRadius = 0,
                                    showDurationBadge = false,
                                    animateGif = false,
                                )
                                if (current) {
                                    Surface(
                                        Modifier.align(Alignment.TopEnd).padding(5.dp),
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary,
                                    ) {
                                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                            RayaIcon(
                                                R.drawable.ic_raya_check_regular,
                                                t("Current cover", "Sampul saat ini"),
                                                Modifier.size(Bloom.smallIcon),
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                item.name,
                                Modifier.fillMaxWidth().heightIn(min = 30.dp)
                                    .padding(start = 2.dp, end = 2.dp, top = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumRemovalUnavailable(onDismiss: () -> Unit) {
    RayaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Album unavailable", "Album tidak tersedia")) },
        text = { Text(t("The album no longer matches one device folder. Refresh and try again.", "Album tidak lagi cocok dengan satu folder perangkat. Muat ulang lalu coba lagi.")) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("OK", "Oke")) } },
    )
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
    val restoreScope = androidx.compose.runtime.rememberCoroutineScope()
    lateinit var restoreConsent: com.limaraya.raya.ui.components.BrokerConsent
    restoreConsent = rememberBrokerConsent("trash-restore") { ok, token ->
        val count = restoreConsent.takeDraft<Int>(token) ?: 0
        restoreConsent.clearJournal(context)
        if (ok) {
            vm.clearSelection()
            vm.reload()
        } else if (count > 0) {
            android.widget.Toast.makeText(context, com.limaraya.raya.data.t(
                "Restore cancelled. 0 of $count restored.",
                "Pemulihan dibatalkan. 0 dari $count dipulihkan.",
            ), android.widget.Toast.LENGTH_LONG).show()
        }
    }
    fun launchRestore(items: List<MediaItem>) {
        if (items.isEmpty()) return
        restoreScope.launch {
            val launched = restoreConsent.launchJournaled(
                context,
                com.limaraya.raya.data.ConsentJournalEntry(
                    "trash-restore", 0, items.size,
                    items.map {
                        com.limaraya.raya.data.ConsentCheck(
                            it.uri.toString(), com.limaraya.raya.data.ConsentCheckKind.Restored,
                        )
                    },
                ),
                trashRequest(context, items, trash = false),
                draftPayload = items.size,
            )
            if (!launched) android.widget.Toast.makeText(
                context, consentBusyText(), android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }

    val deleteItems = rememberGalleryDeletion("gallery-delete-trash", prefs.settings, { complete ->
        if (complete) vm.clearSelection()
        vm.reload()
    }, forcePermanent = true)

    val chosen = remember(trashed, selected) { vm.selectedItems(trashed) }
    var showActions by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        CenteredGalleryBar(
            highContrast = prefs.settings.highContrast,
            start = {
                ChromeCircleButton(
                    icon = R.drawable.ic_raya_arrow_left_regular,
                    contentDescription = t("Back", "Kembali"),
                    onClick = onBack,
                )
            },
            end = {
                if (trashed.isNotEmpty() && chosen.isEmpty()) Box {
                    ChromeCircleButton(
                        icon = R.drawable.ic_raya_dots_three_light,
                        contentDescription = t("Trash options", "Opsi Sampah"),
                        onClick = { showActions = true },
                    )
                    RayaDropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                        RayaDropdownMenuItem(
                            text = { Text(t("Empty Trash", "Kosongkan Sampah"), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                RayaIcon(R.drawable.ic_delete_forever, null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = { showActions = false; deleteItems(trashed) },
                        )
                    }
                }
            },
        ) {
            GalleryBarTitle(t("Trash", "Sampah"))
        }
        if (trashed.isNotEmpty()) Text(
            t("Android sets how long items stay here.", "Android menentukan berapa lama item disimpan."),
            Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
                returnKey = vm.pendingReturnKey,
                onReturnConsumed = { vm.pendingReturnKey = null },
                contentPadding = PaddingValues(
                    start = 2.dp, end = 2.dp, top = 2.dp,
                    bottom = if (selected.isNotEmpty()) 104.dp else 24.dp,
                ),
                emptyContent = {
                    EmptyState(
                        title = t("Trash is empty", "Sampah kosong"),
                        message = if (prefs.settings.deleteBehavior == DeleteBehavior.AndroidTrash) {
                            t("Restore deleted items here before Android removes them.",
                                "Pulihkan item di sini sebelum Android menghapusnya.")
                        } else t("New deletions are permanent. Older items in Trash can still be restored.",
                            "Penghapusan baru bersifat permanen. Item lama di Sampah masih bisa dipulihkan."),
                        icon = R.drawable.ic_raya_trash_light,
                    )
                },
            )
            }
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
                                launchRestore(chosen)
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
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
