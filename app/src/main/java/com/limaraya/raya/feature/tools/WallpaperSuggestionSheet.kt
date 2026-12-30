package com.limaraya.raya.feature.tools

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaControlGeometry
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSegmented
import com.limaraya.raya.ui.components.RayaSheetHeader
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.PriorityQueue

private data class WallpaperSuggestion(val item: MediaItem, val fit: Float,
                                       val lock: WallpaperZoneChoice, val home: WallpaperZoneChoice, val both: WallpaperZoneChoice) {
    fun choice(target: WallpaperTarget) = when (target) {
        WallpaperTarget.Lock -> lock
        WallpaperTarget.Home -> home
        WallpaperTarget.Both -> both
    }
    fun score(target: WallpaperTarget) = fit - choice(target).zone.texture * .7f
}

/** Local pixels are used only for composition/texture scoring, never content or identity inference. */
private suspend fun suggestWallpapers(context: Context, items: List<MediaItem>, favorites: Set<String>,
                                      ratio: Float): List<WallpaperSuggestion> = withContext(Dispatchers.IO) {
    val heap = PriorityQueue<Pair<MediaItem, Float>>(compareBy({ it.second }, { it.first.sortTimeMs }))
    for (item in items) {
        ensureActive()
        if (!item.isWallpaperSuggestionEligible()) continue
        val score = wallpaperFitScore(item.width, item.height, ratio, item.key in favorites)
        if (score < 0) continue
        val pair = item to score
        if (heap.size < WALLPAPER_SCAN_LIMIT) heap.offer(pair)
        else if (heap.peek()?.let { it.second < score || it.second == score && it.first.sortTimeMs < item.sortTimeMs } == true) {
            heap.poll()
            heap.offer(pair)
        }
    }
    val result = ArrayList<WallpaperSuggestion>()
    for ((item, fit) in heap) {
        ensureActive()
        val thumb = decodeWallpaper(context, item, ratio, 160) ?: continue
        try {
            val w = thumb.width; val h = thumb.height
            val pixels = IntArray(w * h)
            thumb.getPixels(pixels, 0, w, 0, 0, w, h)
            val lock = bestWallpaperZone(pixels, w, h, ratio, WallpaperTarget.Lock) ?: continue
            val home = bestWallpaperZone(pixels, w, h, ratio, WallpaperTarget.Home) ?: continue
            val both = bestWallpaperZone(pixels, w, h, ratio, WallpaperTarget.Both) ?: continue
            result.add(WallpaperSuggestion(item, fit, lock, home, both))
        } finally { thumb.recycle() }
    }
    result
}

private fun decodeWallpaper(context: Context, item: MediaItem, ratio: Float, edge: Int): Bitmap? = runCatching {
    if (!item.isWallpaperSuggestionEligible()) return@runCatching null
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, item.uri)) { decoder, info, _ ->
        require(!info.isAnimated)
        val (w, h) = wallpaperDecodeSize(info.size.width, info.size.height, ratio, edge) ?: error("Invalid dimensions")
        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
        decoder.setMemorySizePolicy(ImageDecoder.MEMORY_POLICY_LOW_RAM)
        decoder.setTargetSize(w, h)
    }
}.getOrNull()

private fun cropWallpaper(context: Context, item: MediaItem, ratio: Float, edge: Int, offset: Float): Bitmap? {
    val source = decodeWallpaper(context, item, ratio, edge) ?: return null
    var kept = false
    return try {
        val crop = wallpaperCrop(source.width, source.height, ratio, offset) ?: return null
        val image = Bitmap.createBitmap(source, crop.x, crop.y, crop.width, crop.height)
        kept = image === source
        image
    } catch (_: OutOfMemoryError) { null }
    catch (_: Exception) { null }
    finally { if (!kept) source.recycle() }
}

/** Set the exact previewed crop, without staging a temporary file or decoding it twice. */
private suspend fun installWallpaper(context: Context, image: Bitmap, target: WallpaperTarget): Boolean =
    withContext(Dispatchers.IO) {
        ensureActive()
        val destination = when (target) {
            WallpaperTarget.Lock -> WallpaperDestination.Lock
            WallpaperTarget.Home -> WallpaperDestination.Home
            WallpaperTarget.Both -> WallpaperDestination.Both
        }
        try {
            val manager = WallpaperManager.getInstance(context)
            if (!manager.isWallpaperSupported || !manager.isSetWallpaperAllowed) return@withContext false
            manager.setBitmap(image, null, false, wallpaperDestinationFlags(destination)) != 0
        } catch (e: CancellationException) {
            throw e
        } catch (_: OutOfMemoryError) { false }
        catch (_: Exception) { false }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WallpaperSuggestionSheet(items: List<MediaItem>, favorites: Set<String>,
                                      isSourceCurrent: (MediaItem) -> Boolean, onDismiss: () -> Unit) {
    val reviewing = LocalMediaScopeReview.current
    if (reviewing) return
    val context = LocalContext.current
    val app = context.applicationContext
    val config = LocalConfiguration.current
    val ratio = wallpaperAspect(config.screenWidthDp, config.screenHeightDp)
    val scope = rememberCoroutineScope()
    val latestItems by rememberUpdatedState(items)
    val latestReview by rememberUpdatedState(reviewing)
    val currentCheck by rememberUpdatedState(isSourceCurrent)
    var target by remember { mutableStateOf(WallpaperTarget.Lock) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var manualOffset by remember { mutableStateOf<Float?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var scanFailed by remember { mutableStateOf(false) }
    var suggestions by remember(items, favorites, ratio) { mutableStateOf<List<WallpaperSuggestion>?>(null) }
    LaunchedEffect(items, favorites, ratio) {
        suggestions = null
        scanFailed = false
        try { suggestions = suggestWallpapers(app, items, favorites, ratio) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { scanFailed = true; suggestions = emptyList() }
    }
    val ranked = remember(suggestions, target) {
        suggestions.orEmpty().sortedWith(compareByDescending<WallpaperSuggestion> { it.score(target) }
            .thenByDescending { it.item.sortTimeMs }).take(WALLPAPER_RESULT_LIMIT)
    }
    val chosen = ranked.firstOrNull { it.item.photoPickerIdentity() == selectedKey } ?: ranked.firstOrNull()
    LaunchedEffect(chosen?.item?.photoPickerIdentity()) { manualOffset = null }
    val alignment = manualOffset ?: chosen?.choice(target)?.alignment ?: .5f
    val previewKey = chosen?.item?.photoPickerIdentity()?.let { WallpaperPreviewKey(it, ratio, alignment) }
    val previewState by produceState<WallpaperPreview>(WallpaperPreview.Loading, previewKey) {
        value = WallpaperPreview.Loading
        val item = chosen?.item ?: return@produceState
        val key = previewKey ?: return@produceState
        var image: Bitmap? = null
        try {
            // Keep ownership even if cancellation wins during dispatcher handoff.
            withContext(Dispatchers.IO) { image = cropWallpaper(app, item, ratio, WALLPAPER_PREVIEW_EDGE, alignment) }
            value = image?.let { WallpaperPreview.Ready(key, it) } ?: WallpaperPreview.Unavailable(key)
            awaitDispose { }
        } finally { image?.recycle() }
    }
    val preview = (previewState as? WallpaperPreview.Ready)
        ?.takeIf { it.key == previewKey && !it.bitmap.isRecycled }?.bitmap
    val colors = MaterialTheme.colorScheme
    val ready = chosen != null && preview != null && !busy
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), dragHandle = null, containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.94f).padding(horizontal = 16.dp)) {
            RayaSheetHeader(
                title = t("Wallpaper suggestions", "Saran wallpaper"),
                onClose = onDismiss,
                closeEnabled = !busy,
                modifier = Modifier.padding(top = Bloom.step),
            )
            RayaSegmented(
                options = listOf(
                    WallpaperTarget.Lock to t("Lock screen", "Layar kunci"),
                    WallpaperTarget.Home to t("Home screen", "Layar utama"),
                    WallpaperTarget.Both to t("Both", "Keduanya"),
                ),
                selected = target,
                onSelect = { option -> target = option; manualOffset = null },
                enabled = !busy,
            )
            if (suggestions == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator()
                    Text(t("Looking for well-framed photos…", "Mencari foto yang pas…"))
                }
            } else if (ranked.isEmpty()) {
                EmptyState(
                    title = if (scanFailed) t("Couldn't find suggestions", "Saran belum tersedia")
                    else t("No suitable photos yet", "Belum ada foto yang pas"),
                    message = "",
                    icon = R.drawable.ic_raya_device_mobile_light,
                    compact = true,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else LazyVerticalGrid(columns = GridCells.Fixed(RayaControlGeometry.wallpaperColumns(config.screenWidthDp.toFloat() - 32f)), modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Bloom.step), horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                contentPadding = PaddingValues(vertical = 8.dp)) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if ((previewState as? WallpaperPreview.Unavailable)?.key == previewKey) {
                            Text(t("This photo can't be previewed. Choose another.", "Foto ini tidak bisa dipratinjau. Pilih foto lain."),
                                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        } else if (target == WallpaperTarget.Both) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                                listOf(WallpaperTarget.Lock, WallpaperTarget.Home).forEach { screen ->
                                    PhoneWallpaperPreview(preview, ratio, screen,
                                        chosen?.choice(target)?.zone?.luminance ?: .5f,
                                        modifier = Modifier.weight(1f, fill = false))
                                }
                            }
                        } else PhoneWallpaperPreview(preview, ratio, target, chosen?.choice(target)?.zone?.luminance ?: .5f)
                        val fitWidth = chosen?.item?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: ratio
                        if (kotlin.math.abs(fitWidth - ratio) > .03f) {
                            val across = fitWidth > ratio
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(Bloom.step), modifier = Modifier.fillMaxWidth()) {
                                item {
                                    RayaChoiceChip(
                                        label = t("Auto", "Otomatis"),
                                        selected = manualOffset == null,
                                        enabled = !busy,
                                        onClick = { manualOffset = null },
                                    )
                                }
                                items(count = 3) { index ->
                                    val offset = listOf(0f, .5f, 1f)[index]
                                    val label = if (across) listOf(t("Left", "Kiri"), t("Center", "Tengah"), t("Right", "Kanan"))[index]
                                        else listOf(t("Top", "Atas"), t("Center", "Tengah"), t("Bottom", "Bawah"))[index]
                                    RayaChoiceChip(
                                        label = label,
                                        selected = manualOffset == offset,
                                        enabled = !busy,
                                        onClick = { manualOffset = offset },
                                    )
                                }
                            }
                        }
                    }
                }
                items(ranked, key = { it.item.photoPickerIdentity() }) { option ->
                    val selected = option == chosen
                    val shape = RoundedCornerShape(Bloom.panelRadius)
                    // No repeated caption under every card: the photo is the
                    // information. Favorite keeps its family heart badge,
                    // selection its border + check, like the editor grid.
                    Box(Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(.55f, .75f)).clip(shape)
                        .selectable(selected, enabled = !busy, role = Role.RadioButton) {
                            selectedKey = option.item.photoPickerIdentity(); manualOffset = null
                        }) {
                        MediaThumb(option.item, Modifier.fillMaxSize(), contentDescription = option.item.name,
                            animateGif = false, identityFavorite = option.item.key in favorites,
                            showDurationBadge = false)
                        if (selected) {
                            Box(Modifier.fillMaxSize().border(3.dp, colors.primary, shape))
                            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp)
                                .background(colors.surface.copy(alpha = .86f), RoundedCornerShape(100)),
                                contentAlignment = Alignment.Center) {
                                RayaIcon(R.drawable.ic_raya_check_regular, null, Modifier.size(14.dp), colors.primary)
                            }
                        }
                    }
                }
            }
            message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp))
            }
            if (chosen != null) {
                RayaPrimaryButton(
                    label = if (busy) t("Preparing…", "Menyiapkan…") else t("Set wallpaper", "Jadikan wallpaper"),
                    enabled = ready,
                    modifier = Modifier.fillMaxWidth().padding(top = Bloom.compactGutter, bottom = Bloom.gutter),
                    onClick = {
                    val item = chosen.item
                    val offset = alignment
                    busy = true
                    scope.launch {
                        var crop: Bitmap? = null
                        val destination = target
                        message = null
                        fun live() = !latestReview && currentCheck(item) && latestItems.any { it.photoPickerIdentity() == item.photoPickerIdentity() }
                        try {
                            if (!live() || !pickerSourcesCurrent(app, listOf(item))) {
                                message = t("Photo is no longer available.", "Foto tidak tersedia lagi.")
                                return@launch
                            }
                            withContext(Dispatchers.IO) { crop = cropWallpaper(app, item, ratio, WALLPAPER_EXPORT_EDGE, offset) }
                            val output = crop
                            if (output == null || !live() || !pickerSourcesCurrent(app, listOf(item))) {
                                message = t("Couldn't prepare this wallpaper.", "Wallpaper belum bisa disiapkan.")
                                return@launch
                            }
                            if (installWallpaper(app, output, destination)) onDismiss()
                            else message = t("Couldn't set wallpaper. Try the system wallpaper picker from the photo.",
                                "Wallpaper tidak terpasang. Coba pemilih wallpaper sistem dari foto.")
                        } finally {
                            crop?.recycle()
                            busy = false
                        }
                    }
                    },
                )
            }
        }
    }
}

private data class WallpaperPreviewKey(val photo: String, val ratio: Float, val alignment: Float)

private sealed interface WallpaperPreview {
    data object Loading : WallpaperPreview
    data class Unavailable(val key: WallpaperPreviewKey) : WallpaperPreview
    data class Ready(val key: WallpaperPreviewKey, val bitmap: Bitmap) : WallpaperPreview
}

@Composable
private fun PhoneWallpaperPreview(bitmap: Bitmap?, ratio: Float, target: WallpaperTarget, luminance: Float, modifier: Modifier = Modifier) {
    val border = RoundedCornerShape(24.dp)
    val tint = if (luminance > .56f) Color.Black else Color.White
    val veil = if (luminance > .56f) Color.White.copy(alpha = .40f) else Color.Black.copy(alpha = .40f)
    Box(modifier.heightIn(max = 280.dp).widthIn(max = 180.dp).aspectRatio(ratio)
        .clip(border).background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .border(2.dp, MaterialTheme.colorScheme.outlineVariant, border)) {
        if (bitmap != null && !bitmap.isRecycled) Image(bitmap.asImageBitmap(), t("Wallpaper crop", "Potongan wallpaper"), Modifier.fillMaxSize())
        else CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp))
        Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween) {
            if (target == WallpaperTarget.Lock) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(width = 54.dp, height = 18.dp).clip(RoundedCornerShape(percent = 50)).background(veil))
                    Box(Modifier.size(width = 72.dp, height = 28.dp).clip(RoundedCornerShape(10.dp)).background(veil))
                }
                Spacer(Modifier.height(20.dp))
            } else {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    repeat(3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(3) { Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(veil).border(1.dp, tint.copy(alpha=.6f), RoundedCornerShape(6.dp))) }
                        }
                    }
                }
                Box(Modifier.size(width = 72.dp, height = 18.dp).clip(RoundedCornerShape(percent = 50)).background(veil))
            }
        }
    }
}
