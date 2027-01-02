package com.limaraya.raya.data

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pencatat crash lokal, privacy-first: stack trace + versi aplikasi/
 * Android + waktu, hanya di penyimpanan privat tanpa backup, rotasi
 * terbatas, tanpa pengiriman jaringan. Handler tetap meneruskan ke
 * handler bawaan sesudah mencatat, crash tidak ditelan diam-diam.
 * Pengguna melihat/menyalin/membagikan/menghapusnya sendiri dari
 * Pengaturan → Tentang → Laporan crash.
 */
internal object CrashRecorder {
    private const val MAX_REPORTS = 5
    private const val MAX_REPORT_CHARS = 262_144
    private const val MAX_REPORT_BYTES = 1_048_576L
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(appContext, thread, error) }
            if (previous != null) previous.uncaughtException(thread, error)
            else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    private fun dir(context: Context): File =
        context.noBackupFilesDir.resolve("crash-reports")

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val folder = dir(context)
        if (!folder.isDirectory && !folder.mkdirs()) return
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val version = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "${info.versionName} (${info.longVersionCode})"
        }.getOrDefault("?")
        val text = formatCrashReport(
            timeIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ROOT).format(Date()),
            appVersion = version,
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            threadName = thread.name,
            error = error,
        )
        folder.resolve("crash-$stamp.txt").writeText(text.take(MAX_REPORT_CHARS))
        prune(folder)
    }

    private fun prune(folder: File) {
        val files = folder.listFiles { f -> f.name.startsWith("crash-") && f.name.endsWith(".txt") }
            .orEmpty().sortedByDescending { it.name }
        files.drop(MAX_REPORTS).forEach { runCatching { it.delete() } }
    }

    /** Laporan terbaru, atau null bila belum ada crash tercatat. */
    fun latest(context: Context): String? = runCatching {
        dir(context).listFiles { f -> f.name.startsWith("crash-") && f.name.endsWith(".txt") }
            .orEmpty().maxByOrNull { it.name }
            ?.takeIf { it.length() in 1..MAX_REPORT_BYTES }
            ?.readText()?.take(MAX_REPORT_CHARS)
    }.getOrNull()

    fun clear(context: Context) {
        runCatching {
            dir(context).listFiles().orEmpty().forEach { runCatching { it.delete() } }
        }
    }
}

/** Format murni agar bisa diuji: URI/path media diredaksi dari pesan. */
internal fun formatCrashReport(
    timeIso: String,
    appVersion: String,
    androidVersion: String,
    device: String,
    threadName: String,
    error: Throwable,
): String {
    val stack = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
    return buildString {
        appendLine("Raya Gallery crash report")
        appendLine("Time: $timeIso")
        appendLine("App: $appVersion")
        appendLine("Android: $androidVersion")
        appendLine("Device: $device")
        appendLine("Thread: $threadName")
        appendLine()
        append(redactCrashText(stack))
    }
}

private val contentUriRegex = Regex("""content://[^\s"')]+""")
private val fileUriRegex = Regex("""file://[^\s"')]+""")
private val storagePathRegex = Regex("""/(?:storage|data|sdcard|mnt)/[^\s"')]+""")
// URL query strings and bearer-style secrets can ride in exception
// messages (updater, pairing); the report is user-shareable, so strip
// them before anything is written to disk.
private val urlQueryRegex = Regex("""(https?://[^\s"')?]+)\?[^\s"')]+""")
private val secretRegex = Regex(
    """(?i)\b(token|api[_-]?key|password|secret|authorization)\b\s*[:=]\s*(?:bearer\s+)?[^\s"',;]+""",
)

internal fun redactCrashText(text: String): String = text
    .replace(contentUriRegex, "content://<redacted>")
    .replace(fileUriRegex, "file://<redacted>")
    .replace(storagePathRegex, "<path>")
    .replace(urlQueryRegex, "$1?<redacted>")
    .replace(secretRegex, "$1=<redacted>")
