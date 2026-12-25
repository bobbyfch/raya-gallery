package com.limaraya.raya.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "raya")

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
    MaterialYou, Samudra, Rimba, Senja, Anggrek, Delima, Kunyit,
    Toska, Arang, MerahMuda, Indigo, BiruMalam, Kustom, Monokrom, Langit;

    val label: String
        get() = when (this) {
            MaterialYou -> "Material You"
            Samudra -> "Artistic Blue"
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
            Samudra -> t("Kala signature blue", "biru khas Kala")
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
        /** Nama lama (pra-0.5.0) dipetakan agar pilihan pengguna tidak hilang. */
        fun fromStored(name: String?): AccentMode? = when (name) {
            "Limaraya" -> Samudra
            "Burgundy" -> Delima
            "Olive" -> Rimba
            "Ungu" -> Anggrek
            "Oranye" -> Senja
            else -> entries.firstOrNull { it.name == name }
        }
    }
}

enum class FontMode {
    Limaraya, DmSans, System;

    val label: String
        get() = when (this) {
            Limaraya -> "Limaraya"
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
        Grid -> "Grid"
        Mosaic -> t("Mosaic", "Mozaik")
        OriginalAspect -> t("Original aspect", "Aspek asli")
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
    AccentMode.Samudra -> 0xFF2948B8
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
    val badgeVideoQuality: Boolean = true,
    val badgeAlbumApp: Boolean = true,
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
    val resumeVideos: Boolean = false,
    val gifAutoplay: Boolean = true,
    val gifGridAutoplay: Boolean = false,
    val updateChannel: UpdateChannel = UpdateChannel.ReleaseCandidate,
    val updateAutoCheck: Boolean = true,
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
        "updateChannel" to updateChannel.name,
        "updateAutoCheck" to updateAutoCheck.toString(),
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

    /**
     * Ekspor JSON datar (semua nilai string). Tema/aksen/kolom/mode bagikan
     * ikut bila diberikan, supaya cadangan benar-benar lengkap; file lama
     * tanpa kunci itu tetap bisa diimpor (nilai di perangkat dipertahankan).
     */
    fun toJson(
        themeMode: ThemeMode? = null,
        accentMode: AccentMode? = null,
        columns: Int? = null,
        shareMode: ShareMode? = null,
    ): String {
        val map = linkedMapOf(
            "_app" to "Raya Gallery",
            "_kind" to "pengaturan",
            "_version" to "1",
        )
        themeMode?.let { map["_themeMode"] = it.name }
        accentMode?.let { map["_accentMode"] = it.name }
        columns?.let { map["_columns"] = it.coerceIn(2, 6).toString() }
        shareMode?.let { map["_shareMode"] = it.name }
        map.putAll(toMap().filterKeys { it !in setOf("appLock", "galleryLockMethod", "autoLockMinutes") })
        return FlatJson.encode(map)
    }

    companion object {
        fun fromMap(m: Map<String, String>): RayaSettings {
            val d = RayaSettings()
            fun b(k: String, def: Boolean) = m[k]?.toBooleanStrictOrNull() ?: def
            fun i(k: String, def: Int) = m[k]?.toIntOrNull() ?: def
            fun f(k: String, def: Float) = m[k]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: def
            fun <E : Enum<E>> e(k: String, def: E, values: Array<E>): E =
                values.firstOrNull { it.name == m[k] } ?: def
            val deletion = e("deleteBehavior", d.deleteBehavior, DeleteBehavior.entries.toTypedArray())
            return RayaSettings(
                language = e("language", d.language, LanguageMode.entries.toTypedArray()),
                albumColumns = i("albumColumns", d.albumColumns).coerceIn(1, 5),
                thumbCornerDp = i("thumbCornerDp", d.thumbCornerDp).coerceIn(0, 24),
                thumbSpacingDp = i("thumbSpacingDp", d.thumbSpacingDp).coerceIn(0, 16),
                dateHeader = e("dateHeader", d.dateHeader, DateHeaderStyle.entries.toTypedArray()),
                stackBursts = b("stackBursts", d.stackBursts),
                stackSimilarPhotos = b("stackSimilarPhotos", d.stackSimilarPhotos),
                hideMomentScreenshots = b("hideMomentScreenshots", d.hideMomentScreenshots),
                hideMomentDownloads = b("hideMomentDownloads", d.hideMomentDownloads),
                gridLayout = e("gridLayout", d.gridLayout, GridLayoutMode.entries.toTypedArray()),
                badgeDuration = b("badgeDuration", d.badgeDuration),
                badgeVideoQuality = b("badgeVideoQuality", d.badgeVideoQuality),
                badgeAlbumApp = b("badgeAlbumApp", d.badgeAlbumApp),
                badgeAi = b("badgeAi", d.badgeAi),
                badgeFavorite = b("badgeFavorite", d.badgeFavorite),
                badgeFormat = b("badgeFormat", d.badgeFormat),
                bottomBarLabels = b("bottomBarLabels", d.bottomBarLabels),
                bottomBarOrder = decodeTabOrder(m["bottomBarOrder"]),
                showMotif = b("showMotif", d.showMotif),
                fontScale = f("fontScale", d.fontScale).coerceIn(0.85f, 1.3f),
                fontMode = e("fontMode", d.fontMode, FontMode.entries.toTypedArray()),
                customAccentArgb = (m["customAccentArgb"]?.toLongOrNull() ?: d.customAccentArgb) or 0xFF000000L,
                highContrast = b("highContrast", d.highContrast),
                largeTouchTargets = b("largeTouchTargets", d.largeTouchTargets),
                motion = e("motion", d.motion, MotionMode.entries.toTypedArray()),
                haptics = b("haptics", d.haptics),
                hapticIntensity = i("hapticIntensity", d.hapticIntensity).coerceIn(1, 3),
                swipeBetweenTabs = b("swipeBetweenTabs", d.swipeBetweenTabs),
                swipeDownSensitivity = f("swipeDownSensitivity", d.swipeDownSensitivity)
                    .coerceIn(0.5f, 2f),
                doubleTapAction = e("doubleTapAction", d.doubleTapAction, DoubleTapAction.entries.toTypedArray()),
                slideshowSeconds = i("slideshowSeconds", d.slideshowSeconds).coerceIn(2, 15),
                slideshowStyle = e("slideshowStyle", d.slideshowStyle, SlideshowStyle.entries.toTypedArray()),
                showFilmstrip = b("showFilmstrip", d.showFilmstrip),
                infoPanelDefault = b("infoPanelDefault", d.infoPanelDefault),
                maxZoom = f("maxZoom", d.maxZoom).coerceIn(2f, 12f),
                // The old key was a no-op with a true default. Opt-in again to prevent surprise playback.
                autoplayVideo = b("autoplayVideoEnabledV2", d.autoplayVideo),
                resumeVideos = b("resumeVideos", d.resumeVideos),
                gifAutoplay = b("gifAutoplay", d.gifAutoplay),
                gifGridAutoplay = b("gifGridAutoplay", d.gifGridAutoplay),
                updateChannel = e("updateChannel", d.updateChannel, UpdateChannel.entries.toTypedArray()),
                updateAutoCheck = b("updateAutoCheck", d.updateAutoCheck),
                loopVideo = b("loopVideo", d.loopVideo),
                muteVideoStart = b("muteVideoStart", d.muteVideoStart),
                autoPip = b("autoPip", d.autoPip),
                seekStepSeconds = i("seekStepSeconds", d.seekStepSeconds)
                    .let { if (it in listOf(5, 10, 15, 30)) it else 10 },
                gestureVolume = b("gestureVolume", d.gestureVolume),
                gestureBrightness = b("gestureBrightness", d.gestureBrightness),
                keepScreenOnVideo = b("keepScreenOnVideo", d.keepScreenOnVideo),
                stripGps = b("stripGps", d.stripGps),
                stripDeviceExif = b("stripDeviceExif", d.stripDeviceExif),
                stripXmpIptc = b("stripXmpIptc", d.stripXmpIptc),
                stripAiLabel = b("stripAiLabel", d.stripAiLabel),
                stripFileName = b("stripFileName", d.stripFileName),
                amanPlusMaxSide = i("amanPlusMaxSide", d.amanPlusMaxSide).coerceIn(640, 4096),
                amanPlusQuality = i("amanPlusQuality", d.amanPlusQuality).coerceIn(40, 100),
                amanPlusFormat = e("amanPlusFormat", d.amanPlusFormat, ShareFormat.entries.toTypedArray()),
                warnShareOriginalGps = b("warnShareOriginalGps", d.warnShareOriginalGps),
                appLock = b("appLock", d.appLock),
                galleryLockMethod = e("galleryLockMethod", d.galleryLockMethod, GalleryLockMethod.entries.toTypedArray()),
                photoHdr = b("photoHdr", d.photoHdr),
                smartEditorSuggestions = b("smartEditorSuggestions", d.smartEditorSuggestions),
                autoLockMinutes = i("autoLockMinutes", d.autoLockMinutes).coerceIn(-1, 60),
                blockScreenshotVault = b("blockScreenshotVault", d.blockScreenshotVault),
                blockScreenshotApp = b("blockScreenshotApp", d.blockScreenshotApp),
                hideHiddenFromSearch = b("hideHiddenFromSearch", d.hideHiddenFromSearch),
                showSmartAlbums = b("showSmartAlbums", d.showSmartAlbums),
                showMemoryShortcut = b("showMemoryShortcut", d.showMemoryShortcut),
                trashShowDaysLeft = b("trashShowDaysLeft", d.trashShowDaysLeft),
                confirmPermanentDelete = b("confirmPermanentDelete", d.confirmPermanentDelete),
                confirmMoveToTrash = !deletion.skipTrashPrompt(b("confirmMoveToTrash", d.confirmMoveToTrash)),
                deleteBehavior = deletion,
                groupByMonthPinchOut = b("groupByMonthPinchOut", d.groupByMonthPinchOut),
                saveSearchHistory = b("saveSearchHistory", d.saveSearchHistory),
                fuzzySearch = b("fuzzySearch", d.fuzzySearch),
                galleryPerformance = e("galleryPerformance", d.galleryPerformance, GalleryPerformanceMode.entries.toTypedArray()),
                thumbCacheLimitMb = i("thumbCacheLimitMb", d.thumbCacheLimitMb)
                    .coerceIn(32, 2048),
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

        fun fromJson(json: String): RayaSettings? = parseExport(json)?.settings

        /**
         * Baca file ekspor. Ditolak (null) bila bukan objek JSON datar,
         * atau tidak membawa penanda Raya maupun satu pun field dikenal —
         * supaya file JSON sembarang tidak mengosongkan pengaturan ke bawaan.
         */
        fun parseExport(json: String): SettingsExport? {
            val map = FlatJson.decode(json) ?: return null
            val known = RayaSettings().toMap().keys
            val hasKnownField = map.keys.any { it in known }
            if (map["_kind"] != "pengaturan" && !hasKnownField) return null
            return SettingsExport(
                settings = fromMap(map.filterKeys { it in known }),
                suppliedBadgeKeys = listOf("badgeVideoQuality", "badgeAlbumApp").filter { map[it]?.toBooleanStrictOrNull() != null }.toSet(),
                themeMode = ThemeMode.entries.firstOrNull { it.name == map["_themeMode"] },
                accentMode = AccentMode.fromStored(map["_accentMode"]),
                columns = map["_columns"]?.toIntOrNull()?.coerceIn(2, 6),
                shareMode = ShareMode.entries.firstOrNull { it.name == map["_shareMode"] },
            )
        }
    }
}

/** Hasil impor: pengaturan rinci + preferensi tingkat atas bila ada di file. */
data class SettingsExport(
    val settings: RayaSettings,
    val themeMode: ThemeMode? = null,
    val accentMode: AccentMode? = null,
    val columns: Int? = null,
    val shareMode: ShareMode? = null,
    val suppliedBadgeKeys: Set<String> = setOf("badgeVideoQuality", "badgeAlbumApp"),
) {
    /** A pre-badge backup should not silently reset a newer preference. */
    internal fun settingsWithBadgeFallback(current: RayaSettings): RayaSettings = settings.copy(
        badgeVideoQuality = if ("badgeVideoQuality" in suppliedBadgeKeys) settings.badgeVideoQuality else current.badgeVideoQuality,
        badgeAlbumApp = if ("badgeAlbumApp" in suppliedBadgeKeys) settings.badgeAlbumApp else current.badgeAlbumApp,
    )
}

/**
 * JSON datar murni Kotlin (objek satu tingkat, nilai string/angka/boolean/null)
 * untuk ekspor/impor pengaturan. Sengaja tanpa org.json: org.json di unit test
 * JVM adalah stub Android yang melempar, jadi logika ini harus bisa dites
 * tanpa perangkat. Nilai non-string dibaca sebagai teksnya ("85", "true").
 */
internal object FlatJson {
    fun encode(map: Map<String, String>): String = buildString {
        append("{\n")
        map.entries.forEachIndexed { index, (k, v) ->
            append("  ").append(quote(k)).append(": ").append(quote(v))
            if (index < map.size - 1) append(",")
            append("\n")
        }
        append("}")
    }

    private fun quote(s: String): String = buildString {
        append('"')
        for (c in s) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c < ' ') {
                    append("\\u").append(c.code.toString(16).padStart(4, '0'))
                } else {
                    append(c)
                }
            }
        }
        append('"')
    }

    fun decode(raw: String): Map<String, String>? {
        val s = raw.trim().removePrefix("\uFEFF")
        if (!s.startsWith("{") || !s.endsWith("}")) return null
        var i = 1
        val out = linkedMapOf<String, String>()
        fun skipWs() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun parseString(): String? {
            if (i >= s.length || s[i] != '"') return null
            i++
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) return null
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > s.length) return null
                                val hex = s.substring(i, i + 4)
                                sb.append(hex.toIntOrNull(16)?.toChar() ?: return null)
                                i += 4
                            }
                            else -> return null
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return null
        }
        skipWs()
        if (i < s.length && s[i] == '}') return out
        while (true) {
            skipWs()
            val key = parseString() ?: return null
            skipWs()
            if (i >= s.length || s[i] != ':') return null
            i++
            skipWs()
            if (i >= s.length) return null
            val value: String = if (s[i] == '"') {
                parseString() ?: return null
            } else {
                val start = i
                while (i < s.length && s[i] != ',' && s[i] != '}') i++
                val token = s.substring(start, i).trim()
                if (token.isEmpty() || token == "null") {
                    if (token == "null") "" else return null
                } else if (token == "true" || token == "false" ||
                    token.toDoubleOrNull() != null
                ) {
                    token
                } else {
                    return null
                }
            }
            out[key] = value
            skipWs()
            if (i >= s.length) return null
            when (s[i]) {
                ',' -> i++
                '}' -> return if (i == s.length - 1) out else null
                else -> return null
            }
        }
    }
}

enum class SettingsSection(val keys: Set<String>) {
    Tampilan(
                setOf(
            "language", "albumColumns", "thumbCornerDp", "thumbSpacingDp", "dateHeader", "gridLayout",
            "badgeDuration", "badgeVideoQuality", "badgeAlbumApp", "badgeAi", "badgeFavorite", "badgeFormat",
            "bottomBarLabels", "bottomBarOrder", "showMotif", "fontMode", "customAccentArgb",
        ),
    ),
    Gerak(
                setOf(
            "motion", "haptics", "hapticIntensity", "swipeBetweenTabs", "swipeDownSensitivity",
            "doubleTapAction", "slideshowSeconds", "slideshowStyle",
        ),
    ),
    Viewer(
                setOf(
            "showFilmstrip", "infoPanelDefault", "maxZoom", "autoplayVideoEnabledV2", "resumeVideos", "gifAutoplay", "gifGridAutoplay", "loopVideo",
            "muteVideoStart", "autoPip", "seekStepSeconds", "gestureVolume",
            "gestureBrightness", "keepScreenOnVideo", "photoHdr", "smartEditorSuggestions",
        ),
    ),
    Privasi(
                setOf(
            "stripGps", "stripDeviceExif", "stripXmpIptc", "stripAiLabel", "stripFileName",
            "amanPlusMaxSide", "amanPlusQuality", "amanPlusFormat", "warnShareOriginalGps",
            "blockScreenshotVault", "blockScreenshotApp",
            "hideHiddenFromSearch",
        ),
    ),
    Organisasi(
                setOf(
            "showSmartAlbums", "showMemoryShortcut", "stackBursts", "stackSimilarPhotos",
            "hideMomentScreenshots", "hideMomentDownloads",
            "groupByMonthPinchOut", "saveSearchHistory", "fuzzySearch",
        ),
    ),
    Sampah(setOf("trashShowDaysLeft", "confirmPermanentDelete", "confirmMoveToTrash", "deleteBehavior")),
    Penyimpanan(setOf("thumbCacheLimitMb", "galleryPerformance")),
    Pembaruan(setOf("updateChannel", "updateAutoCheck")),
    Aksesibilitas(setOf("fontScale", "highContrast", "largeTouchTargets"));

    val label: String
        get() = when (this) {
            Tampilan -> t("Appearance", "Tampilan")
            Gerak -> t("Motion & feel", "Gerak & rasa")
            Viewer -> t("Viewer & video", "Viewer & video")
            Privasi -> t("Privacy & sharing", "Privasi & berbagi")
            Organisasi -> t("Organize & search", "Organisasi & pencarian")
            Sampah -> t("Delete & Trash", "Hapus & Sampah")
            Penyimpanan -> t("Storage", "Penyimpanan")
            Pembaruan -> t("Updates", "Pembaruan")
            Aksesibilitas -> t("Accessibility", "Aksesibilitas")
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
    val prefs: Flow<RayaPrefs> = context.dataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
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
        )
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
