package com.limaraya.raya.feature.albums

import android.app.PendingIntent
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.limaraya.raya.data.FolderOrganizationIssue
import com.limaraya.raya.data.FolderOrganizationLayout
import com.limaraya.raya.data.FolderOrganizationPlan
import com.limaraya.raya.data.FolderRetryRow
import com.limaraya.raya.data.FolderTransferReceipt
import com.limaraya.raya.data.FolderTransferReceipts
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.OrganizerMediaKey
import com.limaraya.raya.data.SelectionFolder
import com.limaraya.raya.data.SelectionFolderRoute
import com.limaraya.raya.data.SelectionTransferMode
import com.limaraya.raya.data.SelectionTransferProgress
import com.limaraya.raya.data.ConsentCheck
import com.limaraya.raya.data.ConsentCheckKind
import com.limaraya.raya.data.ConsentJournal
import com.limaraya.raya.data.ConsentJournalEntry
import com.limaraya.raya.data.canRetryFolderTransfer
import com.limaraya.raya.ui.components.ConsentApproveGate
import com.limaraya.raya.ui.components.approve
import com.limaraya.raya.ui.components.consentReceiptText
import com.limaraya.raya.ui.components.rememberBrokerConsentHandle
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.data.galleryToolRevision
import com.limaraya.raya.data.mediaVolumeVersions
import com.limaraya.raya.data.organizerKey
import com.limaraya.raya.data.organizerMedia
import com.limaraya.raya.data.planFolderOrganization
import com.limaraya.raya.data.selectionFolders
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.rayaDisplayPath
import com.limaraya.raya.ui.components.rayaStorageLabel
import com.limaraya.raya.data.RayaNotifications
import com.limaraya.raya.data.transferSelectionRoutes
import com.limaraya.raya.ui.theme.Bloom
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class OrganizeStep { Sources, Destination, Review, Receipt }
internal class OrganizeSession { var receiptText: String? = null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrganizeFoldersSheet(
    libraryItems: List<MediaItem>,
    savedFolders: List<SelectionFolder>,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    initialTarget: SelectionFolder? = null,
    initialMedia: Set<OrganizerMediaKey> = emptySet(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionHost = LocalRayaDocumentPicker.current
    val session = remember {
        sessionHost?.peekSessionDraft<OrganizeSession>("organize-folders") ?: OrganizeSession()
    }
    fun saveSession() {
        sessionHost?.putSessionDraft("organize-folders", session)
        sessionHost?.markReopen("organize-folders")
    }
    fun closeDialog() { sessionHost?.clearSession("organize-folders"); onDismiss() }
    var step by remember { mutableStateOf(
        if (session.receiptText != null) OrganizeStep.Receipt
        else if (initialMedia.isEmpty()) OrganizeStep.Sources else OrganizeStep.Destination) }
    var showingFolders by remember { mutableStateOf(initialMedia.isEmpty()) }
    var query by remember { mutableStateOf("") }
    var sourceFolders by remember { mutableStateOf(emptySet<SelectionFolder>()) }
    var sourceItems by remember { mutableStateOf(initialMedia) }
    var target by remember(initialTarget) { mutableStateOf(initialTarget) }
    var layout by remember { mutableStateOf(FolderOrganizationLayout.Flatten) }
    var method by remember { mutableStateOf(SelectionTransferMode.Copy) }
    var plan by remember { mutableStateOf<FolderOrganizationPlan?>(null) }
    var routes by remember { mutableStateOf(emptyList<SelectionFolderRoute>()) }
    var readyCount by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var progressing by remember { mutableStateOf<SelectionTransferProgress?>(null) }
    var receipt by remember { mutableStateOf<FolderTransferReceipt?>(null) }
    var retryReview by remember { mutableStateOf(false) }
    var retrySkipped by remember { mutableStateOf(0) }
    var previewVersions by remember { mutableStateOf(emptyMap<String, String>()) }
    var error by remember { mutableStateOf(session.receiptText) }
    val consent = rememberBrokerConsentHandle("organize-folders")
    val gate = remember { ConsentApproveGate() }
    var journalEntry by remember { mutableStateOf<ConsentJournalEntry?>(null) }
    val stop = remember { AtomicBoolean(false) }
    var stopTapped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { receipt = FolderTransferReceipts.load(context) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = {
        it != SheetValue.Hidden || !busy
    })
    // Broker consent above the lock gate: first consent from the start
    // tap, later batch consents only after an explicit continue tap.
    suspend fun approve(intent: PendingIntent): Boolean {
        val current = progressing
        journalEntry?.let { entry ->
            val updated = entry.copy(
                doneBefore = (current?.processed ?: entry.doneBefore).coerceIn(0, entry.total),
            )
            journalEntry = updated
            withContext(Dispatchers.IO) { ConsentJournal.write(context, updated) }
        }
        val receipt = current?.let {
            consentReceiptText(it.succeeded, it.failed + it.skipped, it.remaining, it.total)
        }
        return consent.approve(gate, intent, receipt, stop::get)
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
        retryReview = false
        retrySkipped = 0
        previewVersions = emptyMap()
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
                previewVersions = withContext(Dispatchers.IO) {
                    mediaVolumeVersions(context, request.map { it.item.volumeName } + chosen.volume)
                }
                plan = result
                routes = request
                readyCount = request.size
            } finally {
                busy = false
            }
        }
    }
    fun previewRetry() {
        val previous = receipt?.takeUnless { it.inProgress } ?: return
        if (busy || previous.retry.isEmpty()) return
        busy = true
        error = null
        val library = libraryItems
        scope.launch {
            try {
                val (remaining, versions) = FolderTransferReceipts.retryRoutes(context, previous.retry, library)
                routes = remaining
                previewVersions = versions
                retrySkipped = previous.retry.size - remaining.size
                retryReview = true
                plan = null
                progressing = null
                method = previous.mode
                readyCount = remaining.size
                step = OrganizeStep.Review
            } finally {
                busy = false
            }
        }
    }

    fun execute() {
        if (routes.isEmpty() || busy) return
        val request = routes
        val action = method
        val versionSnapshot = previewVersions
        val excludedBeforeStart = if (retryReview) retrySkipped else
            ((plan?.entries?.size ?: request.size) - request.size).coerceAtLeast(0)
        fun includingPreviewSkips(progress: SelectionTransferProgress): SelectionTransferProgress =
            progress.copy(total = progress.total + excludedBeforeStart,
                processed = progress.processed + excludedBeforeStart, skipped = progress.skipped + excludedBeforeStart)
        busy = true
        error = null
        session.receiptText = null; saveSession()
        stop.set(false)
        stopTapped = false
        gate.reset()
        scope.launch {
            val failures = mutableListOf<FolderRetryRow>()
            var checkpoint = includingPreviewSkips(SelectionTransferProgress(request.size))
            suspend fun save(latest: FolderTransferReceipt): Boolean = try {
                FolderTransferReceipts.save(context, latest)
                true
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
            try {
                val (versions, destinations) = withContext(Dispatchers.Default) {
                    val affected = request.flatMap { listOf(it.item.volumeName, it.destination.volume) }.toSet()
                    versionSnapshot.filterKeys { it in affected } to
                        request.associateBy({ it.item.volumeName to it.item.key }, { it.destination })
                }
                if (!save(FolderTransferReceipt(action, checkpoint, inProgress = true, stopped = false))) {
                    error = t("Nothing transferred. Couldn't start the local receipt.",
                        "Belum ada file ditransfer. Ringkasan lokal tidak bisa dibuat.")
                    return@launch
                }
                if (action == SelectionTransferMode.Move) {
                    val entry = ConsentJournalEntry(
                        "organize-folders", excludedBeforeStart,
                        request.size + excludedBeforeStart,
                        request.map {
                            ConsentCheck(it.item.uri.toString(), ConsentCheckKind.Path, it.destination.path)
                        },
                    )
                    val journaled = withContext(Dispatchers.IO) {
                        ConsentJournal.write(context, entry)
                    }
                    if (!journaled) {
                        error = t("Nothing transferred. Couldn't prepare the request.",
                            "Belum ada file ditransfer. Permintaan tidak bisa disiapkan.")
                        return@launch
                    }
                    journalEntry = entry
                }
                val fileNotice = RayaNotifications.FileOperationSession(
                    context, move = action == SelectionTransferMode.Move,
                    onStopRequest = { stop.set(true); stopTapped = true },
                )
                val result = try {
                    transferSelectionRoutes(
                    context, request, action, ::approve, stop::get,
                    onProgress = {
                        progressing = it; checkpoint = includingPreviewSkips(it)
                        fileNotice.onProgress(it.processed, it.total)
                    },
                    skipVisibleNameConflicts = true,
                    expectedVolumeVersions = versions,
                    onOutcome = { item, status ->
                        if (status.canRetryFolderTransfer() && item.generationModified > 0L) {
                            val sourceVersion = versions[item.volumeName]
                            val destination = destinations[item.volumeName to item.key]
                            val destinationVersion = destination?.let { versions[it.volume] }
                            if (sourceVersion != null && destination != null && destinationVersion != null) {
                                failures += FolderRetryRow(item.galleryToolRevision(sourceVersion), destination, destinationVersion)
                            }
                        }
                        if (checkpoint.processed % 24 == 0) {
                            save(FolderTransferReceipt(action, checkpoint, inProgress = true, stopped = false))
                        }
                    },
                    )
                } catch (cancelled: CancellationException) {
                    fileNotice.interrupted(checkpoint.processed, checkpoint.total)
                    throw cancelled
                } catch (failure: Exception) {
                    fileNotice.interrupted(checkpoint.processed, checkpoint.total)
                    throw failure
                }
                fileNotice.finish(
                    result.progress.succeeded, result.progress.failed,
                    result.progress.skipped, result.progress.total, result.stopped)
                val finalReceipt = FolderTransferReceipt(action, includingPreviewSkips(result.progress), inProgress = false,
                    stopped = result.stopped, retry = failures)
                val saved = save(finalReceipt)
                journalEntry = null
                withContext(Dispatchers.IO) { ConsentJournal.clear(context, "organize-folders") }
                receipt = finalReceipt
                session.receiptText = consentReceiptText(
                    finalReceipt.progress.succeeded,
                    finalReceipt.progress.failed + finalReceipt.progress.skipped,
                    finalReceipt.progress.remaining, finalReceipt.progress.total)
                saveSession()
                if (result.progress.succeeded > 0) onChanged()
                if (!saved) error = t("Couldn't save the receipt.", "Ringkasan transfer tidak tersimpan.")
                step = OrganizeStep.Receipt
            } catch (cancelled: CancellationException) {
                // Lock/dispose mid-transfer: persist the interrupted
                // receipt, deposit explicit counts, keep the journal for
                // process-death reconcile. Never auto-continue.
                val interrupted = FolderTransferReceipt(action, checkpoint, inProgress = true, stopped = true)
                withContext(NonCancellable) {
                    save(interrupted)
                    if (checkpoint.succeeded > 0) onChanged()
                }
                val receiptText = t(
                    "Organizing interrupted. ",
                    "Perapian folder terputus. ",
                ) + consentReceiptText(
                    checkpoint.succeeded, checkpoint.failed + checkpoint.skipped,
                    checkpoint.remaining, checkpoint.total,
                )
                session.receiptText = receiptText; saveSession()
                consent.depositReceipt(receiptText)
                throw cancelled
            } catch (_: Exception) {
                // Do not offer retry after an interrupted transfer; an operation may have completed
                // without a recorded status. The next run must be a fresh explicit preview.
                val interrupted = FolderTransferReceipt(action, checkpoint, inProgress = true, stopped = true)
                save(interrupted)
                journalEntry = null
                withContext(Dispatchers.IO) { ConsentJournal.clear(context, "organize-folders") }
                receipt = interrupted
                if (checkpoint.succeeded > 0) onChanged()
                step = OrganizeStep.Receipt
            } finally {
                busy = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!busy) closeDialog() }, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius)) {
        Column(
            Modifier.fillMaxHeight(0.88f).fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                when (step) {
                    OrganizeStep.Sources -> t("Choose what to organize", "Pilih yang mau dirapikan")
                    OrganizeStep.Destination -> t("Choose destination", "Pilih tujuan")
                    OrganizeStep.Review -> t("Review file changes", "Tinjau perubahan file")
                    OrganizeStep.Receipt -> t("Transfer details", "Rincian transfer")
                },
                Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            )
            if (step == OrganizeStep.Sources || step == OrganizeStep.Destination) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (step == OrganizeStep.Destination || showingFolders) t("Find a folder", "Cari folder")
                        else t("Find a file", "Cari file")) },
                )
            }
            when (step) {
                OrganizeStep.Sources -> {
                    if (receipt != null) TextButton(onClick = { error = null; step = OrganizeStep.Receipt }) {
                        Text(t("Last transfer", "Transfer terakhir"))
                    }
                    Text(t("Includes Archive and hidden albums, not Vault or Trash. Stays on this device.",
                        "Termasuk Arsip dan album tersembunyi, bukan Brankas atau Sampah. Hanya di perangkat ini."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        TextButton(onClick = ::closeDialog) { Text(t("Cancel", "Batal")) }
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
                OrganizeStep.Receipt -> {
                    val last = receipt
                    if (last != null) {
                        val count = last.progress
                        Text(t("Last transfer", "Transfer terakhir"), style = MaterialTheme.typography.titleMedium)
                        Text(t("${count.succeeded} done · ${count.failed} failed · ${count.skipped} skipped",
                            "${count.succeeded} selesai · ${count.failed} gagal · ${count.skipped} dilewati"))
                        if (last.inProgress) Text(t(
                            "Transfer was interrupted. Check the destination; work after the last checkpoint is unknown.",
                            "Transfer terputus. Cek folder tujuan; hasil setelah catatan terakhir belum diketahui.",
                        ))
                        if (!last.inProgress && count.remaining > 0) Text(t(
                            "${count.remaining} not processed. Select those files in a new preview.",
                            "${count.remaining} belum diproses. Pilih file itu lagi untuk membuat pratinjau baru.",
                        ))
                        if (!last.inProgress && count.failed > last.retry.size) Text(t(
                            "Some failures need a new preview because their identity could not be confirmed.",
                            "Sebagian file gagal perlu pratinjau baru karena identitasnya tidak bisa dipastikan.",
                        ))
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(enabled = !busy, onClick = { step = OrganizeStep.Sources }) { Text(t("Back", "Kembali")) }
                        if (last?.retry?.isNotEmpty() == true && !last.inProgress) {
                            Button(enabled = !busy, onClick = ::previewRetry) { Text(t("Review failed files", "Tinjau file gagal")) }
                        } else Button(enabled = !busy, onClick = ::closeDialog) { Text(t("Done", "Selesai")) }
                    }
                }
                OrganizeStep.Review -> {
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
                    if (retryReview) {
                        Text(t("$readyCount failed files ready to retry", "$readyCount file gagal siap dicoba lagi"))
                        if (retrySkipped > 0) Text(t(
                            "$retrySkipped changed or no longer accessible.",
                            "$retrySkipped sudah berubah atau tidak bisa diakses.",
                        ))
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (retryReview) items(routes.take(36), key = { "${it.item.volumeName}:${it.item.key}" }) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(it.item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${rayaDisplayPath(it.destination.path)} · ${rayaStorageLabel(it.destination.volume)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (retryReview && readyCount > 36) item { Text(t("+${readyCount - 36} more", "+${readyCount - 36} lainnya")) }
                        if (preview?.entries?.isEmpty() == true) item {
                            Text(t("No accessible media to organize in this selection.", "Tidak ada media yang bisa diakses dalam pilihan ini."))
                        }
                        plannedIssues.forEach { (issue, count) ->
                            item { Text("$count · ${issue.label()}", style = MaterialTheme.typography.bodySmall) }
                        }
                        if (preview != null) items(preview.entries.take(36), key = { "${it.source.volume}:${it.source.key}" }) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(it.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val detail = it.issue?.label()
                                    ?: "${rayaDisplayPath(it.destination.path)} · ${rayaStorageLabel(it.destination.volume)}"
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
                            busy && gate.awaitingTap -> {
                                Text(
                                    t("Partly done. Continue with the next batch?",
                                        "Sebagian selesai. Lanjutkan batch berikutnya?"),
                                    Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    stopTapped = true
                                    stop.set(true)
                                    gate.stopTapped()
                                }) { Text(t("Stop", "Berhenti")) }
                                Button(onClick = { gate.continueTapped() }) {
                                    Text(t("Continue", "Lanjutkan"))
                                }
                            }
                            busy && progress != null -> TextButton(enabled = !stopTapped, onClick = {
                                stopTapped = true
                                stop.set(true)
                                gate.stopTapped()
                            }) { Text(t("Stop after this file", "Berhenti setelah file ini")) }
                            busy -> Unit
                            else -> {
                                TextButton(onClick = { step = if (retryReview) OrganizeStep.Receipt else OrganizeStep.Destination }) { Text(t("Back", "Kembali")) }
                                Button(enabled = readyCount > 0, onClick = ::execute) {
                                    Text(when {
                                        retryReview -> t("Retry failed files", "Coba ulang file gagal")
                                        method == SelectionTransferMode.Move -> t("Move files", "Pindah file")
                                        else -> t("Copy files", "Salin file")
                                    })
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
        Modifier.fillMaxWidth().heightIn(min = 52.dp).then(
            if (single) Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
            else Modifier.toggleable(selected, role = Role.Checkbox, onValueChange = { onClick() }),
        ).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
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
