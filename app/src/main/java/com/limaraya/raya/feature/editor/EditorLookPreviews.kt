package com.limaraya.raya.feature.editor

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.LruCache
import com.limaraya.raya.data.FilmFilter
import com.limaraya.raya.data.SmartLookRecommendation
import com.limaraya.raya.data.lookPreviewAdjustments
import com.limaraya.raya.data.recommendSmartLooks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val THUMBNAIL_BUDGET = 2 * 1024 * 1024
private val thumbnailWorkers = Dispatchers.Default.limitedParallelism(2)

/** One editor photo owns its preview cache. No disk cache or global references to photo pixels. */
internal class EditorLookPreviews(private val source: Bitmap?) {
    private data class Tile(val id: String?, val intensity: Float, val edge: Int)
    private val tiles = object : LruCache<Tile, Bitmap>(THUMBNAIL_BUDGET) {
        override fun sizeOf(key: Tile, value: Bitmap): Int = value.allocationByteCount
    }
    private val tileLocks = Array(8) { Mutex() }
    private val suggestionLock = Mutex()
    @Volatile var savedSuggestions: List<SmartLookRecommendation>? = null
        private set

    fun cachedTile(filter: FilmFilter?, strength: Float, edge: Int): Bitmap? =
        tiles.get(Tile(filter?.id, strength, edge))

    suspend fun tile(filter: FilmFilter?, strength: Float, edge: Int): Bitmap? {
        val photo = source ?: return null
        val key = Tile(filter?.id, strength, edge)
        tiles.get(key)?.let { return it }
        // Same-key requests wait without blocking worker threads; scrolling away cancels the work.
        return tileLocks[key.hashCode() and 7].withLock {
            tiles.get(key) ?: withContext(thumbnailWorkers) {
                val side = minOf(photo.width, photo.height)
                val left = (photo.width - side) / 2
                val top = (photo.height - side) / 2
                renderLookTile(photo, Rect(left, top, left + side, top + side), edge, edge,
                    lookPreviewAdjustments(filter, strength))
            }.also { tiles.put(key, it) }
        }
    }

    suspend fun suggestions(): List<SmartLookRecommendation> {
        val photo = source ?: return emptyList()
        savedSuggestions?.let { return it }
        return suggestionLock.withLock {
            savedSuggestions ?: withContext(Dispatchers.Default) {
                val tiny = Bitmap.createScaledBitmap(photo, 24, 24, true)
                try {
                    val pixels = IntArray(tiny.width * tiny.height)
                    tiny.getPixels(pixels, 0, tiny.width, 0, 0, tiny.width, tiny.height)
                    recommendSmartLooks(pixels, limit = 4)
                } finally {
                    if (tiny !== photo) tiny.recycle()
                }
            }.also { savedSuggestions = it }
        }
    }
}
