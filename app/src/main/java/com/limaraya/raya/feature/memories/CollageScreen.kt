package com.limaraya.raya.feature.memories

import com.limaraya.raya.data.t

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// (label English, label Indonesia, warna) untuk contentDescription.
private val collageBackgrounds: List<Triple<String, String, Color>> = listOf(
    Triple("White", "Putih", Color.White),
    Triple("Black", "Hitam", Color.Black),
    Triple("Limaraya blue", "Biru Limaraya", Color(0xFF3D5A99)),
    Triple("Burgundy", "Burgundy", Color(0xFF7A2E3F)),
    Triple("Olive", "Olive", Color(0xFF6B7248)),
    Triple("Cream", "Krem", Color(0xFFF3EAD8)),
)

private const val MIN_PHOTOS = 2
private const val MAX_PHOTOS = 9
private const val CANVAS_PX = 2048

/**
 * Kolase: pilih 2–9 foto (urutan ketuk = urutan tampil), atur kolom,
 * jarak, dan warna latar, lalu render bitmap 2048×2048 dan simpan ke
 * Pictures/Raya lewat MediaStore. Video tidak ikut dipilih.
 */
@Composable
fun CollageScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photos = remember(items) { items.filter { !it.isVideo } }

    // Urutan pilihan dipertahankan apa adanya.
    var selectedKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    val photosByKey = remember(photos) { photos.associateBy { it.key } }
    val selected = remember(selectedKeys, photosByKey) {
        selectedKeys.mapNotNull { photosByKey[it] }
    }
    var columns by remember { mutableStateOf(3) }
    var gapDp by remember { mutableStateOf(8f) }
    var background by remember { mutableStateOf(collageBackgrounds.first().third) }
    var saving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                RayaIcon(
                    R.drawable.ic_arrow_back,
                    contentDescription = t("Back", "Kembali"),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    t("Collage", "Kolase"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    t(
                        "${selected.size} of $MAX_PHOTOS photos selected",
                        "${selected.size} dari $MAX_PHOTOS foto dipilih",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = {
                    if (saving) return@Button
                    saving = true
                    errorMessage = null
                    statusMessage = null
                    val toRender = selected
                    val cols = columns
                    val gapPx = (gapDp * CANVAS_PX / 360f).toInt()
                    val bg = background
                    scope.launch {
                        val result = try {
                            Result.success(
                                withContext(Dispatchers.IO) {
                                    renderAndSaveCollage(
                                        context, toRender, cols, gapPx, bg,
                                    )
                                },
                            )
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                        saving = false
                        result.onSuccess {
                            statusMessage = t(
                                "Collage saved to Pictures/Raya.",
                                "Kolase tersimpan di Pictures/Raya.",
                            )
                            onSaved()
                        }.onFailure { e ->
                            errorMessage = t(
                                "Couldn't save the collage: ",
                                "Gagal menyimpan kolase: ",
                            ) + (e.message ?: t(
                                "unknown error",
                                "kesalahan tidak diketahui",
                            ))
                        }
                    }
                },
                enabled = selected.size >= MIN_PHOTOS && !saving,
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(t("Saving…", "Menyimpan…"))
                } else {
                    Text(t("Save", "Simpan"))
                }
            }
        }

        if (photos.isEmpty()) {
            EmptyState(
                title = t("No photos", "Tidak ada foto"),
                message = t(
                    "A collage needs photos, and this gallery has none " +
                        "to pick yet.",
                    "Kolase butuh foto, dan galeri ini belum punya foto " +
                        "yang bisa dipilih.",
                ),
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            CollagePreview(
                selected = selected,
                columns = columns,
                gapDp = gapDp,
                background = background,
            )

            if (selected.size < MIN_PHOTOS) {
                Text(
                    t(
                        "Pick at least $MIN_PHOTOS photos below to make a collage.",
                        "Pilih minimal $MIN_PHOTOS foto di bawah untuk membuat kolase.",
                    ),
                    Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            statusMessage?.let {
                Text(
                    it,
                    Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            errorMessage?.let {
                Text(
                    it,
                    Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(t("Columns", "Kolom"), style = MaterialTheme.typography.titleSmall)
            Row(
                Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(2, 3).forEach { cols ->
                    FilterChip(
                        selected = columns == cols,
                        onClick = { columns = cols },
                        label = { Text(t("$cols columns", "$cols kolom")) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                t(
                    "Gap between photos: ${gapDp.toInt()}",
                    "Jarak antar foto: ${gapDp.toInt()}",
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            Slider(
                value = gapDp,
                onValueChange = { gapDp = it },
                valueRange = 0f..24f,
                modifier = Modifier.semantics {
                    contentDescription = t(
                        "Gap between photos",
                        "Jarak antar foto",
                    )
                },
            )

            Text(t("Background colour", "Warna latar"), style = MaterialTheme.typography.titleSmall)
            Row(
                Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                collageBackgrounds.forEach { (labelEn, labelId, color) ->
                    val isSelected = background == color
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape,
                            )
                            .clickable { background = color }
                            .semantics {
                                contentDescription =
                                    t("Background $labelEn", "Latar $labelId") +
                                        if (isSelected) {
                                            t(", selected", ", terpilih")
                                        } else {
                                            ""
                                        }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            RayaIcon(
                                R.drawable.ic_check,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = if (color == Color.White ||
                                    color == Color(0xFFF3EAD8)
                                ) {
                                    Color.Black
                                } else {
                                    Color.White
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                t("Choose photos", "Pilih foto"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                t(
                    "Numbers show the order in the collage. Tap again to undo.",
                    "Angka menunjukkan urutan tampil di kolase. Ketuk lagi " +
                        "untuk membatalkan.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))

            // Grid pemilih di dalam scroll: tinggi dibatasi supaya
            // pratinjau dan kontrol tetap terjangkau.
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(photos, key = { it.key }) { item ->
                    val order = selectedKeys.indexOf(item.key)
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .then(
                                if (order >= 0) {
                                    Modifier.border(
                                        3.dp,
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(10.dp),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable {
                                selectedKeys = when {
                                    order >= 0 -> selectedKeys - item.key
                                    selectedKeys.size >= MAX_PHOTOS -> selectedKeys
                                    else -> selectedKeys + item.key
                                }
                                statusMessage = null
                            }
                            .semantics {
                                contentDescription = item.name + when {
                                    order >= 0 -> t(
                                        ", selected, position ${order + 1}",
                                        ", terpilih urutan ${order + 1}",
                                    )
                                    selectedKeys.size >= MAX_PHOTOS -> t(
                                        ", collage is full",
                                        ", kolase sudah penuh",
                                    )
                                    else -> t(
                                        ", tap to select",
                                        ", ketuk untuk memilih",
                                    )
                                }
                            },
                    ) {
                        MediaThumb(
                            item = item,
                            modifier = Modifier.fillMaxSize(),
                            contentDescription = null,
                            cornerRadius = 10,
                        )
                        if (order >= 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${order + 1}",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun CollagePreview(
    selected: List<MediaItem>,
    columns: Int,
    gapDp: Float,
    background: Color,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .padding(gapDp.dp),
    ) {
        if (selected.isEmpty()) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RayaIcon(
                    R.drawable.ic_grid_view,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    t("Collage preview", "Pratinjau kolase"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            return@Box
        }
        val rows = ceil(selected.size.toDouble() / columns).toInt().coerceAtLeast(1)
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(gapDp.dp),
        ) {
            for (row in 0 until rows) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gapDp.dp),
                ) {
                    for (col in 0 until columns) {
                        val index = row * columns + col
                        if (index < selected.size) {
                            MediaThumb(
                                item = selected[index],
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(4.dp)),
                                contentDescription = null,
                                cornerRadius = 4,
                            )
                        } else {
                            Spacer(
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Render + simpan. Dipanggil dari Dispatchers.IO. */
private fun renderAndSaveCollage(
    context: Context,
    photos: List<MediaItem>,
    columns: Int,
    gapPx: Int,
    background: Color,
): Uri {
    val rows = ceil(photos.size.toDouble() / columns).toInt().coerceAtLeast(1)
    val cellW = (CANVAS_PX - gapPx * (columns + 1)) / columns
    val cellH = (CANVAS_PX - gapPx * (rows + 1)) / rows
    require(cellW > 0 && cellH > 0) {
        t(
            "The gap is too large for the canvas.",
            "Jarak terlalu besar untuk kanvas.",
        )
    }

    val bitmap = Bitmap.createBitmap(CANVAS_PX, CANVAS_PX, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        canvas.drawColor(background.toArgb())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        photos.forEachIndexed { index, item ->
            val col = index % columns
            val row = index / columns
            val left = gapPx + col * (cellW + gapPx)
            val top = gapPx + row * (cellH + gapPx)
            val dest = RectF(
                left.toFloat(),
                top.toFloat(),
                (left + cellW).toFloat(),
                (top + cellH).toFloat(),
            )
            val decoded = decodeOriented(context, item.uri, cellW, cellH)
                ?: throw IllegalStateException(
                    t(
                        "Couldn't read ${item.name}.",
                        "Tidak bisa membaca ${item.name}.",
                    ),
                )
            try {
                // Center-crop: ambil rect sumber dengan rasio sel.
                val src = centerCropRect(decoded.width, decoded.height, cellW, cellH)
                canvas.drawBitmap(decoded, src, dest, paint)
            } finally {
                decoded.recycle()
            }
        }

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
    resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    } ?: return null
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

private fun saveToMediaStore(context: Context, bitmap: Bitmap): Uri {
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
