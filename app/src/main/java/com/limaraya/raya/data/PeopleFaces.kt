package com.limaraya.raya.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject

/**
 * Koleksi orang otomatis dari wajah, sepenuhnya di perangkat.
 *
 * Privasi: embedding wajah tidak pernah meninggalkan perangkat, tersimpan
 * terenkripsi AES-GCM dengan kunci AndroidKeyStore di penyimpanan privat
 * tanpa backup, dan bisa dihapus total dari UI. Pemindaian hanya jalan
 * sesudah opt-in eksplisit pengguna dan hanya atas foto yang sedang
 * terlihat di galeri (Vault/arsip/tersembunyi/sampah tidak ikut).
 */
internal data class FaceRecord(
    val itemKey: String,
    /** Kotak wajah ternormalisasi 0..1 terhadap foto. */
    val left: Float, val top: Float, val right: Float, val bottom: Float,
    /** Embedding ternormalisasi L2. */
    val embedding: FloatArray,
) {
    val id: String get() = "$itemKey@${(left * 1000).toInt()},${(top * 1000).toInt()}"
}

internal data class PersonGroup(
    val id: String,
    val name: String,
    val hidden: Boolean,
    val faceIds: List<String>,
    val itemKeys: List<String>,
    val centroid: FloatArray,
    /** Wajah terbesar grup, untuk sampul yang benar-benar wajahnya. */
    val coverFace: FaceRecord? = null,
)

/** Transform sampul wajah: skala + geser (fraksi ukuran kotak) agar wajah
 *  di tengah kotak persegi yang sudah di-crop tengah oleh ContentScale.Crop. */
internal data class FaceCoverTransform(val scale: Float, val shiftX: Float, val shiftY: Float)

internal fun faceCoverTransform(
    face: FaceRecord, imageWidth: Int, imageHeight: Int,
): FaceCoverTransform {
    val aspect = if (imageWidth > 0 && imageHeight > 0) {
        imageWidth.toFloat() / imageHeight
    } else 1f
    val cx = (face.left + face.right) / 2f
    val cy = (face.top + face.bottom) / 2f
    // Posisi pusat wajah sesudah crop-tengah ke persegi.
    val displayX = if (aspect > 1f) (cx - (1f - 1f / aspect) / 2f) * aspect else cx
    val displayY = if (aspect < 1f) (cy - (1f - aspect) / 2f) / aspect else cy
    val displayW = (face.right - face.left) * if (aspect > 1f) aspect else 1f
    val displayH = (face.bottom - face.top) * if (aspect < 1f) 1f / aspect else 1f
    val scale = (0.74f / maxOf(displayW, displayH, 0.01f)).coerceIn(1f, 3.2f)
    return FaceCoverTransform(
        scale = scale,
        shiftX = (0.5f - displayX) * scale,
        shiftY = (0.5f - displayY) * scale,
    )
}

internal data class PeopleState(
    val optedIn: Boolean = false,
    val scannedKeys: Set<String> = emptySet(),
    val faces: List<FaceRecord> = emptyList(),
    /** Nama/sembunyi/gabung per id orang yang stabil. */
    val peopleMeta: Map<String, PersonMeta> = emptyMap(),
)

internal data class PersonMeta(
    val name: String = "",
    val hidden: Boolean = false,
    val mergedInto: String? = null,
    val centroid: FloatArray = FloatArray(0),
)

internal fun cosine(a: FloatArray, b: FloatArray): Float {
    if (a.size != b.size || a.isEmpty()) return 0f
    var dot = 0f; var na = 0f; var nb = 0f
    for (i in a.indices) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i] }
    val denom = sqrt(na) * sqrt(nb)
    return if (denom == 0f) 0f else dot / denom
}

internal fun l2Normalize(v: FloatArray): FloatArray {
    val norm = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
    return if (norm == 0f) v.copyOf() else FloatArray(v.size) { v[it] / norm }
}

/**
 * Clustering greedy berbasis centroid (keluarga DBSCAN inkremental seperti
 * Immich): wajah masuk orang terdekat bila cosine >= ambang, selain itu
 * membuka orang baru. Orang dengan <2 wajah tidak ditampilkan sebagai
 * koleksi agar wajah sekali lewat tidak jadi sampah koleksi.
 */
/** Kelas kegagalan pemindaian wajah untuk pesan pengguna yang bisa ditindaklanjuti. */
internal enum class PeopleScanError { ModuleUnavailable, ModelInvalid, Network, Permission, Unknown }

/** Tahap pemindaian tempat kegagalan terjadi, untuk diagnostik lokal.
 *  MlKitInit/DetectorCreate dipisah dari ModelHash: diagnostik 26 Des 2026
 *  berlabel ModelHash padahal yang meledak FaceDetection.getClient()
 *  sesudah hash lolos, jadi label lama menyesatkan diagnosis. */
internal enum class PeopleScanStage {
    ModelHash, MlKitInit, DetectorCreate, ModuleInstall, LiteRtInit,
    ModelOpen, Detect, Embed, Save, Unknown
}

/**
 * Token "sudah dipindai" yang sadar revisi: foto yang diedit (generation /
 * ukuran / waktu ubah berubah) dipindai ulang otomatis, bukan dianggap
 * selesai selamanya hanya karena URI-nya sama. Entri lama tanpa token
 * (URI polos dari build sebelum 26 Des 2026) tetap dihormati sebagai
 * sudah dipindai, lalu dimigrasi ke token saat worker berikutnya jalan.
 */
internal fun peopleScannedToken(
    key: String, generationModified: Long, sizeBytes: Long, dateModifiedSec: Long,
): String = "$key#$generationModified#$sizeBytes#$dateModifiedSec"

internal fun peopleScannedToken(item: MediaItem): String = peopleScannedToken(
    item.key, item.generationModified, item.sizeBytes, item.dateModifiedSec)

internal fun peopleIsScanned(item: MediaItem, scanned: Set<String>): Boolean =
    peopleScannedToken(item) in scanned || item.key in scanned

/** Modul Play services belum siap sesudah ditunggu; bukan galat foto. */
internal class PeopleModuleNotReadyException(message: String) : Exception(message)

internal fun peopleScanErrorKind(error: Throwable): PeopleScanError {
    val chain = generateSequence(error) { it.cause }.toList()
    val text = chain
        .joinToString(" ") { "${it.javaClass.name} ${it.message.orEmpty()}" }
        .lowercase()
    return when {
        error is PeopleModuleNotReadyException -> PeopleScanError.ModuleUnavailable
        // ApiException Play services ("17: API ... is not available on this
        // device") dan MlKitException "Waiting for the face detection
        // module to be downloaded" dulu lolos jadi pesan generik.
        // NPE getClass() dari FaceDetection.getClient() saat registrar
        // ML Kit hilang dari build minified (26 Des 2026): itu kegagalan
        // modul/inisialisasi, bukan galat tak dikenal.
        "nullpointerexception" in text && "getclass" in text ->
            PeopleScanError.ModuleUnavailable
        "apiexception" in text || "mlkitexception" in text ||
            "module" in text || "mlkit" in text || "play services" in text ||
            "not downloaded" in text || "to be downloaded" in text ||
            "waiting for" in text || "not available" in text ||
            "unavailable" in text || "dynamite" in text ->
            PeopleScanError.ModuleUnavailable
        "securityexception" in text || "permission denial" in text ->
            PeopleScanError.Permission
        "model" in text || "tflite" in text || "litert" in text ||
            "compiledmodel" in text -> PeopleScanError.ModelInvalid
        "unknownhost" in text || "timeout" in text || "network" in text ||
            "connect" in text -> PeopleScanError.Network
        else -> PeopleScanError.Unknown
    }
}

/** Kegagalan sistemik menghentikan scan; kegagalan per foto dilewati. */
internal fun peopleScanFailureIsSystemic(error: Throwable): Boolean =
    peopleScanErrorKind(error) == PeopleScanError.ModuleUnavailable ||
        peopleScanErrorKind(error) == PeopleScanError.ModelInvalid

/** Buang URI/path dari pesan galat sebelum masuk diagnostik yang disalin. */
internal fun sanitizePeopleDiagnostic(text: String): String = text
    .replace(Regex("content://\\S+"), "content://…")
    .replace(Regex("file://\\S+"), "file://…")
    .replace(Regex("/(storage|data|sdcard)/\\S+"), "/…")
    .take(600)

/**
 * Laporan kegagalan scan lokal: tahap + kelas/pesan galat tersanitasi +
 * versi, tanpa URI foto, tanpa data wajah. Bobby bisa menyalinnya dari
 * sheet Orang agar diagnosis berikutnya berbasis galat asli.
 */
internal fun formatPeopleScanDiagnostic(
    timeIso: String,
    appVersion: String,
    androidVersion: String,
    device: String,
    stage: PeopleScanStage,
    error: Throwable,
    processed: Int,
    total: Int,
    skipped: Int,
): String {
    val chain = generateSequence(error) { it.cause }.take(4).joinToString("\n") {
        "  ${it.javaClass.name}: ${sanitizePeopleDiagnostic(it.message.orEmpty())}"
    }
    return """
        Raya Gallery — diagnostik pemindaian wajah
        Waktu: $timeIso
        Aplikasi: $appVersion
        Android: $androidVersion
        Perangkat: $device
        Tahap: $stage
        Progres: $processed dari $total foto, $skipped dilewati
        Galat:
        $chain
    """.trimIndent()
}

internal const val FACE_CLUSTER_THRESHOLD = 0.55f
internal const val FACE_MIN_GROUP = 2

internal fun clusterFaces(
    faces: List<FaceRecord>,
    meta: Map<String, PersonMeta>,
    threshold: Float = FACE_CLUSTER_THRESHOLD,
): List<PersonGroup> {
    data class Bucket(
        val id: String, val faces: MutableList<FaceRecord>,
        var centroid: FloatArray, var weight: Int,
    )
    val buckets = mutableListOf<Bucket>()
    // Orang lama dikenali lagi lewat centroid tersimpan agar nama tidak hilang
    // saat wajah baru masuk.
    for ((id, m) in meta) {
        if (m.centroid.isNotEmpty()) {
            // Bobot awal: centroid tersimpan mewakili banyak wajah lama,
            // jangan tertimpa satu wajah baru pertama.
            buckets += Bucket(id, mutableListOf(), l2Normalize(m.centroid), weight = 8)
        }
    }
    // Embedding dan centroid selalu ternormalisasi L2, jadi cosine = dot.
    fun dot(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var sum = 0f
        for (i in a.indices) sum += a[i] * b[i]
        return sum
    }
    for (face in faces.sortedBy { it.id }) {
        var best: Bucket? = null
        var bestScore = threshold
        for (bucket in buckets) {
            val score = dot(face.embedding, bucket.centroid)
            if (score >= bestScore) { best = bucket; bestScore = score }
        }
        if (best != null) {
            best.faces += face
            val w = best.weight
            best.centroid = l2Normalize(FloatArray(face.embedding.size) { i ->
                (best.centroid[i] * w + face.embedding[i]) / (w + 1)
            })
            best.weight = w + 1
        } else {
            buckets += Bucket(UUID.randomUUID().toString(), mutableListOf(face),
                l2Normalize(face.embedding), weight = 1)
        }
    }
    // Terapkan gabungan manual: wajah orang sumber pindah ke target.
    val byId = buckets.associateBy { it.id }.toMutableMap()
    for ((id, m) in meta) {
        val target = m.mergedInto?.let { byId[it] } ?: continue
        val source = byId.remove(id) ?: continue
        target.faces += source.faces
    }
    return byId.values
        .filter { it.faces.size >= FACE_MIN_GROUP }
        .map { bucket ->
            val m = meta[bucket.id]
            PersonGroup(
                id = bucket.id,
                name = m?.name.orEmpty(),
                hidden = m?.hidden == true,
                faceIds = bucket.faces.map { it.id },
                itemKeys = bucket.faces.map { it.itemKey }.distinct(),
                centroid = bucket.centroid,
                coverFace = bucket.faces.maxByOrNull {
                    (it.right - it.left) * (it.bottom - it.top)
                },
            )
        }
        .sortedByDescending { it.itemKeys.size }
}

/** Penyimpanan terenkripsi lokal untuk data wajah. */
internal class PeopleStore(context: Context) {
    private val file = File(context.noBackupFilesDir, "people-faces.bin")

    fun load(): PeopleState {
        if (!file.isFile) return PeopleState()
        return runCatching {
            val raw = file.readBytes()
            require(raw.size > 12) { "people store truncated" }
            val iv = raw.copyOfRange(0, 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            decode(JSONObject(String(cipher.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8)))
        }.getOrElse {
            // Berkas rusak jangan diam-diam ditimpa simpan berikutnya:
            // sisihkan sebagai bukti, mulai dari keadaan kosong.
            runCatching {
                file.renameTo(File(file.parentFile, file.name + ".corrupt-" + System.currentTimeMillis()))
            }
            PeopleState()
        }
    }

    fun save(state: PeopleState) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val body = cipher.doFinal(encode(state).toString().toByteArray(Charsets.UTF_8))
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeBytes(cipher.iv + body)
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    fun clear() {
        file.delete()
        File(file.parentFile, file.name + ".tmp").delete()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private fun encodeVector(v: FloatArray): String {
        val buffer = ByteBuffer.allocate(v.size * 4)
        v.forEach { buffer.putFloat(it) }
        return Base64.encodeToString(buffer.array(), Base64.NO_WRAP)
    }

    private fun decodeVector(s: String): FloatArray {
        val bytes = Base64.decode(s, Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(bytes)
        return FloatArray(bytes.size / 4) { buffer.getFloat(it * 4) }
    }

    private fun encode(state: PeopleState): JSONObject = JSONObject().apply {
        put("optedIn", state.optedIn)
        put("scanned", JSONArray(state.scannedKeys.toList()))
        put("faces", JSONArray().apply {
            state.faces.forEach { f ->
                put(JSONObject().apply {
                    put("k", f.itemKey); put("l", f.left.toDouble()); put("t", f.top.toDouble())
                    put("r", f.right.toDouble()); put("b", f.bottom.toDouble())
                    put("e", encodeVector(f.embedding))
                })
            }
        })
        put("meta", JSONObject().apply {
            state.peopleMeta.forEach { (id, m) ->
                put(id, JSONObject().apply {
                    put("name", m.name); put("hidden", m.hidden)
                    m.mergedInto?.let { put("mergedInto", it) }
                    if (m.centroid.isNotEmpty()) put("centroid", encodeVector(m.centroid))
                })
            }
        })
    }

    private fun decode(root: JSONObject): PeopleState {
        val scanned = root.optJSONArray("scanned")?.let { arr ->
            (0 until arr.length()).map { arr.getString(it) }.toSet()
        } ?: emptySet()
        val faces = root.optJSONArray("faces")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FaceRecord(
                    itemKey = o.getString("k"),
                    left = o.getDouble("l").toFloat(), top = o.getDouble("t").toFloat(),
                    right = o.getDouble("r").toFloat(), bottom = o.getDouble("b").toFloat(),
                    embedding = decodeVector(o.getString("e")),
                )
            }
        } ?: emptyList()
        val meta = mutableMapOf<String, PersonMeta>()
        root.optJSONObject("meta")?.let { obj ->
            obj.keys().forEach { id ->
                val o = obj.getJSONObject(id)
                meta[id] = PersonMeta(
                    name = o.optString("name"),
                    hidden = o.optBoolean("hidden"),
                    mergedInto = o.optString("mergedInto").ifEmpty { null },
                    centroid = o.optString("centroid").takeIf { it.isNotEmpty() }
                        ?.let { decodeVector(it) } ?: FloatArray(0),
                )
            }
        }
        return PeopleState(root.optBoolean("optedIn"), scanned, faces, meta)
    }

    private companion object { const val ALIAS = "raya-people-faces" }
}
