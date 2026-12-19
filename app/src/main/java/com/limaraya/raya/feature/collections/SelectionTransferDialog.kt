package com.limaraya.raya.feature.collections

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import com.limaraya.raya.data.transferSelectionToFolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private enum class DestinationKind { Folder, Collection }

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
    val prefs = remember(context) { context.applicationContext.getSharedPreferences("raya_transfer", Context.MODE_PRIVATE) }
    var recents by remember { mutableStateOf(prefs.getString("recent", "").orEmpty().split('\n').filter(String::isNotBlank)) }
    val sources = remember(items) { items.filterNot(MediaItem::trashed).distinctBy { it.volumeName to it.key } }
    var kind by rememberSaveable(originCollectionId, preferCollections) { mutableStateOf(if (originCollectionId == null && !preferCollections) DestinationKind.Folder else DestinationKind.Collection) }
    var query by rememberSaveable(kind) { mutableStateOf("") }
    var folderId by rememberSaveable { mutableStateOf<String?>(null) }
    var collectionIds by remember { mutableStateOf(emptySet<String>()) }
    var markInboxReviewed by rememberSaveable(fromInbox) { mutableStateOf(fromInbox) }
    var moveRefs by rememberSaveable(originCollectionId) { mutableStateOf(false) }
    var fileMode by rememberSaveable { mutableStateOf(SelectionTransferMode.Copy) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var stop by remember { mutableStateOf(false) }
    val stopSignal = remember { AtomicBoolean(false) }
    var progress by remember { mutableStateOf<SelectionTransferProgress?>(null) }
    var report by remember { mutableStateOf<SelectionTransferReport?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var approval by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        approval?.complete(it.resultCode == Activity.RESULT_OK)
    }
    suspend fun approve(intent: PendingIntent): Boolean {
        val result = CompletableDeferred<Boolean>()
        approval = result
        return try {
            launcher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
            result.await()
        } catch (_: IllegalStateException) {
            false
        } finally {
            approval = null
        }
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
        busy = true
        scope.launch {
            try {
                val result = transferSelectionToFolder(context, sources, destination, mode, ::approve,
                    stopRequested = stopSignal::get, onProgress = { progress = it })
                report = result
                if (result.progress.succeeded > 0) {
                    record(listOf(destination.transferId))
                    onCompleted()
                }
            } catch (_: java.io.IOException) {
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
                    onDismiss()
                } else {
                    error = t("Nothing changed.", "Tidak ada perubahan.")
                }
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
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = confirmSheet),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.86f).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t("Transfer ${sources.size} items", "Transfer ${sources.size} item"),
                style = MaterialTheme.typography.titleLarge)
            val result = report
            if (result != null) {
                val stats = result.progress
                Text(if (result.stopped) t("Transfer stopped", "Transfer dihentikan")
                    else t("Transfer report", "Hasil transfer"), style = MaterialTheme.typography.titleMedium)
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
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(t("Done", "Selesai")) }
            } else if (busy && kind == DestinationKind.Folder) {
                val current = progress
                if (current == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { (current.processed.toFloat() / current.total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth())
                Text(t("Processing ${current?.processed ?: 0} of ${sources.size}", "Memproses ${current?.processed ?: 0} dari ${sources.size}"))
                TextButton(onClick = { stopSignal.set(true); stop = true }, enabled = !stop && approval == null) {
                    Text(if (stop) t("Stopping…", "Menghentikan…") else t("Stop after current file", "Hentikan setelah file ini"))
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == DestinationKind.Folder, onClick = { kind = DestinationKind.Folder; error = null },
                        label = { Text(t("Device folders", "Folder perangkat"), maxLines = 1, overflow = TextOverflow.Ellipsis) }, enabled = !busy)
                    FilterChip(selected = kind == DestinationKind.Collection, onClick = { kind = DestinationKind.Collection; error = null },
                        label = { Text(t("Collections", "Koleksi"), maxLines = 1, overflow = TextOverflow.Ellipsis) }, enabled = !busy)
                }
                OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(t("Find a destination", "Cari tujuan")) }, enabled = !busy)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 4.dp)) {
                    if (kind == DestinationKind.Folder) {
                        if (shownFolders.isEmpty()) item { Text(t("No folders found.", "Tidak ada folder yang cocok.")) }
                        items(shownFolders, key = { it.transferId }) { folder ->
                            val checked = activeFolder == folder
                            ListItem(
                                modifier = Modifier.selectable(selected = checked, role = Role.RadioButton) { folderId = folder.transferId },
                                headlineContent = { Text(folder.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = {
                                    Text(if (folder.path in sharedPaths) "${folder.volume} · ${folder.path}" else folder.path,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                },
                                trailingContent = { RadioButton(selected = checked, onClick = null) },
                            )
                        }
                    } else {
                        if (shownCollections.isEmpty()) item {
                            Text(if (query.isNotBlank()) t("No collections found.", "Tidak ada koleksi yang cocok.")
                            else t("Create a collection in the Collections tab first.", "Buat koleksi dulu di tab Koleksi."))
                        }
                        items(shownCollections, key = { it.id }) { collection ->
                            val checked = collection.id in collectionIds
                            ListItem(
                                modifier = Modifier.toggleable(value = checked, enabled = !busy, role = Role.Checkbox) { selecting ->
                                    collectionIds = if (selecting) collectionIds + collection.id else collectionIds - collection.id
                                },
                                headlineContent = { Text(collection.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                trailingContent = { Checkbox(checked, onCheckedChange = null) },
                            )
                        }
                    }
                }
                if (kind == DestinationKind.Folder) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = fileMode == SelectionTransferMode.Copy,
                            onClick = { fileMode = SelectionTransferMode.Copy }, label = { Text(t("Copy files", "Salin file")) })
                        FilterChip(selected = fileMode == SelectionTransferMode.Move,
                            onClick = { fileMode = SelectionTransferMode.Move }, label = { Text(t("Move files", "Pindah file")) })
                    }
                    Button(onClick = { confirming = true }, modifier = Modifier.fillMaxWidth(),
                        enabled = activeFolder != null && sources.isNotEmpty()) { Text(t("Review transfer", "Tinjau transfer")) }
                } else {
                    Text(t("Original files stay where they are.", "Lokasi file asli tidak berubah."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (originCollectionId != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !moveRefs, onClick = { moveRefs = false }, enabled = !busy,
                            label = { Text(t("Add", "Tambah")) })
                        FilterChip(selected = moveRefs, onClick = { moveRefs = true }, enabled = !busy,
                            label = { Text(t("Move links", "Pindah rujukan")) })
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
                    Button(onClick = ::performCollections, modifier = Modifier.fillMaxWidth(),
                        enabled = !busy && sources.isNotEmpty() && activeCollections.isNotEmpty()) {
                        Text(if (moveRefs && originCollectionId != null) t("Move to ${activeCollections.size} collections", "Pindah ke ${activeCollections.size} koleksi")
                        else t("Add to ${activeCollections.size} collections", "Tambah ke ${activeCollections.size} koleksi"))
                    }
                }
            }
        }
    }
    if (confirming && activeFolder != null) {
        val move = fileMode == SelectionTransferMode.Move
        AlertDialog(onDismissRequest = { confirming = false },
            title = { Text(if (move) t("Move ${sources.size} files?", "Pindahkan ${sources.size} file?")
                else t("Copy ${sources.size} files?", "Salin ${sources.size} file?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(activeFolder.label, style = MaterialTheme.typography.titleMedium)
                    Text(if (activeFolder.path in sharedPaths) "${activeFolder.volume} · ${activeFolder.path}" else activeFolder.path)
                    Text(if (move) t("Changes the original file location. Android may ask you to approve each batch.",
                        "Lokasi file asli berubah. Android mungkin meminta persetujuan untuk tiap batch.")
                        else t("Creates new copies. Originals stay where they are.", "Membuat salinan baru. Lokasi file asli tidak berubah."))
                }
            },
            confirmButton = { TextButton(onClick = { performFolder(activeFolder, fileMode) }) {
                Text(if (move) t("Move files", "Pindahkan file") else t("Copy files", "Salin file"))
            } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(t("Cancel", "Batal")) } },
        )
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
