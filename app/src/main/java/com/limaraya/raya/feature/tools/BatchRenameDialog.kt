package com.limaraya.raya.feature.tools

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import com.limaraya.raya.R
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.MediaThumb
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

private enum class RenameMediaFilter {
    All, Photos, Videos;
    val label: String get() = when (this) {
        All -> t("All", "Semua")
        Photos -> t("Photos", "Foto")
        Videos -> t("Videos", "Video")
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var mediaFilter by remember { mutableStateOf(RenameMediaFilter.All) }
    var onlySelected by remember { mutableStateOf(false) }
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
    val eligible by produceState<List<MediaItem>?>(null, visibleItems, query, mediaFilter) {
        value = null
        value = withContext(Dispatchers.Default) {
            val search = query.trim()
            visibleItems.filter { item ->
                !item.trashed && item.volumeName.isNotBlank() && item.generationModified > 0 &&
                    (mediaFilter == RenameMediaFilter.All || (mediaFilter == RenameMediaFilter.Videos) == item.isVideo) &&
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
    val selectedOrder = remember(selected) { selected.mapIndexed { index, item -> item.key to index + 1 }.toMap() }
    val selectedByKey = remember(selected) { selected.associateBy { it.key } }
    val gridItems = remember(eligible, onlySelected, selectedKeys) {
        eligible?.let { items -> if (onlySelected) items.filter { it.key in selectedKeys } else items }
    }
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
    val colors = MaterialTheme.colorScheme
    val selectionStage = results == null && !preview
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val reviewMaxHeight = (screenHeight * .88f).dp
    val busyNow by rememberUpdatedState(busy)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !busyNow })
    val goBack: () -> Unit = {
        if (!busy) {
            if (preview && results == null) { preview = false; error = null }
            else onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = sheet,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !busy),
        containerColor = colors.surface,
        sheetGesturesEnabled = !busy,
        dragHandle = null,
    ) {
        Column(
            Modifier.then(if (selectionStage || screenHeight < 480) Modifier.fillMaxHeight() else Modifier.heightIn(max = reviewMaxHeight))
                .widthIn(max = 680.dp).fillMaxWidth()
                .align(Alignment.CenterHorizontally).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (preview && results == null) {
                    IconButton(onClick = goBack, enabled = !busy) {
                        RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back", "Kembali"))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(when {
                        results != null -> t("Rename complete", "Hasil ganti nama")
                        preview -> t("New names", "Nama baru")
                        else -> t("Batch rename", "Ganti nama massal")
                    }, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    if (!preview || results != null) Text(if (results != null) {
                        val count = results.count { it.status == BatchFileStatus.Changed }
                        t("$count of ${submittedDrafts.size} renamed", "$count dari ${submittedDrafts.size} diganti")
                    } else t("${selected.size} / $MAX_BATCH_FILE_ITEMS selected", "${selected.size} / $MAX_BATCH_FILE_ITEMS dipilih"),
                        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                IconButton(onClick = { if (!busy) onDismiss() }, enabled = !busy) {
                    RayaIcon(R.drawable.ic_raya_x_regular, t("Close", "Tutup"))
                }
            }
            when {
                results == null && !preview -> {
                    val grid = gridItems
                    val remaining = (MAX_BATCH_FILE_ITEMS - selected.size).coerceAtLeast(0)
                    val candidates = remember(grid, selectedKeys, remaining) {
                        grid.orEmpty().asSequence().filter { it.key !in selectedKeys }.take(remaining).toList()
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 92.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "controls") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextField(
                                    value = query, onValueChange = { query = it.take(100) },
                                    singleLine = true, placeholder = { Text(t("Search files or albums", "Cari file atau album")) },
                                    leadingIcon = { RayaIcon(R.drawable.ic_raya_magnifying_glass_light, null) },
                                    trailingIcon = {
                                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { RayaIcon(R.drawable.ic_raya_x_regular, t("Clear search", "Hapus pencarian")) }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = colors.surfaceContainerHigh,
                                        unfocusedContainerColor = colors.surfaceContainerHigh,
                                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                    ),
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RenameMediaFilter.entries.forEach { filter ->
                                        FilterChip(selected = filter == mediaFilter, onClick = { mediaFilter = filter },
                                            label = { Text(filter.label) })
                                    }
                                    FilterChip(selected = onlySelected, enabled = selected.isNotEmpty(),
                                        onClick = {
                                        onlySelected = !onlySelected
                                        if (onlySelected) { query = ""; mediaFilter = RenameMediaFilter.All }
                                    },
                                        label = { Text(t("Selected", "Terpilih")) })
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(t("Choose media", "Pilih media"), style = MaterialTheme.typography.labelLarge)
                                    TextButton(
                                        enabled = if (onlySelected) selected.isNotEmpty() else candidates.isNotEmpty(),
                                        onClick = {
                                            if (onlySelected) { selected = emptyList(); onlySelected = false }
                                            else selected = selected + candidates
                                        },
                                    ) { Text(if (onlySelected) t("Clear all", "Kosongkan") else t("Select ${candidates.size}", "Pilih ${candidates.size}")) }
                                }
                            }
                        }
                        if (grid == null || grid.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                                Box(Modifier.fillMaxWidth().heightIn(min = 140.dp), contentAlignment = Alignment.Center) {
                                    if (grid == null) CircularProgressIndicator()
                                    else Text(t("No accessible files match.", "Tidak ada file yang cocok."),
                                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                }
                            }
                        } else {
                            items(grid, key = { it.key }, contentType = { "media" }) { item ->
                                val order = selectedOrder[item.key]
                                val checked = order != null
                                val enabled = checked || selected.size < MAX_BATCH_FILE_ITEMS
                                val shape = RoundedCornerShape(8.dp)
                                Box(Modifier.aspectRatio(1f).clip(shape)
                                    .toggleable(value = checked, enabled = enabled, role = Role.Checkbox,
                                        onValueChange = {
                                            selected = if (checked) selected.filterNot { it.key == item.key } else selected + item
                                            if (selected.isEmpty()) onlySelected = false
                                        })
                                    .semantics { contentDescription = item.name }) {
                                    MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null,
                                        cornerRadius = 8, sizePx = 256, compactDuration = true)
                                    if (checked) Box(Modifier.fillMaxSize().background(colors.primary.copy(alpha = .14f)).border(2.dp, colors.primary, shape))
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp)
                                            .clip(CircleShape).background(if (checked) colors.primary else Color.Black.copy(alpha = .45f))
                                            .border(1.dp, if (checked) colors.primary else Color.White, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (order != null) Text(order.toString(), color = colors.onPrimary,
                                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    if (selected.size == MAX_BATCH_FILE_ITEMS)
                        Text(t("100-file limit reached.", "Batas 100 file tercapai."), style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant)
                }
                results == null -> {
                    LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth().clipToBounds()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                RenamePatternControl(pattern, !busy) { pattern = it; error = null }
                                if (pattern == BatchRenamePattern.Sequence) TextField(
                                    value = prefix, onValueChange = { prefix = it.take(64); error = null },
                                    enabled = !busy, singleLine = true, label = { Text(t("Name prefix", "Awalan nama")) },
                                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = colors.surfaceContainerHigh,
                                        unfocusedContainerColor = colors.surfaceContainerHigh,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                    ),
                                )
                                if (occupied == null) CircularProgressIndicator(Modifier.size(20.dp))
                                else Text(if (drafts.size == ready.size) t("${ready.size} files ready", "${ready.size} file siap")
                                    else t("${ready.size} ready · ${drafts.size - ready.size} skipped", "${ready.size} siap · ${drafts.size - ready.size} dilewati"),
                                    style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp))
                                HorizontalDivider(color = colors.outlineVariant)
                            }
                        }
                        items(drafts, key = { it.candidate.key }) { draft ->
                            RenamePreviewRow(draft, selectedByKey[draft.candidate.key],
                                draft.status.label().takeIf { draft.status != RenameDisposition.Ready },
                                needsAttention = draft.status in listOf(RenameDisposition.Conflict, RenameDisposition.Unsupported))
                        }
                    }
                }
                else -> {
                    val reported = remember(results) { results.associateBy { it.item.key } }
                    LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth().clipToBounds()) {
                        items(submittedDrafts, key = { it.candidate.key }) { draft ->
                            val outcome = reported[draft.candidate.key]
                            RenamePreviewRow(draft, selectedByKey[draft.candidate.key],
                                when {
                                    outcome == null -> draft.status.label()
                                    outcome.status == BatchFileStatus.Changed -> null
                                    else -> outcome.status.label()
                                },
                                needsAttention = if (outcome != null)
                                    outcome.status !in listOf(BatchFileStatus.Changed, BatchFileStatus.Unchanged)
                                else draft.status in listOf(RenameDisposition.Conflict, RenameDisposition.Unsupported))
                        }
                    }
                }
            }
            error?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall) }
            if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                enabled = !busy && (results != null || if (!preview) selected.isNotEmpty() else ready.isNotEmpty()),
                onClick = action@{
                    if (results != null) { onDismiss(); return@action }
                    if (!preview) { preview = true; error = null; return@action }
                    if (!stillVisible(ready)) {
                        error = t("Selection changed. Return to selection.", "Pilihan berubah. Kembali ke pemilihan.")
                        return@action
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
                    !preview -> t("Preview ${selected.size} files", "Pratinjau ${selected.size} file")
                    else -> t("Rename ${ready.size} files", "Ganti nama ${ready.size} file")
                })
            }
        }
    }
}

@Composable
private fun RenamePatternControl(pattern: BatchRenamePattern, enabled: Boolean, onSelect: (BatchRenamePattern) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(t("Naming pattern", "Pola nama"), style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant)
        Box {
            OutlinedButton(onClick = { expanded = true }, enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp)) {
                Text(pattern.label(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                RayaIcon(R.drawable.ic_raya_caret_down_regular, null, Modifier.size(18.dp))
            }
            RayaDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                BatchRenamePattern.entries.forEach { option ->
                    RayaDropdownMenuItem(text = { Text(option.label()) },
                        trailingIcon = if (option == pattern) {
                            { RayaIcon(R.drawable.ic_raya_check_regular, t("Selected", "Terpilih")) }
                        } else null,
                        onClick = { expanded = false; onSelect(option) })
                }
            }
        }
    }
}

@Composable
private fun RenamePreviewRow(draft: RenameDraft, item: MediaItem?, status: String?, needsAttention: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (item != null) MediaThumb(item, Modifier.size(48.dp), contentDescription = null,
                sizePx = 144, showDurationBadge = false, cornerRadius = 6)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(draft.candidate.name, style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("→ " + (draft.name ?: "—"), style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                    color = if (needsAttention) colors.error else colors.onSurfaceVariant) }
            }
        }
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .6f))
    }
}
