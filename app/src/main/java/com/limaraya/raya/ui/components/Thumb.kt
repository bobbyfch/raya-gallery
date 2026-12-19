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
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.feature.privacy.SensitivePreviewState
import com.limaraya.raya.feature.privacy.SensitivePreviewCover
import com.limaraya.raya.feature.privacy.rememberSensitivePreview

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
) {
    val context = LocalContext.current
    val preview = rememberSensitivePreview(item)
    val protectVideoPoster = preview != SensitivePreviewState.Off && item.isVideo
    val request = remember(item.uri, sizePx, animateGif) {
        ImageRequest.Builder(context)
            .data(item.uri)
            // Singkat saja: crossfade panjang terasa seperti lag saat
            // scroll cepat; dari cache memori Coil melewatinya sendiri.
            .crossfade(120)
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
        if (preview.conceal || protectVideoPoster) {
            SensitivePreviewCover(item, Modifier.fillMaxSize(), pixelate = preview == SensitivePreviewState.Sensitive)
        } else if (item.needsExternalDecoder) {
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
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RayaIcon(
                    R.drawable.ic_play_arrow,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = Color.White,
                )
                Text(
                    remember(item.durationMs) { formatDuration(item.durationMs) },
                    color = Color.White,
                    fontSize = 11.sp,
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
