package com.limaraya.raya.feature.collections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.AiCollectionAction
import com.limaraya.raya.data.AiCollectionsCache
import com.limaraya.raya.data.AiCollectionGroup
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.ObservedAiLabel
import com.limaraya.raya.data.PreparedAiSources
import com.limaraya.raya.data.readAiCollectionLabel
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SCAN_CHECKPOINT = 256

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCollectionsSheet(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var prepared by remember(items) { mutableStateOf<PreparedAiSources?>(null) }
    val successes = remember(items) { mutableMapOf<String, ObservedAiLabel>() }
    val unreadable = remember(items) { mutableSetOf<String>() }
    var scanned by remember(items) { mutableIntStateOf(0) }
    var unreadableCount by remember(items) { mutableIntStateOf(0) }
    var run by remember(items) { mutableStateOf<Job?>(null) }
    var failedSave by remember(items) { mutableStateOf(false) }
    val matches = remember(items) { mutableStateListOf<Pair<AiCollectionGroup, MediaItem>>() }
    var selected by remember(items) { mutableStateOf<AiCollectionGroup?>(null) }
    DisposableEffect(items) {
        onDispose { run?.cancel() }
    }
    LaunchedEffect(items) {
        val state = AiCollectionsCache.prepare(context, items)
        successes.putAll(state.cached)
        matches.addAll(state.sources.mapNotNull { source ->
            state.cached[source.revision]?.group?.let { it to source.item }
        })
        scanned = successes.size
        prepared = state
    }
    val active = run != null
    val total = prepared?.sources?.size ?: 0
    val groups = remember(matches.size, items) {
        matches.groupBy({ it.first }, { it.second }).entries.sortedWith(
            compareBy({ it.key.action.ordinal }, { it.key.provider == null }, { it.key.provider.orEmpty() }),
        )
    }
    val group = groups.firstOrNull { it.key == selected }
    fun start() {
        val state = prepared ?: return
        if (run != null || scanned >= state.sources.size) return
        unreadable.clear()
        unreadableCount = 0
        failedSave = false
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val pending = mutableMapOf<String, ObservedAiLabel>()
            val newMatches = mutableListOf<Pair<AiCollectionGroup, MediaItem>>()
            var processed = 0
            fun refresh() {
                matches.addAll(newMatches)
                newMatches.clear()
                scanned = successes.size
                unreadableCount = unreadable.size
            }
            suspend fun checkpoint() {
                // Finish an in-flight checkpoint even when the user closes the sheet.
                try {
                    withContext(NonCancellable) { AiCollectionsCache.save(context, pending) }
                    pending.clear()
                } catch (_: java.io.IOException) {
                    failedSave = true
                }
            }
            try {
                for (source in state.sources) {
                    ensureActive()
                    if (successes.containsKey(source.revision)) continue
                    val label = readAiCollectionLabel(context, source.item)
                    if (label == null) {
                        unreadable += source.revision
                    } else {
                        successes[source.revision] = label
                        if (source.cacheable) pending[source.revision] = label
                        label.group?.let { newMatches.add(it to source.item) }
                    }
                    processed++
                    if (processed % 16 == 0) refresh()
                    if (processed % SCAN_CHECKPOINT == 0) checkpoint()
                }
            } finally {
                refresh()
                try { checkpoint() } finally { run = null }
            }
        }
        run = job
        job.start()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("AI source collections", "Koleksi Sumber AI"),
                    Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    RayaIcon(R.drawable.ic_close, t("Close", "Tutup"), Modifier.size(22.dp))
                }
            }
            if (group == null) {
                Text(t("Metadata and filename hints stay on this device. Labels are not proof of origin.",
                    "Metadata dan nama file dicek di perangkat. Label bukan bukti asal."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (prepared == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (prepared != null && total == 0) Text(t("No media to scan.", "Belum ada media untuk dipindai."))
                if (scanned > 0 || active) Text(
                    t("$scanned / $total files scanned", "$scanned / $total file dipindai"),
                    style = MaterialTheme.typography.labelMedium,
                )
                if (active && total > 0) LinearProgressIndicator(
                    progress = { (scanned + unreadableCount).toFloat() / total }, modifier = Modifier.fillMaxWidth(),
                )
                if (unreadableCount > 0) Text(
                    t("$unreadableCount files could not be read.", "$unreadableCount file tidak bisa dibaca."),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (failedSave) Text(t("Couldn't save scan progress.", "Progres pindai tidak tersimpan."),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (!active && scanned > 0 && groups.isEmpty()) Text(
                    t("No AI metadata found in these files.", "Tidak ada metadata AI pada file yang sudah diperiksa."),
                    style = MaterialTheme.typography.bodyMedium)
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 400.dp)) {
                    items(groups, key = { "${it.key.action}:${it.key.provider.orEmpty()}" }) { entry ->
                        val isSelected = selected == entry.key
                        ListItem(
                            modifier = Modifier.clickable(role = Role.Button) { selected = entry.key }
                                .semantics { this.selected = isSelected },
                            headlineContent = { Text(entry.key.provider ?: t("Unknown source", "Sumber tak diketahui")) },
                            supportingContent = { Text(aiActionLabel(entry.key.action)) },
                            leadingContent = { RayaIcon(R.drawable.ic_sparkles_editor, null, Modifier.size(24.dp)) },
                            trailingContent = { Text(entry.value.size.toString()) },
                        )
                    }
                }
            } else {
                TextButton(onClick = { selected = null }) { Text(t("All sources", "Semua sumber")) }
                Text("${group.key.provider ?: t("Unknown source", "Sumber tak diketahui")} · ${aiActionLabel(group.key.action)}",
                    style = MaterialTheme.typography.titleSmall)
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 450.dp)) {
                    items(group.value, key = { it.key }) { item ->
                        ListItem(
                            modifier = Modifier.clickable(role = Role.Button) { onOpen(group.value, item) },
                            headlineContent = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { MediaThumb(item, Modifier.size(46.dp), contentDescription = null, animateGif = false) },
                        )
                    }
                }
            }
            when {
                active -> Button(onClick = { run?.cancel() }, modifier = Modifier.fillMaxWidth()) {
                    Text(t("Pause scan", "Jeda pindai"))
                }
                group == null && scanned < total -> Button(onClick = ::start, modifier = Modifier.fillMaxWidth()) {
                    Text(when {
                        unreadableCount > 0 && scanned + unreadableCount >= total -> t("Retry unreadable files", "Coba ulang file yang gagal dibaca")
                        scanned > 0 -> t("Resume scan", "Lanjut pindai")
                        else -> t("Scan metadata", "Pindai metadata")
                    })
                }
            }
        }
    }
}

private fun aiActionLabel(action: AiCollectionAction): String = when (action) {
    AiCollectionAction.Generated -> t("Generated", "Dihasilkan AI")
    AiCollectionAction.Edited -> t("Edited", "Diedit dengan AI")
    AiCollectionAction.Uncertain -> t("Uncertain", "Belum pasti")
}
