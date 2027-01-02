package com.limaraya.raya.data

import android.content.Context

/**
 * Tahap sambutan pertama. [Started] disimpan begitu layar sambutan tampil,
 * jadi sesudah izin media diberikan pengguna tetap menyelesaikan langkah
 * opsional (lokasi/notifikasi) sebelum menekan Mulai; proses mati di tengah
 * tidak melewatkan langkah itu diam-diam.
 */
internal enum class OnboardingStage { NotStarted, Started, Done }

internal enum class WelcomeGate {
    /** Sambutan pertama: izin wajib + opsional diterangkan. */
    ShowWelcome,

    /** Onboarding selesai tetapi akses media dicabut: gate izin saja. */
    ShowPermissionGate,

    /** Masuk galeri. */
    Enter,

    /** Berkas eksternal eksplisit: tidak pernah terblokir sambutan. */
    EnterExternal,

    /** Pengguna lama yang sudah punya akses: tandai selesai, jangan sambut ulang. */
    EnterAndMarkDone,
}

internal fun welcomeGate(
    stage: OnboardingStage,
    hasMediaAccess: Boolean,
    external: Boolean,
): WelcomeGate = when {
    external -> WelcomeGate.EnterExternal
    stage == OnboardingStage.Done && hasMediaAccess -> WelcomeGate.Enter
    stage == OnboardingStage.Done -> WelcomeGate.ShowPermissionGate
    stage == OnboardingStage.Started -> WelcomeGate.ShowWelcome
    hasMediaAccess -> WelcomeGate.EnterAndMarkDone
    else -> WelcomeGate.ShowWelcome
}

internal object OnboardingStore {
    private const val PREFS = "raya_onboarding"
    private const val KEY_STAGE = "stage"

    // Keadaan welcome yang harus selamat dari proses mati, bukan hanya
    // rotasi: izin opsional yang sudah dilewati tidak ditanya ulang,
    // tombol pengaturan sesudah penolakan media tetap muncul, dan warna
    // yang dipilih manual tidak ditimpa saran avatar berikutnya.
    const val KEY_ASKED_MEDIA = "asked_media"
    const val KEY_ASKED_LOCATION = "asked_location"
    const val KEY_ASKED_NOTIFICATION = "asked_notification"
    const val KEY_COLOR_CHOSEN = "color_chosen"

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun stage(context: Context): OnboardingStage {
        val raw = runCatching { prefs(context).getString(KEY_STAGE, null) }.getOrNull()
        return OnboardingStage.entries.firstOrNull { it.name == raw }
            ?: OnboardingStage.NotStarted
    }

    fun setStage(context: Context, stage: OnboardingStage) {
        // commit: tahap Started harus sudah di disk sebelum proses bisa
        // mati di tengah welcome, bukan menunggu flush apply.
        runCatching { prefs(context).edit().putString(KEY_STAGE, stage.name).commit() }
    }

    fun flag(context: Context, key: String): Boolean =
        runCatching { prefs(context).getBoolean(key, false) }.getOrDefault(false)

    fun setFlag(context: Context, key: String, value: Boolean) {
        runCatching { prefs(context).edit().putBoolean(key, value).commit() }
    }
}
