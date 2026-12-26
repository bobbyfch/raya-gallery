package com.limaraya.raya.ui.components

import com.limaraya.raya.data.t

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.RadioButton
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.limaraya.raya.data.VoidPreviewSession
import com.limaraya.raya.data.VoidPreviewSummary
import com.limaraya.raya.data.prepareVoidPreview
import com.limaraya.raya.data.previewShareTargets
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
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
                    R.drawable.ic_raya_ai_source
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

/**
 * Judul preview share sheet sistem (Android 10+ membaca EXTRA_TITLE;
 * Android 14+ menampilkannya di atas carousel preview). Sengaja
 * generik hitungan saja: nama berkas/lokasi tidak ikut bocor ke
 * permukaan sistem sebelum pengguna memilih tujuan.
 */
internal fun sharePreviewTitle(count: Int, indonesia: Boolean): String = when {
    count <= 1 -> if (indonesia) "1 berkas media" else "1 media file"
    indonesia -> "$count berkas media"
    else -> "$count media files"
}

fun shareUris(context: Context, uris: List<Uri>, mimeTypes: List<String>): Boolean {
    if (uris.isEmpty()) return false
    return runCatching {
        val mimes = mimeTypes.mapIndexed { index, mime ->
            mime.ifBlank { context.contentResolver.getType(uris[index]) ?: "*/*" }
        }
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
        intent.putExtra(
            Intent.EXTRA_TITLE,
            sharePreviewTitle(uris.size, com.limaraya.raya.data.I18n.isIndonesia),
        )
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // FLAG_GRANT saja tidak selalu memberi izin baca untuk semua URI
        // di SEND_MULTIPLE; ClipData memastikan tiap URI ikut ter-grant.
        val clip = ClipData.newUri(context.contentResolver, "media", uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        intent.clipData = clip
        context.startActivity(chooserWithGrant(context, intent, t("Share via", "Bagikan lewat"), uris))
    }.isSuccess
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
    if (LocalMediaScopeReview.current) return
    key(items, defaultMode, settings) { ShareSheetContent(items, defaultMode, settings, onDismiss, onShared) }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ShareSheetContent(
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
    val voidSession = remember(mode) { VoidPreviewSession() }
    DisposableEffect(voidSession) { onDispose { voidSession.close() } }
    var voidPreview by remember(mode) { mutableStateOf<VoidPreviewSummary?>(null) }
    var voidDone by remember(mode) { mutableIntStateOf(0) }
    var voidFailure by remember(mode) { mutableStateOf(false) }
    var unreadable by remember { mutableIntStateOf(0) }
    // Salinan yang sudah dibuat tetapi belum dikirim karena ada yang
    // gagal/masih berjejak: pengguna harus menekan sekali lagi.
    var prepared by remember {
        mutableStateOf<Pair<List<Uri>, List<String>>?>(null)
    }
    val hasUnsupported = items.any { it.isVideo || it.isGif }
    val scrollState = rememberScrollState()

    // Pindai SEMUA item (dulu hanya 24 pertama, item ke-25 ber-GPS
    // lolos dari peringatan) dengan paralelisme terbatas.
    LaunchedEffect(items, mode) {
        if (mode == ShareMode.AmanPlus) return@LaunchedEffect
        traces = null
        unreadable = 0
        val found = LinkedHashMap<String, Trace>()
        var missing = 0
        val workers = minOf(6, items.size)
        // Fixed number of jobs, not one suspended coroutine per selected file.
        // readMediaInfo performs its own IO dispatch; aggregation resumes on Main.
        coroutineScope {
            repeat(workers) { worker ->
                launch {
                    for (index in worker until items.size step workers) {
                        ensureActive()
                        val info = try { readMediaInfo(context, items[index]) }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { null }
                        if (info?.sourceHeaderReadable != true) missing++
                        info?.traces?.forEach { found[it.label] = it }
                    }
                }
            }
        }
        unreadable = missing
        traces = found.values.toList()
    }

    ModalBottomSheet(
        // Menutup sheet di tengah pembuatan salinan membatalkan scope
        // dan dulu bisa memunculkan chooser dari keadaan setengah jadi.
        onDismissRequest = {
            // Void preparation never launches a chooser by itself; dismissing
            // cancels the producer and releases every private staged copy.
            if (!busy || mode == ShareMode.AmanPlus) onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .rayaScrollCue(scrollState, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .62f))
                .verticalScroll(scrollState)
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
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                ChromeCircleButton(
                    icon = R.drawable.ic_raya_x_regular,
                    contentDescription = t("Close", "Tutup"),
                    onClick = { if (!busy || mode == ShareMode.AmanPlus) onDismiss() },
                )
            }
            Spacer(Modifier.height(14.dp))

            when {
                mode == ShareMode.AmanPlus -> Unit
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
                    Text(t("No known traces found in readable headers.", "Tidak ada jejak yang dikenali pada header terbaca."))
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    traces!!.forEach { TraceBadge(it, Modifier.fillMaxWidth()) }
                }
            }

            if (mode != ShareMode.AmanPlus && traces != null && unreadable > 0) {
                Text(t("$unreadable source headers could not be read.", "$unreadable header sumber tidak terbaca."), color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(18.dp))
            // A fixed three-way segmented control clips labels at large system
            // fonts. Keep all privacy choices readable instead of reducing type.
            val chooseMode: (ShareMode) -> Unit = { option ->
                mode = option
                confirmOriginal = false
                prepared = null
                status = null
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stack = maxWidth < 290.dp || LocalDensity.current.fontScale > 1.3f
                if (stack) {
                    Column(Modifier.fillMaxWidth().selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ShareMode.entries.forEach { option ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .selectable(
                                        selected = mode == option, enabled = !busy,
                                        role = Role.RadioButton, onClick = { chooseMode(option) },
                                    ).padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                RadioButton(selected = mode == option, onClick = null, enabled = !busy)
                                Text(option.label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                } else {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        ShareMode.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = mode == option, enabled = !busy,
                                onClick = { chooseMode(option) },
                                shape = SegmentedButtonDefaults.itemShape(index, ShareMode.entries.size),
                                icon = {
                                    RayaIcon(
                                        if (option == ShareMode.Asli) R.drawable.ic_photo
                                        else R.drawable.ic_shield,
                                        contentDescription = null, modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                            ) { Text(option.label) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                when (mode) {
                    ShareMode.Aman ->
                        t("Makes a copy using your privacy settings.", "Buat salinan sesuai pengaturan privasi.") +
                            if (hasUnsupported) t(" Videos and GIFs are skipped.", " Video dan GIF dilewati.") else ""
                    ShareMode.Asli ->
                        t("Shares unmodified files, including their metadata.", "Bagikan file asli beserta metadatanya.")
                    ShareMode.AmanPlus ->
                        t("Prepare and review copies before sharing. Unsupported or unverified outputs will not be sent.",
                            "Siapkan dan tinjau salinan sebelum berbagi. Keluaran yang tidak didukung atau tidak terverifikasi tidak dikirim.") +
                            if (hasUnsupported) t(" Videos and GIFs are skipped.", " Video dan GIF dilewati.") else ""

                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (mode == ShareMode.AmanPlus) {
                voidPreview?.let {
                    Spacer(Modifier.height(12.dp))
                    VoidPreviewDetails(it)
                }
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    Text(t("Prepared $voidDone of ${items.size}", "Disiapkan $voidDone dari ${items.size}"), style = MaterialTheme.typography.bodySmall)
                }
            }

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
                enabled = !busy && items.isNotEmpty() &&
                    (mode == ShareMode.AmanPlus || traces != null),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (mode == ShareMode.AmanPlus) {
                        val reviewed = voidPreview
                        if (voidFailure || reviewed?.verified == 0) {
                            onDismiss()
                        } else if (reviewed != null) {
                            val targets = previewShareTargets(context, voidSession)
                            if (targets.uris.size == reviewed.verified &&
                                shareUris(context, targets.uris, targets.mimeTypes)) {
                                // Android chooser launched; it may still be cancelled by the user.
                                voidSession.releaseForChooser()
                                onShared()
                                onDismiss()
                            } else {
                                status = t("Could not open the share chooser. Copies were not sent; retry or close.", "Pemilih berbagi tidak terbuka. Salinan belum dikirim; coba lagi atau tutup.")
                            }
                        } else {
                            busy = true
                            voidDone = 0
                            scope.launch {
                                try {
                                    voidPreview = prepareVoidPreview(context, items, settings, voidSession) { voidDone = it }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    voidFailure = true
                                    status = t("Preview could not be completed. No copies were shared. Retry with fewer files.", "Preview tidak selesai. Tidak ada salinan yang dibagikan. Coba lebih sedikit file.")
                                    voidSession.close()
                                } finally {
                                    busy = false
                                }
                            }
                        }
                        return@Button
                    }
                    val ready = prepared
                    if (ready != null) {
                        if (shareUris(context, ready.first, ready.second)) {
                            prepared = null
                            onShared()
                            onDismiss()
                        } else status = t("Could not open the share chooser. Try again.", "Pemilih berbagi tidak terbuka. Coba lagi.")
                        return@Button
                    }
                    val gpsTrace = traces?.any {
                        it.label.contains("GPS", true) || it.label.contains(t("location", "lokasi"), true)
                    } == true
                    if (mode == ShareMode.Asli && settings.warnShareOriginalGps &&
                        (gpsTrace || unreadable > 0) && !confirmOriginal
                    ) {
                        confirmOriginal = true
                        status = if (gpsTrace) t(
                            "GPS was detected. Tap Share original again if intentional, or choose Safe.",
                            "GPS terdeteksi. Ketuk Bagikan asli lagi bila memang sengaja, atau pilih Aman.",
                        ) else t(
                            "Some source headers could not be checked. Original files may reveal metadata. Tap again to share them intentionally.",
                            "Sebagian header sumber tidak bisa diperiksa. File asli mungkin membuka metadata. Ketuk lagi jika memang ingin membagikannya.",
                        )
                    } else if (mode == ShareMode.Asli) {
                        if (shareUris(context, items.map { it.uri }, items.map { it.mimeType })) {
                            onShared()
                            onDismiss()
                        } else status = t("Could not open the share chooser. Try again.", "Pemilih berbagi tidak terbuka. Coba lagi.")
                    } else {
                        busy = true
                        scope.launch {
                            val uris = ArrayList<Uri>()
                            val mimes = ArrayList<String>()
                            var remaining = 0
                            var failed = 0
                            var skipped = 0
                            items.forEach { item ->
                                if (item.isVideo || item.isGif) {
                                    skipped++
                                } else {
                                    val copy = makeShareCopy(context, item, mode, settings)
                                    if (copy == null || (mode == ShareMode.AmanPlus && copy.remainingTraces.isNotEmpty())) {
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
                                    status = if (skipped == items.size)
                                        t("No supported photos selected. Nothing was shared.", "Tidak ada foto yang didukung. Tidak ada file yang dibagikan.")
                                    else t("No verified copies. Nothing was shared.", "Tidak ada salinan yang lolos pemeriksaan. Tidak ada file yang dibagikan.")
                                remaining > 0 || failed > 0 || skipped > 0 -> {
                                    // Jangan langsung kirim: pesan ini dulu
                                    // tertutup chooser+onDismiss sebelum
                                    // sempat dibaca pengguna.
                                    prepared = uris.toList() to mimes.toList()
                                    status = buildString {
                                        if (remaining > 0) {
                                            append(
                                                t(
                                                    "$remaining copies contain detected traces or incomplete checks. ",
                                                    "$remaining salinan memiliki jejak terdeteksi atau pemeriksaan belum lengkap. ",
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
                                        if (skipped > 0) append(t("$skipped unsupported files skipped. ", "$skipped file tidak didukung dan dilewati. "))
                                        append(t("${uris.size} copies ready to share.", "${uris.size} salinan siap dibagikan."))
                                    }
                                }
                                else -> {
                                    if (shareUris(context, uris, mimes)) {
                                        onShared()
                                        onDismiss()
                                    } else {
                                        prepared = uris.toList() to mimes.toList()
                                        status = t("Could not open the share chooser. Try again.", "Pemilih berbagi tidak terbuka. Coba lagi.")
                                    }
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
                            mode == ShareMode.AmanPlus && (voidFailure || voidPreview?.verified == 0) -> t("Done", "Selesai")
                            mode == ShareMode.AmanPlus && voidPreview != null -> t("Share ${voidPreview?.verified} copies", "Bagikan ${voidPreview?.verified} salinan")
                            mode == ShareMode.AmanPlus -> t("Preview copies", "Tinjau salinan")
                            prepared != null -> t("Share prepared copies", "Bagikan salinan siap")
                            mode == ShareMode.Asli -> t("Share original", "Bagikan asli")
                            else -> t("Share safe version", "Bagikan versi aman")
                        },
                    )
                }
            }
        }
    }
}
