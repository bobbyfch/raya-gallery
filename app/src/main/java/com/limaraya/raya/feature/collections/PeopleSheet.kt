package com.limaraya.raya.feature.collections

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.clickable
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
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.litert.LiteRt
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.limaraya.raya.data.FaceRecord
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PeopleState
import com.limaraya.raya.data.PeopleStore
import com.limaraya.raya.data.PersonGroup
import com.limaraya.raya.data.PersonMeta
import com.limaraya.raya.data.PeopleScanError
import com.limaraya.raya.data.peopleScanErrorKind
import com.limaraya.raya.data.clusterFaces
import com.limaraya.raya.data.l2Normalize
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaAlertDialog
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Model embedding MobileFaceNet (Qualcomm AI Hub, Apache-2.0) diunduh sekali
 * sesudah opt-in, bukan dibundel: APK tetap enteng, wajah tidak pernah
 * dikirim ke mana pun. Deteksi memakai ML Kit unbundled (model dari Play
 * services) dan runtime LiteRT juga dari Play services.
 */
internal const val PEOPLE_MODEL_URL =
    "https://qaihub-public-assets.s3.us-west-2.amazonaws.com/qai-hub-models/models/mobile_facenet/releases/v0.62.2/mobile_facenet-tflite-float.zip"
internal const val PEOPLE_MODEL_SHA256 =
    "2254b01065c1f69ff501e9501042441b85323710e3d5a7b6be04a5084b647651"
internal const val PEOPLE_MODEL_DOWNLOAD_MB = "3,7 MB"

private fun modelFile(context: Context) =
    File(context.noBackupFilesDir, "models/mobile_facenet.tflite")

private suspend fun downloadModel(context: Context, onProgress: (Float) -> Unit): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val target = modelFile(context)
            if (target.isFile && sha256(target.readBytes()) == PEOPLE_MODEL_SHA256) return@runCatching true
            target.parentFile?.mkdirs()
            val conn = URL(PEOPLE_MODEL_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000; conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", "RayaGallery-PeopleModel")
            val total = conn.contentLengthLong
            var read = 0L
            val zipBytes = conn.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer); if (n < 0) break
                    out.write(buffer, 0, n); read += n
                    if (total > 0) onProgress(read.toFloat() / total)
                }
                out.toByteArray()
            }
            var model: ByteArray? = null
            ZipInputStream(zipBytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.endsWith("mobile_facenet.tflite")) model = zip.readBytes()
                    entry = zip.nextEntry
                }
            }
            val bytes = model ?: return@runCatching false
            if (sha256(bytes) != PEOPLE_MODEL_SHA256) return@runCatching false
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeBytes(bytes)
            tmp.renameTo(target)
            true
        }.getOrDefault(false)
    }

private fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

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
    val rotation = runCatching {
        resolver.openInputStream(item.uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    }.getOrDefault(0f)
    if (rotation == 0f) return bitmap
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height,
        Matrix().apply { postRotate(rotation) }, true)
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
    var state by remember { mutableStateOf<PeopleState?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var downloading by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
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
        scope.launch(Dispatchers.IO) { runCatching { store.save(next) } }
    }

    fun updateMeta(id: String, change: (PersonMeta) -> PersonMeta) {
        val s = state ?: return
        val group = groups.firstOrNull { it.id == id }
        val current = s.peopleMeta[id] ?: PersonMeta(centroid = group?.centroid ?: FloatArray(0))
        persist(s.copy(peopleMeta = s.peopleMeta + (id to change(current))))
    }

    fun scan() {
        val current = state ?: return
        if (job != null) return
        error = null
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val modelReady = withContext(Dispatchers.IO) {
                    val file = modelFile(context)
                    file.isFile && sha256(file.readBytes()) == PEOPLE_MODEL_SHA256
                }
                if (!modelReady) {
                    downloading = 0f
                    val ok = downloadModel(context) { downloading = it }
                    downloading = null
                    if (!ok) {
                        error = t("Model download failed. Check your connection and try again.",
                            "Unduhan model gagal. Cek koneksi lalu coba lagi.")
                        return@launch
                    }
                }
                val detector = FaceDetection.getClient(
                    FaceDetectorOptions.Builder()
                        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                        .build()
                )
                try {
                    val moduleClient = ModuleInstall.getClient(context)
                    val available = runCatching {
                        moduleClient.areModulesAvailable(detector).await().areModulesAvailable()
                    }.getOrDefault(false)
                    if (!available) {
                        // Minta Play services memasang modul wajah; kegagalan
                        // di sini harus terlihat, bukan ditelan lalu NPE.
                        moduleClient.installModules(
                            ModuleInstallRequest.newBuilder().addApi(detector).build()
                        ).await()
                    }
                    // Hasil Task dari Play services bisa null di perangkat
                    // yang modulnya belum siap; jangan teruskan ke API
                    // Kotlin non-null (itu NPE getClass() yang dilaporkan).
                    val env: Environment? = LiteRt.initialize(context).await()
                    requireNotNull(env) { "LiteRT module unavailable" }
                    val model = CompiledModel.create(
                        modelFile(context).absolutePath,
                        CompiledModel.Options(Accelerator.CPU), env,
                    )
                    val inputs = model.createInputBuffers()
                    val outputs = model.createOutputBuffers()
                    require(inputs.size >= 2 && outputs.isNotEmpty()) {
                        "Face model buffers unavailable"
                    }
                    try {
                        var working = current.copy(optedIn = true)
                        val pending = photos.filter { it.key !in working.scannedKeys }
                        total = pending.size; progress = 0
                        for (item in pending) {
                            ensureActive()
                            val faces = withContext(Dispatchers.Default) {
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
                                        val embedding = l2Normalize(outputs[0].readFloat().copyOf(128))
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
                            working = working.copy(
                                scannedKeys = working.scannedKeys + item.key,
                                faces = working.faces.filter { it.itemKey != item.key } + faces,
                            )
                            progress++
                            if (progress % 25 == 0) {
                                // Simpan centroid orang agar nama stabil antar pindaian.
                                val clustered = clusterFaces(working.faces, working.peopleMeta)
                                val meta = working.peopleMeta.toMutableMap()
                                clustered.forEach { g ->
                                    meta[g.id] = (meta[g.id] ?: PersonMeta()).copy(centroid = g.centroid)
                                }
                                working = working.copy(peopleMeta = meta)
                                withContext(Dispatchers.IO) { runCatching { store.save(working) } }
                                state = working
                            }
                        }
                        val clustered = clusterFaces(working.faces, working.peopleMeta)
                        val meta = working.peopleMeta.toMutableMap()
                        clustered.forEach { g ->
                            meta[g.id] = (meta[g.id] ?: PersonMeta()).copy(centroid = g.centroid)
                        }
                        working = working.copy(peopleMeta = meta)
                        withContext(Dispatchers.IO) { runCatching { store.save(working) } }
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
                error = when (peopleScanErrorKind(e)) {
                    PeopleScanError.ModuleUnavailable -> t(
                        "The face module from Google Play services is not ready yet. " +
                            "Keep the phone online for a moment, then try again.",
                        "Modul wajah dari Google Play services belum siap. " +
                            "Biarkan HP online sebentar, lalu coba lagi.")
                    PeopleScanError.ModelInvalid -> t(
                        "The face model could not be opened. Tap scan again to re-download it.",
                        "Model wajah tidak bisa dibuka. Ketuk pindai lagi untuk mengunduh ulang.")
                    PeopleScanError.Network -> t(
                        "Network trouble stopped the scan. Check your connection and try again.",
                        "Gangguan jaringan menghentikan pemindaian. Cek koneksi lalu coba lagi.")
                    PeopleScanError.Unknown -> t(
                        "Face scan stopped. Your photos are unchanged; try again in a moment.",
                        "Pemindaian wajah berhenti. Foto kamu tidak berubah; coba lagi sebentar lagi.")
                }
            } finally {
                downloading = null
                job = null
            }
        }
        job?.start()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t("People", "Orang"), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge)
            val s = state
            when {
                s == null -> Text(t("Loading…", "Memuat…"))
                !s.optedIn && groups.isEmpty() -> {
                    Text(t(
                        "Group photos by face, entirely on this device. Faces and embeddings never leave your phone. " +
                            "First use downloads a $PEOPLE_MODEL_DOWNLOAD_MB face model once; scanning then works offline. " +
                            "Vault, archive, hidden albums and trash are never scanned.",
                        "Kelompokkan foto menurut wajah, sepenuhnya di perangkat ini. Wajah dan embedding tidak pernah " +
                            "meninggalkan HP. Pemakaian pertama mengunduh model wajah $PEOPLE_MODEL_DOWNLOAD_MB sekali; " +
                            "sesudah itu pemindaian jalan offline. Vault, arsip, album tersembunyi, dan sampah tidak pernah dipindai.",
                    ), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { scan() }, enabled = job == null) {
                        Text(t("Download model and scan", "Unduh model dan pindai"))
                    }
                }
                else -> {
                    Text(t("$scannedCount of ${photos.size} photos scanned · ${groups.count { !it.hidden }} people",
                        "$scannedCount dari ${photos.size} foto dipindai · ${groups.count { !it.hidden }} orang"),
                        style = MaterialTheme.typography.bodyMedium)
                    if (job != null) {
                        LinearProgressIndicator(
                            progress = { if (total == 0) 0f else progress.toFloat() / total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(downloading?.let {
                            t("Downloading model ${(it * 100).toInt()}%", "Mengunduh model ${(it * 100).toInt()}%")
                        } ?: t("Scanning $progress of $total…", "Memindai $progress dari $total…"))
                        TextButton(onClick = { job?.cancel() }) { Text(t("Cancel", "Batal")) }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { scan() }) {
                                Text(t("Scan new photos", "Pindai foto baru"))
                            }
                            TextButton(onClick = { confirmDelete = true }) {
                                Text(t("Delete face data", "Hapus data wajah"))
                            }
                        }
                    }
                    if (groups.any { it.hidden }) {
                        TextButton(onClick = { showHidden = !showHidden }) {
                            Text(if (showHidden) t("Hide hidden people", "Sembunyikan yang disembunyikan")
                                else t("Show hidden people", "Tampilkan yang disembunyikan"))
                        }
                    }
                    if (visibleGroups.isEmpty() && job == null) {
                        Text(t("No person found in at least two photos yet.",
                            "Belum ada orang yang ditemukan di minimal dua foto."))
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(104.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(visibleGroups, key = { it.id }) { group ->
                            val cover = group.itemKeys.firstNotNullOfOrNull { byKey[it] }
                            Column(
                                Modifier.clickable(role = Role.Button) {
                                    val groupItems = group.itemKeys.mapNotNull { byKey[it] }
                                    if (groupItems.isNotEmpty()) onOpen(groupItems, groupItems.first())
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (cover != null) MediaThumb(cover, Modifier.size(88.dp), cornerRadius = 44)
                                Text(group.name.ifEmpty { t("Unnamed", "Tanpa nama") },
                                    style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                Text(t("${group.itemKeys.size} photos", "${group.itemKeys.size} foto"),
                                    style = MaterialTheme.typography.labelSmall)
                                Row {
                                    TextButton(onClick = { renaming = group }) {
                                        Text(t("Name", "Nama"))
                                    }
                                    TextButton(onClick = { merging = group }) {
                                        Text(t("Merge", "Gabung"))
                                    }
                                    TextButton(onClick = {
                                        updateMeta(group.id) { it.copy(hidden = !group.hidden) }
                                    }) {
                                        Text(if (group.hidden) t("Show", "Tampilkan") else t("Hide", "Sembunyikan"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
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
                Column {
                    groups.filter { it.id != group.id && !it.hidden }.forEach { target ->
                        TextButton(onClick = {
                            updateMeta(group.id) { it.copy(mergedInto = target.id) }
                            merging = null
                        }) {
                            Text(target.name.ifEmpty { t("Unnamed (${target.itemKeys.size} photos)",
                                "Tanpa nama (${target.itemKeys.size} foto)") })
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
                    scope.launch(Dispatchers.IO) { store.clear() }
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
