package com.limaraya.raya.feature.tools

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.BatchToneClipboard
import com.limaraya.raya.data.DeviceAlbumsStore
import com.limaraya.raya.data.PrivacyReport
import com.limaraya.raya.data.ToolEntry
import com.limaraya.raya.data.scanPrivacy
import com.limaraya.raya.data.t
import com.limaraya.raya.data.toolsGrouped
import com.limaraya.raya.feature.albums.OrganizeFoldersSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.hapticType
import com.limaraya.raya.ui.components.pressScale

@DrawableRes
private fun toolIcon(tool: ToolEntry): Int = when (tool) {
    ToolEntry.Collage -> R.drawable.ic_dashboard
    ToolEntry.Compress -> R.drawable.ic_raya_compress
    ToolEntry.PasteTone -> R.drawable.ic_native_copy
    ToolEntry.Cleanup -> R.drawable.ic_cleaning
    ToolEntry.OrganizeFolders -> R.drawable.ic_native_move
    ToolEntry.PrivacyScan -> R.drawable.ic_verified_user
}

@Composable
fun ToolsScreen(
    vm: RayaViewModel,
    onOpenCollage: () -> Unit,
    onOpenCleanup: () -> Unit,
    visibleItems: List<MediaItem>,
) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val copiedTone by BatchToneClipboard.tone.collectAsStateWithLifecycle()
    var showPrivacy by remember { mutableStateOf(false) }
    var showCompress by remember { mutableStateOf(false) }
    var showOrganizer by remember { mutableStateOf(false) }
    var showPaste by remember { mutableStateOf(false) }
    val hasCopiedTone = copiedTone != null
    LaunchedEffect(hasCopiedTone) {
        if (!hasCopiedTone) showPaste = false
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val columns = if (maxWidth >= 600.dp) 2 else 1
        LazyColumn(
            Modifier.widthIn(max = 900.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            item(key = "tools-title") {
                Text(
                    t("Tools", "Alat"),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            toolsGrouped(hasCopiedTone).forEach { (group, entries) ->
                item(key = "tools-${group.name}") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            group.label,
                            modifier = Modifier.padding(start = 2.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        entries.chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { entry ->
                                    Box(Modifier.weight(1f)) {
                                        ToolTile(
                                            entry = entry,
                                            hapticsEnabled = prefs.settings.haptics,
                                            hapticIntensity = prefs.settings.hapticIntensity,
                                        ) {
                                            when (entry) {
                                                ToolEntry.PrivacyScan -> showPrivacy = true
                                                ToolEntry.Compress -> showCompress = true
                                                ToolEntry.PasteTone -> showPaste = true
                                                ToolEntry.Collage -> onOpenCollage()
                                                ToolEntry.Cleanup -> onOpenCleanup()
                                                ToolEntry.OrganizeFolders -> showOrganizer = true
                                            }
                                        }
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item(key = "tools-bottom") { Spacer(Modifier.size(94.dp)) }
        }
    }

    if (showPaste && hasCopiedTone) {
        BatchToneDialog(onDismiss = { showPaste = false }, onSaved = { vm.reload() })
    }
    if (showCompress) CompressPhotoDialog(item = null, onDismiss = { showCompress = false }, onSaved = { vm.reload() })
    if (showPrivacy) PrivacyDashboardDialog(items = visibleItems, onDismiss = { showPrivacy = false })
    if (showOrganizer) {
        val appContext = LocalContext.current.applicationContext
        val folderStore = remember(appContext) { DeviceAlbumsStore(appContext) }
        val savedFolders by folderStore.folders.collectAsStateWithLifecycle(initialValue = emptyList())
        OrganizeFoldersSheet(
            libraryItems = visibleItems,
            savedFolders = savedFolders,
            onDismiss = { showOrganizer = false },
            onChanged = vm::reload,
        )
    }
}

@Composable
private fun ToolTile(
    entry: ToolEntry,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    onClick: () -> Unit,
) {
    val interaction = remember(entry) { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .pressScale(interaction, pressedScale = 0.985f)
            .clip(shape)
            .background(colors.surfaceContainer)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) {
                if (hapticsEnabled) haptics.performHapticFeedback(hapticType(hapticIntensity, longPress = false))
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            RayaIcon(toolIcon(entry), null, Modifier.size(20.dp), tint = colors.primary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.title, style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        RayaIcon(
            R.drawable.ic_native_chevron_right, contentDescription = null,
            modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDashboardDialog(items: List<MediaItem>, onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val update = remember(items) { MutableStateFlow(0 to items.size) }
    val progress by update.collectAsStateWithLifecycle()
    var report by remember(items) { mutableStateOf<PrivacyReport?>(null) }
    var failed by remember(items) { mutableStateOf(false) }
    LaunchedEffect(items) {
        try {
            report = scanPrivacy(context, items) { done, total -> update.value = done to total }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = true
        }
    }

    val result = report
    val scanning = result == null && !failed
    val close = if (scanning) t("Cancel scan", "Batalkan pindai") else t("Close", "Tutup")
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(t("Privacy scan", "Cek privasi"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) { RayaIcon(R.drawable.ic_close, close, Modifier.size(22.dp)) }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    t("Visible library only. Archive and hidden albums are excluded.",
                        "Hanya galeri yang terlihat. Arsip dan album tersembunyi tidak dipindai."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when {
                    result != null && result.total == 0 -> Text(t("No files to check.", "Belum ada file untuk diperiksa."))
                    result != null -> {
                        Text(
                            t("${result.scanned} of ${result.total} files processed",
                                "${result.scanned} dari ${result.total} file diproses"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrivacyMetric(t("GPS location", "Lokasi GPS"), result.withGps, Modifier.weight(1f))
                            PrivacyMetric(t("AI / C2PA labels", "Label AI / C2PA"), result.withAiLabel, Modifier.weight(1f))
                        }
                        if (result.perAlbum.isNotEmpty()) {
                            Text(t("Albums with traces", "Album dengan jejak"),
                                Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
                            Column {
                                result.perAlbum.forEachIndexed { index, (album, count) ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 9.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(album, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium)
                                        Text(count.toString(), style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                        Text(t("Header check only. Unreadable files may be missed.", "Hanya memeriksa header. File yang tak terbaca bisa terlewat."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    failed -> Text(t("Couldn't finish the scan.", "Pindai gagal diselesaikan."), color = MaterialTheme.colorScheme.error)
                    else -> {
                        val (done, total) = progress
                        if (total > 0) LinearProgressIndicator(
                            progress = { done.toFloat() / total },
                            modifier = Modifier.fillMaxWidth(),
                        ) else LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(t("Checking $done / $total on this device…", "Memeriksa $done / $total di perangkat…"),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyMetric(label: String, count: Int, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
