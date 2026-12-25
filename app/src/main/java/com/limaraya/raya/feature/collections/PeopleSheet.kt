package com.limaraya.raya.feature.collections

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import com.limaraya.raya.R
import com.limaraya.raya.data.faceCoverTransform
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.theme.Bloom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.android.gms.common.api.OptionalModuleApi
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.android.gms.litert.LiteRt
import com.google.mlkit.common.MlKit
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.limaraya.raya.data.FaceRecord
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PeopleState
import com.limaraya.raya.data.PeopleStore
import com.limaraya.raya.data.PersonGroup
import com.limaraya.raya.data.PersonMeta
import com.limaraya.raya.data.PeopleModuleNotReadyException
import com.limaraya.raya.data.PeopleScanError
import com.limaraya.raya.data.PeopleScanStage
import com.limaraya.raya.data.formatPeopleScanDiagnostic
import com.limaraya.raya.data.peopleScanErrorKind
import com.limaraya.raya.data.peopleScanFailureIsSystemic
import com.limaraya.raya.data.clusterFaces
import com.limaraya.raya.data.l2Normalize
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaAlertDialog
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Model embedding MobileFaceNet (Qualcomm AI Hub, Apache-2.0) dibundel di
 * assets sesudah keputusan batas APK 25 MB (Bobby 25 Des 2026): tidak ada
 * unduhan model yang bisa gagal di perangkat. Deteksi memakai ML Kit
 * unbundled (model dari Play services) dan runtime LiteRT juga dari Play
 * services. Wajah tidak pernah dikirim ke mana pun.
 */
internal const val PEOPLE_MODEL_ASSET = "models/mobile_facenet.tflite"
internal const val PEOPLE_MODEL_SHA256 =
    "2254b01065c1f69ff501e9501042441b85323710e3d5a7b6be04a5084b647651"

private fun decodeForFaces(context: Context, item: MediaItem): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
    val bitmap = resolver.openInputStream(item.uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val orientation = runCatching {
        resolver.openInputStream(item.uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    if (orientation == ExifInterface.ORIENTATION_NORMAL ||
        orientation == ExifInterface.ORIENTATION_UNDEFINED) return bitmap
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
            else -> Unit
        }
    }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
}

private fun faceTensor(bitmap: Bitmap, left: Int, top: Int, right: Int, bottom: Int): FloatArray {
    val size = 112
    val crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
    val scaled = Bitmap.createScaledBitmap(crop, size, size, true)
    val pixels = IntArray(size * size)
    scaled.getPixels(pixels, 0, size, 0, 0, size, size)
    if (scaled !== crop) scaled.recycle()
    crop.recycle()
    // NCHW float 0..1 sesuai metadata model Qualcomm.
    val out = FloatArray(3 * size * size)
    for (i in pixels.indices) {
        val p = pixels[i]
        out[i] = ((p shr 16) and 0xFF) / 255f
        out[size * size + i] = ((p shr 8) and 0xFF) / 255f
        out[2 * size * size + i] = (p and 0xFF) / 255f
    }
    return out
}

/**
 * Tunggu modul Play services benar-benar terpasang sebelum scan.
 *
 * Akar kegagalan 25 Des 2026 malam: `installModules()` selesai saat
 * permintaan *dimulai*, bukan saat modul terpasang (dokumentasi resmi
 * ModuleInstallClient), dan modul LiteRT CompiledModel tidak pernah
 * diminta sama sekali. Scan jalan sebelum prasyarat siap lalu gagal
 * generik di POCO Bobby. Sekarang kedua modul (deteksi wajah + LiteRT)
 * diminta bersama, ditunggu lewat InstallStatusListener sampai
 * STATE_COMPLETED, lalu ketersediaannya dicek ulang. Scan tidak mulai
 * sebelum keduanya terbukti siap.
 */
private suspend fun awaitPeopleModulesReady(context: Context, detector: OptionalModuleApi) {
    val client = ModuleInstall.getClient(context)
    val apis = arrayOf(detector, LiteRt.getCompiledModelClient(context))
    suspend fun available(): Boolean = runCatching {
        client.areModulesAvailable(*apis).await().areModulesAvailable()
    }.getOrDefault(false)
    if (available()) return
    val installed = withTimeoutOrNull(180_000) {
        suspendCancellableCoroutine { continuation ->
            val listener = InstallStatusListener { update ->
                if (!continuation.isActive) return@InstallStatusListener
                when (update.installState) {
                    ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED ->
                        continuation.resume(true)
                    ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                    ModuleInstallStatusUpdate.InstallState.STATE_CANCELED ->
                        continuation.resume(false)
                    else -> Unit
                }
            }
            val request = ModuleInstallRequest.newBuilder()
                .apply { apis.forEach { addApi(it) } }
                .setListener(listener)
                .build()
            client.installModules(request)
                .addOnSuccessListener { response ->
                    if (response.areModulesAlreadyInstalled() && continuation.isActive) {
                        continuation.resume(true)
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
            continuation.invokeOnCancellation {
                runCatching { client.unregisterListener(listener) }
            }
        }
    }
    if (installed != true || !available()) {
        throw PeopleModuleNotReadyException(
            "Play services face/LiteRT modules not ready (install result: $installed)")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleSheet(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val store = remember(context) { PeopleStore(context) }
    // Semua simpan/hapus antre satu per satu: simpan lama tidak boleh
    // menimpa simpan baru, hapus tidak boleh dibangkitkan simpan tertunda.
    val saveMutex = remember { Mutex() }
    var state by remember { mutableStateOf<PeopleState?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var diagnostic by remember { mutableStateOf<String?>(null) }
    var diagnosticCopied by remember { mutableStateOf(false) }
    var skipped by remember { mutableIntStateOf(0) }
    var renaming by remember { mutableStateOf<PersonGroup?>(null) }
    var merging by remember { mutableStateOf<PersonGroup?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { state = withContext(Dispatchers.IO) { store.load() } }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    val photos = remember(items) { items.filter { !it.isVideo && !it.trashed } }
    val byKey = remember(photos) { photos.associateBy { it.key } }
    val groups = remember(state, byKey) {
        val s = state ?: return@remember emptyList()
        clusterFaces(s.faces.filter { it.itemKey in byKey }, s.peopleMeta)
    }
    val visibleGroups = groups.filter { showHidden || !it.hidden }
    val scannedCount = state?.scannedKeys?.count { it in byKey } ?: 0

    fun persist(next: PeopleState) {
        state = next
        scope.launch(Dispatchers.IO) { saveMutex.withLock { runCatching { store.save(next) } } }
    }

    suspend fun saveNow(next: PeopleState) {
        saveMutex.withLock { runCatching { store.save(next) } }
    }

    fun updateMeta(id: String, change: (PersonMeta) -> PersonMeta) {
        val s = state ?: return
        val group = groups.firstOrNull { it.id == id }
        val current = s.peopleMeta[id] ?: PersonMeta(centroid = group?.centroid ?: FloatArray(0))
        persist(s.copy(peopleMeta = s.peopleMeta + (id to change(current))))
    }

    fun scan(force: Boolean = false) {
        val current = state ?: return
        if (job != null) return
        error = null
        diagnostic = null
        diagnosticCopied = false
        skipped = 0
        var stage = PeopleScanStage.Unknown
        var processedSoFar = 0
        var totalSoFar = 0
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                var working0 = current.copy(optedIn = true)
                if (force) {
                    val keys = photos.mapTo(HashSet()) { it.key }
                    working0 = working0.copy(
                        scannedKeys = working0.scannedKeys - keys,
                        faces = working0.faces.filter { it.itemKey !in keys },
                    )
                }
                if (photos.none { it.key !in working0.scannedKeys }) {
                    // Tidak ada yang dipindai: jangan bangunkan ML Kit/model.
                    state = working0
                    withContext(Dispatchers.IO) { saveNow(working0) }
                    return@launch
                }
                // Opt-in tersimpan segera: UI jujur walau scan gagal awal.
                state = working0
                withContext(Dispatchers.IO) { saveNow(working0) }
                stage = PeopleScanStage.ModelHash
                // Model bundel diverifikasi hash-nya sebelum dipakai.
                val modelHash = withContext(Dispatchers.IO) {
                    val digest = MessageDigest.getInstance("SHA-256")
                    context.assets.open(PEOPLE_MODEL_ASSET).use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            digest.update(buffer, 0, read)
                        }
                    }
                    digest.digest().joinToString("") { "%02x".format(it) }
                }
                require(modelHash == PEOPLE_MODEL_SHA256) { "Face model hash mismatch" }
                // ML Kit lazy: auto-init provider dimatikan di manifest
                // agar buka galeri bebas inisialisasi wajah. Inisialisasi
                // di sini, di belakang opt-in; sudah-terinisialisasi aman.
                runCatching { MlKit.initialize(context.applicationContext) }
                val detector = FaceDetection.getClient(
                    FaceDetectorOptions.Builder()
                        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                        .build()
                )
                try {
                    // Prasyarat terbukti siap dulu: modul deteksi + LiteRT
                    // ditunggu sampai terpasang, bukan sekadar diminta.
                    stage = PeopleScanStage.ModuleInstall
                    awaitPeopleModulesReady(context, detector)
                    stage = PeopleScanStage.LiteRtInit
                    val env: Environment? = LiteRt.initialize(context).await()
                    requireNotNull(env) { "LiteRT module unavailable" }
                    stage = PeopleScanStage.ModelOpen
                    val model = CompiledModel.create(
                        context.assets, PEOPLE_MODEL_ASSET,
                        CompiledModel.Options(Accelerator.CPU), env,
                    )
                    val inputs = model.createInputBuffers()
                    val outputs = model.createOutputBuffers()
                    require(inputs.size >= 2 && outputs.isNotEmpty()) {
                        "Face model buffers unavailable"
                    }
                    try {
                        var working = working0
                        val pending = photos.filter { it.key !in working.scannedKeys }
                        total = pending.size; totalSoFar = pending.size; progress = 0
                        var processed = 0
                        for (item in pending) {
                            ensureActive()
                            stage = PeopleScanStage.Detect
                            val faces = try {
                                withContext(Dispatchers.Default) {
                                val bitmap = decodeForFaces(context, item) ?: return@withContext emptyList()
                                try {
                                    val detected = detector.process(InputImage.fromBitmap(bitmap, 0)).await()
                                    detected.mapNotNull { face ->
                                        val box = face.boundingBox
                                        val padX = (box.width() * 0.3f).toInt()
                                        val padY = (box.height() * 0.3f).toInt()
                                        val left = (box.left - padX).coerceIn(0, bitmap.width - 1)
                                        val top = (box.top - padY).coerceIn(0, bitmap.height - 1)
                                        val right = (box.right + padX).coerceIn(left + 1, bitmap.width)
                                        val bottom = (box.bottom + padY).coerceIn(top + 1, bitmap.height)
                                        if (right - left < 24 || bottom - top < 24) return@mapNotNull null
                                        val tensor = faceTensor(bitmap, left, top, right, bottom)
                                        inputs[0].writeFloat(tensor)
                                        inputs[1].writeFloat(tensor)
                                        model.run(inputs, outputs)
                                        val raw = outputs[0].readFloat()
                                        require(raw.size >= 128) { "Face model output too small" }
                                        val embedding = l2Normalize(raw.copyOf(128))
                                        FaceRecord(
                                            itemKey = item.key,
                                            left = left.toFloat() / bitmap.width,
                                            top = top.toFloat() / bitmap.height,
                                            right = right.toFloat() / bitmap.width,
                                            bottom = bottom.toFloat() / bitmap.height,
                                            embedding = embedding,
                                        )
                                    }
                                } finally { bitmap.recycle() }
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                // Satu foto rusak/tidak terbaca tidak boleh
                                // menjatuhkan scan 4.450 foto; kegagalan
                                // sistemik (modul/model) tetap menghentikan.
                                if (peopleScanFailureIsSystemic(e)) throw e
                                skipped++
                                processed++
                                processedSoFar = processed
                                if (processed % 5 == 0 || processed == pending.size) {
                                    progress = processed
                                }
                                continue
                            }
                            working = working.copy(
                                scannedKeys = working.scannedKeys + item.key,
                                faces = working.faces.filter { it.itemKey != item.key } + faces,
                            )
                            processed++
                            processedSoFar = processed
                            // UI diperbarui berkala, bukan tiap foto:
                            // sheet/grid tidak recompose per foto.
                            if (processed % 5 == 0 || processed == pending.size) {
                                progress = processed
                            }
                            if (processed % 25 == 0) {
                                // Simpan centroid orang agar nama stabil antar pindaian.
                                val clustered = clusterFaces(working.faces, working.peopleMeta)
                                val meta = working.peopleMeta.toMutableMap()
                                clustered.forEach { g ->
                                    meta[g.id] = (meta[g.id] ?: PersonMeta()).copy(centroid = g.centroid)
                                }
                                working = working.copy(peopleMeta = meta)
                                withContext(Dispatchers.IO) { saveNow(working) }
                                state = working
                            }
                        }
                        val clustered = clusterFaces(working.faces, working.peopleMeta)
                        val meta = working.peopleMeta.toMutableMap()
                        clustered.forEach { g ->
                            meta[g.id] = (meta[g.id] ?: PersonMeta()).copy(centroid = g.centroid)
                        }
                        working = working.copy(peopleMeta = meta)
                        stage = PeopleScanStage.Save
                        withContext(Dispatchers.IO) { saveNow(working) }
                        state = working
                    } finally {
                        inputs.forEach { runCatching { it.close() } }
                        outputs.forEach { runCatching { it.close() } }
                        runCatching { model.close() }
                        runCatching { env.close() }
                    }
                } finally { detector.close() }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val version = runCatching {
                    val info = context.packageManager.getPackageInfo(context.packageName, 0)
                    "${info.versionName} (${info.longVersionCode})"
                }.getOrDefault("?")
                diagnostic = formatPeopleScanDiagnostic(
                    timeIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ROOT).format(Date()),
                    appVersion = version,
                    androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    device = "${Build.MANUFACTURER} ${Build.MODEL}",
                    stage = stage,
                    error = e,
                    processed = processedSoFar,
                    total = totalSoFar,
                    skipped = skipped,
                )
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.noBackupFilesDir.resolve("people-scan-diagnostic.txt")
                            .writeText(diagnostic.orEmpty())
                    }
                }
                error = when (peopleScanErrorKind(e)) {
                    PeopleScanError.ModuleUnavailable -> t(
                        "The face module from Google Play services is not ready yet. " +
                            "Keep the phone online for a moment, then try again.",
                        "Modul wajah dari Google Play services belum siap. " +
                            "Biarkan HP online, ketuk Coba lagi, dan tunggu sampai modul selesai dipasang.")
                    PeopleScanError.ModelInvalid -> t(
                        "The built-in face model could not be opened. Update Raya, then try again.",
                        "Model wajah bawaan tidak bisa dibuka. Perbarui Raya, lalu coba lagi.")
                    PeopleScanError.Network -> t(
                        "Network trouble stopped the scan. Check your connection and try again.",
                        "Gangguan jaringan menghentikan pemindaian. Cek koneksi lalu coba lagi.")
                    PeopleScanError.Permission -> t(
                        "Raya could not read some photos. Check the photo permission, then try again.",
                        "Raya tidak bisa membaca sebagian foto. Cek izin foto, lalu coba lagi.")
                    PeopleScanError.Unknown -> t(
                        "Face scan stopped. Your photos are unchanged; try again in a moment.",
                        "Pemindaian wajah berhenti. Foto kamu tidak berubah; coba lagi sebentar lagi.")
                }
            } finally {
                job = null
            }
        }
        job?.start()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CollectionSheetHeader(
                icon = R.drawable.ic_raya_user_circle_light,
                title = t("People", "Orang"),
                subtitle = t("Grouped by face, on this device", "Dikelompokkan menurut wajah, di perangkat ini"),
                onClose = onDismiss,
            )
            error?.let {
                CollectionErrorBanner(it, t("Try again", "Coba lagi")) { scan() }
            }
            diagnostic?.let { report ->
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Raya diagnostik", report))
                        diagnosticCopied = true
                    },
                    modifier = Modifier.heightIn(min = Bloom.target),
                ) {
                    Text(if (diagnosticCopied) t("Diagnostic copied", "Diagnostik tersalin")
                        else t("Copy diagnostic for Sarah", "Salin diagnostik untuk Sarah"))
                }
            }
            val s = state
            when {
                s == null -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("Loading…", "Memuat…"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                !s.optedIn && groups.isEmpty() -> {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CollectionHeroPanel(
                            headline = t("Find your people, not just photos",
                                "Temukan orang-orangmu, bukan cuma foto"),
                            body = t(
                                "Raya groups photos of the same face so family and friends are one tap away.",
                                "Raya mengelompokkan foto wajah yang sama, jadi keluarga dan teman tinggal sekali ketuk."),
                        )
                        CollectionBenefitRow(
                            R.drawable.ic_raya_shield_check_light,
                            t("Faces stay on your phone", "Wajah tetap di HP kamu"),
                            t("Faces and embeddings never leave this device and are stored encrypted. " +
                                "The detection module comes from Google Play services; photos are never sent.",
                                "Wajah dan embedding tidak pernah meninggalkan perangkat ini dan tersimpan terenkripsi. " +
                                "Modul deteksi datang dari Google Play services; foto tidak pernah dikirim."),
                        )
                        CollectionBenefitRow(
                            R.drawable.ic_raya_sparkle_light,
                            t("Model built in, works offline", "Model sudah di dalam, jalan offline"),
                            t("No download needed. Scanning runs in the background and can be paused.",
                                "Tanpa unduhan. Pemindaian jalan di latar dan bisa dijeda."),
                        )
                        CollectionBenefitRow(
                            R.drawable.ic_raya_lock_key_light,
                            t("Private places are never scanned", "Tempat privat tidak pernah dipindai"),
                            t("Vault, archive, hidden albums and trash are left alone.",
                                "Brankas, arsip, album tersembunyi, dan sampah tidak disentuh."),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CollectionStatChip(t("${photos.size} photos ready", "${photos.size} foto siap dipindai"))
                        }
                        CollectionPrimaryAction(
                            text = t("Start scanning", "Mulai pindai"),
                            icon = R.drawable.ic_raya_user_circle_light,
                            enabled = job == null && photos.isNotEmpty(),
                        ) { scan() }
                        if (photos.isEmpty()) {
                            Text(t("No photos visible to scan yet.",
                                "Belum ada foto yang terlihat untuk dipindai."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                else -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CollectionStatChip(t("${groups.count { !it.hidden }} people",
                            "${groups.count { !it.hidden }} orang"))
                        CollectionStatChip(t("$scannedCount of ${photos.size} photos scanned",
                            "$scannedCount dari ${photos.size} foto dipindai"))
                    }
                    if (job != null) {
                        CollectionProgressPanel(
                            title = t("Scanning faces…", "Memindai wajah…"),
                            detail = t("$progress of $total photos · you can close this sheet",
                                "$progress dari $total foto · sheet ini boleh ditutup"),
                            fraction = if (total == 0) null else progress.toFloat() / total,
                            cancelText = t("Pause scan", "Jeda pindai"),
                        ) { job?.cancel() }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f)) {
                                CollectionPrimaryAction(
                                    text = if (scannedCount >= photos.size && photos.isNotEmpty()) {
                                        t("Scan again", "Pindai ulang")
                                    } else {
                                        t("Scan new photos", "Pindai foto baru")
                                    },
                                    icon = R.drawable.ic_raya_user_circle_light,
                                    enabled = photos.isNotEmpty(),
                                ) { scan(force = scannedCount >= photos.size) }
                            }
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                modifier = Modifier.heightIn(min = 52.dp),
                                shape = RoundedCornerShape(Bloom.panelRadius),
                            ) { Text(t("Delete face data", "Hapus data wajah")) }
                        }
                    }
                    if (groups.any { it.hidden }) {
                        TextButton(
                            onClick = { showHidden = !showHidden },
                            modifier = Modifier.heightIn(min = Bloom.target),
                        ) {
                            Text(if (showHidden) t("Hide hidden people", "Sembunyikan yang disembunyikan")
                                else t("Show hidden people", "Tampilkan yang disembunyikan"))
                        }
                    }
                    if (visibleGroups.isEmpty() && job == null) {
                        CollectionEmptyPanel(
                            icon = R.drawable.ic_raya_user_circle_light,
                            title = t("No people yet", "Belum ada orang"),
                            body = t("A person appears after the same face is found in at least two photos.",
                                "Seseorang muncul sesudah wajah yang sama ditemukan di minimal dua foto."),
                        )
                    }
                    if (visibleGroups.isNotEmpty()) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(104.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(visibleGroups, key = { it.id }) { group ->
                                PersonCard(
                                    group = group,
                                    cover = group.coverFace?.let { byKey[it.itemKey] }
                                        ?: group.itemKeys.firstNotNullOfOrNull { byKey[it] },
                                    actionsEnabled = job == null,
                                    onOpen = {
                                        val groupItems = group.itemKeys.mapNotNull { byKey[it] }
                                        if (groupItems.isNotEmpty()) onOpen(groupItems, groupItems.first())
                                    },
                                    onRename = { renaming = group },
                                    onMerge = { merging = group },
                                    onToggleHidden = {
                                        updateMeta(group.id) { it.copy(hidden = !group.hidden) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { group ->
        var name by remember(group.id) { mutableStateOf(group.name) }
        RayaAlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(t("Person name", "Nama orang")) },
            text = {
                OutlinedTextField(name, { name = it }, singleLine = true,
                    label = { Text(t("Name", "Nama")) })
            },
            confirmButton = {
                TextButton(onClick = {
                    updateMeta(group.id) { it.copy(name = name.trim()) }
                    renaming = null
                }) { Text(t("Save", "Simpan")) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
    merging?.let { group ->
        RayaAlertDialog(
            onDismissRequest = { merging = null },
            title = { Text(t("Merge into…", "Gabung ke…")) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    groups.filter { it.id != group.id && !it.hidden }.forEach { target ->
                        TextButton(
                            onClick = {
                            updateMeta(group.id) { it.copy(mergedInto = target.id) }
                                merging = null
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Bloom.target),
                        ) {
                            Text(target.name.ifEmpty { t("Unnamed (${target.itemKeys.size} photos)",
                                "Tanpa nama (${target.itemKeys.size} foto)") },
                                Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { merging = null }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
    if (confirmDelete) {
        RayaAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(t("Delete face data?", "Hapus data wajah?")) },
            text = {
                Text(t("All face embeddings, names and groupings on this device will be deleted. Photos stay untouched.",
                    "Semua embedding wajah, nama, dan pengelompokan di perangkat ini akan dihapus. Foto tidak berubah."))
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch(Dispatchers.IO) { saveMutex.withLock { store.clear() } }
                    state = PeopleState()
                    confirmDelete = false
                }) { Text(t("Delete", "Hapus")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
}

@Composable
private fun PersonCard(
    group: PersonGroup,
    cover: MediaItem?,
    actionsEnabled: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onMerge: () -> Unit,
    onToggleHidden: () -> Unit,
) {
    var menu by remember(group.id) { mutableStateOf(false) }
    val name = group.name.ifEmpty { t("Unnamed", "Tanpa nama") }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                Modifier.size(96.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(role = Role.Button, onClickLabel = name) { onOpen() }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    val face = group.coverFace?.takeIf { it.itemKey == cover.key }
                    val transform = face?.let { faceCoverTransform(it, cover.width, cover.height) }
                    MediaThumb(
                        cover,
                        Modifier.size(96.dp),
                        contentDescription = null,
                        cornerRadius = 48,
                        sizePx = 288,
                        imageModifier = if (transform != null) {
                            Modifier.graphicsLayer {
                                scaleX = transform.scale
                                scaleY = transform.scale
                                translationX = transform.shiftX * size.width
                                translationY = transform.shiftY * size.height
                            }
                        } else Modifier,
                    )
                } else {
                    RayaIcon(R.drawable.ic_raya_user_circle_light, null, Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (group.hidden) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
                            .padding(vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(t("Hidden", "Disembunyikan"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1)
                    }
                }
            }
            Box {
                IconButton(
                    onClick = { menu = true },
                    enabled = actionsEnabled,
                    modifier = Modifier.size(Bloom.target),
                ) {
                    RayaIcon(R.drawable.ic_raya_dots_three_vertical_light,
                        t("Actions for $name", "Aksi untuk $name"), Modifier.size(20.dp))
                }
                RayaDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    RayaDropdownMenuItem(
                        text = { Text(t("Name", "Beri nama")) },
                        onClick = { menu = false; onRename() },
                    )
                    RayaDropdownMenuItem(
                        text = { Text(t("Merge into another person", "Gabung ke orang lain")) },
                        onClick = { menu = false; onMerge() },
                    )
                    RayaDropdownMenuItem(
                        text = {
                            Text(if (group.hidden) t("Show", "Tampilkan") else t("Hide", "Sembunyikan"))
                        },
                        onClick = { menu = false; onToggleHidden() },
                    )
                }
            }
        }
        Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Text(t("${group.itemKeys.size} photos", "${group.itemKeys.size} foto"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
