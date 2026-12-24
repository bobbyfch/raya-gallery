package com.limaraya.raya.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore

/**
 * Scoped storage menyembunyikan lokasi EXIF secara default di semua
 * Android yang didukung (API 30+): izin ACCESS_MEDIA_LOCATION saja
 * tidak cukup, URI MediaStore juga harus ditandai require-original
 * agar byte asli (termasuk GPS) terbaca. Tanpa ini deteksi GPS
 * privasi selalu kosong walau izin diberikan.
 *
 * Hanya untuk pembacaan metadata lokasi yang memang diminta pengguna
 * (detail, pindai privasi, salinan berbagi yang mempertahankan GPS).
 * Jalur thumbnail/grid tidak memakai ini.
 */
internal fun shouldRequireOriginal(authority: String?, mediaLocationGranted: Boolean): Boolean =
    mediaLocationGranted && authority == MediaStore.AUTHORITY

internal fun originalMediaUri(context: Context, uri: Uri): Uri {
    val granted = context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (!shouldRequireOriginal(uri.authority, granted)) return uri
    // Izin bisa dicabut di antara cek dan buka; kegagalan jatuh ke URI
    // biasa (metadata ter-redact) daripada menggagalkan pembacaan.
    return runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri)
}
