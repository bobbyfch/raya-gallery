package com.limaraya.raya.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import com.limaraya.raya.R
import com.limaraya.raya.data.t
import com.limaraya.raya.data.AccentMode

internal enum class LauncherIconCategory {
    Chromatic, Monochrome, Midnight, Colorful;

    val label: String get() = when (this) {
        Chromatic -> t("Chromatic background", "Latar berwarna")
        Monochrome -> t("White monochrome", "Monokrom putih")
        Midnight -> t("Midnight multicolor", "Warna-warni gelap")
        Colorful -> t("White multicolor", "Warna-warni putih")
    }
}

internal enum class LauncherIconAppearance {
    Auto, Light, Dark;

    val label: String get() = when (this) {
        Auto -> t("Auto", "Otomatis")
        Light -> t("Light", "Terang")
        Dark -> t("Dark", "Gelap")
    }
}

internal data class LauncherIconSelection(
    val icon: RayaLauncherIcon,
    val appearance: LauncherIconAppearance = LauncherIconAppearance.Auto,
) {
    val componentSuffix: String get() = icon.componentSuffix +
        if (appearance == LauncherIconAppearance.Auto) "" else appearance.name

    fun component(context: Context) =
        ComponentName(context.packageName, "com.limaraya.raya.RayaLauncher" + componentSuffix)

    fun enabled(context: Context): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(context))) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT ->
                icon == RayaLauncherIcon.Blue && appearance == LauncherIconAppearance.Auto
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            else -> false
        }
}

/**
 * Antrean ikon tertunda: mengganti alias yang sedang menjalankan task
 * mengeluarkan aplikasi di HyperOS (vonis POCO F6) walau DONT_KILL_APP,
 * jadi pilihan ikon tidak pernah diterapkan selagi UI di depan. Pilihan
 * disimpan persisten dan baru diterapkan bertahap sesudah aplikasi
 * benar-benar di latar (dijadwalkan MainActivity.onStop, batal bila
 * pengguna kembali). Satu slot: pilihan terakhir menang.
 */
internal fun LauncherIconSelection.encodePending(): String = "${icon.name}|${appearance.name}"

internal fun decodePendingIcon(raw: String?): LauncherIconSelection? {
    val parts = raw?.split('|') ?: return null
    if (parts.size != 2) return null
    val icon = RayaLauncherIcon.entries.firstOrNull { it.name == parts[0] } ?: return null
    val appearance = LauncherIconAppearance.entries.firstOrNull { it.name == parts[1] }
        ?: return null
    return LauncherIconSelection(icon, appearance)
}

/** Yang ditampilkan UI: antrean menang atas alias yang masih terpasang. */
internal fun displayedIconSelection(
    pending: LauncherIconSelection?,
    enabled: LauncherIconSelection,
): LauncherIconSelection = pending ?: enabled

/**
 * Sisa antrean sesudah percobaan terapkan: sukses mengosongkan slot yang
 * sama, gagal mempertahankannya untuk dicoba lagi saat aplikasi
 * ditinggalkan berikutnya, dan pilihan lebih baru tidak ikut terhapus.
 */
internal fun pendingIconAfterApply(
    pending: LauncherIconSelection?,
    applied: LauncherIconSelection,
    success: Boolean,
): LauncherIconSelection? = if (success && pending == applied) null else pending

/** Satu langkah penerapan alias: aktifkan tujuan atau matikan alias lama. */
internal data class LauncherIconApplyStep(
    val selection: LauncherIconSelection,
    val enable: Boolean,
)

/**
 * Urutan penerapan yang aman: alias tujuan selalu diaktifkan lebih dulu,
 * alias lama baru dimatikan sesudahnya, dan tujuan tidak pernah ikut
 * dimatikan. Tidak ada titik di mana launcher kehilangan satu-satunya
 * entri Raya, termasuk bila langkah di tengah gagal. Batch lama
 * (setComponentEnabledSettings SDK 33+) mengurutkan perubahan mengikuti
 * daftar selections sehingga alias lama bisa mati sebelum tujuan hidup;
 * itulah yang membuat ketukan ikon sesudah keluar aplikasi gagal sekali.
 */
internal fun launcherIconApplySteps(
    enabled: Collection<LauncherIconSelection>,
    selected: LauncherIconSelection,
): List<LauncherIconApplyStep> = buildList {
    if (selected !in enabled) add(LauncherIconApplyStep(selected, enable = true))
    enabled.filterNot { it == selected }
        .forEach { add(LauncherIconApplyStep(it, enable = false)) }
}

/**
 * Penerapan hanya dijadwalkan saat aplikasi sungguh ditinggalkan.
 * Ganti konfigurasi bukan meninggalkan aplikasi: UI segera kembali,
 * jadi alias tidak boleh disentuh.
 */
internal fun shouldScheduleIconApply(changingConfigurations: Boolean): Boolean =
    !changingConfigurations

internal enum class RayaLauncherIcon(
    val componentSuffix: String,
    val foreground: Int,
    val background: Int,
    val category: LauncherIconCategory,
    private val editionName: String,
    val suggestedAccent: AccentMode?,
    private val pickerRank: Int,
    private val lightForeground: Int = foreground,
    private val lightBackground: Int = background,
    private val darkForeground: Int = foreground,
    private val darkBackground: Int = background,
) {
    // BEGIN GENERATED ICONS
    Blue("Blue", R.drawable.ic_launcher_foreground, R.drawable.ic_launcher_background, LauncherIconCategory.Monochrome, "Nila", AccentMode.Samudra, 0, R.drawable.ic_launcher_fixed_light_foreground, R.drawable.ic_launcher_fixed_light_background, R.drawable.ic_launcher_fixed_dark_foreground, R.drawable.ic_launcher_fixed_dark_background),
    ChromaticLavender("ChromaticLavender", R.drawable.ic_launcher_chromatic_lavender_foreground, R.drawable.ic_launcher_chromatic_lavender_background, LauncherIconCategory.Chromatic, "Lavender", null, 999),
    ChromaticSakura("ChromaticSakura", R.drawable.ic_launcher_chromatic_sakura_foreground, R.drawable.ic_launcher_chromatic_sakura_background, LauncherIconCategory.Chromatic, "Sakura", null, 999),
    ChromaticOcean("ChromaticOcean", R.drawable.ic_launcher_chromatic_ocean_foreground, R.drawable.ic_launcher_chromatic_ocean_background, LauncherIconCategory.Chromatic, "Ocean", null, 999),
    ChromaticAomori("ChromaticAomori", R.drawable.ic_launcher_chromatic_aomori_foreground, R.drawable.ic_launcher_chromatic_aomori_background, LauncherIconCategory.Chromatic, "Aomori", null, 999),
    ChromaticSunset("ChromaticSunset", R.drawable.ic_launcher_chromatic_sunset_foreground, R.drawable.ic_launcher_chromatic_sunset_background, LauncherIconCategory.Chromatic, "Sunset", null, 999),
    ChromaticInk("ChromaticInk", R.drawable.ic_launcher_chromatic_ink_foreground, R.drawable.ic_launcher_chromatic_ink_background, LauncherIconCategory.Chromatic, "Ink", null, 999),
    ChromaticSky("ChromaticSky", R.drawable.ic_launcher_chromatic_sky_foreground, R.drawable.ic_launcher_chromatic_sky_background, LauncherIconCategory.Chromatic, "Sky", null, 999),
    ChromaticIvory("ChromaticIvory", R.drawable.ic_launcher_chromatic_ivory_foreground, R.drawable.ic_launcher_chromatic_ivory_background, LauncherIconCategory.Chromatic, "Ivory", null, 999),
    MonoBlue("MonoBlue", R.drawable.ic_launcher_mono_blue_foreground, R.drawable.ic_launcher_mono_blue_background, LauncherIconCategory.Monochrome, "Sky", null, 999, R.drawable.ic_launcher_mono_blue_fixed_light_foreground, R.drawable.ic_launcher_mono_blue_fixed_light_background, R.drawable.ic_launcher_mono_blue_fixed_dark_foreground, R.drawable.ic_launcher_mono_blue_fixed_dark_background),
    Spectrum("Spectrum", R.drawable.ic_launcher_spectrum_foreground, R.drawable.ic_launcher_spectrum_background, LauncherIconCategory.Monochrome, "Lavender", null, 999, R.drawable.ic_launcher_spectrum_fixed_light_foreground, R.drawable.ic_launcher_spectrum_fixed_light_background, R.drawable.ic_launcher_spectrum_fixed_dark_foreground, R.drawable.ic_launcher_spectrum_fixed_dark_background),
    Nebula("Nebula", R.drawable.ic_launcher_nebula_foreground, R.drawable.ic_launcher_nebula_background, LauncherIconCategory.Monochrome, "Sakura", null, 999, R.drawable.ic_launcher_nebula_fixed_light_foreground, R.drawable.ic_launcher_nebula_fixed_light_background, R.drawable.ic_launcher_nebula_fixed_dark_foreground, R.drawable.ic_launcher_nebula_fixed_dark_background),
    Aurora("Aurora", R.drawable.ic_launcher_aurora_foreground, R.drawable.ic_launcher_aurora_background, LauncherIconCategory.Monochrome, "Ocean", null, 999, R.drawable.ic_launcher_aurora_fixed_light_foreground, R.drawable.ic_launcher_aurora_fixed_light_background, R.drawable.ic_launcher_aurora_fixed_dark_foreground, R.drawable.ic_launcher_aurora_fixed_dark_background),
    MonoAomori("MonoAomori", R.drawable.ic_launcher_mono_aomori_foreground, R.drawable.ic_launcher_mono_aomori_background, LauncherIconCategory.Monochrome, "Aomori", null, 999, R.drawable.ic_launcher_mono_aomori_fixed_light_foreground, R.drawable.ic_launcher_mono_aomori_fixed_light_background, R.drawable.ic_launcher_mono_aomori_fixed_dark_foreground, R.drawable.ic_launcher_mono_aomori_fixed_dark_background),
    Coral("Coral", R.drawable.ic_launcher_coral_foreground, R.drawable.ic_launcher_coral_background, LauncherIconCategory.Monochrome, "Sunset", null, 999, R.drawable.ic_launcher_coral_fixed_light_foreground, R.drawable.ic_launcher_coral_fixed_light_background, R.drawable.ic_launcher_coral_fixed_dark_foreground, R.drawable.ic_launcher_coral_fixed_dark_background),
    Ink("Ink", R.drawable.ic_launcher_ink_foreground, R.drawable.ic_launcher_ink_background, LauncherIconCategory.Monochrome, "Ink", null, 999, R.drawable.ic_launcher_ink_fixed_light_foreground, R.drawable.ic_launcher_ink_fixed_light_background, R.drawable.ic_launcher_ink_fixed_dark_foreground, R.drawable.ic_launcher_ink_fixed_dark_background),
    Eclipse("Eclipse", R.drawable.ic_launcher_eclipse_foreground, R.drawable.ic_launcher_eclipse_background, LauncherIconCategory.Monochrome, "Sky", null, 999, R.drawable.ic_launcher_eclipse_fixed_light_foreground, R.drawable.ic_launcher_eclipse_fixed_light_background, R.drawable.ic_launcher_eclipse_fixed_dark_foreground, R.drawable.ic_launcher_eclipse_fixed_dark_background),
    Gold("Gold", R.drawable.ic_launcher_gold_foreground, R.drawable.ic_launcher_gold_background, LauncherIconCategory.Monochrome, "Kencana", AccentMode.CahayaPersik, 5, R.drawable.ic_launcher_gold_fixed_light_foreground, R.drawable.ic_launcher_gold_fixed_light_background, R.drawable.ic_launcher_gold_fixed_dark_foreground, R.drawable.ic_launcher_gold_fixed_dark_background),
    Midnight("Midnight", R.drawable.ic_launcher_midnight_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "01", null, 999),
    NightColor02("NightColor02", R.drawable.ic_launcher_night_color02_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "02", null, 999),
    NightColor03("NightColor03", R.drawable.ic_launcher_night_color03_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "03", null, 999),
    NightColor04("NightColor04", R.drawable.ic_launcher_night_color04_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "04", null, 999),
    NightColor05("NightColor05", R.drawable.ic_launcher_night_color05_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "05", null, 999),
    NightColor06("NightColor06", R.drawable.ic_launcher_night_color06_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "06", null, 999),
    NightColor07("NightColor07", R.drawable.ic_launcher_night_color07_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "07", null, 999),
    NightColor08("NightColor08", R.drawable.ic_launcher_night_color08_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "08", null, 999),
    Color09("Color09", R.drawable.ic_launcher_color09_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "09", null, 999),
    Color01("Color01", R.drawable.ic_launcher_color01_foreground, R.drawable.ic_launcher_color01_background, LauncherIconCategory.Colorful, "01", null, 999, R.drawable.ic_launcher_color01_fixed_light_foreground, R.drawable.ic_launcher_color01_fixed_light_background, R.drawable.ic_launcher_color01_fixed_dark_foreground, R.drawable.ic_launcher_color01_fixed_dark_background),
    Color02("Color02", R.drawable.ic_launcher_color02_foreground, R.drawable.ic_launcher_color02_background, LauncherIconCategory.Colorful, "02", null, 999, R.drawable.ic_launcher_color02_fixed_light_foreground, R.drawable.ic_launcher_color02_fixed_light_background, R.drawable.ic_launcher_color02_fixed_dark_foreground, R.drawable.ic_launcher_color02_fixed_dark_background),
    Color03("Color03", R.drawable.ic_launcher_color03_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "03", null, 999),
    Color04("Color04", R.drawable.ic_launcher_color04_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "04", null, 999),
    Color05("Color05", R.drawable.ic_launcher_color05_foreground, R.drawable.ic_launcher_color05_background, LauncherIconCategory.Colorful, "05", null, 999, R.drawable.ic_launcher_color05_fixed_light_foreground, R.drawable.ic_launcher_color05_fixed_light_background, R.drawable.ic_launcher_color05_fixed_dark_foreground, R.drawable.ic_launcher_color05_fixed_dark_background),
    Color06("Color06", R.drawable.ic_launcher_color06_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "06", null, 999),
    Color07("Color07", R.drawable.ic_launcher_color07_foreground, R.drawable.ic_launcher_color07_background, LauncherIconCategory.Colorful, "07", null, 999, R.drawable.ic_launcher_color07_fixed_light_foreground, R.drawable.ic_launcher_color07_fixed_light_background, R.drawable.ic_launcher_color07_fixed_dark_foreground, R.drawable.ic_launcher_color07_fixed_dark_background),
    Color08("Color08", R.drawable.ic_launcher_color08_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "08", null, 999),
    WhiteColor09("WhiteColor09", R.drawable.ic_launcher_white_color09_foreground, R.drawable.ic_launcher_white_color09_background, LauncherIconCategory.Colorful, "09", null, 999, R.drawable.ic_launcher_white_color09_fixed_light_foreground, R.drawable.ic_launcher_white_color09_fixed_light_background, R.drawable.ic_launcher_white_color09_fixed_dark_foreground, R.drawable.ic_launcher_white_color09_fixed_dark_background),
    Sarah("Sarah", R.drawable.ic_launcher_sarah_foreground, R.drawable.ic_launcher_sarah_background, LauncherIconCategory.Monochrome, "Sarah", null, 999, R.drawable.ic_launcher_sarah_fixed_light_foreground, R.drawable.ic_launcher_sarah_fixed_light_background, R.drawable.ic_launcher_sarah_fixed_dark_foreground, R.drawable.ic_launcher_sarah_fixed_dark_background),
    Kirana("Kirana", R.drawable.ic_launcher_kirana_foreground, R.drawable.ic_launcher_kirana_background, LauncherIconCategory.Monochrome, "Saga", AccentMode.BenangMerah, 1, R.drawable.ic_launcher_kirana_fixed_light_foreground, R.drawable.ic_launcher_kirana_fixed_light_background, R.drawable.ic_launcher_kirana_fixed_dark_foreground, R.drawable.ic_launcher_kirana_fixed_dark_background),
    Aluna("Aluna", R.drawable.ic_launcher_aluna_foreground, R.drawable.ic_launcher_aluna_background, LauncherIconCategory.Monochrome, "Bulan", AccentMode.Matahari, 2, R.drawable.ic_launcher_aluna_fixed_light_foreground, R.drawable.ic_launcher_aluna_fixed_light_background, R.drawable.ic_launcher_aluna_fixed_dark_foreground, R.drawable.ic_launcher_aluna_fixed_dark_background),
    Naya("Naya", R.drawable.ic_launcher_naya_foreground, R.drawable.ic_launcher_naya_background, LauncherIconCategory.Monochrome, "Pusaran", AccentMode.Glasier, 3, R.drawable.ic_launcher_naya_fixed_light_foreground, R.drawable.ic_launcher_naya_fixed_light_background, R.drawable.ic_launcher_naya_fixed_dark_foreground, R.drawable.ic_launcher_naya_fixed_dark_background),
    Keira("Keira", R.drawable.ic_launcher_keira_foreground, R.drawable.ic_launcher_keira_background, LauncherIconCategory.Monochrome, "Tetes", AccentMode.RuangHijau, 4, R.drawable.ic_launcher_keira_fixed_light_foreground, R.drawable.ic_launcher_keira_fixed_light_background, R.drawable.ic_launcher_keira_fixed_dark_foreground, R.drawable.ic_launcher_keira_fixed_dark_background);
    // END GENERATED ICONS

    val label: String
        get() = if (suggestedAccent != null) editionName else when (category) {
            LauncherIconCategory.Midnight, LauncherIconCategory.Colorful ->
                t("Color $editionName", "Warna $editionName")
            else -> editionName
        }

    /** Member icons carry their theme color; legacy icons suggest nothing. */
    fun accentFor(apiLevel: Int): AccentMode? = suggestedAccent

    fun foregroundFor(mode: LauncherIconAppearance): Int = when (mode) {
        LauncherIconAppearance.Auto -> foreground
        LauncherIconAppearance.Light -> lightForeground
        LauncherIconAppearance.Dark -> darkForeground
    }

    fun backgroundFor(mode: LauncherIconAppearance): Int = when (mode) {
        LauncherIconAppearance.Auto -> background
        LauncherIconAppearance.Light -> lightBackground
        LauncherIconAppearance.Dark -> darkBackground
    }

    /**
     * Antrekan pilihan ikon; alias baru diterapkan saat aplikasi
     * ditinggalkan. Satu-satunya jalur dari UI foreground.
     */
    fun enqueue(context: Context, appearance: LauncherIconAppearance = LauncherIconAppearance.Auto): Boolean {
        if (appearance != LauncherIconAppearance.Auto && this !in curatedEntries && this !in legacyAppearanceEntries) return false
        return runCatching {
            pendingPrefs(context).edit()
                .putString(KEY_PENDING_ICON, LauncherIconSelection(this, appearance).encodePending())
                .commit()
        }.getOrDefault(false)
    }

    /**
     * Fase satu penerapan tertunda: aktifkan alias tujuan saja, alias
     * lama tetap hidup. Launcher sempat mendaftarkan entri baru sebelum
     * entri lama dimatikan di fase berikutnya, dan pengguna yang kembali
     * di antara dua fase tetap bisa masuk lewat ikon mana pun.
     */
    private fun enableOnly(context: Context, appearance: LauncherIconAppearance): Boolean {
        if (appearance != LauncherIconAppearance.Auto && this !in curatedEntries && this !in legacyAppearanceEntries) return false
        val selected = LauncherIconSelection(this, appearance)
        if (selected.enabled(context)) return true
        return try {
            context.packageManager.setComponentEnabledSetting(
                selected.component(context),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            selected.enabled(context)
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    // Hanya dari applyPending (aplikasi sudah benar-benar di latar):
    // menonaktifkan alias yang menjalankan task di foreground
    // mengeluarkan aplikasi. Sekuensial di semua versi Android, bukan
    // batch: tujuan diaktifkan dan terbukti aktif dulu, alias lama baru
    // dimatikan. Kegagalan di langkah mana pun menyisakan minimal alias
    // tujuan (atau lama, bila pengaktifan gagal) tetap hidup, jadi
    // launcher tidak pernah kehilangan entri Raya dan tidak perlu
    // pemulihan yang justru mematikan alias lain.
    private fun set(context: Context, appearance: LauncherIconAppearance = LauncherIconAppearance.Auto): Boolean {
        if (appearance != LauncherIconAppearance.Auto && this !in curatedEntries && this !in legacyAppearanceEntries) return false
        val selected = LauncherIconSelection(this, appearance)
        val pm = context.packageManager
        val flags = PackageManager.DONT_KILL_APP
        return try {
            val enabled = selections.filter { it.enabled(context) }
            for (step in launcherIconApplySteps(enabled, selected)) {
                // Jangan pernah mematikan alias lama sebelum tujuan
                // terbukti aktif di PackageManager.
                if (!step.enable && !selected.enabled(context)) return false
                pm.setComponentEnabledSetting(
                    step.selection.component(context),
                    if (step.enable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    flags,
                )
            }
            val success = selections.singleOrNull { it.enabled(context) } == selected
            if (success) runCatching { com.limaraya.raya.feature.shortcuts.RayaQuickLinks.publish(context) }
            success
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        val curatedEntries: List<RayaLauncherIcon> = entries
            .filter { it.suggestedAccent != null }.sortedBy { it.pickerRank }

        // Legacy editions (incl. retired white MonoBlue): aliases stay
        // registered with fixed Light/Dark variants so an installed entry
        // never vanishes or gets stuck enabled, but the picker offers only
        // the six Kala icons. Sarah stays legacy-registered (Nila already
        // carries her blue); a legacy installed icon stays until its
        // owner picks a new one.
        val legacyAppearanceEntries: List<RayaLauncherIcon> = listOf(
            Spectrum, Nebula, Aurora, MonoAomori, Coral, Ink, Eclipse,
            Color01, Color02, Color05, Color07, WhiteColor09, MonoBlue, Sarah,
        )

        // Existing aliases remain valid; explicit variants are opt-in only.
        val selections: List<LauncherIconSelection> = entries.map { LauncherIconSelection(it) } +
            (curatedEntries + legacyAppearanceEntries).distinct().flatMap { icon ->
                listOf(LauncherIconSelection(icon, LauncherIconAppearance.Light),
                    LauncherIconSelection(icon, LauncherIconAppearance.Dark))
            }

        private const val PENDING_PREFS = "raya_launcher_icon"
        private const val KEY_PENDING_ICON = "pending_icon"

        private fun pendingPrefs(context: Context) = context.applicationContext
            .getSharedPreferences(PENDING_PREFS, Context.MODE_PRIVATE)

        /** Pilihan yang menunggu aplikasi ditinggalkan, bila ada. */
        fun pendingSelection(context: Context): LauncherIconSelection? = runCatching {
            decodePendingIcon(pendingPrefs(context).getString(KEY_PENDING_ICON, null))
        }.getOrNull()

        /** Alias yang benar-benar terpasang di launcher saat ini. */
        fun enabledSelection(context: Context) = runCatching {
            selections.firstOrNull { it.enabled(context) } ?: LauncherIconSelection(Blue)
        }.getOrDefault(LauncherIconSelection(Blue))

        /** Pilihan untuk UI: antrean tertunda menang atas yang terpasang. */
        fun currentSelection(context: Context) =
            displayedIconSelection(pendingSelection(context), enabledSelection(context))

        fun current(context: Context) = currentSelection(context).icon

        // Jeda sebelum fase satu dan di antara dua fase. Cukup lama
        // agar transisi keluar selesai dan launcher memproses alias
        // baru, cukup singkat agar ikon berganti sebelum pengguna
        // biasanya kembali. Kembali lebih cepat membatalkan jadwal
        // (cancelScheduledApply dari onStart) dan antrean tetap utuh
        // untuk percobaan berikutnya.
        private const val ENABLE_PHASE_DELAY_MS = 2_500L
        private const val DISABLE_PHASE_DELAY_MS = 2_500L

        // Lazy: inisialisasi kelas ini tidak boleh menyentuh Looper.
        // Fungsi murni di berkas ini (urutan langkah, antrean, pilihan
        // tampil) diuji unit test JVM dengan stub android.jar yang
        // melempar pada Looper.getMainLooper(); handler baru dibuat
        // saat penjadwalan sungguhan di aplikasi.
        private val applyHandler: Handler by lazy { Handler(Looper.getMainLooper()) }
        private var scheduledApply: Runnable? = null

        /**
         * Jadwalkan penerapan antrean sesudah aplikasi ditinggalkan
         * (MainActivity.onStop). Tidak langsung menerapkan: task dan
         * proses masih hidup sesaat sesudah onStop, dan mematikan alias
         * root task saat itu membuat ketukan ikon berikutnya gagal
         * sekali di HyperOS. Fase satu hanya mengaktifkan tujuan, fase
         * dua mematikan alias lama; keduanya batal bila pengguna
         * kembali sebelum waktunya. Proses mati di tengah jadwal tidak
         * menghilangkan antrean persisten.
         */
        fun scheduleApplyPending(context: Context, changingConfigurations: Boolean) {
            if (!shouldScheduleIconApply(changingConfigurations)) return
            if (pendingSelection(context) == null) return
            cancelScheduledApply()
            val appContext = context.applicationContext
            val enablePhase = Runnable {
                scheduledApply = null
                val pending = pendingSelection(appContext) ?: return@Runnable
                if (!pending.icon.enableOnly(appContext, pending.appearance)) {
                    return@Runnable
                }
                val disablePhase = Runnable {
                    scheduledApply = null
                    applyPending(appContext)
                }
                scheduledApply = disablePhase
                applyHandler.postDelayed(disablePhase, DISABLE_PHASE_DELAY_MS)
            }
            scheduledApply = enablePhase
            applyHandler.postDelayed(enablePhase, ENABLE_PHASE_DELAY_MS)
        }

        /** Pengguna kembali ke depan: batalkan fase yang belum jalan. */
        fun cancelScheduledApply() {
            scheduledApply?.let { applyHandler.removeCallbacks(it) }
            scheduledApply = null
        }

        /**
         * Terapkan antrean tuntas (tujuan aktif dulu, alias lama mati
         * sesudahnya); hanya fase akhir jadwal latar di atas. Gagal
         * tidak menghilangkan ikon yang hidup (logika set) dan antrean
         * dipertahankan untuk percobaan berikutnya.
         */
        fun applyPending(context: Context): Boolean {
            val pending = pendingSelection(context) ?: return true
            val success = pending.icon.set(context, pending.appearance)
            val remaining = pendingIconAfterApply(pendingSelection(context), pending, success)
            runCatching {
                val edit = pendingPrefs(context).edit()
                if (remaining == null) edit.remove(KEY_PENDING_ICON)
                else edit.putString(KEY_PENDING_ICON, remaining.encodePending())
                edit.commit()
            }
            return success
        }

        /**
         * Picker icons are never white-field (Bobby, 25 Dec 2026). A device
         * still on the retired white alias moves to the blue default; the
         * alias itself stays registered so the launcher never loses Raya.
         * Lewat antrean juga, dan tidak menimpa pilihan pengguna yang
         * sedang menunggu.
         */
        /**
         * MainActivity tidak punya filter LAUNCHER; hanya alias yang
         * jadi entri launcher. Bila tidak ada satu pun alias aktif
         * (kuirk OEM saat update, tulis state terputus), aplikasi
         * hilang dari launcher tanpa jalan pulih. Aktifkan Blue.
         */
        fun ensureLauncherEntry(context: Context) {
            runCatching {
                if (selections.none { it.enabled(context) }) {
                    Blue.enableOnly(context, LauncherIconAppearance.Auto)
                }
            }
        }

        fun migrateRetiredWhiteIcon(context: Context) {
            if (pendingSelection(context) == null &&
                enabledSelection(context).icon == MonoBlue) {
                Blue.enqueue(context, LauncherIconAppearance.Light)
            }
        }
    }

}

@Composable
internal fun RayaLauncherArtwork(icon: RayaLauncherIcon, modifier: Modifier = Modifier, appearance: LauncherIconAppearance = LauncherIconAppearance.Auto) {
    Surface(modifier, shape = RoundedCornerShape(17.dp)) {
        androidx.compose.foundation.layout.Box {
            Image(painterResource(icon.backgroundFor(appearance)), contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.48f; scaleY = 1.48f })
            Image(painterResource(icon.foregroundFor(appearance)), contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.48f; scaleY = 1.48f })
        }
    }
}
