package com.limaraya.raya.feature.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.CompressionResult
import com.limaraya.raya.data.CompressionSource
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PhotoCompression
import com.limaraya.raya.data.PhotoCompressionFormat
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.t
import kotlinx.coroutines.launch

@Composable
fun CompressPhotoDialog(
    item: MediaItem?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var uri by rememberSaveable(item?.key) { mutableStateOf(item?.uri) }
    var source by remember { mutableStateOf<CompressionSource?>(null) }
    var maxEdge by rememberSaveable { mutableIntStateOf(2048) }
    var quality by rememberSaveable { mutableIntStateOf(82) }
    var format by rememberSaveable { mutableStateOf(PhotoCompressionFormat.Webp) }
    var running by remember { mutableStateOf(false) }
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
    val before = source
    val saved = result as? CompressionResult.Saved
    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text(t("Compress photo", "Kompres foto")) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (before == null) {
                    Text(
                        when {
                            item?.isVideo == true -> t("Choose a photo, not a video.", "Pilih foto, bukan video.")
                            uri != null -> t("Loading photo…", "Memuat foto…")
                            else -> t("Choose a photo to make a smaller copy.", "Pilih foto untuk disalin ke ukuran lebih kecil.")
                        },
                    )
                } else {
                    Text(before.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val size = before.size?.let(::formatSize) ?: t("Unknown", "Tidak diketahui")
                    Text(t("Original: $size", "Asli: $size"))
                    if (saved == null) {
                        if (item == null && !running) {
                            TextButton(onClick = ::choosePhoto) { Text(t("Change photo", "Ganti foto")) }
                        }
                        Text(t("Format", "Format"), style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PhotoCompressionFormat.entries.forEach { option ->
                                FilterChip(
                                    selected = format == option,
                                    onClick = { format = option; result = null },
                                    enabled = !running,
                                    label = { Text(option.label) },
                                )
                            }
                        }
                        if (format == PhotoCompressionFormat.Jpeg) Text(
                            t("Transparent areas become white.", "Bagian transparan jadi putih."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(t("Longest edge (px)", "Sisi terpanjang (px)"), style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1080, 2048, 4096).forEach { option ->
                                FilterChip(
                                    selected = option == maxEdge,
                                    onClick = { maxEdge = option; result = null },
                                    label = { Text(option.toString()) },
                                    enabled = !running,
                                )
                            }
                        }
                        Text(t("Quality", "Kualitas"), style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(65, 82, 92).forEach { option ->
                                FilterChip(
                                    selected = option == quality,
                                    onClick = { quality = option; result = null },
                                    label = { Text(option.toString()) },
                                    enabled = !running,
                                )
                            }
                        }
                    }
                }
                if (running) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("Compressing on this device…", "Mengompres di perangkat…"))
                }
                when (val outcome = result) {
                    is CompressionResult.Saved -> {
                        val output = formatSize(outcome.outputBytes)
                        Text(t("${format.label} copy: $output", "Salinan ${format.label}: $output"))
                        Text(t("Saved to Pictures/Raya. The original is untouched.", "Tersimpan di Pictures/Raya. Foto asli tidak diubah."))
                    }
                    is CompressionResult.NotSmaller -> {
                        val output = formatSize(outcome.outputBytes)
                        Text(t("Result: $output. Not smaller, so nothing was saved. Try a lower setting.",
                            "Hasil: $output. Tidak lebih kecil, jadi tidak disimpan. Coba setelan lebih rendah."))
                    }
                    CompressionResult.Unsupported -> Text(t("This format or animated photo can't be compressed.", "Format ini atau foto animasi tidak bisa dikompres."))
                    CompressionResult.Unavailable -> Text(t("Couldn't open the photo. Pick it again.", "Foto tidak bisa dibuka. Pilih lagi."))
                    CompressionResult.SaveFailed -> Text(t("Couldn't save a copy. Check available storage.", "Salinan gagal disimpan. Cek ruang penyimpanan."))
                    null -> Unit
                }
            }
        },
        confirmButton = {
            when {
                saved != null -> TextButton(onClick = onDismiss) { Text(t("Done", "Selesai")) }
                before != null -> TextButton(
                    enabled = !running,
                    onClick = {
                        running = true
                        scope.launch {
                            try {
                                val output = PhotoCompression.save(context, before, maxEdge, quality, format)
                                result = output
                                if (output is CompressionResult.Saved) onSaved()
                            } finally {
                                running = false
                            }
                        }
                    },
                ) { Text(t("Save copy", "Simpan salinan")) }
                item == null -> TextButton(onClick = ::choosePhoto) { Text(t("Choose photo", "Pilih foto")) }
            }
        },
        dismissButton = {
            if (!running && saved == null) {
                TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) }
            }
        },
    )
}
