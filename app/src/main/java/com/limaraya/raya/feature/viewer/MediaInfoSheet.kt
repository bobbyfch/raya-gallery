package com.limaraya.raya.feature.viewer

import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaInfo
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MediaOps
import com.limaraya.raya.data.OrganizeStore
import com.limaraya.raya.data.PhotoVersion
import com.limaraya.raya.data.PhotoVersionOperation
import com.limaraya.raya.data.PhotoVersions
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.fullDateLabel
import com.limaraya.raya.data.inVisibleLibrary
import com.limaraya.raya.data.mediaProvenanceEvidence
import com.limaraya.raya.data.AiMediaAction
import com.limaraya.raya.data.mediaProvenanceTitle
import com.limaraya.raya.data.mediaInfoEdits
import com.limaraya.raya.data.parseCaptureDateEstimate
import com.limaraya.raya.data.localContextIdentity
import com.limaraya.raya.data.forMedia
import com.limaraya.raya.data.mediaInfoSummary
import com.limaraya.raya.data.readMediaInfo
import com.limaraya.raya.data.RelatedMomentReason
import com.limaraya.raya.data.RelatedMomentMatch
import com.limaraya.raya.data.RelatedCollectionLookup
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.collectionMediaRef
import com.limaraya.raya.data.isRelatedMomentVisible
import com.limaraya.raya.data.rankRelatedMoments
import com.limaraya.raya.data.relatedMomentFact
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.AiBrandMark
import com.limaraya.raya.ui.components.ChromeCircleButton
import com.limaraya.raya.ui.components.NativeActionRow
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.TraceBadge
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private enum class FileInfoAction { Rename, MoveCopy, Today }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun InfoSheet(
    vm: RayaViewModel,
    item: MediaItem,
    confirmedMotionPhoto: Boolean = false,
    confirmedUltraHdr: Boolean = false,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onEdit: (() -> Unit)?,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
    onOpenRelated: ((List<MediaItem>, MediaItem) -> Unit)? = null,
    onShowInTimeline: ((MediaItem) -> Unit)? = null,
) {
    val context = LocalContext.current
    val largeText = LocalDensity.current.fontScale > 1.45f
    val reviewingWidgetScope = com.limaraya.raya.ui.components.LocalMediaScopeReview.current
    var showPhotoWidget by remember(item.key) { mutableStateOf(false) }
    var showWallpaper by remember(item.key) { mutableStateOf(false) }
    LaunchedEffect(reviewingWidgetScope) { if (reviewingWidgetScope) showPhotoWidget = false }
    val scope = rememberCoroutineScope()
    val store = remember(context.applicationContext) { OrganizeStore(context.applicationContext) }
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val metaMap by vm.itemMeta.collectAsStateWithLifecycle()
    val contextIdentity = item.localContextIdentity()
    val reported = metaMap[item.key]?.forMedia(item) ?: ItemMeta()
    var committed by remember(item.key, contextIdentity) { mutableStateOf<ItemMeta?>(null) }
    val saved = committed ?: reported
    LaunchedEffect(reported, committed) {
        if (reported == committed) committed = null
    }
    var tagsText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var noteText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var rating by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<Int?>(null) }
    var estimateYearText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var estimateMonthText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var placeText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var peopleText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var pendingTag by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf("") }
    var pendingPerson by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf("") }
    val visibleTags = tagsText ?: saved.tags.joinToString(", ")
    val visibleNote = noteText ?: saved.caption
    val visibleRating = rating ?: saved.rating
    val visibleYear = estimateYearText ?: saved.captureEstimate?.year?.toString().orEmpty()
    val visibleMonth = estimateMonthText ?: saved.captureEstimate?.month?.toString().orEmpty()
    val visiblePlace = placeText ?: saved.placeLabel
    val visiblePeople = peopleText ?: saved.people.joinToString(", ")
    var tagsEditBaseline by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) {
        mutableStateOf<String?>(null)
    }
    var peopleEditBaseline by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) {
        mutableStateOf<String?>(null)
    }
    val estimate = remember(visibleYear, visibleMonth) { parseCaptureDateEstimate(visibleYear, visibleMonth) }
    val estimateValid = (visibleYear.isBlank() && visibleMonth.isBlank()) || estimate != null
    val draft = remember(visibleTags, pendingTag, visibleNote, visibleRating, estimate, visiblePlace, visiblePeople, pendingPerson) {
        mediaInfoEdits(inspectorLabelText(visibleTags, pendingTag), visibleRating, visibleNote, estimate,
            visiblePlace, inspectorLabelText(visiblePeople, pendingPerson, ignoreCase = true))
    }
    val dirty = !estimateValid || draft.asItemMeta().copy(contextIdentity = saved.contextIdentity) != saved
    var saving by remember(item.key) { mutableStateOf(false) }
    var status by remember(item.key) { mutableStateOf<String?>(null) }
    var actionsOpen by remember(item.key) { mutableStateOf(false) }
    var action by remember(item.key) { mutableStateOf<FileInfoAction?>(null) }
    var afterDiscard by remember(item.key) { mutableStateOf<(() -> Unit)?>(null) }
    var organizing by rememberSaveable(item.key) { mutableStateOf(false) }
    var editingStory by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf(false) }
    var detailsOpen by rememberSaveable(item.key) { mutableStateOf(false) }
    var privacyOpen by rememberSaveable(item.key) { mutableStateOf(false) }
    var info by remember(item.key, item.sizeBytes, item.name, item.sortTimeMs) { mutableStateOf<MediaInfo?>(null) }
    LaunchedEffect(item.key, item.sizeBytes, item.name, item.sortTimeMs) {
        info = readMediaInfo(context, item)
    }

    fun leave(next: () -> Unit) {
        if (saving) return
        if (dirty) afterDiscard = next else next()
    }

    val canHide by rememberUpdatedState {
        when {
            saving -> false
            dirty -> { afterDiscard = onDismiss; false }
            else -> true
        }
    }
    val confirmState = remember { { next: SheetValue -> next != SheetValue.Hidden || canHide() } }
    // A half-height peek on short phones or landscape leaves only the
    // filename/actions visible. Open the entire scrollable inspector there.
    val shortViewport = LocalConfiguration.current.screenHeightDp < 650
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = shortViewport || largeText, confirmValueChange = confirmState,
    )
    fun saveDraft() {
        if (saving || !estimateValid || !dirty) return
        saving = true
        scope.launch {
            try {
                val live = vm.items.value.firstOrNull { it.key == item.key }
                if (live == null || live.trashed || live.localContextIdentity() != contextIdentity) {
                    status = t("Media access changed. Try again.", "Akses media berubah. Coba lagi.")
                    return@launch
                }
                val baseline = saved.copy(
                    tags = tagsEditBaseline?.takeIf { tagsText != null || pendingTag.isNotBlank() }
                        ?.let { inspectorLabels(it).toSet() } ?: saved.tags,
                    people = peopleEditBaseline?.takeIf { peopleText != null || pendingPerson.isNotBlank() }
                        ?.let { inspectorLabels(it, ignoreCase = true).toSet() } ?: saved.people,
                )
                val next = store.applyInfoEdits(item.key, baseline, draft.asItemMeta(), contextIdentity)
                committed = next
                status = t("Saved", "Tersimpan")
                editingStory = false
                tagsText = null; noteText = null; rating = null
                estimateYearText = null; estimateMonthText = null
                placeText = null; peopleText = null
                pendingTag = ""; pendingPerson = ""
                tagsEditBaseline = null; peopleEditBaseline = null
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                status = t("Couldn't save. Try again.", "Gagal menyimpan. Coba lagi.")
            } finally {
                saving = false
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = { leave(onDismiss) },
        sheetState = sheetState,
        sheetMaxWidth = 560.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(Modifier.fillMaxWidth().imePadding()) {
          Column(
            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Reserve a separate action row at narrow widths or large font scales.
            // Keeping 96dp of controls beside the date left only 84dp for text.
            val compactHeader = LocalConfiguration.current.screenWidthDp < 420 || largeText
            val headerActions: @Composable () -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (!item.trashed) Box {
                        ChromeCircleButton(
                            icon = R.drawable.ic_raya_dots_three_light,
                            contentDescription = t("File options", "Opsi file"),
                            onClick = { actionsOpen = true },
                            enabled = !saving,
                        )
                        RayaDropdownMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }) {
                            FileMenuItem(R.drawable.ic_native_copy, t("Copy file name", "Salin nama berkas")) {
                                actionsOpen = false
                                runCatching {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText(t("File name", "Nama berkas"), item.name))
                                }.onSuccess {
                                    status = t("File name copied", "Nama berkas disalin")
                                }.onFailure {
                                    status = t("Couldn't copy the name.", "Nama tidak dapat disalin.")
                                }
                            }
                            FileMenuItem(R.drawable.ic_share, t("Share", "Bagikan")) {
                                actionsOpen = false; leave(onShare)
                            }
                            onEdit?.let { edit ->
                                FileMenuItem(R.drawable.ic_native_edit, t("Edit", "Edit")) {
                                    actionsOpen = false; leave(edit)
                                }
                            }
                            if (item.id >= 0) {
                                HorizontalDivider()
                                FileMenuItem(R.drawable.ic_native_edit, t("Rename", "Ganti nama")) {
                                    actionsOpen = false; leave { action = FileInfoAction.Rename }
                                }
                                FileMenuItem(R.drawable.ic_photo_album, t("Move or copy", "Pindah atau salin")) {
                                    actionsOpen = false; leave { action = FileInfoAction.MoveCopy }
                                }
                                FileMenuItem(R.drawable.ic_native_calendar, t("Set date to today", "Ubah tanggal ke hari ini")) {
                                    actionsOpen = false; leave { action = FileInfoAction.Today }
                                }
                                HorizontalDivider()
                                FileMenuItem(R.drawable.ic_archive, if (item.key in prefs.archived)
                                    t("Unarchive", "Keluarkan dari arsip") else t("Archive", "Arsipkan")) {
                                    actionsOpen = false; leave { onToggleArchive() }
                                }
                                FileMenuItem(R.drawable.ic_delete, t("Move to trash", "Pindah ke sampah"), destructive = true) {
                                    actionsOpen = false; leave(onDelete)
                                }
                            }
                        }
                    }
                    ChromeCircleButton(
                        icon = R.drawable.ic_raya_x_regular,
                        contentDescription = t("Close", "Tutup"),
                        onClick = { leave(onDismiss) },
                        enabled = !saving,
                    )
                }
            }
            if (compactHeader) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                headerActions()
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!reviewingWidgetScope && !largeText) MediaThumb(
                    item, Modifier.size(68.dp), contentDescription = null, cornerRadius = 16,
                    showDurationBadge = false, animateGif = false,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (item.sortTimeMs > 0L) Text(
                        fullDateLabel(if (item.dateTakenMs > 0L) item.dateTakenMs else item.sortTimeMs),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        (if (item.dateTakenMs > 0L) t("Captured", "Diambil") else t("Added", "Ditambahkan")) +
                            " · " + item.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                    if (item.id >= 0 && !item.trashed) {
                        val contextLabel = listOfNotNull(
                            saved.captureEstimate?.let { t("Estimated", "Perkiraan") + " · " + it.label },
                            saved.placeLabel.takeIf { it.isNotBlank() }?.let { t("Place", "Tempat") + " · " + it },
                        ).joinToString("  /  ")
                        if (contextLabel.isNotBlank()) Text(
                            contextLabel, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val technical = mediaInfoSummary(
                        item.sizeBytes.takeIf { it > 0 }?.let(::formatSize),
                        item.width, item.height,
                        item.mimeType.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                            ?.substringAfter('/')?.substringBefore(';')?.uppercase()
                            ?: item.formatExt,
                        if (item.isVideo && item.durationMs > 0) formatDuration(item.durationMs) else null,
                    )
                    if (technical.isNotBlank()) Text(
                        technical, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    info?.camera?.takeIf(String::isNotBlank)?.let { camera ->
                        Text(camera, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // Evidence comes from the viewer’s actual local probe, not an extension guess.
                    val supported = listOfNotNull(
                        item.rawFormat?.let { "$it · RAW" },
                        t("Motion photo", "Foto bergerak").takeIf { confirmedMotionPhoto },
                        "Ultra HDR".takeIf { confirmedUltraHdr },
                        t("Other app needed", "Perlu aplikasi lain").takeIf { item.needsExternalDecoder },
                    )
                    if (item.id < 0) Text(t("External file · read only", "Berkas eksternal · hanya baca"),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (supported.isNotEmpty()) Text(
                        supported.joinToString(" · "), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (!compactHeader) headerActions()

            }

            val showMomentAction = onShowInTimeline != null && item.isRelatedMomentVisible(prefs.hiddenBuckets, prefs.archived)
            val showImageActions = !reviewingWidgetScope && item.isRelatedMomentVisible(prefs.hiddenBuckets, prefs.archived) &&
                item.id >= 0 && !item.isVideo && !item.isAnimated && !item.needsExternalDecoder && item.rawFormat == null &&
                item.mimeType.startsWith("image/")
            if (showMomentAction || showImageActions) {
              FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (onShowInTimeline != null && showMomentAction) {
                InspectorQuickAction(R.drawable.ic_native_calendar, t("Moments", "Momen"),
                    t("Show in Moments", "Lihat di Momen"), enabled = !saving) {
                    leave {
                        val livePrefs = vm.prefs.value
                        val live = vm.items.value.firstOrNull { it.key == item.key }
                        if (live != null && live == item && live.isRelatedMomentVisible(livePrefs.hiddenBuckets, livePrefs.archived)) {
                            onShowInTimeline(live)
                        } else status = t("Photo is no longer available.", "Media tidak lagi tersedia.")
                    }
                }
            }

            if (showImageActions) {
                fun sourceCurrent(): Boolean {
                    val p = vm.prefs.value
                    return !reviewingWidgetScope && vm.items.value.any {
                        it == item && it.isRelatedMomentVisible(p.hiddenBuckets, p.archived)
                    }
                }
                InspectorQuickAction(R.drawable.ic_raya_squares_four_light, t("Widget", "Widget"),
                    t("Home screen photo widget", "Widget foto layar utama"), enabled = !saving) {
                    if (sourceCurrent()) showPhotoWidget = true
                }
                InspectorQuickAction(R.drawable.ic_wallpaper, t("Wallpaper", "Wallpaper"),
                    t("Home, lock, or both", "Layar utama, kunci, atau keduanya"), enabled = !saving) {
                    if (sourceCurrent()) showWallpaper = true
                }
                if (showWallpaper) com.limaraya.raya.ui.components.WallpaperDestinationDialog(
                    uri = item.uri,
                    onDismiss = { showWallpaper = false },
                    onDestination = { destination, zoom, panX, panY ->
                        showWallpaper = false
                        if (sourceCurrent()) scope.launch {
                            val ok = com.limaraya.raya.ui.components.setWallpaperDirect(
                                context, item.uri, destination, zoom, panX, panY,
                            )
                            status = if (ok) t("Wallpaper set", "Wallpaper terpasang")
                            else t("Could not set wallpaper on this device", "Wallpaper tidak bisa dipasang di perangkat ini")
                        }
                    },
                    onSystemPicker = {
                        showWallpaper = false
                        if (sourceCurrent() &&
                            !com.limaraya.raya.ui.components.launchWallpaperCrop(context, item.uri)) {
                            status = t("Wallpaper picker is unavailable on this device.", "Pemilih wallpaper tidak tersedia di perangkat ini.")
                        }
                    },
                )
                if (showPhotoWidget) com.limaraya.raya.feature.shortcuts.PhotoWidgetDialog(
                    item = item, onDismiss = { showPhotoWidget = false }, isSourceCurrent = ::sourceCurrent,
                )
            }
              }
            }

            val exif = info
            if (exif == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(t("Reading file info…", "Membaca info file…"), style = MaterialTheme.typography.bodySmall)
                }
            } else {
                val provenance = exif.aiProvenance
                if (provenance != null) {
                    Surface(shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (provenance.action != AiMediaAction.Credentials) AiBrandMark()
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(mediaProvenanceTitle(provenance), style = MaterialTheme.typography.titleSmall)
                            provenance.model?.let { model ->
                                Text(model, style = MaterialTheme.typography.bodySmall)
                            }
                            if (provenance.provider == null) provenance.softwareHint?.let { appName ->
                                Text(t("App: $appName", "Aplikasi: $appName"), style = MaterialTheme.typography.bodySmall)
                            }
                            Text(mediaProvenanceEvidence(provenance), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    }
                }
                InfoDisclosure(
                    t("Source & privacy", "Sumber dan privasi"),
                    R.drawable.ic_shield, privacyOpen, { privacyOpen = !privacyOpen },
                    summary = if (privacyOpen) null else if (!exif.sourceHeaderReadable) t("File info unavailable", "Info file tidak terbaca")
                        else if (exif.traces.isEmpty() && provenance == null && exif.editAttribution == null) t("Unknown source", "Sumber belum diketahui")
                        else t("Source clues found", "Ada petunjuk sumber"),
                ) {
                    exif.editAttribution?.let { declared ->
                        fun names(values: List<String>) = values.distinct().joinToString(" · ")
                        if (declared.createdBy.isNotEmpty()) InfoField(t("Created with", "Dibuat dengan"), names(declared.createdBy))
                        val editors = declared.editedHistory.ifEmpty { listOfNotNull(declared.editedBy) }
                        if (editors.isNotEmpty()) InfoField(t("Edited with", "Diedit dengan"), names(editors))
                        if (declared.processedBy.isNotEmpty()) InfoField(t("Processed with", "Diolah dengan"), names(declared.processedBy))
                        if (declared.savedBy.isNotEmpty()) InfoField(t("Saved with", "Disimpan dengan"), names(declared.savedBy))
                        val other = declared.software.filterNot { it in declared.createdBy + editors + declared.processedBy + declared.savedBy }
                        if (other.isNotEmpty()) InfoField(t("App recorded in file", "Aplikasi tercatat"), names(other))
                        val container = declared.containerTools.filterNot { it in declared.software }
                        if (container.isNotEmpty()) InfoField(t("Export / file tools", "Aplikasi ekspor / file"), names(container))
                    }
                    val traces = if (provenance == null) exif.traces else exif.traces.filterNot {
                        it.label.startsWith("AI", ignoreCase = true) ||
                            it.label.startsWith("Label AI", ignoreCase = true)
                    }
                    traces.forEach { TraceBadge(it, Modifier.fillMaxWidth()) }
                    if (traces.isEmpty() && provenance == null && exif.editAttribution == null) Text(
                        if (exif.sourceHeaderReadable) t("No source clues found. The origin is still unknown.",
                            "Tidak ada petunjuk sumber. Asalnya belum diketahui.")
                        else t("Couldn't read the file details.", "Info file tidak bisa dibaca."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(t("Labels come from file information, not visual appearance.",
                        "Label berdasarkan info file, bukan tampilan foto."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (item.id >= 0 && !item.trashed) {
                val storySummary = saved.caption.takeIf(String::isNotBlank)
                    ?: listOfNotNull(
                        saved.tags.takeIf { it.isNotEmpty() }?.let { t("${it.size} tags", "${it.size} tag") },
                        saved.people.takeIf { it.isNotEmpty() }?.let { t("${it.size} names", "${it.size} nama") },
                        saved.rating.takeIf { it > 0 }?.let { "$it/5" },
                        saved.placeLabel.takeIf { it.isNotBlank() },
                        saved.captureEstimate?.year?.toString(),
                    ).joinToString(" · ").ifBlank { t("Add a note or details", "Tambah catatan atau keterangan") }
                InfoDisclosure(if (item.isVideo) t("Video story", "Cerita video") else t("Photo story", "Cerita foto"), R.drawable.ic_raya_notebook_light,
                    organizing, {
                        organizing = !organizing
                        if (organizing) scope.launch { sheetState.expand() }
                        else if (!dirty && !saving) editingStory = false
                    }, summary = if (organizing) null else storySummary,
                ) {
                    if (!editingStory && !dirty && !saving) {
                        if (saved.caption.isNotBlank()) Text(saved.caption, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        if (saved.tags.isNotEmpty()) InfoField(t("Tags", "Tag"), saved.tags.take(4).joinToString(" · ") + if (saved.tags.size > 4) " +${saved.tags.size - 4}" else "")
                        if (saved.people.isNotEmpty()) InfoField(t("People", "Orang"), saved.people.take(4).joinToString(" · ") + if (saved.people.size > 4) " +${saved.people.size - 4}" else "")
                        if (saved.placeLabel.isNotBlank()) InfoField(t("Place", "Tempat"), saved.placeLabel)
                        saved.captureEstimate?.let { date ->
                            InfoField(t("Estimated date", "Perkiraan tanggal"), listOfNotNull(date.month?.toString(), date.year.toString()).joinToString("/"))
                        }
                        if (saved.rating > 0) InfoField(t("Rating", "Bintang"), "${saved.rating}/5 ★")
                        FilledTonalButton(onClick = { editingStory = true; scope.launch { sheetState.expand() } }, modifier = Modifier.heightIn(min = 48.dp)) {
                            RayaIcon(R.drawable.ic_native_edit, null, Modifier.size(20.dp))
                            Text(if (saved.isEmpty) t("Add story", "Tambah cerita") else t("Edit story", "Edit cerita"), Modifier.padding(start = 6.dp))
                        }
                    } else {
                        if (contextIdentity != null) Text(
                            t("Saved in Raya only.", "Tersimpan di Raya saja."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = visibleNote, onValueChange = { noteText = it.take(2000); status = null },
                            label = { Text(t("Note", "Catatan")) }, maxLines = 4,
                            enabled = !saving, modifier = Modifier.fillMaxWidth(),
                        )
                        InspectorLabels(
                            title = t("Tags", "Tag"), addLabel = t("Add a tag", "Tambah tag"),
                            value = visibleTags, pending = pendingTag, enabled = !saving,
                            onPending = {
                                if (tagsEditBaseline == null) tagsEditBaseline = saved.tags.joinToString(", ")
                                pendingTag = it; status = null
                            },
                            onChange = {
                                if (tagsEditBaseline == null) tagsEditBaseline = saved.tags.joinToString(", ")
                                tagsText = it; status = null
                            },
                        )
                        if (contextIdentity != null) {
                            InspectorLabels(
                                title = t("People", "Orang"), addLabel = t("Add a name", "Tambah nama"),
                                value = visiblePeople, pending = pendingPerson, enabled = !saving,
                                onPending = {
                                    if (peopleEditBaseline == null) peopleEditBaseline = saved.people.joinToString(", ")
                                    pendingPerson = it; status = null
                                },
                                onChange = {
                                    if (peopleEditBaseline == null) peopleEditBaseline = saved.people.joinToString(", ")
                                    peopleText = it; status = null
                                }, ignoreCase = true,
                            )
                            OutlinedTextField(
                                value = visiblePlace, onValueChange = { placeText = it.take(120); status = null },
                                label = { Text(t("Place", "Tempat")) },
                                singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                            )
                            InspectorDateEstimate(
                                year = visibleYear, month = visibleMonth, valid = estimateValid, enabled = !saving,
                                onYear = { estimateYearText = it; status = null },
                                onMonth = { estimateMonthText = it; status = null },
                                onClear = { estimateYearText = ""; estimateMonthText = ""; status = null },
                            )
                        }
                        Text(t("Rating", "Penilaian"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { rating = if (visibleRating == star) 0 else star; status = null },
                                    enabled = !saving,
                                    modifier = Modifier.size(48.dp).semantics { selected = visibleRating == star },
                                ) {
                                    RayaIcon(
                                        if (star <= visibleRating) R.drawable.ic_star_fill else R.drawable.ic_star_outline,
                                        if (visibleRating == star) t("Clear rating", "Hapus penilaian")
                                        else t("Rate $star out of 5", "Beri nilai $star dari 5"),
                                        modifier = Modifier.size(20.dp),
                                        tint = if (star <= visibleRating) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!item.isVideo && item.isRelatedMomentVisible(prefs.hiddenBuckets, prefs.archived)) {
                VoiceStorySection(item, vm)
            }

            if (onOpenRelated != null && item.isRelatedMomentVisible(prefs.hiddenBuckets, prefs.archived)) {
                RelatedMomentsSection(item, vm, enabled = !saving) { choices, chosen ->
                    leave {
                        // The sheet may be visible during a scope change. Revalidate
                        // before navigating, including after the discard confirmation.
                        val livePrefs = vm.prefs.value
                        val keys = (choices.map { it.key } + item.key).toHashSet()
                        val live = vm.items.value.asSequence().filter { it.key in keys &&
                            it.isRelatedMomentVisible(livePrefs.hiddenBuckets, livePrefs.archived)
                        }.associateBy { it.key }
                        val next = live[chosen.key]?.takeIf { it == chosen }
                        if (next != null && live[item.key] == item) {
                            onOpenRelated(choices.mapNotNull { expected ->
                                live[expected.key]?.takeIf { it == expected }
                            }.distinctBy { it.key }, next)
                        } else status = t("Photo is no longer available.", "Media tidak lagi tersedia.")
                    }
                }
            }

            if (item.id >= 0) PhotoVersionsSection(item, vm)

            val hasDetails = item.bucketName.isNotBlank() || item.relativePath.isNotBlank() ||
                item.mimeType.isNotBlank() || exif?.hasDetails() == true
            if (hasDetails) {
                InfoDisclosure(t("File & camera", "Berkas dan kamera"), R.drawable.ic_info,
                    detailsOpen, { detailsOpen = !detailsOpen }) {
                    if (item.dateTakenMs > 0L && item.dateAddedSec > 0L) InfoField(
                        t("Added to device", "Ditambahkan ke perangkat"), fullDateLabel(item.dateAddedSec * 1000L),
                    )
                    if (item.bucketName.isNotBlank()) InfoField(t("Album", "Album"), item.bucketName)
                    if (item.relativePath.isNotBlank()) InfoField(t("File location", "Lokasi berkas"), item.relativePath)
                    if (item.rawFormat != null) {
                        InfoField(t("File type", "Jenis berkas"), "${item.rawFormat} · RAW")
                    } else if (item.mimeType.isNotBlank()) InfoField(t("File type", "Jenis berkas"), item.mimeType)
                    if (item.needsExternalDecoder) InfoField(
                        t("Viewing", "Penayangan"),
                        t("Open this format with another app.", "Buka format ini dengan aplikasi lain."),
                    )
                    if (item.rawFormat != null) InfoField(
                        t("RAW support", "Dukungan RAW"),
                        t("Preview and editing depend on your device.", "Pratinjau dan edit tergantung perangkat."),
                    )
                    if (confirmedMotionPhoto) InfoField(
                        t("Motion photo", "Foto bergerak"),
                        t("Includes video", "Ada video di dalam foto"),
                    )
                    if (confirmedUltraHdr) InfoField(
                        t("Ultra HDR", "Ultra HDR"),
                        t("Extra brightness information found", "Info kecerahan ekstra terbaca"),
                    )
                    exif?.let { metadata ->
                        val cells = listOfNotNull(
                            metadata.camera?.let { t("Camera", "Kamera") to it },
                            metadata.lens?.let { t("Lens", "Lensa") to it },
                            metadata.aperture?.let { t("Aperture", "Bukaan") to it },
                            metadata.shutter?.let { t("Shutter", "Rana") to it },
                            metadata.iso?.let { "ISO" to it },
                            metadata.focal?.let { t("Focal length", "Panjang fokus") to it },
                            metadata.takenAt?.let { t("Original timestamp", "Waktu asli") to it },
                        )
                        if (cells.isNotEmpty()) Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
                                val cellWidth = (maxWidth - 16.dp) / 3
                                FlowRow(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    maxItemsInEachRow = 3,
                                ) {
                                    cells.forEach { (label, value) ->
                                        Box(Modifier.width(cellWidth)) { InfoField(label, value) }
                                    }
                                }
                            }
                        }
                        metadata.location?.let { location ->
                            InfoField(t("Coordinates", "Koordinat"), location)
                            NativeActionRow(R.drawable.ic_location_on, t("Open map", "Buka peta")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(location.replace(" ", "")))))
                                }.onFailure {
                                    Toast.makeText(context, t("No maps app available", "Tidak ada aplikasi peta"),
                                        Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            }
          }
          if (dirty || saving || status != null) {
              Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                  Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      status?.let { message ->
                          Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                              style = MaterialTheme.typography.bodySmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      if (dirty || saving) {
                          if (!estimateValid) Text(t("Check the estimated date", "Periksa perkiraan tanggal"),
                              style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                          Button(onClick = ::saveDraft, enabled = !saving && estimateValid,
                              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                              Text(if (saving) t("Saving…", "Menyimpan…") else t("Save changes", "Simpan perubahan"))
                          }
                      }
                  }
              }
          }
        }
    }

    afterDiscard?.let { discard ->
        RayaAlertDialog(
            onDismissRequest = { afterDiscard = null },
            title = { Text(t("Discard changes?", "Buang perubahan?")) },
            confirmButton = { TextButton(onClick = { afterDiscard = null; discard() }) { Text(t("Discard", "Buang")) } },
            dismissButton = { TextButton(onClick = { afterDiscard = null }) { Text(t("Keep editing", "Lanjut edit")) } },
        )
    }

    action?.let { selectedAction ->
        FileActionDialog(
            action = selectedAction,
            item = item,
            vm = vm,
            onDismiss = { action = null },
            onComplete = { message -> status = message; vm.reload() },
        )
    }
}

private fun MediaInfo.hasDetails(): Boolean = listOf(camera, lens, aperture, shutter, iso, focal,
    location, takenAt).any { !it.isNullOrBlank() }

@Composable
private fun FileMenuItem(icon: Int, title: String, destructive: Boolean = false, onClick: () -> Unit) {
    RayaDropdownMenuItem(
        text = { Text(title, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) },
        leadingIcon = { RayaIcon(icon, null) },
        onClick = onClick,
    )
}

@Composable
private fun InspectorQuickAction(icon: Int, label: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        RayaIcon(icon, null, Modifier.size(20.dp), tint = androidx.compose.material3.LocalContentColor.current)
        Text(label, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge)
    }
}

/** Display committed labels as removable chips. A pending value is also included
 * in the save draft so pressing Save without tapping Add never loses a word. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InspectorLabels(
    title: String, addLabel: String, value: String, pending: String, enabled: Boolean,
    onPending: (String) -> Unit, onChange: (String) -> Unit, ignoreCase: Boolean = false,
) {
    val labels = remember(value, ignoreCase) { inspectorLabels(value, ignoreCase) }
    val combined = remember(value, pending, ignoreCase) { inspectorLabelText(value, pending, ignoreCase) }
    val addable = combined != labels.joinToString(", ")
    fun add() {
        if (!enabled || !addable) return
        onChange(combined)
        onPending("")
    }
    Text(title, style = MaterialTheme.typography.labelLarge)
    if (labels.isNotEmpty()) FlowRow(Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEach { label ->
            InputChip(selected = false, enabled = enabled,
                onClick = { onChange(labels.filterNot { it == label }.joinToString(", ")) },
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    contentDescription = t("Remove $label", "Lepas $label")
                },
                label = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                trailingIcon = { RayaIcon(R.drawable.ic_close, null, Modifier.size(16.dp)) },
            )
        }
    }
    if (labels.size < 32) OutlinedTextField(
        value = pending,
        onValueChange = { onPending(it.take(4096)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(addLabel) },
        enabled = enabled,
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = ::add, enabled = enabled && addable) {
                RayaIcon(R.drawable.ic_raya_plus_regular, addLabel)
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
    ) else Text(t("32 labels maximum", "Maksimal 32 label"),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InspectorDateEstimate(
    year: String, month: String, valid: Boolean, enabled: Boolean,
    onYear: (String) -> Unit, onMonth: (String) -> Unit, onClear: () -> Unit,
) {
    val locale = I18n.locale
    val monthNames = remember(locale) { java.text.DateFormatSymbols(locale).months.take(12) }
    var monthMenu by remember { mutableStateOf(false) }
    Text(t("Estimated date", "Perkiraan tanggal"), style = MaterialTheme.typography.labelLarge)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = year, onValueChange = { onYear(it.filter { c -> c in '0'..'9' }.take(4)) },
            label = { Text(t("Year", "Tahun")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = !valid, singleLine = true, enabled = enabled, modifier = Modifier.widthIn(min = 112.dp, max = 156.dp),
        )
        Box {
            FilledTonalButton(onClick = { monthMenu = true }, enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    contentDescription = t("Choose month", "Pilih bulan")
                }) {
                Text(month.toIntOrNull()?.let { monthNames.getOrNull(it - 1) } ?: t("Month (optional)", "Bulan (boleh kosong)"))
                RayaIcon(R.drawable.ic_keyboard_arrow_down, null, Modifier.size(20.dp),
                    tint = androidx.compose.material3.LocalContentColor.current)
            }
            RayaDropdownMenu(expanded = monthMenu, onDismissRequest = { monthMenu = false }) {
                RayaDropdownMenuItem(text = { Text(t("No month", "Tanpa bulan")) },
                    onClick = { onMonth(""); monthMenu = false }, isSelected = month.isBlank())
                monthNames.forEachIndexed { index, name ->
                    RayaDropdownMenuItem(text = { Text(name) },
                        onClick = { onMonth((index + 1).toString()); monthMenu = false },
                        isSelected = month.toIntOrNull() == index + 1)
                }
            }
        }
        if (year.isNotBlank() || month.isNotBlank()) TextButton(onClick = onClear, enabled = enabled) {
            Text(t("Clear", "Kosongkan"))
        }
    }
    if (!valid) Text(t("Enter a four-digit year.", "Isi tahun dengan empat angka."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun InfoDisclosure(
    title: String,
    icon: Int,
    expanded: Boolean,
    toggle: () -> Unit,
    summary: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val state = if (expanded) t("Expanded", "Terbuka") else t("Collapsed", "Tertutup")
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = toggle)
                .semantics { stateDescription = state }.heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RayaIcon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                summary?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            RayaIcon(if (expanded) R.drawable.ic_native_expand_less else R.drawable.ic_keyboard_arrow_down,
                null, Modifier.size(20.dp))
        }
        if (expanded) Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 5.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
    }
}

@Composable
private fun RelatedMomentsSection(
    item: MediaItem,
    vm: RayaViewModel,
    enabled: Boolean,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
) {
    var expanded by rememberSaveable(item.key) { mutableStateOf(false) }
    InfoDisclosure(
        t("Related moments", "Momen terkait"),
        R.drawable.ic_search, expanded, { expanded = !expanded },
    ) {
        // Collect the library and compute only when the person opens this section.
        // Scope changes replace the result with loading, never a stale private preview.
        val library by vm.items.collectAsStateWithLifecycle()
        val prefs by vm.prefs.collectAsStateWithLifecycle()
        val meta by vm.itemMeta.collectAsStateWithLifecycle()
        val context = LocalContext.current
        val collectionStore = remember(context.applicationContext) { RayaCollectionsStore(context.applicationContext) }
        val collections by collectionStore.collections.collectAsStateWithLifecycle(initialValue = emptyList())
        val hidden = prefs.hiddenBuckets
        val archived = prefs.archived
        var related by remember(item, library, hidden, archived, meta, collections) {
            mutableStateOf<List<RelatedMomentMatch<MediaItem>>?>(null)
        }
        LaunchedEffect(item, library, hidden, archived, meta, collections) {
            related = withContext(Dispatchers.Default) {
                val running = currentCoroutineContext()
                val source = library.firstOrNull { it.key == item.key &&
                    it.isRelatedMomentVisible(hidden, archived)
                } ?: return@withContext emptyList()
                val lookup = RelatedCollectionLookup(collectionMediaRef(source), collections)
                rankRelatedMoments(
                    source.relatedMomentFact(meta),
                    library.asSequence()
                        .filter { it.isRelatedMomentVisible(hidden, archived) }
                        .map { it.relatedMomentFact(meta, lookup) },
                    checkpoint = { running.ensureActive() },
                )
            }
        }
        val matches = related
        when {
            matches == null -> Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(t("Finding related photos…", "Mencari media terkait…"),
                    style = MaterialTheme.typography.bodySmall)
            }
            matches.isEmpty() -> Text(
                t("No related moments yet.", "Belum ada momen terkait."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                val choices = remember(matches) { matches.map { it.item } }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 8.dp)) {
                  items(matches, key = { it.item.key }) { match ->
                    val reasons = match.reasons.joinToString(" · ") { reason ->
                        when (reason) {
                            RelatedMomentReason.SharedTag -> t("Shared tag", "Tag sama")
                            RelatedMomentReason.NearbyCapture -> t("Within 90 min", "Dalam 90 menit")
                            RelatedMomentReason.SameCollection -> t("Same collection", "Koleksi sama")
                            RelatedMomentReason.SameAlbum -> t("Same album", "Album sama")
                            RelatedMomentReason.SamePersonLabel -> t("Shared name label", "Label nama sama")
                            RelatedMomentReason.SamePlaceLabel -> t("Shared place label", "Label tempat sama")
                        }
                    }
                    Column(
                        Modifier.widthIn(min = 116.dp, max = 148.dp).clickable(enabled = enabled, role = Role.Button) {
                            onOpen(choices, match.item)
                        }.padding(bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MediaThumb(match.item, modifier = Modifier.size(116.dp),
                            contentDescription = null, cornerRadius = 12, animateGif = false)
                        Text(match.item.name, style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
                        Text(reasons, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
            }
        }
    }
}

@Composable
private fun PhotoVersionsSection(item: MediaItem, vm: RayaViewModel) {
    val context = LocalContext.current
    val library by vm.items.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val hidden = prefs.hiddenBuckets
    val archived = prefs.archived
    var matches by remember(item, library, hidden, archived) {
        mutableStateOf(emptyList<Pair<PhotoVersion, MediaItem>>())
    }
    var selected by remember(item.key) { mutableStateOf<PhotoVersion?>(null) }
    var comparing by remember(item.key) { mutableStateOf<PhotoVersion?>(null) }
    var expanded by rememberSaveable(item.key) { mutableStateOf(false) }
    var shown by rememberSaveable(item.key) { mutableStateOf(8) }
    LaunchedEffect(item, library, hidden, archived) {
        val versions = PhotoVersions.versions(context, item)
        if (versions.isEmpty()) return@LaunchedEffect
        matches = withContext(Dispatchers.Default) {
            val candidates = versions.mapTo(mutableSetOf()) { it.identity.volume to it.identity.id }
            val live = library.asSequence()
                .filter {
                    !it.isVideo && !it.trashed && (it.volumeName to it.id) in candidates &&
                        (it.key == item.key || inVisibleLibrary(
                            it.key, it.bucketId, it.trashed, hidden, archived,
                        ))
                }
                .associateBy { it.volumeName to it.id }
            versions.mapNotNull { version ->
                val id = version.identity
                live[id.volume to id.id]?.takeIf { it.dateAddedSec == id.dateAdded }
                    ?.let { version to it }
            }.takeIf { rows -> rows.size > 1 && rows.any { it.second.key == item.key } }.orEmpty()
        }
    }
    fun comparePair(version: PhotoVersion): List<MediaItem> {
        val current = matches.firstOrNull { it.second.key == item.key }?.second
        val other = matches.firstOrNull { it.first == version }?.second
        val pair = listOfNotNull(current, other)
        return if (canComparePhotos(pair)) pair else emptyList()
    }
    if (matches.isEmpty()) return
    val versions = matches.map { it.first }
    InfoDisclosure(t("Photo versions", "Versi Foto"), R.drawable.ic_photo_album, expanded, { expanded = !expanded }) {
        versions.take(shown).forEach { version ->
            val detail = listOfNotNull(version.ratio, version.format).joinToString(" · ")
            val title = photoVersionLabel(version.operation)
            NativeActionRow(R.drawable.ic_photo, listOf(title, detail).filter(String::isNotBlank).joinToString(" · ")) {
                selected = version
            }
        }
        if (shown < versions.size) TextButton(onClick = { shown += 8 }) {
            Text(t("Show more", "Lihat lagi"))
        }
    }
    comparing?.let { version ->
        val pair = comparePair(version)
        if (pair.isNotEmpty()) ComparePhotosDialog(
            items = pair,
            isFavorite = { it.key in prefs.favorites },
            onToggleFavorite = vm::toggleFavorite,
            onDismiss = { comparing = null; selected = version },
        )
    }
    selected?.takeIf { it in versions }?.let { version ->
        val pair = comparePair(version)
        var failed by remember(version) { mutableStateOf(false) }
        var loaded by remember(version) { mutableStateOf(false) }
        val request = remember(context, version) {
            ImageRequest.Builder(context).data(version.uri).size(1536, 1536)
                .scale(Scale.FIT).precision(Precision.EXACT).build()
        }
        RayaAlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(photoVersionLabel(version.operation)) },
            text = {
                if (failed) {
                    Text(t("This photo is unavailable.", "Foto ini tidak tersedia."))
                } else {
                    AsyncImage(
                        model = request,
                        contentDescription = photoVersionLabel(version.operation),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 124.dp, max = 340.dp),
                        contentScale = ContentScale.Fit,
                        onError = { failed = true },
                        onSuccess = { loaded = true },
                    )
                }
            },
            confirmButton = {
                if (loaded && !failed && pair.isNotEmpty()) TextButton(onClick = {
                    selected = null
                    comparing = version
                }) { Text(t("Compare", "Bandingkan")) }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text(t("Close", "Tutup")) }
            },
        )
    }
}

private fun photoVersionLabel(operation: PhotoVersionOperation?): String = when (operation) {
    null -> t("Original", "Asli")
    PhotoVersionOperation.Edit -> t("Edited copy", "Hasil edit")
    PhotoVersionOperation.Crop -> t("Cropped copy", "Hasil crop")
    PhotoVersionOperation.CropAndEdit -> t("Cropped & edited copy", "Hasil crop + edit")
    PhotoVersionOperation.Compression -> t("Compressed copy", "Hasil kompresi")
}

@Composable
private fun InfoField(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FileActionDialog(
    action: FileInfoAction,
    item: MediaItem,
    vm: RayaViewModel,
    onDismiss: () -> Unit,
    onComplete: (String) -> Unit,
) {
    val context = LocalContext.current
    val albums by vm.albums.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var working by remember(action, item.key) { mutableStateOf(false) }
    var name by rememberSaveable(action, item.key) {
        mutableStateOf(if (action == FileInfoAction.Rename) item.name.substringBeforeLast('.') else "")
    }
    var destination by rememberSaveable(action, item.key) { mutableStateOf<Long?>(null) }
    val target = albums.firstOrNull { it.bucketId == destination && it.bucketId != item.bucketId }
    val path = when {
        target != null -> target.cover?.relativePath?.ifBlank { null } ?: MediaOps.albumPath(target.name)
        name.isNotBlank() -> MediaOps.albumPath(name)
        else -> null
    }

    fun perform(success: String, operation: suspend () -> String?) {
        working = true
        scope.launch {
            try {
                val result = operation()
                onComplete(result ?: success)
                onDismiss()
            } finally {
                working = false
            }
        }
    }

    RayaAlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(when (action) {
            FileInfoAction.Rename -> t("Rename", "Ganti nama")
            FileInfoAction.MoveCopy -> t("Move or copy", "Pindah atau salin")
            FileInfoAction.Today -> t("Set date to today?", "Ubah tanggal ke hari ini?")
        }) },
        text = if (action == FileInfoAction.Today) null else {
            {
                Column(Modifier.fillMaxWidth().selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (action == FileInfoAction.MoveCopy) {
                        albums.filterNot { it.bucketId == item.bucketId }.forEach { album ->
                            val checked = destination == album.bucketId
                            Row(Modifier.fillMaxWidth()
                                .selectable(selected = checked, enabled = !working, role = Role.RadioButton,
                                    onClick = { destination = album.bucketId; name = "" }).heightIn(min = 48.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = checked, onClick = null, enabled = !working)
                                Text(album.name, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(200); destination = null },
                        label = { Text(if (action == FileInfoAction.Rename) t("New name", "Nama baru")
                            else t("New album name", "Nama album baru")) },
                        enabled = !working, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            when (action) {
                FileInfoAction.Today -> TextButton(
                    enabled = !working,
                    onClick = { perform(t("Date updated", "Tanggal diperbarui")) {
                        MediaOps.setDateTaken(context, item, System.currentTimeMillis())
                    } },
                ) { Text(t("Change date", "Ubah tanggal")) }
                FileInfoAction.Rename -> TextButton(
                    enabled = !working && name.isNotBlank(),
                    onClick = { perform(t("Renamed", "Nama diganti")) { MediaOps.rename(context, item, name) } },
                ) { Text(t("Save", "Simpan")) }
                FileInfoAction.MoveCopy -> Row {
                    TextButton(enabled = !working && path != null,
                        onClick = { path?.let { where ->
                            perform(t("Moved", "Dipindahkan")) { MediaOps.moveToFolder(context, item, where) }
                        } },
                    ) { Text(t("Move", "Pindah")) }
                    TextButton(enabled = !working && path != null,
                        onClick = { path?.let { where ->
                            perform(t("Copied", "Disalin")) { MediaOps.copyToFolder(context, item, where) }
                        } },
                    ) { Text(t("Copy", "Salin")) }
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) { Text(t("Cancel", "Batal")) }
        },
    )
}
