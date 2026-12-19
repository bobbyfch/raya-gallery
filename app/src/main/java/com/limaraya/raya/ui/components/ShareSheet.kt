package com.limaraya.raya.ui.components

import com.limaraya.raya.data.t

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.ShareMode
import com.limaraya.raya.data.Trace
import com.limaraya.raya.data.makeShareCopy
import com.limaraya.raya.data.readMediaInfo
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.coroutines.coroutineContext

/** Badge jejak merah ala Sirna. */
@Composable
fun TraceBadge(trace: Trace, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RayaIcon(
            when {
                trace.label.startsWith("AI") || trace.label.contains("C2PA") ->
                    R.drawable.ic_auto_awesome
                trace.label.contains("GPS") -> R.drawable.ic_location_on
                else -> R.drawable.ic_shield
            },
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onErrorContainer,
        )
        Column {
            Text(
                traceDisplayLabel(trace.label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                traceDisplayDetail(trace.detail),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

/** Label jejak internal (Indonesia) -> tampil dwibahasa. */
private fun traceDisplayLabel(label: String): String = when {
    label == "Lokasi GPS" -> t("GPS location", "Lokasi GPS")
    label == "Label AI / C2PA" -> t("AI / C2PA label", "Label AI / C2PA")
    label == "Metadata XMP" -> t("XMP metadata", "Metadata XMP")
    label == "Metadata IPTC" -> t("IPTC metadata", "Metadata IPTC")
    label == "Info perangkat" -> t("Device info", "Info perangkat")
    else -> label
}

private fun traceDisplayDetail(detail: String): String = when {
    detail.startsWith("Sumber AI terdeteksi") -> detail.replace(
        "Sumber AI terdeteksi dari metadata",
        t("AI source detected from metadata", "Sumber AI terdeteksi dari metadata"),
    )
    detail.startsWith("Koordinat tersimpan") -> detail.replace(
        "Koordinat tersimpan di EXIF",
        t("Coordinates stored in EXIF", "Koordinat tersimpan di EXIF"),
    )
    detail == "Content Credentials / penanda AI terdeteksi di file" -> t(
        "Content Credentials / AI marker detected in the file",
        "Content Credentials / penanda AI terdeteksi di file",
    )
    detail == "Blok XMP tersimpan di file" ->
        t("XMP block stored in the file", "Blok XMP tersimpan di file")
    detail == "Blok IPTC/Photoshop tersimpan di file" ->
        t("IPTC/Photoshop block stored in the file", "Blok IPTC/Photoshop tersimpan di file")
    detail == "Penanda GPS ditemukan di metadata file" ->
        t("GPS marker found in file metadata", "Penanda GPS ditemukan di metadata file")
    detail == "Merek/model kamera ada di EXIF" ->
        t("Camera make/model is in EXIF", "Merek/model kamera ada di EXIF")
    detail == "Koordinat masih ada di EXIF" ->
        t("Coordinates are still in EXIF", "Koordinat masih ada di EXIF")
    else -> detail
}

fun shareUris(context: Context, uris: List<Uri>, mimeTypes: List<String>) {
    if (uris.isEmpty()) return
    val mimes = mimeTypes.map { it.ifBlank { "*/*" } }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = mimes.firstOrNull() ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = when {
                mimes.all { it.startsWith("image/") } -> "image/*"
                mimes.all { it.startsWith("video/") } -> "video/*"
                else -> "*/*"
            }
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // FLAG_GRANT saja tidak selalu memberi izin baca untuk semua URI
    // di SEND_MULTIPLE; ClipData memastikan tiap URI ikut ter-grant.
    val clip = ClipData.newUri(context.contentResolver, "media", uris.first())
    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
    intent.clipData = clip
    runCatching {
        context.startActivity(Intent.createChooser(intent, t("Share via", "Bagikan lewat")))
    }
}

/**
 * Sheet Share Aman satu pintu: deteksi jejak dulu, pilih Asli/Aman,
 * baru chooser sistem. Mode Aman mengirim salinan bersih (foto);
 * video belum bisa dibersihkan lokal dan ditandai apa adanya.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(
    items: List<MediaItem>,
    defaultMode: ShareMode,
    settings: RayaSettings = RayaSettings(),
    onDismiss: () -> Unit,
    onShared: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(defaultMode) }
    var traces by remember { mutableStateOf<List<Trace>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var confirmOriginal by remember { mutableStateOf(false) }
    // Salinan yang sudah dibuat tetapi belum dikirim karena ada yang
    // gagal/masih berjejak: pengguna harus menekan sekali lagi.
    var prepared by remember {
        mutableStateOf<Pair<List<Uri>, List<String>>?>(null)
    }
    val hasVideo = items.any { it.isVideo }

    // Pindai SEMUA item (dulu hanya 24 pertama, item ke-25 ber-GPS
    // lolos dari peringatan) dengan paralelisme terbatas.
    LaunchedEffect(items.map { it.key }) {
        traces = null
        val found = LinkedHashMap<String, Trace>()
        val semaphore = Semaphore(6)
        val perItem = coroutineScope {
            items.map { item ->
                async {
                    semaphore.withPermit { readMediaInfo(context, item).traces }
                }
            }.awaitAll()
        }
        perItem.forEach { list -> list.forEach { found[it.label] = it } }
        traces = found.values.toList()
    }

    ModalBottomSheet(
        // Menutup sheet di tengah pembuatan salinan membatalkan scope
        // dan dulu bisa memunculkan chooser dari keadaan setengah jadi.
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RayaIcon(
                    R.drawable.ic_verified_user,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    if (items.size == 1) t("Share", "Bagikan") else t("Share ${items.size} items", "Bagikan ${items.size} item"),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Spacer(Modifier.height(14.dp))

            when {
                traces == null -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(t("Checking the file for traces…", "Memeriksa jejak di file…"))
                }
                traces!!.isEmpty() -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RayaIcon(
                        R.drawable.ic_check_circle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(t("No GPS/AI-label traces detected.", "Tidak ada jejak GPS/label AI yang terdeteksi."))
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    traces!!.forEach { TraceBadge(it, Modifier.fillMaxWidth()) }
                }
            }

            Spacer(Modifier.height(18.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ShareMode.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mode == option,
                        enabled = !busy,
                        onClick = {
                            mode = option
                            confirmOriginal = false
                            prepared = null
                            status = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index, ShareMode.entries.size,
                        ),
                        icon = {
                            RayaIcon(
                                if (option == ShareMode.Asli) R.drawable.ic_photo
                                else R.drawable.ic_shield,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        },
                    ) {
                        Text(option.label)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                when (mode) {
                    ShareMode.Aman ->
                        t("A copy without GPS/EXIF/XMP/IPTC/AI labels, with a neutral ", "Salinan tanpa GPS/EXIF/XMP/IPTC/label AI, nama file ") +
                            t("file name. The original is untouched.", "dinetralkan. File asli tidak disentuh.") +
                            if (hasVideo) {
                                t(" Videos cannot be cleaned locally yet, ", " Video belum bisa dibersihkan lokal, ") +
                                    t("they are sent as-is.", "dikirim apa adanya.")
                            } else {
                                ""
                            }
                    ShareMode.Asli ->
                        t("The file as-is, including its metadata.", "File apa adanya, termasuk metadata di dalamnya.")
                    ShareMode.AmanPlus ->
                        t(
                            "Like Safe, plus resized to ${settings.amanPlusMaxSide}px, " +
                                "quality ${settings.amanPlusQuality}, format " +
                                "${settings.amanPlusFormat.label}. Original untouched.",
                            "Seperti Aman, plus diperkecil maks ${settings.amanPlusMaxSide}px, " +
                                "kualitas ${settings.amanPlusQuality}, format " +
                                "${settings.amanPlusFormat.label}. File asli tidak disentuh.",
                        ) +
                            if (hasVideo) {
                                t(" Videos cannot be cleaned locally yet and are sent as-is.", " Video belum bisa dibersihkan lokal, dikirim apa adanya.")
                            } else {
                                ""
                            }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            status?.let {
                Spacer(Modifier.height(10.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(18.dp))
            Button(
                enabled = !busy && items.isNotEmpty() && traces != null,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val ready = prepared
                    if (ready != null) {
                        prepared = null
                        shareUris(context, ready.first, ready.second)
                        onShared()
                        onDismiss()
                        return@Button
                    }
                    val gpsTrace = traces?.any {
                        it.label.contains("GPS", true) || it.label.contains(t("location", "lokasi"), true)
                    } == true
                    if (mode == ShareMode.Asli && settings.warnShareOriginalGps &&
                        gpsTrace && !confirmOriginal
                    ) {
                        confirmOriginal = true
                        status = t("This file contains GPS. Tap Share original ", "File ini terdeteksi ber-GPS. Ketuk Bagikan asli ") +
                            t("once more if that is intentional, or choose Safe.", "sekali lagi bila memang sengaja, atau pilih Aman.")
                    } else if (mode == ShareMode.Asli) {
                        shareUris(context, items.map { it.uri }, items.map { it.mimeType })
                        onShared()
                        onDismiss()
                    } else {
                        busy = true
                        scope.launch {
                            val uris = ArrayList<Uri>()
                            val mimes = ArrayList<String>()
                            var remaining = 0
                            var failed = 0
                            items.forEach { item ->
                                if (item.isVideo) {
                                    uris += item.uri; mimes += item.mimeType
                                } else {
                                    val copy = makeShareCopy(context, item, mode, settings)
                                    if (copy == null) {
                                        failed++
                                    } else {
                                        uris += copy.uri
                                        mimes += when {
                                            copy.fileName.endsWith(".png") -> "image/png"
                                            copy.fileName.endsWith(".webp") -> "image/webp"
                                            else -> "image/jpeg"
                                        }
                                        if (copy.remainingTraces.isNotEmpty()) remaining++
                                    }
                                }
                            }
                            coroutineContext.ensureActive()
                            busy = false
                            when {
                                uris.isEmpty() ->
                                    status = t("Failed to create a clean copy. ", "Gagal membuat salinan bersih. ") +
                                        t("Try Original mode.", "Coba mode Asli.")
                                remaining > 0 || failed > 0 -> {
                                    // Jangan langsung kirim: pesan ini dulu
                                    // tertutup chooser+onDismiss sebelum
                                    // sempat dibaca pengguna.
                                    prepared = uris.toList() to mimes.toList()
                                    status = buildString {
                                        if (remaining > 0) {
                                            append(
                                                t(
                                                    "$remaining copies still carry traces. ",
                                                    "$remaining salinan masih menyisakan jejak. ",
                                                ),
                                            )
                                        }
                                        if (failed > 0) {
                                            append(
                                                t(
                                                    "$failed photos could not be cleaned " +
                                                        "and will not be sent. ",
                                                    "$failed foto gagal dibersihkan " +
                                                        "dan tidak dikirim. ",
                                                ),
                                            )
                                        }
                                        append(
                                            t(
                                                "Tap Share anyway to send the " +
                                                    "remaining ${uris.size} items.",
                                                "Ketuk Tetap bagikan untuk mengirim " +
                                                    "${uris.size} item sisanya.",
                                            ),
                                        )
                                    }
                                }
                                else -> {
                                    shareUris(context, uris, mimes)
                                    onShared()
                                    onDismiss()
                                }
                            }
                        }
                    }
                },
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(t("Cleaning…", "Membersihkan…"))
                } else {
                    Text(
                        when {
                            prepared != null -> t("Share anyway", "Tetap bagikan")
                            mode == ShareMode.Asli -> t("Share original", "Bagikan asli")
                            else -> t("Share safe version", "Bagikan versi aman")
                        },
                    )
                }
            }
        }
    }
}
