package com.limaraya.raya.feature.tools
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.TextButton
import com.limaraya.raya.ui.components.NativeIconAction
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem


import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.key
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import com.limaraya.raya.data.ToolGroup
import com.limaraya.raya.data.moveVisibleTool
import com.limaraya.raya.data.scanPrivacy
import com.limaraya.raya.data.OrganizerMediaKey
import com.limaraya.raya.data.t
import com.limaraya.raya.data.inVisibleLibrary
import com.limaraya.raya.data.photoPickerIdentity
import com.limaraya.raya.feature.albums.OrganizeFoldersSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import com.limaraya.raya.ui.components.CenteredGalleryBar
import com.limaraya.raya.ui.components.galleryGlassSource
import com.limaraya.raya.ui.components.galleryBottomInset
import com.limaraya.raya.ui.components.GalleryScrollLayout
import com.limaraya.raya.ui.components.rememberHeaderScrollState
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.hapticType
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.theme.Bloom

@DrawableRes
private fun toolIcon(tool: ToolEntry): Int = when (tool) {
    ToolEntry.Collage -> R.drawable.ic_raya_layout_light
    ToolEntry.Compress -> R.drawable.ic_raya_arrows_in_light
    ToolEntry.PasteTone -> R.drawable.ic_raya_copy_light
    ToolEntry.Cleanup -> R.drawable.ic_raya_broom_light
    ToolEntry.OrganizeFolders -> R.drawable.ic_raya_folder_simple_plus_light
    ToolEntry.PrivacyScan -> R.drawable.ic_raya_shield_check_light
    ToolEntry.BatchRename -> R.drawable.ic_raya_pencil_simple_light
    ToolEntry.LongScreenshot -> R.drawable.ic_raya_stack_light
    ToolEntry.ExtractAudio -> R.drawable.ic_raya_player_volume
    ToolEntry.Redact -> R.drawable.ic_visibility_off
    ToolEntry.Wallpaper -> R.drawable.ic_wallpaper
}

private enum class ToolSort {
    Category, Name, Frequent, Manual;
    val label: String get() = when (this) {
        Category -> t("Category", "Kategori")
        Name -> t("A–Z", "A–Z")
        Frequent -> t("Most used", "Sering dipakai")
        Manual -> t("Manual", "Manual")
    }
}

@Composable
fun ToolsScreen(
    vm: RayaViewModel,
    onOpenCollage: () -> Unit,
    onOpenCleanup: () -> Unit,
    visibleItems: List<MediaItem>,
    bottomDockVisible: Boolean = true,
) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val copiedTone by BatchToneClipboard.tone.collectAsStateWithLifecycle()
    var showRename by remember { mutableStateOf(false) }
    var showLongScreenshot by remember { mutableStateOf(false) }
    var showExtractAudio by remember { mutableStateOf(false) }
    var showRedact by remember { mutableStateOf(false) }
    var showWallpaper by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showCompress by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(false) }
    var organizerSeed by remember { mutableStateOf<Set<OrganizerMediaKey>?>(null) }
    var showPaste by remember { mutableStateOf(false) }
    val hasCopiedTone = copiedTone != null
    LaunchedEffect(hasCopiedTone) {
        if (!hasCopiedTone) showPaste = false
    }

    val context = LocalContext.current.applicationContext
    val toolsPrefs = remember(context) { context.getSharedPreferences("raya_tools_layout", 0) }
    var pinned by remember { mutableStateOf(toolsPrefs.getStringSet("pins", emptySet()).orEmpty().toSet()) }
    var customOrder by remember {
        mutableStateOf((toolsPrefs.getString("order", "").orEmpty().split(',').mapNotNull { key ->
            ToolEntry.entries.firstOrNull { it.name == key }
        } + ToolEntry.entries).distinct())
    }
    var sort by remember { mutableStateOf(ToolSort.entries.firstOrNull { it.name == toolsPrefs.getString("sort", null) } ?: ToolSort.Category) }
    var sortMenu by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf<ToolEntry?>(null) }
    var useCounts by remember { mutableStateOf(ToolEntry.entries.associateWith { toolsPrefs.getInt("use_${it.name}", 0) }) }
    val entries = remember(hasCopiedTone, pinned, customOrder, sort, useCounts, prefs.settings.language) {
        val visible = customOrder.filter { it != ToolEntry.PasteTone || hasCopiedTone }
        val sorted = when (sort) {
            ToolSort.Category -> visible.sortedWith(compareBy({ it.group.ordinal }, { it.ordinal }))
            ToolSort.Name -> visible.sortedBy { it.title.lowercase() }
            ToolSort.Frequent -> visible.sortedWith(compareByDescending<ToolEntry> { useCounts[it] ?: 0 }.thenBy { it.ordinal })
            ToolSort.Manual -> visible
        }
        sorted.sortedByDescending { it.name in pinned }
    }
    val pinnedTools = remember(entries, pinned) { entries.takeWhile { it.name in pinned } }
    val otherTools = remember(entries, pinnedTools) { entries.drop(pinnedTools.size) }
    fun openTool(entry: ToolEntry) {
        val count = ((useCounts[entry] ?: 0) + 1).coerceAtMost(100000)
        useCounts = useCounts + (entry to count)
        toolsPrefs.edit().putInt("use_${entry.name}", count).apply()
        when (entry) {
            ToolEntry.PrivacyScan -> showPrivacy = true
            ToolEntry.Compress -> showCompress = true
            ToolEntry.PasteTone -> showPaste = true
            ToolEntry.Collage -> onOpenCollage()
            ToolEntry.Cleanup -> onOpenCleanup()
            ToolEntry.OrganizeFolders -> showSuggestions = true
            ToolEntry.BatchRename -> showRename = true
            ToolEntry.LongScreenshot -> showLongScreenshot = true
            ToolEntry.ExtractAudio -> showExtractAudio = true
            ToolEntry.Redact -> showRedact = true
            ToolEntry.Wallpaper -> showWallpaper = true
        }
    }
    GalleryScrollLayout(
        state = rememberHeaderScrollState(),
        forceVisible = true,
        header = {
        CenteredGalleryBar(
            highContrast = prefs.settings.highContrast,
            start = {
                Box {
                    NativeIconAction(R.drawable.ic_raya_sort_ascending_light, t("Sort tools", "Urutkan alat"), onClick = { sortMenu = true })
                    RayaDropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        ToolSort.entries.forEach { option ->
                            RayaDropdownMenuItem(text = { Text(option.label) },
                                trailingIcon = if (option == sort) {
                                    { RayaIcon(R.drawable.ic_raya_check_regular, t("Selected", "Terpilih")) }
                                } else null,
                                onClick = {
                                    sort = option; sortMenu = false
                                    toolsPrefs.edit().putString("sort", option.name).apply()
                                })
                        }
                    }
                }
            },
        ) {
            Text(t("Tools", "Alat"), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        },
        body = { glassInset ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(Modifier.widthIn(max = 960.dp).fillMaxSize()) {
            val fontScale = LocalDensity.current.fontScale * prefs.settings.fontScale
            val columns = toolGridColumns(maxWidth.value, fontScale)
            val cellWidth = (maxWidth.value - 32f - (columns - 1) * Bloom.step.value) / columns
            val horizontalTiles = columns == 1 || cellWidth >= 210f * fontScale.coerceAtLeast(1f)
            val tileFor: @Composable (ToolEntry, Modifier) -> Unit = { entry, modifier ->
                ToolTile(entry, prefs.settings.haptics, prefs.settings.hapticIntensity,
                    pinned = entry.name in pinned, onManage = { manage = entry },
                    onClick = { openTool(entry) }, modifier = modifier, horizontalTile = horizontalTiles)
            }
            // A bounded tool catalogue: lazy rows measure each card's content at the available
            // width, then give all cells in that row the tallest cell's height.
            // This keeps localized labels readable without padding phantom title lines.
            LazyColumn(
                modifier = Modifier.fillMaxSize().galleryGlassSource(),
                contentPadding = PaddingValues(start = Bloom.gutter, top = Bloom.step + glassInset, end = Bloom.gutter, bottom = galleryBottomInset(bottomDockVisible, prefs.settings.largeTouchTargets, prefs.settings.bottomBarLabels)),
                verticalArrangement = Arrangement.spacedBy(Bloom.step),
            ) {
                if (pinnedTools.isNotEmpty()) {
                    item(key = "group:pinned", contentType = "heading") {
                        ToolGroupHeading(t("Pinned", "Disematkan"))
                    }
                    toolRows(pinnedTools, columns, tileFor)
                }
                if (sort == ToolSort.Category) {
                    ToolGroup.entries.forEach { group ->
                        val tools = otherTools.filter { it.group == group }
                        if (tools.isNotEmpty()) {
                            item(key = "group:${group.name}", contentType = "heading") {
                                ToolGroupHeading(group.label)
                            }
                            toolRows(tools, columns, tileFor)
                        }
                    }
                } else {
                    if (pinnedTools.isNotEmpty() && otherTools.isNotEmpty()) {
                        item(key = "group:other", contentType = "heading") {
                            ToolGroupHeading(t("Other tools", "Alat lain"))
                        }
                    }
                    toolRows(otherTools, columns, tileFor)
                }
            }
        }
        }
        },
    )

    manage?.let { entry ->
        // Begin manual ordering from the order users actually see, not the
        // stale saved manual order behind the A–Z/category/frequency sort.
        val peerGroup = entries.filter { (it.name in pinned) == (entry.name in pinned) }
        val place = peerGroup.indexOf(entry)
        fun move(offset: Int) {
            if (peerGroup.getOrNull(place + offset) == null) return
            customOrder = moveVisibleTool(entries, customOrder, pinned, entry, offset)
            sort = ToolSort.Manual
            toolsPrefs.edit().putString("sort", sort.name)
                .putString("order", customOrder.joinToString(",") { tool -> tool.name }).apply()
        }
        AlertDialog(
            onDismissRequest = { manage = null },
            title = { Text(entry.title) },
            text = {
                Column {
                    TextButton(onClick = {
                        pinned = if (entry.name in pinned) pinned - entry.name else pinned + entry.name
                        toolsPrefs.edit().putStringSet("pins", pinned).apply()
                        manage = null
                    }) { Text(if (entry.name in pinned) t("Unpin", "Lepas pin") else t("Pin to top", "Sematkan di atas")) }
                    TextButton(enabled = place > 0, onClick = { move(-1) }) { Text(t("Move earlier", "Majukan")) }
                    TextButton(enabled = place >= 0 && place < peerGroup.lastIndex, onClick = { move(1) }) { Text(t("Move later", "Mundurkan")) }
                }
            },
            confirmButton = { TextButton(onClick = { manage = null }) { Text(t("Done", "Selesai")) } },
        )
    }

    if (showPaste && hasCopiedTone) {
        BatchToneDialog(onDismiss = { showPaste = false }, onSaved = { vm.reload() })
    }
    if (showCompress) CompressMediaDialog(onDismiss = { showCompress = false }, onSaved = { vm.reload() })
    if (showRename) BatchRenameDialog(vm, visibleItems, onDismiss = { showRename = false })
    if (showLongScreenshot) LongScreenshotDialog(items = visibleItems, onDismiss = { showLongScreenshot = false }, onSaved = { vm.reload() })
    if (showExtractAudio) ExtractAudioDialog(onDismiss = { showExtractAudio = false })
    if (showRedact) RedactDialog(items = visibleItems, onDismiss = { showRedact = false }, onSaved = { vm.reload() })
    if (showWallpaper) WallpaperSuggestionSheet(
        items = visibleItems, favorites = prefs.favorites,
        isSourceCurrent = { item ->
            val current = vm.prefs.value
            vm.items.value.any { candidate ->
                candidate.photoPickerIdentity() == item.photoPickerIdentity() &&
                    inVisibleLibrary(candidate.key, candidate.bucketId, candidate.trashed, current.hiddenBuckets, current.archived)
            }
        },
        onDismiss = { showWallpaper = false },
    )
    if (showPrivacy) PrivacyDashboardDialog(items = visibleItems, onDismiss = { showPrivacy = false })
    if (showSuggestions) SmartReorganizeSheet(
        libraryItems = visibleItems,
        onDismiss = { showSuggestions = false },
        onPhysicalOrganize = { seed ->
            showSuggestions = false
            organizerSeed = seed
        },
    )
    organizerSeed?.let { seed ->
        val appContext = LocalContext.current.applicationContext
        val folderStore = remember(appContext) { DeviceAlbumsStore(appContext) }
        val savedFolders by folderStore.folders.collectAsStateWithLifecycle(initialValue = emptyList())
        OrganizeFoldersSheet(
            libraryItems = visibleItems,
            savedFolders = savedFolders,
            onDismiss = { organizerSeed = null },
            initialMedia = seed,
            onChanged = vm::reload,
        )
    }
}

/** Preserve two columns at ordinary phone sizes; never force narrow text cells. */
internal fun toolGridColumns(widthDp: Float, fontScale: Float): Int {
    val width = widthDp.coerceAtMost(960f)
    val scale = fontScale.coerceAtLeast(1f)
    // Mobile remains two-up. Expanded windows gain columns, but only if each
    // cell can still carry the actual scaled label and description.
    val expanded = width >= 600f
    val minCell = if (expanded) 212f * scale else 134f * scale
    val maxColumns = if (expanded) 4 else 2
    return (maxColumns downTo 2).firstOrNull { count ->
        (width - 32f - (count - 1) * 8f) / count >= minCell
    } ?: if (expanded && (width - 40f) / 2f >= 134f * scale) 2 else 1
}

/** Keep ordering and grouping intact; an incomplete row has empty, inert cells. */
internal fun toolGridRows(entries: List<ToolEntry>, columns: Int): List<List<ToolEntry>> =
    entries.chunked(columns.coerceAtLeast(1))

private fun LazyListScope.toolRows(
    entries: List<ToolEntry>,
    columns: Int,
    tileFor: @Composable (ToolEntry, Modifier) -> Unit,
) {
    items(toolGridRows(entries, columns), key = { row -> "tool-row:" + row.joinToString(",") { it.name } },
        contentType = { "tool-row" }) { row ->
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Bloom.step),
        ) {
            row.forEach { entry ->
                key(entry) { tileFor(entry, Modifier.weight(1f).fillMaxHeight()) }
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun ToolGroupHeading(label: String) {
    Text(
        label, Modifier.padding(top = Bloom.fine).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolTile(
    entry: ToolEntry,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    pinned: Boolean,
    onManage: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalTile: Boolean = false,
) {
    val interaction = remember(entry) { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Bloom.panelRadius)
    val tile = modifier.fillMaxWidth().heightIn(min = if (horizontalTile) 64.dp else 84.dp)
        .pressScale(interaction, pressedScale = 0.985f)
        .clip(shape)
        .background(colors.surfaceContainer)
        .semantics(mergeDescendants = true) {
            if (pinned) stateDescription = t("Pinned", "Disematkan")
        }
        .combinedClickable(
            interactionSource = interaction, indication = ripple(), role = Role.Button,
            onLongClickLabel = t("Manage tool", "Atur alat"),
            onLongClick = onManage,
            onClick = {
                if (hapticsEnabled) haptics.performHapticFeedback(hapticType(hapticIntensity, longPress = false))
                onClick()
            },
        )
        .padding(Bloom.compactGutter)
    val icon: @Composable () -> Unit = {
        RayaIcon(toolIcon(entry), null, Modifier.size(Bloom.icon), tint = colors.primary)
    }
    val pin: @Composable () -> Unit = {
        if (pinned) RayaIcon(R.drawable.ic_raya_push_pin_fill, null,
            Modifier.size(15.dp), tint = colors.primary)
    }
    val copy: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.title, style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(entry.description, style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant)
        }
    }
    if (horizontalTile) {
        Row(tile, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Bloom.step)) {
            icon()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { copy() }
            pin()
        }
    } else {
        Column(tile, verticalArrangement = Arrangement.spacedBy(Bloom.fine)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) { icon(); pin() }
            copy()
        }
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
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(t("Privacy scan", "Cek privasi"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) { RayaIcon(R.drawable.ic_raya_x_regular, close, Modifier.size(22.dp)) }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 520.dp).clipToBounds().verticalScroll(rememberScrollState()),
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
                            t("${result.readable} of ${result.total} file headers read",
                                "${result.readable} dari ${result.total} header file terbaca"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (result.unreadable > 0) Text(
                            t("${result.unreadable} file headers unavailable. These were not checked.",
                                "${result.unreadable} header file tidak terbaca. File ini belum terperiksa."),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                        )
                        if (result.readable > 0) {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val sideBySide = maxWidth >= 280.dp && LocalDensity.current.fontScale <= 1.3f
                                if (sideBySide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrivacyMetric(t("GPS traces", "Jejak GPS"), result.withGps, Modifier.weight(1f))
                                    PrivacyMetric(t("AI / C2PA labels", "Label AI / C2PA"), result.withAiLabel, Modifier.weight(1f))
                                } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PrivacyMetric(t("GPS traces", "Jejak GPS"), result.withGps, Modifier.fillMaxWidth())
                                    PrivacyMetric(t("AI / C2PA labels", "Label AI / C2PA"), result.withAiLabel, Modifier.fillMaxWidth())
                                }
                            }
                        } else {
                            Text(t("No file could be inspected. Check media access and retry.",
                                "Tidak ada file yang dapat diperiksa. Cek akses media dan coba lagi."),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Text(t(
                            "Header check only: no detection does not guarantee that metadata is absent.",
                            "Hanya memeriksa header: tidak ada temuan bukan jaminan metadata tidak ada.",
                        ), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (result.withGps > 0 || result.withAiLabel > 0) Text(
                            t(
                                "To clean copies, select photos → More → Remove metadata. For sharing, choose Safe or Void.",
                                "Pilih foto → Lainnya → Bersihkan metadata. Untuk berbagi, pilih Aman atau Void.",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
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
