package com.limaraya.raya.data

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.security.DigestInputStream
import java.security.DigestOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Vault terenkripsi Raya — desain kripto (orisinal, lokal sepenuhnya):
 *
 * - Di perangkat: AES-256-GCM, kunci dibuat & tinggal di Android Keystore
 *   (alias [VAULT_KEY_ALIAS], tidak bisa diekspor). IV acak per berkas
 *   (dihasilkan Keystore/Cipher), tag GCM 128 bit diverifikasi saat dekripsi. Berkas item di
 *   `filesDir/vault/<uuid>.rayav`; metadata (nama asli, mime, ukuran,
 *   tanggal, dimensi/durasi) dalam satu berkas metadata terenkripsi
 *   `meta.rayav` dengan format yang sama. Nama berkas di disk tidak
 *   membocorkan apa pun. Tanpa kunci Keystore, isi tidak bisa dibaca.
 * - Format berkas terenkripsi: magic "RAYAVLT1" + 1 byte panjang IV + IV +
 *   ciphertext (tag GCM menempel di akhir oleh Cipher).
 * - PIN gerbang masuk: hash PBKDF2-HMAC-SHA256 + garam acak di
 *   SharedPreferences "raya_vault", tidak pernah plaintext, dibandingkan
 *   constant-time. PIN adalah gerbang aplikasi; kunci Keystore sengaja
 *   TIDAK diikat autentikasi per-operasi (auth-bound) supaya ekspor/impor
 *   dan dekripsi batch tidak meminta biometrik berulang — batas jujurnya:
 *   perlindungan utama adalah sandbox aplikasi + Keystore + FLAG_SECURE,
 *   bukan PIN sebagai kunci enkripsi.
 * - Ekspor portable `.rayavault`: arsip zip berisi manifest.json (garam,
 *   iterasi, verifier), meta.enc dan items/<uuid>.enc. Semua dienkripsi
 *   ulang dengan kunci ekspor AES-256 hasil PBKDF2-HMAC-SHA256 dari kata
 *   sandi pengguna (600.000 iterasi, garam acak 16 byte, IV acak per
 *   berkas). Verifier = enkripsi teks tetap; kata sandi salah gagal di
 *   verifikasi tag GCM. Impor di perangkat lain cukup kata sandi itu,
 *   lalu item dienkripsi ulang dengan kunci Keystore perangkat tujuan.
 *
 * Tidak ada jaringan, tidak ada log PIN/kunci/kata sandi di mana pun.
 * Semua fungsi [VaultStore] blocking I/O — panggil dari Dispatchers.IO.
 */

private const val VAULT_PREFS = "raya_vault"
private const val VAULT_KEY_ALIAS = "raya_vault"
private const val PBKDF2_ITERATIONS = 600_000
private const val SALT_BYTES = 16
private const val GCM_TAG_BITS = 128
private val VAULT_MAGIC = "RAYAVLT1".toByteArray(Charsets.US_ASCII)
private const val EXPORT_VERIFIER_TEXT = "RAYA-VAULT-OK-v1"
private const val CHUNK = 64 * 1024

private val secureRandom = SecureRandom()

private fun randomBytes(count: Int): ByteArray =
    ByteArray(count).also { secureRandom.nextBytes(it) }

private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

private fun unb64(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)

/** Kunci AES-256 dari kata sandi/PIN via PBKDF2-HMAC-SHA256. */
private fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
    val spec = PBEKeySpec(password, salt, iterations, 256)
    return try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
    } finally {
        spec.clearPassword()
    }
}

// ---------------------------------------------------------------------------
// AppLock: PIN gerbang masuk (hash PBKDF2 + garam, bukan kunci enkripsi)
// ---------------------------------------------------------------------------

object AppLock {

    private const val KEY_SALT = "pin_salt"
    private const val KEY_HASH = "pin_hash"
    private const val KEY_ITERATIONS = "pin_iterations"
    private const val KEY_FAILS = "pin_fails"
    private const val KEY_LOCKED_UNTIL = "pin_locked_until"
    private const val KEY_LOCK_DURATION = "pin_lock_duration"
    private const val KEY_LOCK_STARTED_ELAPSED = "pin_lock_started_elapsed"
    private const val KEY_LOCK_BOOT_COUNT = "pin_lock_boot_count"

    private fun bootCount(context: Context): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun remainingMs(context: Context, p: android.content.SharedPreferences): Long =
        pinLockoutRemainingMs(
            durationMs = p.getLong(KEY_LOCK_DURATION, 0L),
            startedElapsedMs = p.getLong(KEY_LOCK_STARTED_ELAPSED, 0L),
            storedBootCount = p.getInt(KEY_LOCK_BOOT_COUNT, -1),
            lockedUntilWallMs = p.getLong(KEY_LOCKED_UNTIL, 0L),
            nowElapsedMs = SystemClock.elapsedRealtime(),
            nowBootCount = bootCount(context),
            nowWallMs = System.currentTimeMillis(),
        )

    private fun prefs(context: Context, gallery: Boolean) =
        context.getSharedPreferences(if (gallery) "raya_gallery_gate" else VAULT_PREFS, Context.MODE_PRIVATE)

    fun hasPin(context: Context, gallery: Boolean = false): Boolean =
        prefs(context, gallery).contains(KEY_HASH) && prefs(context, gallery).contains(KEY_SALT)

    private fun biometricOptInFile(context: Context) =
        android.util.AtomicFile(File(context.noBackupFilesDir, "vault_biometrics_explicit_v1"))

    // No-backup storage makes an opt-in specific to this installed device.
    internal fun vaultBiometricsEnabled(context: Context): Boolean = runCatching {
        hasPin(context) && biometricOptInFile(context).readFully().contentEquals(byteArrayOf(1))
    }.getOrDefault(false)

    internal fun setVaultBiometricsEnabled(context: Context, enabled: Boolean): Boolean = runCatching {
        val flag = biometricOptInFile(context)
        if (!enabled) {
            flag.delete()
            return@runCatching !flag.baseFile.exists()
        }
        if (!hasPin(context)) return@runCatching false
        val stream = flag.startWrite()
        try {
            stream.write(1)
            flag.finishWrite(stream)
        } catch (e: Exception) {
            flag.failWrite(stream)
            throw e
        }
        vaultBiometricsEnabled(context)
    }.getOrDefault(false)

    fun setPin(context: Context, pin: String, gallery: Boolean = false): Boolean {
        if (!gallery && !setVaultBiometricsEnabled(context, false)) return false
        val salt = randomBytes(SALT_BYTES)
        val hash = pbkdf2(pin.toCharArray(), salt, PBKDF2_ITERATIONS)
        return prefs(context, gallery).edit()
            .putString(KEY_SALT, b64(salt))
            .putString(KEY_HASH, b64(hash))
            .putInt(KEY_ITERATIONS, PBKDF2_ITERATIONS)
            .putInt(KEY_FAILS, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .putLong(KEY_LOCK_DURATION, 0L)
            .putLong(KEY_LOCK_STARTED_ELAPSED, 0L)
            .putInt(KEY_LOCK_BOOT_COUNT, -1)
            .commit()
    }

    /**
     * Verifikasi PIN constant-time. Sesudah 5 kegagalan berturut-turut ada
     * jeda paksa yang berlipat (30 detik, 1 menit, … maks 5 menit) supaya
     * tebak-tebakan PIN pendek tidak bebas. Selama jeda, selalu false.
     */
    fun verifyPin(context: Context, pin: String, gallery: Boolean = false): Boolean =
        // Prefs hasil restore bisa bertipe salah (ClassCastException):
        // gerbang PIN tidak boleh crash loop.
        runCatching { verifyPinInner(context, pin, gallery) }.getOrDefault(false)

    private fun verifyPinInner(context: Context, pin: String, gallery: Boolean): Boolean {
        val p = prefs(context, gallery)
        if (remainingMs(context, p) > 0L) return false
        val salt = p.getString(KEY_SALT, null)?.let { runCatching { unb64(it) }.getOrNull() }
            ?: return false
        val expected = p.getString(KEY_HASH, null)?.let { runCatching { unb64(it) }.getOrNull() }
            ?: return false
        // Iterasi dari prefs bisa rusak/dimanipulasi; nilai <=0 membuat
        // PBEKeySpec melempar dan meng-crash gerbang PIN.
        val iterations = p.getInt(KEY_ITERATIONS, PBKDF2_ITERATIONS)
            .coerceIn(1, 2_000_000)
        if (salt.isEmpty() || expected.isEmpty()) return false
        val actual = pbkdf2(pin.toCharArray(), salt, iterations)
        val ok = MessageDigest.isEqual(expected, actual)
        if (ok) {
            p.edit().putInt(KEY_FAILS, 0).putLong(KEY_LOCKED_UNTIL, 0L)
                .putLong(KEY_LOCK_DURATION, 0L).putLong(KEY_LOCK_STARTED_ELAPSED, 0L)
                .putInt(KEY_LOCK_BOOT_COUNT, -1).apply()
        } else {
            val fails = p.getInt(KEY_FAILS, 0) + 1
            val editor = p.edit().putInt(KEY_FAILS, fails)
            val delayMs = pinLockoutDelayMs(fails)
            if (delayMs > 0L) {
                // Jam monotonik + boot count: mengubah jam dinding tidak
                // memotong jeda selama boot yang sama (PinLockoutLogic).
                editor.putLong(KEY_LOCKED_UNTIL, System.currentTimeMillis() + delayMs)
                    .putLong(KEY_LOCK_DURATION, delayMs)
                    .putLong(KEY_LOCK_STARTED_ELAPSED, SystemClock.elapsedRealtime())
                    .putInt(KEY_LOCK_BOOT_COUNT, bootCount(context))
            }
            editor.apply()
        }
        return ok
    }

    fun clearPin(context: Context, gallery: Boolean = false) {
        if (!gallery) setVaultBiometricsEnabled(context, false)
        prefs(context, gallery).edit()
            .remove(KEY_SALT).remove(KEY_HASH).remove(KEY_ITERATIONS)
            .remove(KEY_FAILS).remove(KEY_LOCKED_UNTIL)
            .remove(KEY_LOCK_DURATION).remove(KEY_LOCK_STARTED_ELAPSED)
            .remove(KEY_LOCK_BOOT_COUNT)
            .apply()
    }

    /** Sisa jeda paksa sesudah PIN salah berulang; 0 bila boleh mencoba. */
    fun lockoutRemainingMs(context: Context, gallery: Boolean = false): Long =
        remainingMs(context, prefs(context, gallery))
}

// ---------------------------------------------------------------------------
// Model + penyimpanan vault
// ---------------------------------------------------------------------------

/** Satu item di dalam vault. Metadata ini hanya ada di berkas terenkripsi. */
data class VaultItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateMs: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val isVideo: Boolean,
    /** True bila file asli diketahui masih ada di library (pengguna
     *  menolak hapus, atau belum terkonfirmasi terhapus). */
    val originalRemaining: Boolean,
    val albumId: String? = null,
    val albumLabel: String? = null,
    /** Kunci URI sumber di library, hanya di metadata terenkripsi.
     *  Dipakai mencegah salinan ganda; null untuk item lama/impor. */
    val sourceKey: String? = null,
)

internal fun visibleVaultAlbumMedia(items: List<MediaItem>): List<MediaItem> =
    vaultAlbumSnapshot(items, MediaItem::key) { isLocalVaultAlbumSource(it.key, it.mimeType, it.trashed) }

internal enum class VaultRestoreResult { Moved, CopyPublishedVaultRetained, CopyPublishedEncryptedFileRetained, Failed }

/** What a MediaStore existence check proved about one pending original. */
internal enum class VaultOriginalExistence { Exists, Gone, Unverifiable, CheckFailed }

internal data class VaultDeleteReconcileOutcome(
    /** Pending ids whose original is proven gone: mark not-remaining. */
    val goneIds: Set<String>,
    /** Ids kept in the journal for a later retry (check itself failed). */
    val retainedJournalIds: Set<String>,
)

/**
 * Pure reconcile for a journaled delete-originals consent whose callback
 * may never have arrived (lock, process death). Only a proven-gone
 * original clears `originalRemaining`; an existing or unverifiable one
 * keeps it. Ids absent from [existence] are no longer in the Vault and
 * leave the journal; a failed check stays journaled for the next retry
 * instead of guessing either way.
 */
internal fun reconcilePendingDelete(
    pendingIds: Set<String>,
    existence: Map<String, VaultOriginalExistence>,
): VaultDeleteReconcileOutcome = VaultDeleteReconcileOutcome(
    goneIds = pendingIds.filterTo(linkedSetOf()) { existence[it] == VaultOriginalExistence.Gone },
    retainedJournalIds = pendingIds.filterTo(linkedSetOf()) {
        existence[it] == VaultOriginalExistence.CheckFailed
    },
)

object VaultStore {

    private val lock = Any()

    /** Grid vault bisa meminta belasan thumbnail sekaligus; tiap
     *  thumbnail mendekripsi berkas penuh ke temp. Batasi 3 bersamaan
     *  supaya scroll tidak membanjiri I/O + disk temp. */
    private val thumbSemaphore = java.util.concurrent.Semaphore(3)

    private fun vaultDir(context: Context): File =
        File(context.filesDir, "vault").apply { mkdirs() }

    private fun metaFile(context: Context): File = File(vaultDir(context), VAULT_METADATA_NAME)

    private fun itemFile(context: Context, id: String): File =
        File(vaultDir(context), "$id.rayav")

    /** A missing credential cannot silently open or re-create a protected vault. */
    internal fun hasProtectedContents(context: Context): Boolean = synchronized(lock) {
        val directory = File(context.filesDir, "vault")
        if (!directory.exists()) false else directory.listFiles()?.any { it.name.endsWith(".rayav") } != false
    }

    private const val DISABLED_MARKER = "vault_disabled_v1"

    private fun disabledFlag(context: Context) =
        android.util.AtomicFile(File(context.noBackupFilesDir, DISABLED_MARKER))

    internal fun isDisabled(context: Context): Boolean = runCatching {
        val files = context.noBackupFilesDir.list() ?: return@runCatching true
        DISABLED_MARKER in files || "$DISABLED_MARKER.bak" in files
    }.getOrDefault(true)

    /** Stored marker only. Never remove credentials, keys, or an index to disable the UI. */
    internal fun changeAvailability(context: Context, pin: String, enable: Boolean): VaultAvailabilityChange =
        synchronized(lock) {
            if (!runCatching { AppLock.verifyPin(context, pin) }.getOrDefault(false)) {
                return VaultAvailabilityChange.IncorrectPin
            }
            if (!enable) {
                val rootEntries = context.filesDir.list() ?: return VaultAvailabilityChange.Unverified
                val directory = File(context.filesDir, "vault")
                val exists = "vault" in rootEntries
                val status = exactVaultInventory(exists, if (exists) directory.list()?.toList() else null) {
                    val key = runCatching {
                        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                        (store.getEntry(VAULT_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
                    }.getOrNull() ?: return@exactVaultInventory null
                    runCatching {
                        val meta = File(directory, VAULT_METADATA_NAME)
                        if (!meta.isFile || meta.length() !in 1L..16384L) return@runCatching null
                        val output = ByteArrayOutputStream()
                        FileInputStream(meta).use { decryptStream(it, output, key) }
                        val index = JSONObject(output.toString(Charsets.UTF_8.name()))
                        val version = index.opt("version") as? Number ?: return@runCatching null
                        if (version.toDouble() != 1.0) return@runCatching null
                        index.optJSONArray("items")?.let { it.length() == 0 }
                    }.getOrNull()
                }
                when (status) {
                    VaultInventoryStatus.NotEmpty -> return VaultAvailabilityChange.NotEmpty
                    VaultInventoryStatus.Unverified -> return VaultAvailabilityChange.Unverified
                    VaultInventoryStatus.Empty -> Unit
                }
            }
            val saved = runCatching {
                val flag = disabledFlag(context)
                if (enable) flag.delete() else {
                    val stream = flag.startWrite()
                    try {
                        stream.write(1)
                        flag.finishWrite(stream)
                    } catch (error: Exception) {
                        flag.failWrite(stream)
                        throw error
                    }
                }
                // Fail closed rather than presenting an unreadable flag as disabled successfully.
                val entries = context.noBackupFilesDir.list() ?: return@runCatching false
                val disabled = DISABLED_MARKER in entries || "$DISABLED_MARKER.bak" in entries
                disabled != enable
            }.getOrDefault(false)
            if (saved) VaultAvailabilityChange.Changed else VaultAvailabilityChange.Unverified
        }

    /** Folder temp plaintext sesaat (viewer video); privat aplikasi. */
    fun tempDir(context: Context): File =
        File(context.cacheDir, "vault_tmp").apply { mkdirs() }

    fun clearTemp(context: Context) {
        runCatching {
            // A portable import may still be in progress; its staging folder
            // is cleaned by its own finally block, not by UI lock events.
            tempDir(context).listFiles()?.filter {
                it.name.startsWith("view_") && !it.isDirectory
            }?.forEach { it.delete() }
        }
    }

    /** Called synchronously once, before any Vault screen/reader can start. */
    internal fun clearAbandonedTemp(context: Context) {
        runCatching {
            val root = File(context.cacheDir, "vault_tmp")
            if (!root.exists() || Files.isSymbolicLink(root.toPath())) return@runCatching
            root.listFiles()?.forEach { child ->
                // Only our known staging names from earlier process lifetimes.
                if (child.name.startsWith("view_") && !child.isDirectory) child.delete()
                else if (child.name.startsWith("import_") && child.isDirectory &&
                    !Files.isSymbolicLink(child.toPath())
                ) {
                    child.listFiles()?.forEach { entry ->
                        if (!entry.isDirectory) entry.delete()
                    }
                    child.delete()
                }
            }
        }
    }

    // --- Kunci Keystore ---------------------------------------------------

    private fun vaultKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(VAULT_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)
            ?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore",
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                VAULT_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    // --- Enkripsi/dekripsi stream format RAYAVLT1 -------------------------

    private fun encryptStream(input: InputStream, output: OutputStream, key: SecretKey) {
        // IV dihasilkan Cipher (untuk kunci Keystore: oleh Keystore sendiri,
        // sesuai randomizedEncryptionRequired) — acak dan unik per berkas.
        // IV dari caller akan ditolak Keystore, jadi jangan sediakan sendiri.
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key)
        }
        val iv = cipher.iv
        require(iv != null && iv.size in 8..32) { "IV GCM tidak tersedia" }
        output.write(VAULT_MAGIC)
        output.write(iv.size)
        output.write(iv)
        val buffer = ByteArray(CHUNK)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) cipher.update(buffer, 0, read)?.let { output.write(it) }
        }
        output.write(cipher.doFinal())
        output.flush()
    }

    /**
     * Dekripsi stream; melempar IOException/AEADBadTagException bila berkas
     * rusak atau kunci salah. Mengembalikan jumlah byte plaintext.
     */
    private fun decryptStream(input: InputStream, output: OutputStream, key: SecretKey): Long {
        val magic = ByteArray(VAULT_MAGIC.size)
        if (!readFully(input, magic) || !magic.contentEquals(VAULT_MAGIC)) {
            throw IOException("Bukan berkas vault Raya")
        }
        val ivLength = input.read()
        if (ivLength !in 8..32) throw IOException("Header vault tidak valid")
        val iv = ByteArray(ivLength)
        if (!readFully(input, iv)) throw IOException("Header vault terpotong")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        var total = 0L
        val buffer = ByteArray(CHUNK)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) {
                cipher.update(buffer, 0, read)?.let {
                    output.write(it); total += it.size
                }
            }
        }
        // doFinal memverifikasi tag GCM; gagal = berkas/kunci salah.
        val tail = cipher.doFinal()
        output.write(tail)
        total += tail.size
        output.flush()
        return total
    }

    private fun readFully(input: InputStream, target: ByteArray): Boolean {
        var offset = 0
        while (offset < target.size) {
            val read = input.read(target, offset, target.size - offset)
            if (read <= 0) return false
            offset += read
        }
        return true
    }

    private fun encryptBytes(plain: ByteArray, key: SecretKey): ByteArray {
        val out = ByteArrayOutputStream()
        encryptStream(ByteArrayInputStream(plain), out, key)
        return out.toByteArray()
    }

    private fun decryptBytes(cipherBytes: ByteArray, key: SecretKey): ByteArray {
        val out = ByteArrayOutputStream()
        decryptStream(ByteArrayInputStream(cipherBytes), out, key)
        return out.toByteArray()
    }

    // --- Metadata terenkripsi ----------------------------------------------

    private fun itemToJson(item: VaultItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("name", item.name)
        put("mime", item.mimeType)
        put("size", item.sizeBytes)
        put("dateMs", item.dateMs)
        put("w", item.width)
        put("h", item.height)
        put("dur", item.durationMs)
        put("video", item.isVideo)
        put("origRemaining", item.originalRemaining)
        if (!item.sourceKey.isNullOrBlank()) put("src", item.sourceKey)
        if (item.albumId != null && item.albumLabel != null) {
            put("albumId", item.albumId)
            put("albumLabel", item.albumLabel)
        }
    }

    private fun itemFromJson(obj: JSONObject): VaultItem {
        val album = VaultAlbumGroup.fromStored(obj.optString("albumId"), obj.optString("albumLabel"))
        return VaultItem(
            id = obj.getString("id"),
            name = obj.optString("name", "tanpa-nama"),
            mimeType = obj.optString("mime", "application/octet-stream"),
            sizeBytes = obj.optLong("size", 0L),
            dateMs = obj.optLong("dateMs", 0L),
            width = obj.optInt("w", 0),
            height = obj.optInt("h", 0),
            durationMs = obj.optLong("dur", 0L),
            isVideo = obj.optBoolean("video", false),
            originalRemaining = obj.optBoolean("origRemaining", false),
            albumId = album?.id,
            albumLabel = album?.label,
            sourceKey = obj.optString("src").takeIf { it.isNotBlank() && it.length <= 1024 },
        )
    }

    private fun metaToJsonBytes(items: List<VaultItem>): ByteArray {
        val array = JSONArray()
        items.forEach { array.put(itemToJson(it)) }
        return JSONObject().put("version", 1).put("items", array)
            .toString().toByteArray(Charsets.UTF_8)
    }

    private fun metaFromJsonBytes(bytes: ByteArray): List<VaultItem> {
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        // Never interpret an unreadable or unexpected index as an empty
        // Vault: a later save must not silently discard its valid entries.
        require((root.opt("version") as? Number)?.toDouble() == 1.0) { "Unsupported Vault metadata" }
        val array = root.getJSONArray("items")
        val ids = HashSet<String>()
        return (0 until array.length()).map { index ->
            val obj = array.getJSONObject(index)
            val id = obj.getString("id")
            require(isCanonicalVaultId(id) && ids.add(id)) { "Invalid or duplicate Vault ID" }
            itemFromJson(obj)
        }
    }

    /** Baca metadata; berkas belum ada = vault kosong. Melempar bila rusak. */
    fun list(context: Context): List<VaultItem> = synchronized(lock) {
        val file = metaFile(context)
        if (!file.exists()) {
            val entries = file.parentFile?.listFiles() ?: throw IOException("Vault inventory unavailable")
            if (entries.any { it.name.endsWith(".rayav") || it.name == "meta.tmp" }) {
                throw IOException("Vault metadata is missing; existing encrypted files retained")
            }
            return emptyList()
        }
        val plain = FileInputStream(file).use { input ->
            val out = ByteArrayOutputStream()
            decryptStream(input, out, vaultKey())
            out.toByteArray()
        }
        metaFromJsonBytes(plain).sortedByDescending { it.dateMs }
    }

    /** Replace only after the encrypted temporary metadata is complete and flushed. */
    private fun saveMeta(context: Context, items: List<VaultItem>, key: SecretKey = vaultKey()) {
        val tmp = File(vaultDir(context), "meta.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                encryptStream(ByteArrayInputStream(metaToJsonBytes(items)), out, key)
                out.fd.sync()
            }
            if (!tmp.renameTo(metaFile(context))) throw IOException("Vault metadata commit failed")
        } finally {
            tmp.delete()
        }
    }

    // --- Tambah / hapus / tandai -------------------------------------------

    /**
     * Encrypt and verify the existing per-item format. Keeps the original in the
     * library. Not visible in the Vault until the encrypted index is committed.
     */
    private fun stageVerifiedCopy(
        context: Context,
        item: MediaItem,
        key: SecretKey,
        group: VaultAlbumGroup? = null,
    ): VaultItem? {
        val id = UUID.randomUUID().toString()
        val tmp = File(vaultDir(context), "$id.tmp")
        return try {
            val input = context.contentResolver.openInputStream(item.uri) ?: return null
            input.use { stream ->
                FileOutputStream(tmp).use { out ->
                    encryptStream(stream, out, key)
                    out.fd.sync()
                }
            }
            val plainSize = FileInputStream(tmp).use { stream ->
                decryptStream(stream, NullSink, key)
            }
            if (plainSize <= 0 || (item.sizeBytes > 0 && plainSize != item.sizeBytes)) return null
            if (!tmp.renameTo(itemFile(context, id))) return null
            VaultItem(
                id = id,
                name = item.name,
                mimeType = item.mimeType,
                sizeBytes = if (item.sizeBytes > 0) item.sizeBytes else plainSize,
                dateMs = item.sortTimeMs,
                width = item.width,
                height = item.height,
                durationMs = item.durationMs,
                isVideo = item.isVideo,
                originalRemaining = true,
                albumId = group?.id,
                albumLabel = group?.label,
                sourceKey = item.key,
            )
        } catch (_: Exception) {
            itemFile(context, id).delete()
            null
        } finally {
            tmp.delete()
        }
    }

    /**
     * Add one item for the existing Vault picker. The caller may make a separate
     * Android deletion request only after this verified copy is committed.
     */
    fun add(context: Context, item: MediaItem): VaultItem? = synchronized(lock) {
        if (isDisabled(context)) return null
        val key = runCatching { vaultKey() }.getOrNull() ?: return null
        val existing = runCatching { list(context) }.getOrNull() ?: return null
        // Sudah ada di vault: kembalikan salinan yang ada, jangan buat
        // duplikat. Pemanggil tetap boleh meminta hapus file asli karena
        // salinan terenkripsi terverifikasi memang sudah tersimpan.
        existing.firstOrNull { it.sourceKey == item.key }?.let { found ->
            // Meta selamat bukan bukti file terenkripsi utuh. Caller
            // boleh meminta hapus original sesudah ini, jadi buktikan
            // dekripsi penuh ukurannya cocok; gagal = jangan kembalikan.
            val verified = runCatching {
                val file = itemFile(context, found.id)
                file.isFile && FileInputStream(file).use { stream ->
                    val plainSize = decryptStream(stream, NullSink, key)
                    plainSize > 0 && (found.sizeBytes <= 0 || plainSize == found.sizeBytes)
                }
            }.getOrDefault(false)
            return if (verified) found else null
        }
        val verified = stageVerifiedCopy(context, item, key) ?: return null
        try {
            saveMeta(context, existing + verified, key)
            verified
        } catch (_: Exception) {
            itemFile(context, verified.id).delete()
            null
        }
    }

    /**
     * Copy an album snapshot, never move originals. Every copied file passes the
     * same authenticated verification as a single Vault add. Checkpoints bound
     * metadata writes and retain prior safe copies if interrupted or disk fills.
     */
    internal fun copyAlbum(
        context: Context,
        label: String,
        items: List<MediaItem>,
        stopRequested: () -> Boolean,
        onProgress: (VaultAlbumCopyProgress) -> Unit,
    ): VaultAlbumCopyProgress = synchronized(lock) {
        val input = visibleVaultAlbumMedia(items)
        if (input.isEmpty() || stopRequested() || isDisabled(context)) return VaultAlbumCopyProgress(total = input.size)
        val safeLabel = cleanVaultAlbumLabel(label).ifEmpty { t("Album copy", "Salinan album") }
        val group = VaultAlbumGroup(UUID.randomUUID().toString(), safeLabel)
        val key = vaultKey()
        val index = list(context).toMutableList()
        // Lewati yang sudah di vault (termasuk dari salinan album lain)
        // supaya album yang sama tidak menggandakan isi vault.
        val alreadyInVault = index.mapNotNull { it.sourceKey }.toHashSet()
        val fresh = input.filter { it.key !in alreadyInVault }
        if (fresh.isEmpty()) return VaultAlbumCopyProgress(total = input.size, skipped = input.size)
        val copied = runVaultAlbumCopy(
            input = fresh,
            stopRequested = stopRequested,
            stage = { stageVerifiedCopy(context, it, key, group) },
            persist = { pending ->
                val oldSize = index.size
                index += pending
                try {
                    saveMeta(context, index, key)
                    true
                } catch (_: Exception) {
                    index.subList(oldSize, index.size).clear()
                    false
                }
            },
            rollback = { itemFile(context, it.id).delete() },
            onProgress = onProgress,
        )
        copied.copy(total = input.size, skipped = input.size - fresh.size)
    }

    /** Perbarui status "asli masih di library" sesudah permintaan hapus. */
    fun setOriginalRemaining(context: Context, ids: Set<String>, remaining: Boolean) {
        if (ids.isEmpty()) return
        synchronized(lock) {
            if (isDisabled(context)) return
            val items = list(context).map {
                if (it.id in ids) it.copy(originalRemaining = remaining) else it
            }
            saveMeta(context, items)
        }
    }

    // --- Jurnal hapus-asli + reconcile -------------------------------------
    //
    // Consent hapus asli dijalankan OS; callback-nya bisa hilang (kunci
    // aplikasi, process death) padahal OS sudah menghapus. Sebelum consent
    // diluncurkan, id yang menunggu dicatat di jurnal terenkripsi yang sama
    // format/kuncinya dengan metadata (noBackup: id tidak berarti di
    // perangkat lain). Callback normal membersihkan jurnalnya; yang
    // tertinggal di-reconcile dari keberadaan asli di MediaStore, tidak
    // pernah dengan meluncurkan consent ulang diam-diam.

    private const val PENDING_DELETE_NAME = "vault_pending_delete.rayav"
    private const val PENDING_DELETE_ORIGIN = "vault-delete-originals"

    private fun pendingDeleteFile(context: Context): File =
        File(context.noBackupFilesDir, PENDING_DELETE_NAME)

    /** Baca jurnal; null bila berkas tidak ada, melempar bila rusak. */
    private fun readPendingDelete(context: Context): Set<String>? {
        val file = pendingDeleteFile(context)
        if (!file.isFile) return null
        val plain = FileInputStream(file).use { input ->
            val out = ByteArrayOutputStream()
            decryptStream(input, out, vaultKey())
            out.toByteArray()
        }
        val root = JSONObject(String(plain, Charsets.UTF_8))
        require((root.opt("version") as? Number)?.toDouble() == 1.0) { "Unsupported delete journal" }
        val array = root.getJSONArray("ids")
        require(array.length() <= 10_000) { "Delete journal too large" }
        return (0 until array.length()).mapTo(linkedSetOf()) { array.getString(it) }
            .filterTo(linkedSetOf()) { isCanonicalVaultId(it) }
    }

    /** Tulis jurnal atomik (tmp + sync + rename); set kosong = hapus berkas. */
    private fun writePendingDelete(context: Context, ids: Set<String>) {
        val file = pendingDeleteFile(context)
        if (ids.isEmpty()) {
            file.delete()
            return
        }
        val json = JSONObject()
            .put("version", 1)
            .put("createdMs", System.currentTimeMillis())
            .put("origin", PENDING_DELETE_ORIGIN)
            .put("ids", JSONArray(ids.toList()))
            .toString().toByteArray(Charsets.UTF_8)
        val tmp = File(context.noBackupFilesDir, "$PENDING_DELETE_NAME.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(encryptBytes(json, vaultKey()))
                out.fd.sync()
            }
            if (!tmp.renameTo(file)) throw IOException("Delete journal commit failed")
        } finally {
            tmp.delete()
        }
    }

    /**
     * Catat id yang akan dimintakan consent hapus, digabung dengan jurnal
     * lama yang belum ter-reconcile. False = jangan luncurkan consent;
     * tanpa jurnal, callback yang hilang meninggalkan metadata basi.
     */
    internal fun journalPendingDelete(context: Context, ids: Set<String>): Boolean =
        synchronized(lock) {
            if (ids.isEmpty() || isDisabled(context)) return false
            runCatching {
                val existing = readPendingDelete(context).orEmpty()
                writePendingDelete(context, existing + ids)
                true
            }.getOrDefault(false)
        }

    /** Keluarkan id yang hasil consent-nya sudah diketahui dari jurnal. */
    internal fun clearPendingDelete(context: Context, ids: Set<String>) {
        if (ids.isEmpty()) return
        synchronized(lock) {
            runCatching {
                val existing = readPendingDelete(context) ?: return
                writePendingDelete(context, existing - ids)
            }
        }
    }

    private fun hasFullMediaAccess(context: Context): Boolean {
        fun granted(permission: String) =
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        // Partial (selected-photos) access would make unselected originals
        // look deleted, so reconcile only under full access.
        return if (Build.VERSION.SDK_INT >= 33)
            granted(Manifest.permission.READ_MEDIA_IMAGES) &&
                granted(Manifest.permission.READ_MEDIA_VIDEO)
        else granted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun originalExistence(context: Context, item: VaultItem): VaultOriginalExistence {
        val source = item.sourceKey?.takeIf { it.isNotBlank() }
            ?: return VaultOriginalExistence.Unverifiable
        val uri = runCatching { Uri.parse(source) }.getOrNull()
            ?.takeIf { it.scheme == "content" }
            ?: return VaultOriginalExistence.Unverifiable
        return try {
            // Trashed still counts as existing: it is recoverable, so
            // "original still in the library" stays the honest label.
            val args = android.os.Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
            }
            context.contentResolver.query(
                uri, arrayOf(MediaStore.MediaColumns._ID), args, null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) VaultOriginalExistence.Exists
                else VaultOriginalExistence.Gone
            } ?: VaultOriginalExistence.CheckFailed
        } catch (_: Exception) {
            VaultOriginalExistence.CheckFailed
        }
    }

    /**
     * Reconcile a leftover delete journal against MediaStore. Returns how
     * many items stopped being "original still in the library", 0 when
     * nothing changed or the check must wait (no journal, Vault off, no
     * full media access, unreadable metadata — journal kept for retry),
     * and -1 when the journal itself was unreadable and has been dropped
     * (originals keep their remaining label; nothing is guessed).
     * Never launches consent and never deletes an original itself.
     */
    internal fun reconcilePendingDeleteOriginals(context: Context): Int = synchronized(lock) {
        if (isDisabled(context) || !pendingDeleteFile(context).isFile) return 0
        val pending = try {
            readPendingDelete(context)
        } catch (_: Exception) {
            pendingDeleteFile(context).delete()
            return -1
        } ?: return 0
        if (pending.isEmpty()) {
            runCatching { writePendingDelete(context, emptySet()) }
            return 0
        }
        if (!hasFullMediaAccess(context)) return 0
        val items = runCatching { list(context) }.getOrNull() ?: return 0
        val byId = items.associateBy { it.id }
        val existence = pending.mapNotNull { id ->
            byId[id]?.let { id to originalExistence(context, it) }
        }.toMap()
        val outcome = reconcilePendingDelete(pending, existence)
        val changed = items.count { it.id in outcome.goneIds && it.originalRemaining }
        try {
            if (changed > 0) {
                saveMeta(context, items.map {
                    if (it.id in outcome.goneIds) it.copy(originalRemaining = false) else it
                })
            }
            // Journal last: if this fails, the next reconcile re-proves the
            // same state and retries the cleanup instead of losing track.
            writePendingDelete(context, outcome.retainedJournalIds)
        } catch (_: Exception) {
            return 0
        }
        changed
    }

    /** Hapus permanen dari vault (berkas + metadata). */
    fun delete(context: Context, item: VaultItem): Boolean = synchronized(lock) {
        if (isDisabled(context)) return false
        runCatching {
            // Metadata dulu: bila saveMeta gagal, item masih utuh dan
            // bisa dicoba lagi. Berkas yatim sesudahnya tidak berbahaya.
            saveMeta(context, list(context).filterNot { it.id == item.id })
            itemFile(context, item.id).delete()
            true
        }.getOrDefault(false)
    }

    // --- Dekripsi untuk tampil / keluarkan ---------------------------------

    /** Dekripsi ke berkas temp privat; pemanggil wajib menghapusnya. */
    fun decryptToTemp(context: Context, item: VaultItem): File? {
        val ext = item.name.substringAfterLast('.', "")
            .filter { it.isLetterOrDigit() }.take(8)
        if (!isCanonicalVaultId(item.id)) return null
        val tmp = File(tempDir(context), "view_${item.id}_${System.nanoTime()}.${ext.ifBlank { "bin" }}")
        var complete = false
        try {
            FileInputStream(itemFile(context, item.id)).use { input ->
                FileOutputStream(tmp).use { out ->
                    decryptStream(input, out, vaultKey())
                }
            }
            complete = true
            return tmp
        } catch (_: Exception) {
            return null
        } finally {
            // GCM verification can fail after plaintext has been written.
            if (!complete) tmp.delete()
        }
    }

    /**
     * Thumbnail dari dekripsi memori terbatas: dekripsi ke temp, decode
     * tersample maks [maxSide], temp langsung dihapus. Video mengambil
     * frame lewat MediaMetadataRetriever dari temp yang sama.
     */
    fun thumbnail(context: Context, item: VaultItem, maxSide: Int = 512): Bitmap? {
        thumbSemaphore.acquire()
        try {
            return thumbnailLocked(context, item, maxSide)
        } finally {
            thumbSemaphore.release()
        }
    }

    private fun thumbnailLocked(context: Context, item: VaultItem, maxSide: Int): Bitmap? {
        val tmp = decryptToTemp(context, item) ?: return null
        return try {
            if (item.isVideo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(tmp.absolutePath)
                    if (Build.VERSION.SDK_INT >= 27) {
                        retriever.getScaledFrameAtTime(
                            0,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            maxSide,
                            maxSide,
                        ) ?: retriever.frameAtTime
                    } else {
                        retriever.frameAtTime
                    }
                } finally {
                    retriever.release()
                }
            } else {
                decodeSampled(tmp, maxSide)
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } finally {
            tmp.delete()
        }
    }

    /** Foto fullscreen tersample maks [maxSide]; temp dihapus sesudahnya. */
    fun fullPhoto(context: Context, item: VaultItem, maxSide: Int = 2048): Bitmap? {
        val tmp = decryptToTemp(context, item) ?: return null
        return try {
            decodeSampled(tmp, maxSide)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } finally {
            tmp.delete()
        }
    }

    private fun decodeSampled(file: File, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = privatePhotoSample(
            bounds.outWidth, bounds.outHeight, maxSide, Runtime.getRuntime().maxMemory(),
        ) ?: return null
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    /**
     * Keluarkan dari vault: dekripsi streaming ke MediaStore
     * Pictures/Raya (foto) atau Movies/Raya (video), baru hapus dari
     * vault sesudah salinan publik utuh. Jika metadata gagal, laporkan
     * salinan publik terbit tetapi item tetap ada di vault.
     */
    internal fun restore(
        context: Context,
        requested: VaultItem,
        destination: VaultRestoreDestination,
    ): VaultRestoreResult = synchronized(lock) {
        if (isDisabled(context)) return VaultRestoreResult.Failed
        val currentItems = runCatching { list(context) }.getOrElse { return VaultRestoreResult.Failed }
        val item = currentItems.singleOrNull { it.id == requested.id } ?: return VaultRestoreResult.Failed
        val resolver = context.contentResolver
        val collection = if (item.isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        // Nama dari metadata impor bisa mengandung pemisah path.
        val safeName = item.name.replace('/', '_').replace('\\', '_')
            .trim().trim('.').ifBlank { "raya-vault" }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
            put(
                MediaStore.MediaColumns.MIME_TYPE,
                item.mimeType.ifBlank {
                    if (item.isVideo) "video/mp4" else "image/jpeg"
                },
            )
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                destination.relativePath(item.isVideo),
            )
            if (item.dateMs > 0) {
                put(MediaStore.MediaColumns.DATE_TAKEN, item.dateMs)
            }
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return VaultRestoreResult.Failed
        fun confirmedLocation(pending: Int): Boolean = resolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.IS_PENDING),
            null, null, null,
        )?.use { data ->
            data.moveToFirst() && !data.isNull(1) &&
                destination.acceptsPath(data.getString(0), item.isVideo) && data.getInt(1) == pending
        } == true
        try {
            if (!confirmedLocation(pending = 1)) {
                throw IOException("MediaStore restore destination unverified")
            }
            val out = resolver.openOutputStream(uri)
                ?: throw IOException("Tidak bisa menulis ke MediaStore")
            val expectedDigest = MessageDigest.getInstance("SHA-256")
            val written = DigestOutputStream(out, expectedDigest).use { stream ->
                FileInputStream(itemFile(context, item.id)).use { input ->
                    decryptStream(input, stream, vaultKey())
                }
            }
            if (written <= 0 || (item.sizeBytes > 0 && written != item.sizeBytes)) {
                throw IOException("Vault restore plaintext size unverified")
            }
            // Check the provider's staged file before publishing. A failed or
            // partial write may never cause removal of the encrypted original.
            val actualDigest = MessageDigest.getInstance("SHA-256")
            val readBack = resolver.openInputStream(uri)?.use { verify ->
                copyVaultEntryBounded(DigestInputStream(verify, actualDigest), NullSink, written)
            } ?: throw IOException("Vault restore copy could not be read")
            if (readBack != written || !expectedDigest.digest().contentEquals(actualDigest.digest())) {
                throw IOException("Vault restore copy incomplete")
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            if (resolver.update(uri, values, null, null) <= 0 || !confirmedLocation(pending = 0)) {
                throw IOException("MediaStore menolak menerbitkan salinan")
            }
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            return VaultRestoreResult.Failed
        }
        // Salinan publik sudah utuh; sekarang aman menghapus dari vault.
        // Metadata dulu — saveMeta yang gagal tidak boleh melempar ke
        // pemanggil sesudah salinan publik terbit.
        val removedFromIndex = runCatching {
            saveMeta(context, currentItems.filterNot { it.id == item.id })
        }.isSuccess
        if (!removedFromIndex) return VaultRestoreResult.CopyPublishedVaultRetained
        if (runCatching { itemFile(context, item.id).delete() }.getOrDefault(false)) VaultRestoreResult.Moved
        else VaultRestoreResult.CopyPublishedEncryptedFileRetained
    }

    // --- Ekspor / impor portable (.rayavault) ------------------------------

    /**
     * Ekspor seluruh vault ke satu berkas `.rayavault` (zip) yang bisa
     * dibuka di perangkat lain dengan [password] saja. Setiap item
     * didekripsi dari kunci Keystore lalu dienkripsi ulang streaming
     * dengan kunci ekspor PBKDF2 — plaintext tidak pernah menyentuh disk.
     * Mengembalikan jumlah item terekspor, atau -1 bila gagal.
     */
    fun exportTo(context: Context, password: String, output: OutputStream): Int {
        val chars = password.toCharArray()
        return try {
            exportTo(context, chars, output)
        } finally {
            chars.fill('\u0000')
        }
    }

    /** [password] stays the caller's to wipe; it is never logged or stored. */
    fun exportTo(context: Context, password: CharArray, output: OutputStream): Int =
        synchronized(lock) {
            runCatching {
                val items = list(context)
                val salt = randomBytes(SALT_BYTES)
                val exportKey = SecretKeySpec(
                    pbkdf2(password, salt, PBKDF2_ITERATIONS),
                    "AES",
                )
                val manifest = JSONObject().apply {
                    put("format", "rayavault")
                    put("version", 1)
                    put("kdf", "PBKDF2WithHmacSHA256")
                    put("iterations", PBKDF2_ITERATIONS)
                    put("salt", b64(salt))
                    put(
                        "verifier",
                        b64(
                            encryptBytes(
                                EXPORT_VERIFIER_TEXT.toByteArray(Charsets.UTF_8),
                                exportKey,
                            ),
                        ),
                    )
                    put("count", items.size)
                }
                ZipOutputStream(output).use { zip ->
                    zip.putNextEntry(ZipEntry("manifest.json"))
                    zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    zip.putNextEntry(ZipEntry("meta.enc"))
                    encryptStream(
                        ByteArrayInputStream(metaToJsonBytes(items)),
                        zip,
                        exportKey,
                    )
                    zip.closeEntry()

                    items.forEach { item ->
                        zip.putNextEntry(ZipEntry("items/${item.id}.enc"))
                        // Dekripsi Keystore -> pipa memori terbatas ->
                        // enkripsi ekspor, tanpa plaintext di disk.
                        val pipeOut = java.io.PipedOutputStream()
                        val pipeIn = java.io.PipedInputStream(pipeOut, CHUNK * 4)
                        val decryptError = arrayOfNulls<Exception>(1)
                        val worker = Thread {
                            try {
                                FileInputStream(itemFile(context, item.id)).use { input ->
                                    decryptStream(input, pipeOut, vaultKey())
                                }
                            } catch (e: Exception) {
                                decryptError[0] = e
                            } finally {
                                runCatching { pipeOut.close() }
                            }
                        }
                        worker.start()
                        try {
                            encryptStream(pipeIn, zip, exportKey)
                        } finally {
                            runCatching { pipeIn.close() }
                            worker.join()
                        }
                        decryptError[0]?.let { throw it }
                        zip.closeEntry()
                    }
                }
                items.size
            }.getOrDefault(-1)
        }

    /**
     * Impor berkas `.rayavault` dengan [password]. Item yang id-nya sudah
     * ada di vault ini dilewati. Mengembalikan (berhasil, dilewati), atau
     * null bila kata sandi salah / berkas bukan .rayavault / rusak.
     * Berkas zip dibaca dua tahap: manifest+meta dulu untuk verifikasi,
     * item ditulis ke berkas sementara dan hanya didaftarkan sesudah
     * dekripsi+enkripsi ulang utuh terverifikasi tag-nya.
     */
    fun importFrom(
        context: Context,
        password: String,
        input: InputStream,
    ): Pair<Int, Int>? = synchronized(lock) {
        if (isDisabled(context)) return null
        // ZipInputStream hanya bisa maju; tampung entri item terenkripsi ke
        // berkas sementara di cache privat agar manifest/meta bisa
        // diverifikasi sebelum ada yang masuk vault.
        val staging = File(tempDir(context), "import_${System.nanoTime()}")
            .apply { mkdirs() }
        try {
            var manifest: JSONObject? = null
            var metaEnc: ByteArray? = null
            val stagedItems = LinkedHashMap<String, File>()
            // Cap anti zip-bomb: total staging tidak boleh melewati
            // ruang bebas (sisakan 64 MB) dan jumlah entri dibatasi.
            val stagedCap = (staging.usableSpace - 64L * 1024 * 1024)
                .coerceAtLeast(0L)
            var stagedBytes = 0L
            var entryCount = 0
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (++entryCount > 10_000) return null
                    val name = entry.name
                    when {
                        name == "manifest.json" -> {
                            if (manifest != null || entry.isDirectory) return null
                            val bytes = zip.readBytesLimited(64 * 1024)
                                ?: return null
                            manifest = runCatching {
                                JSONObject(String(bytes, Charsets.UTF_8))
                            }.getOrNull() ?: return null
                        }
                        name == "meta.enc" -> {
                            if (metaEnc != null || entry.isDirectory) return null
                            metaEnc = zip.readBytesLimited(16 * 1024 * 1024)
                                ?: return null
                        }
                        name == "items/" && entry.isDirectory -> {
                            // Optional ZIP directory marker, no payload accepted.
                            copyVaultEntryBounded(zip, NullSink, 0)
                        }
                        name.startsWith("items/") && name.endsWith(".enc") -> {
                            val id = name.removePrefix("items/").removeSuffix(".enc")
                            if (!isCanonicalVaultId(id) || entry.isDirectory || id in stagedItems) return null
                            val staged = File(staging, "$id.enc")
                            val copied = FileOutputStream(staged).use { out ->
                                val available = (staging.usableSpace - 64L * 1024 * 1024).coerceAtLeast(0L)
                                // Bound the write itself, not only its eventual size.
                                copyVaultEntryBounded(zip, out, minOf(stagedCap - stagedBytes, available))
                            }
                            stagedBytes += copied
                            stagedItems[id] = staged
                        }
                        // Do not close/skip an unknown entry: ZipInputStream
                        // would decompress its entire payload before advancing.
                        else -> return null
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val mf = manifest ?: return null
            if (mf.optString("format") != "rayavault" || mf.optInt("version") != 1 ||
                mf.optString("kdf") != "PBKDF2WithHmacSHA256"
            ) return null
            val salt = runCatching { unb64(mf.getString("salt")) }.getOrNull()
                ?: return null
            if (salt.size != SALT_BYTES) return null
            val iterations = mf.optInt("iterations", PBKDF2_ITERATIONS)
            if (iterations !in 100_000..2_000_000) return null
            val exportKey = SecretKeySpec(
                pbkdf2(password.toCharArray(), salt, iterations),
                "AES",
            )
            // Verifier: kata sandi salah gagal di tag GCM di sini.
            val verifier = runCatching {
                String(
                    decryptBytes(unb64(mf.getString("verifier")), exportKey),
                    Charsets.UTF_8,
                )
            }.getOrNull()
            if (verifier != EXPORT_VERIFIER_TEXT) return null

            val importedMeta = runCatching {
                metaFromJsonBytes(decryptBytes(metaEnc ?: return null, exportKey))
            }.getOrNull() ?: return null

            if (mf.optInt("count", -1) != importedMeta.size) return null
            val existing = list(context)
            val existingIds = existing.map { it.id }.toHashSet()
            val added = ArrayList<VaultItem>()
            var skipped = 0
            val addedIds = HashSet<String>()
            importedMeta.forEach { meta ->
                val staged = stagedItems[meta.id]
                // Id duplikat di dalam metadata impor: yang kedua
                // dilewati, bukan menimpa + mendaftar dua kali.
                if (meta.id in existingIds || meta.id in addedIds ||
                    itemFile(context, meta.id).exists() || staged == null
                ) {
                    skipped++
                    return@forEach
                }
                val tmp = File(vaultDir(context), "${meta.id}.tmp")
                val ok = runCatching {
                    // Dekripsi kunci ekspor -> pipa -> enkripsi Keystore.
                    val pipeOut = java.io.PipedOutputStream()
                    val pipeIn = java.io.PipedInputStream(pipeOut, CHUNK * 4)
                    val decryptError = arrayOfNulls<Exception>(1)
                    val worker = Thread {
                        try {
                            FileInputStream(staged).use { stream ->
                                decryptStream(stream, pipeOut, exportKey)
                            }
                        } catch (e: Exception) {
                            decryptError[0] = e
                        } finally {
                            runCatching { pipeOut.close() }
                        }
                    }
                    worker.start()
                    try {
                        FileOutputStream(tmp).use { out ->
                            encryptStream(pipeIn, out, vaultKey())
                            out.fd.sync()
                        }
                    } finally {
                        runCatching { pipeIn.close() }
                        worker.join()
                    }
                    decryptError[0]?.let { throw it }
                    // Verifikasi hasil enkripsi ulang sebelum didaftarkan.
                    val verifiedBytes = FileInputStream(tmp).use { stream ->
                        decryptStream(stream, NullSink, vaultKey())
                    }
                    if (verifiedBytes <= 0 || (meta.sizeBytes > 0 && verifiedBytes != meta.sizeBytes)) {
                        throw IOException("Imported Vault item size mismatch")
                    }
                    // Keep orphaned encrypted items for recovery; never overwrite.
                    val target = itemFile(context, meta.id)
                    !target.exists() && tmp.renameTo(target)
                }.getOrDefault(false)
                if (ok) {
                    added += meta.copy(originalRemaining = false)
                    addedIds += meta.id
                } else {
                    tmp.delete()
                    skipped++
                }
            }
            if (added.isNotEmpty()) {
                val saved = runCatching {
                    saveMeta(context, existing + added)
                }.isSuccess
                if (!saved) {
                    // Rollback berkas yang sudah ter-rename supaya tidak
                    // jadi yatim tak terdaftar.
                    added.forEach { itemFile(context, it.id).delete() }
                    return null
                }
            }
            added.size to skipped
        } catch (_: Exception) {
            null
        } finally {
            staging.listFiles()?.forEach { it.delete() }
            staging.delete()
        }
    }

    /** Baca entri zip ke memori dengan batas; null bila melebihi batas. */
    private fun InputStream.readBytesLimited(maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(CHUNK)
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}

/** Sink buang untuk verifikasi dekripsi (OutputStream.nullOutputStream
 *  baru ada API 33, minSdk Raya 30). */
private object NullSink : OutputStream() {
    override fun write(b: Int) = Unit
    override fun write(b: ByteArray, off: Int, len: Int) = Unit
}
