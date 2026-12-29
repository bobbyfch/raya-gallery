package com.limaraya.raya.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.limaraya.raya.MainActivity
import com.limaraya.raya.R

/**
 * Kanal notifikasi Raya, terpisah per kategori agar pengguna bisa
 * mengaturnya sendiri di pengaturan sistem:
 * - Koleksi otomatis (AutoCollections, kanal v2 yang sudah ada)
 * - Pembaruan: sekali per versi, senyap
 * - Operasi berkas: salin/pindah lama yang bisa ditinggal, dengan ambang
 *   anti-spam agar operasi kecil/cepat tidak pernah memunculkan notifikasi.
 *
 * Yang sengaja TIDAK dinotifikasi: edit/ekspor selesai, hapus, cadangan,
 * pairing, sampah, kenangan harian. Alasannya di docs/SETTINGS-AUDIT.md.
 */
/**
 * Ikon bunga Limaraya untuk semua notifikasi Raya (vonis Bobby:
 * ikon notif harusnya bunga, bukan sparkle generik).
 *
 * Small icon: siluet bunga lima kelopak resmi
 * ([R.drawable.ic_raya_notification], geometri PETAL yang sama dengan
 * ikon launcher) putih transparan 24dp, bunga 20dp di dalamnya agar
 * terbaca di bilah status; sistem mewarnai ulang dari alfa-nya.
 * Large icon: bunga yang sama sebagai bitmap sewarna aksen tema
 * terpilih, dan setColor mengikuti aksen yang sama. Aksen dibaca
 * dari cermin sinkron prefs ([storedNotificationAccentArgb]) agar
 * builder sinkron tidak memblokir menunggu DataStore.
 */
internal fun NotificationCompat.Builder.setRayaFlowerIcons(
    context: Context,
): NotificationCompat.Builder {
    val accent = storedNotificationAccentArgb(context)
    setSmallIcon(R.drawable.ic_raya_notification)
    setColor(accent)
    flowerLargeIcon(context, accent)?.let { setLargeIcon(it) }
    return this
}

// Satu bitmap per warna aksen: notifikasi progres dibangun berulang
// (operasi berkas tiap >=500 ms, pengelompokan tiap 16 berkas) dan
// tidak boleh mengalokasi bitmap baru tiap pembaruan.
@Volatile private var cachedFlowerLargeIcon: Pair<Int, Bitmap>? = null

private fun flowerLargeIcon(context: Context, accent: Int): Bitmap? {
    cachedFlowerLargeIcon?.let { (color, bitmap) ->
        if (color == accent) return bitmap
    }
    val drawable = ContextCompat.getDrawable(context, R.drawable.ic_raya_notification)
        ?.mutate() ?: return null
    // 64dp sesuai slot large icon; bunga di-inset 10% agar tidak
    // menempel tepi saat OEM memaskernya lingkaran/squircle.
    val size = (64 * context.resources.displayMetrics.density).toInt()
        .coerceIn(96, 256)
    val inset = size / 10
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    drawable.setTint(accent)
    drawable.setBounds(inset, inset, size - inset, size - inset)
    drawable.draw(Canvas(bitmap))
    cachedFlowerLargeIcon = accent to bitmap
    return bitmap
}

internal object RayaNotifications {
    const val UPDATE_CHANNEL_ID = "raya-updates"
    const val FILE_CHANNEL_ID = "raya-file-operations"
    private const val UPDATE_NOTIFICATION_ID = 7301
    private const val FILE_NOTIFICATION_ID = 7302
    private const val PREFS = "raya_notifications"
    private const val KEY_NOTIFIED_UPDATE = "notified_update"

    fun granted(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Missing channel is not blocked: Android lets us create it on first use. */
    fun channelEnabled(context: Context, channelId: String): Boolean {
        if (!granted(context)) return false
        val notificationManager = manager(context) ?: return false
        return notificationManager.getNotificationChannel(channelId)?.importance !=
            NotificationManager.IMPORTANCE_NONE
    }

    private fun manager(context: Context): NotificationManager? =
        context.getSystemService(NotificationManager::class.java)

    private fun ensureChannel(
        context: Context,
        id: String,
        name: String,
        description: String,
    ) {
        val manager = manager(context) ?: return
        if (manager.getNotificationChannel(id) == null) {
            manager.createNotificationChannel(
                NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT)
                    .apply {
                        this.description = description
                        setShowBadge(false)
                        setSound(null, null)
                        enableVibration(false)
                    })
        }
    }

    fun ensureUpdateChannel(context: Context) = ensureChannel(
        context, UPDATE_CHANNEL_ID,
        t("Updates", "Pembaruan"),
        t("A quiet note when a Raya update is ready",
            "Kabar senyap saat pembaruan Raya tersedia"),
    )

    fun ensureFileChannel(context: Context) = ensureChannel(
        context, FILE_CHANNEL_ID,
        t("File operations", "Operasi berkas"),
        t("Progress for long copy and move operations",
            "Progres operasi salin dan pindah yang lama"),
    )

    private fun openIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context, requestCode,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /**
     * Kabar pembaruan tersedia, sekali per versi (dedupe persisten).
     * Mengembalikan true bila notifikasi benar-benar dikirim.
     */
    fun notifyUpdateAvailable(context: Context, release: ReleaseInfo): Boolean {
        if (!granted(context)) return false
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val versionKey = release.apkName.ifBlank { release.tag }
        if (prefs.getString(KEY_NOTIFIED_UPDATE, null) == versionKey) return false
        ensureUpdateChannel(context)
        if (!channelEnabled(context, UPDATE_CHANNEL_ID)) return false
        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setRayaFlowerIcons(context)
            .setContentTitle(t("Raya update available", "Pembaruan Raya tersedia"))
            .setContentText(release.title.ifBlank { release.tag })
            .setContentIntent(openIntent(context, 7303))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        return runCatching {
            val notificationManager = manager(context) ?: return false
            notificationManager.notify(UPDATE_NOTIFICATION_ID, notification)
            prefs.edit().putString(KEY_NOTIFIED_UPDATE, versionKey).apply()
            true
        }.getOrDefault(false)
    }

    // ------------------------------------------------------------ berkas

    /**
     * Sesi notifikasi satu operasi salin/pindah. UI in-app tetap sumber
     * kebenaran; tanpa izin notifikasi semua panggilan ini no-op dan
     * operasi berjalan persis seperti sebelumnya.
     */
    internal class FileOperationSession(
        private val context: Context,
        private val move: Boolean,
        private val onStopRequest: (() -> Unit)?,
    ) {
        private val startedAtMs = System.currentTimeMillis()
        private var shown = false
        private var lastNotifyMs = 0L
        private var lastPercent = -1
        private val token = nextToken()
        // PendingIntent identity includes requestCode, not extras. Distinct
        // sessions must not replace another operation's Stop action.
        private val notificationTag = "file-operation-$token"
        private val stopRequestCode = token.toInt()

        init {
            if (onStopRequest != null) synchronized(stopCallbacks) { stopCallbacks[token] = onStopRequest }
        }

        fun onProgress(processed: Int, total: Int) {
            if (!channelEnabled(context, FILE_CHANNEL_ID) || total <= 0) return
            val now = System.currentTimeMillis()
            val elapsed = now - startedAtMs
            if (!shown) {
                if (!fileOperationShouldShow(total, elapsed)) return
                shown = true
                ensureFileChannel(context)
            }
            val percent = processed * 100 / total
            if (!fileOperationShouldNotify(now - lastNotifyMs, percent, lastPercent)) return
            lastNotifyMs = now
            lastPercent = percent
            val title = if (move) t("Moving files", "Memindahkan berkas")
                else t("Copying files", "Menyalin berkas")
            val builder = NotificationCompat.Builder(context, FILE_CHANNEL_ID)
                .setRayaFlowerIcons(context)
                .setContentTitle(title)
                .setContentText(t(
                    "$processed of $total files",
                    "$processed dari $total berkas"))
                .setProgress(total, processed.coerceIn(0, total), false)
                .setContentIntent(openIntent(context, 7304))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
            if (onStopRequest != null) {
                builder.addAction(
                    0, t("Stop", "Berhenti"),
                    PendingIntent.getBroadcast(
                        context, stopRequestCode,
                        Intent(context, FileOperationActionReceiver::class.java)
                            .setAction(ACTION_STOP_FILE_OPERATION)
                            .putExtra(EXTRA_TOKEN, token),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            runCatching { manager(context)?.notify(notificationTag, FILE_NOTIFICATION_ID, builder.build()) }
        }

        /** Hasil akhir jujur; hanya tampil bila progresnya pernah tampil. */
        fun finish(succeeded: Int, failed: Int, skipped: Int, total: Int, stopped: Boolean) {
            synchronized(stopCallbacks) { stopCallbacks.remove(token) }
            if (!shown || !channelEnabled(context, FILE_CHANNEL_ID)) return
            val title = when {
                stopped -> t("File operation stopped", "Operasi berkas berhenti")
                failed > 0 -> t("Finished with problems", "Selesai dengan masalah")
                else -> if (move) t("Move finished", "Pindah selesai")
                    else t("Copy finished", "Salin selesai")
            }
            val parts = mutableListOf(
                t("$succeeded of $total done", "$succeeded dari $total selesai"))
            if (failed > 0) parts += t("$failed failed", "$failed gagal")
            if (skipped > 0) parts += t("$skipped skipped", "$skipped dilewati")
            if (stopped) parts += t(
                "stopped before finishing", "berhenti sebelum selesai")
            val notification = NotificationCompat.Builder(context, FILE_CHANNEL_ID)
                .setRayaFlowerIcons(context)
                .setContentTitle(title)
                .setContentText(parts.joinToString(" · "))
                .setContentIntent(openIntent(context, 7304))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .build()
            runCatching { manager(context)?.notify(notificationTag, FILE_NOTIFICATION_ID, notification) }
        }

        /** Terputus (kunci/dispose): bukan sukses, sebut berhenti. */
        fun interrupted(processed: Int, total: Int) {
            synchronized(stopCallbacks) { stopCallbacks.remove(token) }
            if (!shown || !channelEnabled(context, FILE_CHANNEL_ID)) return
            val notification = NotificationCompat.Builder(context, FILE_CHANNEL_ID)
                .setRayaFlowerIcons(context)
                .setContentTitle(t("File operation stopped", "Operasi berkas berhenti"))
                .setContentText(t(
                    "$processed of $total checked before it stopped. Details are in Raya.",
                    "$processed dari $total diperiksa sebelum berhenti. Rinciannya ada di Raya."))
                .setContentIntent(openIntent(context, 7304))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .build()
            runCatching { manager(context)?.notify(notificationTag, FILE_NOTIFICATION_ID, notification) }
        }
    }

    private val stopCallbacks = mutableMapOf<Long, () -> Unit>()
    @Volatile private var tokenSeq = android.os.SystemClock.elapsedRealtimeNanos()

    private fun nextToken(): Long = synchronized(stopCallbacks) { ++tokenSeq }

    internal fun requestStop(token: Long) {
        val callback = synchronized(stopCallbacks) { stopCallbacks[token] }
        callback?.invoke()
    }

    const val ACTION_STOP_FILE_OPERATION = "com.limaraya.raya.STOP_FILE_OPERATION"
    const val EXTRA_TOKEN = "file_operation_token"
}

/**
 * Ambang anti-spam operasi berkas: operasi kecil yang selesai cepat tidak
 * pernah tampil. Tampil sesudah 3 detik, atau sesudah 1,5 detik untuk
 * operasi besar (>= 10 berkas) — bukan dari berkas pertama.
 */
internal fun fileOperationShouldShow(total: Int, elapsedMs: Long): Boolean =
    elapsedMs >= 3_000 || (total >= 10 && elapsedMs >= 1_500)

/** Update notifikasi dibatasi: persen berubah dan minimal 500 ms berlalu. */
internal fun fileOperationShouldNotify(
    sinceLastMs: Long,
    percent: Int,
    lastPercent: Int,
): Boolean = percent != lastPercent && (lastPercent < 0 || sinceLastMs >= 500)

/** Aksi Berhenti dari notifikasi operasi berkas; eksplisit, tidak diekspor. */
class FileOperationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == RayaNotifications.ACTION_STOP_FILE_OPERATION) {
            RayaNotifications.requestStop(
                intent.getLongExtra(RayaNotifications.EXTRA_TOKEN, -1L))
        }
    }
}
