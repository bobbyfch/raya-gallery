package com.limaraya.raya.feature.albums

import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.Album
import com.limaraya.raya.data.MediaItem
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
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
/**
 * Tab Album: HANYA album — album pintar + folder perangkat.
 * Sampah, Vault, Memories, Bersih-bersih, Arsip, Privasi, Kolase
 * pindah ke hub Tools (gelombang 1); tidak ada fitur yang hilang,
 * katalognya diuji di ChromeLogicTest.
 */
fun AlbumsScreen(
    vm: RayaViewModel,
    onOpenAlbum: (Long) -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit = { _, _ -> },
    onSlideshow: (List<MediaItem>) -> Unit = {},
) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val allItems by vm.items.collectAsStateWithLifecycle()
    val smartAlbums by vm.smartAlbums.collectAsStateWithLifecycle()
    val itemMeta by vm.itemMeta.collectAsStateWithLifecycle()
    var showNewSmart by remember { mutableStateOf(false) }
    var openSmart by remember { mutableStateOf<SmartAlbum?>(null) }
    val visible = remember(albums) { albums.filter { !it.hidden } }
    val hidden = remember(albums) { albums.filter { it.hidden } }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    // Ukuran decode cover album = lebar sel album (bucket 64px).
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val albumColumns = prefs.settings.albumColumns.coerceIn(1, 5)
    val coverSizePx = remember(albumColumns, configuration.screenWidthDp, density.density) {
        val cellDp = (configuration.screenWidthDp - 32f - 16f * (albumColumns - 1)) /
            albumColumns
        (ceil(cellDp * density.density / 64f) * 64).toInt().coerceIn(128, 1024)
    }
    // Pinch daftar album mengubah kolom album (1-5), tersimpan di
    // setting yang sama dengan pilihan kolom album di Pengaturan.
    // Dulu daftar album satu-satunya grid tanpa pinch.
    val haptics = LocalHapticFeedback.current
    val albumPinchModifier = rememberGridGestureModifier(
        columns = albumColumns,
        minColumns = 1,
        maxColumns = 5,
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

    Column(Modifier.fillMaxSize()) {
        Text(
            t("Album", "Album"),
            Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        if (albums.isEmpty()) {
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                EmptyState(
                    title = t("No albums yet", "Belum ada album"),
                    message = t("Photo and video folders on this device will appear here.", "Folder foto dan video di perangkat ini akan muncul di sini."),
                )
            }
            return@Column
        }
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(albumColumns),
            modifier = Modifier
                .fillMaxSize()
                .then(albumPinchModifier),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (prefs.settings.showSmartAlbums) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "smart-header") {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            t("Smart albums", "Album pintar"),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(onClick = { showNewSmart = true }) {
                            Text(t("+ Create", "+ Buat"))
                        }
                    }
                }
                if (smartAlbums.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "smart-empty") {
                        Text(
                            t(
                                "Save a search as an album, e.g. \"video last week\" " +
                                    "or \">50mb\". It stays up to date.",
                                "Simpan pencarian sebagai album, mis. \"video minggu lalu\" " +
                                    "atau \">50mb\". Isinya selalu segar.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(smartAlbums, key = { "smart-${it.id}" }) { smart ->
                    // Evaluasi query atas ribuan item di Default, bukan
                    // saat komposisi grid di main thread.
                    val count by produceState(0, smart, allItems, itemMeta) {
                        value = withContext(Dispatchers.Default) {
                            evalSmartAlbum(smart.query, allItems, itemMeta).size
                        }
                    }
                    Surface(
                        onClick = { openSmart = smart },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            RayaIcon(
                                R.drawable.ic_search,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                smart.name,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                t("$count items · ${smart.query}", "$count item · ${smart.query}"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "albums-header") {
                Text(
                    t("Folders on this device", "Folder di perangkat"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(visible, key = { it.bucketId }) { album ->
                AlbumCell(
                    album = album,
                    coverSizePx = coverSizePx,
                    onOpen = onOpenAlbum,
                    onTogglePin = onTogglePin,
                    onToggleHide = onToggleHide,
                )
            }
            if (hidden.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "hidden-header") {
                    Text(
                        t("Hidden from timeline", "Disembunyikan dari timeline"),
                        Modifier.padding(top = 10.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(hidden, key = { "hidden-${it.bucketId}" }) { album ->
                    AlbumCell(
                        album = album,
                        coverSizePx = coverSizePx,
                        onOpen = { onOpenAlbum(album.bucketId) },
                        onTogglePin = { vm.togglePinAlbum(album.bucketId) },
                        onToggleHide = { vm.toggleHideAlbum(album.bucketId) },
                    )
                }
            }
        }
        }
    }

    if (showNewSmart) {
        var name by remember { mutableStateOf("") }
        var query by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewSmart = false },
            title = { Text(t("New smart album", "Album pintar baru")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text(t("Album name", "Nama album")) }, singleLine = true,
                    )
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        label = { Text(t("Query, e.g. video last week", "Query, mis. video minggu lalu")) },
                        singleLine = true,
                    )
                    Text(
                        t("Examples: screenshot yesterday, >50mb, photo 2024, ", "Contoh: screenshot kemarin, >50mb, foto 2024, ") +
                            "tag:keluarga, rating:4",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && query.isNotBlank(),
                    onClick = {
                        vm.saveSmartAlbum(
                            SmartAlbum(
                                id = System.currentTimeMillis().toString(),
                                name = name.trim(),
                                query = query.trim(),
                            ),
                        )
                        showNewSmart = false
                    },
                ) { Text(t("Save", "Simpan")) }
            },
            dismissButton = {
                TextButton(onClick = { showNewSmart = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
    openSmart?.let { smart ->
        val results by produceState(
            emptyList<MediaItem>(), smart, allItems, itemMeta,
        ) {
            value = withContext(Dispatchers.Default) {
                evalSmartAlbum(smart.query, allItems, itemMeta)
            }
        }
        AlertDialog(
            onDismissRequest = { openSmart = null },
            title = { Text(smart.name) },
            text = {
                Column {
                    Text(t("${results.size} items · query: ${smart.query}", "${results.size} item · query: ${smart.query}"))
                    Spacer(Modifier.height(8.dp))
                    results.take(10).forEach { item ->
                        TextButton(onClick = {
                            openSmart = null
                            onOpenViewer(results, item)
                        }) {
                            Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        openSmart = null
                        onSlideshow(results)
                    }) { Text(t("Slideshow", "Slideshow")) }
                    TextButton(onClick = {
                        vm.deleteSmartAlbum(smart.id)
                        openSmart = null
                    }) { Text(t("Delete album", "Hapus album")) }
                }
            },
            dismissButton = {
                TextButton(onClick = { openSmart = null }) { Text(t("Close", "Tutup")) }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCell(
    album: Album,
    coverSizePx: Int,
    onOpen: (Long) -> Unit,
    onTogglePin: (Long) -> Unit,
    onToggleHide: (Long) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val cellInteraction = remember(album.bucketId) {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    Column(
        Modifier
            .pressScale(cellInteraction, pressedScale = 0.97f)
            .combinedClickable(
            interactionSource = cellInteraction,
            indication = androidx.compose.material3.ripple(),
            onClick = { onOpen(album.bucketId) },
            onLongClick = { menu = true },
        ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp)),
        ) {
            album.cover?.let { cover ->
                MediaThumb(
                    item = cover,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = t("Album ${album.name}", "Album ${album.name}"),
                    cornerRadius = 20,
                    sizePx = coverSizePx,
                )
            }
            if (album.pinned) {
                RayaIcon(
                    R.drawable.ic_push_pin,
                    contentDescription = t("Pinned", "Disematkan"),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            if (album.hidden) {
                RayaIcon(
                    R.drawable.ic_visibility_off,
                    contentDescription = t("Hidden from timeline", "Disembunyikan dari timeline"),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    album.name,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    t("${album.count} items", "${album.count} item"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) {
                    RayaIcon(
                        R.drawable.ic_more_vert,
                        contentDescription = t("Album options ${album.name}", "Opsi album ${album.name}"),
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = {
                            Text(if (album.pinned) t("Unpin", "Lepas sematan") else t("Pin to top", "Sematkan di atas"))
                        },
                        leadingIcon = {
                            RayaIcon(
                                R.drawable.ic_push_pin,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = { onTogglePin(album.bucketId); menu = false },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (album.hidden) t("Show in timeline", "Tampilkan di timeline")
                                else t("Hide from timeline", "Sembunyikan dari timeline"),
                            )
                        },
                        leadingIcon = {
                            RayaIcon(
                                R.drawable.ic_visibility_off,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = { onToggleHide(album.bucketId); menu = false },
                    )
                }
            }
        }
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
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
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
            Column {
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
        }
        Box(Modifier.weight(1f)) {
            val items = album?.items ?: emptyList()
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
                                R.drawable.ic_delete_forever, t("Delete", "Hapus"),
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
