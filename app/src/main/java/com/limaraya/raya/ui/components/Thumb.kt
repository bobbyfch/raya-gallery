package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import coil3.request.CachePolicy
import com.limaraya.raya.data.galleryImageModel
import com.limaraya.raya.data.rawCacheSuffix
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Scale
import coil3.gif.repeatCount
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.data.formatDuration

/**
 * Kunci cache memori thumbnail pada ukuran decode tertentu. Prefetch grid
 * wajib memakai kunci yang sama persis agar hasilnya benar-benar terpakai.
 */
internal fun thumbMemoryCacheKey(uri: android.net.Uri, sizePx: Int): String =
    "thumb-$sizePx-$uri"

/**
 * Thumbnail Coil 3 lokal: cache memori, frame video, crossfade singkat.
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
    animateGif: Boolean = true,
    compactDuration: Boolean = false,
    thumbnailStackCount: Int = 0,
) {
    val context = LocalContext.current
    val motion = LocalMotionMode.current
    val fadeMs = if (motion == MotionMode.Penuh) 100 else 0
    val animate = animateGif && motion == MotionMode.Penuh
    // Decoder policy is part of the memory key: an animated cached drawable
    // must never be reused when the user turns animation off.
    val animationSuffix = if (item.isAnimated) (if (animate) "-animated" else "-still") else ""
    val request = remember(item.uri, item.rawCacheSuffix(), sizePx, item.isAnimated, animate, fadeMs) {
        ImageRequest.Builder(context)
            .data(item.galleryImageModel(sizePx.takeIf { it > 0 } ?: 320))
            // Singkat saja: crossfade panjang terasa seperti lag saat
            // scroll cepat; dari cache memori Coil melewatinya sendiri.
            .apply { if (fadeMs > 0) crossfade(fadeMs) else crossfade(false) }
            .diskCacheKey("thumb-${item.uri}")
            .apply {
                if (item.isAnimated) {
                    if (animate) repeatCount(-1)
                    else decoderFactory(BitmapFactoryDecoder.Factory())
                    // Filmstrip/collage constraints own size resolution. Don't
                    // reuse an ambiguous auto-size animated/static cache key.
                    if (sizePx == 0) memoryCachePolicy(CachePolicy.DISABLED)
                }
            }
            .apply {
                if (sizePx > 0) {
                    size(sizePx, sizePx)
                    scale(Scale.FILL)
                    // INEXACT mengizinkan downsample inSampleSize: decode
                    // thumbnail jauh lebih murah daripada presisi piksel.
                    precision(Precision.INEXACT)
                    memoryCacheKey(thumbMemoryCacheKey(item.uri, sizePx) + item.rawCacheSuffix() + animationSuffix)
                }
            }
            .build()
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
                contentScale = ContentScale.Crop,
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
            thumbnailStackCount, compactDuration)
    }
}

/** Only one item owns each lower corner; burst count takes precedence over format. */
@Composable
internal fun BoxScope.ThumbnailFileBadges(
    duration: String? = null,
    gif: Boolean = false,
    format: String? = null,
    stackCount: Int = 0,
    compact: Boolean = false,
) {
    val lowerStart = if (stackCount > 1) "×$stackCount"
        else format?.takeIf { it.isNotEmpty() && it.length <= 5 && !(gif && it == "GIF") }
    val lowerEnd = duration ?: if (gif) "GIF" else null
    val inset = if (compact) 2.dp else 5.dp
    when {
        lowerStart == null && lowerEnd == null -> return
        lowerStart == null && lowerEnd != null -> Box(Modifier.align(Alignment.BottomEnd).padding(inset)) {
            ThumbnailFileBadge(lowerEnd, duration != null, compact)
        }
        lowerStart != null && lowerEnd == null -> Box(Modifier.align(Alignment.BottomStart).padding(inset)) {
            ThumbnailFileBadge(lowerStart, false, compact, stackCount > 1)
        }
        lowerStart != null && lowerEnd != null -> Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(inset),
            horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom,
        ) {
            Box(Modifier.weight(if (duration != null) 0.82f else 1f)) {
                ThumbnailFileBadge(lowerStart, false, compact, stackCount > 1)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.BottomEnd) {
                ThumbnailFileBadge(lowerEnd, duration != null, compact)
            }
        }
    }

}

@Composable
private fun ThumbnailFileBadge(label: String, video: Boolean, compact: Boolean, burst: Boolean = false) {
    Row(
        Modifier.background(Color.Black.copy(alpha = if (video || burst) 0.76f else 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (compact) 3.dp else if (burst) 5.dp else 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (video && !compact) RayaIcon(
            R.drawable.ic_play_arrow, null, Modifier.size(13.dp), tint = Color.White,
        )
        Text(label, color = Color.White,
            fontSize = if (compact) 9.sp else if (video) 11.sp else 10.sp,
            softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
