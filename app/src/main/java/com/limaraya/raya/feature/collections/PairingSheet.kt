package com.limaraya.raya.feature.collections

import android.content.Intent
import android.app.Activity
import android.content.ContextWrapper
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected as selectedState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.limaraya.raya.R
import com.limaraya.raya.data.MAX_PAIRING_FILES
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PairingOffer
import com.limaraya.raya.data.PairingSession
import com.limaraya.raya.data.MAX_PAIRING_FILE_BYTES
import com.limaraya.raya.data.PairingPayload
import com.limaraya.raya.data.ProfileStore
import com.limaraya.raya.data.decodePairingPayload
import com.limaraya.raya.data.encodePairingPayload
import com.limaraya.raya.data.localLanAddress
import com.limaraya.raya.data.newPairingToken
import com.limaraya.raya.data.pairingConfirmCode
import com.limaraya.raya.data.receivePairingTransfer
import com.limaraya.raya.data.sendPairingTransfer
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.theme.Bloom
import java.net.ServerSocket
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import qrcode.QRCode

private enum class PairingMode { Choose, Receive, Send }

/**
 * Pasangkan dua HP Raya: QR token sekali pakai + transfer terenkripsi
 * jaringan lokal. Penerima menyetujui daftar berkas; tidak ada akses
 * diam-diam ke library, Vault/album tersembunyi tidak ikut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PairingSheet(
    library: List<MediaItem>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(PairingMode.Choose) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var session by remember { mutableStateOf<PairingSession?>(null) }
    var qrText by remember { mutableStateOf<String?>(null) }
    var confirmCode by remember { mutableStateOf<String?>(null) }
    var offer by remember { mutableStateOf<PairingOffer?>(null) }
    var offerDecision by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var progress by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var scanned by remember { mutableStateOf<PairingPayload?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    val deviceName = remember(context) {
        ProfileStore(context.applicationContext).loadName()
            .ifEmpty { Build.MODEL ?: "Raya" }
    }
    val photos = remember(library) { library.filter { !it.trashed } }
    fun canPair() = Build.VERSION.SDK_INT < 37 || context.checkSelfPermission(
            "android.permission.ACCESS_LOCAL_NETWORK") == PackageManager.PERMISSION_GRANTED
    var localNetworkGranted by remember(context) { mutableStateOf(canPair()) }
    var askedLocalNetwork by rememberSaveable { mutableStateOf(false) }
    // Permission is global OS state, not a document/picker result. Do
    // not register an ActivityResult launcher below the app-lock gate;
    // refresh permission on resume and require a fresh pairing tap.
    fun requestLocalNetwork(): Boolean {
        var current: android.content.Context = context
        while (current is ContextWrapper && current !is Activity) {
            val next = current.baseContext
            if (next === current) return false
            current = next
        }
        val activity = current as? Activity ?: return false
        ActivityCompat.requestPermissions(activity,
            arrayOf("android.permission.ACCESS_LOCAL_NETWORK"), 7117)
        return true
    }

    fun stop() {
        job?.cancel()
        session?.close()
        session = null
        job = null
        qrText = null
        offerDecision = null
        offer = null
        progress = null
        status = null
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                localNetworkGranted = canPair()
                if (!localNetworkGranted) {
                    stop()
                    mode = PairingMode.Choose
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            stop()
        }
    }

    fun startReceive() {
        if (job != null) return
        error = null; status = null
        val host = localLanAddress()
        if (host == null) {
            error = t("No local network found. Connect both phones to the same Wi-Fi or hotspot.",
                "Jaringan lokal tidak ditemukan. Sambungkan kedua HP ke Wi-Fi atau hotspot yang sama.")
            return
        }
        mode = PairingMode.Receive
        val transfer = PairingSession()
        session = transfer
        job = scope.launch {
            try {
                val socket = withContext(Dispatchers.IO) { transfer.own(ServerSocket(0)) }
                val token = newPairingToken()
                val payload = PairingPayload(
                    host = host, port = socket.localPort, token = token,
                    deviceName = deviceName,
                    expiresAtMs = System.currentTimeMillis() + 10 * 60_000L)
                qrText = encodePairingPayload(payload)
                confirmCode = pairingConfirmCode(token)
                status = t("Waiting for the other phone… QR is valid for 10 minutes.",
                    "Menunggu HP lain… QR berlaku 10 menit.")
                val accepted = withContext(Dispatchers.IO) {
                    receivePairingTransfer(
                        transfer, context.applicationContext, socket, token, deviceName,
                        confirm = { incoming ->
                            withContext(Dispatchers.Main.immediate) {
                                qrText = null
                                status = null
                                val decision = CompletableDeferred<Boolean>()
                                offerDecision = decision
                                offer = incoming
                                decision.await()
                            }
                        },
                        onProgress = { done, total -> if (session === transfer) progress = done to total },
                    )
                }
                status = if (accepted > 0) {
                    t("Received $accepted files into the “Raya Masuk” album.",
                        "$accepted berkas diterima ke album “Raya Masuk”.")
                } else {
                    t("Transfer was declined or cancelled.",
                        "Transfer ditolak atau dibatalkan.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (session !== transfer) return@launch
                status = null
                error = t("Pairing stopped. Check both phones are on the same Wi-Fi, then try again.",
                    "Pairing berhenti. Pastikan kedua HP di Wi-Fi yang sama, lalu coba lagi.")
            } finally {
                transfer.close()
                if (session === transfer) {
                    session = null
                    job = null
                    qrText = null
                    offerDecision = null
                    offer = null
                    progress = null
                }
            }
        }
    }

    fun scanQr() {
        error = null
        scope.launch {
            try {
                val options = GmsBarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                    .build()
                val barcode = GmsBarcodeScanning.getClient(context, options)
                    .startScan().await()
                val payload = barcode.rawValue?.let {
                    decodePairingPayload(it, System.currentTimeMillis())
                }
                if (payload == null) {
                    error = t("That QR is not a valid Raya pairing code, or it expired.",
                        "QR itu bukan kode pairing Raya yang valid, atau sudah kedaluwarsa.")
                } else {
                    scanned = payload
                    status = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = t("QR scanner is not ready. Keep the phone online for a moment, then try again.",
                    "Pemindai QR belum siap. Biarkan HP online sebentar, lalu coba lagi.")
            }
        }
    }

    fun send() {
        val payload = scanned ?: return
        val items = photos.filter { it.key in selected }
        if (job != null || items.isEmpty()) return
        if (payload.expiresAtMs <= System.currentTimeMillis()) {
            scanned = null
            error = t("QR expired. Scan a new code.", "QR kedaluwarsa. Pindai kode baru.")
            return
        }
        if (items.size != selected.size || items.any { it.sizeBytes !in 1..MAX_PAIRING_FILE_BYTES }) {
            selected = emptySet()
            error = t("Choose available files up to 2 GiB each.", "Pilih berkas yang tersedia, maksimal 2 GiB per berkas.")
            return
        }
        error = null
        val transfer = PairingSession()
        session = transfer
        job = scope.launch {
            try {
                status = t("Waiting for the other phone to accept…",
                    "Menunggu HP lain menyetujui…")
                val accepted = withContext(Dispatchers.IO) {
                    sendPairingTransfer(
                        transfer, context.applicationContext, payload, deviceName, items,
                    ) { done, total -> if (session === transfer) progress = done to total }
                }
                status = if (accepted > 0) {
                    t("Sent $accepted files.", "$accepted berkas terkirim.")
                } else {
                    t("The other phone declined the transfer.",
                        "HP lain menolak transfer.")
                }
                scanned = null
                selected = emptySet()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (session !== transfer) return@launch
                status = null
                error = t("Transfer stopped. Check both phones are on the same Wi-Fi, then scan again.",
                    "Transfer berhenti. Pastikan kedua HP di Wi-Fi yang sama, lalu pindai lagi.")
            } finally {
                transfer.close()
                if (session === transfer) {
                    session = null
                    job = null
                    progress = null
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { stop(); onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CollectionSheetHeader(
                icon = R.drawable.ic_raya_device_mobile_light,
                title = t("Pair phones", "Pasangkan HP"),
                subtitle = t("Encrypted local transfer · no account, no cloud",
                    "Transfer lokal terenkripsi · tanpa akun, tanpa cloud"),
                onClose = { stop(); onDismiss() },
            )
            if (!localNetworkGranted) {
                CollectionErrorBanner(
                    t("Allow local-network access to send photos directly between these phones.",
                        "Izinkan akses jaringan lokal untuk mengirim foto langsung antar-HP."),
                    if (askedLocalNetwork) t("Open settings", "Buka pengaturan")
                        else t("Allow", "Izinkan"),
                ) {
                    if (!askedLocalNetwork && Build.VERSION.SDK_INT >= 37) {
                        askedLocalNetwork = requestLocalNetwork()
                        if (!askedLocalNetwork) context.startActivity(Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)))
                    } else {
                        context.startActivity(Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)))
                    }
                }
            }
            error?.let { CollectionErrorBanner(it, null, null) }
            if (localNetworkGranted) when (mode) {
                PairingMode.Choose -> {
                    CollectionHeroPanel(
                        headline = t("Send photos phone to phone",
                            "Kirim foto antar-HP"),
                        body = t(
                            "Both phones on the same Wi-Fi. The receiver shows a QR, the sender scans it, " +
                                "and the receiver approves the file list. Vault and hidden albums never take part.",
                            "Kedua HP di Wi-Fi yang sama. Penerima menampilkan QR, pengirim memindainya, " +
                                "lalu penerima menyetujui daftar berkas. Brankas dan album tersembunyi tidak pernah ikut."),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileActionCard(
                            icon = R.drawable.ic_raya_user_circle_light,
                            title = t("Receive", "Terima"),
                            subtitle = t("Show QR on this phone", "Tampilkan QR di HP ini"),
                            modifier = Modifier.weight(1f),
                        ) { startReceive() }
                        ProfileActionCard(
                            icon = R.drawable.ic_raya_device_mobile_light,
                            title = t("Send", "Kirim"),
                            subtitle = t("Scan QR, pick photos", "Pindai QR, pilih foto"),
                            modifier = Modifier.weight(1f),
                        ) { mode = PairingMode.Send }
                    }
                }
                PairingMode.Receive -> {
                    val currentOffer = offer
                    if (currentOffer != null) {
                        CollectionHeroPanel(
                            headline = t("${currentOffer.deviceName} wants to send",
                                "${currentOffer.deviceName} ingin mengirim"),
                            body = t(
                                "${currentOffer.files.size} files · ${formatBytes(currentOffer.totalBytes)} · " +
                                    "code ${currentOffer.confirmCode}. Only accept if the code matches the other phone.",
                                "${currentOffer.files.size} berkas · ${formatBytes(currentOffer.totalBytes)} · " +
                                    "kode ${currentOffer.confirmCode}. Terima hanya bila kodenya sama dengan HP lain."),
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(currentOffer.files) { file ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(file.name, Modifier.weight(1f), maxLines = 2,
                                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                    Text(formatBytes(file.size), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) {
                                CollectionPrimaryAction(t("Accept", "Terima")) {
                                    offerDecision?.complete(true); offer = null
                                }
                            }
                            OutlinedButton(
                                onClick = { offerDecision?.complete(false); offer = null },
                                modifier = Modifier.heightIn(min = 52.dp),
                                shape = RoundedCornerShape(Bloom.panelRadius),
                            ) { Text(t("Decline", "Tolak")) }
                        }
                    } else if (qrText != null) {
                        val bitmap = remember(qrText) {
                            runCatching {
                                val bytes = QRCode.ofSquares().withSize(18).build(qrText!!).renderToBytes()
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }.getOrNull()
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(Bloom.panelRadius),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = t("Pairing QR code", "Kode QR pairing"),
                                        modifier = Modifier.size(240.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(androidx.compose.ui.graphics.Color.White)
                                            .padding(12.dp),
                                    )
                                }
                                Text(t("Scan with the other phone", "Pindai dengan HP lain"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold)
                                confirmCode?.let {
                                    Text(t("Confirmation code $it", "Kode konfirmasi $it"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    progress?.let { (done, total) ->
                        CollectionProgressPanel(
                            title = t("Receiving…", "Menerima…"),
                            detail = "${formatBytes(done)} / ${formatBytes(total)}",
                            fraction = if (total == 0L) null else done.toFloat() / total,
                            cancelText = t("Cancel", "Batal"),
                        ) { stop(); mode = PairingMode.Choose }
                    }
                    if (job != null && progress == null && offer == null) {
                        OutlinedButton(
                            onClick = { stop(); mode = PairingMode.Choose },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Bloom.target),
                            shape = RoundedCornerShape(Bloom.panelRadius),
                        ) { Text(t("Cancel waiting", "Batal menunggu")) }
                    }
                }
                PairingMode.Send -> {
                    if (scanned == null) {
                        CollectionPrimaryAction(
                            text = t("Scan pairing QR", "Pindai QR pairing"),
                            icon = R.drawable.ic_raya_device_mobile_light,
                        ) { scanQr() }
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CollectionStatChip(scanned!!.deviceName)
                            CollectionStatChip(t("Code ${scanned!!.confirmCode}",
                                "Kode ${scanned!!.confirmCode}"))
                            CollectionStatChip(t("${selected.size} selected", "${selected.size} dipilih"))
                        }
                        Text(t("Original files may include GPS coordinates.", "Berkas asli bisa memuat koordinat GPS."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(84.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(photos, key = { it.key }) { item ->
                                val isSelected = item.key in selected
                                Box(
                                    Modifier.size(84.dp).clip(RoundedCornerShape(12.dp))
                                        .semantics { selectedState = isSelected }
                                        .clickable(enabled = job == null, role = Role.Button) {
                                            selected = if (isSelected) selected - item.key
                                            else if (selected.size < MAX_PAIRING_FILES) selected + item.key
                                            else selected
                                        },
                                ) {
                                    MediaThumb(item, Modifier.size(84.dp),
                                        contentDescription = item.name, cornerRadius = 12,
                                        sizePx = 252, animateGif = false)
                                    Checkbox(
                                        checked = isSelected, onCheckedChange = null,
                                        modifier = Modifier.align(Alignment.TopEnd)
                                            .background(
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                                CircleShape),
                                    )
                                }
                            }
                        }
                        CollectionPrimaryAction(
                            text = t("Send ${selected.size} files", "Kirim ${selected.size} berkas"),
                            enabled = selected.isNotEmpty() && job == null,
                        ) { send() }
                    }
                    progress?.let { (done, total) ->
                        CollectionProgressPanel(
                            title = t("Sending…", "Mengirim…"),
                            detail = "${formatBytes(done)} / ${formatBytes(total)}",
                            fraction = if (total == 0L) null else done.toFloat() / total,
                            cancelText = t("Cancel", "Batal"),
                        ) { stop(); scanned = null }
                    }
                    if (job != null && progress == null) {
                        OutlinedButton(onClick = { stop(); scanned = null }) {
                            Text(t("Cancel waiting", "Batal menunggu"))
                        }
                    }
                }
            }
            status?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.1f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
