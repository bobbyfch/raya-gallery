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
