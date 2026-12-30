package com.limaraya.raya.feature.tools

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.*
import com.limaraya.raya.ui.theme.Bloom

private const val BATCH_COMPRESS_OWNER = "batch-compress"
internal const val BATCH_PHOTO_LIMIT = 24

/** A missing local revision is distinct from an explicit system picker grant. */
internal fun batchPhotoReferences(selected: List<String>, revisions: List<String>): Map<String, String>? {
    if (selected.distinct().size != selected.size || selected.size > BATCH_PHOTO_LIMIT) return null
    if (revisions.isEmpty()) return emptyMap()
    if (selected.size != revisions.size || revisions.any(String::isBlank)) return null
    return selected.zip(revisions).toMap()
}

internal fun batchCompressionFailure(result: CompressionResult): CopyFailure? = when (result) {
    is CompressionResult.Saved -> null
    is CompressionResult.NotSmaller -> CopyFailure.NotSmaller
    is CompressionResult.TargetMissed -> CopyFailure.TargetMissed
    CompressionResult.OriginalSizeUnknown -> CopyFailure.OriginalSizeUnknown
    CompressionResult.Memory -> CopyFailure.Memory
    CompressionResult.Unsupported -> CopyFailure.Unsupported
    CompressionResult.Unavailable -> CopyFailure.Unavailable
    CompressionResult.SaveFailed -> CopyFailure.Save
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompressBatchPhotoDialog(
    onDismiss: () -> Unit,
    onBackToSingle: () -> Unit,
    items: List<MediaItem>,
    operations: SafeCopyQueue,
) {
    val app = LocalContext.current.applicationContext
    val host = LocalRayaDocumentPicker.current
    var photos by rememberSaveable { mutableStateOf(arrayListOf<Uri>()) }
    var revisions by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var localPicker by rememberSaveable { mutableStateOf(false) }
    var format by rememberSaveable { mutableStateOf(PhotoCompressionFormat.Webp) }
    var edge by rememberSaveable { mutableIntStateOf(2048) }
    var quality by rememberSaveable { mutableIntStateOf(82) }
    var smaller by rememberSaveable { mutableStateOf(true) }
    var target by rememberSaveable { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    fun accept(result: List<Uri>, expected: List<String> = emptyList()) {
        if (result.isEmpty()) return
        val selected = if (expected.isEmpty()) result.distinct() else result
        if (batchPhotoReferences(selected.map(Uri::toString), expected) == null) {
            error = t("Choose up to $BATCH_PHOTO_LIMIT photos again.", "Pilih ulang maksimal $BATCH_PHOTO_LIMIT foto.")
            return
        }
        photos = ArrayList(selected)
        revisions = ArrayList(expected)
        error = null
    }
    RayaPickerResultEffect(BATCH_COMPRESS_OWNER) {
        accept(it.uris)
        host?.clearReopen(BATCH_COMPRESS_OWNER)
    }
    fun systemPicker() {
        if (host?.launch(BATCH_COMPRESS_OWNER, RayaDocumentKind.VisualMultiple, maxItems = BATCH_PHOTO_LIMIT) == true) {
            host.markReopen(BATCH_COMPRESS_OWNER)
        } else error = t("Couldn't open the photo picker.", "Pemilih foto tidak bisa dibuka.")
    }
    fun choose() {
        if (items.any(PickerMediaType.Photos::accepts)) localPicker = true else systemPicker()
    }
    fun dismiss(backToSingle: Boolean = false) {
        host?.cancelOwner(BATCH_COMPRESS_OWNER)
        host?.clearReopen(BATCH_COMPRESS_OWNER)
        if (backToSingle) onBackToSingle() else onDismiss()
    }
    if (!localPicker) ModalBottomSheet(
        onDismissRequest = { dismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RayaSheetHeader(title = t("Batch photos", "Banyak foto"), onClose = { dismiss() })
            Column(Modifier.weight(1f, fill = false).heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("Choose up to $BATCH_PHOTO_LIMIT photos. Originals stay unchanged; copies omit metadata.",
                    "Pilih maksimal $BATCH_PHOTO_LIMIT foto. File asli tetap utuh; metadata tidak disalin."),
                    style = MaterialTheme.typography.bodyMedium)
                RayaSecondaryButton(
                    label = if (photos.isEmpty()) t("Choose photos", "Pilih foto") else
                        t("${photos.size} photos · Change", "${photos.size} foto · Ganti"),
                    onClick = ::choose, modifier = Modifier.fillMaxWidth(),
                )
                ExportChoice(t("Mode", "Mode"), smaller, listOf(true, false), true,
                    label = { if (it) t("Compress", "Kompres") else t("Convert", "Konversi") }) { smaller = it }
                ExportChoice(t("Format", "Format"), format, PhotoCompressionFormat.entries, true, label = { it.label }) { format = it }
                ExportChoice(t("Maximum edge", "Sisi terpanjang"), edge, listOf(1080, 2048, 4096), true,
                    label = { "$it px" }) { edge = it }
                if (format != PhotoCompressionFormat.Png) ExportChoice(t("Quality", "Kualitas"), quality,
                    listOf(65, 82, 92), true, label = { "$it%" }) { quality = it }
                ExportChoice(t("Target per photo", "Target per foto"), target, listOf<Long?>(null, 512L * 1024,
                    1024L * 1024, 2L * 1024 * 1024), true, label = { it?.let(::formatSize) ?: t("Auto", "Otomatis") }) { target = it }
                if (smaller) Text(t("Only copies smaller than the original are saved.", "Hanya salinan yang lebih kecil dari file asli yang disimpan."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { dismiss(backToSingle = true) }) { Text(t("Single photo or video", "Satu foto atau video")) }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            RayaPrimaryButton(label = t("Save copies", "Simpan salinan"), modifier = Modifier.fillMaxWidth(),
                enabled = photos.isNotEmpty(), onClick = {
                    val selected = photos.toList()
                    val refs = batchPhotoReferences(selected.map(Uri::toString), revisions.toList())
                    if (refs == null) {
                        error = t("Select the photos again.", "Pilih ulang foto.")
                        return@RayaPrimaryButton
                    }
                    val outFormat = format; val outEdge = edge; val outQuality = quality
                    val mustShrink = smaller; val outTarget = target
                    val accepted = operations.submit(CopyOperation.PhotoConvert, selected,
                        libraryKey = { uri -> uri.toString().takeIf { refs.isNotEmpty() } }) { uri ->
                        if (uri.scheme != "content" || !pickerInputCurrent(app, uri, refs[uri.toString()]))
                            return@submit CopyFailure.Unavailable
                        val source = PhotoCompression.describe(app, uri)
                        if (!pickerInputCurrent(app, uri, refs[uri.toString()]))
                            return@submit CopyFailure.Unavailable
                        batchCompressionFailure(PhotoCompression.save(app, source, outEdge,
                            outQuality, outFormat, mustShrink, outTarget))
                    }
                    if (accepted) dismiss() else error = t("Finish an active job or clear a result first.", "Selesaikan proses aktif atau bersihkan riwayat dulu.")
                })
        }
    }
    RayaToolMediaPicker(showing = localPicker, items = items, currentRevisions = revisions,
        mediaType = PickerMediaType.Photos, maximum = BATCH_PHOTO_LIMIT,
        onDismiss = { localPicker = false }, onSelect = { chosen ->
            accept(chosen.map { it.uri }, chosen.map { it.pickerLocalReference() })
        }, onBrowseSystem = ::systemPicker)
}
