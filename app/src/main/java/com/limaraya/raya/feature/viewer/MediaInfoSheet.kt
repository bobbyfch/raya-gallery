package com.limaraya.raya.feature.viewer

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.ItemMeta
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
import com.limaraya.raya.ui.components.NativeActionRow
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.TraceBadge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private enum class FileInfoAction { Rename, MoveCopy, Today }

@OptIn(ExperimentalMaterial3Api::class)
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
    val reviewingWidgetScope = com.limaraya.raya.ui.components.LocalMediaScopeReview.current
    var showPhotoWidget by remember(item.key) { mutableStateOf(false) }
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
    var tagsText by rememberSaveable(item.key) { mutableStateOf<String?>(null) }
    var noteText by rememberSaveable(item.key) { mutableStateOf<String?>(null) }
    var rating by rememberSaveable(item.key) { mutableStateOf<Int?>(null) }
    var estimateYearText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var estimateMonthText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var placeText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    var peopleText by rememberSaveable(item.key, contextIdentity?.dateAddedSec, contextIdentity?.volume) { mutableStateOf<String?>(null) }
    val visibleTags = tagsText ?: saved.tags.joinToString(", ")
    val visibleNote = noteText ?: saved.caption
    val visibleRating = rating ?: saved.rating
    val visibleYear = estimateYearText ?: saved.captureEstimate?.year?.toString().orEmpty()
    val visibleMonth = estimateMonthText ?: saved.captureEstimate?.month?.toString().orEmpty()
    val visiblePlace = placeText ?: saved.placeLabel
    val visiblePeople = peopleText ?: saved.people.joinToString(", ")
    val estimate = remember(visibleYear, visibleMonth) { parseCaptureDateEstimate(visibleYear, visibleMonth) }
    val estimateValid = (visibleYear.isBlank() && visibleMonth.isBlank()) || estimate != null
    val draft = remember(visibleTags, visibleNote, visibleRating, estimate, visiblePlace, visiblePeople) {
        mediaInfoEdits(visibleTags, visibleRating, visibleNote, estimate, visiblePlace, visiblePeople)
    }
    val dirty = !estimateValid || draft.asItemMeta().copy(contextIdentity = saved.contextIdentity) != saved
    var saving by remember(item.key) { mutableStateOf(false) }
    var status by remember(item.key) { mutableStateOf<String?>(null) }
    var actionsOpen by remember(item.key) { mutableStateOf(false) }
    var action by remember(item.key) { mutableStateOf<FileInfoAction?>(null) }
    var afterDiscard by remember(item.key) { mutableStateOf<(() -> Unit)?>(null) }
    var organizing by rememberSaveable(item.key) { mutableStateOf(false) }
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
    ModalBottomSheet(
        onDismissRequest = { leave(onDismiss) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = confirmState),
        sheetMaxWidth = 560.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        item.name,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                    if (item.sortTimeMs > 0L) Text(
                        if (item.dateTakenMs > 0L) fullDateLabel(item.dateTakenMs)
                            else t("Added", "Ditambahkan") + " · " + fullDateLabel(item.sortTimeMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.id >= 0 && !item.trashed) {
                        val contextLabel = listOfNotNull(
                            saved.captureEstimate?.let { t("Estimated", "Perkiraan") + " · " + it.label },
                            saved.placeLabel.takeIf { it.isNotBlank() }?.let { t("Place label", "Label tempat") + " · " + it },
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
                        technical, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // Evidence comes from the viewer’s actual local probe, not an extension guess.
                    val supported = listOfNotNull(
                        item.rawFormat?.let { "$it · RAW" },
                        t("Motion photo", "Foto bergerak").takeIf { confirmedMotionPhoto },
                        "Ultra HDR".takeIf { confirmedUltraHdr },
                        t("External viewer", "Penampil eksternal").takeIf { item.needsExternalDecoder },
                    )
                    if (item.id < 0) Text(t("External file · read only", "Berkas eksternal · hanya baca"),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (supported.isNotEmpty()) Text(
                        supported.joinToString(" · "), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (!item.trashed) Box {
                    IconButton(onClick = { actionsOpen = true }, enabled = !saving) {
                        RayaIcon(R.drawable.ic_more_vert, t("File actions", "Tindakan berkas"))
                    }
                    RayaDropdownMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }) {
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
                                actionsOpen = false; action = FileInfoAction.Rename
                            }
                            FileMenuItem(R.drawable.ic_photo_album, t("Move or copy", "Pindah atau salin")) {
                                actionsOpen = false; action = FileInfoAction.MoveCopy
                            }
                            FileMenuItem(R.drawable.ic_native_calendar, t("Set date to today", "Ubah tanggal ke hari ini")) {
                                actionsOpen = false; action = FileInfoAction.Today
                            }
                            HorizontalDivider()
                            FileMenuItem(R.drawable.ic_archive, if (item.key in prefs.archived)
                                t("Unarchive", "Keluarkan dari arsip") else t("Archive", "Arsipkan")) {
                                actionsOpen = false; onToggleArchive()
                            }
                            FileMenuItem(R.drawable.ic_delete, t("Move to trash", "Pindah ke sampah"), destructive = true) {
                                actionsOpen = false; leave(onDelete)
                            }
                        }
                    }
                }
            }

            if (onShowInTimeline != null && item.isRelatedMomentVisible(prefs.hiddenBuckets, prefs.archived)) {
                NativeActionRow(R.drawable.ic_native_calendar, t("Show in Moments", "Lihat di Momen")) {
                    leave {
                        val livePrefs = vm.prefs.value
                        val live = vm.items.value.firstOrNull { it.key == item.key }
                        if (live != null && live == item && live.isRelatedMomentVisible(livePrefs.hiddenBuckets, livePrefs.archived)) {
                            onShowInTimeline(live)
                        } else status = t("Photo is no longer available.", "Media tidak lagi tersedia.")
                    }
                }
            }

            if (!reviewingWidgetScope && item.isRelatedMomentVisible(prefs.hiddenBuckets, prefs.archived) &&
                item.id >= 0 && !item.isVideo && !item.isAnimated && !item.needsExternalDecoder && item.rawFormat == null &&
                item.mimeType.startsWith("image/")) {
                fun sourceCurrent(): Boolean {
                    val p = vm.prefs.value
                    return !reviewingWidgetScope && vm.items.value.any {
                        it == item && it.isRelatedMomentVisible(p.hiddenBuckets, p.archived)
                    }
                }
                NativeActionRow(R.drawable.ic_wallpaper, t("Home screen photo widget", "Widget foto layar utama")) {
                    if (sourceCurrent()) showPhotoWidget = true
                }
                NativeActionRow(R.drawable.ic_wallpaper, t("Crop and set wallpaper", "Crop dan jadikan wallpaper")) {
                    if (sourceCurrent()) runCatching {
                        val intent = android.app.WallpaperManager.getInstance(context).getCropAndSetWallpaperIntent(item.uri)
                            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        context.startActivity(intent)
                    }.onFailure {
                        status = t("Wallpaper picker is unavailable on this device.", "Pemilih wallpaper tidak tersedia di perangkat ini.")
                    }
                }
                if (showPhotoWidget) com.limaraya.raya.feature.shortcuts.PhotoWidgetDialog(
                    item = item, onDismiss = { showPhotoWidget = false }, isSourceCurrent = ::sourceCurrent,
                )
            }

            val exif = info
            if (exif == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(t("Reading metadata…", "Membaca metadata…"), style = MaterialTheme.typography.bodySmall)
                }
            } else {
                val provenance = exif.aiProvenance
                if (provenance != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AiBrandMark()
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(mediaProvenanceTitle(provenance), style = MaterialTheme.typography.titleSmall)
                            provenance.model?.let { model ->
                                Text(model, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                mediaProvenanceEvidence(provenance),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                exif.editAttribution?.let { declared ->
                    declared.editedBy?.let { editor ->
                        InfoField(t("Edit noted in XMP history", "Edit tercatat di riwayat XMP"), editor)
                    }
                    if (declared.software.isNotEmpty()) {
                        InfoField(t("Software recorded", "Aplikasi tercatat"), declared.software.joinToString(" · "))
                    }
                }
                InfoDisclosure(
                    t("Source & privacy", "Sumber dan privasi"),
                    R.drawable.ic_shield, privacyOpen, { privacyOpen = !privacyOpen },
                ) {
                    val traces = if (provenance == null) exif.traces else exif.traces.filterNot {
                        it.label.startsWith("AI", ignoreCase = true) ||
                            it.label.startsWith("Label AI", ignoreCase = true)
                    }
                    traces.forEach { TraceBadge(it, Modifier.fillMaxWidth()) }
                    if (traces.isEmpty() && provenance == null) Text(
                        t("No metadata traces found.", "Tidak ada jejak metadata yang terbaca."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(t("Doesn't verify C2PA or read visual watermarks.",
                        "Tidak memvalidasi C2PA atau membaca watermark visual."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (item.id >= 0 && !item.trashed) {
                InfoDisclosure(t("Organize", "Kelola"), R.drawable.ic_tune, organizing, { organizing = !organizing }) {
                    Text(t("Rating", "Penilaian"), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        (1..5).forEach { star ->
                            IconButton(
                                onClick = { rating = if (visibleRating == star) 0 else star; status = null },
                                enabled = !saving,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    .semantics { selected = visibleRating == star },
                            ) {
                                RayaIcon(
                                    if (star <= visibleRating) R.drawable.ic_star_fill else R.drawable.ic_star_outline,
                                    if (visibleRating == star) t("Clear rating", "Hapus penilaian")
                                    else t("Rate $star out of 5", "Beri nilai $star dari 5"),
                                    modifier = Modifier.size(21.dp),
                                    tint = if (star <= visibleRating) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = visibleTags, onValueChange = { tagsText = it.take(4096); status = null },
                        label = { Text(t("Tags (comma-separated)", "Tag (pisahkan dengan koma)")) },
                        singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = visibleNote, onValueChange = { noteText = it.take(2000); status = null },
                        label = { Text(t("Note", "Catatan")) }, maxLines = 4,
                        enabled = !saving, modifier = Modifier.fillMaxWidth(),
                    )
                    if (contextIdentity != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(t("Photo context", "Cerita foto"), style = MaterialTheme.typography.titleSmall)
                        Text(
                            t("Optional labels, saved only in Raya. Original dates, GPS and file contents stay unchanged.",
                                "Label opsional, hanya tersimpan di Raya. Tanggal asli, GPS, dan isi berkas tidak berubah."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = visiblePeople,
                            onValueChange = { peopleText = it.take(2300); status = null },
                            label = { Text(t("People (comma separated)", "Orang (pisahkan dengan koma)")) },
                            singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = visiblePlace, onValueChange = { placeText = it.take(120); status = null },
                            label = { Text(t("Place label", "Label tempat")) },
                            singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                        )
                        Text(t("Estimated capture date", "Perkiraan waktu foto"),
                            style = MaterialTheme.typography.labelLarge)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = visibleYear,
                                onValueChange = { estimateYearText = it.filter { c -> c in '0'..'9' }.take(4); status = null },
                                label = { Text(t("Year", "Tahun")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = !estimateValid,
                                singleLine = true, enabled = !saving, modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = visibleMonth,
                                onValueChange = { estimateMonthText = it.filter { c -> c in '0'..'9' }.take(2); status = null },
                                label = { Text(t("Month", "Bulan")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = !estimateValid,
                                singleLine = true, enabled = !saving, modifier = Modifier.weight(1f),
                            )
                        }
                        Text(
                            if (!estimateValid) t("Enter a four-digit year and an optional month from 1 to 12.",
                                "Isi tahun empat angka dan bulan opsional 1 sampai 12.")
                            else t("Month is optional. Leave both blank if you don't know.",
                                "Bulan opsional. Kosongkan keduanya jika tidak tahu."),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (estimateValid) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.error,
                        )
                    }
                    if (dirty || saving) {
                        Button(
                            onClick = {
                                saving = true
                                scope.launch {
                                    try {
                                        val live = vm.items.value.firstOrNull { it.key == item.key }
                                        if (live == null || live.trashed || live.localContextIdentity() != contextIdentity) {
                                            status = t("Media access changed. Try again.", "Akses media berubah. Coba lagi.")
                                            return@launch
                                        }
                                        val next = store.applyInfoEdits(item.key, saved, draft.asItemMeta(), contextIdentity)
                                        committed = next
                                        status = t("Saved", "Tersimpan")
                                        tagsText = null; noteText = null; rating = null
                                        estimateYearText = null; estimateMonthText = null
                                        placeText = null; peopleText = null
                                    } catch (cancel: CancellationException) {
                                        throw cancel
                                    } catch (_: Exception) {
                                        status = t("Couldn't save. Try again.", "Gagal menyimpan. Coba lagi.")
                                    } finally {
                                        saving = false
                                    }
                                }
                            },
                            enabled = !saving && estimateValid, modifier = Modifier.align(Alignment.End),
                        ) { Text(if (saving) t("Saving…", "Menyimpan…") else t("Save", "Simpan")) }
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
                    if (item.bucketName.isNotBlank()) InfoField(t("Album", "Album"), item.bucketName)
                    if (item.relativePath.isNotBlank()) InfoField(t("File location", "Lokasi berkas"), item.relativePath)
                    if (item.rawFormat != null) {
                        InfoField(t("File type", "Jenis berkas"), "${item.rawFormat} · RAW")
                    } else if (item.mimeType.isNotBlank()) InfoField(t("File type", "Jenis berkas"), item.mimeType)
                    if (item.needsExternalDecoder) InfoField(
                        t("Viewing", "Penayangan"),
                        t("This format needs an external viewer.", "Format ini memerlukan penampil eksternal."),
                    )
                    if (item.rawFormat != null) InfoField(
                        t("RAW support", "Dukungan RAW"),
                        t("Preview and editing depend on the device decoder.", "Pratinjau dan penyuntingan bergantung pada dekoder perangkat."),
                    )
                    if (confirmedMotionPhoto) InfoField(
                        t("Motion photo", "Foto bergerak"),
                        t("Embedded video confirmed", "Video tertanam terkonfirmasi"),
                    )
                    if (confirmedUltraHdr) InfoField(
                        t("Ultra HDR", "Ultra HDR"),
                        t("Gain map decoded for this display", "Gain map berhasil didekode untuk layar ini"),
                    )
                    exif?.let { metadata ->
                        metadata.camera?.let { InfoField(t("Camera", "Kamera"), it) }
                        metadata.lens?.let { InfoField(t("Lens", "Lensa"), it) }
                        val exposure = listOfNotNull(metadata.aperture, metadata.shutter, metadata.iso).joinToString(" · ")
                        if (exposure.isNotBlank()) InfoField(t("Exposure", "Eksposur"), exposure)
                        metadata.focal?.let { InfoField(t("Focal length", "Panjang fokal"), it) }
                        metadata.takenAt?.let { InfoField(t("Original timestamp", "Waktu asli"), it) }
                        metadata.location?.let { location ->
                            InfoField(t("Coordinates", "Koordinat"), location)
                            NativeActionRow(R.drawable.ic_location_on, t("Open in maps app", "Buka di aplikasi peta")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$location?q=$location")))
                                }.onFailure {
                                    Toast.makeText(context, t("No maps app available", "Tidak ada aplikasi peta"),
                                        Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            }
            status?.let { message ->
                Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    afterDiscard?.let { discard ->
        AlertDialog(
            onDismissRequest = { afterDiscard = null },
            title = { Text(t("Discard unsaved changes?", "Buang perubahan yang belum disimpan?")) },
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
private fun InfoDisclosure(
    title: String,
    icon: Int,
    expanded: Boolean,
    toggle: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val state = if (expanded) t("Expanded", "Terbuka") else t("Collapsed", "Tertutup")
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = toggle)
                .semantics { stateDescription = state }.heightIn(min = 48.dp)
                .padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RayaIcon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            RayaIcon(if (expanded) R.drawable.ic_native_expand_less else R.drawable.ic_keyboard_arrow_down,
                null, Modifier.size(20.dp))
        }
        if (expanded) Column(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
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
                t("No related moments found in your visible library.", "Belum ada momen terkait di galeri yang terlihat."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                val choices = remember(matches) { matches.map { it.item } }
                matches.forEach { match ->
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
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button) {
                            onOpen(choices, match.item)
                        }.padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MediaThumb(match.item, modifier = Modifier.size(60.dp),
                            contentDescription = null, cornerRadius = 9, animateGif = false)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(match.item.name, style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
                            Text(reasons, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(t("Based on time, albums, collections and your labels.", "Berdasarkan waktu, album, koleksi, dan labelmu."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        AlertDialog(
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

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(when (action) {
            FileInfoAction.Rename -> t("Rename", "Ganti nama")
            FileInfoAction.MoveCopy -> t("Move or copy", "Pindah atau salin")
            FileInfoAction.Today -> t("Set date to today?", "Ubah tanggal ke hari ini?")
        }) },
        text = if (action == FileInfoAction.Today) null else {
            {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).selectableGroup(),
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
