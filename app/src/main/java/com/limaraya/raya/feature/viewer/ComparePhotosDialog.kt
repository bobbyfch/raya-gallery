package com.limaraya.raya.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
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
import com.limaraya.raya.ui.components.RayaFullscreenDialogBars
import coil3.compose.AsyncImage
import com.limaraya.raya.data.galleryImageModel
import com.limaraya.raya.data.rawCacheSuffix
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.ui.components.motionSpec
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun MediaItem.isWebp() = mimeType.equals("image/webp", ignoreCase = true) || formatExt.equals("webp", ignoreCase = true)

fun canComparePhotos(items: List<MediaItem>): Boolean {
    if (items.size !in 2..4) return false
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
    val compareKeys = items.map { it.key }
    var zoomScale by rememberSaveable(compareKeys) { mutableFloatStateOf(1f) }
    var focusX by rememberSaveable(compareKeys) { mutableFloatStateOf(.5f) }
    var focusY by rememberSaveable(compareKeys) { mutableFloatStateOf(.5f) }
    var pickedKey by rememberSaveable(compareKeys) { mutableStateOf<String?>(null) }
    // Only the fit button needs a composition update when crossing 1×.
    // Read frame-by-frame zoom inside graphicsLayer, not each pane's composition.
    val zoomed by remember(compareKeys) { derivedStateOf { zoomScale > 1f } }
    val readZoom = remember(compareKeys) { { CompareZoom(zoomScale, focusX, focusY) } }
    val picked = items.firstOrNull { it.key == pickedKey }
    val scope = rememberCoroutineScope()
    val motion = LocalMotionMode.current
    var zoomAnimation by remember(compareKeys) { mutableStateOf<Job?>(null) }
    fun changeZoom(next: CompareZoom) {
        zoomScale = next.scale
        focusX = next.focusX
        focusY = next.focusY
    }
    fun animateZoom(next: CompareZoom) {
        zoomAnimation?.cancel()
        if (motion == MotionMode.Mati) changeZoom(next)
        else {
            val from = CompareZoom(zoomScale, focusX, focusY)
            zoomAnimation = scope.launch {
                Animatable(0f).animateTo(1f, motionSpec(motion)) {
                    val f = value.coerceIn(0f, 1f)
                    changeZoom(CompareZoom(
                        from.scale + (next.scale - from.scale) * f,
                        from.focusX + (next.focusX - from.focusX) * f,
                        from.focusY + (next.focusY - from.focusY) * f,
                    ))
                }
            }
        }
    }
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
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        RayaFullscreenDialogBars(MaterialTheme.colorScheme.background)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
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
                    val zoomLabel = if (zoomed) t("Fit all photos", "Paskan semua foto")
                    else t("Zoom all photos to 2×", "Perbesar semua foto 2×")
                    FilledTonalButton(
                        onClick = { animateZoom(if (zoomed) CompareZoom() else CompareZoom(2f)) },
                        enabled = compatible == true,
                        modifier = Modifier.semantics { contentDescription = zoomLabel },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (zoomed) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (zoomed) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        Text(if (zoomed) t("Fit", "Paskan") else "2×")
                    }
                }
                if (compatible != true) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        if (compatible == null) CircularProgressIndicator()
                        else Text(t("Compare needs still photos.", "Bandingkan membutuhkan foto diam."),
                            textAlign = TextAlign.Center)
                    }
                } else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val columns = compareColumns(items.size, maxWidth.value, maxHeight.value)
                    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items.chunked(columns).forEachIndexed { row, group ->
                            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                group.forEachIndexed { index, item ->
                                    ComparePhotoPane(
                                        item, row * columns + index, isFavorite(item), { onToggleFavorite(item) },
                                        picked = item.key == pickedKey, onPick = { pickedKey = item.key },
                                        readZoom = readZoom,
                                        onTransform = { view, centroid, pan, gestureScale ->
                                            zoomAnimation?.cancel()
                                            changeZoom(compareTransform(CompareZoom(zoomScale, focusX, focusY), view,
                                                centroid.x, centroid.y, pan.x, pan.y, gestureScale))
                                        },
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                    )
                                }
                                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                if (compatible == true) Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        if (picked == null) t("Pick your favorite", "Pilih foto terbaik")
                        else t("Picked: ${picked.name}", "Dipilih: ${picked.name}"),
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Button(onClick = { picked?.let(onToggleFavorite) },
                        enabled = picked != null) {
                        Text(if (picked != null && isFavorite(picked)) t("Unfavorite", "Lepas favorit") else t("Favorite pick", "Favoritkan"))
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
    picked: Boolean,
    onPick: () -> Unit,
    readZoom: () -> CompareZoom,
    onTransform: (CompareViewport, Offset, Offset, Float) -> Unit,
    modifier: Modifier,
) {
    val marker = ('A' + index).toString()
    val context = LocalContext.current
    Column(modifier) {
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color.Black)
                .then(if (picked) Modifier.border(2.dp, MaterialTheme.colorScheme.primary) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            // A single safely bounded decode per pane. Prepare center zoom up
            // front so switching Fit/2× doesn't decode both originals again.
            val w = with(density) { maxWidth.roundToPx() }.coerceIn(1, COMPARE_PREVIEW_MAX_EDGE)
            val h = with(density) { maxHeight.roundToPx() }.coerceIn(1, COMPARE_PREVIEW_MAX_EDGE)
            val tier = (maxOf(w, h) * 2).coerceAtMost(COMPARE_PREVIEW_MAX_EDGE)
            var photoSize by remember(item.key, item.rawCacheSuffix()) { mutableStateOf(item.width to item.height) }
            val viewport = compareFitViewport(
                with(density) { maxWidth.toPx() }, with(density) { maxHeight.toPx() },
                photoSize.first, photoSize.second,
            )
            val latestTransform by rememberUpdatedState(onTransform)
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
                modifier = Modifier.fillMaxSize()
                    .pointerInput(item.key, viewport) {
                        detectTransformGestures { centroid, pan, scale, _ ->
                            latestTransform(viewport, centroid, pan, scale)
                        }
                    }
                    .graphicsLayer {
                        val zoom = readZoom()
                        val shift = compareTranslation(zoom, viewport)
                        scaleX = zoom.scale
                        scaleY = zoom.scale
                        translationX = shift.x
                        translationY = shift.y
                    },
                contentScale = ContentScale.Fit,
                onLoading = { loading = true; failed = false },
                onSuccess = {
                    loading = false; failed = false
                    val image = it.result.image
                    if (image.width > 0 && image.height > 0) photoSize = image.width to image.height
                },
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
            RadioButton(
                selected = picked, onClick = onPick,
                modifier = Modifier.semantics {
                    contentDescription = t("Pick photo $marker", "Pilih foto $marker")
                },
            )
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
