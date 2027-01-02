package com.limaraya.raya.ui.components

import android.content.Context
import android.content.ClipData
import android.content.ComponentName
import android.widget.Toast
import com.limaraya.raya.MainActivity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import com.limaraya.raya.data.MediaItem
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput

fun trashRequest(context: Context, items: List<MediaItem>, trash: Boolean): IntentSenderRequest? {
    val valid = items.filter { it.id >= 0 }
    if (valid.isEmpty()) return null
    return runCatching {
        val pending = MediaStore.createTrashRequest(
            context.contentResolver,
            valid.map { it.uri },
            trash,
        )
        IntentSenderRequest.Builder(pending.intentSender).build()
    }.getOrNull()
}

fun deleteRequest(context: Context, items: List<MediaItem>): IntentSenderRequest? {
    val valid = items.filter { it.id >= 0 }
    if (valid.isEmpty()) return null
    return runCatching {
        val pending = MediaStore.createDeleteRequest(
            context.contentResolver,
            valid.map { it.uri },
        )
        IntentSenderRequest.Builder(pending.intentSender).build()
    }.getOrNull()
}

/**
 * Chooser yang grant bacanya benar-benar sampai ke penerima: izin URI harus
 * ada di intent chooser luar juga, bukan hanya intent di dalamnya, dan Raya
 * sendiri dikeluarkan dari daftar agar tidak jadi tujuan dirinya.
 */
internal fun chooserWithGrant(
    context: Context,
    intent: Intent,
    title: CharSequence?,
    uris: List<Uri>,
): Intent {
    val chooser = Intent.createChooser(intent, title)
    if (uris.isNotEmpty()) {
        val clip = ClipData.newRawUri("Raya media", uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        chooser.clipData = clip
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    chooser.putExtra(
        Intent.EXTRA_EXCLUDE_COMPONENTS,
        arrayOf(ComponentName(context, MainActivity::class.java)),
    )
    return chooser
}

/** Buka dengan aplikasi lain. */
fun openWith(context: Context, item: MediaItem) {
    val mime = item.mimeType.ifBlank { if (item.isVideo) "video/*" else "image/*" }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(item.uri, mime)
        clipData = ClipData.newRawUri("Raya media", item.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(chooserWithGrant(
            context, intent,
            com.limaraya.raya.data.t("Open with", "Buka dengan"),
            listOf(item.uri),
        ))
    }.onFailure {
        Toast.makeText(context, com.limaraya.raya.data.t(
            "No viewer is available, or the file access has expired.",
            "Tidak ada penampil yang tersedia, atau akses berkas telah berakhir."),
            Toast.LENGTH_SHORT).show()
    }
}

/**
 * Jadikan wallpaper lewat jalur resmi sistem: intent crop-and-set dari
 * WallpaperManager, yang hanya ditangani pemilih wallpaper. Intent generik
 * ACTION_ATTACH_DATA tidak dipakai karena aplikasi chat mendaftarkannya
 * untuk foto profil/kontak. Mengembalikan false bila pemilih sistem tidak
 * tersedia, supaya pemanggil menawarkan pasang langsung.
 */
fun launchWallpaperCrop(context: Context, uri: Uri): Boolean = runCatching {
    val intent = android.app.WallpaperManager.getInstance(context)
        .getCropAndSetWallpaperIntent(uri)
        .apply {
            clipData = ClipData.newRawUri("Raya photo", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(intent)
}.isSuccess

/**
 * Pasang wallpaper langsung ke tujuan eksplisit lewat FLAG_SYSTEM/
 * FLAG_LOCK (API 24+, minSdk Raya 30). Jalur ini yang menghormati
 * pilihan layar utama/kunci/keduanya di semua skin; intent crop
 * sistem tidak membawa tujuan dan OEM bebas mengabaikannya.
 * Carousel/majalah layar kunci OEM (mis. HyperOS) bisa menimpa
 * hasil layar kunci sesudahnya; itu di luar kendali API resmi.
 */


/** Putar bitmap sesuai EXIF agar wallpaper/cetak tidak menyamping. */
private fun orientBitmap(
    context: Context, uri: Uri, bitmap: android.graphics.Bitmap,
): android.graphics.Bitmap {
    val orientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use {
            androidx.exifinterface.media.ExifInterface(it).getAttributeInt(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL,
            )
        }
    }.getOrNull() ?: return bitmap
    val matrix = android.graphics.Matrix()
    when (orientation) {
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        else -> return bitmap
    }
    val rotated = android.graphics.Bitmap.createBitmap(
        bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true,
    )
    if (rotated != bitmap) bitmap.recycle()
    return rotated
}

internal suspend fun setWallpaperDirect(
    context: Context,
    uri: Uri,
    destination: com.limaraya.raya.data.WallpaperDestination,
    zoom: Float = 1f,
    panX: Float = 0f,
    panY: Float = 0f,
): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    // Decode terbatas lalu setBitmap: setStream berkas raksasa/SVG
    // bisa membuat layanan wallpaper OEM (HyperOS) crash/menolak.
    runCatching {
        val manager = android.app.WallpaperManager.getInstance(context)
        if (!manager.isWallpaperSupported || !manager.isSetWallpaperAllowed) {
            return@runCatching false
        }
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching false
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 2048) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(
                it, null,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
            )
        } ?: return@runCatching false
        val bitmap = orientBitmap(context, uri, decoded)
        try {
            val metrics = context.resources.displayMetrics
            val aspect = metrics.widthPixels.toFloat() / metrics.heightPixels
            val cropW = minOf(bitmap.width, (bitmap.height * aspect / zoom).toInt())
                .coerceAtLeast(1)
            val cropH = minOf(bitmap.height, (cropW / aspect).toInt()).coerceAtLeast(1)
            val left = ((bitmap.width - cropW) / 2f - panX * bitmap.width / 2f)
                .toInt().coerceIn(0, bitmap.width - cropW)
            val top = ((bitmap.height - cropH) / 2f - panY * bitmap.height / 2f)
                .toInt().coerceIn(0, bitmap.height - cropH)
            val id = manager.setBitmap(
                bitmap,
                android.graphics.Rect(left, top, left + cropW, top + cropH),
                true,
                com.limaraya.raya.data.wallpaperDestinationFlags(destination),
            )
            id != 0
        } finally {
            bitmap.recycle()
        }
    }.getOrDefault(false)
}

fun openAppSettings(context: Context) {
    val opened = runCatching {
        context.startActivity(
        Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ),
        )
    }.isSuccess
    if (!opened) Toast.makeText(context, com.limaraya.raya.data.t(
        "Could not open app settings.", "Pengaturan aplikasi tidak dapat dibuka."),
        Toast.LENGTH_SHORT).show()
}

/**
 * Pratinjau wallpaper: geser + zoom di bingkai rasio layar, pilih
 * tujuan, baru pasang. Standar galeri sekarang, bukan pasang buta.
 */
@androidx.compose.runtime.Composable
internal fun WallpaperDestinationDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onDestination: (com.limaraya.raya.data.WallpaperDestination, Float, Float, Float) -> Unit,
    onSystemPicker: () -> Unit,
) {
    var destination by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
            com.limaraya.raya.data.WallpaperDestination.Both,
        )
    }
    var zoom by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableFloatStateOf(1f)
    }
    var panX by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableFloatStateOf(0f)
    }
    var panY by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableFloatStateOf(0f)
    }
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val aspect = config.screenWidthDp.toFloat() / config.screenHeightDp
    RayaAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            androidx.compose.material3.Text(
                com.limaraya.raya.data.t("Set as wallpaper", "Jadikan wallpaper"),
            )
        },
        text = {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = androidx.compose.foundation.layout.Arrangement
                    .spacedBy(androidx.compose.ui.unit.Dp(12f)),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            ) {
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier
                        .height(androidx.compose.ui.unit.Dp(340f))
                        .aspectRatio(aspect)
                        .clip(
                            androidx.compose.foundation.shape.RoundedCornerShape(
                                androidx.compose.ui.unit.Dp(16f),
                            ),
                        )
                        .background(
                            androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .pointerInput(Unit) { detectTransformGestures { _, pan, gestureZoom, _ ->
                            zoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                            panX = (panX + pan.x / 600f).coerceIn(-1f, 1f)
                            panY = (panY + pan.y / 600f).coerceIn(-1f, 1f)
                        } },
                ) {
                    coil3.compose.AsyncImage(
                        model = uri,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoom, scaleY = zoom,
                                translationX = panX * 120f, translationY = panY * 120f,
                            ),
                    )
                }
                androidx.compose.material3.Text(
                    com.limaraya.raya.data.t(
                        "Drag to move, pinch to zoom",
                        "Geser untuk memindah, cubit untuk zoom",
                    ),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.foundation.layout.Row(
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement
                        .spacedBy(androidx.compose.ui.unit.Dp(8f)),
                ) {
                    listOf(
                        com.limaraya.raya.data.WallpaperDestination.Home to
                            com.limaraya.raya.data.t("Home", "Utama"),
                        com.limaraya.raya.data.WallpaperDestination.Lock to
                            com.limaraya.raya.data.t("Lock", "Kunci"),
                        com.limaraya.raya.data.WallpaperDestination.Both to
                            com.limaraya.raya.data.t("Both", "Keduanya"),
                    ).forEach { (dest, label) ->
                        androidx.compose.material3.FilterChip(
                            selected = destination == dest,
                            onClick = { destination = dest },
                            label = { androidx.compose.material3.Text(label) },
                        )
                    }
                }
                androidx.compose.material3.TextButton(onClick = onSystemPicker) {
                    androidx.compose.material3.Text(
                        com.limaraya.raya.data.t(
                            "Crop in system picker",
                            "Potong di pemilih sistem",
                        ),
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = { onDestination(destination, zoom, panX, panY) },
            ) {
                androidx.compose.material3.Text(
                    com.limaraya.raya.data.t("Set", "Pasang"),
                )
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                androidx.compose.material3.Text(
                    com.limaraya.raya.data.t("Cancel", "Batal"),
                )
            }
        },
    )
}

/**
 * Jadikan foto kontak: ACTION_ATTACH_DATA memang intent resminya di
 * sini (berbeda dari wallpaper yang punya intent khusus), dengan
 * crop persegi yang diminta aplikasi kontak.
 */
fun launchContactPhoto(context: Context, uri: Uri): Boolean = runCatching {
    val intent = Intent(Intent.ACTION_ATTACH_DATA).apply {
        setDataAndType(uri, "image/*")
        putExtra("mimeType", "image/*")
        putExtra("crop", "true")
        putExtra("aspectX", 1)
        putExtra("aspectY", 1)
        clipData = ClipData.newRawUri("Raya photo", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null).apply {
        clipData = ClipData.newRawUri("Raya photo", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    })
}.isSuccess

/** Cetak foto lewat PrintManager sistem; decode terbatas 4096px. */
fun printPhoto(context: Context, uri: Uri, jobName: String): Boolean = runCatching {
    val manager = context.getSystemService(android.print.PrintManager::class.java)
        ?: return@runCatching false
    val adapter = object : android.print.PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: android.print.PrintAttributes?,
            newAttributes: android.print.PrintAttributes?,
            cancellationSignal: android.os.CancellationSignal?,
            callback: LayoutResultCallback?,
            extras: android.os.Bundle?,
        ) {
            callback?.onLayoutFinished(
                android.print.PrintDocumentInfo.Builder(jobName)
                    .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                    .setPageCount(1).build(),
                true,
            )
        }

        override fun onWrite(
            pages: Array<out android.print.PageRange>?,
            destination: android.os.ParcelFileDescriptor?,
            cancellationSignal: android.os.CancellationSignal?,
            callback: WriteResultCallback?,
        ) {
            val ok = runCatching {
                val bounds = android.graphics.BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                context.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 2480) {
                    sample *= 2
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(
                        it, null,
                        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
                    )
                } ?: return@runCatching false
                val bitmap = orientBitmap(context, uri, decoded)
                val document = android.graphics.pdf.PdfDocument()
                val page = document.startPage(
                    android.graphics.pdf.PdfDocument.PageInfo.Builder(
                        bitmap.width, bitmap.height, 1,
                    ).create(),
                )
                page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                document.finishPage(page)
                java.io.FileOutputStream(destination!!.fileDescriptor).use {
                    document.writeTo(it)
                }
                document.close()
                bitmap.recycle()
                true
            }.getOrDefault(false)
            if (ok) callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
            else callback?.onWriteFailed(null)
        }
    }
    manager.print(jobName, adapter, null)
    true
}.getOrDefault(false)
