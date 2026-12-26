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
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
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
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.android.gms.common.api.OptionalModuleApi
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.android.gms.litert.LiteRt
import com.google.mlkit.common.MlKit
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.limaraya.raya.MainActivity
import com.limaraya.raya.R
import com.limaraya.raya.data.AiCollectionsCache
import com.limaraya.raya.data.FaceRecord
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaAccess
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MediaRepository
import com.limaraya.raya.data.ObservedAiLabel
import com.limaraya.raya.data.PeopleModuleNotReadyException
import com.limaraya.raya.data.PeopleScanError
import com.limaraya.raya.data.PeopleScanStage
import com.limaraya.raya.data.PeopleState
import com.limaraya.raya.data.PeopleStore
import com.limaraya.raya.data.PersonMeta
import com.limaraya.raya.data.PrefsStore
import com.limaraya.raya.data.clusterFaces
import com.limaraya.raya.data.formatPeopleScanDiagnostic
import com.limaraya.raya.data.l2Normalize
import com.limaraya.raya.data.peopleIsScanned
import com.limaraya.raya.data.peopleScanErrorKind
import com.limaraya.raya.data.peopleScanFailureIsSystemic
import com.limaraya.raya.data.peopleScannedToken
import com.limaraya.raya.data.readAiCollectionLabel
import com.limaraya.raya.data.resolveMediaAccess
import com.limaraya.raya.data.t
import com.limaraya.raya.data.autoCollectionsShouldRun
import com.limaraya.raya.data.visibleLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pengelompokan otomatis Orang + Sumber AI di belakang layar.
 *
 * Keputusan Bobby 26 Des 2026: pengelompokan tidak manual lagi. Sekali
 * Orang diaktifkan (opt-in wajah tetap sekali di awal, itu persetujuan
 * privasi, bukan pekerjaan manual), pemindaian jalan sendiri sebagai
 * foreground worker: sheet boleh ditutup, aplikasi boleh ditinggal,
 * progres + tombol jeda tetap muncul di bilah notifikasi. Sumber AI
 * otomatis tanpa opt-in karena hanya membaca metadata lokal.
 *
 * Kritik yang dijawab desain ini:
 * - Scan lama nempel ke komposisi sheet; sheet ditutup = scan mati,
 *   padahal copy-nya bilang boleh ditutup. Sekarang worker yang pegang.
 * - File gagal baca / foto rusak diingat per revisi, jadi pemindaian
 *   otomatis berhenti, tidak mengulang file yang sama selamanya.
 * - Foto yang diedit dipindai ulang (token revisi), foto terhapus
 *   dibersihkan dari data wajah hanya saat akses media penuh.
 * - Satu antrean unik: Orang dan Sumber AI tidak pernah jalan bareng
 *   berebut CPU/IO dengan galeri.
 */
internal enum class AutoScanPhase { People, Ai }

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
    /** Naik tiap checkpoint Orang tersimpan; sheet memuat ulang dari sini. */
    val peopleVersion = MutableStateFlow(0)
    val aiVersion = MutableStateFlow(0)
    val peopleError = MutableStateFlow<String?>(null)
    val peopleDiagnostic = MutableStateFlow<String?>(null)
    /**
     * Generasi data wajah: hapus data menaikkan generasi, worker yang
     * sedang jalan melihatnya berubah dan berhenti sebelum menyimpan,
     * jadi data yang baru dihapus tidak dibangkitkan checkpoint lama.
     */
    @Volatile var peopleGeneration: Int = 0
}

internal object AutoCollections {
    private const val UNIQUE_WORK = "raya-auto-collections"
    private const val PERIODIC_WORK = "raya-auto-collections-periodic"
    internal const val KEY_FORCE_PEOPLE = "force_people"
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
                        "Progress while Raya groups people and AI sources on this device",
                        "Progres saat Raya mengelompokkan Orang dan Sumber AI di perangkat ini")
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
            .setSmallIcon(R.drawable.ic_raya_sparkle_light)
            .setContentTitle(t("Automatic grouping paused", "Pengelompokan otomatis dijeda"))
            .setContentText(t(
                "People and AI sources will not be grouped until you resume.",
                "Orang dan Sumber AI tidak dikelompokkan sampai kamu melanjutkan."))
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

    /** Pindai ulang Orang dari nol atas permintaan eksplisit pengguna. */
    fun enqueueForcePeople(context: Context) {
        setPaused(context, false)
        dismissPausedNotification(context)
        val request = OneTimeWorkRequestBuilder<AutoCollectionsWorker>()
            .setInputData(workDataOf(
                KEY_FORCE_PEOPLE to true,
                KEY_ONLY to AutoScanPhase.People.name,
            ))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.REPLACE, request)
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
     * Minta izin notifikasi dari konteks tindakan pengguna (mengaktifkan
     * Orang / tombol tampilkan progres). Hasilnya tidak ditunggu: worker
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
        foregroundInfo(AutoScanProgress(AutoScanPhase.People, 0, 0))

    override suspend fun doWork(): Result {
        val context = applicationContext
        val only = inputData.getString(AutoCollections.KEY_ONLY)
            ?.let { name -> AutoScanPhase.entries.firstOrNull { it.name == name } }
        val forcePeople = inputData.getBoolean(AutoCollections.KEY_FORCE_PEOPLE, false)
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
            if (only != AutoScanPhase.Ai) {
                didWork = scanPeople(context, visible, forcePeople) || didWork
            }
            if (only != AutoScanPhase.People) {
                didWork = scanAi(context, visible) || didWork
            }
            if (didWork) notifyDone(context)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Modul Play services belum siap: coba lagi dengan backoff,
            // jangan menyerah permanen dan jangan berputar tanpa jeda.
            if (peopleScanErrorKind(e) == PeopleScanError.ModuleUnavailable &&
                runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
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
        val title = when (progress.phase) {
            AutoScanPhase.People -> t("Grouping people…", "Mengelompokkan orang…")
            AutoScanPhase.Ai -> t("Grouping AI sources…", "Mengelompokkan Sumber AI…")
        }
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
            .setSmallIcon(R.drawable.ic_raya_sparkle_light)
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
            .setSmallIcon(R.drawable.ic_raya_sparkle_light)
            .setContentTitle(t("Collections are up to date", "Koleksi sudah mutakhir"))
            .setContentText(t(
                "People and AI sources were grouped on this device.",
                "Orang dan Sumber AI sudah dikelompokkan di perangkat ini."))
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
                if (sinceCheckpoint >= 256) {
                    checkpoint()
                    sinceCheckpoint = 0
                }
            }
        } finally {
            checkpoint()
        }
        AutoCollectionsState.aiVersion.value++
        return true
    }

    // ---- Orang -----------------------------------------------------------

    private suspend fun scanPeople(
        context: Context,
        visible: List<MediaItem>,
        force: Boolean,
    ): Boolean {
        val store = PeopleStore(context)
        val generation = AutoCollectionsState.peopleGeneration
        var working = withContext(Dispatchers.IO) { store.load() }
        if (!working.optedIn) return false
        val photos = visible.filter { !it.isVideo && !it.trashed }
        val photoKeys = photos.mapTo(HashSet()) { it.key }
        // Migrasi token lama + bersihkan foto terhapus hanya saat akses
        // penuh; akses terbatas tidak boleh menghapus data foto lain.
        val fullAccess = resolveMediaAccess(
            apiLevel = Build.VERSION.SDK_INT,
            legacyStorage = granted(context, Manifest.permission.READ_EXTERNAL_STORAGE),
            photos = granted(context, Manifest.permission.READ_MEDIA_IMAGES),
            videos = granted(context, Manifest.permission.READ_MEDIA_VIDEO),
            selected = Build.VERSION.SDK_INT >= 34 &&
                granted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
        ) == MediaAccess.Full
        val tokenByKey = photos.associate { it.key to peopleScannedToken(it) }
        val currentTokens = tokenByKey.values.toHashSet()
        val migrated = working.scannedKeys.mapTo(HashSet()) { entry ->
            tokenByKey[entry] ?: entry
        }
        working = working.copy(
            scannedKeys = if (fullAccess) {
                migrated.filterTo(HashSet()) { it in currentTokens }
            } else migrated,
            faces = if (fullAccess) {
                working.faces.filter { it.itemKey in photoKeys }
            } else working.faces,
        )
        if (force) {
            working = working.copy(
                scannedKeys = working.scannedKeys.filterTo(HashSet()) {
                    it !in currentTokens
                },
                faces = working.faces.filter { it.itemKey !in photoKeys },
            )
        }
        val pending = photos.filter { !peopleIsScanned(it, working.scannedKeys) }
        if (pending.isEmpty()) {
            savePeople(context, store, working, generation)
            return false
        }

        var stage = PeopleScanStage.Unknown
        var processed = 0
        var skipped = 0
        try {
            publish(AutoScanProgress(AutoScanPhase.People, 0, pending.size))
            stage = PeopleScanStage.ModelHash
            val modelHash = withContext(Dispatchers.IO) {
                val digest = MessageDigest.getInstance("SHA-256")
                context.assets.open(PEOPLE_MODEL_ASSET).use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                    }
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
            require(modelHash == PEOPLE_MODEL_SHA256) { "Face model hash mismatch" }

            // Inisialisasi ML Kit tidak ditelan lagi: kegagalan di sini
            // adalah akar diagnostik 26 Des 2026 dan harus terlihat
            // sebagai tahapnya sendiri, bukan menyamar jadi ModelHash.
            stage = PeopleScanStage.MlKitInit
            try {
                MlKit.initialize(context.applicationContext)
            } catch (e: IllegalStateException) {
                if ("already" !in e.message.orEmpty().lowercase()) throw e
            }
            stage = PeopleScanStage.DetectorCreate
            val detector = FaceDetection.getClient(
                FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .build())
            try {
                stage = PeopleScanStage.ModuleInstall
                awaitPeopleModulesReady(context, detector)
                stage = PeopleScanStage.LiteRtInit
                val env: Environment? = LiteRt.initialize(context).await()
                requireNotNull(env) { "LiteRT module unavailable" }
                stage = PeopleScanStage.ModelOpen
                val model = CompiledModel.create(
                    context.assets, PEOPLE_MODEL_ASSET,
                    CompiledModel.Options(Accelerator.CPU), env)
                val inputs = model.createInputBuffers()
                val outputs = model.createOutputBuffers()
                require(inputs.size >= 2 && outputs.isNotEmpty()) {
                    "Face model buffers unavailable"
                }
                try {
                    for (item in pending) {
                        currentCoroutineContext().ensureActive()
                        if (generation != AutoCollectionsState.peopleGeneration) {
                            throw CancellationException("face data deleted")
                        }
                        stage = PeopleScanStage.Detect
                        val faces = try {
                            withContext(Dispatchers.Default) {
                                val bitmap = decodeForFaces(context, item)
                                    ?: return@withContext emptyList()
                                try {
                                    val detected = detector.process(
                                        InputImage.fromBitmap(bitmap, 0)).await()
                                    detected.mapNotNull { face ->
                                        val box = face.boundingBox
                                        val padX = (box.width() * 0.3f).toInt()
                                        val padY = (box.height() * 0.3f).toInt()
                                        val left = (box.left - padX)
                                            .coerceIn(0, bitmap.width - 1)
                                        val top = (box.top - padY)
                                            .coerceIn(0, bitmap.height - 1)
                                        val right = (box.right + padX)
                                            .coerceIn(left + 1, bitmap.width)
                                        val bottom = (box.bottom + padY)
                                            .coerceIn(top + 1, bitmap.height)
                                        if (right - left < 24 || bottom - top < 24) {
                                            return@mapNotNull null
                                        }
                                        val tensor = faceTensor(
                                            bitmap, left, top, right, bottom)
                                        inputs[0].writeFloat(tensor)
                                        inputs[1].writeFloat(tensor)
                                        model.run(inputs, outputs)
                                        val raw = outputs[0].readFloat()
                                        require(raw.size >= 128) {
                                            "Face model output too small"
                                        }
                                        FaceRecord(
                                            itemKey = item.key,
                                            left = left.toFloat() / bitmap.width,
                                            top = top.toFloat() / bitmap.height,
                                            right = right.toFloat() / bitmap.width,
                                            bottom = bottom.toFloat() / bitmap.height,
                                            embedding = l2Normalize(raw.copyOf(128)),
                                        )
                                    }
                                } finally {
                                    bitmap.recycle()
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (peopleScanFailureIsSystemic(e)) throw e
                            // Satu foto rusak dilewati DAN ditandai selesai
                            // untuk revisi ini; kalau tidak, pemindaian
                            // otomatis mengulang foto yang sama selamanya.
                            skipped++
                            emptyList()
                        }
                        working = working.copy(
                            scannedKeys = working.scannedKeys +
                                peopleScannedToken(item) - item.key,
                            faces = working.faces.filter { it.itemKey != item.key } + faces,
                        )
                        processed++
                        if (processed % 5 == 0 || processed == pending.size) {
                            publish(AutoScanProgress(
                                AutoScanPhase.People, processed, pending.size, skipped))
                        }
                        if (processed % 25 == 0) {
                            working = withCentroids(working)
                            savePeople(context, store, working, generation)
                        }
                    }
                    working = withCentroids(working)
                    stage = PeopleScanStage.Save
                    savePeople(context, store, working, generation)
                } finally {
                    inputs.forEach { runCatching { it.close() } }
                    outputs.forEach { runCatching { it.close() } }
                    runCatching { model.close() }
                    runCatching { env.close() }
                }
            } finally {
                detector.close()
            }
            AutoCollectionsState.peopleError.value = null
            AutoCollectionsState.peopleDiagnostic.value = null
            return true
        } catch (e: CancellationException) {
            // Jeda dari notifikasi/sheet: checkpoint terakhir sudah
            // tersimpan, lanjut otomatis pada pemicu berikutnya.
            runCatching {
                withContext(NonCancellable) {
                    savePeople(context, store, withCentroids(working), generation)
                }
            }
            throw e
        } catch (e: Exception) {
            recordPeopleFailure(context, stage, e, processed, pending.size, skipped)
            throw e
        }
    }

    private fun withCentroids(state: PeopleState): PeopleState {
        val clustered = clusterFaces(state.faces, state.peopleMeta)
        val meta = state.peopleMeta.toMutableMap()
        clustered.forEach { group ->
            meta[group.id] = (meta[group.id] ?: PersonMeta()).copy(centroid = group.centroid)
        }
        return state.copy(peopleMeta = meta)
    }

    private suspend fun savePeople(
        context: Context,
        store: PeopleStore,
        state: PeopleState,
        generation: Int,
    ) {
        if (generation != AutoCollectionsState.peopleGeneration) return
        withContext(Dispatchers.IO) { store.save(state) }
        AutoCollectionsState.peopleVersion.value++
    }

    private suspend fun recordPeopleFailure(
        context: Context,
        stage: PeopleScanStage,
        error: Exception,
        processed: Int,
        total: Int,
        skipped: Int,
    ) {
        val version = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "${info.versionName} (${info.longVersionCode})"
        }.getOrDefault("?")
        val diagnostic = formatPeopleScanDiagnostic(
            timeIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ROOT).format(Date()),
            appVersion = version,
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            stage = stage,
            error = error,
            processed = processed,
            total = total,
            skipped = skipped,
        )
        AutoCollectionsState.peopleDiagnostic.value = diagnostic
        AutoCollectionsState.peopleError.value = when (peopleScanErrorKind(error)) {
            PeopleScanError.ModuleUnavailable -> t(
                "The face module from Google Play services is not ready yet. " +
                    "Raya will try again automatically; keep the phone online for a moment.",
                "Modul wajah dari Google Play services belum siap. " +
                    "Raya akan mencoba lagi otomatis; biarkan HP online sebentar.")
            PeopleScanError.ModelInvalid -> t(
                "The built-in face model could not be opened. Update Raya, then try again.",
                "Model wajah bawaan tidak bisa dibuka. Perbarui Raya, lalu coba lagi.")
            PeopleScanError.Network -> t(
                "Network trouble stopped the scan. Raya will try again automatically.",
                "Gangguan jaringan menghentikan pemindaian. Raya akan mencoba lagi otomatis.")
            PeopleScanError.Permission -> t(
                "Raya could not read some photos. Check the photo permission, then try again.",
                "Raya tidak bisa membaca sebagian foto. Cek izin foto, lalu coba lagi.")
            PeopleScanError.Unknown -> t(
                "Face scan stopped. Your photos are unchanged; Raya will try again automatically.",
                "Pemindaian wajah berhenti. Foto kamu tidak berubah; Raya akan mencoba lagi otomatis.")
        }
        withContext(Dispatchers.IO) {
            runCatching {
                context.noBackupFilesDir.resolve("people-scan-diagnostic.txt")
                    .writeText(diagnostic)
            }
        }
    }

    private fun granted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED

    private companion object {
        const val CHANNEL_ID = AutoCollections.CHANNEL_ID
        const val NOTIFICATION_ID = AutoCollections.NOTIFICATION_ID
        const val DONE_NOTIFICATION_ID = AutoCollections.DONE_NOTIFICATION_ID
    }
}

/**
 * Tunggu modul Play services benar-benar terpasang sebelum scan.
 * installModules() selesai saat permintaan dimulai, bukan saat modul
 * terpasang; kedua modul (deteksi wajah + LiteRT) diminta bersama,
 * ditunggu sampai STATE_COMPLETED, lalu dicek ulang ketersediaannya.
 */
private suspend fun awaitPeopleModulesReady(context: Context, detector: OptionalModuleApi) {
    val client = ModuleInstall.getClient(context)
    val apis = arrayOf(detector, LiteRt.getCompiledModelClient(context))
    suspend fun available(): Boolean = runCatching {
        client.areModulesAvailable(*apis).await().areModulesAvailable()
    }.getOrDefault(false)
    if (available()) return
    val installed = withTimeoutOrNull(180_000) {
        suspendCancellableCoroutine { continuation ->
            val listener = InstallStatusListener { update ->
                if (!continuation.isActive) return@InstallStatusListener
                when (update.installState) {
                    ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED ->
                        continuation.resume(true)
                    ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                    ModuleInstallStatusUpdate.InstallState.STATE_CANCELED ->
                        continuation.resume(false)
                    else -> Unit
                }
            }
            val request = ModuleInstallRequest.newBuilder()
                .apply { apis.forEach { addApi(it) } }
                .setListener(listener)
                .build()
            client.installModules(request)
                .addOnSuccessListener { response ->
                    if (response.areModulesAlreadyInstalled() && continuation.isActive) {
                        continuation.resume(true)
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
            continuation.invokeOnCancellation {
                runCatching { client.unregisterListener(listener) }
            }
        }
    }
    if (installed != true || !available()) {
        throw PeopleModuleNotReadyException(
            "Play services face/LiteRT modules not ready (install result: $installed)")
    }
}

private fun decodeForFaces(context: Context, item: MediaItem): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
    val bitmap = resolver.openInputStream(item.uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val orientation = runCatching {
        resolver.openInputStream(item.uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    if (orientation == ExifInterface.ORIENTATION_NORMAL ||
        orientation == ExifInterface.ORIENTATION_UNDEFINED) return bitmap
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
            else -> Unit
        }
    }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
}

private fun faceTensor(bitmap: Bitmap, left: Int, top: Int, right: Int, bottom: Int): FloatArray {
    val size = 112
    val crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
    val scaled = Bitmap.createScaledBitmap(crop, size, size, true)
    val pixels = IntArray(size * size)
    scaled.getPixels(pixels, 0, size, 0, 0, size, size)
    if (scaled !== crop) scaled.recycle()
    crop.recycle()
    // NCHW float 0..1 sesuai metadata model Qualcomm.
    val out = FloatArray(3 * size * size)
    for (i in pixels.indices) {
        val p = pixels[i]
        out[i] = ((p shr 16) and 0xFF) / 255f
        out[size * size + i] = ((p shr 8) and 0xFF) / 255f
        out[2 * size * size + i] = (p and 0xFF) / 255f
    }
    return out
}
