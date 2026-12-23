package com.limaraya.raya.ui.components

import android.app.Activity
import android.content.Context
import android.content.ClipData
import android.content.ComponentName
import android.widget.Toast
import com.limaraya.raya.MainActivity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.limaraya.raya.data.MediaItem

/** Launcher untuk request sistem (trash/restore/delete permanen). */
@Composable
fun rememberMediaRequestLauncher(onDone: (Boolean) -> Unit): (IntentSenderRequest?) -> Unit {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result -> onDone(result.resultCode == Activity.RESULT_OK) }
    return remember(launcher) { { request -> if (request != null) launcher.launch(request) } }
}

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

/** Buka dengan aplikasi lain. */
fun openWith(context: Context, item: MediaItem) {
    val mime = item.mimeType.ifBlank { if (item.isVideo) "video/*" else "image/*" }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(item.uri, mime)
        clipData = ClipData.newRawUri("Raya media", item.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        val chooser = Intent.createChooser(intent, com.limaraya.raya.data.t("Open with", "Buka dengan"))
            .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java)))
        context.startActivity(chooser)
    }.onFailure {
        Toast.makeText(context, com.limaraya.raya.data.t(
            "No viewer is available, or the file access has expired.",
            "Tidak ada penampil yang tersedia, atau akses berkas telah berakhir."),
            Toast.LENGTH_SHORT).show()
    }
}

/** Jadikan wallpaper lewat pemilih sistem. */
fun setWallpaper(context: Context, item: MediaItem) {
    if (item.isVideo) return
    val mime = item.mimeType.ifBlank { "image/*" }
    val intent = Intent(Intent.ACTION_ATTACH_DATA).apply {
        setDataAndType(item.uri, mime)
        putExtra("mimeType", mime)
        // Carry the narrowly scoped read grant to the wallpaper provider.
        clipData = ClipData.newRawUri("Raya photo", item.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, com.limaraya.raya.data.t("Set as wallpaper", "Jadikan wallpaper")))
    }.onFailure {
        Toast.makeText(context, com.limaraya.raya.data.t(
            "Wallpaper picker is unavailable, or the photo cannot be read.",
            "Pemilih wallpaper tidak tersedia, atau fotonya tidak dapat dibaca."),
            Toast.LENGTH_SHORT).show()
    }
}

fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
        Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ),
        )
    }
}
