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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.AiCollectionAction
import com.limaraya.raya.data.AiIndex
import com.limaraya.raya.data.AiCollectionsCache
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.rippleClip
import kotlinx.coroutines.launch

@Composable
fun AiCollectionsSheet(
    vm: RayaViewModel,
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
) {
    AiCollectionsContent(vm, items, onDismiss, onOpen)
}

/**
 * Sumber AI sebagai rak inline di tab Kamu (embedded) atau sheet lama
 * untuk pemulihan state. Isi dan indeksnya sama persis; yang beda
 * hanya wadahnya.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiCollectionsContent(
    vm: RayaViewModel,
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    embedded: Boolean = false,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 0.dp,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    // Indeks ter-cache per revisi label di AiCollectionsCache: membuka
    // sheet sesudah kartu tampil O(1), grup/hitungan tidak dihitung ulang
    // di main thread tiap recomposition/checkpoint.
    var index by remember(items) { mutableStateOf<AiIndex<MediaItem>?>(null) }
    // Kunci sumber terpilih: provider huruf kecil, "" = tak diketahui.
    // The visible index still resets on scope changes; only the group key survives.
    var selected by remember { mutableStateOf<String?>(null) }
    val progress by AutoCollectionsState.aiProgress.collectAsState()
    val status by AutoCollectionsState.aiStatus.collectAsState()
    val aiVersion by AutoCollectionsState.aiVersion.collectAsState()
    // Otomatis di belakang layar: membuka sheet ini cukup, tidak ada
    // tombol pindai manual. Worker yang sama juga jalan berkala dan
    // saat tab Kamu dibuka, progresnya di bilah notifikasi.
    DisposableEffect(Unit) {
        val token = AutoScanBudget.enter(AutoScanPhase.Ai)
        onDispose { AutoScanBudget.leave(token) }
    }
    LaunchedEffect(Unit) { AutoCollections.schedulePeriodic(context) }
    LaunchedEffect(items, aiVersion) {
        index = try { AiCollectionsCache.index(context, items) }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) {
            AutoCollectionsState.aiStatus.value = AutoScanStatus.Failed
            null
        }
    }
    val active = status == AutoScanStatus.Running || progress != null
    val queued = status == AutoScanStatus.Queued
    val paused by AutoCollectionsState.paused.collectAsState()
    LaunchedEffect(Unit) { AutoCollections.isPaused(context) }
    val total = index?.total ?: 0
    val scanned = index?.scanned ?: 0
    val unreadableCount = index?.unreadable ?: 0
    // A completed visible index needs no new scan merely because its tab opened.
    val needsScan = index != null && scanned + unreadableCount < total
    LaunchedEffect(needsScan) {
        if (needsScan) AutoCollections.enqueue(context, AutoScanPhase.Ai)
    }
    // Satu baris per sumber, total gabungan semua aksi; aksi jadi
    // filter di dalam detail, bukan baris dobel di daftar.
    val groups = index?.groups.orEmpty()
    val group = groups.firstOrNull { it.key == selected }
    @Composable
    fun content() {
        Column(
            if (embedded) Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomInset)
            else Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (embedded && index != null && groups.isNotEmpty()) {
                AiSummaryPanel(
                    labelled = index?.labelled ?: 0,
                    sources = groups.size,
                    scanned = scanned,
                    total = total,
                    unreadable = unreadableCount,
                    statusText = when {
                        active -> t("Grouping…", "Mengelompokkan…")
                        queued && !paused -> t("Queued", "Antre")
                        paused -> t("Paused", "Dijeda")
                        status == AutoScanStatus.Failed -> t("Stopped", "Terhenti")
                        else -> null
                    },
                )
            } else if (!embedded) CollectionSheetHeader(
                icon = R.drawable.ic_raya_sparkle_light,
                title = t("AI sources", "Sumber AI"),
                subtitle = t("From metadata hints", "Dari petunjuk metadata"),
                onClose = onDismiss,
            )
            if (group == null) {
                if (index == null) {
                    if (status == AutoScanStatus.Failed) {
                        CollectionPrimaryAction(t("Retry scan", "Coba lagi"),
                            icon = R.drawable.ic_raya_sparkle_light) {
                            AutoCollections.resume(context, AutoScanPhase.Ai)
                            AutoCollectionsState.aiVersion.value++
                        }
                    } else LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(if (status == AutoScanStatus.Failed)
                        t("Could not read the index.", "Indeks tidak bisa dibaca.")
                        else t("Preparing…", "Menyiapkan…"),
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
                    if (groups.isEmpty() && !active && !queued && !paused &&
                        scanned + unreadableCount < total) {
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
                        val p = aiReviewProgress(progress, scanned + unreadableCount, total)
                        CollectionProgressPanel(
                            title = t("Grouping AI sources…", "Mengelompokkan Sumber AI…"),
                            detail = if (p == null) t("Preparing…", "Menyiapkan…") else t(
                                "${p.processed} of ${p.total} files",
                                "${p.processed} dari ${p.total} file"),
                            fraction = p?.let { it.processed.toFloat() / it.total },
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
                    if (!active && !queued && unreadableCount == 0 && scanned > 0 && groups.isEmpty() && scanned >= total) {
                        CollectionEmptyPanel(
                            icon = R.drawable.ic_sparkles_editor,
                            title = t("No AI hints found", "Tidak ada petunjuk AI"),
                            body = t("No AI metadata in the files checked.",
                                "Tidak ada metadata AI pada file yang dicek."),
                        )
                    }
                    if (groups.isNotEmpty()) {
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = if (embedded) 560.dp else 400.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            items(groups, key = { it.key }) { entry ->
                                AiGroupCard(
                                    provider = entry.provider,
                                    breakdown = entry.byAction.entries.joinToString(" · ") {
                                        "${it.value.size} ${aiActionLabel(it.key).replaceFirstChar(Char::lowercase)}"
                                    },
                                    count = entry.total,
                                    cover = entry.cover,
                                    selected = selected == entry.key,
                                    onClick = { selected = entry.key },
                                )
                            }
                        }
                    }
                }
            }
            if (!active && !queued && !paused && group == null && index != null &&
                unreadableCount > 0 && scanned + unreadableCount >= total) {
                CollectionPrimaryAction(
                    text = t("Retry unreadable files", "Coba ulang file yang gagal dibaca"),
                    icon = R.drawable.ic_raya_sparkle_light,
                ) {
                    scope.launch {
                        if (!resetScanCacheForRetry(AutoScanPhase.Ai) { AiCollectionsCache.forgetUnreadable(context) }) return@launch
                        AutoCollectionsState.aiVersion.value++
                        AutoCollections.resume(context, AutoScanPhase.Ai)
                    }
                }
            } else if (!active && !paused && group == null && index != null &&
                (status == AutoScanStatus.Failed || scanned + unreadableCount < total)) {
                // Hanya muncul sesudah dijeda: lanjutkan sekarang, atau
                // biarkan pemicu otomatis berikutnya yang melanjutkannya.
                CollectionPrimaryAction(
                    text = t("Resume now", "Lanjut sekarang"),
                    icon = R.drawable.ic_raya_sparkle_light,
                ) { AutoCollections.resume(context, AutoScanPhase.Ai) }
            }
        }
    }
    if (embedded) {
        Box(Modifier.fillMaxSize().padding(top = topInset)) { content() }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) { content() }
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

/**
 * Panel ringkasan Sumber AI: angka besar yang bicara, progres tipis,
 * status satu kata. Disclaimer cukup sebaris kecil di bawah angka,
 * bukan paragraf pembuka.
 */
@Composable
private fun AiSummaryPanel(
    labelled: Int,
    sources: Int,
    scanned: Int,
    total: Int,
    unreadable: Int,
    statusText: String?,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.primaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        "$labelled",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.onPrimaryContainer,
                    )
                    Text(
                        t("files from $sources AI sources", "file dari $sources sumber AI"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
                if (statusText != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            Modifier.size(8.dp).clip(RoundedCornerShape(50))
                                .background(colors.primary),
                        )
                        Text(
                            statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onPrimaryContainer,
                        )
                    }
                }
            }
            if (total > 0 && scanned < total) {
                LinearProgressIndicator(
                    progress = { scanned.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = colors.primary,
                    trackColor = colors.onPrimaryContainer.copy(alpha = 0.15f),
                )
                Text(
                    t("$scanned of $total checked", "$scanned dari $total dicek") +
                        if (unreadable > 0) t(
                            " · $unreadable unreadable", " · $unreadable tak terbaca") else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onPrimaryContainer.copy(alpha = 0.65f),
                )
            }
            Text(
                t("From on-device metadata hints. Labels can be wrong.",
                    "Dari petunjuk metadata di perangkat. Label bisa keliru."),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onPrimaryContainer.copy(alpha = 0.55f),
            )
        }
    }
}
