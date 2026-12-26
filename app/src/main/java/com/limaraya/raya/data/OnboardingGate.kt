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

    fun stage(context: Context): OnboardingStage {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_STAGE, null)
        return OnboardingStage.entries.firstOrNull { it.name == raw }
            ?: OnboardingStage.NotStarted
    }

    fun setStage(context: Context, stage: OnboardingStage) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_STAGE, stage.name).apply()
    }
}
