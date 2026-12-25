package com.limaraya.raya.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Pilihan bahasa antarmuka. Bawaan English (permukaan publik Raya). */
enum class LanguageMode {
    English,
    Indonesia,
    System,
}

/** Bahasa efektif hasil resolusi [LanguageMode] terhadap locale sistem. */
enum class AppLanguage { English, Indonesia }

fun resolveLanguage(mode: LanguageMode, systemLanguage: String): AppLanguage =
    when (mode) {
        LanguageMode.English -> AppLanguage.English
        LanguageMode.Indonesia -> AppLanguage.Indonesia
        LanguageMode.System ->
            if (systemLanguage.equals("id", true) ||
                systemLanguage.equals("in", true)
            ) {
                AppLanguage.Indonesia
            } else {
                AppLanguage.English
            }
    }

/**
 * Dwibahasa EN/ID tanpa string resource: setiap teks UI ditulis sekali
 * sebagai pasangan t("English", "Indonesia") di titik pakainya, jadi
 * tidak ada kunci yang bisa tertinggal dan ganti bahasa langsung
 * berlaku (state snapshot dibaca saat komposisi, perubahan memicu
 * recompose seluruh pohon). [mode] disinkronkan dari pengaturan oleh
 * MainActivity; nilai awal English sesuai bawaan publik.
 */
object I18n {
    var mode: LanguageMode by mutableStateOf(LanguageMode.English)

    val language: AppLanguage
        get() = resolveLanguage(mode, Locale.getDefault().language)

    val isIndonesia: Boolean get() = language == AppLanguage.Indonesia

    /** Locale untuk tanggal/angka mengikuti bahasa antarmuka. */
    val locale: Locale
        get() = if (isIndonesia) Locale("id", "ID") else Locale.US

    fun t(en: String, id: String): String = if (isIndonesia) id else en

    /** Hitungan dengan bentuk jamak Inggris yang benar. */
    fun count(n: Int, enOne: String, enMany: String, id: String): String =
        if (isIndonesia) "$n $id" else "$n ${if (n == 1) enOne else enMany}"
}

/** Jalan pintas di titik pakai: t("Settings", "Pengaturan"). */
fun t(en: String, id: String): String = I18n.t(en, id)

/** Tag bahasa untuk pengaturan per-aplikasi Android 13+; null = ikut sistem. */
internal fun perAppLanguageTag(mode: LanguageMode): String? = when (mode) {
    LanguageMode.English -> "en"
    LanguageMode.Indonesia -> "id"
    LanguageMode.System -> null
}

/**
 * Samakan pilihan bahasa Raya dengan bahasa per-aplikasi sistem
 * (Android 13+), supaya halaman Pengaturan sistem dan pilihan di
 * dalam Raya tidak saling bertentangan diam-diam. Di bawah Android 13
 * tidak ada halaman itu; pilihan di dalam Raya tetap satu-satunya.
 * Kegagalan sinkron tidak boleh menggagalkan ganti bahasa di aplikasi.
 */
fun syncPerAppLanguage(context: android.content.Context, mode: LanguageMode) {
    if (android.os.Build.VERSION.SDK_INT < 33) return
    runCatching {
        val manager = context.getSystemService(android.app.LocaleManager::class.java)
        val tag = perAppLanguageTag(mode)
        manager.applicationLocales = if (tag == null) {
            android.os.LocaleList.getEmptyLocaleList()
        } else {
            android.os.LocaleList.forLanguageTags(tag)
        }
    }
}

/** Mode dari tag bahasa per-aplikasi; null bila belum diatur di sistem. */
internal fun languageModeForTag(tag: String?): LanguageMode? = when {
    tag.isNullOrBlank() -> null
    tag.startsWith("id", true) || tag.startsWith("in", true) -> LanguageMode.Indonesia
    tag.startsWith("en", true) -> LanguageMode.English
    else -> null
}

/**
 * Baca bahasa per-aplikasi yang diatur pengguna di Pengaturan sistem
 * (Android 13+). Perubahan dari sana harus menang atas pilihan lama di
 * dalam Raya, bukan diabaikan diam-diam.
 */
fun readPerAppLanguageMode(context: android.content.Context): LanguageMode? {
    if (android.os.Build.VERSION.SDK_INT < 33) return null
    return runCatching {
        val locales = context.getSystemService(android.app.LocaleManager::class.java)
            .applicationLocales
        // Kosong = belum pernah diatur di sistem; jangan timpa pilihan
        // lama di dalam Raya. Hanya pilihan eksplisit yang diadopsi.
        if (locales.isEmpty) null
        else languageModeForTag(locales[0].language)
    }.getOrNull()
}
