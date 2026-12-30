package com.limaraya.raya.feature.settings

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.data.canManageMedia
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.RayaNotifications
import com.limaraya.raya.data.visibleLibrary
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.data.openManageMediaSettings
import androidx.compose.foundation.horizontalScroll
import com.limaraya.raya.data.AppLock
import com.limaraya.raya.data.GalleryLockMethod
import com.limaraya.raya.data.authenticateGalleryDevice
import com.limaraya.raya.data.hasDeviceScreenLock
import com.limaraya.raya.data.t
import com.limaraya.raya.feature.collections.AutoCollections
import com.limaraya.raya.feature.collections.ProfileSettingsCard

import android.os.Build
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.accentSeedArgb
import com.limaraya.raya.data.FontMode
import com.limaraya.raya.data.DateHeaderStyle
import com.limaraya.raya.data.GridLayoutMode
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.DoubleTapAction
import com.limaraya.raya.data.LanguageMode
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.RayaSettings
import androidx.compose.foundation.lazy.itemsIndexed
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.data.SettingsSection
import com.limaraya.raya.data.ShareMode
import com.limaraya.raya.data.ThemeMode
import com.limaraya.raya.ui.components.UpdateDialog
import com.limaraya.raya.data.Updater
import com.limaraya.raya.data.UpdateCheck
import com.limaraya.raya.data.ReleaseInfo
import com.limaraya.raya.data.TimelineGrouping
import com.limaraya.raya.data.SortMode
import com.limaraya.raya.data.adaptiveGridColumns
import com.limaraya.raya.data.galleryContentWidthDp
import com.limaraya.raya.data.galleryDateGrouping
import com.limaraya.raya.data.MosaicShape
import com.limaraya.raya.data.planEditorialMosaic
import com.limaraya.raya.data.planOriginalAspectRows
import com.limaraya.raya.ui.components.EditorialMosaicLayout
import com.limaraya.raya.data.compactGridBadges
import com.limaraya.raya.data.headerLabel
import com.limaraya.raya.ui.components.GridDateHeading
import com.limaraya.raya.ui.components.ThumbnailBadgeRail
import com.limaraya.raya.data.resetSection
import com.limaraya.raya.data.rayaAboutBuildLabel
import com.limaraya.raya.ui.components.RayaLauncherArtwork
import com.limaraya.raya.ui.components.RayaLauncherIcon
import com.limaraya.raya.ui.components.LauncherIconAppearance
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaSegmented
import com.limaraya.raya.ui.theme.Bloom
import androidx.compose.ui.semantics.heading
import com.limaraya.raya.ui.theme.RayaTheme
import com.limaraya.raya.ui.theme.rememberRayaColorScheme
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pengaturan Raya: lima bagian, 41 baris. Default baik dipilihkan;
 * perilaku lain dipin ke keputusan desain (lihat RayaSettings.fromMap),
 * bukan dilempar ke pengguna. Tanpa pencarian pengaturan dan tanpa
 * rekomendasi: daftarnya cukup pendek untuk dibaca utuh.
 * Perubahan langsung tersimpan: field rinci lewat [RayaViewModel.updateSettings],
 * tema/aksen/kolom/mode bagikan lewat updatePrefs.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(vm: RayaViewModel, onBack: () -> Unit, startInAbout: Boolean = false, initialSection: String? = null) {
    val prefs by vm.prefs.collectAsState()
    val items by vm.items.collectAsState()

    // --- State optimistis (akar perbaikan pratinjau) ---
    // Versi lama: UI + pratinjau membaca HANYA dari DataStore, dan slider
    // baru menulis saat jari dilepas (onValueChangeFinished). Selama
    // digeser pratinjau diam total; sesudah dilepas pun harus menunggu
    // round-trip DataStore -> Flow -> recompose. Sekarang setiap ubahan
    // langsung masuk state lokal ini (pratinjau + kontrol bergerak saat
    // itu juga), penulisan DataStore menyusul: langsung untuk
    // switch/pilihan, ter-debounce 400 ms untuk geseran slider.
    // Override dibersihkan begitu nilai tersimpan menyusul sama persis.
    var settingsOverride by remember { mutableStateOf<RayaSettings?>(null) }
    var themeOverride by remember { mutableStateOf<ThemeMode?>(null) }
    var accentOverride by remember { mutableStateOf<AccentMode?>(null) }
    var shareOverride by remember { mutableStateOf<ShareMode?>(null) }
    val s = settingsOverride ?: prefs.settings
    val context = LocalContext.current
    val effTheme = themeOverride ?: prefs.themeMode
    val effAccent = accentOverride ?: prefs.accentMode
    val effColumns = prefs.columns
    val effShare = shareOverride ?: prefs.shareMode
    LaunchedEffect(prefs.settings) {
        if (prefs.settings == settingsOverride) settingsOverride = null
    }
    LaunchedEffect(prefs.themeMode) {
        if (prefs.themeMode == themeOverride) themeOverride = null
    }
    LaunchedEffect(prefs.accentMode) {
        if (prefs.accentMode == accentOverride) accentOverride = null
    }
    LaunchedEffect(prefs.shareMode) {
        if (prefs.shareMode == shareOverride) shareOverride = null
    }
    val scope = rememberCoroutineScope()

    // Status akses kelola media dibaca ulang tiap kembali dari pengaturan
    // sistem, supaya barisnya langsung menunjukkan aktif/belum.
    var manageMediaActive by remember { mutableStateOf(canManageMedia(context)) }
    // Real Android status, not a preference pretending the OS granted access.
    var notificationsAllowed by remember(context) { mutableStateOf(RayaNotifications.granted(context)) }
    var groupingNotificationsAllowed by remember(context) {
        mutableStateOf(RayaNotifications.channelEnabled(context, AutoCollections.CHANNEL_ID))
    }
    val activityManager = remember(context) { context.getSystemService(android.app.ActivityManager::class.java) }
    val powerManager = remember(context) { context.getSystemService(android.os.PowerManager::class.java) }
    var backgroundRestricted by remember(context) {
        mutableStateOf(activityManager?.isBackgroundRestricted == true)
    }
    var powerSaving by remember(context) { mutableStateOf(powerManager?.isPowerSaveMode == true) }
    val settingsLifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(settingsLifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                manageMediaActive = canManageMedia(context)
                notificationsAllowed = RayaNotifications.granted(context)
                groupingNotificationsAllowed = RayaNotifications.channelEnabled(context, AutoCollections.CHANNEL_ID)
                backgroundRestricted = activityManager?.isBackgroundRestricted == true
                powerSaving = powerManager?.isPowerSaveMode == true
            }
        }
        settingsLifecycle.addObserver(observer)
        onDispose { settingsLifecycle.removeObserver(observer) }
    }

    // Daftar kategori -> submenu per kategori, bukan satu scroll utuh.
    // Lima kategori saja, jadi pencarian pengaturan tidak diperlukan.
    var settingsQuery by rememberSaveable { mutableStateOf("") }
    var openSectionId by rememberSaveable(startInAbout, initialSection) { mutableStateOf(initialSection ?: if (startInAbout) "perangkat-cadangan" else null) }
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var resetSectionId by rememberSaveable { mutableStateOf<String?>(null) }
    // Save the small enum names, not document bytes, through recreation.
    var aboutTrail by rememberSaveable { mutableStateOf("") }
    fun openAbout(page: RayaAboutPage) { aboutTrail = page.name }
    fun navigateAbout(page: RayaAboutPage) { aboutTrail += "|${page.name}" }
    fun backAbout() { aboutTrail = aboutTrail.substringBeforeLast('|', "") }

    var showAppLockInfo by rememberSaveable { mutableStateOf(false) }
    var showWidgetManager by remember { mutableStateOf(false) }
    // Cadangan + pairing: satu rumah di Pengaturan, bukan tab Kamu
    // (tab Kamu fokus koleksi). State dialog di sini.
    var deviceUtility by rememberSaveable { mutableStateOf<String?>(null) }
    val collectionsStore = remember(context) { RayaCollectionsStore(context.applicationContext) }
    val deviceCollections by collectionsStore.collections.collectAsStateWithLifecycle(initialValue = emptyList())
    val deviceSmartAlbums by vm.smartAlbums.collectAsStateWithLifecycle()
    val deviceLibrary by produceState<List<com.limaraya.raya.data.MediaItem>?>(null, items, prefs.hiddenBuckets, prefs.archived) {
        value = withContext(Dispatchers.Default) {
            items.visibleLibrary(prefs.hiddenBuckets, prefs.archived)
        }
    }
    var updateInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var crashReport by remember { mutableStateOf<String?>(null) }
    var crashLoaded by remember { mutableStateOf(false) }
    var showCrashReport by remember { mutableStateOf(false) }
    var askClearCrash by remember { mutableStateOf(false) }
    var askClearPreviewCache by rememberSaveable { mutableStateOf(false) }
    var clearingPreviewCache by remember { mutableStateOf(false) }
    var previewCacheRevision by remember { mutableStateOf(0) }
    // Query only when the storage/device submenu is opened; no I/O at home startup.
    val previewCacheDiskBytes by produceState<Long?>(null, openSectionId, previewCacheRevision) {
        value = null
        if (openSectionId == "perangkat-cadangan") value = withContext(Dispatchers.IO) {
            runCatching { coil3.SingletonImageLoader.get(context.applicationContext).diskCache?.size }
                .getOrNull()
        }
    }

    LaunchedEffect(Unit) {
        crashReport = withContext(Dispatchers.IO) {
            com.limaraya.raya.data.CrashRecorder.latest(context)
        }
        crashLoaded = true
    }
    var checkingUpdate by remember { mutableStateOf(false) }

    var previewPersistJob by remember { mutableStateOf<Job?>(null) }
    var pendingPreview by remember { mutableStateOf<((RayaSettings) -> RayaSettings)?>(null) }

    val rowMinHeight = if (s.largeTouchTargets) 64.dp else 56.dp


    /** Ubah + simpan sekarang (switch, pilihan, reset, impor). */
    fun upd(block: (RayaSettings) -> RayaSettings) {
        val pending = pendingPreview
        previewPersistJob?.cancel()
        pendingPreview = null
        settingsOverride = block(settingsOverride ?: prefs.settings)
        vm.updateSettings { current -> block(pending?.invoke(current) ?: current) }
    }

    /**
     * Ubah lokal saja untuk pratinjau hidup (geseran slider/hue);
     * simpan ter-debounce, dan onCommit slider menyimpan finalnya.
     * Simpan hanya perubahan aktif, bukan snapshot seluruh pengaturan.
     */
    fun updPreview(block: (RayaSettings) -> RayaSettings) {
        val next = block(settingsOverride ?: prefs.settings)
        settingsOverride = next
        previewPersistJob?.cancel()
        pendingPreview = block
        previewPersistJob = scope.launch {
            delay(400)
            val pending = pendingPreview ?: return@launch
            pendingPreview = null
            vm.updateSettings(pending)
        }
    }

    fun setTheme(mode: ThemeMode) {
        themeOverride = mode
        vm.updatePrefs { it.setThemeMode(mode) }
    }

    fun setAccent(mode: AccentMode) {
        accentOverride = mode
        vm.updatePrefs { it.setAccentMode(mode) }
        // Ikon aplikasi mengikuti warna tema terpilih; avatar tidak berubah.
        // Diantrekan, diterapkan saat aplikasi ditinggalkan.
        RayaLauncherIcon.curatedEntries
            .firstOrNull { it.suggestedAccent == mode }
            ?.enqueue(context, LauncherIconAppearance.Light)
    }

    fun setShare(mode: ShareMode) {
        shareOverride = mode
        vm.updatePrefs { it.setShareMode(mode) }
    }

    // --- Pembangun baris ---
    fun switchRow(
        id: String,
        title: String,
        desc: String?,
        checked: Boolean,
        enabled: Boolean = true,
        onChange: (Boolean) -> Unit,
    ) = RowDef(id, title) {
        SwitchRow(title, desc, checked, enabled, rowMinHeight, onChange)
    }

    fun sliderRow(
        id: String,
        title: String,
        desc: String?,
        value: Float,
        range: ClosedFloatingPointRange<Float>,
        steps: Int,
        format: (Float) -> String,
        enabled: Boolean = true,
        onPreview: (Float) -> Unit = {},
        onCommit: (Float) -> Unit,
    ) = RowDef(id, title) {
        SliderRow(title, desc, value, range, steps, format, enabled, onPreview, onCommit)
    }

    fun <T> choiceRow(
        id: String,
        title: String,
        desc: String?,
        options: List<Pair<T, String>>,
        selected: T,
        enabled: Boolean = true,
        onSelect: (T) -> Unit,
    ) = RowDef(id, title) {
        if (options.size > 3 || id in setOf("bahasa", "mode-sampah")) {
            CompactChoiceRow(title, desc, options, selected, enabled, onSelect)
        } else {
            ChoiceRow(title, desc, options, selected, enabled, onSelect)
        }
    }

    fun <T> segmentedRow(
        id: String,
        title: String,
        desc: String?,
        options: List<Pair<T, String>>,
        selected: T,
        onSelect: (T) -> Unit,
    ) = RowDef(id, title) {
        if (options.size > 3 || id == "mode-bagikan") {
            CompactChoiceRow(title, desc, options, selected, true, onSelect)
        } else {
            SegmentedRow(title, desc, options, selected, onSelect)
        }
    }

    fun actionRow(
        id: String,
        title: String,
        desc: String?,
        buttonLabel: String,
        enabled: Boolean = true,
        destructive: Boolean = false,
        onClick: () -> Unit,
    ) = RowDef(id, title) {
        ActionRow(title, desc, buttonLabel, enabled, destructive, rowMinHeight, onClick)
    }

    // Lima bagian; kontrol tambahan hanya bila benar-benar fungsional. Perilaku lain dipin ke
    // keputusan desain di RayaSettings.fromMap, bukan dilempar ke
    // pengguna sebagai pilihan.
    val sections: List<SectionDef> = listOf(
        // ---------------------------------------------------------- Tampilan
        SectionDef(
            id = "tampilan",
            title = t("Appearance", "Tampilan"),
            subtitle = t("Theme, color, icon, and text", "Tema, warna, ikon, dan teks"),
            icon = R.drawable.ic_wallpaper,
            resetNote = t(
                "Resets theme, color, and text options. Grid lives in Moments view.",
                "Tema, warna, dan opsi teks kembali ke bawaan. Grid ada di Tampilan Momen.",
            ),
            onReset = {
                upd { it.resetSection(SettingsSection.Tampilan) }
                setTheme(ThemeMode.Sistem)
                setAccent(AccentMode.Samudra)
            },
            rows = listOf(
                choiceRow(
                    id = "bahasa",
                    title = t("Language", "Bahasa"),
                    desc = null,
                    options = listOf(
                        LanguageMode.English to "English",
                        LanguageMode.Indonesia to "Bahasa Indonesia",
                        LanguageMode.System to t("System", "Sistem"),
                    ),
                    selected = s.language,
                    onSelect = { v ->
                        I18n.mode = v
                        com.limaraya.raya.data.syncPerAppLanguage(context, v)
                        upd { it.copy(language = v) }
                    },
                ),
                RowDef("ikon-aplikasi", t("App icon", "Ikon aplikasi")) {
                    LauncherIconSetting(onAccent = { setAccent(it) })
                },
                RowDef("tema", t("Theme", "Tema")) {
                    ThemePreviewCarousel(effTheme, effAccent, s, onSelect = { setTheme(it) })
                },
                RowDef("aksen", t("Theme color", "Warna tema")) {
                    AccentRow(
                        selected = effAccent,
                        themeMode = effTheme,
                        highContrast = s.highContrast,
                        onSelectMode = { mode -> setAccent(mode) },
                    )
                },
                choiceRow(
                    id = "jenis-huruf",
                    title = t("Font family", "Jenis huruf"),
                    desc = null,
                    options = listOf(FontMode.Limaraya, FontMode.System).map { it to it.label },
                    selected = s.fontMode,
                    onSelect = { mode -> upd { it.copy(fontMode = mode) } },
                ),
                choiceRow(
                    id = "kepala-tanggal",
                    title = t("Date headers", "Kepala tanggal"),
                    desc = null,
                    options = listOf(DateHeaderStyle.Lengkap, DateHeaderStyle.Ringkas)
                        .map { it to it.label },
                    selected = s.dateHeader,
                    onSelect = { v -> upd { it.copy(dateHeader = v) } },
                ),
                sliderRow(
                    id = "ukuran-huruf",
                    title = t("Font size", "Ukuran huruf"),
                    desc = null,
                    value = s.fontScale,
                    range = 0.85f..1.3f,
                    steps = 8,
                    format = { "${(it * 100).roundToInt()}%" },
                    onPreview = { v -> updPreview { it.copy(fontScale = v) } },
                    onCommit = { v -> upd { it.copy(fontScale = v) } },
                ),
                switchRow(
                    "kontras-tinggi", t("High contrast", "Kontras tinggi"),
                    null, s.highContrast,
                ) { v -> upd { it.copy(highContrast = v) } },
                switchRow(
                    "target-sentuh", t("Large touch targets", "Target sentuh besar"),
                    null, s.largeTouchTargets,
                ) { v -> upd { it.copy(largeTouchTargets = v) } },
                choiceRow(
                    id = "gerak-antarmuka",
                    title = t("Interface motion", "Gerak antarmuka"),
                    desc = t(
                        "System reduced motion always wins over this.",
                        "Gerak dikurangi dari sistem selalu menang atas pilihan ini."),
                    options = MotionMode.entries.map { it to it.label },
                    selected = s.motion,
                    onSelect = { v -> upd { it.copy(motion = v) } },
                ),
            ),
        ),
        // ---------------------------------------------------- Viewer & gerak
        SectionDef(
            id = "viewer-gerak",
            title = t("Viewer & motion", "Viewer & gerak"),
            subtitle = t("Playback and touch feel", "Pemutaran dan rasa sentuh"),
            icon = R.drawable.ic_movie,
            resetNote = t(
                "Playback and haptics return to defaults.",
                "Pemutaran dan getaran kembali ke bawaan.",
            ),
            onReset = { upd { it.resetSection(SettingsSection.ViewerGerak) } },
            rows = listOf(
                switchRow(
                    "haptic", t("Touch haptics", "Getaran sentuh"),
                    null, s.haptics,
                ) { v -> upd { it.copy(haptics = v) } },
                choiceRow(
                    id = "ketuk-dua-kali",
                    title = t("Double tap", "Ketuk dua kali"),
                    desc = t(
                        "What double-tapping a photo in the viewer does.",
                        "Yang dilakukan ketuk dua kali pada foto di viewer."),
                    options = DoubleTapAction.entries.map { it to it.label },
                    selected = s.doubleTapAction,
                    onSelect = { v -> upd { it.copy(doubleTapAction = v) } },
                ),
                sliderRow(
                    id = "jeda-slideshow",
                    title = t("Slideshow interval", "Jeda slideshow"),
                    desc = null,
                    value = s.slideshowSeconds.toFloat(),
                    range = 2f..15f,
                    steps = 12,
                    format = { t("${it.roundToInt()} sec", "${it.roundToInt()} detik") },
                    onPreview = { v -> updPreview { it.copy(slideshowSeconds = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(slideshowSeconds = v.roundToInt()) } },
                ),
                switchRow(
                    "autoplay-video", t("Autoplay video", "Video diputar otomatis"),
                    null, s.autoplayVideo,
                ) { v -> upd { it.copy(autoplayVideo = v) } },
                switchRow(
                    "gif-autoplay", t("Animated GIF autoplay", "GIF animasi diputar otomatis"),
                    null, s.gifAutoplay,
                ) { v -> upd { it.copy(gifAutoplay = v) } },
                switchRow(
                    "filmstrip", t("Filmstrip", "Strip film"),
                    t("Thumbnail strip beside the photo in the viewer.",
                        "Strip thumbnail di samping foto pada viewer."),
                    s.showFilmstrip,
                ) { v -> upd { it.copy(showFilmstrip = v) } },
                switchRow(
                    "gif-grid", t("Play GIFs in the grid", "Putar GIF di grid"),
                    t("Animated thumbnails move in the grid; uses more battery.",
                        "Thumbnail animasi bergerak di grid; memakai lebih banyak baterai."),
                    s.gifGridAutoplay,
                ) { v -> upd { it.copy(gifGridAutoplay = v) } },
            ),
        ),
        // ------------------------------------------------- Privasi & berbagi
        SectionDef(
            id = "privasi",
            title = t("Privacy & sharing", "Privasi & berbagi"),
            subtitle = t("Safe Share and app lock", "Share Aman dan kunci app"),
            icon = R.drawable.ic_shield,
            resetNote = t("Sharing returns to Safe mode and app-wide screenshot blocking turns off. Raya lock stays unchanged.", "Berbagi kembali ke mode Aman dan blokir screenshot seluruh aplikasi mati. Kunci Raya tidak berubah."),
            onReset = {
                upd { it.resetSection(SettingsSection.Privasi) }
                setShare(ShareMode.Aman)
            },
            rows = listOf(
                segmentedRow(
                    id = "mode-bagikan",
                    title = t("Default share mode", "Mode bagikan bawaan"),
                    desc = when (effShare) {
                        ShareMode.Asli ->
                            t("Files are sent as-is, including GPS and EXIF.", "File dikirim apa adanya, termasuk GPS dan EXIF.")
                        ShareMode.Aman ->
                            t("Clean copy: GPS, device data, and file name are removed.", "Salinan bersih: GPS, data perangkat, dan nama file dibuang.")
                        ShareMode.AmanPlus ->
                            t("Checked clean copies, resized, with neutral file names.", "Salinan diperiksa, diperkecil, nama file dinetralkan.")
                    },
                    options = ShareMode.entries.map { it to it.label },
                    selected = effShare,
                    onSelect = { mode -> setShare(mode) },
                ),
                actionRow(
                    id = "kunci-app",
                    title = t("Raya lock", "Kunci Raya"),
                    desc = if (!s.appLock) t("Off. Vault has its own lock.", "Mati. Brankas punya kunci sendiri.")
                    else when (s.galleryLockMethod) {
                        GalleryLockMethod.Device -> t("Device screen lock", "Kunci layar perangkat")
                        GalleryLockMethod.RayaPin -> t("Raya PIN", "PIN Raya")
                        GalleryLockMethod.LegacyVaultPin -> t("Legacy Vault PIN", "PIN Brankas lama")
                    },
                    buttonLabel = t("Manage", "Atur"),
                    onClick = { showAppLockInfo = true },
                ),
                choiceRow(
                    id = "kunci-otomatis",
                    title = t("Auto-lock", "Kunci otomatis"),
                    desc = if (s.appLock) {
                        t("After the app is left for this long.", "Setelah app ditinggal selama ini.")
                    } else {
                        t("Turn on app lock first to use this.", "Aktifkan kunci app dulu untuk memakai ini.")
                    },
                    options = listOf(
                        0 to t("Immediately", "Langsung"), -1 to t("30 seconds", "30 detik"), 1 to t("1 min", "1 mnt"), 5 to t("5 min", "5 mnt"),
                        15 to t("15 min", "15 mnt"), 30 to t("30 min", "30 mnt"), 60 to t("60 min", "60 mnt"),
                    ),
                    selected = s.autoLockMinutes,
                    enabled = s.appLock,
                    onSelect = { v -> upd { it.copy(autoLockMinutes = v) } },
                ),
                switchRow(
                    "blokir-screenshot",
                    t("Block screenshots app-wide", "Blokir screenshot seluruh aplikasi"),
                    t("Also blocks your own screenshots. The Vault is always blocked.",
                        "Screenshot kamu sendiri juga terblokir. Brankas selalu terblokir."),
                    s.blockScreenshotApp,
                ) { v -> upd { it.copy(blockScreenshotApp = v) } },
            ),
        ),
        // --------------------------------------------------- Koleksi & hapus
        SectionDef(
            id = "koleksi-hapus",
            title = t("Collections & delete", "Koleksi & hapus"),
            subtitle = t("Grouping, Trash, and history", "Pengelompokan, Sampah, dan riwayat"),
            icon = R.drawable.ic_photo_album,
            resetNote = t(
                "Grouping returns to its default and deletion uses Android Trash with confirmation. Search history is kept.",
                "Pengelompokan kembali ke bawaan dan penghapusan memakai Sampah Android dengan konfirmasi. Riwayat pencarian tetap ada.",
            ),
            onReset = {
                upd { it.resetSection(SettingsSection.Koleksi) }
                AutoCollections.resume(context, initialDelaySeconds = 2)
            },
            rows = listOf(
                switchRow(
                    "pengelompokan-otomatis",
                    t("Automatic grouping", "Pengelompokan otomatis"),
                    t("AI sources, colors, duplicates and photo details are indexed on this device. Turning it off keeps existing results.",
                        "Sumber AI, warna, duplikat, dan detail foto diindeks di perangkat ini. Mematikannya tidak menghapus hasil yang sudah ada."),
                    s.autoCollectionsEnabled,
                ) { v ->
                    upd { it.copy(autoCollectionsEnabled = v) }
                    if (v) AutoCollections.resume(context, initialDelaySeconds = 2)
                    else {
                        AutoCollections.cancel(context)
                        AutoCollections.dismissPausedNotification(context)
                    }
                },
                actionRow(
                    id = "pengaturan-notifikasi",
                    title = t("Notification settings", "Pengaturan notifikasi"),
                    desc = when {
                        !notificationsAllowed -> t("Blocked by Android. Scan progress stays in Raya.",
                            "Diblokir Android. Progres pemindaian tetap ada di Raya.")
                        !groupingNotificationsAllowed -> t("Grouping notifications are off.", "Notifikasi pengelompokan mati.")
                        else -> t("On · manage grouping, files and updates", "Aktif · atur pengelompokan, berkas dan pembaruan")
                    },
                    buttonLabel = t("Open", "Buka"),
                    enabled = true,
                    destructive = false,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.provider.Settings
                                        .ACTION_APP_NOTIFICATION_SETTINGS,
                                ).putExtra(
                                    android.provider.Settings.EXTRA_APP_PACKAGE,
                                    context.packageName,
                                ),
                            )
                        }
                    },
                ),
                actionRow(
                    id = "akses-latar-belakang",
                    title = t("Background access", "Akses latar belakang"),
                    desc = when {
                        backgroundRestricted -> t("Restricted by Android. Scans may pause until Raya is opened.",
                            "Dibatasi Android. Pemindaian bisa tertunda hingga Raya dibuka.")
                        powerSaving -> t("Battery saver is on. Scans may be delayed.",
                            "Hemat baterai aktif. Pemindaian bisa tertunda.")
                        else -> t("Managed by Android. No extra access needed.", "Dikelola Android. Tidak perlu izin tambahan.")
                    },
                    buttonLabel = t("Open", "Buka"),
                    enabled = true,
                    destructive = false,
                    onClick = {
                        runCatching {
                            context.startActivity(android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", context.packageName, null),
                            ))
                        }
                    },
                ),
                switchRow(
                    "stack-mirip", t("Group similar photos", "Kelompokkan foto mirip"),
                    t("Bursts and similar shots stack together. No photos are deleted.",
                        "Foto beruntun dan mirip ditumpuk jadi satu. Tidak menghapus foto."),
                    s.stackBursts,
                ) { v -> upd { it.copy(stackBursts = v, stackSimilarPhotos = v) } },
                switchRow(
                    "kenangan", t("Memories", "Kenangan"),
                    t("Memories shortcut at the top of Moments.",
                        "Pintasan Kenangan di atas Momen."),
                    s.showMemoryShortcut,
                ) { v -> upd { it.copy(showMemoryShortcut = v) } },
                choiceRow(
                    id = "mode-sampah",
                    title = t("When deleting", "Saat menghapus"),
                    desc = when {
                        s.deleteBehavior == DeleteBehavior.Permanent -> t(
                            "Photos are deleted permanently. Raya always asks first.",
                            "Foto dihapus permanen. Raya selalu bertanya dulu.",
                        )
                        s.skipTrashPrompt && manageMediaActive -> t(
                            "No confirmation from Raya or Android. Photos stay in Trash for 30 days.",
                            "Tanpa konfirmasi dari Raya maupun Android. Foto tetap di Sampah 30 hari.",
                        )
                        s.skipTrashPrompt -> t(
                            "Raya does not ask; Android may still ask. Photos stay in Trash for 30 days.",
                            "Raya tidak bertanya; Android mungkin tetap bertanya. Foto tetap di Sampah 30 hari.",
                        )
                        else -> t(
                            "Raya asks first. Photos stay in Trash for 30 days.",
                            "Raya bertanya dulu. Foto tetap di Sampah 30 hari.",
                        )
                    },
                    options = listOf(
                        0 to t("Android Trash, ask first", "Sampah Android, tanya dulu"),
                        1 to t("Android Trash, don't ask", "Sampah Android, tanpa tanya"),
                        2 to t("No Trash, delete permanently", "Tanpa Sampah, hapus permanen"),
                    ),
                    selected = when {
                        s.deleteBehavior == DeleteBehavior.Permanent -> 2
                        s.skipTrashPrompt -> 1
                        else -> 0
                    },
                    onSelect = { v ->
                        upd {
                            when (v) {
                                1 -> it.withDeleteBehavior(DeleteBehavior.AndroidTrash)
                                    .withSkipTrashPrompt(true)
                                2 -> it.withDeleteBehavior(DeleteBehavior.Permanent)
                                else -> it.withDeleteBehavior(DeleteBehavior.AndroidTrash)
                                    .withSkipTrashPrompt(false)
                            }
                        }
                    },
                ),
                actionRow(
                    id = "izin-kelola-media",
                    title = t("Media management access", "Izin kelola media"),
                    desc = when {
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> t(
                            "Needs Android 12 or newer.",
                            "Butuh Android 12 atau lebih baru.",
                        )
                        manageMediaActive -> t(
                            "Active. Android no longer asks each time you delete or move photos.",
                            "Aktif. Android tidak lagi bertanya tiap kali menghapus atau memindah foto.",
                        )
                        else -> t(
                            "Optional. Turn it on once in system settings so Android stops asking each time you delete or move photos. Raya still confirms inside the app.",
                            "Opsional. Aktifkan sekali di pengaturan sistem agar Android berhenti bertanya tiap kali menghapus atau memindah foto. Raya tetap meminta konfirmasi di dalam aplikasi.",
                        )
                    },
                    buttonLabel = if (manageMediaActive) {
                        t("Manage", "Kelola")
                    } else {
                        t("Turn on", "Aktifkan")
                    },
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    onClick = { openManageMediaSettings(context) },
                ),
                switchRow(
                    "simpan-riwayat",
                    t("Save search history", "Simpan riwayat pencarian"),
                    t("Turning it off keeps existing history; clear it below.",
                        "Mematikannya tidak menghapus riwayat lama; hapus di bawah."),
                    s.saveSearchHistory,
                ) { v -> upd { it.copy(saveSearchHistory = v) } },
                actionRow(
                    id = "hapus-riwayat",
                    title = t("Clear search history", "Hapus riwayat pencarian"),
                    desc = if (prefs.searchHistory.isEmpty()) {
                        t("No saved history yet.", "Belum ada riwayat tersimpan.")
                    } else {
                        t("${prefs.searchHistory.size} searches saved on this device.", "${prefs.searchHistory.size} riwayat tersimpan di perangkat ini.")
                    },
                    buttonLabel = t("Clear", "Hapus"),
                    enabled = prefs.searchHistory.isNotEmpty(),
                    destructive = true,
                    onClick = {
                        vm.clearSearchHistory()
                        status = t("Search history cleared.", "Riwayat pencarian dihapus.")
                    },
                ),
            ),
        ),
        // ----------------------------------------------- Perangkat & tentang
        // Cadangan + pairing satu rumah di sini; tab Kamu fokus koleksi.
        SectionDef(
            id = "perangkat-cadangan",
            title = t("Device & about", "Perangkat & tentang"),
            subtitle = t("Storage, backup, updates, and version", "Penyimpanan, cadangan, pembaruan, dan versi"),
            icon = R.drawable.ic_raya_device_mobile_light,
            resetNote = t(
                "Automatic update checks and update notifications turn back on.",
                "Cek pembaruan otomatis dan notifikasi pembaruan hidup kembali."),
            onReset = { upd { it.resetSection(SettingsSection.Perangkat) } },
            rows = listOf(
                actionRow(
                    id = "clear-preview-cache",
                    title = t("Clear preview cache", "Bersihkan cache pratinjau"),
                    desc = previewCacheDiskBytes?.let { bytes ->
                        val amount = android.text.format.Formatter.formatShortFileSize(context, bytes)
                        t("On disk: $amount. Photos and edits stay.", "Di penyimpanan: $amount. Foto dan hasil edit tetap ada.")
                    } ?: t("Only temporary image previews.", "Hanya pratinjau gambar sementara."),
                    buttonLabel = if (clearingPreviewCache) t("Clearing…", "Membersihkan…") else t("Clear", "Bersihkan"),
                    enabled = !clearingPreviewCache,
                    onClick = { askClearPreviewCache = true },
                ),
                RowDef("photo-widget", t("Photo widget", "Widget foto")) {
                    ActionRow(
                        title = t("Home screen photo", "Foto layar utama"),
                        desc = null,
                        buttonLabel = t("Manage", "Kelola"), enabled = true, destructive = false,
                        minHeight = rowMinHeight, onClick = { showWidgetManager = true },
                    )
                },
                actionRow(
                    id = "cadangan-lokal",
                    title = t("Local backup", "Cadangan lokal"),
                    desc = t("Encrypted file, no cloud", "Berkas terenkripsi, tanpa cloud"),
                    buttonLabel = t("Open backup", "Buka cadangan"),
                    enabled = deviceLibrary != null,
                    onClick = { deviceUtility = "encbackup" },
                ),
                actionRow(
                    id = "pasangkan-hp",
                    title = t("Pair phones", "Pasangkan HP"),
                    desc = t("Send photos by QR code", "Kirim foto lewat kode QR"),
                    buttonLabel = t("Open", "Buka"),
                    enabled = deviceLibrary != null,
                    onClick = { deviceUtility = "pairing" },
                ),
                RowDef("tentang-raya", t("About Raya Gallery", "Tentang Raya Gallery")) {
                    val locale = I18n.locale
                    val label = remember(context, locale) {
                        rayaAboutBuildLabel(Updater.installedVersionName(context), locale)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val selection = remember(context) { RayaLauncherIcon.currentSelection(context) }
                        RayaLauncherArtwork(selection.icon, Modifier.size(56.dp), selection.appearance)
                        Column(Modifier.weight(1f)) {
                            Text("Raya Gallery", style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold)
                            Text(label ?: t("Unknown build", "Build tidak diketahui"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                RowDef("kredit-raya", t("Creator and project links", "Tautan kreator dan proyek")) {
                    RayaAboutLinks(Modifier.padding(horizontal = Bloom.gutter, vertical = Bloom.compactGutter))
                },
                switchRow(
                    "cek-update-otomatis",
                    t("Check for updates automatically", "Cek pembaruan otomatis"),
                    t("Checks at launch up to once a day.",
                        "Mengecek saat aplikasi dibuka, maksimal sekali sehari."),
                    s.updateAutoCheck,
                ) { v -> upd { it.copy(updateAutoCheck = v) } },
                switchRow(
                    "notifikasi-pembaruan",
                    t("Update notifications", "Notifikasi pembaruan"),
                    t("One quiet note per version when an update is ready.",
                        "Satu kabar senyap per versi saat pembaruan tersedia."),
                    s.notifyUpdates,
                ) { v -> upd { it.copy(notifyUpdates = v) } },
                RowDef("cek-update", t("Check for updates", "Cek pembaruan")) {
                    ActionRow(
                        t("Check for updates", "Cek pembaruan"),
                        null,
                        if (checkingUpdate) t("Checking…", "Mengecek…") else t("Check", "Cek"),
                        !checkingUpdate, false, rowMinHeight,
                        onClick = {
                            checkingUpdate = true
                            scope.launch {
                                try {
                                    when (val result = Updater.checkStatus(context)) {
                                        is UpdateCheck.Available -> updateInfo = result.release
                                        UpdateCheck.UpToDate -> {
                                            status = t("No newer stable build.", "Versi stabil terbaru sudah terpasang.")
                                        }
                                        UpdateCheck.ManifestUnavailable -> {
                                            status = t("Update info for stable isn't available yet. Open GitHub Releases to check manually.", "Info pembaruan stabil belum tersedia. Buka GitHub Releases untuk cek manual.")
                                        }
                                        UpdateCheck.InvalidManifest -> {
                                            status = t("This release's update info is invalid. Open GitHub Releases instead.", "Info pembaruan rilis ini tidak valid. Buka GitHub Releases saja.")
                                        }
                                        UpdateCheck.Unreachable -> {
                                            status = t("Couldn't reach GitHub. Check your connection.", "GitHub tidak terjangkau. Cek koneksimu.")
                                        }
                                        is UpdateCheck.ServerError -> if (result.status == 403 || result.status == 429) {
                                            status = t("GitHub limited requests. Try later.", "Permintaan dibatasi GitHub. Coba nanti.")
                                        } else {
                                            status = t("GitHub returned error ${result.status}.", "GitHub mengembalikan error ${result.status}.")
                                        }
                                    }
                                } finally {
                                    checkingUpdate = false
                                }
                            }
                        },
                    )
                },
                actionRow(
                    id = "catatan-rilis",
                    title = t("Release notes", "Catatan rilis"),
                    desc = null,
                    buttonLabel = t("Open", "Buka"),
                    onClick = { openAbout(RayaAboutPage.Notes) },
                ),
                actionRow(
                    id = "laporan-crash",
                    title = t("Crash report", "Laporan crash"),
                    desc = when {
                        !crashLoaded -> t("Checking…", "Memeriksa…")
                        crashReport != null -> t(
                            "A crash was recorded. Stored only on this device, never sent anywhere.",
                            "Ada crash tercatat. Tersimpan hanya di perangkat ini, tidak terkirim ke mana pun.",
                        )
                        else -> t(
                            "No crash recorded on this device.",
                            "Belum ada crash tercatat di perangkat ini.",
                        )
                    },
                    buttonLabel = t("View", "Lihat"),
                    enabled = crashReport != null,
                    onClick = { showCrashReport = true },
                ),
                actionRow(
                    id = "lisensi",
                    title = t("App license", "Lisensi aplikasi"),
                    desc = null,
                    buttonLabel = t("View", "Lihat"),
                    onClick = { openAbout(RayaAboutPage.Licenses) },
                ),
                RowDef("privasi-lokal", t("Local-first privacy", "Privasi local-first")) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = rowMinHeight)
                            .padding(horizontal = Bloom.gutter, vertical = Bloom.compactGutter),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RayaIcon(
                            R.drawable.ic_shield,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                t("Local-first privacy", "Privasi local-first"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                t("Raya uses the network only for app updates and the holiday list. No photos or personal data are sent.", "Raya memakai jaringan hanya untuk pembaruan aplikasi dan daftar hari besar. Tidak ada foto atau data pribadi yang dikirim."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            ),
        ),
    )

    val openSection = sections.firstOrNull { it.id == openSectionId }
    val subpage = openSection != null
    val categoryScroll = rememberLazyListState()
    val sectionScroll = key(openSectionId) { rememberLazyListState() }
    val settingsScroll = if (subpage) sectionScroll else categoryScroll
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (s.highContrast) .72f else .32f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        // List-detail from 760dp (tablet portrait/landscape and the
        // 844×390dp landscape phone): categories stay visible in a
        // 320dp pane like Android Settings, instead of a 760dp column
        // floating in 260dp margins on a 1280dp tablet. Below that the
        // single-column category -> section flow is unchanged.
        val twoPane = maxWidth >= 760.dp
        val effectiveSection = openSection ?: sections.first()
        Column(Modifier.widthIn(max = if (twoPane) 1080.dp else 760.dp).fillMaxSize()) {
            // Kepala tetap terlihat saat daftar digeser.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 16.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackHandler(enabled = !twoPane && openSection != null && !startInAbout) {
                    openSectionId = null
                }
                IconButton(
                    onClick = {
                        if (!twoPane && openSection != null && !startInAbout) openSectionId = null
                        else onBack()
                    },
                ) {
                    RayaIcon(R.drawable.ic_arrow_back, contentDescription = t("Back", "Kembali"))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (!twoPane && openSection != null) {
                            openSection.title
                        } else {
                            t("Settings", "Pengaturan")
                        },
                        modifier = Modifier.semantics { heading() },
                        style = if (!twoPane && subpage) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!twoPane && subpage && openSection?.onReset != null) {
                    IconButton(onClick = { resetSectionId = openSection.id }) {
                        RayaIcon(R.drawable.ic_history, t("Reset this section", "Atur ulang bagian ini"))
                    }
                }
            }
            status?.let { message ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Bloom.gutter, vertical = Bloom.compactGutter),
                    shape = RoundedCornerShape(Bloom.cardRadius),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            message,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        IconButton(onClick = { status = null }) {
                            RayaIcon(
                                R.drawable.ic_close,
                                contentDescription = t("Close message", "Tutup pesan"),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            val scrollIndicator: (LazyListState) -> Modifier = { state ->
                Modifier.drawWithContent {
                    drawContent()
                    // Read scroll metrics in drawing, not composition. This is
                    // a passive affordance and does not consume vertical gestures.
                    val info = state.scrollIndicatorState ?: return@drawWithContent
                    val total = info.contentSize.toFloat()
                    val viewport = info.viewportSize.toFloat()
                    if (viewport <= 0f || total <= viewport) return@drawWithContent
                    val track = (size.height - 12.dp.toPx()).coerceAtLeast(1f)
                    val thumb = (track * viewport / total).coerceIn(minOf(28.dp.toPx(), track), track)
                    val offset = (info.scrollOffset.toFloat() / (total - viewport)).coerceIn(0f, 1f) * (track - thumb)
                    val stroke = 2.dp.toPx()
                    drawRoundRect(thumbColor,
                        topLeft = Offset(if (rtl) 3.dp.toPx() else size.width - 6.dp.toPx(), 6.dp.toPx() + offset),
                        size = Size(stroke, thumb), cornerRadius = CornerRadius(stroke / 2, stroke / 2))
                }
            }
            val categoryItems: LazyListScope.() -> Unit = {
                // Kartu avatar di atas semua section. Ini kartu profil,
                // bukan baris pengaturan; bentuk tetap 41 baris.
                item(key = "profile-card") { ProfileSettingsCard(prefs.accentMode, s.haptics, s.hapticIntensity) { setAccent(it) } }
                // Cari pengaturan: 41 baris di 5 seksi, ketik untuk
                // melompat ke barisnya tanpa hafal seksinya.
                item(key = "settings-search") {
                    androidx.compose.material3.OutlinedTextField(
                        value = settingsQuery,
                        onValueChange = { settingsQuery = it },
                        singleLine = true,
                        placeholder = { Text(t("Search settings", "Cari pengaturan")) },
                        leadingIcon = {
                            RayaIcon(R.drawable.ic_search, null, Modifier.size(Bloom.smallIcon))
                        },
                        trailingIcon = if (settingsQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { settingsQuery = "" }) {
                                    RayaIcon(R.drawable.ic_close, t("Clear", "Bersihkan"))
                                }
                            }
                        } else null,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = Bloom.compactGutter, vertical = Bloom.step),
                    )
                }
                val query = settingsQuery.trim()
                if (query.isEmpty()) {
                    items(sections, key = { it.id }) { section ->
                        CategoryCard(
                            section = section,
                            selected = twoPane && section.id == effectiveSection.id,
                        ) { openSectionId = section.id }
                    }
                } else {
                    val matches = sections.flatMap { section ->
                        section.rows.filter { it.title.contains(query, ignoreCase = true) }
                            .map { section to it }
                    }
                    if (matches.isEmpty()) {
                        item(key = "settings-search-empty") {
                            Text(
                                t("No setting matches \"$query\".", "Tidak ada pengaturan cocok \"$query\"."),
                                Modifier.padding(horizontal = Bloom.gutter, vertical = Bloom.step),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(matches, key = { "${it.first.id}-${it.second.id}" }) { (section, row) ->
                        Column(Modifier.fillMaxWidth().padding(horizontal = Bloom.fine)) {
                            Text(
                                section.title,
                                Modifier.padding(start = Bloom.gutter, top = Bloom.step),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            row.content()
                        }
                    }
                }
            }
            val detailItems: LazyListScope.(SectionDef) -> Unit = { section ->
                if (twoPane) item(key = "detail-title-${section.id}") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 2.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            section.title,
                            Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (section.onReset != null) IconButton(
                            onClick = { resetSectionId = section.id },
                        ) {
                            RayaIcon(R.drawable.ic_history, t("Reset this section", "Atur ulang bagian ini"))
                        }
                    }
                }
                    settingGroups(section).forEachIndexed { index, group ->
                        if (group.first != null && group.second.isNotEmpty()) {
                            item(key = "group-title-${section.id}-$index") {
                                Text(
                                    group.first.orEmpty(), Modifier.padding(start = Bloom.gutter, end = Bloom.gutter, top = if (index == 0) Bloom.fine else Bloom.gutter, bottom = Bloom.fine).semantics { heading() },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (section.id == "tampilan" &&
                            group.second.any { it.id == "kepala-tanggal" }
                        ) {
                            item(key = "timeline-grid-preview") {
                                SettingsGridPreview(
                                    s = s, columns = effColumns,
                                    themeMode = effTheme, accentMode = effAccent,
                                    grouping = galleryDateGrouping(
                                        prefs.sortMode == SortMode.TanggalBaru || prefs.sortMode == SortMode.TanggalLama,
                                        prefs.timelineGrouping, s.dateHeader, effColumns, s.groupByMonthPinchOut,
                                    ),
                                )
                            }
                        }
                        itemsIndexed(group.second, key = { _, row -> "${section.id}-${row.id}" }) { rowIndex, row ->
                            Column(Modifier.fillMaxWidth().padding(horizontal = Bloom.fine)) {
                                if (rowIndex > 0) HorizontalDivider(Modifier.padding(horizontal = Bloom.gutter),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .56f))
                                row.content()
                            }
                        }
                    }
            }
            if (twoPane) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        Modifier.width(320.dp).fillMaxHeight().then(scrollIndicator(categoryScroll)),
                        state = categoryScroll,
                        contentPadding = PaddingValues(top = Bloom.compactGutter, bottom = Bloom.area),
                        verticalArrangement = Arrangement.spacedBy(Bloom.fine),
                        content = categoryItems,
                    )
                    Box(
                        Modifier.width(1.dp).fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = .56f)),
                    )
                    LazyColumn(
                        Modifier.weight(1f).fillMaxHeight().then(scrollIndicator(sectionScroll)),
                        state = sectionScroll,
                        contentPadding = PaddingValues(top = Bloom.compactGutter, bottom = Bloom.area),
                    ) { detailItems(effectiveSection) }
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().then(scrollIndicator(settingsScroll)),
                    state = settingsScroll,
                    contentPadding = PaddingValues(top = Bloom.compactGutter, bottom = Bloom.area),
                    verticalArrangement = Arrangement.spacedBy(if (subpage) 0.dp else Bloom.fine),
                ) {
                    if (openSection == null) categoryItems() else detailItems(openSection)
                }
            }
        }

    }

    // --- Dialog atur ulang per bagian ---
    val resetTarget = sections.firstOrNull { it.id == resetSectionId }
    if (resetTarget != null && resetTarget.onReset != null) {
        RayaAlertDialog(
            onDismissRequest = { resetSectionId = null },
            title = { Text(t("Reset ${resetTarget.title}?", "Atur ulang ${resetTarget.title}?")) },
            text = { Text(resetTarget.resetNote ?: "") },
            confirmButton = {
                TextButton(
                    onClick = {
                        resetTarget.onReset?.invoke()
                        resetSectionId = null
                        status = t("${resetTarget.title} reset to defaults.", "Bagian ${resetTarget.title} diatur ulang ke bawaan.")
                    },
                ) { Text(t("Reset", "Atur ulang")) }
            },
            dismissButton = {
                TextButton(onClick = { resetSectionId = null }) { Text(t("Cancel", "Batal")) }
            },
        )
    }

    if (showWidgetManager) com.limaraya.raya.feature.shortcuts.PhotoWidgetDialog(
        item = null, onDismiss = { showWidgetManager = false },
    )
    if (showAppLockInfo) {
        GalleryLockControls(
            settings = s,
            onDismiss = { showAppLockInfo = false },
            onSave = { enabled, method ->
                upd { it.copy(appLock = enabled, galleryLockMethod = method) }
                showAppLockInfo = false
            },
        )
    }

    if (showCrashReport) {
        val report = crashReport.orEmpty()
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        RayaAlertDialog(
            onDismissRequest = { showCrashReport = false },
            title = { Text(t("Crash report", "Laporan crash")) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        t("Stored only on this device. Share it only if you want help diagnosing.",
                            "Tersimpan hanya di perangkat ini. Bagikan hanya bila kamu ingin dibantu memeriksa."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(report, style = MaterialTheme.typography.bodySmall,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(report))
                        status = t("Crash report copied.", "Laporan crash disalin.")
                    }) { Text(t("Copy", "Salin")) }
                    TextButton(onClick = {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "Raya Gallery crash report")
                            putExtra(android.content.Intent.EXTRA_TEXT, report)
                        }
                        runCatching {
                            context.startActivity(
                                com.limaraya.raya.ui.components.chooserWithGrant(
                                    context, send,
                                    t("Share crash report", "Bagikan laporan crash"),
                                    emptyList(),
                                ),
                            )
                        }.onFailure {
                            status = t("No app can receive the report.", "Tidak ada aplikasi penerima laporan.")
                        }
                    }) { Text(t("Share", "Bagikan")) }
                    TextButton(onClick = { showCrashReport = false }) {
                        Text(t("Close", "Tutup"))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { askClearCrash = true }) {
                    Text(t("Delete", "Hapus"), color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
    if (askClearPreviewCache) RayaAlertDialog(
        onDismissRequest = { askClearPreviewCache = false },
        title = { Text(t("Clear preview cache?", "Bersihkan cache pratinjau?")) },
        text = { Text(t("Previews will load again when needed. Photos, collections, presets and edits stay untouched.",
            "Pratinjau akan dimuat ulang saat dibutuhkan. Foto, koleksi, preset, dan hasil edit tetap utuh.")) },
        confirmButton = { TextButton(onClick = {
            askClearPreviewCache = false
            clearingPreviewCache = true
            scope.launch {
                try {
                    val cleared = withContext(Dispatchers.IO) {
                        runCatching {
                            // Use Coil's own cache API; never recursively delete cacheDir:
                            // editors, sharing and Vault have separate temporary sessions there.
                            val loader = coil3.SingletonImageLoader.get(context.applicationContext)
                            loader.memoryCache?.clear()
                            loader.diskCache?.clear()
                        }.isSuccess
                    }
                    status = if (cleared) t("Preview cache cleared.", "Cache pratinjau dibersihkan.")
                    else t("Couldn't fully clear the preview cache. Try again.", "Cache pratinjau belum bersih seluruhnya. Coba lagi.")
                    previewCacheRevision++
                } finally { clearingPreviewCache = false }
            }
        }) { Text(t("Clear", "Bersihkan")) } },
        dismissButton = { TextButton(onClick = { askClearPreviewCache = false }) { Text(t("Cancel", "Batal")) } },
    )

    if (askClearCrash) RayaAlertDialog(
        onDismissRequest = { askClearCrash = false },
        title = { Text(t("Delete crash reports?", "Hapus laporan crash?")) },
        text = { Text(t("Recorded crash reports on this device will be removed.",
            "Laporan crash yang tercatat di perangkat ini akan dihapus.")) },
        confirmButton = { TextButton(onClick = {
            askClearCrash = false
            showCrashReport = false
            scope.launch {
                withContext(Dispatchers.IO) {
                    com.limaraya.raya.data.CrashRecorder.clear(context)
                }
                crashReport = null
                status = t("Crash reports deleted.", "Laporan crash dihapus.")
            }
        }) { Text(t("Delete", "Hapus"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = {
            TextButton(onClick = { askClearCrash = false }) { Text(t("Cancel", "Batal")) }
        },
    )

    when (deviceUtility) {
        "pairing" -> deviceLibrary?.let { library ->
            com.limaraya.raya.feature.collections.PairingSheet(
                library, onDismiss = { deviceUtility = null })
        }
        "encbackup" -> deviceLibrary?.let { library ->
            com.limaraya.raya.feature.collections.EncryptedBackupDialog(
                collections = deviceCollections, smartAlbums = deviceSmartAlbums,
                library = library,
                onDismiss = { deviceUtility = null },
                onOpenCollectionBackup = { deviceUtility = "backup" },
            )
        }
        "backup" -> deviceLibrary?.let { library ->
            com.limaraya.raya.feature.collections.CollectionBackupDialog(
                collections = deviceCollections, visibleLibrary = library,
                isLibraryCurrent = {
                    deviceLibrary === library &&
                        vm.items.value === items &&
                        vm.prefs.value.hiddenBuckets == prefs.hiddenBuckets &&
                        vm.prefs.value.archived == prefs.archived
                },
                onDismiss = { deviceUtility = null },
            )
        }
    }

    updateInfo?.let { info ->
        UpdateDialog(info) { updateInfo = null }
    }

    if (aboutTrail.isNotEmpty()) {
        val activePage = RayaAboutPage.entries.firstOrNull { it.name == aboutTrail.substringAfterLast('|') }
        activePage?.let { page ->
            RayaAboutDocumentDialog(
                page = page,
                onClose = { aboutTrail = "" },
                onNavigate = ::navigateAbout,
                onBack = if ('|' in aboutTrail) ::backAbout else null,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Model baris/bagian: lima bagian, tanpa pencarian pengaturan
// ---------------------------------------------------------------------------

private data class RowDef(
    val id: String,
    val title: String,
    val content: @Composable () -> Unit,
)

private data class SectionDef(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: Int,
    val resetNote: String?,
    val onReset: (() -> Unit)?,
    val rows: List<RowDef>,
)

private fun settingGroups(section: SectionDef): List<Pair<String?, List<RowDef>>> {
    fun group(label: String?, vararg ids: String) = label to ids.toList()
    val order = when (section.id) {
        "tampilan" -> listOf(
            group(t("Style", "Gaya"), "bahasa", "ikon-aplikasi", "tema", "aksen", "jenis-huruf"),
            group(t("Moments grid", "Grid Momen"), "kepala-tanggal"),
            group(t("Text & accessibility", "Teks & aksesibilitas"), "ukuran-huruf", "kontras-tinggi", "target-sentuh"),
        )
        "viewer-gerak" -> listOf(
            group(t("Touch", "Sentuh"), "haptic"),
            group(t("Playback", "Pemutaran"), "jeda-slideshow", "autoplay-video", "gif-autoplay"),
        )
        "privasi" -> listOf(
            group(t("Sharing", "Berbagi"), "mode-bagikan"),
            group(t("Lock", "Kunci"), "kunci-app", "kunci-otomatis"),
        )
        "koleksi-hapus" -> listOf(
            group(t("Grouping", "Pengelompokan"), "pengelompokan-otomatis", "stack-mirip",
                "pengaturan-notifikasi", "akses-latar-belakang"),
            group(t("Delete", "Hapus"), "mode-sampah", "izin-kelola-media"),
            group(t("Search", "Pencarian"), "hapus-riwayat"),
        )
        // Id seksi tetap perangkat-cadangan (dijaga source-check).
        "perangkat-cadangan" -> listOf(
            group(t("Device", "Perangkat"), "photo-widget", "cadangan-lokal", "pasangkan-hp"),
            group(t("Storage", "Penyimpanan"), "clear-preview-cache"),
            group(t("About", "Tentang"), "tentang-raya", "kredit-raya"),
            group(t("Updates", "Pembaruan"), "cek-update", "catatan-rilis"),
            group(t("Project", "Proyek"), "laporan-crash", "lisensi", "privasi-lokal"),
        )
        else -> emptyList()
    }
    val byId = section.rows.associateBy { it.id }
    val used = order.flatMap { it.second }.toSet()
    return order.mapNotNull { (label, ids) ->
        ids.mapNotNull(byId::get).takeIf { it.isNotEmpty() }?.let { label to it }
    } + listOfNotNull(section.rows.filterNot { it.id in used }.takeIf { it.isNotEmpty() }?.let { null to it })
}

/** Category index is one list, not nested cards. */
@Composable
private fun CategoryCard(section: SectionDef, selected: Boolean = false, onClick: () -> Unit) {
    val interaction = remember(section.id) { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = Bloom.compactGutter)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .clip(RoundedCornerShape(Bloom.toolRadius))
                .background(if (selected) colors.primaryContainer else Color.Transparent)
                .semantics { this.selected = selected }
                .pressScale(interaction, pressedScale = .985f)
                .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
                .padding(horizontal = Bloom.step, vertical = Bloom.step),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Bloom.gutter),
        ) {
            RayaIcon(section.icon, null, Modifier.size(Bloom.icon), colors.primary)
            Column(Modifier.weight(1f)) {
                Text(section.title, color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(section.subtitle, style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RayaIcon(R.drawable.ic_keyboard_arrow_down, null,
                Modifier.size(Bloom.smallIcon).graphicsLayer { rotationZ = -90f }, colors.onSurfaceVariant)
        }
        HorizontalDivider(Modifier.padding(start = 46.dp), color = colors.outlineVariant.copy(alpha = .56f))
    }
}

// ---------------------------------------------------------------------------
// Kontrol baris
// ---------------------------------------------------------------------------

@Composable
private fun RowTitle(title: String, desc: String?, enabled: Boolean = true) {
    Text(
        title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        },
    )
    if (desc != null) {
        Spacer(Modifier.height(2.dp))
        Text(
            desc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
                .copy(alpha = if (enabled) 1f else 0.55f),
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    desc: String?,
    checked: Boolean,
    enabled: Boolean,
    minHeight: Dp,
    onChange: (Boolean) -> Unit,
) {
    val interaction = remember(title) {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .pressScale(interaction, pressedScale = 0.99f)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onValueChange = onChange,
            )
            .padding(horizontal = 18.dp, vertical = if (desc == null) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) { RowTitle(title, desc, enabled) }
        Spacer(Modifier.width(14.dp))
        // Klik ditangani barisnya (target besar); switch hanya penunjuk visual.
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun SliderRow(
    title: String,
    desc: String?,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    format: (Float) -> String,
    enabled: Boolean,
    onPreview: (Float) -> Unit,
    onCommit: (Float) -> Unit,
) {
    // Nilai lokal selama geser. Setiap gerakan diteruskan ke onPreview
    // (state optimistis + pratinjau hidup, simpan ter-debounce), nilai
    // final disimpan saat jari dilepas. Sinkron dari luar (reset/impor)
    // hanya saat tidak sedang digeser, supaya remember(value) tidak
    // me-reset state di tengah gestur.
    var local by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (!dragging) local = value
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .alpha(if (enabled) 1f else 0.55f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { RowTitle(title, desc, enabled) }
            Spacer(Modifier.width(12.dp))
            Text(
                format(local),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
        Slider(
            value = local.coerceIn(range.start, range.endInclusive),
            onValueChange = {
                dragging = true
                local = it
                onPreview(it)
            },
            onValueChangeFinished = {
                dragging = false
                onCommit(local)
            },
            valueRange = range,
            steps = steps,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = title },
        )
    }
}

@Composable
private fun <T> CompactChoiceRow(
    title: String,
    desc: String?,
    options: List<Pair<T, String>>,
    selected: T,
    enabled: Boolean,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val values = if (options.any { it.first == selected }) options
        else options + (selected to selected.toString())
    val current = values.first { it.first == selected }.second
    BoxWithConstraints(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button) {
            expanded = true
        }.heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val valueWidth = maxWidth * 0.42f
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) { RowTitle(title, desc, enabled) }
            Text(
                current,
                Modifier.widthIn(max = valueWidth),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.55f),
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            RayaIcon(
                R.drawable.ic_native_chevron_right, null, Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.55f),
            )
        }
    }
    if (expanded) {
        RayaAlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text(title) },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())
                    .selectableGroup()) {
                    values.forEach { (value, label) ->
                        Row(
                            Modifier.fillMaxWidth().selectable(
                                selected = value == selected,
                                role = Role.RadioButton,
                                onClick = { expanded = false; onSelect(value) },
                            ).heightIn(min = 48.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = value == selected, onClick = null)
                            Column(Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { expanded = false }) { Text(t("Close", "Tutup")) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(
    title: String,
    desc: String?,
    options: List<Pair<T, String>>,
    selected: T,
    enabled: Boolean,
    onSelect: (T) -> Unit,
) {
    // Nilai hasil impor yang tidak ada di daftar tetap ditampilkan terpilih.
    val allOptions = if (options.any { it.first == selected }) {
        options
    } else {
        options + (selected to selected.toString())
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { RowTitle(title, desc, enabled) }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            allOptions.forEach { (value, label) ->
                RayaChoiceChip(
                    label = label,
                    selected = value == selected,
                    enabled = enabled,
                    onClick = { onSelect(value) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SegmentedRow(
    title: String,
    desc: String?,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { RowTitle(title, desc) }
        }
        Spacer(Modifier.height(10.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val font = MaterialTheme.typography.labelLarge.fontSize.value * LocalDensity.current.fontScale
            val widest = options.maxOfOrNull { it.second.length } ?: 0
            val compactCell = maxWidth.value / options.size.coerceAtLeast(1)
            if (font > 19f || compactCell < 44f + widest * font * .40f) {
                FlowRow(
                    Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    options.forEach { (value, label) ->
                        RayaChoiceChip(
                            label = label,
                            selected = value == selected,
                            onClick = { onSelect(value) },
                        )
                    }
                }
            } else {
                RayaSegmented(
                    options = options,
                    selected = selected,
                    onSelect = onSelect,
                )
            }
        }
    }
}

@Composable
private fun ActionRow(
    title: String,
    desc: String?,
    buttonLabel: String,
    enabled: Boolean,
    destructive: Boolean,
    minHeight: Dp,
    onClick: () -> Unit,
) {
    val control: @Composable () -> Unit = {
        RayaSecondaryButton(
            label = buttonLabel,
            onClick = onClick,
            enabled = enabled,
            danger = destructive,
        )
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().heightIn(min = minHeight)
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        val font = MaterialTheme.typography.bodyLarge.fontSize.value * LocalDensity.current.fontScale
        if (maxWidth.value < 220f || (maxWidth.value < 420f && font > 21f)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RowTitle(title, desc, enabled)
                Box(Modifier.align(Alignment.End)) { control() }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { RowTitle(title, desc, enabled) }
                Spacer(Modifier.width(14.dp))
                control()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Warna tema: tepat enam warna Kala (biru induk + lima member)
// ---------------------------------------------------------------------------

@Composable
private fun AccentRow(
    selected: AccentMode,
    themeMode: ThemeMode,
    highContrast: Boolean,
    onSelectMode: (AccentMode) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        RowTitle(t("Theme color", "Warna tema"), null)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AccentMode.offered.forEach { mode ->
                // Swatch menampilkan seed Kala persis sebagai identitas;
                // skema Material-nya disesuaikan kontras di accentScheme.
                val seed = Color(requireNotNull(accentSeedArgb(mode, 0L)))
                val palette = rememberRayaColorScheme(themeMode, mode, 0L, highContrast)
                Column(
                    Modifier
                        .width(76.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .selectable(
                            selected = mode == selected,
                            role = Role.RadioButton,
                            onClick = { onSelectMode(mode) },
                        )
                        .padding(vertical = 6.dp)
                        .semantics {
                            contentDescription = t(
                                "Theme color ${mode.label}",
                                "Warna tema ${mode.label}",
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(seed)
                            .then(
                                if (mode == selected) {
                                    Modifier.border(
                                        3.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape,
                                    )
                                } else {
                                    Modifier.border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        CircleShape,
                                    )
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (mode == selected) {
                            RayaIcon(
                                R.drawable.ic_check,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                // Emas Kirana terang: centang gelap agar terbaca.
                                tint = if (seed.luminance() > 0.45f) Color(0xFF2A1E05)
                                    else palette.onPrimary,
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        color = if (mode == selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (mode == selected) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Pratinjau grid Momen
// ---------------------------------------------------------------------------

/** A sample row uses exactly the same layout rules and badge composables as the gallery. */
@Composable
private fun SettingsGridPreview(
    s: RayaSettings,
    columns: Int,
    themeMode: ThemeMode,
    accentMode: AccentMode,
    grouping: TimelineGrouping,
) {
    val config = LocalConfiguration.current
    val contentWidth = galleryContentWidthDp(config.screenWidthDp, config.screenHeightDp)
    val count = adaptiveGridColumns(columns, contentWidth)
    val edge = 2
    val gap = s.thumbSpacingDp
    val maximumWidth = (count * 110 + edge * 2 + gap * (count - 1)).coerceAtMost(620)
    val zone = remember { java.time.ZoneId.systemDefault() }
    val exampleTime = remember(zone) { java.time.LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli() }
    RayaTheme(themeMode = themeMode, accentMode = accentMode, settings = s) {
        val colors = MaterialTheme.colorScheme
        val tiles = listOf(colors.primaryContainer, colors.secondaryContainer, colors.tertiaryContainer)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            if (grouping != TimelineGrouping.None) {
                GridDateHeading(grouping.headerLabel(exampleTime, zone))
            }
            if (s.gridLayout != GridLayoutMode.Grid) {
                val blocks = if (s.gridLayout == GridLayoutMode.OriginalAspect)
                    planOriginalAspectRows(0, count * 2, count, { index -> listOf(1.45f, 0.75f, 1f)[index % 3] })
                else planEditorialMosaic(0, (count + 1) * 2 - 3, count, { MosaicShape.Standard })
                val block = blocks.first()
                EditorialMosaicLayout(
                    block, gap,
                    Modifier.widthIn(max = maximumWidth.dp).fillMaxWidth().padding(horizontal = edge.dp),
                ) { tile ->
                    val sample = tile.offset % 3
                    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(s.thumbCornerDp.dp))
                        .background(tiles[sample])) {
                        val compact = compactGridBadges(maxWidth.value, LocalDensity.current.fontScale)
                        ThumbnailBadgeRail(
                            ai = s.badgeAi && sample == 1,
                            favorite = s.badgeFavorite && sample == 1,
                            duration = if (s.badgeDuration && sample == 0) "0:42" else null,
                            gif = s.badgeDuration && sample == 2,
                            format = null,
                            compact = compact,
                            quality = null,
                        )
                    }
                }
            } else Row(
                Modifier.widthIn(max = maximumWidth.dp).fillMaxWidth().padding(horizontal = edge.dp),
                horizontalArrangement = Arrangement.spacedBy(gap.dp),
            ) {
                repeat(count) { index ->
                    BoxWithConstraints(
                        Modifier.weight(1f).aspectRatio(1f)
                            .clip(RoundedCornerShape(s.thumbCornerDp.dp)).background(tiles[index % tiles.size]),
                    ) {
                        val samples = index % 3
                        ThumbnailBadgeRail(
                            ai = s.badgeAi && samples == 1,
                            favorite = s.badgeFavorite && samples == 1,
                            duration = if (s.badgeDuration && samples == 0) "0:42" else null,
                            gif = s.badgeDuration && samples == 2,
                            format = null,
                            compact = compactGridBadges(maxWidth.value, LocalDensity.current.fontScale),
                            quality = null,
                        )
                    }
                }
            }
            if (count != columns) {
                Text(t("$count columns in this window", "$count kolom di jendela ini"),
                    Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LauncherIconSetting(onAccent: (AccentMode) -> Unit) {
    val context = LocalContext.current
    var selection by remember(context) { mutableStateOf(RayaLauncherIcon.currentSelection(context)) }
    var failed by remember { mutableStateOf(false) }
    val choices = RayaLauncherIcon.curatedEntries
    val active = selection.icon
    val fixedLight = selection.appearance == LauncherIconAppearance.Light
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t("App icon", "Ikon aplikasi"), style = MaterialTheme.typography.titleSmall)
        LauncherIconCarousel(choices, active, fixedLight) { icon ->
            // Diantrekan saja: alias diterapkan saat aplikasi ditinggalkan,
            // pilihan terpilih langsung tampil dari antrean.
            failed = !icon.enqueue(context, LauncherIconAppearance.Light)
            selection = RayaLauncherIcon.currentSelection(context)
            if (!failed && selection.icon == icon) icon.accentFor(android.os.Build.VERSION.SDK_INT)?.let(onAccent)
        }
        // Legacy Auto/Dark aliases still work until the user picks a color.
        if (active !in choices || !fixedLight) {
            Text(t("Select an icon to apply it.", "Pilih ikon untuk memakainya."),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val pendingDiffers = remember(context, selection) {
            RayaLauncherIcon.enabledSelection(context) != selection
        }
        if (pendingDiffers) {
            Text(t("Applies after you leave Raya.", "Berlaku setelah kamu keluar dari Raya."),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (failed) Text(t("Could not change icon. Try again.", "Ikon gagal diganti. Coba lagi."),
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun LauncherIconCarousel(
    icons: List<RayaLauncherIcon>,
    active: RayaLauncherIcon,
    fixedLight: Boolean,
    onSelect: (RayaLauncherIcon) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val state = rememberLazyListState(initialFirstVisibleItemIndex = icons.indexOf(active).coerceAtLeast(0))
    val fontScale = LocalDensity.current.fontScale
    LazyRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        state = state,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(icons, key = { it.name }) { icon ->
            val selected = fixedLight && active == icon
            Column(
                Modifier.width(if (fontScale > 1.3f) 100.dp else 80.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(selected = selected, role = Role.RadioButton) { onSelect(icon) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier.size(60.dp).clip(RoundedCornerShape(16.dp))
                        .border(if (selected) 2.dp else 1.dp,
                            if (selected) colors.primary else colors.outlineVariant, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    RayaLauncherArtwork(icon, Modifier.size(52.dp), LauncherIconAppearance.Light)
                }
                Text(icon.label, style = MaterialTheme.typography.labelSmall,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ThemePreviewCarousel(
    selected: ThemeMode, accentMode: AccentMode, settings: RayaSettings, onSelect: (ThemeMode) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t("Theme", "Tema"), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                val preview = rememberRayaColorScheme(mode, accentMode, settings.customAccentArgb, settings.highContrast)
                val shape = RoundedCornerShape(14.dp)
                val current = mode == selected
                Column(Modifier.width(104.dp).clip(shape)
                    .selectable(selected = current, role = Role.RadioButton, onClick = { onSelect(mode) })
                    .padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Column(Modifier.fillMaxWidth().height(56.dp).clip(shape).background(preview.surface)
                        .border(2.dp, if (current) preview.primary else preview.outlineVariant, shape)
                        .padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.width(30.dp).height(4.dp).background(preview.primary, CircleShape))
                        Box(Modifier.fillMaxWidth().height(22.dp).background(preview.primaryContainer, RoundedCornerShape(5.dp)))
                    }
                    Text(mode.label, style = MaterialTheme.typography.labelMedium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (current) colors.primary else colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun GalleryLockControls(
    settings: RayaSettings,
    onDismiss: () -> Unit,
    onSave: (Boolean, GalleryLockMethod) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signal = remember { android.os.CancellationSignal() }
    androidx.compose.runtime.DisposableEffect(signal) { onDispose { signal.cancel() } }
    val currentCanLock = settings.appLock && (settings.galleryLockMethod != GalleryLockMethod.LegacyVaultPin ||
        AppLock.hasPin(context))
    var verified by remember { mutableStateOf(!currentCanLock) }
    var creatingPin by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    @Composable fun PinBox(value: String, label: String, update: (String) -> Unit) {
        androidx.compose.material3.OutlinedTextField(
            value = value, onValueChange = { update(it.filter { c -> c in '0'..'9' }.take(12)) },
            label = { Text(label) }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    fun authenticateDevice(after: () -> Unit) =
        authenticateGalleryDevice(context, signal, after) { error = it.toString() }
    RayaAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(t("Raya lock", "Kunci Raya")) },
        text = {
            Column {
                if (!verified) {
                    if (settings.galleryLockMethod != GalleryLockMethod.Device) {
                        PinBox(pin, if (settings.galleryLockMethod == GalleryLockMethod.RayaPin)
                            t("Raya PIN", "PIN Raya") else t("Existing Vault PIN", "PIN Brankas lama")) { pin = it }
                    } else Text(t("Confirm your device lock to make changes.", "Konfirmasi kunci perangkat untuk mengubah pengaturan."))
                } else if (creatingPin) {
                    PinBox(pin, t("New Raya PIN (6–12 digits)", "PIN Raya baru (6–12 angka)")) { pin = it }
                    PinBox(confirmation, t("Confirm PIN", "Konfirmasi PIN")) { confirmation = it }
                } else {
                    Text(t("This locks Raya, not other gallery apps or the Vault.", "Ini mengunci Raya, bukan aplikasi galeri lain atau Brankas."))
                    TextButton(enabled = context.hasDeviceScreenLock(), onClick = {
                        authenticateDevice { onSave(true, GalleryLockMethod.Device) }
                    }) { Text(t("Use device lock", "Pakai kunci perangkat")) }
                    TextButton(onClick = { creatingPin = true; pin = ""; error = null }) {
                        Text(t("Use a separate Raya PIN", "Pakai PIN Raya terpisah"))
                    }
                    if (settings.appLock) TextButton(onClick = { onSave(false, settings.galleryLockMethod) }) {
                        Text(t("Turn off Raya lock", "Matikan Kunci Raya"))
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (!verified) TextButton(enabled = !busy, onClick = {
                if (settings.galleryLockMethod == GalleryLockMethod.Device) {
                    authenticateDevice { verified = true; error = null }
                } else if (pin.length >= 4) {
                    val entered = pin
                    pin = ""
                    busy = true
                    scope.launch {
                        val valid = withContext(Dispatchers.IO) {
                            AppLock.verifyPin(context, entered, gallery = settings.galleryLockMethod == GalleryLockMethod.RayaPin)
                        }
                        busy = false
                        if (valid) { verified = true; error = null } else {
                            error = t("PIN didn't match or is temporarily locked.", "PIN tidak cocok atau sedang dikunci sementara.")
                        }
                    }
                }
            }) { Text(t("Verify", "Verifikasi")) }
            else if (creatingPin) TextButton(enabled = !busy && pin.length >= 6 && pin == confirmation, onClick = {
                val entered = pin
                busy = true
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { AppLock.setPin(context, entered, gallery = true) }
                    busy = false
                    if (saved) onSave(true, GalleryLockMethod.RayaPin)
                    else error = t("Couldn't save the PIN.", "PIN tidak bisa disimpan.")
                }
            }) { Text(t("Save PIN", "Simpan PIN")) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text(t("Cancel", "Batal")) }
        },
    )
}
