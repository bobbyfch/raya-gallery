package com.limaraya.raya.feature.memories

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.limaraya.raya.R
import com.limaraya.raya.data.CollageLayout
import com.limaraya.raya.data.CollageRatio
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.collageLayouts
import com.limaraya.raya.data.collagePixelCells
import com.limaraya.raya.data.swapCollageSlots
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val collageBackgrounds = listOf(
    Triple("White", "Putih", Color.White),
    Triple("Black", "Hitam", Color.Black),
    Triple("Limaraya blue", "Biru Limaraya", Color(0xFF3D5A99)),
    Triple("Burgundy", "Burgundi", Color(0xFF7A2E3F)),
    Triple("Olive", "Zaitun", Color(0xFF6B7248)),
    Triple("Cream", "Krem", Color(0xFFF3EAD8)),
)

private const val MAX_PHOTOS = 9
private const val PAGE_SIZE = 12

@Composable
fun CollageScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photos = remember(items) { items.filter { !it.isVideo && !it.trashed }.distinctBy { it.key } }
    val photosByKey = remember(photos) { photos.associateBy { it.key } }
    var selectedKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    val selected = remember(selectedKeys, photosByKey) { selectedKeys.mapNotNull(photosByKey::get) }
    var ratio by remember { mutableStateOf(CollageRatio.Square) }
    var layoutId by remember(selected.size) { mutableStateOf<String?>(null) }
    val templates = remember(selected.size, ratio) { collageLayouts(selected.size, ratio) }
    val layout = templates.firstOrNull { it.id == layoutId } ?: templates.firstOrNull()
    var page by remember(selected.size, ratio) { mutableIntStateOf(0) }
    val pageCount = (templates.size + PAGE_SIZE - 1) / PAGE_SIZE
    var activePhoto by remember(selected.size) { mutableIntStateOf(0) }
    var gap by remember { mutableFloatStateOf(2f) }
    var background by remember { mutableStateOf(Color.White) }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf(false) }
    BackHandler(enabled = saving) {}

    fun swap(from: Int, to: Int) {
        if (saving || from !in selected.indices || to !in selected.indices || from == to) return
        selectedKeys = swapCollageSlots(selected.map { it.key }, from, to)
        activePhoto = to
        status = null
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = !saving) {
                RayaIcon(R.drawable.ic_arrow_back, t("Back", "Kembali"))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    t("Collage", "Kolase"),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    t("${selected.size}/$MAX_PHOTOS photos", "${selected.size}/$MAX_PHOTOS foto"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                enabled = layout != null && !saving,
                onClick = {
                    val template = layout ?: return@Button
                    if (saving) return@Button
                    saving = true
                    status = null
                    val export = selected
                    val format = ratio
                    val border = gap
                    val color = background
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                renderAndSaveCollage(context, export, template, format, border, color)
                            }
                            status = t("Saved to Pictures/Raya.", "Tersimpan di Pictures/Raya.")
                            error = false
                            onSaved()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            status = t(
                                "Couldn't save. Check that the photos are still available.",
                                "Gagal menyimpan. Pastikan semua foto masih bisa dibuka.",
                            )
                            error = true
                        } finally {
                            saving = false
                        }
                    }
                },
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else Text(t("Save", "Simpan"))
            }
        }

        if (photos.size < 2) {
            EmptyState(
                title = t("Need two photos", "Butuh dua foto"),
                message = t("Add another photo to start a collage.", "Tambahkan foto untuk mulai membuat kolase."),
                modifier = Modifier.weight(1f),
                icon = R.drawable.ic_dashboard,
            )
            return@Column
        }
        // One virtualized scroll container: controls and a 10k-photo library
        // remain reachable without nested scrolling or composing offscreen images.
        LazyVerticalGrid(
            columns = GridCells.Adaptive(92.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (layout != null) {
                item(key = "preview", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            CollageRatio.entries.forEach { option ->
                                FilterChip(
                                    selected = option == ratio,
                                    enabled = !saving,
                                    onClick = { ratio = option; status = null },
                                    label = { Text("${option.x}:${option.y}") },
                                )
                            }
                        }
                        Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                            CollagePreview(
                                selected, layout, ratio, gap, background, activePhoto, saving,
                                onSelect = { activePhoto = it },
                                onSwap = ::swap,
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                t("Photo", "Foto") + " ${activePhoto + 1}",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            TextButton(onClick = { swap(activePhoto, activePhoto - 1) }, enabled = !saving && activePhoto > 0) {
                                Text(t("Earlier", "Majukan"))
                            }
                            TextButton(onClick = { swap(activePhoto, activePhoto + 1) }, enabled = !saving && activePhoto < selected.lastIndex) {
                                Text(t("Later", "Mundurkan"))
                            }
                        }
                        Text(
                            t("Hold and drag a photo to swap it.", "Tahan dan geser foto untuk menukar posisi."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        status?.let {
                            Text(
                                it, Modifier.padding(top = 8.dp),
                                color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                item(key = "templates", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                t("Layouts", "Tata letak") + " · ${templates.size}",
                                Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (pageCount > 1) {
                                TextButton(onClick = { page-- }, enabled = !saving && page > 0) { Text(t("Prev", "Sebelum")) }
                                Text("${page + 1}/$pageCount", style = MaterialTheme.typography.labelSmall)
                                TextButton(onClick = { page++ }, enabled = !saving && page < pageCount - 1) { Text(t("Next", "Lanjut")) }
                            }
                        }
                        val first = page * PAGE_SIZE
                        val visible = templates.subList(first, minOf(first + PAGE_SIZE, templates.size))
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(visible, key = { it.id }) { candidate ->
                                val active = candidate.id == layout.id
                                val shape = RoundedCornerShape(10.dp)
                                Box(
                                    Modifier.size(60.dp)
                                        .clip(shape)
                                        .border(
                                            if (active) 2.dp else 1.dp,
                                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape,
                                        )
                                        .selectable(active, enabled = !saving, role = Role.RadioButton) {
                                            layoutId = candidate.id
                                            status = null
                                        }
                                        .semantics {
                                            contentDescription = t("Layout", "Tata letak") + " ${first + visible.indexOf(candidate) + 1}"
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val outline = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                                    CollageSlots(
                                        layout = candidate,
                                        gap = 4f,
                                        modifier = Modifier.widthIn(max = 42.dp).fillMaxWidth().aspectRatio(1f),
                                    ) {
                                        candidate.cells.forEach { Box(Modifier.background(outline, RoundedCornerShape(1.dp))) }
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "finish", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Text(t("Spacing", "Jarak"), style = MaterialTheme.typography.titleSmall)
                        Slider(value = gap, onValueChange = { gap = it; status = null }, valueRange = 0f..4f, enabled = !saving,
                            modifier = Modifier.semantics { contentDescription = t("Photo spacing", "Jarak foto") })
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            collageBackgrounds.forEach { (en, id, color) ->
                                val chosen = color == background
                                Box(
                                    Modifier.size(48.dp).clip(CircleShape).background(color)
                                        .border(if (chosen) 3.dp else 1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        .selectable(chosen, enabled = !saving, role = Role.RadioButton) {
                                            background = color
                                            status = null
                                        }.semantics { contentDescription = t(en, id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (chosen) RayaIcon(
                                        R.drawable.ic_check, null, Modifier.size(20.dp),
                                        tint = if (color == Color.White || color == collageBackgrounds.last().third) Color.Black else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item(key = "photos-heading", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 10.dp, bottom = 3.dp)) {
                    Text(t("Photos", "Foto"), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        t("Choose 2–9 photos.", "Pilih 2–9 foto."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(photos, key = { "photo:${it.key}" }) { item ->
                val order = selected.indexOfFirst { it.key == item.key }
                val shape = RoundedCornerShape(10.dp)
                Box(
                    Modifier.aspectRatio(1f).clip(shape)
                        .then(
                            if (order >= 0) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier,
                        )
                        .selectable(
                            selected = order >= 0,
                            enabled = !saving && (order >= 0 || selected.size < MAX_PHOTOS),
                            role = Role.Checkbox,
                        ) {
                            val liveKeys = selected.map { it.key }
                            selectedKeys = if (order >= 0) liveKeys - item.key else liveKeys + item.key
                            status = null
                        }.semantics { contentDescription = item.name },
                ) {
                    MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, animateGif = false)
                    if (order >= 0) NumberBadge(order + 1, Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
            }
        }
    }
}

@Composable
private fun NumberBadge(number: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(23.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(number.toString(), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CollageSlots(
    layout: CollageLayout,
    gap: Float,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth.coerceAtLeast(1)
        val height = constraints.maxHeight.coerceAtLeast(1)
        val areas = collagePixelCells(layout, width, height, gap)
        val measured = measurables.mapIndexed { i, measurable ->
            val area = areas[i]
            measurable.measure(Constraints.fixed(area.right - area.left, area.bottom - area.top))
        }
        layout(width, height) {
            measured.forEachIndexed { i, child -> child.place(areas[i].left, areas[i].top) }
        }
    }
}

@Composable
private fun CollagePreview(
    photos: List<MediaItem>, layout: CollageLayout, ratio: CollageRatio,
    gap: Float, background: Color, active: Int, saving: Boolean,
    onSelect: (Int) -> Unit, onSwap: (Int, Int) -> Unit,
) {
    var dragFrom by remember(layout.id) { mutableIntStateOf(-1) }
    var dragTarget by remember(layout.id) { mutableIntStateOf(-1) }
    val latestSwap by rememberUpdatedState(onSwap)
    val maxWidth = minOf(460f, 360f * ratio.aspect).dp
    CollageSlots(
        layout = layout,
        gap = gap,
        modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth().aspectRatio(ratio.aspect)
            .background(background)
            .pointerInput(layout.id, photos, gap, saving) {
                if (saving) return@pointerInput
                val regions = collagePixelCells(layout, size.width.coerceAtLeast(1), size.height.coerceAtLeast(1), gap)
                fun hit(point: Offset): Int = regions.indexOfFirst {
                    point.x >= it.left && point.x < it.right && point.y >= it.top && point.y < it.bottom
                }
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { point -> dragFrom = hit(point); dragTarget = dragFrom },
                        onDrag = { change, _ ->
                            if (dragFrom >= 0) {
                                change.consume()
                                dragTarget = hit(change.position)
                            }
                        },
                        onDragEnd = {
                            if (dragFrom >= 0 && dragTarget >= 0) latestSwap(dragFrom, dragTarget)
                            dragFrom = -1
                            dragTarget = -1
                        },
                        onDragCancel = { dragFrom = -1; dragTarget = -1 },
                    )
                } finally {
                    dragFrom = -1
                    dragTarget = -1
                }
            },
    ) {
        photos.forEachIndexed { index, item ->
            val isActive = index == active || index == dragTarget
            Box(
                Modifier
                    .selectable(isActive, enabled = !saving, role = Role.Button) { onSelect(index) }
                    .semantics {
                        contentDescription = t("Photo", "Foto") + " ${index + 1}: ${item.name}"
                        customActions = if (saving) emptyList() else buildList {
                            if (index > 0) add(CustomAccessibilityAction(t("Move earlier", "Majukan")) { onSwap(index, index - 1); true })
                            if (index < photos.lastIndex) add(CustomAccessibilityAction(t("Move later", "Mundurkan")) { onSwap(index, index + 1); true })
                        }
                    },
            ) {
                MediaThumb(item, Modifier.fillMaxSize(), contentDescription = null, cornerRadius = 0, animateGif = false)
                if (isActive) Box(Modifier.fillMaxSize().border(2.dp, MaterialTheme.colorScheme.primary))
                NumberBadge(index + 1, Modifier.align(Alignment.BottomEnd).padding(5.dp))
            }
        }
    }
}

/** Preview and JPEG use the same geometry and center crop. */
private suspend fun renderAndSaveCollage(
    context: Context,
    photos: List<MediaItem>,
    layout: CollageLayout,
    ratio: CollageRatio,
    gap: Float,
    background: Color,
): Uri {
    check(layout.cells.size == photos.size)
    val (width, height) = ratio.outputSize()
    val regions = collagePixelCells(layout, width, height, gap)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        canvas.drawColor(background.toArgb())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        photos.forEachIndexed { index, item ->
            coroutineContext.ensureActive()
            val region = regions[index]
            val cellWidth = region.right - region.left
            val cellHeight = region.bottom - region.top
            val image = decodeOriented(context, item.uri, cellWidth, cellHeight)
                ?: error("Couldn't read photo")
            try {
                val source = centerCropRect(image.width, image.height, cellWidth, cellHeight)
                val destination = RectF(region.left.toFloat(), region.top.toFloat(), region.right.toFloat(), region.bottom.toFloat())
                canvas.drawBitmap(image, source, destination, paint)
            } finally {
                image.recycle()
            }
        }
        coroutineContext.ensureActive()
        return saveToMediaStore(context, bitmap)
    } finally {
        bitmap.recycle()
    }
}

private fun centerCropRect(srcW: Int, srcH: Int, destW: Int, destH: Int): Rect {
    val srcRatio = srcW.toFloat() / srcH
    val destRatio = destW.toFloat() / destH
    return if (srcRatio > destRatio) {
        val width = (srcH * destRatio).toInt().coerceIn(1, srcW)
        val left = (srcW - width) / 2
        Rect(left, 0, left + width, srcH)
    } else {
        val height = (srcW / destRatio).toInt().coerceIn(1, srcH)
        val top = (srcH - height) / 2
        Rect(0, top, srcW, top + height)
    }
}

/**
 * Decode hemat memori (inSampleSize) lalu terapkan orientasi EXIF,
 * supaya foto potret dari kamera tidak tampil miring di kolase.
 */
private fun decodeOriented(
    context: Context,
    uri: Uri,
    targetW: Int,
    targetH: Int,
): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val input = resolver.openInputStream(uri) ?: return null
    input.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    // Cap sisi terpanjang hasil decode: panorama ekstrem dulu
    // ter-decode utuh (20000x500) karena syarat AND kedua sisi.
    val maxTarget = maxOf(targetW, targetH) * 2
    while (sample < 128 &&
        maxOf(bounds.outWidth, bounds.outHeight) / sample > maxTarget
    ) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    } ?: return null

    val orientation = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f); matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f); matrix.postScale(-1f, 1f)
        }
        else -> return decoded
    }
    val rotated = Bitmap.createBitmap(
        decoded, 0, 0, decoded.width, decoded.height, matrix, true,
    )
    if (rotated !== decoded) decoded.recycle()
    return rotated
}

private suspend fun saveToMediaStore(context: Context, bitmap: Bitmap): Uri {
    val resolver = context.contentResolver
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "Raya-Kolase-$stamp.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Raya")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(
        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
        values,
    ) ?: throw IllegalStateException(
        t(
            "MediaStore refused the new file.",
            "MediaStore menolak berkas baru.",
        ),
    )
    try {
        val stream = resolver.openOutputStream(uri)
            ?: throw IllegalStateException(
                t(
                    "Couldn't open the destination file.",
                    "Tidak bisa membuka berkas tujuan.",
                ),
            )
        stream.use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) {
                throw IllegalStateException(
                    t(
                        "Couldn't write the collage JPEG.",
                        "Gagal menulis JPEG kolase.",
                    ),
                )
            }
        }
        coroutineContext.ensureActive()
        val done = ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }
        if (resolver.update(uri, done, null, null) <= 0) {
            throw IllegalStateException(
                t(
                    "MediaStore refused to publish the collage.",
                    "MediaStore menolak menerbitkan kolase.",
                ),
            )
        }
        return uri
    } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
    }
}
