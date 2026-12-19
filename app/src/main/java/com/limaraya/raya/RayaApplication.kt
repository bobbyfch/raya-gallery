package com.limaraya.raya

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import coil3.gif.AnimatedImageDecoder
import okio.Path.Companion.toOkioPath

/**
 * Coil 3 lokal saja: decoder frame video + cache di perangkat.
 * Coil tanpa artifact network; jaringan hanya untuk updater.
 */
class RayaApplication : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        // Drop only the app-private copy from the withdrawn Nightly. Never touch Downloads.
        val legacyDetector = filesDir.resolve("sensitive-v3-320n.onnx")
        if (legacyDetector.isFile) legacyDetector.delete()
        deleteSharedPreferences("sensitive_previews")
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
                // GIF/WebP animated autoplay+loop (API 28+ ImageDecoder).
                add(AnimatedImageDecoder.Factory())
            }
            .memoryCache {
                // Cache yang benar-benar bekerja untuk media lokal: bitmap
                // thumbnail ter-decode. 25% heap cukup untuk ratusan sel
                // grid tanpa menekan viewer/video.
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                // Batas dari pengaturan (thumbCacheLimitMb) dihormati di
                // sini. Catatan jujur: untuk URI lokal Coil pada dasarnya
                // tidak menulis salinan sumber ke disk cache (sumbernya
                // sudah di disk), jadi batas ini nyaris tidak berpengaruh
                // pada gallery lokal — yang menentukan rasa cepat adalah
                // cache memori + ukuran decode thumbnail.
                val limitMb = getSharedPreferences("raya_cache", MODE_PRIVATE)
                    .getInt("thumb_cache_limit_mb", 256)
                    .coerceIn(32, 2048)
                DiskCache.Builder()
                    .directory(cacheDir.resolve("thumbs").toOkioPath())
                    .maxSizeBytes(limitMb.toLong() * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
