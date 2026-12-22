package com.limaraya.raya.feature.tools

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaAlertDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun BatchRenamePattern.label(): String = when (this) {
    BatchRenamePattern.Sequence -> t("Prefix + number", "Awalan + nomor")
    BatchRenamePattern.Date -> t("Date + number", "Tanggal + nomor")
    BatchRenamePattern.Album -> t("Album + number", "Album + nomor")
    BatchRenamePattern.Original -> t("Original name + number", "Nama asli + nomor")
}

private fun RenameDisposition.label(): String = when (this) {
    RenameDisposition.Ready -> t("Ready", "Siap")
    RenameDisposition.Unchanged -> t("Already correct", "Sudah sesuai")
    RenameDisposition.Conflict -> t("Name occupied; skipped", "Nama sudah ada; dilewati")
    RenameDisposition.Unsupported -> t("Invalid or unsupported name; skipped", "Nama tidak valid atau tidak didukung; dilewati")
}

private fun BatchFileStatus.label(): String = when (this) {
    BatchFileStatus.Changed -> t("Renamed", "Nama diganti")
    BatchFileStatus.Unchanged -> t("Already correct", "Sudah sesuai")
    BatchFileStatus.Conflict -> t("Name occupied; skipped", "Nama sudah ada; dilewati")
    BatchFileStatus.SourceChanged -> t("Source changed or unavailable", "Sumber berubah atau tidak dapat diakses")
    BatchFileStatus.Unverified -> t("Not verified. Check actual filename.", "Tidak terverifikasi. Periksa nama file.")
}

@Composable
internal fun BatchRenameDialog(
    vm: RayaViewModel,
    visibleItems: List<MediaItem>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scopeReviewing = LocalMediaScopeReview.current
    val latestVisible by rememberUpdatedState(visibleItems)

    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptyList<MediaItem>()) }
    var preview by remember { mutableStateOf(false) }
    var pattern by remember { mutableStateOf(BatchRenamePattern.Sequence) }
    var prefix by remember { mutableStateOf("Raya") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<List<BatchFileTarget>?>(null) }
    var granted by remember { mutableStateOf<List<BatchFileTarget>?>(null) }
    var completed by remember { mutableStateOf<List<BatchFileOutcome>?>(null) }
    var submittedDrafts by remember { mutableStateOf(emptyList<RenameDraft>()) }

    // Work off the UI thread: large galleries should not jank when opening the tool or changing search text.
    val eligible by produceState<List<MediaItem>?>(null, visibleItems, query) {
        value = null
        value = withContext(Dispatchers.Default) {
            val search = query.trim()
            visibleItems.filter { item ->
                !item.trashed && item.volumeName.isNotBlank() && item.generationModified > 0 &&
                    (search.isEmpty() || item.name.contains(search, true) || item.bucketName.contains(search, true))
            }.distinctBy { it.key }
        }
    }
    val occupied by produceState<Set<String>?>(null, visibleItems, preview) {
        value = null
        if (preview) value = withContext(Dispatchers.Default) {
            visibleItems.mapTo(HashSet()) { batchFileConflictKey(it.volumeName, it.relativePath, it.name) }
        }
    }
    val selectedKeys = remember(selected) { selected.mapTo(HashSet()) { it.key } }
    val drafts = remember(selected, occupied, pattern, prefix, preview) {
        if (!preview || occupied == null) emptyList()
        else batchRenameDrafts(selected.map {
            RenameCandidate(it.key, it.volumeName, it.relativePath, it.name, it.bucketName, it.sortTimeMs)
        }, occupied.orEmpty(), pattern, prefix)
    }
    val ready = remember(selected, drafts) {
        val byKey = selected.associateBy { it.key }
        drafts.filter { it.status == RenameDisposition.Ready }.mapNotNull { draft ->
            val item = byKey[draft.candidate.key] ?: return@mapNotNull null
            val name = draft.name ?: return@mapNotNull null
            BatchFileTarget(item, name)
        }
    }
    fun stillVisible(targets: List<BatchFileTarget>): Boolean {
        val original = targets.map { it.item }.toSet()
        val keys = original.mapTo(HashSet()) { it.key }
        return latestVisible.filter { !it.trashed && it.key in keys }.toSet().containsAll(original) &&
            vm.items.value.filter { !it.trashed && it.key in keys }.toSet().containsAll(original)
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { response ->
        val request = pending
        pending = null
        if (response.resultCode == Activity.RESULT_OK && request != null) {
            granted = request
        } else {
            busy = false
            error = t("Android did not authorize changes. No files renamed.", "Android tidak mengizinkan perubahan. Nama file tetap.")
        }
    }
    LaunchedEffect(granted, scopeReviewing) {
        val request = granted ?: return@LaunchedEffect
        if (scopeReviewing) return@LaunchedEffect
        // As in the batch date tool, wait for the resume permission observer.
        delay(120)
        granted = null
        if (!stillVisible(request)) {
            busy = false
            error = t("Selection changed or permissions were withdrawn. No files renamed.",
                "Pilihan atau izin berubah. Tidak ada file diganti nama.")
        } else scope.launch {
            try {
                completed = applyBatchRename(context, request)
                vm.refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = t("Rename interrupted. Check actual filenames before retrying.",
                    "Penggantian nama terhenti. Periksa nama file sebelum mengulangi.")
                vm.refresh()
            } finally {
                busy = false
            }
        }
    }
    if (scopeReviewing) return

    val results = completed
    RayaAlertDialog(
        onDismissRequest = {
            if (!busy) onDismiss()
        },
        title = { Text(t("Batch rename", "Ganti nama sekaligus")) },
        text = {
            if (results == null && !preview) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it.take(100) },
                        singleLine = true, label = { Text(t("Find photos or videos", "Cari foto atau video")) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(t("${selected.size} / $MAX_BATCH_FILE_ITEMS selected", "${selected.size} / $MAX_BATCH_FILE_ITEMS dipilih"))
                    val options = eligible
                    if (options == null) CircularProgressIndicator()
                    else if (options.isEmpty()) Text(t("No accessible files match.", "Tidak ada file yang cocok dan dapat diakses."))
                    else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 230.dp)) {
                        items(options, key = { it.key }) { item ->
                            val checked = item.key in selectedKeys
                            val enabled = checked || selected.size < MAX_BATCH_FILE_ITEMS
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(
                                    value = checked, enabled = enabled, role = Role.Checkbox,
                                    onValueChange = {
                                        selected = if (checked) selected.filterNot { it.key == item.key } else selected + item
                                    },
                                ).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MediaThumb(item, Modifier.size(44.dp), contentDescription = null,
                                    showDurationBadge = false, sizePx = 96)
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.bucketName, style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Checkbox(checked, onCheckedChange = null, enabled = enabled)
                            }
                        }
                    }
                    if (selected.size == MAX_BATCH_FILE_ITEMS)
                        Text(t("Selection limit reached.", "Batas pilihan tercapai."), style = MaterialTheme.typography.bodySmall)
                }
            } else if (results != null) {
                val reported = remember(results) { results.associateBy { it.item.key } }
                val count = results.count { it.status == BatchFileStatus.Changed }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 370.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Text(t("$count renamed and verified · ${submittedDrafts.size} selected", "$count diganti dan terverifikasi · ${submittedDrafts.size} dipilih")) }
                    items(submittedDrafts, key = { it.candidate.key }) { draft ->
                        val outcome = reported[draft.candidate.key]
                        Text("${draft.candidate.name} → ${draft.name ?: "—"}")
                        Text(outcome?.status?.label() ?: draft.status.label(), style = MaterialTheme.typography.bodySmall,
                            color = if (outcome?.status == BatchFileStatus.Unverified) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 370.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Text(t("Change names only. Originals stay in their folders. Conflicts are skipped; Android may require write consent.",
                            "Hanya nama yang diubah. File tetap di folder semula. Nama yang bentrok dilewati; Android mungkin meminta izin."))
                    }
                    items(BatchRenamePattern.entries) { option ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).selectable(
                            selected = pattern == option, enabled = !busy, role = Role.RadioButton,
                            onClick = { pattern = option; error = null }),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = pattern == option, enabled = !busy, onClick = null)
                            Text(option.label(), Modifier.padding(start = 8.dp))
                        }
                    }
                    if (pattern == BatchRenamePattern.Sequence) item {
                        OutlinedTextField(value = prefix, onValueChange = { prefix = it.take(64); error = null },
                            enabled = !busy, singleLine = true, label = { Text(t("Name prefix", "Awalan nama")) },
                            modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        if (occupied == null) CircularProgressIndicator()
                        else Text(t("${ready.size} ready · ${drafts.size - ready.size} skipped",
                            "${ready.size} siap · ${drafts.size - ready.size} dilewati"))
                    }
                    items(drafts, key = { it.candidate.key }) { draft ->
                        Text("${draft.candidate.name} → ${draft.name ?: "—"}")
                        Text(draft.status.label(), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
                    if (busy) item { CircularProgressIndicator() }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && (results != null || if (!preview) selected.isNotEmpty() else ready.isNotEmpty()),
                onClick = {
                    if (results != null) { onDismiss(); return@TextButton }
                    if (!preview) { preview = true; return@TextButton }
                    if (!stillVisible(ready)) {
                        error = t("Selection changed. Return to selection.", "Pilihan berubah. Kembali ke pemilihan.")
                        return@TextButton
                    }
                    val targets = ready.toList()
                    submittedDrafts = drafts.toList()
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            val request = requestBatchRenameWrite(context, targets)
                            if (request == null) {
                                busy = false
                                error = t("Cannot verify files or request Android write access.",
                                    "File tidak dapat diverifikasi atau izin tulis tidak tersedia.")
                            } else {
                                pending = targets
                                consent.launch(IntentSenderRequest.Builder(request.intentSender).build())
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            pending = null
                            busy = false
                            error = t("Could not request Android write access.", "Tidak dapat meminta izin tulis Android.")
                        }
                    }
                },
            ) {
                Text(when {
                    results != null -> t("Done", "Selesai")
                    !preview -> t("Preview", "Pratinjau")
                    else -> t("Rename ${ready.size}", "Ganti nama ${ready.size}")
                })
            }
        },
        dismissButton = {
            if (results == null) TextButton(enabled = !busy, onClick = {
                if (preview) { preview = false; error = null } else onDismiss()
            }) { Text(if (preview) t("Back", "Kembali") else t("Cancel", "Batal")) }
        },
    )
}
