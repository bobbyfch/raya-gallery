package com.limaraya.raya.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ReleaseInfo(
    val tag: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val digestSha256: String,
)

const val UPDATER_REPO = "bobbyfch/raya-gallery"
private const val MAX_UPDATE_APK_BYTES = 64L * 1024L * 1024L
const val RELEASES_PAGE = "https://github.com/bobbyfch/raya-gallery/releases"

private const val LATEST = "https://api.github.com/repos/$UPDATER_REPO/releases/latest"
private const val MAX_UPDATE_MANIFEST_CHARS = 128 * 1024
private val stableTag = Regex("""v([1-9]\d{0,2})\.(0|[1-9]\d?)\.(0|[1-9]\d?)""")

internal fun stableCode(tag: String): Long? {
    val match = stableTag.matchEntire(tag) ?: return null
    val (major, minor, patch) = match.destructured
    return ((major.toLong() * 10000 + minor.toLong() * 100 + patch.toLong()) * 1000 + 999)
        .takeIf { it in 10_000_999L..2_100_000_000L }
}

private fun displayVersion(tag: String) = if (tag == "v1.0.0") "1.0" else tag.removePrefix("v")

internal fun parseStableRelease(body: String): ReleaseInfo? {
    if (body.length > MAX_UPDATE_MANIFEST_CHARS) return null
    return runCatching {
        val obj = JSONObject(body)
        if (obj.opt("draft") != false || obj.opt("prerelease") != false) return null
        val tag = obj.getString("tag_name")
        stableCode(tag) ?: return null
        val name = "RayaGallery-" + displayVersion(tag) + ".apk"
        val assets = obj.getJSONArray("assets")
        val asset = (0 until assets.length()).map { assets.getJSONObject(it) }
            .single { it.opt("name") == name && it.opt("state") == "uploaded" }
        val url = "$RELEASES_PAGE/download/$tag/$name"
        if (asset.opt("browser_download_url") != url) return null
        val size = asset.opt("size")
        if (size !is Int && size !is Long) return null
        val bytes = asset.getLong("size")
        if (bytes !in 1L..MAX_UPDATE_APK_BYTES) return null
        val digest = asset.getString("digest")
        if (!Regex("sha256:[0-9a-f]{64}").matches(digest)) return null
        ReleaseInfo(tag, "Raya Gallery " + displayVersion(tag), obj.optString("body").take(1200),
            url, name, bytes, digest.substringAfter(':'))
    }.getOrNull()
}

sealed interface UpdateCheck {
    data class Available(val release: ReleaseInfo) : UpdateCheck
    data object UpToDate : UpdateCheck
    data object ManifestUnavailable : UpdateCheck
    data object InvalidManifest : UpdateCheck
    data object Unreachable : UpdateCheck
    data class ServerError(val status: Int) : UpdateCheck
}

internal fun resolveUpdate(installedCode: Long, status: Int, body: String): UpdateCheck {
    if (status == 404) return UpdateCheck.ManifestUnavailable
    if (status != 200) return UpdateCheck.ServerError(status)
    val release = parseStableRelease(body) ?: return UpdateCheck.InvalidManifest
    return if (requireNotNull(stableCode(release.tag)) > installedCode) UpdateCheck.Available(release)
    else UpdateCheck.UpToDate
}

/**
 * Cek otomatis tiap buka pertama (cold start), kata Bobby 2 Jan 2027:
 * update harus langsung muncul, bukan menunggu throttle harian.
 * Saklar updateAutoCheck di pengaturan tetap dihormati pemanggil.
 */
fun shouldAutoCheck(lastCheckMs: Long, nowMs: Long): Boolean = true

object Updater {
    private fun prefs(context: Context) =
        context.getSharedPreferences("raya_updater", Context.MODE_PRIVATE)

    fun lastCheckMs(context: Context): Long =
        runCatching { prefs(context).getLong("last_check", 0L) }.getOrDefault(0L)

    fun markChecked(context: Context) {
        runCatching {
            prefs(context).edit()
                .putLong("last_check", System.currentTimeMillis()).apply()
        }
    }

    fun installedVersionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0)
            .versionName ?: ""
    }.getOrDefault("")

    suspend fun checkStatus(context: Context): UpdateCheck =
        withContext(Dispatchers.IO) {
            markChecked(context)
            try {
                val installed = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
                val conn = URL(LATEST).openConnection() as HttpURLConnection
                try {
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 15_000
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("Accept", "application/json")
                    conn.setRequestProperty("User-Agent", "RayaGallery-Updater")
                    val status = conn.responseCode
                    val body = if (status == 200) {
                        // Manifest kecil; baca terbatas agar respons rusak
                        // tidak menghabiskan memori. Kelebihan ditolak parser.
                        conn.inputStream.use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(8 * 1024)
                            while (out.size() <= MAX_UPDATE_MANIFEST_CHARS) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                            }
                            out.toString(Charsets.UTF_8.name())
                        }
                    } else {
                        ""
                    }
                    resolveUpdate(installed, status, body)
                } finally {
                    conn.disconnect()
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Cek update jalan tiap cold start; kegagalan apa pun
                // di sini tidak boleh jadi crash sesudah buka aplikasi.
                UpdateCheck.Unreachable
            }
        }

    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess ||
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess
    }

    sealed interface Result {
        data class Ready(val file: File) : Result
        data class Failed(val reasonEn: String, val reasonId: String) : Result
    }

    /** Unduh + verifikasi penuh. Dipanggil SESUDAH izin install ada. */
    suspend fun downloadAndVerify(
        context: Context,
        info: ReleaseInfo,
        onProgress: (Float) -> Unit = {},
    ): Result = withContext(Dispatchers.IO) {
        if (stableCode(info.tag) == null || info.apkName != "RayaGallery-" + displayVersion(info.tag) + ".apk" ||
            info.apkUrl != "$RELEASES_PAGE/download/${info.tag}/${info.apkName}") {
            return@withContext Result.Failed(
                "Download link is not from Raya's GitHub repo.",
                "Tautan unduhan bukan dari repo GitHub Raya.",
            )
        }
        if (info.apkSize !in 1L..MAX_UPDATE_APK_BYTES) {
            return@withContext Result.Failed("Invalid update size.", "Ukuran pembaruan tidak valid.")
        }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        if (dir.usableSpace < info.apkSize) {
            return@withContext Result.Failed("Free up storage and retry.", "Kosongkan ruang lalu coba lagi.")
        }
        val file = try {
            File.createTempFile("RayaGallery-", ".apk", dir)
        } catch (_: IOException) {
            return@withContext Result.Failed("Cannot save update.", "Pembaruan gagal disimpan.")
        }
        var ok = false
        try {
            val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                conn.setRequestProperty("User-Agent", "RayaGallery-Updater")
                conn.instanceFollowRedirects = true
                if (conn.responseCode in 200..299) {
                    val total = info.apkSize.takeIf { it > 0 } ?: conn.contentLengthLong
                    conn.inputStream.use { input ->
                        file.outputStream().use { output ->
                            val buf = ByteArray(64 * 1024)
                            var done = 0L
                            while (true) {
                                ensureActive()
                                val n = input.read(buf)
                                if (n < 0) break
                                done += n
                                if (total > 0 && done > total) break
                                output.write(buf, 0, n)
                                if (total > 0) onProgress(done.toFloat() / total)
                            }
                            ok = done > 0 && (total <= 0 || done == total)
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: IOException) {
            ok = false
        } finally {
            if (!ok) file.delete()
        }
        if (!ok) {
            return@withContext Result.Failed(
                "Download failed. Try again or open GitHub Releases.",
                "Unduhan gagal. Coba lagi atau buka GitHub Releases.",
            )
        }
        if (info.apkSize > 0 && file.length() != info.apkSize) {
            file.delete()
            return@withContext Result.Failed(
                "Downloaded file size does not match GitHub. Not installing.",
                "Ukuran berkas unduhan tidak cocok dengan GitHub. Tidak dipasang.",
            )
        }
        run {
            val actual = runCatching { sha256(file) }.getOrNull()
            if (actual != info.digestSha256) {
                file.delete()
                return@withContext Result.Failed(
                    "Downloaded file checksum does not match GitHub. Not installing.",
                    "Checksum berkas unduhan tidak cocok dengan GitHub. Tidak dipasang.",
                )
            }
        }
        val verdict = runCatching { verifyApk(context, file, info.tag) }.getOrElse {
            Result.Failed("Cannot verify APK.", "APK gagal diverifikasi.")
        }
        if (verdict != null) {
            file.delete()
            return@withContext verdict
        }
        Result.Ready(file)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Null = lolos; selain itu alasan gagal dwibahasa. */
    private fun verifyApk(context: Context, file: File, tag: String): Result.Failed? {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: return Result.Failed(
                "Downloaded file is not a valid APK.",
                "Berkas unduhan bukan APK yang valid.",
            )
        if (archive.packageName != context.packageName) {
            return Result.Failed(
                "APK package does not match Raya. Not installing.",
                "Package APK tidak sama dengan Raya. Tidak dipasang.",
            )
        }
        val installed = pm.getPackageInfo(context.packageName, flags)
        val newCode = if (Build.VERSION.SDK_INT >= 28) {
            archive.longVersionCode
        } else {
            @Suppress("DEPRECATION") archive.versionCode.toLong()
        }
        val oldCode = if (Build.VERSION.SDK_INT >= 28) {
            installed.longVersionCode
        } else {
            @Suppress("DEPRECATION") installed.versionCode.toLong()
        }
        if (newCode <= oldCode || newCode != stableCode(tag) || archive.versionName != displayVersion(tag)) {
            return Result.Failed(
                "Downloaded APK is not newer than the installed app.",
                "APK unduhan tidak lebih baru dari app terpasang.",
            )
        }
        fun certs(info: android.content.pm.PackageInfo): Set<String> =
            info.signingInfo?.apkContentsSigners
                ?.map { sha256(it.toByteArray()) }?.toSet().orEmpty()
        val newCerts = certs(archive)
        val oldCerts = certs(installed)
        if (newCerts.isEmpty() || newCerts != oldCerts) {
            return Result.Failed(
                "APK signer does not match the installed app. Not installing.",
                "Penandatangan APK tidak sama dengan app terpasang. Tidak dipasang.",
            )
        }
        return null
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = android.content.ClipData.newRawUri("Raya update", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
