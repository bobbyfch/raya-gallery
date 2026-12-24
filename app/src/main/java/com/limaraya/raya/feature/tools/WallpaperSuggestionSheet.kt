package com.limaraya.raya.feature.tools

import android.app.WallpaperManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.FileProvider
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.PriorityQueue
import java.util.UUID

private data class WallpaperSuggestion(val item: MediaItem, val fit: Float,
                                       val lock: WallpaperZoneChoice, val home: WallpaperZoneChoice) {
    fun choice(target: WallpaperTarget) = if (target == WallpaperTarget.Lock) lock else home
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
            result.add(WallpaperSuggestion(item, fit, lock, home))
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
    } catch (_: Exception) { null }
    finally { if (!kept) source.recycle() }
}

private data class WallpaperCopy(val file: File, val uri: Uri)

/** A separate metadata-free crop lives briefly in the existing scoped FileProvider cache. */
private fun makeWallpaperCopy(context: Context, item: MediaItem, ratio: Float, offset: Float): WallpaperCopy? {
    val image = cropWallpaper(context, item, ratio, WALLPAPER_EXPORT_EDGE, offset) ?: return null
    var output: File? = null
    return try {
        val dir = File(context.cacheDir, "share/wallpaper").apply { mkdirs() }
        val now = System.currentTimeMillis()
        dir.listFiles()?.filter { it.name.startsWith("raya-wallpaper-") && now - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
        val file = File(dir, "raya-wallpaper-${UUID.randomUUID()}.jpg")
        output = file
        file.outputStream().use { require(image.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
        require(file.length() in 1..15_000_000L)
        WallpaperCopy(file, FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
    } catch (_: Exception) { output?.delete(); null }
    finally { image.recycle() }
}

private fun launchWallpaperChooser(context: Context, uri: Uri): Boolean {
    fun grant(intent: Intent) = intent.apply {
        clipData = ClipData.newRawUri("Raya wallpaper", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val opened = runCatching {
        val intent = WallpaperManager.getInstance(context).getCropAndSetWallpaperIntent(uri)
        context.startActivity(grant(intent))
    }.isSuccess
    if (opened) return true
    // Some launchers supply their own attach-data wallpaper picker. Never set
    // directly and never claim which destination that launcher supports.
    return runCatching {
        val fallback = grant(Intent(Intent.ACTION_ATTACH_DATA).setDataAndType(uri, "image/jpeg").putExtra("mimeType", "image/jpeg"))
        context.startActivity(Intent.createChooser(fallback, t("Set wallpaper", "Jadikan wallpaper")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }.isSuccess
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
    val preview by produceState<Bitmap?>(null, chosen, ratio, alignment) {
        value = null
        val item = chosen?.item ?: return@produceState
        val image = withContext(Dispatchers.IO) { cropWallpaper(app, item, ratio, WALLPAPER_PREVIEW_EDGE, alignment) }
        value = image
        awaitDispose { image?.recycle() }
    }
    val colors = MaterialTheme.colorScheme
    val ready = chosen != null && preview != null && !busy
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), dragHandle = null) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.94f).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Wallpaper suggestions", "Saran wallpaper"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss, enabled = !busy) { RayaIcon(R.drawable.ic_close, t("Close", "Tutup")) }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                item {
                    FilterChip(selected = target == WallpaperTarget.Lock, enabled = !busy, onClick = {
                        target = WallpaperTarget.Lock; manualOffset = null
                    }, label = { Text(t("Lock screen", "Layar kunci")) })
                }
                item {
                    FilterChip(selected = target == WallpaperTarget.Home, enabled = !busy, onClick = {
                        target = WallpaperTarget.Home; manualOffset = null
                    }, label = { Text(t("Home screen", "Layar utama")) })
                }
            }
            if (suggestions == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator()
                    Text(t("Looking for well-framed photos…", "Mencari foto yang pas…"))
                }
            } else if (ranked.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    RayaIcon(R.drawable.ic_wallpaper, null, Modifier.size(40.dp), tint = colors.onSurfaceVariant)
                    Text(if (scanFailed) t("Couldn't find suggestions", "Saran belum tersedia") else t("No suitable photos yet", "Belum ada foto yang pas"),
                        style = MaterialTheme.typography.titleMedium)
                    Text(t("Choose wallpaper from any ordinary photo in its info menu.",
                        "Pilih wallpaper dari menu Info foto biasa."), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            } else LazyVerticalGrid(columns = GridCells.Adaptive(108.dp), modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t("Screen preview · approximate", "Pratinjau layar · perkiraan"), style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant)
                        PhoneWallpaperPreview(preview, ratio, target, chosen?.choice(target)?.zone?.luminance ?: .5f)
                        val fitWidth = chosen?.item?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: ratio
                        if (kotlin.math.abs(fitWidth - ratio) > .03f) {
                            val across = fitWidth > ratio
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                item {
                                    FilterChip(selected = manualOffset == null, enabled = !busy, onClick = { manualOffset = null },
                                        label = { Text(t("Auto", "Otomatis")) })
                                }
                                items(count = 3) { index ->
                                    val offset = listOf(0f, .5f, 1f)[index]
                                    val label = if (across) listOf(t("Left", "Kiri"), t("Center", "Tengah"), t("Right", "Kanan"))[index]
                                        else listOf(t("Top", "Atas"), t("Center", "Tengah"), t("Bottom", "Bawah"))[index]
                                    FilterChip(selected = manualOffset == offset, enabled = !busy, onClick = { manualOffset = offset },
                                        label = { Text(label) })
                                }
                            }
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(t("For your screen", "Untuk layarmu"), style = MaterialTheme.typography.titleMedium)
                }
                items(ranked, key = { it.item.photoPickerIdentity() }) { option ->
                    val selected = option == chosen
                    val shape = MaterialTheme.shapes.medium
                    Column(Modifier.clip(shape).selectable(selected, enabled = !busy, role = Role.RadioButton) {
                        selectedKey = option.item.photoPickerIdentity(); manualOffset = null
                    }) {
                        Box(Modifier.fillMaxWidth().aspectRatio(.8f).clip(shape)) {
                            MediaThumb(option.item, Modifier.fillMaxSize(), contentDescription = option.item.name, animateGif = false)
                            if (selected) Box(Modifier.fillMaxSize().border(3.dp, colors.primary, shape))
                        }
                        Text(if (option.item.key in favorites) t("Favorite", "Favorit")
                            else if (option.choice(target).zone.texture < .09f) t("Calm area", "Ruang tenang")
                            else t("Fits screen", "Pas layar"), style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp), maxLines = 1)
                    }
                }
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
            if (chosen != null) {
                Text(t("Choose the final screen and crop in Android's wallpaper picker.",
                    "Pilih layar dan potongan akhir di pemilih wallpaper Android."), style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant)
                Button(enabled = ready, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 48.dp), onClick = {
                    val item = chosen.item
                    val offset = alignment
                    busy = true
                    scope.launch {
                        var copy: WallpaperCopy? = null
                        var handedOff = false
                        fun live() = !latestReview && currentCheck(item) && latestItems.any { it.photoPickerIdentity() == item.photoPickerIdentity() }
                        try {
                            if (!live() || !pickerSourcesCurrent(app, listOf(item))) {
                                message = t("Photo is no longer available.", "Foto tidak tersedia lagi.")
                                return@launch
                            }
                            withContext(Dispatchers.IO) { copy = makeWallpaperCopy(app, item, ratio, offset) }
                            val output = copy
                            if (output == null || !live() || !pickerSourcesCurrent(app, listOf(item))) {
                                message = t("Couldn't prepare this wallpaper.", "Wallpaper belum bisa disiapkan.")
                                return@launch
                            }
                            handedOff = launchWallpaperChooser(context, output.uri)
                            if (handedOff) onDismiss()
                            else message = t("No wallpaper picker on this device.", "Pemilih wallpaper tidak tersedia.")
                        } finally {
                            if (!handedOff) copy?.file?.delete()
                            busy = false
                        }
                    }
                }) { Text(if (busy) t("Preparing…", "Menyiapkan…") else t("Set wallpaper", "Jadikan wallpaper")) }
            }
        }
    }
}

@Composable
private fun PhoneWallpaperPreview(bitmap: Bitmap?, ratio: Float, target: WallpaperTarget, luminance: Float) {
    val border = RoundedCornerShape(24.dp)
    val tint = if (luminance > .56f) Color.Black else Color.White
    val veil = if (luminance > .56f) Color.White.copy(alpha = .40f) else Color.Black.copy(alpha = .40f)
    Box(Modifier.heightIn(max = 280.dp).widthIn(max = 180.dp).aspectRatio(ratio)
        .clip(border).background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .border(2.dp, MaterialTheme.colorScheme.outlineVariant, border)) {
        if (bitmap != null && !bitmap.isRecycled) Image(bitmap.asImageBitmap(), t("Wallpaper crop", "Potongan wallpaper"), Modifier.fillMaxSize())
        else CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp))
        Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween) {
            if (target == WallpaperTarget.Lock) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(t("Clock area", "Area jam"), color = tint, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.background(veil, RoundedCornerShape(8.dp)).padding(6.dp))
                    Text(t("Widgets", "Widget"), color = tint, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.background(veil, RoundedCornerShape(8.dp)).padding(5.dp))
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
                Text(t("App area", "Area aplikasi"), color = tint, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.background(veil, RoundedCornerShape(8.dp)).padding(5.dp))
            }
        }
    }
}
