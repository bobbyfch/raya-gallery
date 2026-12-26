package com.limaraya.raya.feature.collections

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.limaraya.raya.MainActivity
import com.limaraya.raya.R
import com.limaraya.raya.data.AiCollectionsCache
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MediaRepository
import com.limaraya.raya.data.ObservedAiLabel
import com.limaraya.raya.data.PrefsStore
import com.limaraya.raya.data.SmartInsight
import com.limaraya.raya.data.SmartInsightsCache
import com.limaraya.raya.data.exactCandidates
import com.limaraya.raya.data.exactFileHash
import com.limaraya.raya.data.readAiCollectionLabel
import com.limaraya.raya.data.readSmartInsight
import com.limaraya.raya.data.setRayaFlowerIcons
import com.limaraya.raya.data.t
import com.limaraya.raya.data.autoCollectionsShouldRun
import com.limaraya.raya.data.visibleLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Pengelompokan otomatis Sumber AI di belakang layar.
 *
 * Pengelompokan wajah dihapus 26 Des 2026 atas vonis perangkat Bobby:
 * pemindaian tidak bisa dimulai di POCO F6 dan fiturnya lebih banyak
 * bermasalah daripada membantu. Yang tersisa hanya Sumber AI, yang
 * membaca metadata lokal tanpa opt-in wajah. Worker tetap foreground
 * agar progres + jeda terlihat di bilah notifikasi, sheet boleh ditutup.
 */
internal enum class AutoScanPhase { Ai, Smart }

internal data class AutoScanProgress(
    val phase: AutoScanPhase,
    val processed: Int,
    val total: Int,
    val skipped: Int = 0,
)

internal object AutoCollectionsState {
    val progress = MutableStateFlow<AutoScanProgress?>(null)
    /** Jeda persisten: pemicu pasif tidak menghidupkan lagi sampai dilanjutkan. */
    val paused = MutableStateFlow(false)
    /** Naik tiap checkpoint Sumber AI agar kartu/sheet membaca cache segar. */
    val aiVersion = MutableStateFlow(0)
    /** Naik tiap checkpoint indeks smart (warna/buram/duplikat/EXIF). */
    val smartVersion = MutableStateFlow(0)
}

internal object AutoCollections {
    private const val UNIQUE_WORK = "raya-auto-collections"
    private const val PERIODIC_WORK = "raya-auto-collections-periodic"
    internal const val KEY_ONLY = "only"
    internal const val ACTION_PAUSE = "com.limaraya.raya.AUTO_COLLECTIONS_PAUSE"
    internal const val ACTION_RESUME = "com.limaraya.raya.AUTO_COLLECTIONS_RESUME"
    internal const val CHANNEL_ID = "raya-auto-collections-v2"
    internal const val NOTIFICATION_ID = 7101
    internal const val DONE_NOTIFICATION_ID = 7102
    internal const val PAUSED_NOTIFICATION_ID = 7103
    private const val PAUSED_PREFS = "raya-auto-collections"
    private const val KEY_PAUSED = "paused"

    fun isPaused(context: Context): Boolean {
        val paused = context.applicationContext
            .getSharedPreferences(PAUSED_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PAUSED, false)
        AutoCollectionsState.paused.value = paused
        return paused
    }

    private fun setPaused(context: Context, paused: Boolean) {
        context.applicationContext
            .getSharedPreferences(PAUSED_PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PAUSED, paused).apply()
        AutoCollectionsState.paused.value = paused
    }

    /** Jeda persisten: berhenti sekarang dan tidak hidup lagi oleh pemicu pasif. */
    fun pause(context: Context) {
        setPaused(context, true)
        cancel(context)
        AutoCollectionsState.progress.value = null
    }

    /**
     * Lanjutkan atas tindakan eksplisit pengguna: jeda dibersihkan lalu
     * pemindaian diantrekan. [initialDelaySeconds] dipakai dari Pengaturan
     * agar nilai saklar yang baru disimpan sempat terbaca worker.
     */
    fun resume(context: Context, only: AutoScanPhase? = null, initialDelaySeconds: Long = 0) {
        setPaused(context, false)
        dismissPausedNotification(context)
        enqueueInternal(context, only, initialDelaySeconds)
        schedulePeriodic(context)
    }

    fun dismissPausedNotification(context: Context) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                ?.cancel(PAUSED_NOTIFICATION_ID)
        }
    }

    internal fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // Kanal lama IMPORTANCE_LOW masuk seksi senyap dan tidak terlihat
        // di bilah/layar kunci sebagian OEM; kepentingan kanal tidak bisa
        // dinaikkan sesudah dibuat, jadi kanal baru + hapus yang lama.
        runCatching { manager.deleteNotificationChannel("raya-auto-collections") }
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    t("Automatic collections", "Koleksi otomatis"),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = t(
                        "Progress while Raya organizes collections on this device",
                        "Progres saat Raya merapikan koleksi di perangkat ini")
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                })
        }
    }

    /** Notifikasi Dijeda dengan aksi Lanjutkan; bahasa mengikuti pilihan pengguna. */
    internal fun notifyPaused(context: Context) {
        if (!notificationGranted(context)) return
        ensureChannel(context)
        val openIntent = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setRayaFlowerIcons(context)
            .setContentTitle(t("Automatic grouping paused", "Pengelompokan otomatis dijeda"))
            .setContentText(t(
                "Automatic organizing will not run until you resume.",
                "Perapian otomatis tidak jalan sampai kamu melanjutkan."))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .addAction(0, t("Resume", "Lanjutkan"), actionPendingIntent(context, ACTION_RESUME, 7105))
            .build()
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                ?.notify(PAUSED_NOTIFICATION_ID, notification)
        }
    }

    internal fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode,
            Intent(context, AutoCollectionsActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    @Volatile private var lastThrottledEnqueueMs: Long = 0

    /**
     * Pemicu pasif (aplikasi/tab dibuka) dibatasi 15 menit sekali agar
     * membuka tab Kamu berulang tidak memicu query MediaStore penuh
     * berulang di belakang layar. Pemicu eksplisit pengguna tidak dibatasi.
     */
    fun enqueueThrottled(context: Context) {
        if (isPaused(context)) return
        val now = System.currentTimeMillis()
        if (now - lastThrottledEnqueueMs < 15 * 60_000) return
        lastThrottledEnqueueMs = now
        enqueue(context)
        schedulePeriodic(context)
    }

    /** Picu pemindaian otomatis sekarang; yang sudah jalan tidak didobel. */
    fun enqueue(context: Context, only: AutoScanPhase? = null) {
        if (isPaused(context)) return
        enqueueInternal(context, only, 0)
    }

    private fun enqueueInternal(context: Context, only: AutoScanPhase?, initialDelaySeconds: Long) {
        val request = OneTimeWorkRequestBuilder<AutoCollectionsWorker>()
            .setInputData(workDataOf(KEY_ONLY to only?.name))
            .setInitialDelay(initialDelaySeconds, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK)
    }

    /**
     * Jaring pengaman berkala: foto baru tetap terkelompok walau tab Kamu
     * tidak dibuka. Baterai tidak rendah agar tidak menggerus HP; pemicu
     * saat aplikasi/tab dibuka tetap jalan tanpa syarat baterai.
     */
    fun schedulePeriodic(context: Context) {
        if (isPaused(context)) return
        val request = PeriodicWorkRequestBuilder<AutoCollectionsWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun notificationGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    /**
     * Minta izin notifikasi dari konteks tindakan pengguna (tombol
     * tampilkan progres). Hasilnya tidak ditunggu: worker
     * tetap jalan, notifikasi muncul begitu izin diberikan.
     */
    fun requestNotificationPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= 33 && !notificationGranted(activity)) {
            ActivityCompat.requestPermissions(
                activity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7101)
        }
    }
}

/** Aksi Jeda/Lanjutkan dari notifikasi; eksplisit, tidak diekspor. */
class AutoCollectionsActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Bahasa notifikasi mengikuti pilihan pengguna walau proses segar.
                runCatching {
                    I18n.mode = PrefsStore(appContext).prefs.first().settings.language
                }
                when (intent.action) {
                    AutoCollections.ACTION_PAUSE -> {
                        AutoCollections.pause(appContext)
                        AutoCollections.notifyPaused(appContext)
                    }
                    AutoCollections.ACTION_RESUME -> AutoCollections.resume(appContext)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class AutoCollectionsWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo =
        foregroundInfo(AutoScanProgress(AutoScanPhase.Ai, 0, 0))

    override suspend fun doWork(): Result {
        val context = applicationContext
        val only = inputData.getString(AutoCollections.KEY_ONLY)
            ?.let { name -> AutoScanPhase.entries.firstOrNull { it.name == name } }
        return try {
            val prefs = PrefsStore(context).prefs.first()
            // Worker berkala bisa jalan di proses segar sebelum
            // MainActivity menyinkronkan bahasa; notifikasi harus
            // mengikuti bahasa pilihan pengguna, bukan bawaan Inggris.
            I18n.mode = prefs.settings.language
            if (!autoCollectionsShouldRun(
                    prefs.settings.autoCollectionsEnabled, AutoCollections.isPaused(context))) {
                return Result.success()
            }
            val library = MediaRepository.loadLibrary(context)
            if (library.loadFailed) return Result.retry()
            // Lingkup yang sama persis dengan UI: brankas bukan entri
            // MediaStore, arsip + album tersembunyi + sampah dikeluarkan.
            val visible = library.items.visibleLibrary(prefs.hiddenBuckets, prefs.archived)
            var didWork = false
            if (only == null || only == AutoScanPhase.Ai) didWork = scanAi(context, visible) || didWork
            if (only == null || only == AutoScanPhase.Smart) didWork = scanSmart(context, visible) || didWork
            if (didWork) notifyDone(context)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure()
        } finally {
            AutoCollectionsState.progress.value = null
        }
    }

    private suspend fun publish(progress: AutoScanProgress) {
        AutoCollectionsState.progress.value = progress
        runCatching { setForeground(foregroundInfo(progress)) }
        runCatching {
            setProgress(workDataOf(
                "phase" to progress.phase.name,
                "processed" to progress.processed,
                "total" to progress.total,
            ))
        }
    }

    private fun foregroundInfo(progress: AutoScanProgress): ForegroundInfo {
        val context = applicationContext
        ensureChannel(context)
        val title = if (progress.phase == AutoScanPhase.Smart) {
            t("Indexing colors & cleanup…", "Mengindeks warna & bersih-bersih…")
        } else t("Grouping AI sources…", "Mengelompokkan Sumber AI…")
        val detail = if (progress.total > 0) {
            t("${progress.processed} of ${progress.total} · on this device",
                "${progress.processed} dari ${progress.total} · di perangkat ini")
        } else {
            t("Preparing…", "Menyiapkan…")
        }
        val openIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setRayaFlowerIcons(context)
            .setContentTitle(title)
            .setContentText(detail)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(
                progress.total.coerceAtLeast(0),
                progress.processed.coerceAtMost(progress.total.coerceAtLeast(0)),
                progress.total <= 0,
            )
            .addAction(
                0, t("Pause", "Jeda"),
                AutoCollections.actionPendingIntent(context, AutoCollections.ACTION_PAUSE, 7104),
            )
            .build()
        return if (Build.VERSION.SDK_INT >= 34) {
            ForegroundInfo(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun notifyDone(context: Context) {
        if (!AutoCollections.notificationGranted(context)) return
        ensureChannel(context)
        val openIntent = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setRayaFlowerIcons(context)
            .setContentTitle(t("Collections are up to date", "Koleksi sudah mutakhir"))
            .setContentText(t(
                "Collections were organized on this device.",
                "Koleksi sudah dirapikan di perangkat ini."))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                ?.notify(DONE_NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel(context: Context) = AutoCollections.ensureChannel(context)

    // ---- Sumber AI -------------------------------------------------------

    private suspend fun scanAi(context: Context, visible: List<MediaItem>): Boolean {
        val prepared = AiCollectionsCache.prepare(context, visible)
        val pending = prepared.sources.filter { it.revision !in prepared.cached }
        if (pending.isEmpty()) return false
        val total = prepared.sources.size
        var processed = total - pending.size
        publish(AutoScanProgress(AutoScanPhase.Ai, processed, total))
        val updates = mutableMapOf<String, ObservedAiLabel>()
        suspend fun checkpoint() {
            if (updates.isEmpty()) return
            val batch = updates.toMap()
            updates.clear()
            withContext(NonCancellable) { AiCollectionsCache.save(context, batch) }
            AutoCollectionsState.aiVersion.value++
        }
        var sinceCheckpoint = 0
        try {
            for (source in pending) {
                currentCoroutineContext().ensureActive()
                val label = readAiCollectionLabel(context, source.item)
                // Gagal baca diingat per revisi agar otomatisnya berhenti;
                // file yang berubah revisinya akan dicoba lagi sendiri.
                if (source.cacheable) {
                    updates[source.revision] = label ?: ObservedAiLabel(null, unreadable = true)
                }
                processed++
                sinceCheckpoint++
                if (processed % 16 == 0 || processed == total) {
                    publish(AutoScanProgress(AutoScanPhase.Ai, processed, total))
                }
                // Checkpoint lebih jarang: tiap checkpoint memicu bangun
                // ulang indeks kartu/sheet, jadi 256 membuat pustaka 100k
                // membayar ratusan pass O(n) untuk satu pemindaian.
                if (sinceCheckpoint >= 1_024) {
                    checkpoint()
                    sinceCheckpoint = 0
                }
            }
        } finally {
            checkpoint()
            // save() menulis berkas berkala; akhir pemindaian wajib flush
            // agar label terakhir tidak hilang saat proses mati.
            withContext(NonCancellable) { AiCollectionsCache.flush(context) }
        }
        AutoCollectionsState.aiVersion.value++
        return true
    }

    // ---- Indeks smart: warna, buram, mirip, duplikat, EXIF --------------

    private suspend fun scanSmart(context: Context, visible: List<MediaItem>): Boolean {
        val prepared = SmartInsightsCache.prepare(context, visible)
        val candidates = exactCandidates(visible)
        val pending = prepared.sources.filter { source ->
            val row = prepared.cached[source.revision]
            row == null || (source.item.key in candidates && row.exactHash == null && !row.unreadable)
        }
        if (pending.isEmpty()) return false
        val total = prepared.sources.size
        var processed = total - pending.size
        publish(AutoScanProgress(AutoScanPhase.Smart, processed, total))
        val updates = mutableMapOf<String, SmartInsight>()
        suspend fun checkpoint() {
            if (updates.isEmpty()) return
            val batch = updates.toMap(); updates.clear()
            withContext(NonCancellable) { SmartInsightsCache.save(context, batch) }
            AutoCollectionsState.smartVersion.value++
        }
        var sinceCheckpoint = 0
        try {
            for (source in pending) {
                currentCoroutineContext().ensureActive()
                val existing = prepared.cached[source.revision]
                var row = existing ?: readSmartInsight(context, source.item)
                    ?: SmartInsight(unreadable = true)
                if (source.item.key in candidates && row.exactHash == null && !row.unreadable) {
                    exactFileHash(context, source.item)?.let { row = row.copy(exactHash = it) }
                }
                if (source.cacheable) updates[source.revision] = row
                processed++; sinceCheckpoint++
                if (processed % 16 == 0 || processed == total) {
                    publish(AutoScanProgress(AutoScanPhase.Smart, processed, total))
                }
                if (sinceCheckpoint >= 128) { checkpoint(); sinceCheckpoint = 0 }
            }
        } finally { checkpoint() }
        AutoCollectionsState.smartVersion.value++
        return true
    }

    private companion object {
        const val CHANNEL_ID = AutoCollections.CHANNEL_ID
        const val NOTIFICATION_ID = AutoCollections.NOTIFICATION_ID
        const val DONE_NOTIFICATION_ID = AutoCollections.DONE_NOTIFICATION_ID
    }
}
