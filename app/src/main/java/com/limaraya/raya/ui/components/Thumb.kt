package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import com.limaraya.raya.data.galleryImageModel
import com.limaraya.raya.data.rawCacheSuffix
import com.limaraya.raya.data.MediaStoreThumbnailFactory
import com.limaraya.raya.data.usesProviderThumbnail
import coil3.request.ImageRequest
import coil3.request.CachePolicy
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Scale
import coil3.gif.repeatCount
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.videoQualityBadge

/**
 * Kunci cache memori thumbnail pada ukuran decode tertentu. Prefetch grid
 * wajib memakai kunci yang sama persis agar hasilnya benar-benar terpakai.
 */
private val stillThumbnailDecoder = BitmapFactoryDecoder.Factory()

internal fun thumbMemoryCacheKey(uri: android.net.Uri, sizePx: Int): String =
    "thumb-$sizePx-$uri"

/** MediaStore can replace image data at a retained URI. Keep both visible
 * and idle-prefetch caches aligned with the observed media revision. */
internal fun MediaItem.thumbnailRevisionKey(): String =
    "-rev:$generationModified:$dateModifiedSec:$sizeBytes"

/** The visible cell and idle prefetch must use exactly the same backend and cache key. */
internal fun buildMediaThumbRequest(
    context: android.content.Context, item: MediaItem, sizePx: Int, animate: Boolean,
    placeholderSizePx: Int = 0,
    fit: Boolean = false,
): ImageRequest {
    val revisionKey = item.thumbnailRevisionKey()
    val animationSuffix = if (item.isAnimated) (if (animate) "-animated" else "-still") else ""
    val fitSuffix = if (fit) "-fit" else ""
    return ImageRequest.Builder(context)
        .data(item.galleryImageModel(sizePx.takeIf { it > 0 } ?: 320, allowProvider = !fit))
        // Do not extend the visible placeholder after decode completes.
        .crossfade(false)
        .apply {
            if ((!fit || item.width > 0 && item.height > 0) &&
                usesProviderThumbnail(item.id, item.uri.authority, sizePx, item.isAnimated,
                    item.rawFormat != null, item.needsExternalDecoder)) {
                fetcherFactory(MediaStoreThumbnailFactory(item.uri, sizePx, item.width, item.height, fit))
            }
        }
        .diskCacheKey("thumb-${item.uri}" + revisionKey + fitSuffix)
        .apply {
            if (item.isAnimated) {
                if (animate) repeatCount(-1)
                else decoderFactory(stillThumbnailDecoder)
                // Keep auto-sized covers/filmstrips cacheable without
                // confusing still and animated decoder output.
                if (sizePx == 0) memoryCacheKeyExtra("raya-thumb-animation", animationSuffix)
            }
        }
        .apply {
            if (sizePx > 0) {
                size(sizePx, sizePx)
                // Fit bounds the longest edge for panoramic/portrait originals.
                scale(if (fit) Scale.FIT else Scale.FILL)
                // INEXACT mengizinkan downsample inSampleSize: decode
                // thumbnail jauh lebih murah daripada presisi piksel.
                precision(Precision.INEXACT)
                val key = thumbMemoryCacheKey(item.uri, sizePx) + revisionKey + item.rawCacheSuffix() + fitSuffix
                memoryCacheKey(key + animationSuffix)
                if (animate && item.id >= 0) placeholderMemoryCacheKey(key + "-still")
                else if (placeholderSizePx > 0 && item.id >= 0 && !item.isAnimated) {
                    placeholderMemoryCacheKey(thumbMemoryCacheKey(item.uri, placeholderSizePx) + revisionKey + item.rawCacheSuffix() + fitSuffix)
                }
            } else {
                memoryCacheKeyExtra("raya-thumb-revision", revisionKey)
                if (fit) memoryCacheKeyExtra("raya-thumb-fit", "true")
            }
        }
        .apply {
            if (item.id < 0) {
                // External URI grants are temporary; never reuse cached pixels from an old grant.
                memoryCachePolicy(CachePolicy.DISABLED)
                diskCachePolicy(CachePolicy.DISABLED)
            }
        }
        .build()
}

/**
 * Thumbnail Coil 3 lokal: cache memori dan frame video, tampil segera.
 *
 * [sizePx] > 0 (grid/album): decode tepat sebesar sel (bucket px dari
 * pemanggil), bukan resolusi asli. Kunci cache memori menyertakan ukuran —
 * sebelumnya kunci tetap "thumb-uri" tanpa ukuran, sehingga bitmap hasil
 * prefetch full-res / cover album besar dipakai ulang di sel grid kecil
 * (memori boros, gambar buram sebaliknya bila yang kecil duluan).
 *
 * [sizePx] == 0 (filmstrip, kolase, dll): ukuran diselesaikan Coil dari
 * constraint layout dan kunci cache default Coil (yang menyertakan ukuran)
 * dipakai apa adanya.
 */
@Composable
fun MediaThumb(
    item: MediaItem,
    modifier: Modifier = Modifier,
    contentDescription: String? = item.name,
    cornerRadius: Int = 4,
    showDurationBadge: Boolean = true,
    showFormatBadge: Boolean = false,
    sizePx: Int = 0,
    animateGif: Boolean = false,
    compactDuration: Boolean = false,
    thumbnailStackCount: Int = 0,
    placeholderSizePx: Int = 0,
    showVideoQualityBadge: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    val motion = LocalMotionMode.current
    // Thumbnails are still by default. Only an explicit consumer can ask
    // for animated playback; the full-size viewer has its own preference.
    val animate = item.isAnimated && animateGif && motion == MotionMode.Penuh
    val revisionKey = item.thumbnailRevisionKey()
    val fit = contentScale == ContentScale.Fit
    val request = remember(item.uri, item.id, revisionKey, item.rawCacheSuffix(), sizePx, item.isAnimated, item.width, item.height, animate, placeholderSizePx, fit) {
        buildMediaThumbRequest(context, item, sizePx, animate, placeholderSizePx, fit)
    }
    Box(
        modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        var rawLoadError by remember(request) { mutableStateOf(false) }
        if (item.needsExternalDecoder) {
            // Format yang decoder bawaan tidak bisa buka (JXL/TIFF/SVG):
            // tile jujur berisi ekstensi, bukan kotak kosong/crash.
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    item.formatExt.ifEmpty { "FILE" },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
            }
        } else {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                onError = { if (item.rawFormat != null) rawLoadError = true },
                onSuccess = { rawLoadError = false },
            )
        }
        if (rawLoadError) {
            Text(item.rawFormat ?: "RAW", Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        val duration = if (item.isVideo && showDurationBadge) {
            remember(item.durationMs) { formatDuration(item.durationMs) }
        } else null
        val ext = if (item.rawFormat != null) "RAW".takeUnless { rawLoadError } else if (showFormatBadge) remember(item.name) {
            item.name.substringAfterLast('.', "").uppercase()
        } else null
        ThumbnailFileBadges(duration, item.isGif && showDurationBadge && !item.isVideo, ext,
            thumbnailStackCount, compactDuration,
            quality = videoQualityBadge(item.isVideo, item.width, item.height, showVideoQualityBadge))
    }
}

/** Shared lower corners: quality may stack above the format, but never intrudes on duration or burst count. */
@Composable
internal fun BoxScope.ThumbnailFileBadges(
    duration: String? = null,
    gif: Boolean = false,
    format: String? = null,
    stackCount: Int = 0,
    compact: Boolean = false,
    quality: String? = null,
) {
    val qualityLabel = quality?.takeIf { stackCount <= 1 }
    // On a dense video tile show quality and time first. The ordinary
    // extension remains in Details rather than forming a three-row stack.
    val lowerStart = if (stackCount > 1) "×$stackCount"
        else format?.takeIf { it.isNotEmpty() && it.length <= 5 && !(gif && it == "GIF") &&
            !(compact && qualityLabel != null && duration != null) }
    val hasStart = lowerStart != null || qualityLabel != null
    val lowerEnd = duration ?: if (gif) "GIF" else null
    val scale = thumbnailBadgeScale(compact)
    val inset = scale.insetDp.dp
    when {
        !hasStart && lowerEnd == null -> return
        !hasStart && lowerEnd != null -> Box(Modifier.align(Alignment.BottomEnd).padding(inset)) {
            ThumbnailBadgeText(lowerEnd, compact)
        }
        hasStart && lowerEnd == null -> Box(Modifier.align(Alignment.BottomStart).padding(inset)) {
            ThumbnailStartBadges(qualityLabel, lowerStart, compact)
        }
        hasStart && lowerEnd != null -> Layout(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(inset),
            content = {
                Box { ThumbnailStartBadges(qualityLabel, lowerStart, compact) }
                // Duration owns the full available width first.
                Box { ThumbnailBadgeText(lowerEnd, compact) }
            },
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val end = measurables[1].measure(loose)
            val start = measurables[0].measure(loose)
            val gap = scale.gapDp.dp.roundToPx()
            val width = constraints.constrainWidth(start.width + gap + end.width)
            val lowerHeightBudget = maxOf(end.height, constraints.maxHeight / 2)
            val placement = thumbnailBadgePlacement(width, lowerHeightBudget, start.width, start.height,
                end.width, end.height, gap)
            val height = constraints.constrainHeight(when (placement) {
                ThumbnailBadgePlacement.Inline -> maxOf(start.height, end.height)
                ThumbnailBadgePlacement.Stack -> start.height + gap + end.height
                ThumbnailBadgePlacement.EndOnly -> end.height
            })
            layout(width, height) {
                when (placement) {
                    ThumbnailBadgePlacement.Inline -> start.placeRelative(0, height - start.height)
                    ThumbnailBadgePlacement.Stack -> start.placeRelative(0, height - end.height - gap - start.height)
                    ThumbnailBadgePlacement.EndOnly -> Unit
                }
                end.placeRelative(width - end.width, height - end.height)
            }
        }
    }

}

@Composable
private fun ThumbnailStartBadges(quality: String?, format: String?, compact: Boolean) {
    val scale = thumbnailBadgeScale(compact)
    Column(verticalArrangement = Arrangement.spacedBy(scale.gapDp.dp)) {
        quality?.let { ThumbnailBadgeText(it, compact) }
        format?.let { ThumbnailBadgeText(it, compact) }
    }
}
