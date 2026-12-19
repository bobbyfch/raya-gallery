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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.AiCollectionAction
import com.limaraya.raya.data.AiCollectionGroup
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.aiCollectionGroup
import com.limaraya.raya.data.readMediaInfo
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

private const val SCAN_BATCH = 300

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCollectionsSheet(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val sources = remember { items.asSequence().filterNot { it.trashed }.distinctBy { it.key }.toList() }
    var scanned by remember(sources) { mutableIntStateOf(0) }
    var target by remember(sources) { mutableIntStateOf(0) }
    var run by remember(sources) { mutableStateOf<Job?>(null) }
    var failed by remember(sources) { mutableStateOf(false) }
    val matches = remember(sources) { mutableStateListOf<Pair<AiCollectionGroup, MediaItem>>() }
    var selected by remember(sources) { mutableStateOf<AiCollectionGroup?>(null) }
    val active = run != null
    val groups = remember(matches.size) {
        matches.groupBy({ it.first }, { it.second }).entries.sortedWith(
            compareBy({ it.key.action.ordinal }, { it.key.provider == null }, { it.key.provider.orEmpty() }),
        )
    }
    val group = groups.firstOrNull { it.key == selected }
    fun start() {
        if (active || scanned >= sources.size) return
        target = minOf(scanned + SCAN_BATCH, sources.size)
        failed = false
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                for (index in scanned until target) {
                    ensureActive()
                    val item = sources[index]
                    readMediaInfo(context, item).aiProvenance?.let {
                        matches.add(aiCollectionGroup(it) to item)
                    }
                    scanned = index + 1
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failed = true
            } finally {
                run = null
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
                Text(t("On-device file metadata only. Labels are not proof of origin.",
                    "Hanya metadata file di perangkat. Label bukan bukti asal."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (sources.isEmpty()) Text(t("No media to scan.", "Belum ada media untuk dipindai."))
                if (scanned > 0 || active) Text(
                    t("$scanned / ${sources.size} files processed", "$scanned / ${sources.size} file diproses"),
                    style = MaterialTheme.typography.labelMedium,
                )
                if (active && target > 0) LinearProgressIndicator(
                    progress = { scanned.toFloat() / target }, modifier = Modifier.fillMaxWidth(),
                )
                if (failed) Text(t("Scan paused. You can retry.", "Pindai terhenti. Kamu bisa mencoba lagi."),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (!active && scanned > 0 && groups.isEmpty()) Text(
                    t("No AI metadata found in these files.", "Tidak ada metadata AI pada file yang sudah diperiksa."),
                    style = MaterialTheme.typography.bodyMedium)
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 400.dp)) {
                    items(groups, key = { "${it.key.action}:${it.key.provider.orEmpty()}" }) { entry ->
                        ListItem(
                            modifier = Modifier.clickable { selected = entry.key },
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
                            modifier = Modifier.clickable { onOpen(group.value, item) },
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
                group == null && scanned < sources.size -> Button(onClick = ::start, modifier = Modifier.fillMaxWidth()) {
                    Text(if (scanned == 0) t("Scan metadata", "Pindai metadata")
                        else t("Scan next ${minOf(SCAN_BATCH, sources.size - scanned)}",
                            "Pindai ${minOf(SCAN_BATCH, sources.size - scanned)} file berikutnya"))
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
