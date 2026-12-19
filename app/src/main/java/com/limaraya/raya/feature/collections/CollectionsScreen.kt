package com.limaraya.raya.feature.collections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.CollectionFolderKey
import com.limaraya.raya.data.CollectionLibraryIndex
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaCollection
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.collectionFolderKey
import com.limaraya.raya.data.normalizedCollectionName
import com.limaraya.raya.data.resolveCollectionItems
import com.limaraya.raya.data.t
import com.limaraya.raya.data.visibleLibrary
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Picker { Media, Folders }
private data class CollectionCard(val collection: RayaCollection, val count: Int, val cover: MediaItem?)
private data class CollectionContents(val members: List<MediaItem>, val candidates: List<MediaItem>)

@Composable
fun CollectionsScreen(
    vm: RayaViewModel,
    onOpenFavorites: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenMemories: () -> Unit,
    onInboxOrganize: (List<MediaItem>) -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onTransfer: (List<MediaItem>, String) -> Unit = { _, _ -> },
    onMetadataCopies: (List<MediaItem>) -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember(context) { RayaCollectionsStore(context.applicationContext) }
    val collections by store.collections.collectAsStateWithLifecycle(initialValue = emptyList())
    val items by vm.items.collectAsStateWithLifecycle()
    val libraryLoading by vm.loading.collectAsStateWithLifecycle()
    var openedUtility by rememberSaveable { mutableStateOf<String?>(null) }
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    val open = collections.firstOrNull { it.id == openId }
    val libraryRevision = remember(items, prefs.hiddenBuckets, prefs.archived) { Any() }
    val libraryResult by produceState<Pair<Any, List<MediaItem>>?>(null, libraryRevision) {
        value = withContext(Dispatchers.Default) {
            libraryRevision to items.visibleLibrary(prefs.hiddenBuckets, prefs.archived)
        }
    }
    val library = libraryResult?.takeIf { it.first === libraryRevision }?.second.orEmpty()
    val cards by produceState(emptyList<CollectionCard>(), collections, library, openId) {
        if (openId == null) value = withContext(Dispatchers.Default) {
            val index = CollectionLibraryIndex(library)
            collections.map { CollectionCard(it, index.count(it), index.cover(it)) }
        }
    }
    // Key the result to the selected collection and library. Never show media from
    // the previous collection/picker while the background index is being rebuilt.
    val contentRevision = remember(open, library, picker) { Any() }
    val contents = produceState<Pair<Any, CollectionContents>?>(null, contentRevision) {
        value = if (open == null) null else withContext(Dispatchers.Default) {
                val members = resolveCollectionItems(open, library)
                val candidates = if (picker == Picker.Media) {
                    val memberKeys = members.mapTo(HashSet(members.size)) { it.key }
                    library.filterNot { it.key in memberKeys }
                } else emptyList()
                contentRevision to CollectionContents(members, candidates)
        }
    }.value?.takeIf { it.first === contentRevision }?.second
    val members = contents?.members.orEmpty()
    fun feedback(message: String) { scope.launch { snack.showSnackbar(message) } }
    fun persist(action: suspend () -> Boolean, onSuccess: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                if (action()) onSuccess()
                else feedback(t("No changes saved.", "Tidak ada perubahan tersimpan."))
            } catch (e: java.io.IOException) {
                feedback(t("Couldn’t save changes.", "Perubahan gagal disimpan."))
            } finally {
                busy = false
            }
        }
    }
    fun beginPick(value: Picker) {
        selected = emptySet()
        picker = value
    }
    fun goBack() {
        when {
            picker != null -> { picker = null; selected = emptySet() }
            selected.isNotEmpty() -> selected = emptySet()
            else -> openId = null
        }
    }
    BackHandler(openId != null) { if (!busy) goBack() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            when {
                openId == null -> {
                    CollectionHeader(t("Collections", "Koleksi"), action = {
                        FilledTonalIconButton(onClick = { naming = true }) {
                            RayaIcon(R.drawable.raya_smart_add, t("New collection", "Koleksi baru"))
                        }
                    })
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(152.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (collections.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(t("No collections yet", "Belum ada koleksi"), style = MaterialTheme.typography.titleMedium)
                                Text(t("Use + to group photos or whole albums.", "Pakai + buat kumpulin foto atau album utuh."),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(cards, key = { it.collection.id }) { card ->
                            CollectionTile(card) { selected = emptySet(); openId = card.collection.id }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CollectionShortcut(t("Favorites", "Favorit"), R.drawable.ic_favorite, onOpenFavorites, Modifier.weight(1f))
                                    CollectionShortcut(t("Archive", "Arsip"), R.drawable.ic_archive, onOpenArchive, Modifier.weight(1f))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CollectionShortcut(t("Memories", "Kenangan"), R.drawable.ic_memories, onOpenMemories, Modifier.weight(1f))
                                    CollectionShortcut(t("Trash", "Sampah"), R.drawable.ic_delete, onOpenTrash, Modifier.weight(1f))
                                }
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(t("Smart views", "Koleksi pintar"), style = MaterialTheme.typography.titleSmall)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CollectionShortcut(t("AI sources", "Sumber AI"), R.drawable.ic_raya_ai_source,
                                        { openedUtility = "ai" }, Modifier.weight(1f))
                                    CollectionShortcut(t("Inbox", "Kotak Masuk"), R.drawable.ic_photo_album,
                                        { openedUtility = "inbox" }, Modifier.weight(1f))
                                }
                            }
                        }

                    }
                }
                open == null -> {
                    CollectionHeader(t("Collections", "Koleksi"), onBack = ::goBack)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                picker == Picker.Folders -> {
                    CollectionHeader(t("Add to collection", "Tambah ke koleksi"), onBack = ::goBack)
                    CollectionPickerTabs(Picker.Folders, busy, ::beginPick)
                    CollectionFolderPicker(library, open.folderKeys, busy) { folder, adding ->
                        persist(
                            action = { if (adding) store.addFolders(setOf(open.id), setOf(folder)) else store.removeFolders(open.id, setOf(folder)) },
                            onSuccess = {},
                        )
                    }
                }
                else -> {
                    val picking = picker == Picker.Media
                    val gridItems = if (picking) contents?.candidates.orEmpty() else members
                    val title = when {
                        selected.isNotEmpty() -> t("${selected.size} selected", "${selected.size} dipilih")
                        picking -> t("Add photos and videos", "Tambah foto dan video")
                        else -> open.name
                    }
                    CollectionHeader(title, onBack = ::goBack, action = {
                        when {
                            picking -> TextButton(
                                onClick = {
                                    val batch = gridItems.filter { it.key in selected }
                                    persist({ store.addItems(setOf(open.id), batch) }) {
                                        picker = null
                                        selected = emptySet()
                                    }
                                },
                                enabled = selected.isNotEmpty() && !busy,
                            ) { Text(t("Add", "Tambah")) }
                            selected.isNotEmpty() -> {
                                var more by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(onClick = { more = true }, enabled = !busy) {
                                        RayaIcon(R.drawable.ic_more_vert, t("Selected media actions", "Aksi foto terpilih"))
                                    }
                                    DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                                        DropdownMenuItem(
                                            text = { Text(t("Move or save", "Pindah atau simpan")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_native_move, null) },
                                            onClick = {
                                                more = false
                                                onTransfer(gridItems.filter { it.key in selected }, open.id)
                                            },
                                        )
                                        if (gridItems.any { it.key in selected && !it.isVideo && !it.isGif }) {
                                            DropdownMenuItem(
                                                text = { Text(t("Remove metadata", "Bersihkan metadata")) },
                                                leadingIcon = { RayaIcon(R.drawable.ic_shield, null) },
                                                onClick = {
                                                    more = false
                                                    onMetadataCopies(gridItems.filter { it.key in selected })
                                                },
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text(t("Remove from this collection", "Keluarkan dari koleksi")) },
                                            onClick = { more = false; removing = true },
                                        )
                                    }
                                }
                            }
                            else -> CollectionActions(
                                onAddMedia = { beginPick(Picker.Media) },
                                onFolders = { beginPick(Picker.Folders) },
                                onRename = { naming = true },
                                onDelete = { deleting = true },
                            )
                        }
                    })
                    if (picking) CollectionPickerTabs(Picker.Media, busy, ::beginPick)
                    if (!picking && selected.isEmpty()) {
                        CollectionRelinkAction(collection = open, library = library, fullLibrary = items,
                            loading = libraryLoading, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                    var dragBase by remember(picker) { mutableStateOf(setOf<String>()) }
                    var dragAdd by remember(picker) { mutableStateOf(true) }
                    if (contents == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    } else key(picker) { MediaGrid(
                        items = gridItems,
                        columns = prefs.columns,
                        grouped = false,
                        onColumnsChange = vm::setColumns,
                        favorites = prefs.favorites,
                        settings = prefs.settings,
                        selected = selected,
                        selectionMode = picking || selected.isNotEmpty(),
                        onOpen = { if (picking) selected = selected.toggle(it.key) else onOpenViewer(gridItems, it) },
                        onToggleSelect = { selected = selected.toggle(it.key) },
                        onStartSelection = { selected = setOf(it.key) },
                        onDragSelect = { anchor, current, start, forceAdd ->
                            if (anchor in gridItems.indices && current in gridItems.indices) {
                                if (start) {
                                    dragBase = selected
                                    dragAdd = forceAdd || gridItems[anchor].key !in selected
                                }
                                val range = gridItems.subList(minOf(anchor, current), maxOf(anchor, current) + 1)
                                selected = if (dragAdd) dragBase + range.map { it.key } else dragBase - range.map { it.key }.toSet()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        returnKey = if (picking) null else vm.pendingReturnKey,
                        onReturnConsumed = { vm.pendingReturnKey = null },
                        emptyContent = {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                EmptyState(
                                    title = if (picking) t("No media to add", "Tidak ada media untuk ditambah")
                                    else t("Collection is empty", "Koleksi masih kosong"),
                                    message = if (picking) "" else t("Use + to add photos or whole albums.", "Pakai + untuk tambah foto atau album utuh."),
                                    icon = R.drawable.ic_photo_album,
                                )
                            }
                        },
                    ) }
                }
            }
        }
        SnackbarHost(snack, modifier = Modifier.align(Alignment.BottomCenter))
    }
    when (openedUtility) {
        "ai" -> AiCollectionsSheet(library, onDismiss = { openedUtility = null }, onOpen = { items, item ->
            openedUtility = null
            onOpenViewer(items, item)
        })
        "inbox" -> GalleryInboxSheet(library, onDismiss = { openedUtility = null }, onOpen = { items, item ->
            openedUtility = null
            onOpenViewer(items, item)
        }, onOrganize = { batch ->
            openedUtility = null
            onInboxOrganize(batch)
        })
    }

    if (naming) CollectionNameDialog(
        collection = open,
        otherTitles = collections.filter { it.id != open?.id }.map { it.name },
        busy = busy,
        onDismiss = { naming = false },
        onSave = { title ->
            persist(
                action = {
                    if (open != null) store.rename(open.id, title)
                    else store.create(title)?.let { openId = it; true } ?: false
                },
                onSuccess = {
                    naming = false
                    if (open == null) beginPick(Picker.Media)
                },
            )
        },
    )
    if (open != null && deleting) AlertDialog(
        onDismissRequest = { if (!busy) deleting = false },
        title = { Text(t("Delete collection?", "Hapus koleksi?")) },
        text = { Text(t("Photos and videos stay on this device.", "Foto dan video tetap ada di perangkat.")) },
        confirmButton = { TextButton(onClick = {
            persist({ store.delete(open.id) }) {
                deleting = false
                openId = null
            }
        }, enabled = !busy) { Text(t("Delete", "Hapus")) } },
        dismissButton = { TextButton(onClick = { deleting = false }, enabled = !busy) { Text(t("Cancel", "Batal")) } },
    )
    if (open != null && removing) AlertDialog(
        onDismissRequest = { if (!busy) removing = false },
        title = { Text(t("Remove from collection?", "Keluarkan dari koleksi?")) },
        text = { Text(t("The files stay on this device.", "File tetap ada di perangkat.")) },
        confirmButton = { TextButton(onClick = {
            val batch = members.filter { it.key in selected }
            persist({ store.removeItems(open.id, batch) }) {
                removing = false
                selected = emptySet()
            }
        }, enabled = !busy) { Text(t("Remove", "Keluarkan")) } },
        dismissButton = { TextButton(onClick = { removing = false }, enabled = !busy) { Text(t("Cancel", "Batal")) } },
    )
}

private fun Set<String>.toggle(key: String): Set<String> = if (key in this) this - key else this + key

@Composable
private fun CollectionHeader(title: String, onBack: (() -> Unit)? = null, action: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = if (onBack != null) 4.dp else 16.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onClick = onBack) { RayaIcon(R.drawable.ic_arrow_back, t("Back", "Kembali")) }
        Text(title, modifier = Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        action()
    }
}

@Composable
private fun CollectionShortcut(title: String, icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            RayaIcon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CollectionTile(card: CollectionCard, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Surface(onClick = onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth()) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                Box(Modifier.fillMaxWidth().aspectRatio(1.65f), contentAlignment = Alignment.Center) {
                    if (card.cover != null) MediaThumb(
                        card.cover, modifier = Modifier.fillMaxSize().clip(shape), contentDescription = null,
                        cornerRadius = 0, showDurationBadge = false, animateGif = false,
                    ) else RayaIcon(R.drawable.ic_photo_album, null, Modifier.size(28.dp))
                }
            }
            Text(card.collection.name, Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t("${card.count} items", "${card.count} item"), Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CollectionActions(onAddMedia: () -> Unit, onFolders: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(onClick = { adding = true }) { RayaIcon(R.drawable.raya_smart_add, t("Add to collection", "Tambah ke koleksi")) }
        DropdownMenu(expanded = adding, onDismissRequest = { adding = false }) {
            DropdownMenuItem(text = { Text(t("Photos and videos", "Foto dan video")) },
                leadingIcon = { RayaIcon(R.drawable.ic_photo_album, null) }, onClick = { adding = false; onAddMedia() })
            DropdownMenuItem(text = { Text(t("Entire albums", "Album utuh")) },
                leadingIcon = { RayaIcon(R.drawable.raya_smart_album, null) }, onClick = { adding = false; onFolders() })
        }
    }
    Box {
        IconButton(onClick = { more = true }) { RayaIcon(R.drawable.ic_more_vert, t("Collection options", "Opsi koleksi")) }
        DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
            DropdownMenuItem(text = { Text(t("Rename", "Ubah nama")) }, onClick = { more = false; onRename() })
            DropdownMenuItem(text = { Text(t("Delete collection", "Hapus koleksi")) }, onClick = { more = false; onDelete() })
        }
    }
}

@Composable
private fun CollectionPickerTabs(current: Picker, busy: Boolean, onPick: (Picker) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(current == Picker.Media, { onPick(Picker.Media) }, { Text(t("Photos & video", "Foto & video")) }, enabled = !busy)
        FilterChip(current == Picker.Folders, { onPick(Picker.Folders) }, { Text(t("Albums", "Album")) }, enabled = !busy)
    }
}

@Composable
private fun CollectionFolderPicker(
    library: List<MediaItem>,
    followed: Set<CollectionFolderKey>,
    busy: Boolean,
    onToggle: (CollectionFolderKey, Boolean) -> Unit,
) {
    val revision = remember(library, followed) { Any() }
    val result by produceState<Pair<Any, List<CollectionAlbumTile>>?>(null, revision) {
        value = withContext(Dispatchers.Default) {
            val counts = HashMap<CollectionFolderKey, Int>()
            val covers = HashMap<CollectionFolderKey, MediaItem>()
            followed.forEach { counts[it] = 0 }
            library.forEach { item ->
                collectionFolderKey(item)?.let { key ->
                    counts[key] = (counts[key] ?: 0) + 1
                    covers.putIfAbsent(key, item)
                }
            }
            revision to counts.map { (key, count) -> CollectionAlbumTile(key, count, covers[key]) }
                .sortedWith(compareBy<CollectionAlbumTile>({ it.key !in followed }, { it.name.lowercase() }, { it.key.volume }))
        }
    }
    val current = result?.takeIf { it.first === revision }
    val folders = current?.second.orEmpty()
    val duplicateNames = remember(folders) {
        folders.groupingBy { it.name.lowercase() }.eachCount().filterValues { it > 1 }.keys
    }
    val thumbnailPx = with(LocalDensity.current) { 160.dp.roundToPx() }
    if (current == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else if (folders.isEmpty()) {
        EmptyState(t("No albums", "Belum ada album"), "")
    } else LazyVerticalGrid(
        columns = GridCells.Adaptive(132.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(t("New photos in an added album appear here too.",
                "Foto baru di album yang dipilih ikut muncul di koleksi."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(folders, key = { "${it.key.volume}:${it.key.relativePath}" }) { entry ->
            val marked = entry.key in followed
            val detail = if (entry.name.lowercase() in duplicateNames)
                "${entry.key.relativePath} · ${entry.key.volume}"
            else t("${entry.count} items", "${entry.count} item")
            TransferDestinationTile(
                name = entry.name,
                subtitle = detail,
                cover = entry.cover,
                thumbnailPx = thumbnailPx,
                selected = marked,
                indicator = { Checkbox(marked, onCheckedChange = null, enabled = !busy) },
                modifier = Modifier.toggleable(value = marked, enabled = !busy, role = Role.Checkbox) {
                    onToggle(entry.key, it)
                },
            )
        }
    }
}

private data class CollectionAlbumTile(val key: CollectionFolderKey, val count: Int, val cover: MediaItem?) {
    val name: String get() = key.relativePath.substringAfterLast('/')
}

@Composable
private fun CollectionNameDialog(
    collection: RayaCollection?,
    otherTitles: List<String>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by rememberSaveable(collection?.id) { mutableStateOf(collection?.name.orEmpty()) }
    val title = normalizedCollectionName(value)
    val duplicate = title != null && otherTitles.any { it.equals(title, ignoreCase = true) }
    val invalid = title == null && value.isNotBlank()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (collection == null) t("New collection", "Koleksi baru") else t("Rename collection", "Ubah nama koleksi")) },
        text = {
            OutlinedTextField(value, { if (it.length <= 64) value = it }, singleLine = true,
                enabled = !busy, isError = duplicate || invalid, label = { Text(t("Name", "Nama")) },
                supportingText = when {
                    duplicate -> ({ Text(t("Name already in use", "Nama sudah dipakai")) })
                    invalid -> ({ Text(t("Name contains an unsupported character", "Nama berisi karakter yang tidak didukung")) })
                    else -> null
                })
        },
        confirmButton = {
            Button(onClick = { title?.let(onSave) }, enabled = !busy && !duplicate && title != null && title != collection?.name) {
                Text(if (collection == null) t("Create", "Buat") else t("Save", "Simpan"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(t("Cancel", "Batal")) } },
    )
}
