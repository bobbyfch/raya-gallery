package com.limaraya.raya

import android.app.Application
import android.app.ActivityManager
import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.limaraya.raya.feature.collections.AutoScanBudget
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import coil3.gif.AnimatedImageDecoder
import okio.Path.Companion.toOkioPath
import com.limaraya.raya.data.pruneTemporaryGalleryCache
import com.limaraya.raya.data.RawPreviewFetcher
import com.limaraya.raya.data.RawPreviewKeyer
import com.limaraya.raya.data.FilmStockLuts
import com.limaraya.raya.data.ImportedLuts
import com.limaraya.raya.data.VaultStore
import com.limaraya.raya.feature.shortcuts.RayaQuickLinks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Coil 3 lokal saja: decoder frame video + cache di perangkat.
 * Coil tanpa artifact network; jaringan hanya untuk updater.
 */
class RayaApplication : Application(), SingletonImageLoader.Factory,
    androidx.work.Configuration.Provider {
    // WorkManager auto-init dimatikan di manifest; ia bangun on-demand
    // dari sini saat pengelompokan Sumber AI pertama kali diantrekan.
    override val workManagerConfiguration: androidx.work.Configuration
        get() = androidx.work.Configuration.Builder().build()
    override fun onCreate() {
        super.onCreate()
        installScanVisibilityGate()
        // Paling awal: crash sesudah ini tercatat lokal untuk dibaca
        // pengguna dari Pengaturan, tanpa pengiriman jaringan.
        com.limaraya.raya.data.CrashRecorder.install(this)
        runCatching {
            com.limaraya.raya.ui.components.RayaLauncherIcon.ensureLauncherEntry(this)
            com.limaraya.raya.ui.components.RayaLauncherIcon.migrateRetiredWhiteIcon(this)
        }
        // Remove abandoned plaintext from a prior process before any new
        // Vault viewer can start. No user media or encrypted originals touched.
        VaultStore.clearAbandonedTemp(this)
        runCatching { ImportedLuts.install(filesDir.resolve("film-cubes")) }
        FilmStockLuts.install { path -> assets.open(path).use { it.readBytes() } }
        CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob()).launch {
            // Retired app-private model/preferences are never read by the new
            // gallery. Remove them off the startup thread; Vault cleanup above
            // must remain synchronous before any private media can open.
            runCatching {
                val legacyDetector = filesDir.resolve("sensitive-v3-320n.onnx")
                if (legacyDetector.isFile) legacyDetector.delete()
                deleteSharedPreferences("sensitive_previews")
                // Fitur pengelompokan wajah dihapus: data wajah lama
                // dibersihkan, tidak dibaca lagi oleh versi ini.
                noBackupFilesDir.listFiles()?.forEach { file ->
                    if (file.name.startsWith("people-faces.bin") ||
                        file.name == "people-scan-diagnostic.txt") file.delete()
                }
            }
            runCatching { pruneTemporaryGalleryCache(cacheDir) }
            runCatching { com.limaraya.raya.data.RayaNotifications.cleanInterruptedFileNotices(this@RayaApplication) }
            runCatching { com.limaraya.raya.feature.collections.AutoCollections.cleanInterruptedScanNotices(this@RayaApplication) }
            RayaQuickLinks.publish(this@RayaApplication)
        }
    }

    // All visible app activities (including widget setup) take precedence
    // over indexing. Leave a short grace period for activity transitions.
    private fun installScanVisibilityGate() {
        val visible = mutableSetOf<Activity>()
        val handler = Handler(Looper.getMainLooper())
        val idle = Runnable { if (visible.isEmpty()) AutoScanBudget.appVisible = false }
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                handler.removeCallbacks(idle)
                visible.add(activity)
                AutoScanBudget.appVisible = true
            }
            override fun onActivityStopped(activity: Activity) {
                visible.remove(activity)
                if (visible.isEmpty()) {
                    handler.removeCallbacks(idle)
                    handler.postDelayed(idle, 750L)
                }
            }
            override fun onActivityCreated(activity: Activity, state: Bundle?) {
                handler.removeCallbacks(idle)
                AutoScanBudget.appVisible = true
            }
            override fun onActivityResumed(activity: Activity) {
                if (activity is MainActivity) AutoScanBudget.reviewHostActive = true
            }
            override fun onActivityPaused(activity: Activity) {
                if (activity is MainActivity) AutoScanBudget.reviewHostActive = false
            }
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) {
                visible.remove(activity)
                if (visible.isEmpty()) {
                    handler.removeCallbacks(idle)
                    handler.postDelayed(idle, 750L)
                }
            }
        })
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val lowRam = getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
        return ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
                add(RawPreviewFetcher.Factory())
                add(RawPreviewKeyer())
                // GIF/WebP animated autoplay+loop (API 28+ ImageDecoder).
                add(AnimatedImageDecoder.Factory())
                // SVG vektor dirender AndroidSVG (tanpa script/eksternal).
                add(com.limaraya.raya.data.SvgDecoder.Factory())
            }
            .memoryCache {
                // Cache yang benar-benar bekerja untuk media lokal: bitmap
                // thumbnail ter-decode. Ponsel ber-RAM rendah memakai
                // jatah lebih kecil agar viewer/editor tetap punya ruang.
                MemoryCache.Builder()
                    .maxSizePercent(context, if (lowRam) 0.15 else 0.25)
                    .build()
            }
            .diskCache {
                // Batas dari pengaturan (thumbCacheLimitMb) dihormati di
                // sini. Catatan jujur: untuk URI lokal Coil pada dasarnya
                // tidak menulis salinan sumber ke disk cache (sumbernya
                // sudah di disk), jadi batas ini nyaris tidak berpengaruh
                // pada gallery lokal — yang menentukan rasa cepat adalah
                // cache memori + ukuran decode thumbnail.
                val limitMb = runCatching {
                    getSharedPreferences("raya_cache", MODE_PRIVATE)
                        .getInt("thumb_cache_limit_mb", 256)
                }.getOrDefault(256).coerceIn(32, 2048)
                DiskCache.Builder()
                    .directory(cacheDir.resolve("thumbs").toOkioPath())
                    .maxSizeBytes(limitMb.toLong() * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
