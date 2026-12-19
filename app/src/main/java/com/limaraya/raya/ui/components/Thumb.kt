package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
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
) {
    val context = LocalContext.current
    val fadeMs = if (LocalMotionMode.current == MotionMode.Penuh) 100 else 0
    val request = remember(item.uri, sizePx, animateGif, fadeMs) {
        ImageRequest.Builder(context)
            .data(item.uri)
            // Singkat saja: crossfade panjang terasa seperti lag saat
            // scroll cepat; dari cache memori Coil melewatinya sendiri.
            .apply { if (fadeMs > 0) crossfade(fadeMs) else crossfade(false) }
            .diskCacheKey("thumb-${item.uri}")
            .apply {
                if (item.isAnimated) {
                    // GIF/WebP animated: autoplay+loop bila setting on;
                    // off = frame pertama statis (repeatCount 0 tidak
                    // menghentikan frame, jadi pakai decoder statis).
                    if (animateGif) repeatCount(-1)
                }
            }
            .apply {
                if (sizePx > 0) {
                    size(sizePx, sizePx)
                    scale(Scale.FILL)
                    // INEXACT mengizinkan downsample inSampleSize: decode
                    // thumbnail jauh lebih murah daripada presisi piksel.
                    precision(Precision.INEXACT)
                    memoryCacheKey(thumbMemoryCacheKey(item.uri, sizePx))
                }
            }
            .build()
    }
    Box(
        modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (item.needsExternalDecoder) {
            // Format yang decoder bawaan tidak bisa buka (JXL/TIFF/RAW/SVG):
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
            )
        }
        if (item.isVideo && showDurationBadge) {
            val duration = remember(item.durationMs) { formatDuration(item.durationMs) }
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(if (compactDuration) 2.dp else 5.dp)
                    .background(Color.Black.copy(alpha = 0.76f), RoundedCornerShape(6.dp))
                    .padding(horizontal = if (compactDuration) 3.dp else 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!compactDuration) RayaIcon(
                    R.drawable.ic_play_arrow,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = Color.White,
                )
                Text(
                    duration,
                    color = Color.White,
                    fontSize = if (compactDuration) 9.sp else 11.sp,
                    softWrap = false,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        } else if (item.isGif && showDurationBadge) {
            Text(
                "GIF",
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                color = Color.White,
                fontSize = 10.sp,
            )
        }
        if (showFormatBadge) {
            val ext = remember(item.name) {
                item.name.substringAfterLast('.', "").uppercase()
            }
            if (ext.isNotEmpty() && ext.length <= 5) {
                Text(
                    ext,
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    color = Color.White,
                    fontSize = 10.sp,
                )
            }
        }
    }
}
