package com.limaraya.raya.feature.albums

import android.app.Activity
import android.app.PendingIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.FolderOrganizationIssue
import com.limaraya.raya.data.FolderOrganizationLayout
import com.limaraya.raya.data.FolderOrganizationPlan
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.OrganizerMediaKey
import com.limaraya.raya.data.SelectionFolder
import com.limaraya.raya.data.SelectionFolderRoute
import com.limaraya.raya.data.SelectionTransferMode
import com.limaraya.raya.data.SelectionTransferProgress
import com.limaraya.raya.data.SelectionTransferReport
import com.limaraya.raya.data.organizerKey
import com.limaraya.raya.data.organizerMedia
import com.limaraya.raya.data.planFolderOrganization
import com.limaraya.raya.data.selectionFolders
import com.limaraya.raya.data.t
import com.limaraya.raya.data.transferSelectionRoutes
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class OrganizeStep { Sources, Destination, Review }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrganizeFoldersSheet(
    libraryItems: List<MediaItem>,
    savedFolders: List<SelectionFolder>,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    initialTarget: SelectionFolder? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(OrganizeStep.Sources) }
    var showingFolders by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var sourceFolders by remember { mutableStateOf(emptySet<SelectionFolder>()) }
    var sourceItems by remember { mutableStateOf(emptySet<OrganizerMediaKey>()) }
    var target by remember(initialTarget) { mutableStateOf(initialTarget) }
    var layout by remember { mutableStateOf(FolderOrganizationLayout.Flatten) }
    var method by remember { mutableStateOf(SelectionTransferMode.Copy) }
    var plan by remember { mutableStateOf<FolderOrganizationPlan?>(null) }
    var routes by remember { mutableStateOf(emptyList<SelectionFolderRoute>()) }
    var readyCount by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var progressing by remember { mutableStateOf<SelectionTransferProgress?>(null) }
    var summary by remember { mutableStateOf<SelectionTransferReport?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var approval by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    val stop = remember { AtomicBoolean(false) }
    var stopTapped by remember { mutableStateOf(false) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = {
        it != SheetValue.Hidden || !busy
    })
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        approval?.complete(it.resultCode == Activity.RESULT_OK)
    }
    suspend fun approve(intent: PendingIntent): Boolean {
        val answer = CompletableDeferred<Boolean>()
        approval = answer
        return try {
            launcher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
            answer.await()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IllegalStateException) {
            false
        } finally {
            approval = null
        }
    }
    val physicalFolders by produceState(emptyList<SelectionFolder>(), libraryItems, savedFolders, initialTarget) {
        value = withContext(Dispatchers.Default) {
            (selectionFolders(libraryItems) + savedFolders + listOfNotNull(initialTarget))
                .distinctBy { it.volume to it.path }
        }
    }
    val shownFolders by produceState(emptyList<SelectionFolder>(), physicalFolders, query) {
        value = withContext(Dispatchers.Default) {
            val term = query.trim()
            physicalFolders.filter { it.label.contains(term, true) || it.path.contains(term, true) }
        }
    }
    val shownItems by produceState(emptyList<MediaItem>(), libraryItems, showingFolders, step, query) {
        value = if (!showingFolders && step == OrganizeStep.Sources) withContext(Dispatchers.Default) {
            val term = query.trim()
            libraryItems.filterNot { it.trashed || it.volumeName.isBlank() }
                .filter { it.name.contains(term, true) || it.relativePath.contains(term, true) }
        } else emptyList()
    }

    fun review() {
        val chosen = target ?: return
        val folders = sourceFolders
        val items = sourceItems
        val format = layout
        val action = method
        val library = libraryItems
        plan = null
        routes = emptyList()
        readyCount = 0
        summary = null
        progressing = null
        error = null
        busy = true
        step = OrganizeStep.Review
        scope.launch {
            try {
                val (result, request) = withContext(Dispatchers.Default) {
                    val result = planFolderOrganization(library.map(MediaItem::organizerMedia), folders, items, chosen, format, action)
                    val index = library.associateBy(MediaItem::organizerKey)
                    result to result.ready.mapNotNull { row -> index[row.source]?.let { SelectionFolderRoute(it, row.destination) } }
                }
                plan = result
                routes = request
                readyCount = request.size
            } finally {
                busy = false
            }
        }
    }
    fun execute() {
        if (routes.isEmpty() || busy) return
        val request = routes
        val action = method
        busy = true
        error = null
        stop.set(false)
        stopTapped = false
        scope.launch {
            try {
                val result = transferSelectionRoutes(
                    context, request, action, ::approve, stop::get,
                    onProgress = { progressing = it },
                    skipVisibleNameConflicts = true,
                )
                summary = result
                if (result.progress.succeeded > 0) onChanged()
            } catch (_: IOException) {
                error = t("Transfer stopped. Check the destination before retrying.", "Pemindahan berhenti. Cek folder tujuan sebelum mengulang.")
            } finally {
                busy = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheet) {
        Column(
            Modifier.fillMaxHeight(0.88f).fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(t("Organize folders", "Rapikan folder"), style = MaterialTheme.typography.headlineSmall)
            if (step != OrganizeStep.Review) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(t("Search", "Cari")) },
                )
            }
            when (step) {
                OrganizeStep.Sources -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = showingFolders, onClick = { showingFolders = true },
                            label = { Text(t("Folders", "Folder")) })
                        FilterChip(selected = !showingFolders, onClick = { showingFolders = false },
                            label = { Text(t("Files", "File")) })
                    }
                    Text(t(
                        "${sourceFolders.size} folders · ${sourceItems.size} individual files",
                        "${sourceFolders.size} folder · ${sourceItems.size} file satuan",
                    ))
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (showingFolders) {
                            items(shownFolders, key = { folderId(it) }) { entry ->
                                val selected = entry in sourceFolders
                                val toggle = {
                                    sourceFolders = if (selected) sourceFolders - entry else sourceFolders + entry
                                }
                                OrganizerChoice(entry.label, "${entry.path} · ${entry.volume}", selected, false, toggle)
                            }
                        } else {
                            items(shownItems, key = { "${it.volumeName}:${it.key}" }) { entry ->
                                val key = entry.organizerKey()
                                val selected = key in sourceItems
                                val toggle = { sourceItems = if (selected) sourceItems - key else sourceItems + key }
                                OrganizerChoice(entry.name, entry.relativePath, selected, false, toggle)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) }
                        Button(enabled = sourceFolders.isNotEmpty() || sourceItems.isNotEmpty(), onClick = {
                            step = OrganizeStep.Destination
                            query = ""
                        }) { Text(t("Choose destination", "Pilih tujuan")) }
                    }
                }
                OrganizeStep.Destination -> {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        item {
                            Text(t("File action", "Aksi file"), style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = method == SelectionTransferMode.Copy, onClick = { method = SelectionTransferMode.Copy },
                                    label = { Text(t("Copy", "Salin")) })
                                FilterChip(selected = method == SelectionTransferMode.Move, onClick = { method = SelectionTransferMode.Move },
                                    label = { Text(t("Move", "Pindah")) })
                            }
                            if (method == SelectionTransferMode.Move) Text(t(
                                "Same storage only. Android asks permission before files move.",
                                "Hanya dalam penyimpanan yang sama. Android minta izin sebelum file dipindah.",
                            ))
                            Text(t("Folder structure", "Susunan folder"), style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = layout == FolderOrganizationLayout.Flatten, onClick = { layout = FolderOrganizationLayout.Flatten },
                                    label = { Text(t("One folder", "Satu folder")) })
                                FilterChip(selected = layout == FolderOrganizationLayout.KeepSubfolders, onClick = { layout = FolderOrganizationLayout.KeepSubfolders },
                                    label = { Text(t("Keep subfolders", "Pertahankan subfolder")) })
                            }
                        }
                        items(shownFolders, key = { folderId(it) }) { entry ->
                            OrganizerChoice(entry.label, "${entry.path} · ${entry.volume}", target?.let(::folderId) == folderId(entry), true) {
                                target = entry
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { step = OrganizeStep.Sources; query = "" }) { Text(t("Back", "Kembali")) }
                        Button(enabled = target != null, onClick = ::review) { Text(t("Preview", "Pratinjau")) }
                    }
                }
                OrganizeStep.Review -> {
                    val result = summary
                    val preview = plan
                    val progress = progressing
                    val plannedIssues = remember(preview) { preview?.issueCounts.orEmpty() }
                    if (preview != null) Text(t(
                        "$readyCount ready · ${preview.entries.size - readyCount} skipped",
                        "$readyCount siap · ${preview.entries.size - readyCount} dilewati",
                    ))
                    if (busy) {
                        if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else LinearProgressIndicator(
                            progress = { progress.processed.toFloat() / progress.total.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (result != null) Text(t(
                        "${result.progress.succeeded} done · ${result.progress.failed} failed · ${result.progress.skipped} skipped",
                        "${result.progress.succeeded} selesai · ${result.progress.failed} gagal · ${result.progress.skipped} dilewati",
                    ))
                    if (result != null && result.progress.remaining > 0) Text(t(
                        "${result.progress.remaining} not processed.", "${result.progress.remaining} belum diproses.",
                    ))
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (preview?.entries?.isEmpty() == true) item {
                            Text(t("No accessible media to organize in this selection.", "Tidak ada media yang bisa diakses dalam pilihan ini."))
                        }
                        plannedIssues.forEach { (issue, count) ->
                            item { Text("$count · ${issue.label()}", style = MaterialTheme.typography.bodySmall) }
                        }
                        if (preview != null) items(preview.entries.take(36), key = { "${it.source.volume}:${it.source.key}" }) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(it.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val detail = it.issue?.label() ?: "${it.destination.path} · ${it.destination.volume}"
                                Text(detail, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if ((preview?.entries?.size ?: 0) > 36) item {
                            val more = (preview?.entries?.size ?: 0) - 36
                            Text(t("+$more more", "+$more lainnya"))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        when {
                            busy && progress != null -> TextButton(enabled = !stopTapped, onClick = {
                                stopTapped = true
                                stop.set(true)
                            }) { Text(t("Stop after this file", "Berhenti setelah file ini")) }
                            busy -> Unit
                            result != null -> Button(onClick = onDismiss) { Text(t("Done", "Selesai")) }
                            else -> {
                                TextButton(onClick = { step = OrganizeStep.Destination }) { Text(t("Back", "Kembali")) }
                                Button(enabled = readyCount > 0, onClick = ::execute) {
                                    Text(if (method == SelectionTransferMode.Move) t("Move files", "Pindah file") else t("Copy files", "Salin file"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun folderId(folder: SelectionFolder) = "${folder.volume}:${folder.path}"

@Composable
private fun OrganizerChoice(title: String, detail: String, selected: Boolean, single: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (single) RadioButton(selected, onClick = null) else Checkbox(selected, onCheckedChange = null)
    }
}

private fun FolderOrganizationIssue.label(): String = when (this) {
    FolderOrganizationIssue.NameConflict -> t("Filename already taken", "Nama file bentrok")
    FolderOrganizationIssue.AlreadyThere -> t("Already in destination", "Sudah di folder tujuan")
    FolderOrganizationIssue.TargetWithinSource -> t("Destination is inside the source folder", "Tujuan berada di dalam folder asal")
    FolderOrganizationIssue.OutsideVolume -> t("Cannot move between storage devices", "Tidak bisa pindah antar penyimpanan")
    FolderOrganizationIssue.Unsupported -> t("Unsupported file or folder", "File atau folder tidak didukung")
}
