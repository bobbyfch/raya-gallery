package com.limaraya.raya.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast

/**
 * Akses khusus "media management" (MANAGE_MEDIA, Android 12+).
 *
 * Sesudah pengguna memberi akses sekali di pengaturan sistem, permintaan
 * MediaStore yang sama (createTrashRequest/createDeleteRequest/
 * createWriteRequest) selesai tanpa dialog consent Android: IntentSender
 * broker tetap diluncurkan dan langsung kembali RESULT_OK. Jadi jurnal,
 * receipt parsial, dan gerbang tap chunk berikutnya tidak berubah; yang
 * hilang hanya dialog sistemnya. Tanpa akses, perilaku persis seperti
 * sebelumnya.
 *
 * Sumber: Android Developers, "Access media files from shared storage"
 * bagian Media management permission; MediaStore.canManageMedia.
 */
enum class MediaConsentPath {
    /** Akses kelola media aktif: operasi jalan tanpa dialog Android. */
    ManageMedia,

    /** Belum aktif / Android < 12: dialog consent Android seperti biasa. */
    SystemConsent,
}

fun mediaConsentPath(sdkInt: Int, manageMediaGranted: Boolean): MediaConsentPath =
    if (sdkInt >= Build.VERSION_CODES.S && manageMediaGranted) {
        MediaConsentPath.ManageMedia
    } else {
        MediaConsentPath.SystemConsent
    }

/** True bila akses kelola media sedang diberikan ke Raya. */
fun canManageMedia(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        runCatching { MediaStore.canManageMedia(context) }.getOrDefault(false)

fun mediaConsentPath(context: Context): MediaConsentPath =
    mediaConsentPath(Build.VERSION.SDK_INT, canManageMedia(context))

/**
 * Buka halaman sistem "Media management apps" untuk Raya; bila intent
 * tidak tersedia di perangkat, jatuh ke pengaturan aplikasi.
 */
fun openManageMediaSettings(context: Context) {
    val manage = Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }
    runCatching { context.startActivity(manage) }.onFailure {
        val opened = runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ),
            )
        }.isSuccess
        if (!opened) Toast.makeText(context, t(
            "Could not open system settings.", "Pengaturan sistem tidak dapat dibuka."),
            Toast.LENGTH_SHORT).show()
    }
}
