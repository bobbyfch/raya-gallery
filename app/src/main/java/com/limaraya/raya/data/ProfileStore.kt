package com.limaraya.raya.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

/**
 * Profil lokal Raya: nama tampilan + avatar, hanya di perangkat ini.
 * Tidak ada akun, tidak diunggah, bisa dihapus kapan pun dari UI.
 */
internal class ProfileStore(context: Context) {
    private val dir = File(context.filesDir, "profile").apply { mkdirs() }
    private val nameFile = File(dir, "name.txt")
    private val builtinFile = File(dir, "avatar-builtin.txt")
    val avatarFile = File(dir, "avatar.jpg")

    companion object {
        /**
         * Avatar bawaan; slug = nama berkas drawable, stabil.
         * Tiga grup seimbang 6/6/6 (Bobby masuk Limaraya, 26 Des 2026)
         * agar grid 3 kolom picker selalu penuh tanpa yatim di tengah.
         */
        val LIMARAYA_AVATARS = listOf(
            "sarah", "kirana", "aluna", "naya", "keira", "bobby")
        val ANIMAL_AVATARS = listOf(
            "cat_orange", "cat_grey", "dog", "panda", "rabbit", "owl")
        val CREATURE_AVATARS = listOf(
            "dragon", "leaf_spirit", "blob", "kitsune", "unicorn", "axolotl")
        val BUILTIN_AVATARS = LIMARAYA_AVATARS + ANIMAL_AVATARS + CREATURE_AVATARS
        const val DEFAULT_BUILTIN = "sarah"
    }

    fun loadName(): String = runCatching {
        nameFile.readText(Charsets.UTF_8).trim().take(60)
    }.getOrDefault("")

    fun saveName(name: String) {
        runCatching { nameFile.writeText(name.trim().take(60), Charsets.UTF_8) }
    }

    fun hasAvatar(): Boolean = avatarFile.isFile && avatarFile.length() > 0

    fun deleteAvatar() { avatarFile.delete() }

    /** Slug avatar bawaan terpilih; null bila foto sendiri yang dipakai. */
    fun loadBuiltinAvatar(): String? = runCatching {
        builtinFile.readText(Charsets.UTF_8).trim().takeIf { it in BUILTIN_AVATARS }
    }.getOrNull()

    fun saveBuiltinAvatar(slug: String) {
        if (slug !in BUILTIN_AVATARS) return
        runCatching { builtinFile.writeText(slug, Charsets.UTF_8) }
    }

    fun clearBuiltinAvatar() { builtinFile.delete() }

    /** Decode terbatas, putar sesuai EXIF, crop tengah persegi, simpan 512px. */
    fun saveAvatarFrom(context: Context, uri: Uri): Boolean = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
        var bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null,
                BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false
        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
        if (rotation != 0f) {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height,
                Matrix().apply { postRotate(rotation) }, true)
            if (rotated !== bitmap) bitmap.recycle()
            bitmap = rotated
        }
        val side = minOf(bitmap.width, bitmap.height)
        val square = Bitmap.createBitmap(
            bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        if (square !== bitmap) bitmap.recycle()
        val scaled = if (side > 512) Bitmap.createScaledBitmap(square, 512, 512, true) else square
        if (scaled !== square) square.recycle()
        val tmp = File(dir, "avatar.jpg.tmp")
        FileOutputStream(tmp).use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        scaled.recycle()
        if (!tmp.renameTo(avatarFile)) {
            tmp.copyTo(avatarFile, overwrite = true)
            tmp.delete()
        }
        // Foto sendiri menggantikan avatar bawaan.
        builtinFile.delete()
        true
    }.getOrDefault(false)
}
