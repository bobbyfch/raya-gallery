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
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.net.Uri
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
 * - Operasi berkas: salin/pindah dan batch edit lama yang bisa ditinggal, dengan ambang
 *   anti-spam agar operasi kecil/cepat tidak pernah memunculkan notifikasi.
 *
 * Yang sengaja TIDAK dinotifikasi: edit/ekspor tunggal selesai, hapus, cadangan,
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

/** Hide file counts and operation names from restricted lock screens. */
internal fun NotificationCompat.Builder.rayaPrivate(
    context: Context, channelId: String,
): NotificationCompat.Builder = setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
    .setPublicVersion(NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_raya_notification)
        .setContentTitle("Raya Gallery")
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .build())

/** Always use an explicit immutable intent; a shortcut conveys no media access. */
internal fun rayaNotificationOpenIntent(
    context: Context, requestCode: Int, destination: QuickDestination? = null,
): PendingIntent = PendingIntent.getActivity(
    context, requestCode,
    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).apply {
        if (destination != null) {
            action = QUICK_TAB_ACTION
            putExtra(QUICK_TAB_EXTRA, destination.wireId)
        }
    },
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

internal enum class FileNoticeKind { Copy, Move, PasteTone, PhotoConvert }

internal object RayaNotifications {
    const val UPDATE_CHANNEL_ID = "raya-updates"
    const val FILE_CHANNEL_ID = "raya-file-operations"
    private const val UPDATE_NOTIFICATION_ID = 7301
    internal const val FILE_NOTIFICATION_ID = 7302
    private const val FILE_TAG_PREFIX = "file-operation-"
    private const val COPY_QUEUE_TAG_PREFIX = "copy-queue-"
    private val processTag = java.util.UUID.randomUUID().toString()
    private val processFilePrefix = "$FILE_TAG_PREFIX$processTag-"
    private val processQueuePrefix = "$COPY_QUEUE_TAG_PREFIX$processTag-"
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
                        lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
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
        t("Progress for long file transfers and batch edits",
            "Progres transfer berkas dan edit banyak foto"),
    )

    /**
     * Kabar pembaruan tersedia, sekali per versi (dedupe persisten).
     * Mengembalikan true bila notifikasi benar-benar dikirim.
     */
    fun notifyUpdateAvailable(context: Context, release: ReleaseInfo): Boolean =
        runCatching { notifyUpdateAvailableInternal(context, release) }.getOrDefault(false)

    private fun notifyUpdateAvailableInternal(context: Context, release: ReleaseInfo): Boolean {
        if (!granted(context)) return false
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val versionKey = release.apkName.ifBlank { release.tag }
        if (prefs.getString(KEY_NOTIFIED_UPDATE, null) == versionKey) return false
        ensureUpdateChannel(context)
        if (!channelEnabled(context, UPDATE_CHANNEL_ID)) return false
        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setRayaFlowerIcons(context)
            .rayaPrivate(context, UPDATE_CHANNEL_ID)
            .setContentTitle(t("Raya update available", "Pembaruan Raya tersedia"))
            .setContentText(release.title.ifBlank { release.tag })
            .setContentIntent(rayaNotificationOpenIntent(context, 7303))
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
        context: Context,
        move: Boolean,
        private val onStopRequest: (() -> Unit)?,
        private val kind: FileNoticeKind = if (move) FileNoticeKind.Move else FileNoticeKind.Copy,
        tagOverride: String? = null,
    ) {
        private val app = context.applicationContext
        private val handler = Handler(Looper.getMainLooper())
        private val startedAtMs = SystemClock.elapsedRealtime()
        private var shown = false
        private var closed = false
        private var lastAttemptMs = -1L
        private var lastPercent = -1
        private var currentProcessed = 0
        private var currentTotal = 0
        private var thresholdScheduled = false
        private val token = nextToken()
        private val notificationTag = tagOverride ?: "$processFilePrefix$token"
        private var stopIntent: PendingIntent? = null
        private val destination = if (kind == FileNoticeKind.Copy || kind == FileNoticeKind.Move) {
            QuickDestination.Albums
        } else QuickDestination.Tools
        // Event-driven threshold, not a polling timer. One slow file must
        // still expose progress and Stop before the file finishes.
        private val threshold = Runnable {
            synchronized(this) {
                if (!closed) runCatching { maybeNotifyProgress() }
            }
        }

        init {
            if (onStopRequest != null) synchronized(stopCallbacks) { stopCallbacks[token] = onStopRequest }
        }

        @Synchronized fun onProgress(processed: Int, total: Int) {
            if (closed || total <= 0) return
            currentTotal = total
            currentProcessed = processed.coerceIn(0, total)
            val elapsed = SystemClock.elapsedRealtime() - startedAtMs
            if (!thresholdScheduled && !fileOperationShouldShow(total, elapsed)) {
                thresholdScheduled = true
                handler.postDelayed(threshold, (fileOperationThresholdMs(total) - elapsed).coerceAtLeast(0L))
            }
            runCatching { maybeNotifyProgress() }
        }

        private fun maybeNotifyProgress() {
            val total = currentTotal
            if (closed || total <= 0) return
            val now = SystemClock.elapsedRealtime()
            if (!fileOperationShouldShow(total, now - startedAtMs)) return
            val percent = (currentProcessed.toLong() * 100 / total).toInt()
            // Check the local gate first, avoiding binder calls for every file.
            if (lastAttemptMs >= 0 && now - lastAttemptMs < 500L) return
            if (shown && !fileOperationShouldNotify(now - lastAttemptMs, percent, lastPercent)) return
            lastAttemptMs = now
            if (!channelEnabled(app, FILE_CHANNEL_ID)) return
            if (!shown) ensureFileChannel(app)
            val title = when (kind) {
                FileNoticeKind.Move -> t("Moving files", "Memindahkan berkas")
                FileNoticeKind.Copy -> t("Copying files", "Menyalin berkas")
                FileNoticeKind.PasteTone -> t("Editing photos", "Mengedit foto")
                FileNoticeKind.PhotoConvert -> t("Converting photos", "Mengonversi foto")
            }
            val builder = NotificationCompat.Builder(app, FILE_CHANNEL_ID)
                .setRayaFlowerIcons(app)
                .rayaPrivate(app, FILE_CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(t(
                    "$currentProcessed of $total files",
                    "$currentProcessed dari $total berkas"))
                .setProgress(total, currentProcessed, false)
                .setContentIntent(rayaNotificationOpenIntent(app, 7304 + destination.ordinal, destination))
                .setOngoing(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setOnlyAlertOnce(true)
                .setSilent(true)
            if (onStopRequest != null) {
                val action = stopIntent ?: PendingIntent.getBroadcast(
                    app, token.toInt(),
                    Intent(app, FileOperationActionReceiver::class.java)
                        .setAction(ACTION_STOP_FILE_OPERATION)
                        // Data participates in PendingIntent identity; extras do not.
                        .setData(Uri.parse("raya://file-operation/$processTag/$token"))
                        .putExtra(EXTRA_TOKEN, token),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ).also { stopIntent = it }
                builder.addAction(0, t("Stop", "Berhenti"), action)
            }
            if (runCatching {
                    val notifications = manager(app) ?: return@runCatching false
                    notifications.notify(notificationTag, FILE_NOTIFICATION_ID, builder.build())
                    true
                }.getOrDefault(false)) {
                shown = true
                lastPercent = percent
            }
        }

        private fun closeOnce(): Boolean {
            if (closed) return false
            closed = true
            handler.removeCallbacks(threshold)
            synchronized(stopCallbacks) { stopCallbacks.remove(token) }
            runCatching { stopIntent?.cancel() }
            stopIntent = null
            if (shown && !runCatching { channelEnabled(app, FILE_CHANNEL_ID) }.getOrDefault(false)) {
                // Android permission may be revoked while processing; do not
                // leave an old actionable progress notification behind.
                runCatching { manager(app)?.cancel(notificationTag, FILE_NOTIFICATION_ID) }
                return false
            }
            return shown
        }

        private fun publishTerminal(title: String, detail: String) {
            runCatching {
                val notification = NotificationCompat.Builder(app, FILE_CHANNEL_ID)
                .setRayaFlowerIcons(app)
                .rayaPrivate(app, FILE_CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(detail)
                .setContentIntent(rayaNotificationOpenIntent(app, 7304 + destination.ordinal, destination))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setTimeoutAfter(12L * 60 * 60_000)
                .build()
                manager(app)?.notify(notificationTag, FILE_NOTIFICATION_ID, notification)
            }.onFailure { runCatching { manager(app)?.cancel(notificationTag, FILE_NOTIFICATION_ID) } }
        }

        /** Hasil akhir jujur; hanya tampil bila progresnya pernah tampil. */
        @Synchronized fun finish(succeeded: Int, failed: Int, skipped: Int, total: Int, stopped: Boolean) {
            if (!closeOnce()) return
            val title = when {
                stopped -> t("File operation stopped", "Operasi berkas berhenti")
                failed > 0 -> t("Finished with problems", "Selesai dengan masalah")
                kind == FileNoticeKind.Move -> t("Move finished", "Pindah selesai")
                kind == FileNoticeKind.Copy -> t("Copy finished", "Salin selesai")
                else -> t("Photos saved", "Foto tersimpan")
            }
            val parts = mutableListOf(t("$succeeded of $total done", "$succeeded dari $total selesai"))
            if (failed > 0) parts += t("$failed failed", "$failed gagal")
            if (skipped > 0) parts += t("$skipped skipped", "$skipped dilewati")
            if (stopped) parts += t("stopped before finishing", "berhenti sebelum selesai")
            publishTerminal(title, parts.joinToString(" · "))
        }

        /** Terputus (kunci/dispose): bukan sukses; hasil yang belum pasti tidak diulang. */
        @Synchronized fun interrupted(processed: Int, total: Int) {
            if (!closeOnce()) return
            publishTerminal(
                t("File operation stopped", "Operasi berkas berhenti"),
                t("$processed of $total checked before it stopped. Check saved files in Raya.",
                    "$processed dari $total diperiksa sebelum berhenti. Cek berkas tersimpan di Raya."),
            )
        }
    }

    /** Clear old ongoing notifications from an interrupted, in-memory job. */
    fun cleanInterruptedFileNotices(context: Context) {
        val notifications = manager(context) ?: return
        runCatching {
            notifications.activeNotifications.forEach { record ->
                val tag = record.tag ?: return@forEach
                if (record.id == FILE_NOTIFICATION_ID &&
                    (record.notification.flags and android.app.Notification.FLAG_ONGOING_EVENT) != 0 &&
                    isStaleProgressTag(tag, processFilePrefix, processQueuePrefix)) {
                    notifications.cancel(tag, FILE_NOTIFICATION_ID)
                }
            }
        }
    }

    /** Batch copies reopen Tools, where the in-process queue has real receipts. */
    fun copyNotificationFactory(context: Context): CopyJobNoticeFactory =
        object : CopyJobNoticeFactory {
            private val app = context.applicationContext
            // The process nonce plus queue instance prevents ID collisions on
            // activity recreation. Resuming replaces only its own old notice.
            private val queueNonce = java.util.UUID.randomUUID().toString()
            private fun tag(id: Long) = "$processQueuePrefix$queueNonce-$id"
            override fun begin(progress: CopyJobProgress, stop: () -> Unit): CopyJobNotice {
                dismiss(progress.id)
                val session = FileOperationSession(
                    app, move = false, onStopRequest = stop,
                    kind = when (progress.operation) {
                        CopyOperation.PasteTone -> FileNoticeKind.PasteTone
                        CopyOperation.PhotoConvert -> FileNoticeKind.PhotoConvert
                    },
                    tagOverride = tag(progress.id),
                )
                session.onProgress(progress.processed, progress.total)
                return object : CopyJobNotice {
                    override fun update(progress: CopyJobProgress) {
                        session.onProgress(progress.processed, progress.total)
                    }
                    override fun close(progress: CopyJobProgress) {
                        if (progress.phase == CopyJobPhase.Interrupted || progress.phase == CopyJobPhase.AccessRevoked) {
                            session.interrupted(progress.processed, progress.total)
                        } else {
                            session.finish(progress.saved, progress.failed, 0, progress.total,
                                stopped = progress.phase != CopyJobPhase.Finished)
                        }
                    }
                }
            }
            override fun dismiss(id: Long) {
                runCatching { manager(app)?.cancel(tag(id), FILE_NOTIFICATION_ID) }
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
internal fun fileOperationThresholdMs(total: Int): Long = if (total >= 10) 1_500L else 3_000L

internal fun fileOperationShouldShow(total: Int, elapsedMs: Long): Boolean =
    total > 0 && elapsedMs >= fileOperationThresholdMs(total)

internal fun isStaleProgressTag(tag: String, currentFilePrefix: String, currentQueuePrefix: String): Boolean =
    (tag.startsWith("file-operation-") && !tag.startsWith(currentFilePrefix)) ||
        (tag.startsWith("copy-queue-") && !tag.startsWith(currentQueuePrefix))

/** Update notifikasi dibatasi: persen berubah dan minimal 500 ms berlalu. */
internal fun fileOperationShouldNotify(
    sinceLastMs: Long,
    percent: Int,
    lastPercent: Int,
): Boolean = percent != lastPercent && (lastPercent < 0 || sinceLastMs >= 500)

internal fun copyNotificationFactory(context: Context): CopyJobNoticeFactory =
    RayaNotifications.copyNotificationFactory(context)

/** Aksi Berhenti dari notifikasi operasi berkas; eksplisit, tidak diekspor. */
class FileOperationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == RayaNotifications.ACTION_STOP_FILE_OPERATION) {
            RayaNotifications.requestStop(
                intent.getLongExtra(RayaNotifications.EXTRA_TOKEN, -1L))
        }
    }
}
