package com.limaraya.raya.feature.collections

import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.data.t

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.limaraya.raya.ui.components.RayaFullscreenDialogBars
import com.limaraya.raya.R
import com.limaraya.raya.data.RangeSelectionSession
import com.limaraya.raya.RayaViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.normalizedCollectionName
import com.limaraya.raya.data.pickerSourcesCurrent
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.selectionMembership
import com.limaraya.raya.feature.viewer.canComparePhotos
import com.limaraya.raya.ui.components.favoriteSelectionActions
import com.limaraya.raya.ui.components.DetailHero
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberGalleryDeletion
import com.limaraya.raya.ui.components.frameworkCanManageMedia
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.data.PhotoColor
import com.limaraya.raya.data.SmartInsight
import com.limaraya.raya.data.SmartInsightsCache
import com.limaraya.raya.data.evalSmartAlbum
import com.limaraya.raya.data.toggleSearchFacet
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal enum class SmartAlbumTemplate(val query: String) {
    RecentVideos("video minggu ini"), Screenshots("screenshot"), LargeFiles(">50mb"), RecentlyAdded("added:7d"), RecentlyChanged("changed:7d"), Downloads("source:download"),
    NightPhotos("foto time:night"), WithLocation("location:yes"), Portrait("orientation:portrait"),
    Panorama("ratio:pano"), Hdr("hdr:yes"), LongVideos("duration:long"),
    Blurry("quality:blurry"), BluePhotos("color:blue"), RawPhotos("format:dng");

    val title: String
        get() = when (this) {
            RecentVideos -> t("Last 7 days · Videos", "7 hari terakhir · Video")
            Screenshots -> t("Screenshots", "Tangkapan layar")
            LargeFiles -> t("50 MB or more", "Minimal 50 MB")
            RecentlyAdded -> t("Recently added", "Baru disimpan")
            RecentlyChanged -> t("Recently changed", "Baru diubah")
            Downloads -> t("Downloads", "Unduhan")
            NightPhotos -> t("Night photos", "Foto malam")
            WithLocation -> t("With location", "Ada lokasi")
            Portrait -> t("Portrait", "Potret")
            Panorama -> t("Panorama", "Panorama")
            Hdr -> t("HDR", "HDR")
            LongVideos -> t("Long videos", "Video panjang")
            Blurry -> t("Possibly blurry", "Mungkin buram")
            BluePhotos -> t("Mostly blue", "Dominan biru")
            RawPhotos -> t("RAW", "RAW")
        }

    val icon: Int
        get() = when (this) {
            RecentVideos -> R.drawable.ic_movie
            Screenshots -> R.drawable.ic_screenshot_monitor
            LargeFiles -> R.drawable.ic_raya_folder_light
            RecentlyAdded -> R.drawable.ic_photo_album
            RecentlyChanged -> R.drawable.ic_native_edit
            Downloads -> R.drawable.ic_raya_folder_light
            NightPhotos, WithLocation, Portrait, Panorama, Hdr, LongVideos, Blurry, BluePhotos, RawPhotos ->
                R.drawable.raya_smart_album
        }
}

internal fun displaySmartRule(query: String): String =
    SmartAlbumTemplate.entries.firstOrNull { query.equals(it.query, ignoreCase = true) }?.title ?: query

@Composable
internal fun rememberSmartInsights(items: List<MediaItem>): Map<String, SmartInsight> {
    val context = LocalContext.current
    val version by AutoCollectionsState.smartVersion.collectAsStateWithLifecycle()
    val insights by produceState<Map<String, SmartInsight>>(emptyMap(), items, version) {
        value = SmartInsightsCache.snapshot(context, items.filterNot { it.trashed })
    }
    return insights
}

@Composable
private fun SmartAlbumMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSlideshow: (() -> Unit)? = null,
) {
    RayaDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        RayaDropdownMenuItem(
            text = { Text(t("Edit automatic collection", "Edit koleksi otomatis")) },
            leadingIcon = { RayaIcon(R.drawable.ic_raya_dots_three_light, null) },
            onClick = { onDismiss(); onEdit() },
        )
        if (onSlideshow != null) {
            RayaDropdownMenuItem(
                text = { Text(t("Slideshow", "Tayangan foto")) },
                leadingIcon = { RayaIcon(R.drawable.ic_slideshow, null) },
                onClick = { onDismiss(); onSlideshow() },
            )
        }
        RayaDropdownMenuItem(
            text = { Text(t("Delete collection", "Hapus koleksi")) },
            leadingIcon = { RayaIcon(R.drawable.ic_raya_trash_regular, null) },
            onClick = { onDismiss(); onDelete() },
        )
    }
}

@Composable
internal fun SmartAlbumEditor(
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
    val insights = rememberSmartInsights(allItems)
    val count by produceState<Int?>(null, rule, allItems, itemMeta, insights) {
        value = null
        if (rule.isNotBlank()) {
            delay(250)
            value = withContext(Dispatchers.Default) { evalSmartAlbum(rule, allItems, itemMeta, insights).size }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing) t("Edit automatic collection", "Edit koleksi otomatis") else t("New automatic collection", "Koleksi otomatis baru")) },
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
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmartAlbumTemplate.entries.forEach { template ->
                        FilterChip(
                            shape = RoundedCornerShape(50),
                            selected = rule.equals(template.query, ignoreCase = true),
                            onClick = {
                                query = if (rule.equals(template.query, ignoreCase = true)) ""
                                    else if (rule.isBlank()) template.query
                                    else "$rule ${template.query}"
                                if (name.isBlank()) name = template.title
                            },
                            label = { Text(template.title) },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PhotoColor.entries.forEach { color ->
                        FilterChip(
                            shape = RoundedCornerShape(50),
                            selected = "color:${color.token}" in rule.lowercase(),
                            onClick = { query = toggleSearchFacet(query, "color", color.token) },
                            label = { Text(color.label) },
                            leadingIcon = {
                                Box(
                                    Modifier.size(16.dp)
                                        .background(
                                            com.limaraya.raya.feature.search.photoColorSwatch(color),
                                            RoundedCornerShape(50),
                                        )
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)),
                                )
                            },
                        )
                    }
                }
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
internal fun SmartAlbumContents(
    vm: RayaViewModel,
    smart: SmartAlbum,
    allItems: List<MediaItem>,
    itemMeta: Map<String, ItemMeta>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onSlideshow: (List<MediaItem>) -> Unit,
    onCollage: ((List<MediaItem>) -> Unit)? = null,
    onCompare: ((List<MediaItem>) -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val insights = rememberSmartInsights(allItems)
    val revision = remember(smart.query, allItems, itemMeta, insights) { Any() }
    val latest by produceState<Pair<Any, List<MediaItem>>?>(null, revision) {
        value = withContext(Dispatchers.Default) { revision to evalSmartAlbum(smart.query, allItems, itemMeta, insights) }
    }
    val output = latest?.takeIf { it.first === revision }?.second
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val source by vm.items.collectAsStateWithLifecycle()
    val capturedSource = source
    val currentOutput by rememberUpdatedState(output)
    var selected by remember(smart.id) { mutableStateOf(emptySet<String>()) }
    val dragSession = remember(revision) { RangeSelectionSession() }
    var share by remember(revision) { mutableStateOf<List<MediaItem>?>(null) }
    var deleteReview by remember(revision) { mutableStateOf<List<MediaItem>?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val collectionStore = remember(context.applicationContext) { RayaCollectionsStore(context.applicationContext) }
    var snapshotReview by remember(revision) { mutableStateOf<List<MediaItem>?>(null) }
    var snapshotName by remember(revision) { mutableStateOf("") }
    var snapshotBusy by remember { mutableStateOf(false) }
    var snapshotError by remember(revision) { mutableStateOf(false) }

    val rows = output.orEmpty()
    val positionsByKey = remember(output) { rows.withIndex().associate { (index, row) -> row.key to index } }
    val selectedMedia = remember(output, selected) {
        when {
            selected.isEmpty() -> emptyList()
            selected.size <= rows.size / 8 -> selected.mapNotNull(positionsByKey::get).sorted().map(rows::get)
            else -> rows.filter { it.key in selected }
        }
    }
    val selectedKeys = remember(selectedMedia) { selectedMedia.mapTo(HashSet()) { it.key } }
    fun currentResults(): List<MediaItem>? = output?.takeIf {
        currentOutput === it && vm.items.value === capturedSource &&
            vm.prefs.value.hiddenBuckets == prefs.hiddenBuckets &&
            vm.prefs.value.archived == prefs.archived && vm.itemMeta.value === itemMeta
    }
    fun currentSelection(): List<MediaItem> =
        selectedMedia.takeIf { currentResults() != null && selected == selectedKeys }.orEmpty()
    LaunchedEffect(output, selected) {
        if (output != null && currentOutput === output && selected != selectedKeys) selected = selectedKeys
    }
    val onDeleteResult: (Boolean) -> Unit = { complete ->
        if (complete) selected = emptySet()
        vm.reload()
    }
    val authorizeDelete: (List<MediaItem>) -> Boolean = { batch ->
        val allowed = currentSelection().toHashSet()
        batch.isNotEmpty() && batch.all { it in allowed }
    }
    val deleteItems = rememberGalleryDeletion(
        "gallery-delete-smart",
        prefs.settings.copy(deleteBehavior = com.limaraya.raya.data.DeleteBehavior.AndroidTrash, confirmMoveToTrash = true),
        onDeleteResult, authorize = authorizeDelete)
    val deleteForever = rememberGalleryDeletion("gallery-delete-smart-permanent", prefs.settings, onDeleteResult, forcePermanent = true, authorize = authorizeDelete)
    val back = { if (selected.isNotEmpty()) selected = emptySet() else onDismiss() }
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
                    Column(Modifier.weight(1f)) {
                        Text(if (selectedKeys.isEmpty()) smart.name else
                            t("${selectedKeys.size} selected", "${selectedKeys.size} dipilih"), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(displaySmartRule(smart.query),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (selectedKeys.isEmpty()) Box {
                        IconButton(onClick = { menu = true }) {
                            RayaIcon(R.drawable.ic_raya_dots_three_light, t("Collection options", "Opsi koleksi"))
                        }
                        SmartAlbumMenu(
                            menu, { menu = false }, onEdit, onDelete,
                            onSlideshow = output?.takeIf { it.isNotEmpty() }?.let { items ->
                                { currentResults()?.takeIf { it === items }?.let(onSlideshow) }
                            },
                        )
                    }
                }
                val results = output
                if (results == null) {
                    GalleryLoading(Modifier.weight(1f).fillMaxWidth(), t("Finding album contents", "Memuat isi album"))
                } else if (results.isEmpty()) {
                    Column(Modifier.weight(1f).fillMaxWidth()) {
                        DetailHero(
                            title = smart.name,
                            kindLabel = t("Smart album", "Album pintar"),
                            items = results,
                            cover = null,
                            description = displaySmartRule(smart.query),
                        )
                        Box(Modifier.weight(1f)) {
                            EmptyState(
                                title = t("No matches yet", "Belum ada yang cocok"),
                                message = t("Edit the search rule to include more.", "Edit filter untuk menampilkan lebih banyak."),
                                icon = R.drawable.raya_smart_album,
                            )
                        }
                    }
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        MediaGrid(
                            items = results,
                            sharedOpenEnabled = false,
                            columns = prefs.columns,
                            grouped = false,
                            onColumnsChange = vm::setColumns,
                            favorites = prefs.favorites,
                            settings = prefs.settings,
                            selected = selectedKeys,
                            selectionMode = selectedKeys.isNotEmpty(),
                            interactionScope = revision,
                            interactionEnabled = currentResults() != null,
                            onOpen = { item -> currentResults()?.let { onOpen(it, item) } },
                            onToggleSelect = { if (currentResults() != null)
                                selected = if (it.key in selected) selected - it.key else selected + it.key },
                            onStartSelection = { if (currentResults() != null) selected = selected + it.key },
                            onDragSelect = { anchor, current, start, forceAdd ->
                                val live = currentResults()
                                if (live != null && anchor in live.indices && current in live.indices) {
                                    selected = dragSession.select(live, selected, anchor, current, start, forceAdd,
                                        keyOf = MediaItem::key)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            headerContent = {
                                val cover = results.firstOrNull()
                                DetailHero(
                                    title = smart.name,
                                    kindLabel = t("Smart album", "Album pintar"),
                                    items = results,
                                    cover = cover,
                                    description = displaySmartRule(smart.query),
                                    onCoverClick = cover?.takeIf { selectedKeys.isEmpty() }?.let { item ->
                                        { currentResults()?.let { onOpen(it, item) } }
                                    },
                                )
                            },
                            contentPadding = PaddingValues(start = 3.dp, end = 3.dp, bottom = 110.dp),
                            emptyContent = {},
                        )
                        RouteSelectionBar(
                            state = if (selectedMedia.isEmpty()) null else SelectionBarState(
                                count = selectedMedia.size,
                                onClose = { selected = emptySet() },
                                currentItems = ::currentSelection,
                                actions = listOf(
                                    SelectionAction(SelectionActionId.Bagikan, R.drawable.ic_raya_share_network_regular,
                                        t("Share", "Bagikan")) { currentSelection().takeIf { it.isNotEmpty() }?.let { share = it } },
                                ) + favoriteSelectionActions(selectionMembership(selectedKeys, prefs.favorites)) { favorite ->
                                    currentSelection().takeIf { it.isNotEmpty() }?.let {
                                        vm.setFavoritesFor(it, favorite)
                                        selected = emptySet()
                                    }
                                } + listOf(
                                    SelectionAction(SelectionActionId.PindahSalin, R.drawable.ic_raya_folder_light,
                                        t("Save as collection", "Simpan sebagai koleksi")) {
                                        val chosen = currentSelection()
                                        if (chosen.isNotEmpty()) { snapshotReview = chosen; snapshotName = ""; snapshotError = false }
                                    },
                                    SelectionAction(SelectionActionId.PilihSemua, R.drawable.ic_done_all,
                                        t("Select all", "Pilih semua")) {
                                        currentResults()?.let { selected = it.mapTo(HashSet()) { item -> item.key } }
                                    },
                                    SelectionAction(SelectionActionId.Slideshow, R.drawable.ic_slideshow,
                                        t("Slideshow", "Slideshow")) {
                                        currentSelection().takeIf { it.isNotEmpty() }?.let {
                                            selected = emptySet()
                                            onSlideshow(it)
                                        }
                                    },
                                ) + listOfNotNull(
                                    if (selectedMedia.all(::frameworkCanManageMedia)) SelectionAction(
                                        SelectionActionId.Hapus, R.drawable.ic_raya_trash_regular,
                                        t("Delete original files", "Hapus file asli"), destructive = true,
                                    ) {
                                        currentSelection().takeIf { it.isNotEmpty() }?.let { deleteReview = it }
                                    } else null,
                                    onCollage?.takeIf { selectedMedia.any { !it.isVideo } }?.let { callback ->
                                        SelectionAction(SelectionActionId.Kolase, R.drawable.ic_dashboard,
                                            t("Collage", "Kolase")) {
                                            currentSelection().filterNot(MediaItem::isVideo).takeIf { it.isNotEmpty() }?.let {
                                                selected = emptySet()
                                                callback(it)
                                            }
                                        }
                                    },
                                    onCompare?.takeIf { canComparePhotos(selectedMedia) }?.let { callback ->
                                        SelectionAction(SelectionActionId.Bandingkan, R.drawable.ic_photo_album,
                                            t("Compare photos", "Bandingkan foto")) {
                                            currentSelection().takeIf(::canComparePhotos)?.let(callback)
                                        }
                                    },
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
        snapshotReview?.let { reviewed ->
            val name = normalizedCollectionName(snapshotName)
            val matches = reviewed.isNotEmpty() && currentSelection() == reviewed
            AlertDialog(
                onDismissRequest = { if (!snapshotBusy) snapshotReview = null },
                title = { Text(t("Save as manual collection", "Simpan sebagai koleksi manual")) },
                text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t("${reviewed.size} selected items. Future matches stay separate.", "${reviewed.size} item terpilih. Hasil baru tidak ikut otomatis."))
                    OutlinedTextField(snapshotName, { if (it.length <= 64) snapshotName = it; snapshotError = false },
                        label = { Text(t("Name", "Nama")) }, singleLine = true, enabled = !snapshotBusy,
                        modifier = Modifier.fillMaxWidth(), isError = snapshotError)
                    if (snapshotError) Text(t("Couldn't save. Check the name and media access.", "Tidak tersimpan. Periksa nama dan akses media."),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                } },
                confirmButton = { TextButton(enabled = !snapshotBusy && matches && name != null, onClick = {
                    val title = name ?: return@TextButton
                    val chosen = currentSelection()
                    if (chosen != reviewed) return@TextButton
                    snapshotBusy = true
                    scope.launch {
                        try {
                            val valid = pickerSourcesCurrent(context, chosen)
                            if (valid && currentSelection() == reviewed && collectionStore.createWithItems(title, chosen) != null) {
                                snapshotReview = null
                                selected = emptySet()
                            } else snapshotError = true
                        } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                        catch (_: Exception) { snapshotError = true }
                        finally { snapshotBusy = false }
                    }
                }) { Text(t("Save", "Simpan")) } },
                dismissButton = { TextButton(enabled = !snapshotBusy, onClick = { snapshotReview = null }) { Text(t("Cancel", "Batal")) } },
            )
        }
        deleteReview?.let { reviewed ->
            val current = currentSelection()
            val matches = reviewed.isNotEmpty() && reviewed == current
            AlertDialog(
                onDismissRequest = { deleteReview = null },
                title = { Text(t("Delete selected original files?", "Hapus file asli terpilih?")) },
                text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(t(
                        "${reviewed.size} selected originals may appear in other collections and albums. The automatic rule stays.",
                        "${reviewed.size} file asli terpilih mungkin juga ada di koleksi dan album lain. Aturan otomatis tetap ada.",
                    ) + "\n\n" + reviewed.take(4).joinToString("\n") { it.name } +
                        if (reviewed.size > 4) "\n…" else "")
                    TextButton(enabled = matches, onClick = {
                        val verified = currentSelection()
                        deleteReview = null
                        if (verified == reviewed) deleteForever(verified)
                    }) { Text(t("Delete permanently…", "Hapus permanen…"), color = MaterialTheme.colorScheme.error) }
                } },
                confirmButton = { TextButton(enabled = matches, onClick = {
                    val verified = currentSelection()
                    deleteReview = null
                    if (verified == reviewed) deleteItems(verified)
                }) { Text(t("Move to Trash", "Pindah ke Sampah")) } },
                dismissButton = { TextButton(onClick = { deleteReview = null }) { Text(t("Cancel", "Batal")) } },
            )
        }
        share?.takeIf { currentResults() != null }?.let { batch ->
            ShareSheet(items = batch, defaultMode = prefs.shareMode, settings = prefs.settings,
                onDismiss = { share = null }, onShared = { selected = emptySet() })
        }
    }
}
