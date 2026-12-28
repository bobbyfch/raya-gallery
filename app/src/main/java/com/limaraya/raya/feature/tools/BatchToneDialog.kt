package com.limaraya.raya.feature.tools

import android.net.Uri
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.uris
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PickerMediaType
import com.limaraya.raya.data.pickerLocalReference
import com.limaraya.raya.data.pickerInputCurrent
import com.limaraya.raya.ui.components.RayaToolMediaPicker
import com.limaraya.raya.data.BatchToneClipboard
import com.limaraya.raya.data.TONE_BATCH_LIMIT
import com.limaraya.raya.data.CopyFailure
import com.limaraya.raya.data.CopyOperation
import com.limaraya.raya.data.SafeCopyQueue
import com.limaraya.raya.data.ToneFailure
import com.limaraya.raya.data.saveToneCopy
import com.limaraya.raya.data.t

@Composable
internal fun BatchToneDialog(
    onDismiss: () -> Unit,
    operations: SafeCopyQueue,
    initialPhotos: List<Uri> = emptyList(),
    items: List<MediaItem> = emptyList(),
) {
    val context = LocalContext.current.applicationContext
    val tone by BatchToneClipboard.tone.collectAsStateWithLifecycle()
    var photos by rememberSaveable { mutableStateOf(ArrayList(initialPhotos.distinct().take(TONE_BATCH_LIMIT))) }
    var limitExceeded by rememberSaveable { mutableStateOf(initialPhotos.distinct().size > TONE_BATCH_LIMIT) }
    var pickerFailed by remember { mutableStateOf(false) }
    var queueFull by remember { mutableStateOf(false) }
    var localPicker by rememberSaveable { mutableStateOf(false) }
    // A local reference is saved in the same order as the selected URIs.
    // The empty list denotes selections from the system picker.
    var localRevisions by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    fun acceptPhotos(result: List<Uri>, revisions: List<String> = emptyList()) {
        if (result.isNotEmpty()) {
            val selected = result.distinct()
            photos = ArrayList(selected.take(TONE_BATCH_LIMIT))
            localRevisions = ArrayList(revisions.take(TONE_BATCH_LIMIT))
            limitExceeded = selected.size > TONE_BATCH_LIMIT
            queueFull = false
            pickerFailed = false
        }
    }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaPickerResultEffect("batch-tone") { acceptPhotos(it.uris) }
    fun chooseSystemPhotos() {
        val launched = pickerHost?.launch(
            "batch-tone", RayaDocumentKind.VisualMultiple, maxItems = TONE_BATCH_LIMIT,
        ) == true
        if (!launched) pickerFailed = true
    }
    // Explicit dismiss cancels a pending/returned pick; disposal by an
    // immediate lock must not (the broker holds the result above the gate).
    fun dismiss() {
        pickerHost?.cancelOwner("batch-tone")
        onDismiss()
    }

    fun choosePhotos() {
        if (items.any(PickerMediaType.Photos::accepts)) localPicker = true else chooseSystemPhotos()
    }

    if (!localPicker) RayaAlertDialog(
        onDismissRequest = ::dismiss,
        title = { Text(t("Paste tone", "Tempel tone")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (tone == null) {
                    Text(t("Copy a tone from the photo editor first.", "Salin tone dari editor foto dulu."))
                } else {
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
                if (queueFull) Text(t("Finish an active job or clear a result first.", "Selesaikan proses aktif atau bersihkan riwayat dulu."))
                if (pickerFailed) Text(t("Couldn't open the photo picker.", "Pemilih foto tidak bisa dibuka."))

            }
        },
        confirmButton = {
            when {
                tone == null -> TextButton(onClick = ::dismiss) { Text(t("Close", "Tutup")) }
                photos.isEmpty() -> TextButton(onClick = ::choosePhotos) { Text(t("Choose photos", "Pilih foto")) }
                else -> TextButton(onClick = {
                    val recipe = tone ?: return@TextButton
                    val selected = photos.toList()
                    val expected = localRevisions.toList()
                    val references = selected.zip(expected).toMap()
                    val accepted = operations.submit(
                        CopyOperation.PasteTone, selected,
                        // Explicit Android Photo Picker grants are independent.
                        // Only local selection snapshots belong to gallery permission.
                        libraryKey = { uri -> uri.toString().takeIf { expected.isNotEmpty() } },
                    ) { uri ->
                        // A nonempty but incomplete revision list is an invalid restored state.
                        if (expected.isNotEmpty() && (references.size != selected.size ||
                                !pickerInputCurrent(context, uri, references[uri]))) return@submit CopyFailure.Unavailable
                        when (saveToneCopy(context, uri, recipe)) {
                            null -> null
                            ToneFailure.Unavailable -> CopyFailure.Unavailable
                            ToneFailure.Unsupported -> CopyFailure.Unsupported
                            ToneFailure.Memory -> CopyFailure.Memory
                            ToneFailure.Save -> CopyFailure.Save
                        }
                    }
                    if (accepted) dismiss() else queueFull = true
                }) { Text(t("Save copies", "Simpan salinan")) }
            }
        },
        dismissButton = {
            if (tone != null) {
                TextButton(onClick = ::dismiss) { Text(t("Cancel", "Batal")) }
            }
        },
    )
    RayaToolMediaPicker(
        showing = localPicker, items = items, currentRevisions = localRevisions,
        mediaType = PickerMediaType.Photos, maximum = TONE_BATCH_LIMIT,
        onDismiss = { localPicker = false }, onSelect = { chosen ->
            acceptPhotos(chosen.map { it.uri }, chosen.map { it.pickerLocalReference() })
        },
        onBrowseSystem = ::chooseSystemPhotos,
    )
}
