package com.limaraya.raya.feature.collections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import com.limaraya.raya.ui.theme.Bloom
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.AiCollectionAction
import com.limaraya.raya.data.AiCollectionsCache
import com.limaraya.raya.data.aiSourceGroups
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PreparedAiSources
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.rippleClip
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCollectionsSheet(
    vm: RayaViewModel,
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var prepared by remember(items) { mutableStateOf<PreparedAiSources?>(null) }
    // Kunci sumber terpilih: provider huruf kecil, "" = tak diketahui.
    var selected by remember(items) { mutableStateOf<String?>(null) }
    val progress by AutoCollectionsState.progress.collectAsState()
    val aiVersion by AutoCollectionsState.aiVersion.collectAsState()
    // Otomatis di belakang layar: membuka sheet ini cukup, tidak ada
    // tombol pindai manual. Worker yang sama juga jalan berkala dan
    // saat tab Kamu dibuka, progresnya di bilah notifikasi.
    LaunchedEffect(Unit) {
        AutoCollections.enqueue(context, AutoScanPhase.Ai)
        AutoCollections.schedulePeriodic(context)
    }
    LaunchedEffect(items, aiVersion) {
        prepared = AiCollectionsCache.prepare(context, items)
    }
    val active = progress?.phase == AutoScanPhase.Ai
    val paused by AutoCollectionsState.paused.collectAsState()
    LaunchedEffect(Unit) { AutoCollections.isPaused(context) }
    val total = prepared?.sources?.size ?: 0
    val cached = prepared?.cached.orEmpty()
    val scanned = cached.values.count { !it.unreadable }
    val unreadableCount = cached.values.count { it.unreadable }
    // Satu baris per sumber, total gabungan semua aksi; aksi jadi
    // filter di dalam detail, bukan baris dobel di daftar.
    val groups = remember(prepared, items) {
        val state = prepared ?: return@remember emptyList()
        aiSourceGroups(state.sources.mapNotNull { source ->
            state.cached[source.revision]?.group?.let { it to source.item }
        })
    }
    val group = groups.firstOrNull { (it.provider?.lowercase() ?: "") == selected }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CollectionSheetHeader(
                icon = R.drawable.ic_raya_sparkle_light,
                title = t("AI sources", "Sumber AI"),
                subtitle = t("From metadata hints", "Dari petunjuk metadata"),
                onClose = onDismiss,
            )
            if (group == null) {
                if (prepared == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("Preparing…", "Menyiapkan…"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (total == 0) {
                    CollectionEmptyPanel(
                        icon = R.drawable.ic_raya_sparkle_light,
                        title = t("Nothing to scan", "Belum ada yang dipindai"),
                        body = t("No media is visible here yet.",
                            "Belum ada media yang terlihat di sini."),
                    )
                } else {
                    if (groups.isEmpty() && !active) {
                        CollectionHeroPanel(
                            headline = t("Which photos came from AI?",
                                "Foto mana yang berasal dari AI?"),
                            body = t(
                                "Grouped from metadata hints on this device. Labels can be wrong.",
                                "Dikelompokkan dari petunjuk metadata di perangkat ini. Label bisa keliru."),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CollectionStatChip(t("$total files ready", "$total file siap dipindai"))
                            if (scanned > 0) {
                                CollectionStatChip(t("$scanned already checked", "$scanned sudah dicek"))
                            }
                        }
                    }
                    if (active) {
                        val p = progress
                        CollectionProgressPanel(
                            title = t("Grouping AI sources…", "Mengelompokkan Sumber AI…"),
                            detail = t(
                                "${p?.processed ?: scanned} of ${p?.total ?: total} files",
                                "${p?.processed ?: scanned} dari ${p?.total ?: total} file"),
                            fraction = if (p == null || p.total == 0) null
                                else p.processed.toFloat() / p.total,
                            cancelText = t("Pause", "Jeda"),
                        ) { AutoCollections.pause(context) }
                    }
                    if (paused && !active) {
                        CollectionHeroPanel(
                            headline = t("Automatic grouping paused", "Pengelompokan otomatis dijeda"),
                            body = t(
                                "New files will not be grouped until you resume.",
                                "Berkas baru tidak dikelompokkan sampai kamu melanjutkan."),
                        )
                        CollectionPrimaryAction(
                            text = t("Resume", "Lanjutkan"),
                            icon = R.drawable.ic_raya_sparkle_light,
                        ) { AutoCollections.resume(context, AutoScanPhase.Ai) }
                    }
                    if (unreadableCount > 0) {
                        Text(t("$unreadableCount files could not be read.",
                            "$unreadableCount file tidak bisa dibaca."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!active && scanned > 0 && groups.isEmpty() && scanned + unreadableCount >= total) {
                        CollectionEmptyPanel(
                            icon = R.drawable.ic_sparkles_editor,
                            title = t("No AI hints found", "Tidak ada petunjuk AI"),
                            body = t("No AI metadata in the files checked.",
                                "Tidak ada metadata AI pada file yang dicek."),
                        )
                    }
                    if (groups.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val files = groups.sumOf { it.total }
                            CollectionStatChip(t(
                                "${groups.size} sources · $files files",
                                "${groups.size} sumber · $files file"))
                            if (scanned < total) CollectionStatChip(
                                t("$scanned/$total checked", "$scanned/$total dicek"))
                        }
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 400.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            items(groups, key = { it.provider?.lowercase() ?: "" }) { entry ->
                                AiGroupCard(
                                    provider = entry.provider,
                                    breakdown = entry.byAction.entries.joinToString(" · ") {
                                        "${it.value.size} ${aiActionLabel(it.key).replaceFirstChar(Char::lowercase)}"
                                    },
                                    count = entry.total,
                                    cover = entry.cover,
                                    selected = selected == (entry.provider?.lowercase() ?: ""),
                                    onClick = { selected = entry.provider?.lowercase() ?: "" },
                                )
                            }
                        }
                    }
                }
            }
            if (!active && group == null && prepared != null &&
                unreadableCount > 0 && scanned + unreadableCount >= total) {
                CollectionPrimaryAction(
                    text = t("Retry unreadable files", "Coba ulang file yang gagal dibaca"),
                    icon = R.drawable.ic_raya_sparkle_light,
                ) {
                    scope.launch {
                        AiCollectionsCache.forgetUnreadable(context)
                        AutoCollections.resume(context, AutoScanPhase.Ai)
                    }
                }
            } else if (!active && group == null && prepared != null &&
                scanned + unreadableCount < total) {
                // Hanya muncul sesudah dijeda: lanjutkan sekarang, atau
                // biarkan pemicu otomatis berikutnya yang melanjutkannya.
                CollectionPrimaryAction(
                    text = t("Resume now", "Lanjut sekarang"),
                    icon = R.drawable.ic_raya_sparkle_light,
                ) { AutoCollections.resume(context, AutoScanPhase.Ai) }
            }
        }
    }

    // Detail satu sumber AI: hero total gabungan, aksi jadi chip filter
    // di dalam detail. Viewer hanya dari foto di grid/sampul.
    group?.let { entry ->
        AutoCollectionDetail(
            vm = vm,
            title = entry.provider ?: t("Unknown source", "Sumber tak diketahui"),
            kindLabel = t("AI source", "Sumber AI"),
            metaSuffix = t("from metadata hints", "dari petunjuk metadata"),
            items = entry.items,
            cover = entry.cover,
            filters = if (entry.byAction.size < 2) emptyList() else
                listOf(DetailFilter(t("All", "Semua"), entry.items)) +
                    entry.byAction.map { (action, actionItems) ->
                        DetailFilter(aiActionLabel(action), actionItems)
                    },
            emptyTitle = t("No visible files", "Tidak ada berkas yang terlihat"),
            onBack = { selected = null },
            onOpenViewer = onOpen,
        )
    }
}

@Composable
private fun AiGroupCard(
    provider: String?,
    breakdown: String,
    count: Int,
    cover: MediaItem?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth()
            .rippleClip(RoundedCornerShape(Bloom.panelRadius))
            .clickable(role = Role.Button) { onClick() }
            .semantics { this.selected = selected },
        shape = RoundedCornerShape(Bloom.panelRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (cover != null) {
                MediaThumb(cover, Modifier.size(56.dp), contentDescription = null,
                    cornerRadius = 14, sizePx = 168, animateGif = false)
            } else {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    RayaIcon(R.drawable.ic_raya_sparkle_light, null, Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(provider ?: t("Unknown source", "Sumber tak diketahui"),
                    style = MaterialTheme.typography.titleSmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(breakdown,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(count.toString(), style = MaterialTheme.typography.titleMedium)
                Text(t("files", "file"), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun aiActionLabel(action: AiCollectionAction): String = when (action) {
    AiCollectionAction.Generated -> t("Generated", "Dihasilkan")
    AiCollectionAction.Edited -> t("Edited", "Diedit")
    AiCollectionAction.Uncertain -> t("Uncertain", "Tidak pasti")
}
