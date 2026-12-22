package com.limaraya.raya.feature.tools


import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.CompressionResult
import com.limaraya.raya.data.CompressionSource
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PhotoCompression
import com.limaraya.raya.data.PhotoCompressionFormat
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.suggestedCompression
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompressPhotoDialog(
    item: MediaItem?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {},
    switchToVideo: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by rememberSaveable(item?.key) { mutableStateOf(item?.uri) }
    var source by remember { mutableStateOf<CompressionSource?>(null) }
    var maxEdge by rememberSaveable { mutableIntStateOf(2048) }
    var quality by rememberSaveable { mutableIntStateOf(82) }
    var format by rememberSaveable { mutableStateOf(PhotoCompressionFormat.Webp) }
    var running by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var requireSmaller by rememberSaveable { mutableStateOf(true) }
    var targetBytes by rememberSaveable { mutableStateOf<Long?>(null) }
    var result by remember { mutableStateOf<CompressionResult?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { chosen ->
        if (chosen != null) {
            if (uri != chosen) source = null
            uri = chosen
            result = null
        }
    }
    fun choosePhoto() {
        runCatching {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure { result = CompressionResult.Unavailable }
    }

    LaunchedEffect(uri, item?.key) {
        val selected = uri
        source = if (selected == null || item?.isVideo == true) null else PhotoCompression.describe(
            context, selected, item?.name, item?.sizeBytes,
        )
    }
    val freeStorageGb = remember(context, uri) {
        runCatching { android.os.StatFs(context.filesDir.path).availableBytes / 1_073_741_824.0 }
            .getOrDefault(Double.NaN)
    }
    val before = source
    val suggestion = suggestedCompression(before?.size, freeStorageGb)
    val saved = result as? CompressionResult.Saved
    ModalBottomSheet(
        onDismissRequest = { if (!running) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        sheetGesturesEnabled = !running,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !running),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Convert & compress", "Konversi & kompres"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = { if (running) job?.cancel() else onDismiss() }) {
                    RayaIcon(R.drawable.ic_close, if (running) t("Cancel", "Batalkan") else t("Close", "Tutup"), Modifier.size(22.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (switchToVideo != null) MediaCompressionTypeSwitch(false, !running, switchToVideo)
                if (before == null) {
                    Text(
                        when {
                            item?.isVideo == true -> t("Choose a photo, not a video.", "Pilih foto, bukan video.")
                            uri != null -> t("Reading photo…", "Membaca foto…")
                            else -> t("Make a smaller or converted copy. The original stays unchanged.",
                                "Buat salinan lebih kecil atau ubah format. Foto asli tetap aman.")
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
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            RayaIcon(R.drawable.ic_photo, null, Modifier.size(21.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            AsyncImage(model = uri, contentDescription = null, modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.Crop)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(before.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall)
                            Text(t("Original · $original", "Asli · $original"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (item == null && saved == null) {
                            IconButton(onClick = ::choosePhoto, enabled = !running) {
                                RayaIcon(R.drawable.ic_photo_album, t("Change photo", "Ganti foto"), Modifier.size(23.dp))
                            }
                        }
                    }
                    if (saved == null) {
                        CompressionOptions(t("Purpose", "Tujuan")) {
                            FilterChip(selected = requireSmaller, onClick = {
                                requireSmaller = true; result = null
                            }, enabled = !running, label = { Text(t("Smaller copy", "Lebih kecil")) })
                            FilterChip(selected = !requireSmaller, onClick = {
                                requireSmaller = false; maxEdge = 4096; targetBytes = null; result = null
                            }, enabled = !running, label = { Text(t("Convert format", "Ubah format")) })
                        }
                        if (!requireSmaller) Text(
                            t("The converted file may be larger. Photos stay within the selected edge and an 8 MP memory cap.",
                              "File hasil konversi bisa lebih besar. Sisi foto mengikuti batas pilihan dan maksimum 8 MP."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (requireSmaller && suggestion != null && (maxEdge != suggestion.maxEdge || quality != suggestion.quality)) {
                            TextButton(enabled = !running, onClick = {
                                maxEdge = suggestion.maxEdge
                                quality = suggestion.quality
                                result = null
                            }) {
                                Text(t("Try ${suggestion.maxEdge} px · ${suggestion.quality}%",
                                    "Coba ${suggestion.maxEdge} px · ${suggestion.quality}%"))
                            }
                        }
                        CompressionOptions(t("Format", "Format")) {
                            PhotoCompressionFormat.entries.forEach { option ->
                                FilterChip(selected = format == option,
                                    onClick = { format = option; result = null }, enabled = !running,
                                    label = { Text(option.label) })
                            }
                        }
                        if (format == PhotoCompressionFormat.Jpeg) Text(
                            t("JPEG fills transparent areas with white.", "Bagian transparan jadi putih di JPEG."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        CompressionOptions(t("Maximum edge", "Sisi terpanjang")) {
                            listOf(1080, 2048, 4096).forEach { option ->
                                FilterChip(selected = option == maxEdge,
                                    onClick = { maxEdge = option; result = null }, enabled = !running,
                                    label = { Text("$option px") })
                            }
                        }
                        if (format != PhotoCompressionFormat.Png) CompressionOptions(t("Quality", "Kualitas")) {
                            listOf(65, 82, 92).forEach { option ->
                                FilterChip(selected = option == quality,
                                    onClick = { quality = option; result = null }, enabled = !running,
                                    label = { Text("$option%") })
                            }
                        }
                        CompressionOptions(t("Target size (optional)", "Target ukuran (opsional)")) {
                            listOf<Long?>(null, 512L * 1024, 1024L * 1024, 2L * 1024 * 1024).forEach { bytes ->
                                FilterChip(selected = targetBytes == bytes, onClick = {
                                    targetBytes = bytes; result = null
                                }, enabled = !running, label = { Text(bytes?.let(::formatSize) ?: t("None", "Tanpa")) })
                            }
                        }
                        if (targetBytes != null) Text(
                            if (format == PhotoCompressionFormat.Png) t("PNG is lossless. Lower the edge if it misses the target.",
                                "PNG tanpa penurunan kualitas. Kecilkan sisi jika target belum tercapai.")
                            else t("Quality may be lowered to reach the target. If it cannot, no copy is saved.",
                                "Kualitas dapat diturunkan untuk mencapai target. Jika gagal, salinan tidak disimpan."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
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
                    CompressionResult.Unsupported -> CompressionOutcome(
                        t("Couldn't compress", "Tidak bisa dikompres"),
                        t("This format or animation isn't supported.", "Format atau animasi ini tidak didukung."),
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
                if (before != null && saved == null && !running && result == null) {
                    Text(
                        t("Original stays unchanged. Actual size appears after encoding.",
                            "Foto asli tidak diubah. Ukuran hasil diketahui setelah diproses."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when {
                running -> TextButton(onClick = { job?.cancel() }, modifier = Modifier.fillMaxWidth()) { Text(t("Cancel", "Batalkan")) }
                saved != null -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = onDismiss) { Text(t("Done", "Selesai")) }
                    Button(onClick = { openSavedMedia(context, saved.uri, format.mimeType) }) {
                        Text(t("Open copy", "Buka salinan"))
                    }
                }
                before != null -> Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !running,
                    onClick = {
                        running = true
                        result = null
                        job = scope.launch {
                            try {
                                val output = PhotoCompression.save(context, before, maxEdge, quality, format, requireSmaller, targetBytes)
                                result = output
                                if (output is CompressionResult.Saved) onSaved()
                            } finally {
                                running = false
                            }
                        }
                    },
                ) { Text(if (running) t("Compressing…", "Mengompres…") else t("Save copy", "Simpan salinan")) }
                item == null -> Button(onClick = ::choosePhoto, modifier = Modifier.fillMaxWidth()) {
                    Text(t("Choose photo", "Pilih foto"))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompressionOptions(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
internal fun CompressionOutcome(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
