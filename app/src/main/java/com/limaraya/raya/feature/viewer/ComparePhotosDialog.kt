package com.limaraya.raya.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.limaraya.raya.data.galleryImageModel
import com.limaraya.raya.data.rawCacheSuffix
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun MediaItem.isWebp() = mimeType.equals("image/webp", ignoreCase = true) || formatExt.equals("webp", ignoreCase = true)

fun canComparePhotos(items: List<MediaItem>): Boolean {
    if (items.size != 2) return false
    return canComparePhotoPair(items.map {
        ComparePhotoInput(
            key = it.key,
            mimeType = it.mimeType,
            fileExtension = it.formatExt,
            video = it.isVideo,
            trashed = it.trashed,
            animated = it.isAnimated && !it.isWebp(),
            externalDecoder = it.needsExternalDecoder,
        )
    })
}

@Composable
fun ComparePhotosDialog(
    items: List<MediaItem>,
    isFavorite: (MediaItem) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!canComparePhotos(items)) return
    var zoomed by rememberSaveable(items[0].key, items[1].key) { mutableStateOf(false) }
    val context = LocalContext.current
    val candidates = remember(items) { items.filter { it.isWebp() } }
    val compatible by produceState<Boolean?>(if (candidates.isEmpty()) true else null, candidates) {
        value = withContext(Dispatchers.IO) {
            candidates.all { item ->
                runCatching {
                    context.contentResolver.openInputStream(item.uri)?.use { stream ->
                        val header = ByteArray(21)
                        var used = 0
                        while (used < header.size) {
                            val read = stream.read(header, used, header.size - used)
                            if (read <= 0) break
                            used += read
                        }
                        used == header.size && isStaticWebpHeader(header)
                    } ?: false
                }.getOrDefault(false)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 2.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(onClick = onDismiss) {
                        RayaIcon(R.drawable.ic_close, t("Close comparison", "Tutup perbandingan"))
                    }
                    Text(
                        t("Compare photos", "Bandingkan foto"),
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val zoomLabel = if (zoomed) t("Fit both photos", "Paskan kedua foto")
                    else t("Zoom both photos to 2×", "Perbesar kedua foto 2×")
                    FilledTonalButton(
                        onClick = { zoomed = !zoomed },
                        enabled = compatible == true,
                        modifier = Modifier.semantics { contentDescription = zoomLabel },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (zoomed) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (zoomed) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        Text(if (zoomed) t("Fit both", "Paskan") else "2×")
                    }
                }
                if (compatible != true) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        if (compatible == null) CircularProgressIndicator()
                        else Text(t("Compare needs two still photos.", "Bandingkan butuh dua foto diam."),
                            textAlign = TextAlign.Center)
                    }
                } else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val sideBySide = useCompareColumns(maxWidth.value, maxHeight.value)
                    if (sideBySide) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items.forEachIndexed { index, item ->
                                ComparePhotoPane(
                                    item, index, isFavorite(item), { onToggleFavorite(item) },
                                    zoomed, Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items.forEachIndexed { index, item ->
                                ComparePhotoPane(
                                    item, index, isFavorite(item), { onToggleFavorite(item) },
                                    zoomed, Modifier.weight(1f).fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparePhotoPane(
    item: MediaItem,
    index: Int,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    zoomed: Boolean,
    modifier: Modifier,
) {
    val marker = if (index == 0) "A" else "B"
    val context = LocalContext.current
    Column(modifier) {
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            // A single safely bounded decode per pane. Prepare center zoom up
            // front so switching Fit/2× doesn't decode both originals again.
            val w = with(density) { maxWidth.roundToPx() }.coerceIn(1, COMPARE_PREVIEW_MAX_EDGE)
            val h = with(density) { maxHeight.roundToPx() }.coerceIn(1, COMPARE_PREVIEW_MAX_EDGE)
            val tier = (maxOf(w, h) * 2).coerceAtMost(COMPARE_PREVIEW_MAX_EDGE)
            val request = remember(item.key, tier, item.rawCacheSuffix()) {
                ImageRequest.Builder(context)
                    .data(item.galleryImageModel(tier))
                    .size(tier, tier)
                    .scale(Scale.FIT)
                    .precision(Precision.EXACT)
                    .build()
            }
            var loading by remember(request) { mutableStateOf(true) }
            var failed by remember(request) { mutableStateOf(false) }
            AsyncImage(
                model = request,
                contentDescription = t("Photo $marker: ${item.name}", "Foto $marker: ${item.name}"),
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = if (zoomed) 2f else 1f
                    scaleY = if (zoomed) 2f else 1f
                },
                contentScale = ContentScale.Fit,
                onLoading = { loading = true; failed = false },
                onSuccess = { loading = false; failed = false },
                onError = { loading = false; failed = true },
            )
            if (loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else if (failed) {
                Text(
                    t("Preview unavailable", "Pratinjau tidak tersedia"),
                    modifier = Modifier.padding(8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    color = Color.White,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(marker, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Text(
                item.name,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = onToggleFavorite) {
                RayaIcon(
                    if (favorite) R.drawable.ic_favorite else R.drawable.ic_favorite_outline,
                    if (favorite) t("Remove photo $marker from favorites", "Lepas foto $marker dari favorit")
                    else t("Favorite photo $marker", "Favoritkan foto $marker"),
                    tint = if (favorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
