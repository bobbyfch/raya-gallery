package com.limaraya.raya.feature.collections

import com.limaraya.raya.ui.components.GalleryLoading
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import com.limaraya.raya.ui.components.CenteredGalleryBar
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.data.evalSmartAlbum
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.ui.components.CollectionDeleteDialog
import java.util.UUID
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
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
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
    visibleLibraryItems: List<MediaItem>,
    partialMediaAccess: Boolean,
    onOpenSlideshow: (List<MediaItem>) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVault: () -> Unit,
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
    val smartAlbums by vm.smartAlbums.collectAsStateWithLifecycle()
    val itemMeta by vm.itemMeta.collectAsStateWithLifecycle()
    var smartDraft by remember { mutableStateOf<SmartAlbum?>(null) }
    var openSmartId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteSmartId by rememberSaveable { mutableStateOf<String?>(null) }
    val smart = smartAlbums.firstOrNull { it.id == openSmartId }
    val deletingSmart = smartAlbums.firstOrNull { it.id == deleteSmartId }
    data class SmartResult(val revision: Any, val items: List<MediaItem>)
    val reviewRevision = remember(deletingSmart, visibleLibraryItems, itemMeta) { Any() }
    val smartReview by produceState<SmartResult?>(null, reviewRevision) {
        value = deletingSmart?.let { entry ->
            withContext(Dispatchers.Default) { SmartResult(reviewRevision, evalSmartAlbum(entry.query, visibleLibraryItems, itemMeta)) }
        }
    }
    val reviewItems = smartReview?.takeIf { it.revision === reviewRevision }?.items
    val favoriteKeySet = prefs.favorites
    val favoriteCover by produceState<MediaItem?>(null, visibleLibraryItems, favoriteKeySet) {
        value = withContext(Dispatchers.Default) {
            visibleLibraryItems.asSequence().filter { it.key in favoriteKeySet }.maxByOrNull { it.sortTimeMs }
        }
    }
    val smartCoverSamples = remember(visibleLibraryItems) { visibleLibraryItems.take(256) }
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
                    var utilities by remember { mutableStateOf(false) }
                    CenteredGalleryBar(
                        highContrast = prefs.settings.highContrast,
                        start = {
                            Box {
                                IconButton(onClick = { utilities = true }) {
                                    RayaIcon(R.drawable.ic_raya_dots_three_light, t("More", "Lainnya"))
                                }
                                RayaDropdownMenu(expanded = utilities, onDismissRequest = { utilities = false }) {
                                    RayaDropdownMenuItem(
                                        text = { Text(t("Trash", "Sampah")) },
                                        leadingIcon = { RayaIcon(R.drawable.ic_raya_trash_light, null) },
                                        onClick = { utilities = false; onOpenTrash() },
                                    )
                                    RayaDropdownMenuItem(text = { Text(t("Archive", "Arsip")) },
                                        leadingIcon = { RayaIcon(R.drawable.ic_archive, null) },
                                        onClick = { utilities = false; onOpenArchive() })
                                    RayaDropdownMenuItem(text = { Text(t("Memories", "Kenangan")) },
                                        leadingIcon = { RayaIcon(R.drawable.ic_memories, null) },
                                        onClick = { utilities = false; onOpenMemories() })
                                    RayaDropdownMenuItem(text = { Text(t("AI sources", "Sumber AI")) },
                                        leadingIcon = { RayaIcon(R.drawable.ic_raya_ai_source, null) },
                                        onClick = { utilities = false; openedUtility = "ai" })
                                    RayaDropdownMenuItem(text = { Text(t("Inbox", "Kotak Masuk")) },
                                        leadingIcon = { RayaIcon(R.drawable.ic_raya_folder_light, null) },
                                        onClick = { utilities = false; openedUtility = "inbox" })
                                }
                            }
                        },
                        end = {
                            IconButton(onClick = onOpenSettings) {
                                RayaIcon(R.drawable.ic_raya_gear_six_light, t("Settings", "Pengaturan"))
                            }
                        },
                    ) {
                        Text(t("You", "Kamu"), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(134.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "personal-shortcuts") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PersonalTile(t("Favorites", "Favorit"), R.drawable.ic_raya_heart_light,
                                    onOpenFavorites, Modifier.weight(1f),
                                    cover = favoriteCover?.takeIf { it.key in favoriteKeySet })
                                PersonalTile("Vault", R.drawable.ic_raya_lock_key_light, onOpenVault,
                                    Modifier.weight(1f), locked = true)
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }, key = "collections-header") {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(t("Collections", "Koleksi"), Modifier.weight(1f).semantics { heading() },
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                var create by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(onClick = {
                                        if (prefs.settings.showSmartAlbums) create = true else naming = true
                                    }) { RayaIcon(R.drawable.ic_raya_plus_light, t("New collection", "Koleksi baru")) }
                                    RayaDropdownMenu(expanded = create, onDismissRequest = { create = false }) {
                                        RayaDropdownMenuItem(text = { Text(t("Regular collection", "Koleksi biasa")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_raya_folder_light, null) },
                                            onClick = { create = false; naming = true })
                                        RayaDropdownMenuItem(text = { Text(t("Automatic collection", "Koleksi otomatis")) },
                                            leadingIcon = { RayaIcon(R.drawable.raya_smart_album, null) },
                                            onClick = { create = false; smartDraft = SmartAlbum(UUID.randomUUID().toString(), "", "") })
                                        SmartAlbumTemplate.entries.forEach { template ->
                                            RayaDropdownMenuItem(text = { Text(template.title) },
                                                leadingIcon = { RayaIcon(template.icon, null) },
                                                onClick = {
                                                    create = false
                                                    smartDraft = SmartAlbum(UUID.randomUUID().toString(), template.title, template.query)
                                                })
                                        }
                                    }
                                }
                            }
                        }
                        if (collections.isEmpty() && (smartAlbums.isEmpty() || !prefs.settings.showSmartAlbums)) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "collections-empty") {
                                Text(t("Use + to create a collection.", "Pakai + untuk bikin koleksi."),
                                    Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(cards, key = { "manual:${it.collection.id}" }) { card ->
                            CollectionTile(card.collection.name, t("${card.count} items", "${card.count} item"),
                                card.cover?.takeIf { library.isNotEmpty() }) { selected = emptySet(); openId = card.collection.id }
                        }
                        if (prefs.settings.showSmartAlbums) items(smartAlbums, key = { "smart:${it.id}" }) { entry ->
                            val cover by produceState<MediaItem?>(null, entry, smartCoverSamples, itemMeta) {
                                value = withContext(Dispatchers.Default) {
                                    evalSmartAlbum(entry.query, smartCoverSamples, itemMeta).firstOrNull()
                                }
                            }
                            CollectionTile(entry.name, t("Automatic", "Otomatis"), cover) { openSmartId = entry.id }
                        }
                    }
                }
                open == null -> {
                    CollectionHeader(t("Collections", "Koleksi"), onBack = ::goBack)
                    GalleryLoading(Modifier.fillMaxSize(), t("Loading collection", "Memuat koleksi"))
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
                                        RayaIcon(R.drawable.ic_raya_dots_three_vertical_light, t("Selected media actions", "Aksi foto terpilih"))
                                    }
                                    RayaDropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Move or save", "Pindah atau simpan")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_native_move, null) },
                                            onClick = {
                                                more = false
                                                onTransfer(gridItems.filter { it.key in selected }, open.id)
                                            },
                                        )
                                        if (gridItems.any { it.key in selected && !it.isVideo && !it.isGif }) {
                                            RayaDropdownMenuItem(
                                                text = { Text(t("Remove metadata", "Bersihkan metadata")) },
                                                leadingIcon = { RayaIcon(R.drawable.ic_shield, null) },
                                                onClick = {
                                                    more = false
                                                    onMetadataCopies(gridItems.filter { it.key in selected })
                                                },
                                            )
                                        }
                                        RayaDropdownMenuItem(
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
                    if (contents == null) GalleryLoading(Modifier.weight(1f).fillMaxWidth(),
                        t("Loading photos", "Memuat foto")) else key(picker) { MediaGrid(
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
                                    icon = R.drawable.ic_raya_folder_light,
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

    smart?.let { entry ->
        SmartAlbumContents(entry, visibleLibraryItems, itemMeta,
            onDismiss = { openSmartId = null },
            onEdit = { smartDraft = entry },
            onDelete = { deleteSmartId = entry.id },
            onOpen = { results, item -> openSmartId = null; onOpenViewer(results, item) },
            onSlideshow = { results -> openSmartId = null; onOpenSlideshow(results) })
    }
    smartDraft?.let { draft ->
        key(draft.id) {
            SmartAlbumEditor(draft, smartAlbums.any { it.id == draft.id }, visibleLibraryItems, itemMeta,
                onDismiss = { smartDraft = null }, onSave = { vm.saveSmartAlbum(it); smartDraft = null })
        }
    }
    deletingSmart?.let { entry ->
        CollectionDeleteDialog(
            name = entry.name,
            items = reviewItems.orEmpty(),
            allowTrashContents = prefs.settings.deleteBehavior != DeleteBehavior.Permanent,
            accessesEntireLibrary = !partialMediaAccess && !libraryLoading && reviewItems != null,
            onDismiss = { deleteSmartId = null },
            onDeleteCollection = {
                if (openSmartId == entry.id) openSmartId = null
                deleteSmartId = null
                vm.deleteSmartAlbum(entry.id)
            },
            onMediaChanged = { vm.reload() },
        )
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
    if (open != null && deleting) CollectionDeleteDialog(
        name = open.name,
        items = members,
        allowTrashContents = prefs.settings.deleteBehavior != DeleteBehavior.Permanent,
        accessesEntireLibrary = !partialMediaAccess && !libraryLoading && contents != null,
        onDismiss = { if (!busy) deleting = false },
        onDeleteCollection = {
            persist({ store.delete(open.id) }) {
                deleting = false
                openId = null
            }
        },
        onMediaChanged = { vm.reload() },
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
        if (onBack != null) IconButton(onClick = onBack) { RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back", "Kembali")) }
        Text(title, modifier = Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        action()
    }
}

@Composable
private fun PersonalTile(
    title: String, icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier,
    cover: MediaItem? = null, locked: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val darkGlass = Color(0xFF172B49)
    val foreground = if (locked || cover != null) Color.White else colors.onSurface
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(17.dp),
        color = if (locked) darkGlass else colors.surfaceVariant.copy(alpha = 0.36f),
        border = BorderStroke(1.dp, colors.onSurface.copy(alpha = 0.08f))) {
        Box(Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
            if (cover != null) {
                MediaThumb(cover, Modifier.matchParentSize(), contentDescription = null,
                    cornerRadius = 0, showDurationBadge = false, sizePx = 256, animateGif = false)
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    listOf(Color(0xE6152030), Color(0x80202B3B)))))
            } else if (locked) {
                Box(Modifier.matchParentSize().background(Brush.linearGradient(
                    listOf(Color(0xFF294D79), darkGlass))))
            }
            Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                RayaIcon(icon, null, Modifier.size(21.dp), tint = foreground)
                Text(title, color = foreground, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CollectionTile(name: String, subtitle: String, cover: MediaItem?, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = shape, color = colors.surface,
        border = BorderStroke(1.dp, colors.onSurface.copy(alpha = 0.10f))) {
        Column(Modifier.fillMaxWidth()) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                Box(Modifier.fillMaxWidth().aspectRatio(1.65f), contentAlignment = Alignment.Center) {
                    if (cover != null) MediaThumb(
                        cover, modifier = Modifier.fillMaxSize().clip(shape), contentDescription = null,
                        cornerRadius = 0, showDurationBadge = false, animateGif = false,
                    ) else RayaIcon(R.drawable.ic_raya_folder_light, null, Modifier.size(28.dp))
                }
            }
            Text(name, Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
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
        RayaDropdownMenu(expanded = adding, onDismissRequest = { adding = false }) {
            RayaDropdownMenuItem(text = { Text(t("Photos and videos", "Foto dan video")) },
                leadingIcon = { RayaIcon(R.drawable.ic_raya_folder_light, null) }, onClick = { adding = false; onAddMedia() })
            RayaDropdownMenuItem(text = { Text(t("Entire albums", "Album utuh")) },
                leadingIcon = { RayaIcon(R.drawable.raya_smart_album, null) }, onClick = { adding = false; onFolders() })
        }
    }
    Box {
        IconButton(onClick = { more = true }) { RayaIcon(R.drawable.ic_raya_dots_three_vertical_light, t("Collection options", "Opsi koleksi")) }
        RayaDropdownMenu(expanded = more, onDismissRequest = { more = false }) {
            RayaDropdownMenuItem(text = { Text(t("Rename", "Ubah nama")) }, onClick = { more = false; onRename() })
            RayaDropdownMenuItem(text = { Text(t("Delete collection", "Hapus koleksi")) }, onClick = { more = false; onDelete() })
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
        GalleryLoading(Modifier.fillMaxSize(), t("Loading collection", "Memuat koleksi"))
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
