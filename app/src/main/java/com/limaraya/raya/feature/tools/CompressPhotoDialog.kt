package com.limaraya.raya.feature.tools
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.uri

import android.net.Uri


import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.widthIn
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.CompressionResult
import com.limaraya.raya.data.CompressionSource
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PickerMediaType
import com.limaraya.raya.data.pickerInputCurrent
import com.limaraya.raya.data.pickerLocalReference
import com.limaraya.raya.ui.components.RayaToolMediaPicker
import com.limaraya.raya.data.PhotoCompression
import com.limaraya.raya.data.PhotoCompressionFormat
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.canVerifySmallerCopy
import com.limaraya.raya.data.suggestedCompression
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaSheetHeader
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompressPhotoDialog(
    item: MediaItem?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {},
    switchToVideo: (() -> Unit)? = null,
    items: List<MediaItem> = emptyList(),
    switchToBatch: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by rememberSaveable(item?.key) { mutableStateOf(item?.uri) }
    var source by remember { mutableStateOf<CompressionSource?>(null) }
    var reading by remember { mutableStateOf(false) }
    var selectionRevision by remember { mutableIntStateOf(0) }
    var cancelled by remember { mutableStateOf(false) }
    var maxEdge by rememberSaveable { mutableIntStateOf(2048) }
    var quality by rememberSaveable { mutableIntStateOf(82) }
    var format by rememberSaveable { mutableStateOf(PhotoCompressionFormat.Webp) }
    var running by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var requireSmaller by rememberSaveable { mutableStateOf(true) }
    var targetBytes by rememberSaveable { mutableStateOf<Long?>(null) }
    var result by remember { mutableStateOf<CompressionResult?>(null) }
    var localPicker by rememberSaveable { mutableStateOf(false) }
    var localRevision by rememberSaveable(item?.key) { mutableStateOf<String?>(item?.takeIf { it.id >= 0 }?.pickerLocalReference()) }
    fun acceptPhoto(chosen: Uri?, revision: String? = null) {
        if (chosen != null) {
            source = null
            reading = true
            uri = chosen
            localRevision = revision
            selectionRevision++
            result = null
            cancelled = false
        }
    }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaPickerResultEffect("compress-photo") { acceptPhoto(it.uri) }
    fun chooseSystemPhoto() {
        val launched = pickerHost?.launch(
            "compress-photo", RayaDocumentKind.VisualImage,
        ) == true
        if (!launched) result = CompressionResult.Unavailable
    }

    fun choosePhoto() {
        if (items.any(PickerMediaType.Photos::accepts)) localPicker = true else chooseSystemPhoto()
    }

    LaunchedEffect(uri, item?.key, selectionRevision, localRevision) {
        val selected = uri
        source = null
        reading = selected != null
        try {
            val original = item?.takeIf {
                it.uri == selected && localRevision == it.takeIf { row -> row.id >= 0 }?.pickerLocalReference()
            }
            if (selected != null && original?.isVideo != true) {
                if (!pickerInputCurrent(context, selected, localRevision)) {
                    result = CompressionResult.Unavailable
                    return@LaunchedEffect
                }
                source = PhotoCompression.describe(context, selected, original?.name, original?.sizeBytes)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            result = CompressionResult.Unavailable
        } finally {
            reading = false
        }
    }
    val freeStorageGb = remember(context, uri) {
        runCatching { android.os.StatFs(context.filesDir.path).availableBytes / 1_073_741_824.0 }
            .getOrDefault(Double.NaN)
    }
    val before = source
    val suggestion = suggestedCompression(before?.size, freeStorageGb)
    val saved = result as? CompressionResult.Saved
    if (!localPicker) ModalBottomSheet(
        onDismissRequest = { if (!running) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        sheetGesturesEnabled = !running,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !running),
        dragHandle = null,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RayaSheetHeader(
                title = t("Convert & compress", "Konversi & kompres"),
                onClose = { if (running) job?.cancel() else onDismiss() },
                closeContentDescription = if (running) t("Cancel", "Batalkan") else t("Close", "Tutup"),
            )
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 520.dp).clipToBounds()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (switchToVideo != null) MediaCompressionTypeSwitch(false, !running, switchToVideo)
                if (switchToBatch != null) RayaSecondaryButton(
                    label = t("Multiple photos", "Banyak foto"), onClick = switchToBatch,
                    enabled = !running, modifier = Modifier.fillMaxWidth(),
                )
                if (before == null) {
                    Text(
                        when {
                            item?.uri == uri && item?.isVideo == true -> t("Choose a photo, not a video.", "Pilih foto, bukan video.")
                            reading -> t("Reading photo…", "Membaca foto…")
                            uri != null -> t("Photo unavailable. Check access or choose another.", "Foto tidak tersedia. Cek akses atau pilih yang lain.")
                            else -> t("Make a smaller or converted copy.",
                                "Buat salinan lebih kecil atau ubah format.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val original = before.size?.let(::formatSize)
                        ?: t("Size unavailable", "Ukuran tidak diketahui")
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(60.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            RayaIcon(R.drawable.ic_photo, null, Modifier.size(21.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            val thumbnail = remember(uri, selectionRevision, localRevision, context) {
                                ImageRequest.Builder(context).data(uri).size(192, 192)
                                    .memoryCachePolicy(CachePolicy.DISABLED).diskCachePolicy(CachePolicy.DISABLED).build()
                            }
                            AsyncImage(model = thumbnail, contentDescription = null, modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.Crop)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(before.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall)
                            Text(t("Original · $original", "Asli · $original"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (saved == null) {
                            IconButton(onClick = ::choosePhoto, enabled = !running) {
                                RayaIcon(R.drawable.ic_raya_arrows_left_right_light, t("Change photo", "Ganti foto"), Modifier.size(23.dp))
                            }
                        }
                    }
                    if (saved == null) {
                        ExportChoice(t("Mode", "Mode"), requireSmaller, listOf(true, false), !running,
                            label = { if (it) t("Compress", "Kompres") else t("Convert", "Konversi") }) {
                            requireSmaller = it
                            if (!it) { maxEdge = 4096; targetBytes = null }
                            result = null
                        }
                        ExportChoice(t("Format", "Format"), format, PhotoCompressionFormat.entries, !running,
                            label = { it.label }) { format = it; result = null }
                        ExportChoice(t("Maximum edge", "Sisi terpanjang"), maxEdge, listOf(1080, 2048, 4096), !running,
                            label = { "$it px" }) { maxEdge = it; result = null }
                        if (format != PhotoCompressionFormat.Png) ExportChoice(t("Quality", "Kualitas"), quality,
                            listOf(65, 82, 92), !running, label = { "$it%" }) { quality = it; result = null }
                        ExportChoice(t("Target size", "Target ukuran"), targetBytes,
                            listOf<Long?>(null, 512L * 1024, 1024L * 1024, 2L * 1024 * 1024), !running,
                            label = { it?.let(::formatSize) ?: t("None", "Tanpa target") }) { targetBytes = it; result = null }
                        if (requireSmaller && suggestion != null && (maxEdge != suggestion.maxEdge || quality != suggestion.quality)) {
                            TextButton(enabled = !running, onClick = {
                                maxEdge = suggestion.maxEdge; quality = suggestion.quality; result = null
                            }) { Text(t("Use recommended · ${suggestion.maxEdge} px · ${suggestion.quality}%",
                                "Pakai rekomendasi · ${suggestion.maxEdge} px · ${suggestion.quality}%")) }
                        }
                        if (!canVerifySmallerCopy(before.size, requireSmaller)) Text(
                            t("Original size unknown. Convert to save a copy; it may not be smaller.",
                                "Ukuran asli tidak diketahui. Konversi untuk menyimpan salinan; belum tentu lebih kecil."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        )
                        Text(t("Exports an SDR copy without source metadata. Resize may reduce resolution.",
                            "Mengekspor salinan SDR tanpa metadata sumber. Perubahan ukuran dapat mengurangi resolusi."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (format == PhotoCompressionFormat.Jpeg) Text(
                            t("JPEG replaces transparency with white.", "Transparansi JPEG jadi putih."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!requireSmaller) Text(
                            t("Output may be larger; photos limited to 8 MP.", "Hasil bisa lebih besar; foto maksimal 8 MP."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (targetBytes != null) Text(
                            if (format == PhotoCompressionFormat.Png) t("PNG keeps image quality at the chosen resolution. Reduce dimensions for a smaller file.",
                                "PNG menjaga kualitas pada resolusi pilihan. Kecilkan dimensi agar ukuran file turun.")
                            else t("Quality may be lowered to reach the target. If it cannot, no copy is saved.",
                                "Kualitas dapat diturunkan untuk mencapai target. Jika gagal, salinan tidak disimpan."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (cancelled) Text(t("Export stopped. Check Pictures/Raya for any completed copy.",
                    "Ekspor dihentikan. Cek Pictures/Raya jika ada salinan yang sudah selesai."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                when (val outcome = result) {
                    is CompressionResult.Saved -> {
                        val output = formatSize(outcome.outputBytes)
                        val savings = outcome.sourceBytes?.takeIf { it > outcome.outputBytes }
                            ?.let { formatSize(it - outcome.outputBytes) }
                        CompressionOutcome(
                            title = t("${format.label} saved · $output", "${format.label} tersimpan · $output"),
                            detail = if (savings == null) t("Pictures/Raya · Original unchanged", "Pictures/Raya · Asli tidak diubah")
                                else t("$savings smaller · Pictures/Raya", "Hemat $savings · Pictures/Raya"),
                        )
                    }
                    is CompressionResult.NotSmaller -> CompressionOutcome(
                        t("No copy saved", "Tidak ada salinan"),
                        t("${formatSize(outcome.outputBytes)} wasn't smaller. Try a lower size or quality.",
                            "${formatSize(outcome.outputBytes)} tidak lebih kecil. Turunkan ukuran atau kualitas."),
                    )
                    is CompressionResult.TargetMissed -> CompressionOutcome(
                        t("Target not reached", "Target belum tercapai"),
                        formatSize(outcome.outputBytes) + " · " + t("No copy saved. Reduce the edge or raise the target.", "Salinan tidak disimpan. Kecilkan sisi atau naikkan target."),
                    )
                    CompressionResult.Memory -> CompressionOutcome(
                        t("Not enough memory", "Memori tidak cukup"),
                        t("Choose a smaller size and retry.", "Pilih ukuran lebih kecil lalu coba lagi."),
                    )
                    CompressionResult.Unsupported -> CompressionOutcome(
                        t("Couldn't compress", "Tidak bisa dikompres"),
                        t("This format or animation isn't supported.", "Format atau animasi ini tidak didukung."),
                    )
                    CompressionResult.OriginalSizeUnknown -> CompressionOutcome(
                        t("Original size unknown", "Ukuran asli tidak diketahui"),
                        t("Choose Convert or another photo.", "Pilih Konversi atau foto lain."),
                    )
                    CompressionResult.Unavailable -> CompressionOutcome(
                        t("Couldn't open the photo", "Foto tidak bisa dibuka"),
                        t("Choose it again.", "Pilih fotonya lagi."),
                    )
                    CompressionResult.SaveFailed -> CompressionOutcome(
                        t("Couldn't save a copy", "Gagal menyimpan salinan"),
                        t("Check available storage.", "Cek ruang penyimpanan."),
                    )
                    null -> Unit
                }
            }
            when {
                running -> RayaSecondaryButton(
                    label = t("Cancel", "Batalkan"),
                    onClick = { job?.cancel() },
                    modifier = Modifier.fillMaxWidth(),
                )
                saved != null -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                ) {
                    RayaSecondaryButton(
                        label = t("Done", "Selesai"),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    RayaPrimaryButton(
                        label = t("Open copy", "Buka salinan"),
                        onClick = { openSavedMedia(context, saved.uri, format.mimeType) },
                        modifier = Modifier.weight(1f),
                    )
                }
                before != null -> RayaPrimaryButton(
                    label = if (running) t("Compressing…", "Mengompres…") else t("Save copy", "Simpan salinan"),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !running && canVerifySmallerCopy(before.size, requireSmaller),
                    onClick = {
                        running = true
                        result = null
                        cancelled = false
                        val expected = localRevision
                        val selected = uri
                        job = scope.launch {
                            try {
                                if (selected == null || !pickerInputCurrent(context, selected, expected)) {
                                    source = null
                                    result = CompressionResult.Unavailable
                                    return@launch
                                }
                                val output = PhotoCompression.save(context, before, maxEdge, quality, format, requireSmaller, targetBytes)
                                result = output
                                if (output is CompressionResult.Saved) onSaved()
                            } catch (cancel: CancellationException) {
                                cancelled = true
                                throw cancel
                            } catch (_: Exception) {
                                result = CompressionResult.SaveFailed
                            } finally {
                                running = false
                            }
                        }
                    },
                )
                else -> RayaPrimaryButton(
                    label = t("Choose photo", "Pilih foto"),
                    onClick = ::choosePhoto,
                    enabled = !reading,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    RayaToolMediaPicker(
        showing = localPicker && !running, items = items, currentRevisions = listOfNotNull(localRevision),
        mediaType = PickerMediaType.Photos, maximum = 1,
        onDismiss = { localPicker = false }, onSelect = { rows ->
            rows.firstOrNull()?.let { acceptPhoto(it.uri, it.pickerLocalReference()) }
        },
        onBrowseSystem = ::chooseSystemPhoto,
    )
}

/** A single compact, accessible option row. Menus keep the output summary visible. */
@Composable
internal fun <T> ExportChoice(
    title: String,
    selected: T,
    options: List<T>,
    enabled: Boolean,
    label: (T) -> String,
    optionEnabled: (T) -> Boolean = { true },
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().heightIn(min = Bloom.target)
                .clip(RoundedCornerShape(Bloom.panelRadius))
                .background(colors.surfaceContainer)
                .clickable(enabled = enabled, role = Role.Button) { expanded = true }
                .padding(horizontal = Bloom.compactGutter, vertical = Bloom.step),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Bloom.step)) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(label(selected), Modifier.widthIn(max = 160.dp), style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                RayaIcon(R.drawable.ic_raya_caret_down_regular, null, Modifier.size(18.dp),
                    tint = colors.onSurfaceVariant)
            }
            RayaDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    RayaDropdownMenuItem(text = { Text(label(option)) }, enabled = enabled && optionEnabled(option),
                        trailingIcon = if (option == selected) {
                            { RayaIcon(R.drawable.ic_raya_check_regular, t("Selected", "Terpilih")) }
                        } else null,
                        onClick = { expanded = false; onSelect(option) })
                }
            }
    }
}

@Composable
internal fun CompressionOutcome(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Bloom.panelRadius))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(Bloom.compactGutter),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
