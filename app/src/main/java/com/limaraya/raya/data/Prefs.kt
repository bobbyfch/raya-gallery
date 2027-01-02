package com.limaraya.raya.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "raya", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

enum class ThemeMode {
    Sistem, Terang, Gelap, Amoled;

    val label: String
        get() = when (this) {
            Sistem -> t("System", "Sistem")
            Terang -> t("Light", "Terang")
            Gelap -> t("Dark", "Gelap")
            Amoled -> "AMOLED"
        }
}

/**
 * Aksen bernama ala Limaraya: kata Indonesia yang tetap enak dibaca
 * dan diucapkan pengguna global. Nama sama di EN/ID; arti kecilnya
 * tampil sebagai subjudul di Pengaturan.
 */
enum class AccentMode {
    // Enam warna tema resmi (biru induk + lima member, palet Kala) yang
    // ditawarkan di UI. Nilai lain di bawahnya adalah warisan build
    // lama: tetap dikenal agar cadangan lama terbaca, lalu dimigrasi
    // ke warna member terdekat oleh fromStored, tidak pernah ditawarkan.
    Samudra, BenangMerah, Matahari, CahayaPersik, Glasier, RuangHijau,
    MaterialYou, Rimba, Senja, Anggrek, Delima, Kunyit,
    Toska, Arang, MerahMuda, Indigo, BiruMalam, Kustom, Monokrom, Langit;

    val label: String
        get() = when (this) {
            MaterialYou -> "Material You"
            Samudra -> "Nila"
            BenangMerah -> "Saga"
            Matahari -> "Bulan"
            CahayaPersik -> "Kencana"
            Glasier -> "Pusaran"
            RuangHijau -> "Tetes"
            Langit -> t("Sky", "Langit")
            Kunyit -> t("Gold", "Emas")
            MerahMuda -> t("Pink", "Merah muda")
            BiruMalam -> t("Midnight blue", "Biru malam")
            Kustom -> t("Custom", "Kustom")
            Monokrom -> t("Monochrome", "Monokrom")
            else -> name
        }

    /** Arti nama untuk subjudul; kosong untuk Material You/Kustom. */
    val meaning: String
        get() = when (this) {
            Langit -> t("clear sky blue", "biru langit cerah")
            Rimba -> t("jungle green", "hijau rimba")
            Senja -> t("dusk orange", "oranye senja")
            Anggrek -> t("orchid purple", "ungu anggrek")
            MerahMuda -> t("rose pink", "merah muda mawar")
            Indigo -> t("blue violet", "ungu kebiruan")
            BiruMalam -> t("deep blue", "biru malam")
            Delima -> t("pomegranate red", "merah delima")
            Kunyit -> t("turmeric gold", "emas kunyit")
            Toska -> t("teal", "hijau toska")
            Arang -> t("charcoal", "arang")
            Monokrom -> t("neutral surfaces and controls", "permukaan dan kontrol netral")
            else -> ""
        }

    companion object {
        /** Material You + enam warna kalav2; urutan = urutan picker. */
        val offered: List<AccentMode> = listOf(
            MaterialYou,
            Samudra, BenangMerah, Matahari, Glasier, RuangHijau, CahayaPersik,
        )

        /**
         * Nama tersimpan lama dimigrasi ke warna member terdekat
         * (26 Des 2026: tepat enam warna tema). Material You, kustom,
         * monokrom, dan biru-biru lain jatuh ke warna Langit.
         */
        fun fromStored(name: String?): AccentMode? = when (name) {
            "MaterialYou" -> MaterialYou
            "Samudra", "Limaraya", "Kustom", "Monokrom",
            "Langit", "BiruMalam", "Indigo", "Arang" -> Samudra
            "BenangMerah", "Delima", "Burgundy" -> BenangMerah
            "Matahari", "Kunyit", "Senja", "Oranye" -> Matahari
            "CahayaPersik", "MerahMuda", "Anggrek", "Ungu" -> CahayaPersik
            "Glasier", "Toska" -> Glasier
            "RuangHijau", "Rimba", "Olive" -> RuangHijau
            else -> null
        }
    }
}

enum class FontMode {
    Limaraya, DmSans, System;

    val label: String
        get() = when (this) {
            Limaraya -> "Cal Sans"
            DmSans -> "DM Sans"
            System -> t("System", "Sistem")
        }
}

enum class ShareMode {
    Asli, Aman, AmanPlus;

    val label: String
        get() = when (this) {
            Asli -> t("Original", "Asli")
            Aman -> t("Safe", "Aman")
            AmanPlus -> "Void"
        }
}

enum class MotionMode {
    Penuh, Ringan, Mati;

    val label: String
        get() = when (this) {
            Penuh -> t("Full", "Penuh")
            Ringan -> t("Reduced", "Ringan")
            Mati -> t("Off", "Mati")
        }
}

enum class DoubleTapAction {
    Zoom, Favorit;

    val label: String
        get() = when (this) {
            Zoom -> "Zoom"
            Favorit -> t("Favorite", "Favorit")
        }
}

enum class GridLayoutMode {
    Grid, Mosaic, OriginalAspect;

    val label: String get() = when (this) {
        Grid -> t("Square grid", "Grid kotak")
        Mosaic -> t("Mosaic", "Mozaik")
        OriginalAspect -> t("Justified", "Rata tepi")
    }
}

enum class DateHeaderStyle {
    Lengkap, Ringkas, Sembunyi;

    val label: String
        get() = when (this) {
            Lengkap -> t("Full", "Lengkap")
            Ringkas -> t("Compact", "Ringkas")
            Sembunyi -> t("Hidden", "Sembunyi")
        }
}

enum class ShareFormat {
    Asli, Jpeg, WebP, Png;

    val label: String
        get() = when (this) {
            Asli -> t("Original format", "Format asli")
            Jpeg -> "JPEG"
            WebP -> "WebP"
            Png -> "PNG"
        }
}

/** Tema gelap efektif: Sistem mengikuti sistem, AMOLED selalu gelap. */
fun isDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.Sistem -> systemDark
    ThemeMode.Terang -> false
    ThemeMode.Gelap, ThemeMode.Amoled -> true
}

/**
 * Seed aksen ARGB untuk preset/kustom; null = skema bawaan
 * (Material You dinamis atau biru Limaraya penuh di Theme.kt).
 */
fun accentSeedArgb(mode: AccentMode, customArgb: Long): Long? = when (mode) {
    AccentMode.MaterialYou -> null
    // Enam warna kalav2: lima shapes v6 + amber aksen. Seed terang
    // (coral/amber/biru lembut) digelapkan accentScheme sampai
    // kontras 4.5:1, jadi skema tetap terbaca.
    AccentMode.Samudra -> 0xFF2948B8
    AccentMode.BenangMerah -> 0xFFE63A2E
    AccentMode.Matahari -> 0xFF131A3A
    AccentMode.CahayaPersik -> 0xFFFFB25E
    AccentMode.Glasier -> 0xFF8195E7
    AccentMode.RuangHijau -> 0xFFFF7A66
    AccentMode.Langit -> 0xFF397CC1
    AccentMode.Rimba -> 0xFF4E7A3A
    AccentMode.Senja -> 0xFFD85C4C
    AccentMode.Anggrek -> 0xFF8E4AE5
    AccentMode.Delima -> 0xFFA02C3E
    AccentMode.Kunyit -> 0xFFCC8507
    AccentMode.Toska -> 0xFF008C80
    AccentMode.Arang -> 0xFF5C6E87
    AccentMode.MerahMuda -> 0xFFD73D78
    AccentMode.Indigo -> 0xFF6654E4
    AccentMode.BiruMalam -> 0xFF3755BF
    AccentMode.Monokrom -> 0xFF454545
    AccentMode.Kustom -> customArgb or 0xFF000000L
}

/**
 * Warna aksen notifikasi: seed tema terpilih, jatuh ke Samudra bila
 * mode tidak punya seed (Material You warisan, sudah dimigrasi saat
 * dibaca). Murni agar bisa diuji tanpa Android.
 */
fun notificationAccentArgb(mode: AccentMode, customArgb: Long): Int =
    (accentSeedArgb(mode, customArgb)
        ?: requireNotNull(accentSeedArgb(AccentMode.Samudra, 0L))).toInt()

// Cermin sinkron kecil warna aksen notifikasi, pola yang sama dengan
// mirrorCacheLimit: builder notifikasi berjalan sinkron (termasuk dari
// klik UI dan getForegroundInfo worker) dan tidak boleh memblokir
// menunggu DataStore. Ditulis saat aksen diganti dan disemai ulang
// tiap prefs terbaca, jadi pengguna lama/restore cadangan ikut benar.
private const val ACCENT_MIRROR_PREFS = "raya_notifications"
private const val ACCENT_MIRROR_KEY = "accent_argb"

internal fun mirrorNotificationAccent(context: Context, argb: Int) {
    // runCatching: prefs hasil restore dengan tipe kunci berbeda
    // melempar ClassCastException; cermin warna tidak boleh
    // menjatuhkan flow prefs / builder notifikasi.
    runCatching {
        val prefs = context.applicationContext
            .getSharedPreferences(ACCENT_MIRROR_PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt(ACCENT_MIRROR_KEY, 0) != argb) {
            prefs.edit().putInt(ACCENT_MIRROR_KEY, argb).apply()
        }
    }
}

/** Aksen tema terpilih untuk notifikasi; Samudra sebelum cermin terisi. */
internal fun storedNotificationAccentArgb(context: Context): Int {
    val argb = runCatching {
        context.applicationContext
            .getSharedPreferences(ACCENT_MIRROR_PREFS, Context.MODE_PRIVATE)
            .getInt(ACCENT_MIRROR_KEY, 0)
    }.getOrDefault(0)
    return if (argb != 0) argb
        else notificationAccentArgb(AccentMode.Samudra, 0L)
}

/**
 * Semua pengaturan kustomisasi Raya v0.3. Disimpan sebagai satu string
 * key=value di DataStore supaya menambah field tidak butuh migrasi skema,
 * dan ekspor/impor JSON tinggal memetakan field yang sama.
 */
data class RayaSettings(
    val language: LanguageMode = LanguageMode.English,
    val albumColumns: Int = 2,
    val thumbCornerDp: Int = 2,
    val thumbSpacingDp: Int = 2,
    val dateHeader: DateHeaderStyle = DateHeaderStyle.Lengkap,
    val stackBursts: Boolean = false,
    val stackSimilarPhotos: Boolean = false,
    val hideMomentScreenshots: Boolean = false,
    val hideMomentDownloads: Boolean = false,
    val gridLayout: GridLayoutMode = GridLayoutMode.Grid,
    val badgeDuration: Boolean = true,
    val badgeVideoQuality: Boolean = false,
    val badgeAlbumApp: Boolean = false,
    val badgeAi: Boolean = true,
    val badgeFavorite: Boolean = true,
    val badgeFormat: Boolean = false,
    val bottomBarLabels: Boolean = true,
    val bottomBarOrder: List<RayaTab> = DEFAULT_TAB_ORDER,
    val showMotif: Boolean = true,
    val fontScale: Float = 1f,
    val fontMode: FontMode = FontMode.Limaraya,
    val customAccentArgb: Long = 0xFF2948B8,
    val highContrast: Boolean = false,
    val largeTouchTargets: Boolean = false,
    val motion: MotionMode = MotionMode.Penuh,
    val haptics: Boolean = true,
    val hapticIntensity: Int = 2,
    val swipeBetweenTabs: Boolean = true,
    val swipeDownSensitivity: Float = 1f,
    val doubleTapAction: DoubleTapAction = DoubleTapAction.Zoom,
    val slideshowSeconds: Int = 4,
    val slideshowStyle: SlideshowStyle = SlideshowStyle.GentlePan,
    val showFilmstrip: Boolean = true,
    val infoPanelDefault: Boolean = false,
    val maxZoom: Float = 6f,
    val autoplayVideo: Boolean = false,
    val resumeVideos: Boolean = true,
    val gifAutoplay: Boolean = true,
    val gifGridAutoplay: Boolean = false,
    val updateAutoCheck: Boolean = true,
    /** Kabar senyap sekali per versi saat pembaruan tersedia. */
    val notifyUpdates: Boolean = true,
    val loopVideo: Boolean = false,
    val muteVideoStart: Boolean = false,
    val autoPip: Boolean = true,
    val seekStepSeconds: Int = 10,
    val gestureVolume: Boolean = true,
    val gestureBrightness: Boolean = true,
    val keepScreenOnVideo: Boolean = true,
    val stripGps: Boolean = true,
    val stripDeviceExif: Boolean = true,
    val stripXmpIptc: Boolean = true,
    val stripAiLabel: Boolean = true,
    val stripFileName: Boolean = true,
    val amanPlusMaxSide: Int = 2048,
    val amanPlusQuality: Int = 85,
    val amanPlusFormat: ShareFormat = ShareFormat.Jpeg,
    val warnShareOriginalGps: Boolean = true,
    val appLock: Boolean = false,
    val galleryLockMethod: GalleryLockMethod = GalleryLockMethod.LegacyVaultPin,
    val photoHdr: Boolean = true,
    val smartEditorSuggestions: Boolean = true,
    val autoLockMinutes: Int = 0,
    val blockScreenshotVault: Boolean = true,
    val blockScreenshotApp: Boolean = false,
    val hideHiddenFromSearch: Boolean = true,
    val showSmartAlbums: Boolean = true,
    /** Saklar fitur pengelompokan otomatis Sumber AI. */
    val autoCollectionsEnabled: Boolean = true,
    val showMemoryShortcut: Boolean = true,
    val trashShowDaysLeft: Boolean = true,
    val confirmPermanentDelete: Boolean = true, // Legacy backup key; destructive actions always ask.
    val confirmMoveToTrash: Boolean = true,
    val deleteBehavior: DeleteBehavior = DeleteBehavior.AndroidTrash,
    val groupByMonthPinchOut: Boolean = true,
    val saveSearchHistory: Boolean = true,
    val fuzzySearch: Boolean = true,
    val thumbCacheLimitMb: Int = 256,
    val galleryPerformance: GalleryPerformanceMode = GalleryPerformanceMode.Automatic,
) {
    internal val skipTrashPrompt: Boolean get() = deleteBehavior.skipTrashPrompt(confirmMoveToTrash)

    internal fun withDeleteBehavior(mode: DeleteBehavior): RayaSettings =
        copy(deleteBehavior = mode, confirmMoveToTrash = mode != DeleteBehavior.AndroidTrash || !skipTrashPrompt)

    internal fun withSkipTrashPrompt(skip: Boolean): RayaSettings =
        copy(confirmMoveToTrash = !deleteBehavior.skipTrashPrompt(!skip))

    fun toMap(): Map<String, String> = linkedMapOf(
        "language" to language.name,
        "albumColumns" to albumColumns.toString(),
        "thumbCornerDp" to thumbCornerDp.toString(),
        "thumbSpacingDp" to thumbSpacingDp.toString(),
        "dateHeader" to dateHeader.name,
        "stackBursts" to stackBursts.toString(),
        "stackSimilarPhotos" to stackSimilarPhotos.toString(),
        "hideMomentScreenshots" to hideMomentScreenshots.toString(),
        "hideMomentDownloads" to hideMomentDownloads.toString(),
        "gridLayout" to gridLayout.name,
        "badgeDuration" to badgeDuration.toString(),
        "badgeVideoQuality" to badgeVideoQuality.toString(),
        "badgeAlbumApp" to badgeAlbumApp.toString(),
        "badgeAi" to badgeAi.toString(),
        "badgeFavorite" to badgeFavorite.toString(),
        "badgeFormat" to badgeFormat.toString(),
        "bottomBarLabels" to bottomBarLabels.toString(),
        "bottomBarOrder" to normalizeTabOrder(bottomBarOrder).joinToString(",") { it.storageId },
        "showMotif" to showMotif.toString(),
        "fontScale" to fontScale.toString(),
        "fontMode" to fontMode.name,
        "customAccentArgb" to customAccentArgb.toString(),
        "highContrast" to highContrast.toString(),
        "largeTouchTargets" to largeTouchTargets.toString(),
        "motion" to motion.name,
        "haptics" to haptics.toString(),
        "hapticIntensity" to hapticIntensity.toString(),
        "swipeBetweenTabs" to swipeBetweenTabs.toString(),
        "swipeDownSensitivity" to swipeDownSensitivity.toString(),
        "doubleTapAction" to doubleTapAction.name,
        "slideshowSeconds" to slideshowSeconds.toString(),
        "slideshowStyle" to slideshowStyle.name,
        "showFilmstrip" to showFilmstrip.toString(),
        "infoPanelDefault" to infoPanelDefault.toString(),
        "maxZoom" to maxZoom.toString(),
        "autoplayVideoEnabledV2" to autoplayVideo.toString(),
        "resumeVideos" to resumeVideos.toString(),
        "gifAutoplay" to gifAutoplay.toString(),
        "gifGridAutoplay" to gifGridAutoplay.toString(),
        "updateAutoCheck" to updateAutoCheck.toString(),
        "notifyUpdates" to notifyUpdates.toString(),
        "loopVideo" to loopVideo.toString(),
        "muteVideoStart" to muteVideoStart.toString(),
        "autoPip" to autoPip.toString(),
        "seekStepSeconds" to seekStepSeconds.toString(),
        "gestureVolume" to gestureVolume.toString(),
        "gestureBrightness" to gestureBrightness.toString(),
        "keepScreenOnVideo" to keepScreenOnVideo.toString(),
        "stripGps" to stripGps.toString(),
        "stripDeviceExif" to stripDeviceExif.toString(),
        "stripXmpIptc" to stripXmpIptc.toString(),
        "stripAiLabel" to stripAiLabel.toString(),
        "stripFileName" to stripFileName.toString(),
        "amanPlusMaxSide" to amanPlusMaxSide.toString(),
        "amanPlusQuality" to amanPlusQuality.toString(),
        "amanPlusFormat" to amanPlusFormat.name,
        "warnShareOriginalGps" to warnShareOriginalGps.toString(),
        "appLock" to appLock.toString(),
        "galleryLockMethod" to galleryLockMethod.name,
        "photoHdr" to photoHdr.toString(),
        "smartEditorSuggestions" to smartEditorSuggestions.toString(),
        "autoLockMinutes" to autoLockMinutes.toString(),
        "blockScreenshotVault" to blockScreenshotVault.toString(),
        "blockScreenshotApp" to blockScreenshotApp.toString(),
        "hideHiddenFromSearch" to hideHiddenFromSearch.toString(),
        "showSmartAlbums" to showSmartAlbums.toString(),
        "autoCollectionsEnabled" to autoCollectionsEnabled.toString(),
        "showMemoryShortcut" to showMemoryShortcut.toString(),
        "trashShowDaysLeft" to trashShowDaysLeft.toString(),
        "confirmPermanentDelete" to confirmPermanentDelete.toString(),
        "confirmMoveToTrash" to (!skipTrashPrompt).toString(),
        "deleteBehavior" to deleteBehavior.name,
        "groupByMonthPinchOut" to groupByMonthPinchOut.toString(),
        "saveSearchHistory" to saveSearchHistory.toString(),
        "fuzzySearch" to fuzzySearch.toString(),
        "thumbCacheLimitMb" to thumbCacheLimitMb.toString(),
        "galleryPerformance" to galleryPerformance.name,
    )

    fun serialize(): String = toMap().entries.joinToString("\n") { "${it.key}=${it.value}" }

    companion object {
        fun fromMap(m: Map<String, String>): RayaSettings {
            val d = RayaSettings()
            fun b(k: String, def: Boolean) = m[k]?.toBooleanStrictOrNull() ?: def
            fun i(k: String, def: Int) = m[k]?.toIntOrNull() ?: def
            fun f(k: String, def: Float) = m[k]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: def
            fun <E : Enum<E>> e(k: String, def: E, values: Array<E>): E =
                values.firstOrNull { it.name == m[k] } ?: def
            val deletion = e("deleteBehavior", d.deleteBehavior, DeleteBehavior.entries.toTypedArray())
            // Penyederhanaan 26 Des 2026: perilaku yang tidak lagi jadi
            // pilihan pengguna dipin ke keputusan desain (d.*). Nilai lama
            // di penyimpanan/cadangan dinormalisasi di sini, satu pintu.
            // Yang tetap dibaca: pilihan yang masih ada di Pengaturan,
            // kontrol kontekstual (kolom album via pinch, sembunyikan
            // screenshot/unduhan di Momen), dan kunci app.
            return RayaSettings(
                language = e("language", d.language, LanguageMode.entries.toTypedArray()),
                albumColumns = i("albumColumns", d.albumColumns).coerceIn(1, 5),
                thumbCornerDp = d.thumbCornerDp,
                thumbSpacingDp = d.thumbSpacingDp,
                dateHeader = e("dateHeader", d.dateHeader, DateHeaderStyle.entries.toTypedArray())
                    .let { if (it == DateHeaderStyle.Sembunyi) DateHeaderStyle.Lengkap else it },
                stackBursts = b("stackBursts", false) || b("stackSimilarPhotos", false),
                stackSimilarPhotos = b("stackBursts", false) || b("stackSimilarPhotos", false),
                hideMomentScreenshots = b("hideMomentScreenshots", d.hideMomentScreenshots),
                hideMomentDownloads = b("hideMomentDownloads", d.hideMomentDownloads),
                gridLayout = e("gridLayout", d.gridLayout, GridLayoutMode.entries.toTypedArray()),
                badgeDuration = d.badgeDuration,
                badgeVideoQuality = d.badgeVideoQuality,
                badgeAlbumApp = d.badgeAlbumApp,
                badgeAi = d.badgeAi,
                badgeFavorite = d.badgeFavorite,
                badgeFormat = d.badgeFormat,
                bottomBarLabels = d.bottomBarLabels,
                bottomBarOrder = DEFAULT_TAB_ORDER,
                showMotif = d.showMotif,
                fontScale = f("fontScale", d.fontScale).coerceIn(0.85f, 1.3f),
                fontMode = e("fontMode", d.fontMode, FontMode.entries.toTypedArray())
                    .let { if (it == FontMode.DmSans) FontMode.Limaraya else it },
                customAccentArgb = d.customAccentArgb,
                highContrast = b("highContrast", d.highContrast),
                largeTouchTargets = b("largeTouchTargets", d.largeTouchTargets),
                motion = e("motion", d.motion, MotionMode.entries.toTypedArray()),
                haptics = b("haptics", d.haptics),
                hapticIntensity = d.hapticIntensity,
                swipeBetweenTabs = d.swipeBetweenTabs,
                swipeDownSensitivity = d.swipeDownSensitivity,
                doubleTapAction = e("doubleTapAction", d.doubleTapAction, DoubleTapAction.entries.toTypedArray()),
                slideshowSeconds = i("slideshowSeconds", d.slideshowSeconds).coerceIn(2, 15),
                slideshowStyle = e("slideshowStyle", d.slideshowStyle, SlideshowStyle.entries.toTypedArray()),
                showFilmstrip = b("showFilmstrip", d.showFilmstrip),
                infoPanelDefault = d.infoPanelDefault,
                maxZoom = d.maxZoom,
                // The old key was a no-op with a true default. Opt-in again to prevent surprise playback.
                autoplayVideo = b("autoplayVideoEnabledV2", d.autoplayVideo),
                resumeVideos = d.resumeVideos,
                gifAutoplay = b("gifAutoplay", d.gifAutoplay),
                gifGridAutoplay = b("gifGridAutoplay", d.gifGridAutoplay),
                updateAutoCheck = b("updateAutoCheck", d.updateAutoCheck),
                notifyUpdates = b("notifyUpdates", d.notifyUpdates),
                loopVideo = d.loopVideo,
                muteVideoStart = d.muteVideoStart,
                autoPip = d.autoPip,
                seekStepSeconds = d.seekStepSeconds,
                gestureVolume = d.gestureVolume,
                gestureBrightness = d.gestureBrightness,
                keepScreenOnVideo = d.keepScreenOnVideo,
                stripGps = d.stripGps,
                stripDeviceExif = d.stripDeviceExif,
                stripXmpIptc = d.stripXmpIptc,
                stripAiLabel = d.stripAiLabel,
                stripFileName = d.stripFileName,
                amanPlusMaxSide = d.amanPlusMaxSide,
                amanPlusQuality = d.amanPlusQuality,
                amanPlusFormat = d.amanPlusFormat,
                warnShareOriginalGps = d.warnShareOriginalGps,
                appLock = b("appLock", d.appLock),
                galleryLockMethod = e("galleryLockMethod", d.galleryLockMethod, GalleryLockMethod.entries.toTypedArray()),
                photoHdr = d.photoHdr,
                smartEditorSuggestions = d.smartEditorSuggestions,
                autoLockMinutes = i("autoLockMinutes", d.autoLockMinutes).coerceIn(-1, 60),
                blockScreenshotVault = d.blockScreenshotVault,
                blockScreenshotApp = b("blockScreenshotApp", d.blockScreenshotApp),
                hideHiddenFromSearch = d.hideHiddenFromSearch,
                showSmartAlbums = d.showSmartAlbums,
                autoCollectionsEnabled = b("autoCollectionsEnabled", d.autoCollectionsEnabled),
                showMemoryShortcut = b("showMemoryShortcut", d.showMemoryShortcut),
                trashShowDaysLeft = d.trashShowDaysLeft,
                confirmPermanentDelete = d.confirmPermanentDelete,
                confirmMoveToTrash = !deletion.skipTrashPrompt(b("confirmMoveToTrash", d.confirmMoveToTrash)),
                deleteBehavior = deletion,
                groupByMonthPinchOut = d.groupByMonthPinchOut,
                saveSearchHistory = b("saveSearchHistory", d.saveSearchHistory),
                fuzzySearch = d.fuzzySearch,
                galleryPerformance = d.galleryPerformance,
                thumbCacheLimitMb = d.thumbCacheLimitMb,
            )
        }

        fun deserialize(raw: String?): RayaSettings {
            if (raw.isNullOrBlank()) return RayaSettings()
            val map = raw.lineSequence().mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) null else line.substring(0, idx) to line.substring(idx + 1)
            }.toMap()
            return fromMap(map)
        }
    }
}

/**
 * Lima bagian Pengaturan (26 Des 2026). keys = field yang masih jadi
 * pilihan pengguna di bagian itu dan boleh direset; field yang dipin
 * ke keputusan desain tidak perlu direset, kunci app tidak pernah.
 */
enum class SettingsSection(val keys: Set<String>) {
    Tampilan(setOf(
        "language", "dateHeader", "fontScale", "fontMode",
        "highContrast", "largeTouchTargets", "motion",
    )),
    ViewerGerak(setOf(
        "haptics", "slideshowSeconds", "slideshowStyle", "autoplayVideoEnabledV2", "gifAutoplay",
        "doubleTapAction", "showFilmstrip", "gifGridAutoplay",
    )),
    // Blokir screenshot seluruh app boleh direset; kunci app tidak pernah.
    Privasi(setOf("blockScreenshotApp")),
    Koleksi(setOf(
        "stackBursts", "stackSimilarPhotos", "confirmMoveToTrash", "deleteBehavior",
        "autoCollectionsEnabled", "showMemoryShortcut", "saveSearchHistory",
    )),
    Perangkat(setOf("updateAutoCheck", "notifyUpdates"));

    val label: String
        get() = when (this) {
            Tampilan -> t("Appearance", "Tampilan")
            ViewerGerak -> t("Viewer & motion", "Viewer & gerak")
            Privasi -> t("Privacy & sharing", "Privasi & berbagi")
            Koleksi -> t("Collections & delete", "Koleksi & hapus")
            Perangkat -> t("Device & about", "Perangkat & tentang")
        }
}

fun RayaSettings.resetSection(section: SettingsSection): RayaSettings {
    val defaults = RayaSettings().toMap()
    val merged = toMap().toMutableMap()
    section.keys.forEach { k -> defaults[k]?.let { merged[k] = it } }
    return RayaSettings.fromMap(merged)
}

data class RayaPrefs(
    val favorites: Set<String> = emptySet(),
    val pinnedBuckets: Set<Long> = emptySet(),
    val hiddenBuckets: Set<Long> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.Sistem,
    val accentMode: AccentMode = AccentMode.Samudra,
    val columns: Int = 3,
    val shareMode: ShareMode = ShareMode.Aman,
    val sortMode: SortMode = SortMode.TanggalBaru,
    val timelineGrouping: TimelineGrouping? = null,
    val searchHistory: List<String> = emptyList(),
    val settings: RayaSettings = RayaSettings(),
    val archived: Set<String> = emptySet(),
    val albumSort: AlbumSort = AlbumSort.MostItems,
    val albumOrder: List<Long> = emptyList(),
)

class PrefsStore(private val context: Context) {

    private object Keys {
        val favorites = stringSetPreferencesKey("favorite_uris")
        val pinned = stringSetPreferencesKey("pinned_buckets")
        val hidden = stringSetPreferencesKey("hidden_buckets")
        val theme = stringPreferencesKey("theme_mode")
        val accent = stringPreferencesKey("accent_mode")
        val columns = intPreferencesKey("grid_columns")
        val shareMode = stringPreferencesKey("share_mode")
        val sortMode = stringPreferencesKey("sort_mode")
        val timelineGrouping = stringPreferencesKey("timeline_grouping")
        val albumSort = stringPreferencesKey("album_sort")
        val albumOrder = stringPreferencesKey("album_order")
        val history = stringPreferencesKey("search_history")
        val settings = stringPreferencesKey("settings_v3")
        val archived = stringSetPreferencesKey("archived_uris")
        val migrated = booleanPreferencesKey("migrated_v01")
    }

    // File korup tidak boleh jadi crash loop tiap buka aplikasi:
    // jatuh ke bawaan, pola yang sama dengan store koleksi/album.
    // catch sesudah map: .catch hanya menangkap error hulu, jadi
    // ClassCastException dari tipe kunci yang berubah sesudah
    // update/restore di dalam map wajib ditangkap di sini, bukan
    // di depan map. Itu tidak boleh jadi crash loop tiap buka.
    val prefs: Flow<RayaPrefs> = context.dataStore.data
        .map { p ->
        RayaPrefs(
            favorites = p[Keys.favorites] ?: emptySet(),
            pinnedBuckets = (p[Keys.pinned] ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet(),
            hiddenBuckets = (p[Keys.hidden] ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet(),
            themeMode = ThemeMode.entries.firstOrNull { it.name == p[Keys.theme] }
                ?: ThemeMode.Sistem,
            accentMode = AccentMode.fromStored(p[Keys.accent])
                ?: AccentMode.Samudra,
            columns = (p[Keys.columns] ?: 3).coerceIn(2, 6),
            shareMode = ShareMode.entries.firstOrNull { it.name == p[Keys.shareMode] }
                ?: ShareMode.Aman,
            sortMode = SortMode.entries.firstOrNull { it.name == p[Keys.sortMode] }
                ?: SortMode.TanggalBaru,
            timelineGrouping = TimelineGrouping.entries.firstOrNull { it.name == p[Keys.timelineGrouping] },
            searchHistory = p[Keys.history]
                ?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
            settings = RayaSettings.deserialize(p[Keys.settings]),
            archived = p[Keys.archived] ?: emptySet(),
            albumSort = AlbumSort.entries.firstOrNull { it.name == p[Keys.albumSort] } ?: AlbumSort.MostItems,
            albumOrder = decodeAlbumOrder(p[Keys.albumOrder]),
        ).also { prefs ->
            // Semai cermin aksen notifikasi dari nilai tersimpan agar
            // builder sinkron membaca tema terpilih tanpa DataStore.
            mirrorNotificationAccent(
                context,
                notificationAccentArgb(prefs.accentMode, prefs.settings.customAccentArgb),
            )
        }
    }.catch { error ->
        if (error is kotlinx.coroutines.CancellationException) throw error
        emit(RayaPrefs())
    }

    suspend fun migrateFromV01IfNeeded() {
        // File korup: prefs flow sudah jatuh ke bawaan; migrasi menyerah
        // diam-diam daripada crash startup.
        val current = runCatching { context.dataStore.data.first() }.getOrNull() ?: return
        if (current[Keys.migrated] == true) return
        val legacy = context.getSharedPreferences("raya", Context.MODE_PRIVATE)
            .getStringSet("favorite_uris", emptySet()) ?: emptySet()
        context.dataStore.edit { p ->
            if (legacy.isNotEmpty() && p[Keys.favorites].isNullOrEmpty()) {
                p[Keys.favorites] = legacy
            }
            p[Keys.migrated] = true
        }
    }

    suspend fun updateFavorites(block: (Set<String>) -> Set<String>) {
        context.dataStore.edit { p -> p[Keys.favorites] = block(p[Keys.favorites].orEmpty()) }
    }

    suspend fun setFavorites(ids: Set<String>) {
        context.dataStore.edit { it[Keys.favorites] = ids }
    }

    suspend fun updatePinned(block: (Set<Long>) -> Set<Long>) {
        context.dataStore.edit { p ->
            val current = p[Keys.pinned].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
            p[Keys.pinned] = block(current).map(Long::toString).toSet()
        }
    }

    suspend fun setPinned(buckets: Set<Long>) {
        context.dataStore.edit { it[Keys.pinned] = buckets.map(Long::toString).toSet() }
    }

    suspend fun updateHidden(block: (Set<Long>) -> Set<Long>) {
        context.dataStore.edit { p ->
            val current = p[Keys.hidden].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
            p[Keys.hidden] = block(current).map(Long::toString).toSet()
        }
    }

    suspend fun setHidden(buckets: Set<Long>) {
        context.dataStore.edit { it[Keys.hidden] = buckets.map(Long::toString).toSet() }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.theme] = mode.name }
    }

    suspend fun setAccentMode(mode: AccentMode) {
        context.dataStore.edit { it[Keys.accent] = mode.name }
        // Cermin sinkron agar notifikasi berikutnya langsung sewarna;
        // mode kustom warisan disemai ulang persis saat prefs terbaca.
        mirrorNotificationAccent(context, notificationAccentArgb(mode, 0L))
    }

    suspend fun setColumns(columns: Int) {
        context.dataStore.edit { it[Keys.columns] = columns.coerceIn(2, 6) }
    }

    suspend fun setShareMode(mode: ShareMode) {
        context.dataStore.edit { it[Keys.shareMode] = mode.name }
    }

    suspend fun setTimelineGrouping(group: TimelineGrouping) {
        context.dataStore.edit { it[Keys.timelineGrouping] = group.name }
    }

    suspend fun setSortMode(mode: SortMode) {
        context.dataStore.edit { it[Keys.sortMode] = mode.name }
    }

    suspend fun setAlbumSort(mode: AlbumSort) {
        context.dataStore.edit { it[Keys.albumSort] = mode.name }
    }

    suspend fun moveAlbum(section: List<Long>, source: Long, target: Long) {
        context.dataStore.edit { prefs ->
            val current = decodeAlbumOrder(prefs[Keys.albumOrder])
            val next = moveAlbumOrder(current, section, source, target)
            if (next != current) prefs[Keys.albumOrder] = next.joinToString(",")
        }
    }

    suspend fun setSettings(settings: RayaSettings) {
        context.dataStore.edit { it[Keys.settings] = settings.serialize() }
        // Cermin sinkron kecil agar batas cache bisa dibaca saat startup.
        mirrorCacheLimit(settings)
    }

    /**
     * Baca-ubah-tulis dalam SATU edit DataStore. Versi lama membaca
     * prefs.first() lalu menulis string utuh: dua perubahan cepat
     * (toggle berurutan, slider + toggle) bisa saling menimpa dan
     * perubahan pertama hilang. Di dalam edit, transform selalu
     * diterapkan ke nilai tersimpan paling akhir.
     */
    suspend fun updateSettings(block: (RayaSettings) -> RayaSettings) {
        var cacheChanged = false
        context.dataStore.edit { p ->
            val current = RayaSettings.deserialize(p[Keys.settings])
            val updated = block(current)
            cacheChanged = current.thumbCacheLimitMb != updated.thumbCacheLimitMb
            if (updated != current) p[Keys.settings] = updated.serialize()
        }
        if (cacheChanged) mirrorCacheLimit(RayaSettings.deserialize(context.dataStore.data.first()[Keys.settings]))
    }

    private fun mirrorCacheLimit(settings: RayaSettings) {
        context.getSharedPreferences("raya_cache", Context.MODE_PRIVATE)
            .edit()
            .putInt("thumb_cache_limit_mb", settings.thumbCacheLimitMb)
            .apply()
    }

    suspend fun updateArchived(block: (Set<String>) -> Set<String>) {
        context.dataStore.edit { p -> p[Keys.archived] = block(p[Keys.archived].orEmpty()) }
    }

    suspend fun setArchived(ids: Set<String>) {
        context.dataStore.edit { it[Keys.archived] = ids }
    }

    suspend fun addSearchHistory(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        // Satu edit atomik: cek toggle + gabung riwayat dari nilai tersimpan.
        context.dataStore.edit { p ->
            if (!RayaSettings.deserialize(p[Keys.settings]).saveSearchHistory) {
                return@edit
            }
            val current = p[Keys.history]
                ?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
            val next = (listOf(q) + current
                .filter { !it.equals(q, ignoreCase = true) }).take(12)
            p[Keys.history] = next.joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { it.remove(Keys.history) }
    }
}

/** Gerbang murni worker pengelompokan otomatis: saklar fitur + jeda persisten. */
fun autoCollectionsShouldRun(enabled: Boolean, paused: Boolean): Boolean =
    enabled && !paused
