package com.limaraya.raya.feature.tools
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.data.SafeCopyQueue
import com.limaraya.raya.ui.components.RayaPickerResultEffect

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.CachePolicy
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.canVerifySmallerCopy
import com.limaraya.raya.data.t
import com.limaraya.raya.feature.video.VideoCompressionCodec
import com.limaraya.raya.feature.video.VideoCompressionResult
import com.limaraya.raya.feature.video.VideoCompressionSource
import com.limaraya.raya.feature.video.availableVideoCompressionCodecs
import com.limaraya.raya.feature.video.describeVideoCompression
import com.limaraya.raya.feature.video.planVideoCompression
import com.limaraya.raya.feature.video.saveVideoCompression
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaSegmented
import com.limaraya.raya.ui.components.RayaSheetHeader
import com.limaraya.raya.ui.components.RayaToolMediaPicker
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PickerMediaType
import com.limaraya.raya.data.pickerInputCurrent
import com.limaraya.raya.data.pickerLocalReference
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One Tools tile, two media workflows. Viewer photo compression remains directly accessible. */
@Composable
internal fun CompressMediaDialog(onDismiss: () -> Unit, onSaved: () -> Unit = {}, items: List<MediaItem> = emptyList(),
                                 operations: SafeCopyQueue? = null) {
    var video by rememberSaveable { mutableStateOf(false) }
    val host = LocalRayaDocumentPicker.current
    var batch by rememberSaveable { mutableStateOf(host?.reopenWaiting("batch-compress") == true) }
    if (batch && operations != null) CompressBatchPhotoDialog(onDismiss, { batch = false }, items, operations)
    else if (video) CompressVideoDialog(onDismiss, onSaved, switchToPhoto = { video = false }, items = items)
    else CompressPhotoDialog(item = null, onDismiss = onDismiss, onSaved = onSaved, switchToVideo = { video = true }, items = items,
        switchToBatch = if (operations != null) ({ batch = true }) else null)
}

@Composable
internal fun MediaCompressionTypeSwitch(video: Boolean, enabled: Boolean, switchType: () -> Unit) {
    RayaSegmented(
        options = listOf(false to t("Photo", "Foto"), true to t("Video", "Video")),
        selected = video,
        enabled = enabled,
        onSelect = { option -> if (option != video) switchType() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompressVideoDialog(
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {},
    switchToPhoto: (() -> Unit)? = null,
    initialUri: Uri? = null,
    items: List<MediaItem> = emptyList(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by rememberSaveable(initialUri) { mutableStateOf(initialUri) }
    var source by remember { mutableStateOf<VideoCompressionSource?>(null) }
    var reading by remember { mutableStateOf(false) }
    var selectionRevision by remember { mutableIntStateOf(0) }
    var cancelled by remember { mutableStateOf(false) }
    var codecs by remember { mutableStateOf<List<VideoCompressionCodec>?>(null) }
    var codec by rememberSaveable { mutableStateOf(VideoCompressionCodec.Avc) }
    var shortSide by rememberSaveable { mutableIntStateOf(720) }
    var targetBytes by rememberSaveable { mutableStateOf<Long?>(null) }
    var requireSmaller by rememberSaveable { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var result by remember { mutableStateOf<VideoCompressionResult?>(null) }
    var localPicker by rememberSaveable { mutableStateOf(false) }
    var localRevision by rememberSaveable { mutableStateOf<String?>(null) }
    fun acceptVideo(selected: Uri?, revision: String? = null) {
        if (selected != null) {
            source = null
            reading = true
            uri = selected
            localRevision = revision
            selectionRevision++
            result = null
            cancelled = false
        }
    }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaPickerResultEffect("compress-video") { acceptVideo(it.uri) }
    fun chooseSystemVideo() {
        val launched = pickerHost?.launch(
            "compress-video", RayaDocumentKind.VisualVideo,
        ) == true
        if (!launched) result = VideoCompressionResult.Unavailable
    }
    fun chooseVideo() {
        if (items.any(PickerMediaType.Videos::accepts)) localPicker = true else chooseSystemVideo()
    }

    LaunchedEffect(Unit) {
        val available = availableVideoCompressionCodecs()
        codecs = available
        if (codec !in available) available.firstOrNull()?.let { codec = it }
    }
    LaunchedEffect(uri, selectionRevision, localRevision) {
        val selected = uri
        reading = selected != null
        source = null
        try {
            if (selected != null) {
                if (!pickerInputCurrent(context, selected, localRevision)) {
                    result = VideoCompressionResult.Unavailable
                    return@LaunchedEffect
                }
                source = describeVideoCompression(context, selected)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            result = VideoCompressionResult.Unavailable
        } finally {
            reading = false
        }
    }
    val before = source
    val plan = before?.let {
        planVideoCompression(it.width, it.height, it.durationMs, it.size,
            shortSide, codec, targetBytes, requireSmaller, it.hasAudio)
    }
    val saved = result as? VideoCompressionResult.Saved
    if (!localPicker) ModalBottomSheet(
        onDismissRequest = { if (!running) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        sheetGesturesEnabled = !running,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !running),
        dragHandle = null,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RayaSheetHeader(
                title = t("Convert & compress", "Konversi & kompres"),
                onClose = { if (running) job?.cancel() else onDismiss() },
                closeContentDescription = if (running) t("Cancel", "Batalkan") else t("Close", "Tutup"),
            )
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 520.dp).clipToBounds()
                .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (switchToPhoto != null) MediaCompressionTypeSwitch(true, !running, switchToPhoto)
                if (before == null) {
                    Text(when {
                        reading -> t("Reading video…", "Membaca video…")
                        uri != null -> t("Can't read this video. Check access or choose another.", "Video tidak terbaca. Cek akses atau pilih yang lain.")
                        else -> t("Keep the original and export an MP4 copy on this device.", "Video asli tetap aman. Ekspor salinan MP4 di perangkat ini.")
                    }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val thumbnail = remember(before.uri, selectionRevision, localRevision, context) {
                            ImageRequest.Builder(context).data(before.uri).size(160, 160)
                                .memoryCachePolicy(CachePolicy.DISABLED).diskCachePolicy(CachePolicy.DISABLED).build()
                        }
                        Box(Modifier.size(60.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                            RayaIcon(R.drawable.ic_movie, null, Modifier.size(24.dp))
                            AsyncImage(model = thumbnail, contentDescription = null, modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.Crop)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(before.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                            val size = before.size?.let(::formatSize) ?: t("Size unknown", "Ukuran tidak diketahui")
                            Text(size + " · " + before.width + " × " + before.height + " · " + videoDurationLabel(before.durationMs),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (saved == null) IconButton(enabled = !running, onClick = ::chooseVideo) {
                            RayaIcon(R.drawable.ic_raya_arrows_left_right_light, t("Replace video", "Ganti video"))
                        }
                    }
                    if (saved == null) {
                        ExportChoice(t("Mode", "Mode"), requireSmaller, listOf(true, false), !running,
                            label = { if (it) t("Compress", "Kompres") else t("Convert", "Konversi") }) {
                            requireSmaller = it; result = null
                        }
                        ExportChoice(t("Format", "Format"), codec, VideoCompressionCodec.entries, !running,
                            label = { "MP4 · " + it.label }, optionEnabled = { codecs?.contains(it) == true }) {
                            codec = it; result = null
                        }
                        ExportChoice(t("Max resolution", "Resolusi maks."), shortSide, listOf(480, 720, 1080), !running,
                            label = { "${it}p" }) { shortSide = it; result = null }
                        ExportChoice(t("Approx. size", "Perkiraan ukuran"), targetBytes,
                            listOf<Long?>(null, 10L * 1024 * 1024, 25L * 1024 * 1024, 50L * 1024 * 1024), !running,
                            label = { it?.let(::formatSize) ?: t("Auto", "Otomatis") }) { targetBytes = it; result = null }
                        if (codecs == null || codecs?.isEmpty() == true) Text(
                            if (codecs == null) t("Checking encoders…", "Memeriksa encoder…")
                            else t("No compatible video encoder.", "Encoder video tidak didukung."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!canVerifySmallerCopy(before.size, requireSmaller)) Text(
                            t("Original size is unknown. Choose Convert to save without verifying a smaller size.",
                                "Ukuran file asli tidak diketahui. Pilih Konversi jika tidak perlu memastikan lebih kecil."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        )
                        if (plan != null) {
                            val estimate = formatSize(plan.estimatedBytes)
                            val target = targetBytes
                            val resolution = "${plan.shortSide}p"
                            CompressionOutcome(t("Estimate · $resolution · $estimate", "Perkiraan · $resolution · $estimate"),
                                if (target != null && plan.estimatedBytes > target)
                                    t("This target is too small for the minimum bitrate at this duration. Raise the target.",
                                        "Target terlalu kecil untuk durasi dan bitrate minimum. Naikkan target.")
                                else t("Actual size and HDR support depend on the device.", "Ukuran hasil dan HDR bergantung pada perangkat."))
                        }
                    }
                }
                if (running) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("Encoding locally… You can cancel.", "Memproses di perangkat… Bisa dibatalkan."),
                        style = MaterialTheme.typography.bodySmall)
                }
                if (cancelled) Text(t("Export stopped. Check Movies/Raya for any completed copy.",
                    "Ekspor dihentikan. Cek Movies/Raya jika ada salinan yang sudah selesai."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                when (val done = result) {
                    is VideoCompressionResult.Saved -> {
                        val target = targetBytes
                        val targetMiss = target != null && done.bytes > target
                        CompressionOutcome("MP4 · " + done.codec.label + " · " + formatSize(done.bytes),
                            if (targetMiss) t("Saved above target · Movies/Raya · Original unchanged.",
                                "Tersimpan melebihi target · Movies/Raya · Asli tetap aman.")
                            else t("Saved · Movies/Raya · Original unchanged.", "Tersimpan · Movies/Raya · Asli tetap aman."))
                    }
                    is VideoCompressionResult.NotSmaller -> CompressionOutcome(
                        t("No copy saved", "Tidak ada salinan"),
                        formatSize(done.outputBytes) + " · " + t("Not smaller. Try a lower resolution or target.",
                            "Tidak lebih kecil. Coba resolusi atau target lebih rendah."))
                    VideoCompressionResult.OriginalSizeUnknown -> CompressionOutcome(
                        t("Original size unknown", "Ukuran asli tidak diketahui"),
                        t("Choose Convert or another video.", "Pilih Konversi atau video lain."),
                    )
                    VideoCompressionResult.Unavailable -> CompressionOutcome(t("Video unavailable", "Video tidak tersedia"),
                        t("Choose it again or check access.", "Pilih lagi atau cek akses."))
                    VideoCompressionResult.Unsupported -> CompressionOutcome(t("Couldn't encode", "Gagal memproses"),
                        t("Try H.264 or a lower resolution. This input or codec may be unsupported.", "Coba H.264 atau resolusi lebih kecil. Format atau codec mungkin tidak didukung."))
                    VideoCompressionResult.SaveFailed -> CompressionOutcome(t("Couldn't save", "Gagal menyimpan"),
                        t("Check free storage.", "Cek ruang penyimpanan."))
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
                        onClick = { openSavedMedia(context, saved.uri, "video/mp4") },
                        modifier = Modifier.weight(1f),
                    )
                }
                before != null && plan != null -> RayaPrimaryButton(
                    label = t("Save copy", "Simpan salinan"),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = codecs?.contains(codec) == true && canVerifySmallerCopy(before.size, requireSmaller),
                    onClick = {
                        result = null
                        cancelled = false
                        running = true
                        val expected = localRevision
                        val selected = uri
                        job = scope.launch {
                            try {
                                if (selected == null || !pickerInputCurrent(context, selected, expected)) {
                                    source = null
                                    result = VideoCompressionResult.Unavailable
                                    return@launch
                                }
                                val output = saveVideoCompression(context.applicationContext, before, plan, codec, requireSmaller)
                                result = output
                                if (output is VideoCompressionResult.Saved) onSaved()
                            } catch (cancel: CancellationException) {
                                cancelled = true
                                throw cancel
                            } catch (_: Exception) {
                                result = VideoCompressionResult.SaveFailed
                            } finally {
                                running = false
                            }
                        }
                    },
                )
                else -> RayaPrimaryButton(
                    label = t("Choose video", "Pilih video"),
                    onClick = ::chooseVideo,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !reading,
                )
            }
        }
    }
    RayaToolMediaPicker(
        showing = localPicker && !running, items = items, currentRevisions = listOfNotNull(localRevision),
        mediaType = PickerMediaType.Videos, maximum = 1,
        onDismiss = { localPicker = false }, onSelect = { rows ->
            rows.firstOrNull()?.let { acceptVideo(it.uri, it.pickerLocalReference()) }
        },
        onBrowseSystem = ::chooseSystemVideo,
    )
}

private fun videoDurationLabel(ms: Long): String {
    val seconds = ms / 1000
    val minutes = seconds / 60
    return minutes.toString() + ":" + (seconds % 60).toString().padStart(2, '0')
}
