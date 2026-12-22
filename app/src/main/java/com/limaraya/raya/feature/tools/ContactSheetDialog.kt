package com.limaraya.raya.feature.tools

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.CONTACT_SHEET_LIMIT
import com.limaraya.raya.data.ContactSheetCaption
import com.limaraya.raya.data.ContactSheetOptions
import com.limaraya.raya.data.ContactSheetPaper
import com.limaraya.raya.data.ContactSheetPhotoError
import com.limaraya.raya.data.ContactSheetStopped
import com.limaraya.raya.data.ContactSheets
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SheetPreview(val revision: Int, val options: ContactSheetOptions, val bitmap: Bitmap)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ContactSheetDialog(onDismiss: () -> Unit, onSaved: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photos by rememberSaveable { mutableStateOf(arrayListOf<Uri>()) }
    var paper by rememberSaveable { mutableStateOf(ContactSheetPaper.Portrait) }
    var caption by rememberSaveable { mutableStateOf(ContactSheetCaption.Number) }
    var columns by rememberSaveable { mutableIntStateOf(3) }
    val options = ContactSheetOptions(paper, columns, caption)
    var preview by remember { mutableStateOf<SheetPreview?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    val readyPreview = preview?.takeIf { it.revision == revision && it.options == options }?.bitmap
    var previewError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saved by rememberSaveable { mutableStateOf<Uri?>(null) }
    var running by remember { mutableStateOf(false) }
    var completed by remember { mutableIntStateOf(0) }
    var stopping by remember { mutableStateOf(false) }
    val stop = remember { AtomicBoolean(false) }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(CONTACT_SHEET_LIMIT),
    ) { result ->
        if (result.isNotEmpty()) {
            val chosen = result.distinct()
            if (chosen.size > CONTACT_SHEET_LIMIT) {
                message = t("Choose at most $CONTACT_SHEET_LIMIT photos.", "Pilih maksimal $CONTACT_SHEET_LIMIT foto.")
            } else {
                photos = ArrayList(chosen)
                revision++
                saved = null
                message = null
            }
        }
    }
    fun choosePhotos() {
        runCatching {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure { message = t("Couldn't open the photo picker.", "Pemilih foto tidak bisa dibuka.") }
    }
    fun explain(error: ContactSheetPhotoError): String {
        val number = error.index + 1
        return if (error.unavailable) t("Photo $number is no longer accessible. Choose photos again.",
            "Foto $number tidak bisa diakses. Pilih foto lagi.")
        else t("Photo $number cannot be decoded or is animated. Choose still photos.",
            "Foto $number tidak dapat dibuka atau berupa animasi. Pilih foto diam.")
    }
    LaunchedEffect(photos, options, revision) {
        val requestRevision = revision
        val requestOptions = options
        preview = null
        previewError = null
        if (photos.isNotEmpty()) {
            try {
                preview = SheetPreview(requestRevision, requestOptions,
                    ContactSheets.preview(context.applicationContext, photos.toList(), requestOptions))
            } catch (e: CancellationException) {
                throw e
            } catch (e: ContactSheetPhotoError) {
                previewError = explain(e)
            } catch (_: OutOfMemoryError) {
                previewError = t("Not enough memory for the preview.", "Memori tidak cukup untuk pratinjau.")
            } catch (_: Exception) {
                previewError = t("Couldn't create the preview.", "Pratinjau gagal dibuat.")
            }
        }
    }

    val receipt = saved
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
                Text(t("Contact sheet", "Lembar foto"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall)
                IconButton(enabled = !running, onClick = onDismiss) {
                    RayaIcon(R.drawable.ic_close, t("Close", "Tutup"), Modifier.size(22.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (photos.isEmpty()) {
                    Text(t("Create a printable sheet from up to $CONTACT_SHEET_LIMIT photos, with optional numbers or names.",
                        "Buat lembar siap cetak hingga $CONTACT_SHEET_LIMIT foto, dengan opsi nomor atau nama."),
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(t("${photos.size} photos", "${photos.size} foto"), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = ::choosePhotos, enabled = !running && receipt == null) {
                            Text(t("Change", "Ganti"))
                        }
                    }
                    val currentPreview = readyPreview
                    if (currentPreview != null) {
                        Image(currentPreview.asImageBitmap(),
                            contentDescription = t("Contact sheet preview, ${photos.size} photos", "Pratinjau lembar, ${photos.size} foto"),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 230.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(6.dp),
                            contentScale = ContentScale.Fit)
                    } else if (previewError == null && receipt == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(t("Preparing preview…", "Menyiapkan pratinjau…"),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    previewError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (receipt == null) {
                        Text(t("A4 proportions", "Rasio A4"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ContactSheetPaper.entries.forEach { mode ->
                                FilterChip(selected = paper == mode, enabled = !running, onClick = {
                                    paper = mode; message = null
                                }, label = { Text(if (mode == ContactSheetPaper.Portrait) t("Portrait", "Potret") else t("Landscape", "Lanskap")) })
                            }
                        }
                        Text(t("Columns", "Kolom"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (2..4).forEach { count ->
                                FilterChip(selected = columns == count, enabled = !running, onClick = {
                                    columns = count; message = null
                                }, label = { Text(count.toString()) })
                            }
                        }
                        Text(t("Caption", "Label"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ContactSheetCaption.entries.forEach { mode ->
                                FilterChip(selected = caption == mode, enabled = !running, onClick = {
                                    caption = mode; message = null
                                }, label = { Text(when (mode) {
                                    ContactSheetCaption.Number -> t("Number", "Nomor")
                                    ContactSheetCaption.Filename -> t("Filename", "Nama file")
                                    ContactSheetCaption.Both -> t("Both", "Keduanya")
                                    ContactSheetCaption.None -> t("None", "Tanpa label")
                                }) })
                            }
                        }
                        Text(t("JPEG · ${paper.width} × ${paper.height} px · Originals unchanged",
                            "JPEG · ${paper.width} × ${paper.height} px · Foto asli tidak diubah"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(t("Sheet saved to Pictures/Raya.", "Lembar tersimpan di Pictures/Raya."),
                            style = MaterialTheme.typography.titleSmall)
                    }
                }
                if (running) {
                    LinearProgressIndicator(progress = { completed.toFloat() / photos.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                    Text(if (stopping) t("Stopping safely…", "Menghentikan dengan aman…")
                        else if (completed == photos.size) t("Saving JPEG…", "Menyimpan JPEG…")
                        else t("$completed of ${photos.size} photos", "$completed dari ${photos.size} foto"),
                        style = MaterialTheme.typography.bodySmall)
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            when {
                running -> TextButton(enabled = !stopping, modifier = Modifier.fillMaxWidth(), onClick = {
                    stop.set(true); stopping = true
                }) { Text(t("Cancel export", "Batalkan ekspor")) }
                receipt != null -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onClick = { openSavedMedia(context, receipt, "image/jpeg") }) { Text(t("Open", "Buka")) }
                    Button(onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "image/jpeg"
                            putExtra(Intent.EXTRA_STREAM, receipt)
                            clipData = ClipData.newRawUri("Raya contact sheet", receipt)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, null)) }.onFailure {
                            message = t("Open the copy in Pictures/Raya to share it.", "Buka salinan di Pictures/Raya untuk membagikannya.")
                        }
                    }) { Text(t("Share", "Bagikan")) }
                }
                photos.isEmpty() -> Button(onClick = ::choosePhotos, modifier = Modifier.fillMaxWidth()) {
                    Text(t("Choose photos", "Pilih foto"))
                }
                else -> Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = readyPreview != null && previewError == null,
                    onClick = {
                        val chosen = photos.toList()
                        val exportOptions = options
                        running = true
                        stop.set(false)
                        stopping = false
                        completed = 0
                        message = null
                        scope.launch {
                            try {
                                saved = ContactSheets.save(context.applicationContext, chosen, exportOptions,
                                    stopRequested = stop::get, onProgress = { done ->
                                        withContext(Dispatchers.Main.immediate) { completed = done }
                                    })
                                onSaved()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: ContactSheetStopped) {
                                message = t("Export canceled. No sheet was published.", "Ekspor dibatalkan. Lembar tidak diterbitkan.")
                            } catch (e: ContactSheetPhotoError) {
                                message = explain(e)
                            } catch (_: OutOfMemoryError) {
                                message = t("Not enough memory. Try again after closing other apps.",
                                    "Memori tidak cukup. Coba lagi setelah menutup aplikasi lain.")
                            } catch (_: Exception) {
                                message = t("Couldn't save the sheet. Check storage and photo access.",
                                    "Lembar gagal disimpan. Cek penyimpanan dan akses foto.")
                            } finally {
                                running = false
                                stopping = false
                            }
                        }
                    },
                ) { Text(t("Save sheet", "Simpan lembar")) }
            }
        }
    }
}
