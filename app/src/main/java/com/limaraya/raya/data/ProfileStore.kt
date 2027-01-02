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
    private val personaFile = File(dir, "persona.txt")
    private val avatarModeFile = File(dir, "avatar-mode.txt")
    val avatarFile = File(dir, "avatar.jpg")

    // Profile text files hold a name or a slug. A corrupt/restored
    // oversized file reads as absent instead of OOM-ing composition.
    private fun File.readSmallText(): String =
        if (isFile && length() in 1..4096) readText(Charsets.UTF_8) else ""

    companion object {
        /**
         * Avatar bawaan tepat lima member Limaraya, tiga mode
         * Orang/Pet/Tumbuhan/Instrumen lama semua tampil sebagai maskot member yang sama. Slug = nama berkas
         * drawable, stabil. Slug avatar keenam lama ("bobby") dan
         * hewan/fantasi lama tidak ditawarkan lagi; tersimpannya
         * dimigrasi ke Sarah (default bawaan) dengan mode yang sama,
         * warna tema pengguna tidak disentuh.
         */
        val BUILTIN_AVATARS = listOf(
            "sarah", "kirana", "aluna", "naya", "keira")
        private val LEGACY_AVATARS = setOf(
            "cat_orange", "cat_grey", "dog", "panda", "rabbit", "owl",
            "dragon", "leaf_spirit", "blob", "kitsune", "unicorn", "axolotl")
        const val DEFAULT_BUILTIN = "sarah"

        /** Slug tersimpan -> slug yang ditawarkan; slug lama -> Sarah. */
        fun normalizeBuiltinSlug(slug: String?): String? = when {
            slug in BUILTIN_AVATARS || slug == RayaPersona.You.slug -> slug
            slug == "bobby" || slug in LEGACY_AVATARS -> DEFAULT_BUILTIN
            else -> null
        }
    }

    fun loadName(): String = runCatching {
        nameFile.readSmallText().trim().take(60)
    }.getOrDefault("")

    fun saveName(name: String) {
        runCatching { nameFile.writeText(name.trim().take(60), Charsets.UTF_8) }
    }

    fun hasAvatar(): Boolean = avatarFile.isFile && avatarFile.length() > 0

    fun deleteAvatar() { avatarFile.delete() }

    // Cadangan foto sendiri selama dialog Avatar terbuka: unggah baru
    // menimpa berkas lama seketika, jadi Batal harus bisa memulihkannya.
    private val avatarBackupFile = File(dir, "avatar.jpg.bak")

    fun backupAvatarForEdit() {
        runCatching {
            if (hasAvatar()) avatarFile.copyTo(avatarBackupFile, overwrite = true)
            else avatarBackupFile.delete()
        }
    }

    fun restoreAvatarBackup() {
        runCatching {
            if (avatarBackupFile.isFile) {
                avatarBackupFile.copyTo(avatarFile, overwrite = true)
                avatarBackupFile.delete()
            } else avatarFile.delete()
        }
    }

    fun discardAvatarBackup() { avatarBackupFile.delete() }

    /** Slug avatar bawaan terpilih; null bila foto sendiri yang dipakai. */
    fun loadBuiltinAvatar(): String? = runCatching {
        normalizeBuiltinSlug(builtinFile.readSmallText().trim())
    }.getOrNull()

    fun saveBuiltinAvatar(slug: String) {
        val normalized = normalizeBuiltinSlug(slug) ?: return
        runCatching { builtinFile.writeText(normalized, Charsets.UTF_8) }
    }

    fun clearBuiltinAvatar() { builtinFile.delete() }

    /**
     * Persona terakhir yang dipilih (slug, termasuk "you"). Ini ingatan
     * pilihan, bukan label: label persona diturunkan dari kecocokan
     * avatar + warna + ikon nyata, jadi tidak pernah basi.
     */
    fun loadPersonaSlug(): String? = runCatching {
        personaFile.readSmallText().trim().takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun savePersonaSlug(slug: String) {
        runCatching { personaFile.writeText(slug, Charsets.UTF_8) }
    }

    /** Mode avatar lama; semua slug bermigrasi ke maskot member yang sama. */
    fun loadAvatarMode(): AvatarMode = runCatching {
        AvatarMode.fromSlug(avatarModeFile.readSmallText().trim())
    }.getOrDefault(AvatarMode.Orang)

    fun saveAvatarMode(mode: AvatarMode) {
        runCatching { avatarModeFile.writeText(mode.slug, Charsets.UTF_8) }
    }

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
