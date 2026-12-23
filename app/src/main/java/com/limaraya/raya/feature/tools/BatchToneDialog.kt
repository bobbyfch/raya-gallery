package com.limaraya.raya.feature.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.BatchToneClipboard
import com.limaraya.raya.data.TONE_BATCH_LIMIT
import com.limaraya.raya.data.ToneBatchSummary
import com.limaraya.raya.data.ToneFailure
import com.limaraya.raya.data.runToneBatch
import com.limaraya.raya.data.saveToneCopy
import com.limaraya.raya.data.t
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@Composable
internal fun BatchToneDialog(
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {},
    initialPhotos: List<Uri> = emptyList(),
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val tone by BatchToneClipboard.tone.collectAsState()
    var photos by rememberSaveable { mutableStateOf(ArrayList(initialPhotos.distinct().take(TONE_BATCH_LIMIT))) }
    var limitExceeded by rememberSaveable { mutableStateOf(initialPhotos.distinct().size > TONE_BATCH_LIMIT) }
    var progress by remember { mutableStateOf<ToneBatchSummary?>(null) }
    var running by remember { mutableStateOf(false) }
    var stopRequested by remember { mutableStateOf(false) }
    var pickerFailed by remember { mutableStateOf(false) }
    var batchFailed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(TONE_BATCH_LIMIT),
    ) { result ->
        if (result.isNotEmpty()) {
            val selected = result.distinct()
            photos = ArrayList(selected.take(TONE_BATCH_LIMIT))
            limitExceeded = selected.size > TONE_BATCH_LIMIT
            progress = null
            pickerFailed = false
        }
    }
    fun choosePhotos() {
        runCatching {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure { pickerFailed = true }
    }

    val summary = progress
    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text(t("Paste tone", "Tempel tone")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (tone == null && summary == null) {
                    Text(t("Copy a tone from the photo editor first.", "Salin tone dari editor foto dulu."))
                } else if (summary == null) {
                    Text(t(
                        "Color and effects only, without cropping. Saves JPEG copies; large photos may be resized.",
                        "Hanya warna dan efek, tanpa memotong foto. Salinan JPEG; foto besar bisa diperkecil.",
                    ))
                    if (photos.isEmpty()) {
                        Text(t("Choose up to $TONE_BATCH_LIMIT photos.", "Pilih hingga $TONE_BATCH_LIMIT foto."))
                    } else {
                        Text(t("${photos.size} photos selected", "${photos.size} foto dipilih"),
                            style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                        if (limitExceeded) {
                            Text(t("Only the first $TONE_BATCH_LIMIT will be used.", "Hanya $TONE_BATCH_LIMIT foto pertama yang dipakai."))
                        }
                        TextButton(onClick = ::choosePhotos) { Text(t("Change photos", "Ganti foto")) }
                    }
                }
                if (batchFailed) Text(t("Batch stopped unexpectedly. Check Pictures/Raya before retrying.", "Proses terhenti. Cek Pictures/Raya sebelum mencoba lagi."))
                if (pickerFailed) Text(t("Couldn't open the photo picker.", "Pemilih foto tidak bisa dibuka."))
                if (summary != null) {
                    if (running && summary.total > 0) {
                        LinearProgressIndicator(
                            progress = { summary.processed.toFloat() / summary.total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(t("${summary.processed} of ${summary.total} processed", "${summary.processed} dari ${summary.total} diproses"))
                        if (stopRequested) Text(t("Finishing the current photo…", "Menyelesaikan foto saat ini…"))
                    }
                    Text(t("${summary.saved} copies saved", "${summary.saved} salinan tersimpan"),
                        style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    if (summary.saved > 0) Text("Pictures/Raya",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    if (summary.failedCount > 0) {
                        Text(t("${summary.failedCount} failed.", "${summary.failedCount} gagal."))
                        summary.failed.entries.forEach { (reason, count) ->
                            Text(when (reason) {
                                ToneFailure.Unavailable -> t("$count unavailable", "$count tidak bisa diakses")
                                ToneFailure.Unsupported -> t("$count unsupported or animated", "$count format tidak didukung atau animasi")
                                ToneFailure.Memory -> t("$count not enough memory", "$count gagal karena memori kurang")
                                ToneFailure.Save -> t("$count couldn't be saved", "$count gagal disimpan")
                            })
                        }
                    }
                    if (!running && summary.remaining > 0) {
                        Text(t("${summary.remaining} not processed.", "${summary.remaining} belum diproses."))
                    }
                }
            }
        },
        confirmButton = {
            when {
                running -> TextButton(
                    enabled = !stopRequested,
                    onClick = { stopRequested = true },
                ) { Text(t("Stop after this photo", "Berhenti setelah foto ini")) }
                summary != null -> TextButton(onClick = onDismiss) { Text(t("Done", "Selesai")) }
                tone == null -> TextButton(onClick = onDismiss) { Text(t("Close", "Tutup")) }
                photos.isEmpty() -> TextButton(onClick = ::choosePhotos) { Text(t("Choose photos", "Pilih foto")) }
                else -> TextButton(onClick = {
                    val recipe = tone ?: return@TextButton
                    val selected = photos.toList()
                    running = true
                    stopRequested = false
                    batchFailed = false
                    scope.launch {
                        try {
                            val result = runToneBatch(
                                selected,
                                stopRequested = { stopRequested },
                                onProgress = { progress = it },
                            ) { saveToneCopy(context, it, recipe) }
                            if (result.saved > 0) onSaved()
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            batchFailed = true
                            if ((progress?.saved ?: 0) > 0) onSaved()
                        } finally {
                            running = false
                        }
                    }
                }) { Text(t("Save copies", "Simpan salinan")) }
            }
        },
        dismissButton = {
            if (!running && summary == null && tone != null) {
                TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) }
            }
        },
    )
}
