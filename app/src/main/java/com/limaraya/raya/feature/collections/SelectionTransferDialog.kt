package com.limaraya.raya.feature.collections

import com.limaraya.raya.data.safeString

import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.semantics.heading

import android.app.PendingIntent
import android.content.Context
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import com.limaraya.raya.ui.components.ConsentApproveGate
import com.limaraya.raya.ui.components.approve
import com.limaraya.raya.ui.components.consentReceiptText
import com.limaraya.raya.ui.components.rememberBrokerConsentHandle
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.limaraya.raya.R
import com.limaraya.raya.data.CollectionLibraryIndex
import com.limaraya.raya.data.selectionFolderPath
import com.limaraya.raya.feature.albums.CreateDeviceAlbumSheet
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSearchPill
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.rayaDisplayPath
import com.limaraya.raya.ui.components.rayaStorageLabel
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.DeviceAlbumsStore
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.SelectionFolder
import com.limaraya.raya.data.SelectionTransferMode
import com.limaraya.raya.data.SelectionTransferProgress
import com.limaraya.raya.data.SelectionTransferReport
import com.limaraya.raya.data.SelectionTransferStatus
import com.limaraya.raya.data.selectionFolders
import com.limaraya.raya.data.t
import com.limaraya.raya.data.RayaNotifications
import com.limaraya.raya.data.transferSelectionToFolder
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private enum class DestinationKind { Folder, Collection }

internal class SelectionTransferSession(
    val items: List<MediaItem>,
    val originCollectionId: String?,
    val fromInbox: Boolean,
) {
    var report: SelectionTransferReport? = null
    var receiptText: String? = null
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTransferDialog(
    items: List<MediaItem>,
    libraryItems: List<MediaItem>,
    originCollectionId: String? = null,
    preferCollections: Boolean = false,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit = {},
    fromInbox: Boolean = false,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { RayaCollectionsStore(context.applicationContext) }
    val collections by store.collections.collectAsStateWithLifecycle(initialValue = emptyList())
    val deviceStore = remember(context) { DeviceAlbumsStore(context.applicationContext) }
    val savedFolders by deviceStore.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    val folders by produceState(emptyList<SelectionFolder>(), libraryItems, savedFolders) {
        value = withContext(Dispatchers.Default) {
            (selectionFolders(libraryItems) + savedFolders).distinctBy { it.volume to it.path }
        }
    }
    val albumScope = remember(libraryItems) { Any() }
    val indexedAlbums by produceState<Pair<Any, Map<Pair<String, String>, MediaItem>>?>(null, albumScope) {
        value = withContext(Dispatchers.Default) {
            albumScope to buildMap {
                for (item in libraryItems) {
                    if (item.trashed) continue
                    val path = selectionFolderPath(item.relativePath) ?: continue
                    val key = item.volumeName to path
                    if (key !in this) put(key, item)
                }
            }
        }
    }
    val albumCovers = indexedAlbums?.takeIf { it.first === albumScope }?.second.orEmpty()
    val currentCoverScope = remember(libraryItems, collections) { Any() }
    val indexedCovers by produceState<Pair<Any, Map<String, MediaItem?>>?>(null, currentCoverScope) {
        value = withContext(Dispatchers.Default) {
            val index = CollectionLibraryIndex(libraryItems)
            currentCoverScope to collections.associate { it.id to index.cover(it) }
        }
    }
    val collectionCovers = indexedCovers?.takeIf { it.first === currentCoverScope }?.second.orEmpty()
    var creatingAlbum by rememberSaveable { mutableStateOf(false) }
    val thumbnailPx = with(LocalDensity.current) { 160.dp.roundToPx() }
    val prefs = remember(context) { context.applicationContext.getSharedPreferences("raya_transfer", Context.MODE_PRIVATE) }
    var recents by remember { mutableStateOf(prefs.safeString("recent", "").orEmpty().split('\n').filter(String::isNotBlank)) }
    val sources = remember(items) { items.filterNot(MediaItem::trashed).distinctBy { it.volumeName to it.key } }
    var kind by rememberSaveable(originCollectionId, preferCollections) { mutableStateOf(if (originCollectionId == null && !preferCollections) DestinationKind.Folder else DestinationKind.Collection) }
    var query by rememberSaveable(kind) { mutableStateOf("") }
    var folderId by rememberSaveable { mutableStateOf<String?>(null) }
    var collectionIds by remember { mutableStateOf(emptySet<String>()) }
    var markInboxReviewed by rememberSaveable(fromInbox) { mutableStateOf(fromInbox) }
    var moveRefs by rememberSaveable(originCollectionId) { mutableStateOf(false) }
    var fileMode by rememberSaveable { mutableStateOf(SelectionTransferMode.Copy) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val sessionHost = LocalRayaDocumentPicker.current
    val session = remember {
        sessionHost?.peekSessionDraft<SelectionTransferSession>("selection-transfer")
            ?.takeIf { it.items.map(MediaItem::key) == items.map(MediaItem::key) }
            ?: SelectionTransferSession(items, originCollectionId, fromInbox)
    }
    fun saveSession() {
        sessionHost?.putSessionDraft("selection-transfer", session)
        sessionHost?.markReopen("selection-transfer")
    }
    fun closeDialog() { sessionHost?.clearSession("selection-transfer"); onDismiss() }
    var busy by remember { mutableStateOf(false) }
    var stop by remember { mutableStateOf(false) }
    val stopSignal = remember { AtomicBoolean(false) }
    var progress by remember { mutableStateOf<SelectionTransferProgress?>(null) }
    var report by remember { mutableStateOf(session.report) }
    var error by remember { mutableStateOf(session.receiptText) }
    val consent = rememberBrokerConsentHandle("selection-transfer")
    val gate = remember { ConsentApproveGate() }
    var journalEntry by remember {
        mutableStateOf<com.limaraya.raya.data.ConsentJournalEntry?>(null)
    }
    // Broker consent above the lock gate: first consent from the start
    // tap, later batch consents only after an explicit continue tap.
    suspend fun approve(intent: PendingIntent): Boolean {
        val current = progress
        journalEntry?.let { entry ->
            val updated = entry.copy(
                doneBefore = (current?.processed ?: 0).coerceIn(0, entry.total),
            )
            journalEntry = updated
            withContext(Dispatchers.IO) {
                com.limaraya.raya.data.ConsentJournal.write(context, updated)
            }
        }
        val receipt = current?.let {
            consentReceiptText(it.succeeded, it.failed + it.skipped, it.remaining, it.total)
        }
        return consent.approve(gate, intent, receipt, stopSignal::get)
    }
    fun record(ids: List<String>) {
        recents = (ids + recents).distinct().take(12)
        prefs.edit().putString("recent", recents.joinToString("\n")).apply()
    }

    val activeFolder = folders.firstOrNull { it.transferId == folderId }
    val activeCollections = collections.filter { it.id != originCollectionId && it.id in collectionIds }
    val shownFolders = remember(folders, query, recents) {
        folders.filter { it.label.contains(query.trim(), ignoreCase = true) || it.path.contains(query.trim(), ignoreCase = true) }
            .orderedByTransferRecent(recents) { it.transferId }
    }
    val sharedPaths = remember(folders) { folders.groupingBy { it.path }.eachCount().filterValues { it > 1 }.keys }
    val repeatedLabels = remember(shownFolders) {
        shownFolders.groupingBy { it.label }.eachCount().filterValues { it > 1 }.keys
    }
    val shownCollections = remember(collections, query, recents, originCollectionId) {
        collections.filter { it.id != originCollectionId && it.name.contains(query.trim(), ignoreCase = true) }
            .orderedByTransferRecent(recents) { "collection:${it.id}" }
    }
    fun performFolder(destination: SelectionFolder, mode: SelectionTransferMode) {
        if (busy) return
        confirming = false
        error = null
        stop = false
        stopSignal.set(false)
        gate.reset()
        busy = true
        session.report = null; session.receiptText = null; saveSession()
        scope.launch {
            try {
                if (mode == SelectionTransferMode.Move) {
                    val entry = com.limaraya.raya.data.ConsentJournalEntry(
                        "selection-transfer", 0, sources.size,
                        sources.map {
                            com.limaraya.raya.data.ConsentCheck(
                                it.uri.toString(),
                                com.limaraya.raya.data.ConsentCheckKind.Path,
                                destination.path,
                            )
                        },
                    )
                    val journaled = withContext(Dispatchers.IO) {
                        com.limaraya.raya.data.ConsentJournal.write(context, entry)
                    }
                    if (!journaled) {
                        error = t("Nothing transferred. Couldn't prepare the request.",
                            "Belum ada file ditransfer. Permintaan tidak bisa disiapkan.")
                        return@launch
                    }
                    journalEntry = entry
                }
                val fileNotice = RayaNotifications.FileOperationSession(
                    context, move = mode == SelectionTransferMode.Move,
                    onStopRequest = { stopSignal.set(true); stop = true },
                )
                val result = try {
                    transferSelectionToFolder(context, sources, destination, mode, ::approve,
                        stopRequested = stopSignal::get,
                        onProgress = {
                            progress = it
                            fileNotice.onProgress(it.processed, it.total)
                        })
                } catch (cancelled: CancellationException) {
                    fileNotice.interrupted(progress?.processed ?: 0, sources.size)
                    throw cancelled
                } catch (failure: Exception) {
                    fileNotice.interrupted(progress?.processed ?: 0, sources.size)
                    throw failure
                }
                fileNotice.finish(
                    result.progress.succeeded, result.progress.failed,
                    result.progress.skipped, result.progress.total, result.stopped)
                journalEntry = null
                withContext(Dispatchers.IO) {
                    com.limaraya.raya.data.ConsentJournal.clear(context, "selection-transfer")
                }
                report = result
                session.report = result; saveSession()
                if (result.progress.succeeded > 0) {
                    record(listOf(destination.transferId))
                    onCompleted()
                }
            } catch (cancelled: CancellationException) {
                val current = progress
                val receiptText = t(
                    "Transfer interrupted. ",
                    "Transfer terputus. ",
                ) + if (current != null) consentReceiptText(
                    current.succeeded, current.failed + current.skipped,
                    current.remaining, current.total,
                ) else t(
                    "0 of ${sources.size} done.",
                    "0 dari ${sources.size} selesai.",
                )
                session.receiptText = receiptText; saveSession()
                consent.depositReceipt(receiptText)
                withContext(NonCancellable) {
                    if ((progress?.succeeded ?: 0) > 0) onCompleted()
                }
                throw cancelled
            } catch (_: java.io.IOException) {
                journalEntry = null
                withContext(Dispatchers.IO) {
                    com.limaraya.raya.data.ConsentJournal.clear(context, "selection-transfer")
                }
                error = t("Transfer stopped. Check the destination before retrying.", "Transfer berhenti. Cek folder tujuan sebelum mencoba lagi.")
            } finally {
                busy = false
            }
        }
    }
    fun performCollections() {
        if (busy || activeCollections.isEmpty()) return
        val ids = activeCollections.mapTo(linkedSetOf()) { it.id }
        error = null
        busy = true
        session.report = null; session.receiptText = null; saveSession()
        scope.launch {
            try {
                val changed = if (moveRefs && originCollectionId != null)
                    store.moveItems(originCollectionId, ids, sources) else store.addItems(ids, sources)
                if (changed) {
                    record(ids.map { "collection:$it" })
                    if (fromInbox && markInboxReviewed) {
                        withContext(Dispatchers.IO) { markInboxItemsReviewed(context, sources) }
                    }
                    onCompleted()
                    closeDialog()
                } else {
                    error = t("Nothing changed.", "Tidak ada perubahan.")
                }
            } catch (cancelled: CancellationException) {
                val receiptText = t(
                    "Updating collections was interrupted. Check the collections before retrying.",
                    "Pembaruan koleksi terputus. Periksa koleksi sebelum mencoba lagi.",
                )
                session.receiptText = receiptText; saveSession()
                consent.depositReceipt(receiptText)
                throw cancelled
            } catch (_: java.io.IOException) {
                error = t("Couldn’t update collections. Files were not changed.", "Koleksi gagal diperbarui. File tidak berubah.")
            } finally {
                busy = false
            }
        }
    }

    val currentBusy by rememberUpdatedState(busy)
    val confirmSheet = remember { { target: SheetValue -> target != SheetValue.Hidden || !currentBusy } }
    BackHandler(busy) { }
    ModalBottomSheet(
        onDismissRequest = { if (!busy) closeDialog() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = confirmSheet),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.86f).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val result = report
            Text(
                when {
                    result != null && result.stopped -> t("Transfer stopped", "Transfer dihentikan")
                    result != null -> t("Transfer report", "Hasil transfer")
                    busy -> t("Transferring files", "Memindahkan atau menyalin file")
                    else -> t("Choose a destination", "Pilih tujuan")
                },
                Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
            )
            if (result == null) Text(t("${sources.size} selected", "${sources.size} terpilih"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (result != null) {
                val stats = result.progress
                Text(t("${stats.succeeded} completed · ${stats.failed} failed · ${stats.skipped} skipped",
                    "${stats.succeeded} selesai · ${stats.failed} gagal · ${stats.skipped} dilewati"))
                if (stats.remaining > 0) Text(t("${stats.remaining} not attempted", "${stats.remaining} belum diproses"))
                val reasons = remember(result) {
                    result.outcomes.groupingBy { it.status }.eachCount()
                        .filterKeys { it != SelectionTransferStatus.Copied && it != SelectionTransferStatus.Moved }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reasons.entries.toList()) { (status, count) ->
                        Text("${status.label()} · $count", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (fileMode == SelectionTransferMode.Move && reasons.isNotEmpty()) item {
                        Text(t("Completed moves changed the original location. Other items were not moved.",
                            "Pemindahan yang selesai mengubah lokasi asal. Item lain tidak dipindah."),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                RayaPrimaryButton(t("Done", "Selesai"), onClick = ::closeDialog, modifier = Modifier.fillMaxWidth())
            } else if (busy && kind == DestinationKind.Folder) {
                val current = progress
                if (current == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { (current.processed.toFloat() / current.total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth())
                Text(t("Processing ${current?.processed ?: 0} of ${sources.size}", "Memproses ${current?.processed ?: 0} dari ${sources.size}"))
                if (gate.awaitingTap) {
                    Text(t(
                        "Partly done. Continue with the next batch? Android will ask again.",
                        "Sebagian selesai. Lanjutkan batch berikutnya? Android akan meminta izin lagi.",
                    ))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            stopSignal.set(true); stop = true; gate.stopTapped()
                        }) { Text(t("Stop", "Berhenti")) }
                        Button(onClick = { gate.continueTapped() }) {
                            Text(t("Continue", "Lanjutkan"))
                        }
                    }
                } else {
                    TextButton(onClick = { stopSignal.set(true); stop = true }, enabled = !stop) {
                        Text(if (stop) t("Stopping…", "Menghentikan…") else t("Stop after current file", "Hentikan setelah file ini"))
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RayaChoiceChip(t("Albums", "Album"), selected = kind == DestinationKind.Folder,
                        onClick = { kind = DestinationKind.Folder; error = null }, enabled = !busy)
                    RayaChoiceChip(t("Collections", "Koleksi"), selected = kind == DestinationKind.Collection,
                        onClick = { kind = DestinationKind.Collection; error = null }, enabled = !busy)
                }
                RayaSearchPill(
                    value = query, onValueChange = { query = it },
                    placeholder = if (kind == DestinationKind.Folder) t("Find an album", "Cari album")
                        else t("Find a collection", "Cari koleksi"),
                    enabled = !busy,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(132.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (kind == DestinationKind.Folder) {
                        if (shownFolders.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(t("No matching albums.", "Tidak ada album yang cocok."))
                        }
                        items(shownFolders, key = { it.transferId }) { folder ->
                            val checked = activeFolder == folder
                            TransferDestinationTile(
                                name = folder.label,
                                subtitle = if (folder.path in sharedPaths || folder.label in repeatedLabels)
                                    "${folder.volume} · ${folder.path}" else null,
                                cover = albumCovers[folder.volume to folder.path],
                                thumbnailPx = thumbnailPx,
                                selected = checked,
                                indicator = { RadioButton(selected = checked, onClick = null) },
                                modifier = Modifier.selectable(selected = checked, role = Role.RadioButton) { folderId = folder.transferId },
                            )
                        }
                    } else {
                        if (shownCollections.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(if (query.isNotBlank()) t("No collections found.", "Tidak ada koleksi yang cocok.")
                            else t("Create a collection in the Collections tab first.", "Buat koleksi dulu di tab Koleksi."))
                        }
                        items(shownCollections, key = { it.id }) { collection ->
                            val checked = collection.id in collectionIds
                            TransferDestinationTile(
                                name = collection.name,
                                cover = collectionCovers[collection.id],
                                thumbnailPx = thumbnailPx,
                                selected = checked,
                                indicator = { Checkbox(checked, onCheckedChange = null) },
                                modifier = Modifier.toggleable(value = checked, enabled = !busy, role = Role.Checkbox) { selecting ->
                                    collectionIds = if (selecting) collectionIds + collection.id else collectionIds - collection.id
                                },
                            )
                        }
                    }
                }
                if (kind == DestinationKind.Folder) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RayaChoiceChip(t("Copy", "Salin"), selected = fileMode == SelectionTransferMode.Copy,
                            onClick = { fileMode = SelectionTransferMode.Copy })
                        RayaChoiceChip(t("Move", "Pindah"), selected = fileMode == SelectionTransferMode.Move,
                            onClick = { fileMode = SelectionTransferMode.Move })
                    }
                    RayaSecondaryButton(t("New album", "Album baru"), onClick = { creatingAlbum = true })
                    RayaPrimaryButton(t("Review transfer", "Tinjau transfer"), onClick = { confirming = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = activeFolder != null && sources.isNotEmpty())
                } else {
                    Text(t("Original files stay where they are.", "Lokasi file asli tidak berubah."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (originCollectionId != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RayaChoiceChip(t("Add", "Tambah"), selected = !moveRefs,
                            onClick = { moveRefs = false }, enabled = !busy)
                        RayaChoiceChip(t("Move links", "Pindah rujukan"), selected = moveRefs,
                            onClick = { moveRefs = true }, enabled = !busy)
                    }
                    if (fromInbox) {
                        ListItem(
                            modifier = Modifier.toggleable(
                                value = markInboxReviewed, enabled = !busy, role = Role.Checkbox,
                                onValueChange = { markInboxReviewed = it },
                            ),
                            headlineContent = { Text(t("Mark as reviewed after adding", "Tandai selesai setelah ditambah")) },
                            trailingContent = { Checkbox(checked = markInboxReviewed, onCheckedChange = null) },
                        )
                    }
                    RayaPrimaryButton(
                        label = if (moveRefs && originCollectionId != null)
                            t("Move to ${activeCollections.size} collections", "Pindah ke ${activeCollections.size} koleksi")
                        else t("Add to ${activeCollections.size} collections", "Tambah ke ${activeCollections.size} koleksi"),
                        onClick = ::performCollections, modifier = Modifier.fillMaxWidth(),
                        enabled = !busy && sources.isNotEmpty() && activeCollections.isNotEmpty(),
                    )
                }
            }
        }
    }
    if (creatingAlbum) CreateDeviceAlbumSheet(
        onDismiss = { creatingAlbum = false },
        onCreated = { folder ->
            creatingAlbum = false
            query = ""
            folderId = folder.transferId
        },
    )
    if (confirming && activeFolder != null) {
        val move = fileMode == SelectionTransferMode.Move
        RayaAlertDialog(onDismissRequest = { confirming = false },
            title = { Text(if (move) t("Move ${sources.size} files?", "Pindahkan ${sources.size} file?")
                else t("Copy ${sources.size} files?", "Salin ${sources.size} file?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(activeFolder.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (activeFolder.path in sharedPaths)
                            "${rayaStorageLabel(activeFolder.volume)} · ${rayaDisplayPath(activeFolder.path)}"
                        else rayaDisplayPath(activeFolder.path),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(if (move) t("Changes the original file location. Android may ask you to approve each batch.",
                        "Lokasi file asli berubah. Android mungkin meminta persetujuan untuk tiap batch.")
                        else t("Creates new copies. Originals stay where they are.", "Membuat salinan baru. Lokasi file asli tidak berubah."))
                }
            },
            confirmButton = { TextButton(onClick = { performFolder(activeFolder, fileMode) }) {
                Text(if (move) t("Move files", "Pindahkan file") else t("Copy", "Salin"))
            } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(t("Cancel", "Batal")) } },
        )
    }
}

@Composable
internal fun TransferDestinationTile(
    name: String,
    cover: MediaItem?,
    thumbnailPx: Int,
    selected: Boolean,
    indicator: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val shape = RoundedCornerShape(Bloom.panelRadius)
    Surface(
        modifier = Modifier.fillMaxWidth().fillMaxHeight().clip(shape).then(modifier),
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1.5f), contentAlignment = Alignment.Center) {
                if (cover != null) MediaThumb(
                    item = cover,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                    cornerRadius = 0,
                    sizePx = thumbnailPx,
                    showDurationBadge = false,
                    animateGif = false,
                ) else Icon(
                    painterResource(R.drawable.raya_smart_album),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    Modifier.align(Alignment.TopEnd).padding(6.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Box(Modifier.padding(3.dp)) { indicator() }
                }
            }
            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Subtitle slot is always two lines, present or not, so
                // neighbouring tiles never change height.
                Text(subtitle.orEmpty(), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private val SelectionFolder.transferId: String get() = "folder:$volume:$path"

internal fun <T> List<T>.orderedByTransferRecent(recent: List<String>, id: (T) -> String): List<T> {
    if (recent.isEmpty()) return this
    val ranks = recent.withIndex().associate { (order, key) -> key to order }
    return sortedBy { ranks[id(it)] ?: Int.MAX_VALUE }
}

private fun SelectionTransferStatus.label(): String = when (this) {
    SelectionTransferStatus.Copied -> t("Copied", "Disalin")
    SelectionTransferStatus.Moved -> t("Moved", "Dipindah")
    SelectionTransferStatus.SameFolder -> t("Already in target folder", "Sudah ada di folder tujuan")
    SelectionTransferStatus.Unsupported -> t("Media or folder not supported", "Media atau folder tidak didukung")
    SelectionTransferStatus.CrossVolumeMove -> t("Move between drives unavailable; use Copy", "Pindah antar penyimpanan tidak tersedia; pakai Salin")
    SelectionTransferStatus.SourceChanged -> t("Original changed or no longer exists", "File asal berubah atau sudah tidak ada")
    SelectionTransferStatus.ReadFailed -> t("Couldn’t read original", "File asal tidak bisa dibaca")
    SelectionTransferStatus.WriteFailed -> t("Couldn’t write to destination", "Tidak bisa menulis ke folder tujuan")
    SelectionTransferStatus.VerificationFailed -> t("Couldn’t verify destination", "File tujuan tidak bisa diverifikasi")
    SelectionTransferStatus.PermissionDenied -> t("Android permission not granted", "Izin Android tidak diberikan")
}
