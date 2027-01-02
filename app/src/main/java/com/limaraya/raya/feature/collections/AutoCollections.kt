package com.limaraya.raya.feature.collections

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.os.PowerManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.limaraya.raya.R
import com.limaraya.raya.data.AiCollectionsCache
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MediaRepository
import com.limaraya.raya.data.ObservedAiLabel
import com.limaraya.raya.data.PrefsStore
import com.limaraya.raya.data.RayaNotifications
import com.limaraya.raya.data.QuickDestination
import com.limaraya.raya.data.rayaPrivate
import com.limaraya.raya.data.rayaNotificationOpenIntent
import com.limaraya.raya.data.needsSmartScan
import com.limaraya.raya.data.ScanWorkDeferredException
import com.limaraya.raya.data.SmartInsight
import com.limaraya.raya.data.SmartInsightsCache
import com.limaraya.raya.data.exactCandidates
import com.limaraya.raya.data.exactFileHash
import com.limaraya.raya.data.readAiCollectionLabel
import com.limaraya.raya.data.readSmartInsight
import com.limaraya.raya.data.setRayaFlowerIcons
import com.limaraya.raya.data.t
import com.limaraya.raya.data.visibleLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pengelompokan otomatis Sumber AI di belakang layar.
 *
 * Pengelompokan wajah dihapus 26 Des 2026 atas vonis perangkat Bobby:
 * pemindaian tidak bisa dimulai di POCO F6 dan fiturnya lebih banyak
 * bermasalah daripada membantu. Yang tersisa hanya Sumber AI, yang
 * membaca metadata lokal tanpa opt-in wajah. WorkManager memproses
 * potongan terbatas dan hanya meminta notifikasi untuk tinjauan eksplisit.
 */
internal enum class AutoScanPhase { Ai, Smart }
internal enum class AutoScanStatus { Idle, Queued, Running, Complete, Failed }

// One heavy scanner at a time. Gallery browsing owns the foreground;
// only the review screen's current phase may scan there.
internal fun scanAllowed(phase: AutoScanPhase, appVisible: Boolean,
    demanded: AutoScanPhase?, powerSave: Boolean, thermalStatus: Int = 0): Boolean =
    thermalStatus < 3 && if (appVisible) demanded == phase else !powerSave && thermalStatus < 2

internal object AutoScanBudget {
    val permit = Mutex()
    @Volatile var appVisible = false
    @Volatile var reviewHostActive = false
    @Volatile private var demand: Pair<Any, AutoScanPhase>? = null
    @Synchronized fun enter(phase: AutoScanPhase): Any = Any().also { demand = it to phase }
    @Synchronized fun leave(token: Any) {
        if (demand?.first === token) demand = null
    }
    fun reviewing(phase: AutoScanPhase): Boolean = reviewHostActive && demand?.second == phase
    fun allows(phase: AutoScanPhase, powerSave: Boolean, thermalStatus: Int = 0) =
        scanAllowed(phase, appVisible, if (reviewHostActive) demand?.second else null, powerSave, thermalStatus)
}

internal fun scanWorkName(phase: AutoScanPhase): String =
    if (phase == AutoScanPhase.Ai) "raya-auto-collections-ai" else "raya-auto-collections-smart"

internal data class AutoScanProgress(
    val phase: AutoScanPhase,
    val processed: Int,
    val total: Int,
    val skipped: Int = 0,
)

/** Initial inventory and completion are state transitions, not routine ticks. */
internal fun shouldPublishScanProgress(previous: AutoScanProgress?, elapsedMs: Long,
    next: AutoScanProgress): Boolean =
    previous == null || previous.total != next.total || elapsedMs >= 1_000L ||
        next.processed == next.total

/** Unknown or stale worker totals must not replace the visible inventory count. */
internal fun aiReviewProgress(worker: AutoScanProgress?, checked: Int, total: Int): AutoScanProgress? {
    if (total <= 0) return null
    val cached = checked.coerceIn(0, total)
    val current = worker?.takeIf { it.phase == AutoScanPhase.Ai && it.total == total }
    return AutoScanProgress(AutoScanPhase.Ai,
        maxOf(cached, current?.processed?.coerceIn(0, total) ?: 0), total)
}

internal object AutoCollectionsState {
    // Separate progress prevents one scan hiding or clearing the other.
    val progress = MutableStateFlow<AutoScanProgress?>(null)
    val aiProgress = MutableStateFlow<AutoScanProgress?>(null)
    val smartProgress = MutableStateFlow<AutoScanProgress?>(null)
    val aiStatus = MutableStateFlow(AutoScanStatus.Idle)
    val smartStatus = MutableStateFlow(AutoScanStatus.Idle)
    fun progressFor(phase: AutoScanPhase) = if (phase == AutoScanPhase.Ai) aiProgress else smartProgress
    fun statusFor(phase: AutoScanPhase) = if (phase == AutoScanPhase.Ai) aiStatus else smartStatus
    private val owners = mutableMapOf<AutoScanPhase, java.util.UUID>()
    @Synchronized fun start(phase: AutoScanPhase, id: java.util.UUID, status: AutoScanStatus = AutoScanStatus.Running) {
        owners[phase] = id
        statusFor(phase).value = status
    }
    @Synchronized fun update(phase: AutoScanPhase, id: java.util.UUID, status: AutoScanStatus) {
        if (owners[phase] == id) statusFor(phase).value = status
    }
    @Synchronized fun report(phase: AutoScanPhase, id: java.util.UUID, value: AutoScanProgress) {
        if (owners[phase] == id) setProgress(phase, value)
    }
    @Synchronized fun finish(phase: AutoScanPhase, id: java.util.UUID) {
        if (owners[phase] == id) {
            owners.remove(phase)
            setProgress(phase, null)
        }
    }
    @Synchronized fun reset(phase: AutoScanPhase) {
        owners.remove(phase)
        setProgress(phase, null)
        statusFor(phase).value = AutoScanStatus.Idle
    }
    private fun setProgress(phase: AutoScanPhase, value: AutoScanProgress?) {
        progressFor(phase).value = value
        progress.value = aiProgress.value ?: smartProgress.value
    }
    /** Jeda persisten: pemicu pasif tidak menghidupkan lagi sampai dilanjutkan. */
    val paused = MutableStateFlow(false)
    /** Naik tiap checkpoint Sumber AI agar kartu/sheet membaca cache segar. */
    val aiVersion = MutableStateFlow(0)
    /** Naik tiap checkpoint indeks smart (warna/buram/duplikat/EXIF). */
    val smartVersion = MutableStateFlow(0)
}

/** Retry must not start a worker if refreshing its cache failed. */
internal suspend fun resetScanCacheForRetry(phase: AutoScanPhase, reset: suspend () -> Unit): Boolean = try {
    reset()
    true
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: java.io.IOException) {
    AutoCollectionsState.statusFor(phase).value = AutoScanStatus.Failed
    false
} catch (_: SecurityException) {
    AutoCollectionsState.statusFor(phase).value = AutoScanStatus.Failed
    false
}

internal object AutoCollections {
    private fun markEnqueueFailed(only: AutoScanPhase?) {
        (only?.let(::listOf) ?: AutoScanPhase.entries).forEach { phase ->
            val state = AutoCollectionsState.statusFor(phase)
            if (state.value != AutoScanStatus.Running) state.value = AutoScanStatus.Failed
        }
    }

    private const val UNIQUE_WORK = "raya-auto-collections"
    private const val PERIODIC_WORK = "raya-auto-collections-periodic"
    internal const val KEY_ONLY = "only"
    internal const val KEY_EXPLICIT = "explicit"
    internal const val ACTION_PAUSE = "com.limaraya.raya.AUTO_COLLECTIONS_PAUSE"
    internal const val ACTION_RESUME = "com.limaraya.raya.AUTO_COLLECTIONS_RESUME"
    internal const val CHANNEL_ID = "raya-auto-collections-v2"
    internal const val NOTIFICATION_ID = 7101
    internal const val DONE_NOTIFICATION_ID = 7102
    internal const val PAUSED_NOTIFICATION_ID = 7103
    internal val progressTagPrefix = "scan-progress-${java.util.UUID.randomUUID()}-"

    fun cleanInterruptedScanNotices(context: Context) {
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            for (record in manager.activeNotifications) {
                val tag = record.tag
                if (record.id in listOf(NOTIFICATION_ID, NOTIFICATION_ID + 10) &&
                    (record.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 &&
                    (tag == null || (tag.startsWith("scan-progress-") && !tag.startsWith(progressTagPrefix)))) {
                    manager.cancel(tag, record.id)
                }
            }
        }
    }
    private const val PAUSED_PREFS = "raya-auto-collections"
    private const val KEY_PAUSED = "paused"

    fun isPaused(context: Context): Boolean {
        val paused = runCatching {
            context.applicationContext
                .getSharedPreferences(PAUSED_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_PAUSED, false)
        }.getOrDefault(false)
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
        AutoScanPhase.entries.forEach { phase ->
            AutoCollectionsState.reset(phase)
        }
    }

    /**
     * Lanjutkan atas tindakan eksplisit pengguna: jeda dibersihkan lalu
     * pemindaian diantrekan. [initialDelaySeconds] dipakai dari Pengaturan
     * agar nilai saklar yang baru disimpan sempat terbaca worker.
     */
    fun resume(context: Context, only: AutoScanPhase? = null, initialDelaySeconds: Long = 0) {
        // Same contract as enqueue()/cancel(): a WorkManager init failure
        // after an update must not crash the notification receiver or the
        // settings toggle that asked to resume. The paused flag is still
        // cleared first, so the next passive trigger retries the enqueue.
        runCatching {
            setPaused(context, false)
            dismissPausedNotification(context)
            enqueueInternal(context, only, initialDelaySeconds, explicit = true, restartQueued = true)
        }.onFailure { markEnqueueFailed(only) }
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
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            runCatching { manager.deleteNotificationChannel("raya-auto-collections") }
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
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                    setSound(null, null)
                    enableVibration(false)
                })
        }
    }

    /** Notifikasi Dijeda dengan aksi Lanjutkan; bahasa mengikuti pilihan pengguna. */
    internal fun notifyPaused(context: Context) {
        if (!notificationGranted(context)) return
        ensureChannel(context)
        val openIntent = rayaNotificationOpenIntent(context, 7106, QuickDestination.Collections)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setRayaFlowerIcons(context)
            .rayaPrivate(context, CHANNEL_ID)
            .setContentTitle(t("Automatic grouping paused", "Pengelompokan otomatis dijeda"))
            .setContentText(t(
                "Automatic organizing will not run until you resume.",
                "Perapian otomatis tidak jalan sampai kamu melanjutkan."))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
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

    @Volatile private var lastThrottledEnqueueMs: Long = -15 * 60_000L

    /**
     * Pemicu pasif (aplikasi/tab dibuka) dibatasi 15 menit sekali agar
     * membuka tab Kamu berulang tidak memicu query MediaStore penuh
     * berulang di belakang layar. Pemicu eksplisit pengguna tidak dibatasi.
     */
    @Synchronized fun enqueueThrottled(context: Context) {
        // Pengindeksan latar tidak boleh menjatuhkan proses UI:
        // kegagalan init WorkManager sesudah update ditelan di sini.
        runCatching {
            if (isPaused(context)) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastThrottledEnqueueMs < 15 * 60_000) return
            lastThrottledEnqueueMs = now
            enqueue(context)
            schedulePeriodic(context)
        }
    }

    /** A screen-specific request is explicit; passive refreshes obey preferences. */
    fun enqueue(context: Context, only: AutoScanPhase? = null) {
        runCatching {
            if (isPaused(context)) return
            // Opening a review must not cancel an existing pending/backoff work request.
            enqueueInternal(context, only, 0, explicit = only != null)
        }.onFailure { markEnqueueFailed(only) }
    }

    private fun enqueueInternal(context: Context, only: AutoScanPhase?,
        initialDelaySeconds: Long, explicit: Boolean, restartQueued: Boolean = false) {
        val manager = WorkManager.getInstance(context.applicationContext)
        // Retire the old shared queue on upgrade. KEEP now deduplicates
        // each phase, rather than dropping Cleanup behind an AI scan.
        manager.cancelUniqueWork(UNIQUE_WORK)
        val phases = if (only == null) AutoScanPhase.entries else listOf(only)
        for (phase in phases) {
            val state = AutoCollectionsState.statusFor(phase)
            val running = state.value == AutoScanStatus.Running
            if (!running) state.value = AutoScanStatus.Queued
            val request = OneTimeWorkRequestBuilder<AutoCollectionsWorker>()
                .setInputData(workDataOf(KEY_ONLY to phase.name, KEY_EXPLICIT to explicit))
                .setInitialDelay(initialDelaySeconds, TimeUnit.SECONDS)
                .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(!explicit)
                    .setRequiresStorageNotLow(true).build())
                .build()
            manager.enqueueUniqueWork(scanWorkName(phase),
                if (restartQueued && !running) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request)
        }
    }

    fun cancel(context: Context) {
        runCatching { cancelInternal(context) }
    }

    private fun cancelInternal(context: Context) {
        val manager = WorkManager.getInstance(context.applicationContext)
        manager.cancelUniqueWork(UNIQUE_WORK)
        manager.cancelUniqueWork(PERIODIC_WORK)
        AutoScanPhase.entries.forEach { phase ->
            manager.cancelUniqueWork(scanWorkName(phase))
            AutoCollectionsState.reset(phase)
        }
    }

    /**
     * Jaring pengaman berkala: foto baru tetap terkelompok walau tab Kamu
     * tidak dibuka. Baterai tidak rendah agar tidak menggerus HP; pemicu
     * saat aplikasi/tab dibuka tetap jalan tanpa syarat baterai.
     */
    fun schedulePeriodic(context: Context) {
        runCatching { schedulePeriodicInternal(context) }
    }

    private fun schedulePeriodicInternal(context: Context) {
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
        RayaNotifications.channelEnabled(context, CHANNEL_ID)

    /**
     * Minta izin notifikasi dari konteks tindakan pengguna (tombol
     * tampilkan progres). Hasilnya tidak ditunggu: worker
     * tetap jalan, notifikasi muncul begitu izin diberikan.
     */
    fun requestNotificationPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                activity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7101)
        }
    }
}

/** Aksi Jeda/Lanjutkan dari notifikasi; eksplisit, tidak diekspor. */
class AutoCollectionsActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AutoCollections.ACTION_PAUSE && intent.action != AutoCollections.ACTION_RESUME) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Bahasa notifikasi mengikuti pilihan pengguna walau proses segar.
                runCatching {
                    withTimeoutOrNull(2_000L) { PrefsStore(appContext).prefs.first() }
                        ?.let { I18n.mode = it.settings.language }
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

    private val phase: AutoScanPhase? get() = inputData.getString(AutoCollections.KEY_ONLY)
        ?.let { name -> AutoScanPhase.entries.firstOrNull { it.name == name } }
    private var progressNoticeShown = false
    private var noticeRequested = false
    private val progressTag get() = AutoCollections.progressTagPrefix + id
    private var lastNotificationMs = 0L
    private var sliceStartedMs = 0L
    private var lastProgressMs = 0L
    private var lastProgress: AutoScanProgress? = null
    private var lastPowerCheckMs = -1_000L
    private var powerSave = false
    private var thermalStatus = 0
    private var backgroundScanRequested = false
    private var permitAcquired = false

    override suspend fun doWork(): Result {
        val context = applicationContext
        val only = phase
        val explicit = inputData.getBoolean(AutoCollections.KEY_EXPLICIT, false)
        noticeRequested = explicit
        only?.let { AutoCollectionsState.start(it, id, AutoScanStatus.Queued) }
        return try {
            val prefs = PrefsStore(context).prefs.first()
            I18n.mode = prefs.settings.language
            backgroundScanRequested = explicit || prefs.settings.autoCollectionsEnabled
            if (AutoCollections.isPaused(context) ||
                (!backgroundScanRequested && (only == null || !AutoScanBudget.reviewing(only)))) {
                only?.let { AutoCollectionsState.update(it, id, AutoScanStatus.Idle) }
                return Result.success()
            }
            // Existing periodic work is a dispatcher, not a concurrent
            // third scanner. It shares the same phase-specific unique jobs.
            if (only == null) {
                AutoCollections.enqueue(context)
                return Result.success()
            }
            // Avoid even a MediaStore query while browsing. The separate
            // durable phase names still preserve each request across process death.
            if (!canContinue(only) || !AutoScanBudget.permit.tryLock()) {
                return Result.retry()
            }
            permitAcquired = true
            if (!canContinue(only)) return Result.retry()
            AutoCollectionsState.update(only, id, AutoScanStatus.Running)
            sliceStartedMs = SystemClock.elapsedRealtime()
            publish(AutoScanProgress(only, 0, 0))
            val library = MediaRepository.loadScanLibrary(context)
            if (library.loadFailed) {
                val retry = runAttemptCount < 3
                AutoCollectionsState.update(only, id,
                    if (retry) AutoScanStatus.Queued else AutoScanStatus.Failed)
                return if (retry) Result.retry() else Result.failure()
            }
            if (!canContinue(only)) {
                AutoCollectionsState.update(only, id, AutoScanStatus.Queued)
                return Result.retry()
            }
            val visible = library.items.visibleLibrary(prefs.hiddenBuckets, prefs.archived)
            val result = if (only == AutoScanPhase.Ai) scanAi(context, visible) else scanSmart(context, visible)
            AutoCollectionsState.update(only, id,
                if (result.more) AutoScanStatus.Queued else AutoScanStatus.Complete)
            if (!result.more && result.didWork && progressNoticeShown) runCatching { notifyDone(context, only) }
            if (result.more) Result.retry() else Result.success()
        } catch (_: ScanWorkDeferredException) {
            only?.let { AutoCollectionsState.update(it, id, AutoScanStatus.Queued) }
            Result.retry()
        } catch (e: CancellationException) {
            only?.let {
                AutoCollectionsState.update(it, id,
                    if (AutoCollections.isPaused(context)) AutoScanStatus.Idle else AutoScanStatus.Queued)
            }
            throw e
        } catch (_: Exception) {
            only?.let { AutoCollectionsState.update(it, id, AutoScanStatus.Failed) }
            Result.failure()
        } finally {
            if (progressNoticeShown && only != null) {
                runCatching {
                    context.getSystemService(NotificationManager::class.java)
                        ?.cancel(progressTag, notificationId(only))
                }
            }
            only?.let { AutoCollectionsState.finish(it, id) }
            if (permitAcquired) AutoScanBudget.permit.unlock()
        }
    }

    private data class ScanResult(val didWork: Boolean, val more: Boolean = false)

    // Ordinary, checkpointed work stays well below WorkManager's ten-minute
    // window; automatic scans must not create a foreground service.
    private fun sliceExpired() = SystemClock.elapsedRealtime() - sliceStartedMs >= 240_000L

    private fun canContinue(phase: AutoScanPhase): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPowerCheckMs >= 1_000L) {
            val power = applicationContext.getSystemService(PowerManager::class.java)
            powerSave = power?.isPowerSaveMode == true
            thermalStatus = if (Build.VERSION.SDK_INT >= 29) power?.currentThermalStatus ?: 0 else 0
            lastPowerCheckMs = now
        }
        return !AutoCollectionsState.paused.value &&
            (backgroundScanRequested || AutoScanBudget.reviewing(phase)) &&
            AutoScanBudget.allows(phase, powerSave, thermalStatus)
    }

    private suspend fun pace(phase: AutoScanPhase, processed: Int) {
        // Yield CPU and storage bandwidth, especially during a requested
        // review in foreground. No busy polling of the UI thread.
        if (AutoScanBudget.appVisible) delay(if (powerSave || thermalStatus >= 2) 64L else 24L)
        else if (processed % 8 == 0) delay(12L)
        currentCoroutineContext().ensureActive()
        if (!canContinue(phase)) throw ScanWorkDeferredException()
    }

    private suspend fun publish(progress: AutoScanProgress) {
        val tick = SystemClock.elapsedRealtime()
        val totalChanged = lastProgress?.total != progress.total
        if (!shouldPublishScanProgress(lastProgress, tick - lastProgressMs, progress)) return
        lastProgress = progress
        lastProgressMs = tick
        AutoCollectionsState.report(progress.phase, id, progress)
        noticeRequested = noticeRequested || AutoScanBudget.reviewing(progress.phase)
        if (noticeRequested && tick - sliceStartedMs >= 3_000L &&
            (totalChanged || tick - lastNotificationMs >= 1_000L || progress.processed == progress.total)) {
            lastNotificationMs = tick
            runCatching {
                if (AutoCollections.notificationGranted(applicationContext)) {
                    applicationContext.getSystemService(NotificationManager::class.java)?.let { manager ->
                        manager.notify(progressTag, notificationId(progress.phase), progressNotification(progress))
                        progressNoticeShown = true
                    }
                }
            }
        }
        currentCoroutineContext().ensureActive()
        try {
            setProgress(workDataOf(
                "phase" to progress.phase.name,
                "processed" to progress.processed,
                "total" to progress.total,
            ))
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* the persistent cache is independent of UI progress */ }
    }

    private fun progressNotification(progress: AutoScanProgress): Notification {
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
        val openIntent = rayaNotificationOpenIntent(context, 7120 + progress.phase.ordinal, destination(progress.phase))
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setRayaFlowerIcons(context)
            .rayaPrivate(context, CHANNEL_ID)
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
    }

    private fun destination(phase: AutoScanPhase) =
        if (phase == AutoScanPhase.Ai) QuickDestination.Collections else QuickDestination.Tools

    private fun notificationId(phase: AutoScanPhase) =
        if (phase == AutoScanPhase.Ai) NOTIFICATION_ID else NOTIFICATION_ID + 10

    private fun notifyDone(context: Context, phase: AutoScanPhase) {
        if (!AutoCollections.notificationGranted(context)) return
        ensureChannel(context)
        val openIntent = rayaNotificationOpenIntent(context, 7120 + phase.ordinal, destination(phase))
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setRayaFlowerIcons(context)
            .rayaPrivate(context, CHANNEL_ID)
            .setTimeoutAfter(12 * 60 * 60_000L)
            .setContentTitle(if (phase == AutoScanPhase.Ai)
                t("AI scan finished", "Pindai Sumber AI selesai")
                else t("Cleanup scan finished", "Pindai Bersih-bersih selesai"))
            .setContentText(t("Review the results in Raya.", "Lihat hasilnya di Raya."))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                ?.notify(if (phase == AutoScanPhase.Ai) DONE_NOTIFICATION_ID else DONE_NOTIFICATION_ID + 10, notification)
        }
    }

    private fun ensureChannel(context: Context) = AutoCollections.ensureChannel(context)

    // ---- Sumber AI -------------------------------------------------------

    private suspend fun scanAi(context: Context, visible: List<MediaItem>): ScanResult {
        val prepared = AiCollectionsCache.prepare(context, visible)
        val pending = prepared.sources.filter { it.revision !in prepared.cached }
        if (pending.isEmpty()) {
            AiCollectionsCache.flush(context)
            return ScanResult(false)
        }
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
        var lastCheckpointMs = SystemClock.elapsedRealtime()
        try {
            for (source in pending) {
                currentCoroutineContext().ensureActive()
                if (processed > total - pending.size && sliceExpired()) break
                pace(AutoScanPhase.Ai, processed)
                val label = try {
                    withTimeoutOrNull(30_000L) { readAiCollectionLabel(context, source.item) }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { null }
                // Gagal baca diingat per revisi agar otomatisnya berhenti;
                // file yang berubah revisinya akan dicoba lagi sendiri.
                if (source.cacheable) {
                    updates[source.revision] = label ?: ObservedAiLabel(null, unreadable = true)
                }
                processed++
                sinceCheckpoint++
                if (processed % 32 == 0 || processed == total || processed == total - pending.size + 1) {
                    publish(AutoScanProgress(AutoScanPhase.Ai, processed, total))
                }
                // Checkpoint lebih jarang: tiap checkpoint memicu bangun
                // ulang indeks kartu/sheet, jadi 256 membuat pustaka 100k
                // membayar ratusan pass O(n) untuk satu pemindaian.
                if (sinceCheckpoint >= 1_024 || SystemClock.elapsedRealtime() - lastCheckpointMs >= 30_000L) {
                    checkpoint()
                    sinceCheckpoint = 0
                    lastCheckpointMs = SystemClock.elapsedRealtime()
                }
            }
        } finally {
            checkpoint()
            // save() menulis berkas berkala; akhir pemindaian wajib flush
            // agar label terakhir tidak hilang saat proses mati.
            withContext(NonCancellable) { AiCollectionsCache.flush(context) }
        }
        AutoCollectionsState.aiVersion.value++
        return ScanResult(processed > total - pending.size, processed < total)
    }

    // ---- Indeks smart: warna, buram, mirip, duplikat, EXIF --------------

    private suspend fun scanSmart(context: Context, visible: List<MediaItem>): ScanResult {
        val prepared = SmartInsightsCache.prepare(context, visible)
        val candidates = exactCandidates(visible)
        val pending = prepared.sources.filter { source ->
            val row = prepared.cached[source.revision]
            needsSmartScan(source.item.isVideo, source.item.key in candidates, row)
        }
        if (pending.isEmpty()) {
            SmartInsightsCache.flush(context)
            return ScanResult(false)
        }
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
        var lastCheckpointMs = SystemClock.elapsedRealtime()
        try {
            for (source in pending) {
                currentCoroutineContext().ensureActive()
                if (processed > total - pending.size && sliceExpired()) break
                pace(AutoScanPhase.Smart, processed)
                val existing = prepared.cached[source.revision]
                var row = if (existing == null ||
                    (!source.item.isVideo && existing.dHash == null && !existing.visualAttempted)) {
                    (withTimeoutOrNull(30_000L) { readSmartInsight(context, source.item) }
                        ?: SmartInsight(unreadable = true)).copy(
                        visualAttempted = true,
                        exactHash = existing?.exactHash,
                        exactHashAttempted = existing?.exactHashAttempted ?: false,
                    )
                } else existing
                if (source.item.key in candidates && row.exactHash == null && !row.exactHashAttempted) {
                    val hash = withTimeoutOrNull(90_000L) {
                        exactFileHash(context, source.item) { canContinue(AutoScanPhase.Smart) }
                    }
                    row = row.copy(exactHash = hash, exactHashAttempted = true)
                }
                if (source.cacheable) updates[source.revision] = row
                processed++; sinceCheckpoint++
                if (processed % 32 == 0 || processed == total || processed == total - pending.size + 1) {
                    publish(AutoScanProgress(AutoScanPhase.Smart, processed, total))
                }
                if (sinceCheckpoint >= 1_024 || SystemClock.elapsedRealtime() - lastCheckpointMs >= 30_000L) {
                    checkpoint()
                    sinceCheckpoint = 0
                    lastCheckpointMs = SystemClock.elapsedRealtime()
                }
            }
        } finally {
            checkpoint()
            withContext(NonCancellable) { SmartInsightsCache.flush(context) }
        }
        AutoCollectionsState.smartVersion.value++
        return ScanResult(processed > total - pending.size, processed < total)
    }

    private companion object {
        const val CHANNEL_ID = AutoCollections.CHANNEL_ID
        const val NOTIFICATION_ID = AutoCollections.NOTIFICATION_ID
        const val DONE_NOTIFICATION_ID = AutoCollections.DONE_NOTIFICATION_ID
    }
}
