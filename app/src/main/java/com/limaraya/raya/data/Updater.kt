package com.limaraya.raya.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Self-updater Raya. Satu-satunya pemakai izin INTERNET: cek dan
 * unduh APK dari GitHub Releases repo ini. Tanpa analytics/tracking,
 * foto tidak pernah diunggah.
 *
 * Alur (permintaan Bobby): popup versi baru -> tap Update -> minta
 * izin install dulu -> sesudah izin baru unduh -> verifikasi URL,
 * package, versionCode, dan sertifikat signer sama persis -> intent
 * install sistem. Gagal di tahap mana pun: pesan jujur + jalan
 * manual ke halaman Releases.
 */
enum class UpdateChannel { Nightly, Release }

data class ReleaseInfo(
    val tag: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val digestSha256: String?,
)

const val UPDATER_REPO = "bobbyfch/raya-gallery"
const val RELEASES_PAGE = "https://github.com/bobbyfch/raya-gallery/releases"

/** Hanya URL unduhan APK repo ini yang diterima. */
fun isTrustedApkUrl(url: String): Boolean =
    url.startsWith("https://github.com/$UPDATER_REPO/releases/download/") &&
        url.endsWith(".apk")

/** Parse respons GitHub Releases (regex minimal, bisa diuji JVM). */
fun parseReleaseJson(json: String): ReleaseInfo? {
    fun str(key: String): String? =
        Regex(""""$key"\s*:\s*"((?:[^"\\]|\\.)*)"""")
            .find(json)?.groupValues?.get(1)
            ?.replace("\\n", "\n")?.replace("\\\"", "\"")
            ?.replace("\\/", "/")
    val tag = str("tag_name") ?: return null
    // Asset APK pertama: browser_download_url ... .apk
    val apkUrl = Regex(""""browser_download_url"\s*:\s*"(https://[^"]+\.apk)"""")
        .find(json)?.groupValues?.get(1) ?: return null
    if (!isTrustedApkUrl(apkUrl)) return null
    val size = Regex(""""size"\s*:\s*(\d+)""").find(json)
        ?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    val digest = Regex(""""digest"\s*:\s*"sha256:([0-9a-fA-F]{64})"""")
        .find(json)?.groupValues?.get(1)?.lowercase()
    return ReleaseInfo(
        tag = tag,
        title = str("name") ?: tag,
        notes = (str("body") ?: "").take(1200),
        apkUrl = apkUrl,
        apkName = apkUrl.substringAfterLast('/'),
        apkSize = size,
        digestSha256 = digest,
    )
}

/**
 * Apakah kandidat lebih baru dari terpasang?
 * Nightly: bandingkan tanggal+sha di nama APK vs versionName
 * terpasang (0.5.0-nightly.20261219+abc1234). Release: semver.
 */
fun isUpdateNewer(installedVersionName: String, candidate: ReleaseInfo): Boolean {
    val nightly = Regex("""nightly\.(\d{8})\+([0-9a-f]{7})""")
        .find(installedVersionName)
    val candNightly = Regex("""nightly-(\d{8})-([0-9a-f]{7})\.apk""")
        .find(candidate.apkName)
    if (candNightly != null) {
        if (nightly == null) return true
        val (iDate, iSha) = nightly.destructured
        val (cDate, cSha) = candNightly.destructured
        return cDate > iDate || (cDate == iDate && cSha != iSha)
    }
    // Kanal Release: tag vX.Y.Z vs basis terpasang.
    val candVer = Regex("""v?(\d+)\.(\d+)\.(\d+)""").find(candidate.tag)
        ?: return false
    val instVer = Regex("""(\d+)\.(\d+)\.(\d+)""").find(installedVersionName)
        ?: return true
    val c = candVer.destructured.toList().map { it.toInt() }
    val i = instVer.destructured.toList().map { it.toInt() }
    for (k in 0..2) {
        if (c[k] != i[k]) return c[k] > i[k]
    }
    // Semver sama: release milestone di atas nightly basis sama.
    return installedVersionName.contains("nightly")
}

/** Popup maksimal sekali per versi per hari. */
fun shouldShowUpdatePopup(
    versionKey: String,
    lastShownVersion: String?,
    lastShownMs: Long,
    nowMs: Long,
): Boolean =
    versionKey != lastShownVersion || nowMs - lastShownMs >= 24 * 60 * 60 * 1000L

/** Cek otomatis maksimal sekali sehari. */
fun shouldAutoCheck(lastCheckMs: Long, nowMs: Long): Boolean =
    nowMs - lastCheckMs >= 24 * 60 * 60 * 1000L

object Updater {
    private fun prefs(context: Context) =
        context.getSharedPreferences("raya_updater", Context.MODE_PRIVATE)

    fun lastCheckMs(context: Context): Long =
        prefs(context).getLong("last_check", 0L)

    fun markChecked(context: Context) {
        prefs(context).edit()
            .putLong("last_check", System.currentTimeMillis()).apply()
    }

    fun shouldPopup(context: Context, versionKey: String): Boolean =
        shouldShowUpdatePopup(
            versionKey,
            prefs(context).getString("popup_version", null),
            prefs(context).getLong("popup_ms", 0L),
            System.currentTimeMillis(),
        )

    fun markPopupShown(context: Context, versionKey: String) {
        prefs(context).edit()
            .putString("popup_version", versionKey)
            .putLong("popup_ms", System.currentTimeMillis()).apply()
    }

    fun installedVersionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0)
            .versionName ?: ""
    }.getOrDefault("")

    suspend fun check(context: Context, channel: UpdateChannel): ReleaseInfo? =
        withContext(Dispatchers.IO) {
            markChecked(context)
            val path = if (channel == UpdateChannel.Nightly) {
                "releases/tags/nightly"
            } else {
                "releases/latest"
            }
            val json = runCatching {
                val conn = URL("https://api.github.com/repos/$UPDATER_REPO/$path")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000
                conn.readTimeout = 15_000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "RayaGallery-Updater")
                if (conn.responseCode != 200) return@runCatching null
                conn.inputStream.bufferedReader().readText()
            }.getOrNull() ?: return@withContext null
            val info = parseReleaseJson(json) ?: return@withContext null
            if (isUpdateNewer(installedVersionName(context), info)) info else null
        }

    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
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
        if (!isTrustedApkUrl(info.apkUrl)) {
            return@withContext Result.Failed(
                "Download link is not from Raya's GitHub repo.",
                "Tautan unduhan bukan dari repo GitHub Raya.",
            )
        }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, info.apkName)
        val ok = runCatching {
            val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("User-Agent", "RayaGallery-Updater")
            conn.instanceFollowRedirects = true
            if (conn.responseCode !in 200..299) return@runCatching false
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
            true
        }.getOrDefault(false)
        if (!ok || !file.exists() || file.length() == 0L) {
            return@withContext Result.Failed(
                "Download failed. Check your connection, or get the APK from GitHub Releases.",
                "Unduhan gagal. Cek koneksi, atau ambil APK dari GitHub Releases.",
            )
        }
        if (info.apkSize > 0 && file.length() != info.apkSize) {
            file.delete()
            return@withContext Result.Failed(
                "Downloaded file size does not match GitHub. Not installing.",
                "Ukuran berkas unduhan tidak cocok dengan GitHub. Tidak dipasang.",
            )
        }
        if (info.digestSha256 != null) {
            val actual = sha256(file)
            if (actual != info.digestSha256) {
                file.delete()
                return@withContext Result.Failed(
                    "Downloaded file checksum does not match GitHub. Not installing.",
                    "Checksum berkas unduhan tidak cocok dengan GitHub. Tidak dipasang.",
                )
            }
        }
        val verdict = verifyApk(context, file)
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
    private fun verifyApk(context: Context, file: File): Result.Failed? {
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
        if (newCode <= oldCode) {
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
            context, "com.limaraya.raya.fileprovider", file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
