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

fun trashRequest(context: Context, items: List<MediaItem>, trash: Boolean): IntentSenderRequest? {
    if (items.isEmpty()) return null
    val pending = MediaStore.createTrashRequest(
        context.contentResolver,
        items.map { it.uri },
        trash,
    )
    return IntentSenderRequest.Builder(pending.intentSender).build()
}

fun deleteRequest(context: Context, items: List<MediaItem>): IntentSenderRequest? {
    if (items.isEmpty()) return null
    val pending = MediaStore.createDeleteRequest(
        context.contentResolver,
        items.map { it.uri },
    )
    return IntentSenderRequest.Builder(pending.intentSender).build()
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

internal suspend fun setWallpaperDirect(
    context: Context,
    uri: Uri,
    destination: com.limaraya.raya.data.WallpaperDestination,
): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    runCatching {
        val manager = android.app.WallpaperManager.getInstance(context)
        if (!manager.isWallpaperSupported || !manager.isSetWallpaperAllowed) {
            return@runCatching false
        }
        val stream = context.contentResolver.openInputStream(uri) ?: return@runCatching false
        val id = stream.use {
            manager.setStream(
                it, null, true,
                com.limaraya.raya.data.wallpaperDestinationFlags(destination),
            )
        }
        id != 0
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
 * Dialog tujuan wallpaper: layar utama, layar kunci, keduanya, atau
 * potong di pemilih sistem. Tujuan eksplisit dipasang langsung agar
 * pilihan benar-benar ditepati; pemilih sistem tidak membawa tujuan.
 */
@androidx.compose.runtime.Composable
internal fun WallpaperDestinationDialog(
    onDismiss: () -> Unit,
    onDestination: (com.limaraya.raya.data.WallpaperDestination) -> Unit,
    onSystemPicker: () -> Unit,
) {
    RayaAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            androidx.compose.material3.Text(
                com.limaraya.raya.data.t("Set as wallpaper", "Jadikan wallpaper"),
            )
        },
        text = {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(androidx.compose.ui.unit.Dp(2f)),
            ) {
                listOf(
                    com.limaraya.raya.data.WallpaperDestination.Home to
                        com.limaraya.raya.data.t("Home screen", "Layar utama"),
                    com.limaraya.raya.data.WallpaperDestination.Lock to
                        com.limaraya.raya.data.t("Lock screen", "Layar kunci"),
                    com.limaraya.raya.data.WallpaperDestination.Both to
                        com.limaraya.raya.data.t("Home and lock screen", "Layar utama dan kunci"),
                ).forEach { (destination, label) ->
                    androidx.compose.material3.TextButton(
                        onClick = { onDestination(destination) },
                    ) { androidx.compose.material3.Text(label) }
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
        confirmButton = {},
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
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 4096) {
                    sample *= 2
                }
                val bitmap = context.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(
                        it, null,
                        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
                    )
                } ?: return@runCatching false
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
