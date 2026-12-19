package com.limaraya.raya.feature.albums

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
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
import com.limaraya.raya.data.PrivacyReport
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.data.evalSmartAlbum
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.scanPrivacy
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.hapticType
import com.limaraya.raya.ui.components.rememberGridGestureModifier
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.SelectionBar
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
fun AlbumsScreen(
    vm: RayaViewModel,
    onOpenAlbum: (Long) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenVault: () -> Unit = {},
    onOpenCleanup: () -> Unit = {},
    onOpenMemories: () -> Unit = {},
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit = { _, _ -> },
    onSlideshow: (List<MediaItem>) -> Unit = {},
    onCollage: (List<MediaItem>) -> Unit = {},
) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val trashed by vm.trashed.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val allItems by vm.items.collectAsStateWithLifecycle()
    val smartAlbums by vm.smartAlbums.collectAsStateWithLifecycle()
    val itemMeta by vm.itemMeta.collectAsStateWithLifecycle()
    var showArchive by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showNewSmart by remember { mutableStateOf(false) }
    var openSmart by remember { mutableStateOf<SmartAlbum?>(null) }
    // Filter ribuan item hanya saat sumbernya berubah, bukan tiap recompose.
    val archivedItems = remember(allItems, prefs.archived) {
        allItems.filter { it.key in prefs.archived }
    }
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
            "Album",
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
                    title = "Belum ada album",
                    message = "Folder foto dan video di perangkat ini akan muncul di sini.",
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
                start = 16.dp, end = 16.dp, top = 10.dp, bottom = 110.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "trash-entry") {
                Surface(
                    onClick = onOpenTrash,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RayaIcon(
                            R.drawable.ic_delete,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Sampah",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                if (trashed.isEmpty()) {
                                    "Kosong"
                                } else {
                                    "${trashed.size} item · dihapus permanen " +
                                        "otomatis oleh Android"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RayaIcon(
                            R.drawable.ic_keyboard_arrow_down,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "raya-tiles") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RayaTile(
                            Modifier.weight(1f), R.drawable.ic_shield,
                            "Vault", "Terenkripsi, PIN/biometrik", onOpenVault,
                        )
                        RayaTile(
                            Modifier.weight(1f), R.drawable.ic_history,
                            "Memories", "Hari ini tahun lalu", onOpenMemories,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RayaTile(
                            Modifier.weight(1f), R.drawable.ic_done_all,
                            "Bersih-bersih", "Duplikat & file besar", onOpenCleanup,
                        )
                        RayaTile(
                            Modifier.weight(1f), R.drawable.ic_visibility_off,
                            "Arsip", "${archivedItems.size} item tersembunyi",
                        ) { showArchive = true }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RayaTile(
                            Modifier.weight(1f), R.drawable.ic_verified_user,
                            "Privasi", "Jejak GPS & label AI",
                        ) { showPrivacy = true }
                        RayaTile(
                            Modifier.weight(1f), R.drawable.ic_photo,
                            "Kolase", "Gabung 2–9 foto",
                        ) { onCollage(allItems.filter { !it.isVideo }) }
                    }
                }
            }
            if (prefs.settings.showSmartAlbums) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "smart-header") {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Album pintar",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(onClick = { showNewSmart = true }) {
                            Text("+ Buat")
                        }
                    }
                }
                if (smartAlbums.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "smart-empty") {
                        Text(
                            "Simpan pencarian sebagai album, mis. \"video minggu lalu\" " +
                                "atau \">50mb\". Isinya selalu segar.",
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
                                "$count item · ${smart.query}",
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
                    "Folder di perangkat",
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
                        "Disembunyikan dari timeline",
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

    if (showArchive) {
        AlertDialog(
            onDismissRequest = { showArchive = false },
            title = { Text("Arsip") },
            text = {
                if (archivedItems.isEmpty()) {
                    Text("Belum ada item diarsipkan. Arsip menyembunyikan item " +
                        "dari timeline tanpa menghapusnya.")
                } else {
                    Column {
                        Text("${archivedItems.size} item. Ketuk untuk membuka, " +
                            "keluarkan dari arsip lewat panel Info di viewer.")
                        Spacer(Modifier.height(10.dp))
                        archivedItems.take(12).forEach { item ->
                            TextButton(onClick = {
                                showArchive = false
                                onOpenViewer(archivedItems, item)
                            }) {
                                Text(
                                    item.name, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showArchive = false }) { Text("Tutup") }
            },
        )
    }
    if (showPrivacy) {
        PrivacyDashboardDialog(
            items = allItems,
            onDismiss = { showPrivacy = false },
        )
    }
    if (showNewSmart) {
        var name by remember { mutableStateOf("") }
        var query by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewSmart = false },
            title = { Text("Album pintar baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("Nama album") }, singleLine = true,
                    )
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        label = { Text("Query, mis. video minggu lalu") },
                        singleLine = true,
                    )
                    Text(
                        "Contoh: screenshot kemarin, >50mb, foto 2024, " +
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
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showNewSmart = false }) { Text("Batal") }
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
                    Text("${results.size} item · query: ${smart.query}")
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
                    }) { Text("Slideshow") }
                    TextButton(onClick = {
                        vm.deleteSmartAlbum(smart.id)
                        openSmart = null
                    }) { Text("Hapus album") }
                }
            },
            dismissButton = {
                TextButton(onClick = { openSmart = null }) { Text("Tutup") }
            },
        )
    }
}

@Composable
private fun RayaTile(
    modifier: Modifier,
    icon: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp)) {
            RayaIcon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun PrivacyDashboardDialog(items: List<MediaItem>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var report by remember { mutableStateOf<PrivacyReport?>(null) }
    var progress by remember { mutableStateOf(0 to items.size) }
    androidx.compose.runtime.LaunchedEffect(items) {
        report = scanPrivacy(context, items) { done, total -> progress = done to total }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dashboard privasi") },
        text = {
            val r = report
            if (r == null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text("Memindai lokal ${progress.first}/${progress.second} item…")
                    Text(
                        "Pemindaian hanya membaca header file di perangkat ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Total dipindai: ${r.scanned} dari ${r.total} item")
                    Text("Ber-GPS: ${r.withGps} item")
                    Text("Berlabel AI/C2PA: ${r.withAiLabel} item")
                    if (r.perAlbum.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Album paling banyak jejak:",
                            fontWeight = FontWeight.SemiBold)
                        r.perAlbum.forEach { (name, count) ->
                            Text("• $name — $count item")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Bagikan lewat mode Aman/Aman+ untuk mengirim salinan " +
                            "tanpa jejak. Ukuran library: " +
                            formatSize(items.sumOf { it.sizeBytes }) + ".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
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
    Column(
        Modifier.combinedClickable(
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
                    contentDescription = "Album ${album.name}",
                    cornerRadius = 20,
                    sizePx = coverSizePx,
                )
            }
            if (album.pinned) {
                RayaIcon(
                    R.drawable.ic_push_pin,
                    contentDescription = "Disematkan",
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
                    contentDescription = "Disembunyikan dari timeline",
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
                    "${album.count} item",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) {
                    RayaIcon(
                        R.drawable.ic_more_vert,
                        contentDescription = "Opsi album ${album.name}",
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = {
                            Text(if (album.pinned) "Lepas sematan" else "Sematkan di atas")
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
                                if (album.hidden) "Tampilkan di timeline"
                                else "Sembunyikan dari timeline",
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
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val context = LocalContext.current
    val albums by vm.albums.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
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
                RayaIcon(R.drawable.ic_arrow_back, contentDescription = "Kembali")
            }
            Column {
                Text(
                    album?.name ?: "Album",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${album?.count ?: 0} item",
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
                        title = "Album kosong",
                        message = "Tidak ada media di album ini.",
                    )
                },
            )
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
                RayaIcon(R.drawable.ic_arrow_back, contentDescription = "Kembali")
            }
            Column(Modifier.weight(1f)) {
                Text("Sampah", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Item dihapus permanen otomatis oleh Android (±30 hari)",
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
                    Text("Kosongkan")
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
                onDragSelect = { anchor, current, isStart ->
                    vm.dragSelect(trashed, anchor, current, isStart)
                },
                contentPadding = PaddingValues(
                    start = 2.dp, end = 2.dp, top = 2.dp, bottom = 110.dp,
                ),
                emptyContent = {
                    EmptyState(
                        title = "Sampah kosong",
                        message = "Item yang kamu hapus akan singgah di sini dulu.",
                    )
                },
            )
            }
            if (selected.isNotEmpty()) {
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
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (daysLeft != null && prefs.settings.trashShowDaysLeft) {
                        Text(
                            "Sisa ±$daysLeft hari sebelum dihapus permanen",
                            Modifier.padding(bottom = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TrashSelectionBar(
                        count = selected.size,
                        onClose = vm::clearSelection,
                        onRestore = {
                            if (chosen.isNotEmpty()) {
                                launchRequest(trashRequest(context, chosen, trash = false))
                            }
                        },
                        onDeleteForever = {
                            if (chosen.isNotEmpty()) {
                                launchRequest(deleteRequest(context, chosen))
                            }
                        },
                    )
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Kosongkan sampah?") },
            text = {
                Text(
                    "${trashed.size} item akan dihapus permanen dan " +
                        "tidak bisa dikembalikan.",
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
                ) { Text("Hapus permanen") }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun TrashSelectionBar(
    count: Int,
    onClose: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    com.limaraya.raya.ui.components.GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 30.dp,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                RayaIcon(R.drawable.ic_close, contentDescription = "Tutup seleksi")
            }
            Text(
                "$count terpilih",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRestore) {
                RayaIcon(
                    R.drawable.ic_restore_from_trash,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text("Pulihkan")
            }
            TextButton(onClick = onDeleteForever) {
                RayaIcon(
                    R.drawable.ic_delete_forever,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.size(6.dp))
                Text("Hapus", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
