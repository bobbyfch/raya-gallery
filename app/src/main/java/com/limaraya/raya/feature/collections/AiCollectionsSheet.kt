package com.limaraya.raya.feature.collections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.material3.ListItem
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
import com.limaraya.raya.data.PreparedAiSources
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.launch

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
    var selected by remember(items) { mutableStateOf<AiCollectionGroup?>(null) }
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
    val groups = remember(prepared, items) {
        val state = prepared ?: return@remember emptyList()
        state.sources.mapNotNull { source ->
            state.cached[source.revision]?.group?.let { it to source.item }
        }.groupBy({ it.first }, { it.second }).entries.sortedWith(
            compareBy({ it.key.action.ordinal }, { it.key.provider == null }, { it.key.provider.orEmpty() }),
        )
    }
    val group = groups.firstOrNull { it.key == selected }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CollectionSheetHeader(
                icon = R.drawable.ic_raya_sparkle_light,
                title = t("AI source collections", "Koleksi Sumber AI"),
                subtitle = t("Grouped automatically from metadata hints, on this device",
                    "Dikelompokkan otomatis dari petunjuk metadata, di perangkat ini"),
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
                                "Raya reads metadata and filename hints automatically in the background " +
                                    "to group generated or AI-edited files. Progress shows in the notification bar.",
                                "Raya membaca petunjuk metadata dan nama file secara otomatis di belakang layar " +
                                    "untuk mengelompokkan berkas hasil AI atau yang diedit AI. Progresnya muncul di bilah notifikasi."),
                        )
                        CollectionBenefitRow(
                            R.drawable.ic_raya_shield_check_light,
                            t("Checked on this device", "Dicek di perangkat ini"),
                            t("Metadata and filename hints never leave your phone.",
                                "Petunjuk metadata dan nama file tidak pernah meninggalkan HP kamu."),
                        )
                        CollectionBenefitRow(
                            R.drawable.ic_raya_sparkle_light,
                            t("A hint, not proof", "Petunjuk, bukan bukti"),
                            t("Labels can be missing or wrong. They are not proof of origin.",
                                "Label bisa hilang atau keliru. Label bukan bukti asal berkas."),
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
                                "${p?.processed ?: scanned} of ${p?.total ?: total} files · " +
                                    "progress also shows in the notification bar",
                                "${p?.processed ?: scanned} dari ${p?.total ?: total} file · " +
                                    "progres juga muncul di bilah notifikasi"),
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
                            body = t("No AI metadata was found in the files checked. " +
                                "That does not prove they were made without AI.",
                                "Tidak ada metadata AI pada file yang diperiksa. " +
                                "Itu bukan bukti berkas dibuat tanpa AI."),
                        )
                    }
                    if (groups.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CollectionStatChip(t("${groups.size} sources", "${groups.size} sumber"))
                            CollectionStatChip(t("$scanned of $total files checked",
                                "$scanned dari $total file dicek"))
                        }
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 400.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            items(groups, key = { "${it.key.action}:${it.key.provider.orEmpty()}" }) { entry ->
                                AiGroupCard(
                                    provider = entry.key.provider,
                                    action = entry.key.action,
                                    count = entry.value.size,
                                    cover = entry.value.firstOrNull(),
                                    selected = selected == entry.key,
                                    onClick = { selected = entry.key },
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { selected = null },
                        modifier = Modifier.heightIn(min = Bloom.target),
                        shape = RoundedCornerShape(Bloom.panelRadius),
                    ) { Text(t("All sources", "Semua sumber")) }
                    Column(Modifier.weight(1f)) {
                        Text(group.key.provider ?: t("Unknown source", "Sumber tak diketahui"),
                            style = MaterialTheme.typography.titleMedium, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text("${aiActionLabel(group.key.action)} · " +
                            t("${group.value.size} files", "${group.value.size} file"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 450.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(group.value, key = { it.key }) { item ->
                        ListItem(
                            modifier = Modifier.clickable(role = Role.Button) { onOpen(group.value, item) }
                                .heightIn(min = 64.dp),
                            headlineContent = {
                                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                Text(aiActionLabel(group.key.action), maxLines = 1)
                            },
                            leadingContent = {
                                MediaThumb(item, Modifier.size(52.dp), contentDescription = null,
                                    cornerRadius = 12, sizePx = 156, animateGif = false)
                            },
                        )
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
}

@Composable
private fun AiGroupCard(
    provider: String?,
    action: AiCollectionAction,
    count: Int,
    cover: MediaItem?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth()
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
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(aiActionLabel(action),
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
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
    AiCollectionAction.Generated -> t("Generated", "Dihasilkan AI")
    AiCollectionAction.Edited -> t("Edited", "Diedit dengan AI")
    AiCollectionAction.Uncertain -> t("Uncertain", "Belum pasti")
}
