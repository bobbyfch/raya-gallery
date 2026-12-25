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

/** Pasang wallpaper langsung tanpa pemilih; butuh izin SET_WALLPAPER. */
internal suspend fun setWallpaperDirect(
    context: Context,
    uri: Uri,
    destination: com.limaraya.raya.data.WallpaperDestination,
): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    runCatching {
        val stream = context.contentResolver.openInputStream(uri) ?: return@runCatching false
        stream.use {
            android.app.WallpaperManager.getInstance(context).setStream(
                it, null, true,
                com.limaraya.raya.data.wallpaperDestinationFlags(destination),
            )
        }
        true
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
