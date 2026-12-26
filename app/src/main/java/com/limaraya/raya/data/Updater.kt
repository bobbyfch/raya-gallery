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

/**
 * Self-updater Raya. Pemakai izin INTERNET untuk update: cek dan
 * unduh APK dari GitHub Releases repo ini. Tanpa analytics/tracking,
 * foto tidak pernah diunggah.
 *
 * Cek pembaruan TIDAK memakai GitHub API (kuota tanpa autentikasi
 * per IP bersama gampang habis): workflow menerbitkan update.json
 * sebagai aset rilis, aplikasi mengunduh berkas tetap itu saja.
 * Tanpa token apa pun di aplikasi.
 *
 * Alur (permintaan Bobby): popup versi baru -> tap Update -> minta
 * izin install dulu -> sesudah izin baru unduh -> verifikasi URL,
 * package, versionCode, dan sertifikat signer sama persis -> intent
 * install sistem. Gagal di tahap mana pun: pesan jujur + jalan
 * manual ke halaman Releases.
 */
enum class UpdateChannel { Nightly, ReleaseCandidate, Release }

/**
 * Kanal mengikuti build yang terpasang, bukan pilihan pengguna
 * (26 Des 2026): pengguna Nightly tetap dapat Nightly, RC tetap RC,
 * Stable tetap Stable. versionName membedakan ketiganya sejak awal
 * (build.gradle.kts: "-nightly." / "-rc." / polos).
 */
fun updateChannelForVersion(versionName: String): UpdateChannel = when {
    "-nightly." in versionName -> UpdateChannel.Nightly
    Regex("""^\d+\.\d+\.\d+-rc\.[1-9]\d*$""").matches(versionName.trim()) ->
        UpdateChannel.ReleaseCandidate
    else -> UpdateChannel.Release
}

/** Label kanal untuk pengguna; bukan nama enum mentah. */
fun channelLabel(channel: UpdateChannel): String = when (channel) {
    UpdateChannel.Nightly -> "Nightly"
    UpdateChannel.ReleaseCandidate -> "RC"
    UpdateChannel.Release -> "Release"
}

data class ReleaseInfo(
    val tag: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val digestSha256: String?,
    val uploadedAtMs: Long? = null,
)

const val UPDATER_REPO = "bobbyfch/raya-gallery"
private const val MAX_UPDATE_APK_BYTES = 64L * 1024L * 1024L
const val RELEASES_PAGE = "https://github.com/bobbyfch/raya-gallery/releases"

private val trustedApkPattern = Regex(
    """https://github\.com/$UPDATER_REPO/releases/download/[A-Za-z0-9][A-Za-z0-9._-]*/[A-Za-z0-9][A-Za-z0-9._-]*\.apk""",
)
private val nightlyApkPattern = Regex("""raya-gallery-nightly-\d{8}-[0-9a-f]{7}\.apk""")
private val releaseTagPattern = Regex("""v\d+\.\d+\.\d+""")
private val rcTagPattern = Regex("""v\d+\.\d+\.\d+-rc\.[1-9]\d*""")
private fun versionRank(tag: String): List<Int>? {
    val match = Regex("""v?(\d+)\.(\d+)\.(\d+)(?:-rc\.([1-9]\d*))?""").matchEntire(tag) ?: return null
    val rc = if (match.groupValues[4].isEmpty()) Int.MAX_VALUE else match.groupValues[4].toIntOrNull() ?: return null
    return match.groupValues.drop(1).take(3).map { it.toIntOrNull() ?: return null } + rc
}
private fun compareRanks(a: List<Int>, b: List<Int>): Int {
    for (index in a.indices) if (a[index] != b[index]) return a[index].compareTo(b[index])
    return 0
}


fun isTrustedApkUrl(url: String): Boolean = trustedApkPattern.matches(url)

private const val MAX_UPDATE_MANIFEST_CHARS = 64 * 1024

/** Berkas tetap per kanal; tidak ada panggilan GitHub API sama sekali. */
internal fun updateManifestUrl(channel: UpdateChannel): String = when (channel) {
    UpdateChannel.Nightly ->
        "https://github.com/$UPDATER_REPO/releases/download/nightly/update.json"
    // Tag tetap "rc" hanya memuat update.json penunjuk; APK-nya tetap
    // di rilis RC bernomor (atau Release sesudahnya) yang ditunjuk.
    UpdateChannel.ReleaseCandidate ->
        "https://github.com/$UPDATER_REPO/releases/download/rc/update.json"
    UpdateChannel.Release ->
        "https://github.com/$UPDATER_REPO/releases/latest/download/update.json"
}

private fun JSONObject.strictString(name: String): String? = opt(name) as? String

private fun JSONObject.strictLong(name: String): Long? = when (val value = opt(name)) {
    is Int -> value.toLong()
    is Long -> value
    else -> null
}

/**
 * Manifest update.json yang diterbitkan workflow bersama APK:
 * {tag, title, notes, apkName, apkUrl, apkSize, sha256,
 *  uploadedAtMs, channel} dengan channel "nightly" | "rc" | "release".
 * Validasi seketat respons API sebelumnya: tipe persis, URL tepercaya
 * dan persis di bawah tag-nya, nama/tag cocok kanal, ukuran dalam
 * batas, digest SHA-256 wajib. Kanal RC juga menerima manifest
 * Release agar pengguna RC naik ke Stable; kanal lain tidak.
 */
fun parseUpdateManifest(
    json: String,
    channel: UpdateChannel,
    nowMs: Long = System.currentTimeMillis(),
): ReleaseInfo? {
    if (json.length > MAX_UPDATE_MANIFEST_CHARS) return null
    val manifest = try {
        JSONObject(json)
    } catch (_: org.json.JSONException) {
        return null
    }
    val tag = manifest.strictString("tag")?.takeIf { it.isNotBlank() } ?: return null
    val apkName = manifest.strictString("apkName") ?: return null
    val manifestChannel = when (manifest.strictString("channel")) {
        "nightly" -> UpdateChannel.Nightly
        "rc" -> UpdateChannel.ReleaseCandidate
        "release" -> UpdateChannel.Release
        else -> return null
    }
    val matchesChannel = when (channel) {
        UpdateChannel.Nightly -> manifestChannel == UpdateChannel.Nightly &&
            tag == "nightly" && nightlyApkPattern.matches(apkName)
        UpdateChannel.ReleaseCandidate ->
            (manifestChannel == UpdateChannel.ReleaseCandidate && rcTagPattern.matches(tag) ||
                manifestChannel == UpdateChannel.Release && releaseTagPattern.matches(tag)) &&
                apkName == "raya-gallery-${tag.removePrefix("v")}.apk"
        UpdateChannel.Release -> manifestChannel == UpdateChannel.Release &&
            releaseTagPattern.matches(tag) &&
            apkName == "raya-gallery-${tag.removePrefix("v")}.apk"
    }
    if (!matchesChannel) return null
    val apkUrl = manifest.strictString("apkUrl") ?: return null
    val apkSize = manifest.strictLong("apkSize") ?: return null
    if (!isTrustedApkUrl(apkUrl) ||
        apkUrl != "https://github.com/$UPDATER_REPO/releases/download/$tag/$apkName" ||
        apkSize !in 1L..MAX_UPDATE_APK_BYTES
    ) return null
    val digest = manifest.strictString("sha256")
        ?.takeIf { Regex("[0-9a-fA-F]{64}").matches(it) }?.lowercase() ?: return null
    val uploadedAtMs = manifest.strictLong("uploadedAtMs")
        ?.takeIf { it in 1L..(nowMs + 24 * 60 * 60_000L) } ?: return null
    return ReleaseInfo(
        tag = tag,
        title = manifest.strictString("title")?.trim()?.takeIf { it.isNotBlank() }
            ?.take(200) ?: tag,
        notes = (manifest.strictString("notes") ?: "").take(1200),
        apkUrl = apkUrl,
        apkName = apkName,
        apkSize = apkSize,
        digestSha256 = digest,
        uploadedAtMs = uploadedAtMs,
    )
}

sealed interface UpdateCheck {
    data class Available(val release: ReleaseInfo) : UpdateCheck
    data object UpToDate : UpdateCheck
    /** update.json belum diterbitkan untuk kanal ini (404), mis. rilis lama. */
    data object ManifestUnavailable : UpdateCheck
    /** update.json ada tetapi isinya tidak lolos validasi. */
    data object InvalidManifest : UpdateCheck
    data object Unreachable : UpdateCheck
    data class ServerError(val status: Int) : UpdateCheck
}

/** An authoritative fresh check replaces hidden/replaced APKs immediately.
 * Transient network errors do not turn an existing requirement into approval. */
internal fun requiredReleaseAfterCheck(
    previous: ReleaseInfo?, result: UpdateCheck, accepted: Boolean,
): ReleaseInfo? = when (result) {
    is UpdateCheck.Available -> if (accepted) result.release else previous?.takeIf {
        it.apkName == result.release.apkName && it.apkUrl == result.release.apkUrl &&
            it.digestSha256 == result.release.digestSha256
    }
    // Hanya manifest sah yang tidak lebih baru yang membatalkan gerbang.
    // Manifest hilang/rusak atau jaringan gagal bukan bukti pembaruan
    // dicabut, jadi syarat lama dipertahankan (kedaluwarsa 24 jam).
    UpdateCheck.UpToDate -> null
    else -> previous
}

internal fun resolveUpdate(
    installedVersionName: String,
    channel: UpdateChannel,
    status: Int,
    body: String = "",
    installedAtMs: Long? = null,
    nowMs: Long = System.currentTimeMillis(),
): UpdateCheck {
    // 404 = rilis/kanal lama yang belum punya update.json. Jujur saja:
    // belum tersedia, buka Releases manual. Tidak kembali ke API.
    if (status == 404) return UpdateCheck.ManifestUnavailable
    if (status != 200) return UpdateCheck.ServerError(status)
    val release = parseUpdateManifest(body, channel, nowMs)
        ?: return UpdateCheck.InvalidManifest
    // Cross-channel names cannot encode the shared workflow counter. Avoid suggesting
    // a prerelease uploaded before the installation; the APK verifier is still final.
    val crossChannel = ("-nightly." in installedVersionName) != (release.tag == "nightly")
    val olderCrossChannel = crossChannel && (release.tag == "nightly" || rcTagPattern.matches(release.tag)) &&
        installedAtMs != null && release.uploadedAtMs?.let { it <= installedAtMs } == true
    return if (!olderCrossChannel && isUpdateNewer(installedVersionName, release)) {
        UpdateCheck.Available(release)
    } else {
        UpdateCheck.UpToDate
    }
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
    val candidateRank = versionRank(candidate.tag) ?: return false
    val installedRank = versionRank(installedVersionName)
        ?: if ("-nightly." in installedVersionName) {
            val base = versionRank(installedVersionName.substringBefore("-nightly.")) ?: return true
            base.take(3) + 0
        } else return true
    return compareRanks(candidateRank, installedRank) > 0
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

    // Only a newer, remotely identified APK can put an offline launch into the
    // update screen. Never persist dismissal or mark an install as complete early.
    private fun canRequire(context: Context, info: ReleaseInfo): Boolean {
        val installed = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
            ?: return false
        val published = info.uploadedAtMs ?: return false
        return info.digestSha256?.matches(Regex("[0-9a-f]{64}")) == true &&
            info.apkSize in 1L..MAX_UPDATE_APK_BYTES &&
            isTrustedApkUrl(info.apkUrl) && info.apkUrl.endsWith("/${info.apkName}") &&
            published > installed.lastUpdateTime && isUpdateNewer(installed.versionName.orEmpty(), info)
    }

    fun rememberRequired(context: Context, channel: UpdateChannel, info: ReleaseInfo): Boolean {
        if (!canRequire(context, info)) return false
        val payload = JSONObject().apply {
            put("channel", channel.name)
            put("tag", info.tag)
            put("title", info.title)
            put("url", info.apkUrl)
            put("name", info.apkName)
            put("size", info.apkSize)
            put("digest", info.digestSha256)
            put("uploaded", info.uploadedAtMs)
            put("checked", System.currentTimeMillis())
        }
        prefs(context).edit().putString("required_release", payload.toString()).apply()
        return true
    }

    fun requiredRelease(context: Context, channel: UpdateChannel): ReleaseInfo? = runCatching {
        val stored = prefs(context).getString("required_release", null) ?: return null
        val payload = JSONObject(stored)
        val age = System.currentTimeMillis() - payload.getLong("checked")
        // Cached requirements survive re-open but not an indefinite stale lockout.
        if (payload.getString("channel") != channel.name || age !in 0..(24 * 60 * 60_000L)) return null
        ReleaseInfo(payload.getString("tag"), payload.getString("title"), "",
            payload.getString("url"), payload.getString("name"), payload.getLong("size"),
            payload.getString("digest"), payload.getLong("uploaded")).takeIf { canRequire(context, it) }
    }.getOrNull()

    fun clearRequired(context: Context) {
        prefs(context).edit().remove("required_release").apply()
    }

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

    fun installedChannel(context: Context): UpdateChannel =
        updateChannelForVersion(installedVersionName(context))

    suspend fun check(context: Context, channel: UpdateChannel): ReleaseInfo? =
        (checkStatus(context, channel) as? UpdateCheck.Available)?.release

    suspend fun checkStatus(context: Context, channel: UpdateChannel): UpdateCheck =
        withContext(Dispatchers.IO) {
            markChecked(context)
            val installed = installedVersionName(context)
            try {
                val conn = URL(updateManifestUrl(channel)).openConnection() as HttpURLConnection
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
                    val installedAt = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrNull()
                    resolveUpdate(installed, channel, status, body, installedAt)
                } finally {
                    conn.disconnect()
                }
            } catch (_: IOException) {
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
        if (!isTrustedApkUrl(info.apkUrl) || info.apkName != info.apkUrl.substringAfterLast('/')) {
            return@withContext Result.Failed(
                "Download link is not from Raya's GitHub repo.",
                "Tautan unduhan bukan dari repo GitHub Raya.",
            )
        }
        if (info.apkSize !in 1L..MAX_UPDATE_APK_BYTES) {
            return@withContext Result.Failed("Invalid update size.", "Ukuran pembaruan tidak valid.")
        }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, info.apkName)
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
