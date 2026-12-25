package com.limaraya.raya.feature.settings

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.data.canManageMedia
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.visibleLibrary
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.data.openManageMediaSettings
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.consumeRayaDocument
import com.limaraya.raya.data.galleryToolRevision
import androidx.compose.foundation.horizontalScroll
import com.limaraya.raya.data.AppLock
import com.limaraya.raya.data.GalleryLockMethod
import com.limaraya.raya.data.authenticateGalleryDevice
import com.limaraya.raya.data.hasDeviceScreenLock
import com.limaraya.raya.data.t

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.FontMode
import com.limaraya.raya.data.DateHeaderStyle
import com.limaraya.raya.data.DoubleTapAction
import com.limaraya.raya.data.GridLayoutMode
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.LanguageMode
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.SlideshowStyle
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.GalleryPerformanceMode
import com.limaraya.raya.data.recommendedSettings
import com.limaraya.raya.data.recommendedMomentColumns
import androidx.compose.foundation.lazy.itemsIndexed
import kotlinx.coroutines.CancellationException
import com.limaraya.raya.data.DeviceProfile
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.data.SettingsSection
import com.limaraya.raya.data.ShareFormat
import com.limaraya.raya.data.ShareMode
import com.limaraya.raya.data.ThemeMode
import com.limaraya.raya.ui.components.UpdateDialog
import com.limaraya.raya.ui.components.NativeIconAction
import com.limaraya.raya.data.Updater
import com.limaraya.raya.data.UpdateCheck
import com.limaraya.raya.data.UpdateChannel
import com.limaraya.raya.data.channelLabel
import com.limaraya.raya.data.ReleaseInfo
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.ALBUM_COVER_CORNER_DP
import com.limaraya.raya.data.ALBUM_GRID_EDGE_DP
import com.limaraya.raya.data.ALBUM_GRID_GAP_DP
import com.limaraya.raya.data.TimelineGrouping
import com.limaraya.raya.data.SortMode
import com.limaraya.raya.data.adaptiveAlbumColumns
import com.limaraya.raya.data.adaptiveGridColumns
import com.limaraya.raya.data.galleryContentWidthDp
import com.limaraya.raya.data.galleryDateGrouping
import com.limaraya.raya.data.MosaicShape
import com.limaraya.raya.data.planEditorialMosaic
import com.limaraya.raya.data.planOriginalAspectRows
import com.limaraya.raya.ui.components.EditorialMosaicLayout
import com.limaraya.raya.data.galleryTileWidthDp
import com.limaraya.raya.data.compactGridBadges
import com.limaraya.raya.data.headerLabel
import com.limaraya.raya.ui.components.AlbumCoverStatusBadge
import com.limaraya.raya.ui.components.AlbumGridCaption
import com.limaraya.raya.ui.components.GridDateHeading
import com.limaraya.raya.ui.components.ThumbnailBadgeRail
import com.limaraya.raya.ui.components.ThumbnailBadgeIcon
import com.limaraya.raya.ui.components.thumbnailBadgeScale
import com.limaraya.raya.data.resetSection
import com.limaraya.raya.data.StorageAlbumUsage
import com.limaraya.raya.data.largestStorageAlbums
import com.limaraya.raya.data.rayaAboutBuildLabel
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.RayaLauncherArtwork
import com.limaraya.raya.ui.components.RayaLauncherIcon
import com.limaraya.raya.ui.components.LauncherIconAppearance
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.BottomBarOrderDialog
import com.limaraya.raya.ui.theme.Bloom
import androidx.compose.ui.semantics.heading
import com.limaraya.raya.ui.theme.RayaTheme
import com.limaraya.raya.ui.theme.rememberRayaColorScheme
import java.io.InputStream
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pengaturan Raya v0.3 — dalam tapi tetap ringan dibaca.
 *
 * Semua baris didefinisikan sebagai data (judul + kata kunci + isi) supaya
 * pencarian di atas bisa menyaring lintas bagian tanpa menduplikasi UI.
 * Perubahan langsung tersimpan: field rinci lewat [RayaViewModel.updateSettings],
 * tema/aksen/kolom/mode bagikan lewat updatePrefs.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(vm: RayaViewModel, onBack: () -> Unit, startInAbout: Boolean = false) {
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
    var columnsOverride by remember { mutableStateOf<Int?>(null) }
    var shareOverride by remember { mutableStateOf<ShareMode?>(null) }
    val s = settingsOverride ?: prefs.settings
    val context = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val systemReduceMotion = com.limaraya.raya.ui.theme.rememberReducedMotion()
    val deviceProfile = remember(context, configuration.screenWidthDp, configuration.screenHeightDp, configuration.fontScale, systemReduceMotion) {
        val am = context.getSystemService(android.app.ActivityManager::class.java)
        val mem = android.app.ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mem)
        DeviceProfile(
            ramGb = mem.totalMem / 1_073_741_824.0,
            refreshHz = runCatching {
                (context as? android.app.Activity)?.windowManager
                    ?.defaultDisplay?.refreshRate ?: 60f
            }.getOrDefault(60f),
            screenWidthDp = galleryContentWidthDp(configuration.screenWidthDp, configuration.screenHeightDp),
            lowRamDevice = am?.isLowRamDevice ?: true,
            reduceMotion = systemReduceMotion,
            systemFontScale = configuration.fontScale,
            touchExploration = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
                ?.isTouchExplorationEnabled == true,
            freeStorageGb = runCatching {
                android.os.StatFs(context.filesDir.path).availableBytes /
                    1_073_741_824.0
            }.getOrDefault(0.0),
        )
    }
    val recommended = remember(s, deviceProfile) { recommendedSettings(s, deviceProfile) }
    val recommendedToggles = mapOf(
        "gif-autoplay" to recommended.gifAutoplay,
        "gif-grid-autoplay" to recommended.gifGridAutoplay,
        "autoplay-video" to recommended.autoplayVideo,
        "filmstrip" to recommended.showFilmstrip,
        "badge-kualitas-video" to recommended.badgeVideoQuality,
        "badge-app-album" to recommended.badgeAlbumApp,
        "target-sentuh" to recommended.largeTouchTargets,
        "editor-suggestions" to recommended.smartEditorSuggestions,
        "hapus-gps" to recommended.stripGps,
        "hapus-exif" to recommended.stripDeviceExif,
        "nama-netral" to recommended.stripFileName,
        "peringatan-gps-asli" to recommended.warnShareOriginalGps,
        "blokir-ss-vault" to recommended.blockScreenshotVault,
        "sembunyi-pencarian" to recommended.hideHiddenFromSearch,
        "konfirmasi-hapus" to recommended.skipTrashPrompt,
        "simpan-riwayat" to recommended.saveSearchHistory,
    )
    val effTheme = themeOverride ?: prefs.themeMode
    val effAccent = accentOverride ?: prefs.accentMode
    val effColumns = columnsOverride ?: prefs.columns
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
    LaunchedEffect(prefs.columns) {
        if (prefs.columns == columnsOverride) columnsOverride = null
    }
    LaunchedEffect(prefs.shareMode) {
        if (prefs.shareMode == shareOverride) shareOverride = null
    }
    val scope = rememberCoroutineScope()

    // Status akses kelola media dibaca ulang tiap kembali dari pengaturan
    // sistem, supaya barisnya langsung menunjukkan aktif/belum.
    var manageMediaActive by remember { mutableStateOf(canManageMedia(context)) }
    val settingsLifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(settingsLifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                manageMediaActive = canManageMedia(context)
            }
        }
        settingsLifecycle.addObserver(observer)
        onDispose { settingsLifecycle.removeObserver(observer) }
    }

    var query by rememberSaveable { mutableStateOf("") }
    // Pengaturan terpisah: daftar kategori -> submenu per kategori,
    // bukan satu scroll utuh. Pencarian tetap lintas kategori.
    var reorderNavigation by rememberSaveable { mutableStateOf(false) }
    var openSectionId by rememberSaveable(startInAbout) { mutableStateOf(if (startInAbout) "tentang" else null) }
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
    var askClearVoiceStories by remember { mutableStateOf(false) }
    var voiceUsageRefresh by remember { mutableStateOf(0) }
    var updateInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var crashReport by remember { mutableStateOf<String?>(null) }
    var crashLoaded by remember { mutableStateOf(false) }
    var showCrashReport by remember { mutableStateOf(false) }
    var askClearCrash by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        crashReport = withContext(Dispatchers.IO) {
            com.limaraya.raya.data.CrashRecorder.latest(context)
        }
        crashLoaded = true
    }
    var checkingUpdate by remember { mutableStateOf(false) }

    // --- Cache thumbnail Coil (disk + memori) ---
    var cacheRefresh by rememberSaveable { mutableIntStateOf(0) }
    var cacheSizes by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    LaunchedEffect(cacheRefresh) {
        cacheSizes = withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val disk = loader.diskCache?.size ?: 0L
                val memory = (loader.memoryCache?.size ?: 0).toLong()
                disk to memory
            }.getOrDefault(0L to 0L)
        }
    }

    var previewPersistJob by remember { mutableStateOf<Job?>(null) }
    var pendingPreview by remember { mutableStateOf<((RayaSettings) -> RayaSettings)?>(null) }

    // --- Ekspor / impor JSON lewat Storage Access Framework ---
    val latestExportJson by rememberUpdatedState(
        s.toJson(effTheme, effAccent, effColumns, effShare),
    )
    val documentHost = LocalRayaDocumentPicker.current
    val documentOwner = "settings-backup"
    val documentLifecycle = LocalLifecycleOwner.current.lifecycle
    val returnedDocument = documentHost?.result(documentOwner)
    var handlingDocument by remember { mutableStateOf(false) }
    LaunchedEffect(returnedDocument?.request?.token) {
        val host = documentHost ?: return@LaunchedEffect
        val token = returnedDocument?.request?.token ?: return@LaunchedEffect
        val result = consumeRayaDocument(host, documentOwner, token, documentLifecycle) ?: return@LaunchedEffect
        val uri = result.uri ?: return@LaunchedEffect
        handlingDocument = true
        scope.launch {
            try {
                if (!host.canProcess(result.request)) return@launch
                if (result.request.kind == RayaDocumentKind.Json) {
                    val json = latestExportJson
                    if (galleryToolRevision(listOf(json)) != result.request.fingerprint) {
                        status = t("Settings changed before export. Start the export again.", "Pengaturan berubah sebelum ekspor. Mulai ekspor kembali.")
                        return@launch
                    }
                    val ok = withContext(Dispatchers.IO) {
                        if (!withContext(Dispatchers.Main.immediate) { host.canProcess(result.request) &&
                                galleryToolRevision(listOf(latestExportJson)) == result.request.fingerprint })
                            return@withContext false
                        runCatching {
                            context.contentResolver.openOutputStream(uri, "wt")?.use {
                                it.write(json.toByteArray(Charsets.UTF_8))
                            } ?: error("Destination unavailable")
                        }.isSuccess
                    }
                    status = if (ok) t("Settings exported, including theme, accent, columns, and share mode.",
                        "Pengaturan diekspor, termasuk tema, aksen, kolom, dan mode bagikan.")
                    else t("Export was not completed. Try another folder.", "Ekspor tidak selesai. Coba folder lain.")
                } else if (result.request.kind == RayaDocumentKind.Open) {
                    val imported = withContext(Dispatchers.IO) {
                        if (!withContext(Dispatchers.Main.immediate) { host.canProcess(result.request) }) return@withContext null
                        runCatching {
                            val stream = context.contentResolver.openInputStream(uri)
                                ?: error("stream kosong")
                            val text = stream.use { readTextCapped(it, 1_048_576) }
                            RayaSettings.parseExport(text)
                        }.getOrNull()
                    }
                    if (!host.canProcess(result.request)) return@launch
                    if (imported == null) {
                        status = t("Import failed: the file is not valid Raya settings JSON.", "Impor gagal: file bukan JSON pengaturan Raya yang valid.")
                    } else {
                        // Kunci app sengaja tidak diubah dari file: mengaktifkan kunci
                        // tanpa PIN Vault bisa mengunci pemiliknya sendiri.
                        val nextSettings = imported.settingsWithBadgeFallback(s).copy(
                            appLock = s.appLock, galleryLockMethod = s.galleryLockMethod, autoLockMinutes = s.autoLockMinutes,
                        )
                        previewPersistJob?.cancel()
                        pendingPreview = null
                        settingsOverride = nextSettings
                        vm.updateSettings { current ->
                            imported.settingsWithBadgeFallback(current).copy(appLock = current.appLock,
                                galleryLockMethod = current.galleryLockMethod, autoLockMinutes = current.autoLockMinutes)
                        }
                        imported.themeMode?.let { mode ->
                            themeOverride = mode
                            vm.updatePrefs { it.setThemeMode(mode) }
                        }
                        imported.accentMode?.let { mode ->
                            accentOverride = mode
                            vm.updatePrefs { it.setAccentMode(mode) }
                        }
                        imported.columns?.let { cols ->
                            columnsOverride = cols
                            vm.setColumns(cols)
                        }
                        imported.shareMode?.let { mode ->
                            shareOverride = mode
                            vm.updatePrefs { it.setShareMode(mode) }
                        }
                        status = t("Settings imported. The app lock is not changed from file; ", "Pengaturan diimpor. Kunci app tidak diubah dari file; ") +
                            t("fields missing from the file return to defaults.", "field yang tidak ada di file kembali ke bawaan.")
                    }

                }
            } finally { handlingDocument = false }
        }
    }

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
    }

    fun setColumnsLocal(cols: Int) {
        columnsOverride = cols
        vm.setColumns(cols)
    }

    fun setShare(mode: ShareMode) {
        shareOverride = mode
        vm.updatePrefs { it.setShareMode(mode) }
    }

    // --- Pembangun baris (satu definisi untuk tampilan + pencarian) ---
    fun switchRow(
        id: String,
        title: String,
        keywords: String,
        desc: String?,
        checked: Boolean,
        enabled: Boolean = true,
        onChange: (Boolean) -> Unit,
    ) = RowDef(id, title, keywords, desc ?: "") {
        val suggested = recommendedToggles[id]?.takeIf { enabled && it != checked }
        val recommendation = suggested?.let { value ->
            SettingRecommendation(if (value) t("On", "Aktif") else t("Off", "Mati")) { onChange(value) }
        }
        SwitchRow(title, desc, checked, enabled, rowMinHeight, onChange, recommendation)
    }

    fun sliderRow(
        id: String,
        title: String,
        keywords: String,
        desc: String?,
        value: Float,
        range: ClosedFloatingPointRange<Float>,
        steps: Int,
        format: (Float) -> String,
        enabled: Boolean = true,
        onPreview: (Float) -> Unit = {},
        onCommit: (Float) -> Unit,
    ) = RowDef(id, title, keywords, desc ?: "") {
        // Visual taste and editing quality are preferences, not prescriptions.
        SliderRow(title, desc, value, range, steps, format, enabled, onPreview, onCommit)
    }

    fun <T> choiceRow(
        id: String,
        title: String,
        keywords: String,
        desc: String?,
        options: List<Pair<T, String>>,
        selected: T,
        enabled: Boolean = true,
        onSelect: (T) -> Unit,
    ) = RowDef(id, title, keywords, desc ?: "") {
        val suggested = options.firstOrNull { (candidate, _) ->
            enabled && candidate != selected && when (id) {
                "gerak-antarmuka" -> candidate == recommended.motion
                "batas-cache" -> candidate == recommended.thumbCacheLimitMb
                "gallery-performance" -> candidate == recommended.galleryPerformance
                "mode-sampah" -> candidate == recommended.deleteBehavior
                else -> false
            }
        }
        val recommendation = suggested?.let { (target, label) -> SettingRecommendation(label) { onSelect(target) } }
        if (options.size > 3 || id in setOf("bahasa", "kepala-tanggal", "batas-cache", "kanal-update", "jenis-huruf", "gerak-antarmuka", "kurangi-gerak", "gallery-performance")) {
            CompactChoiceRow(title, desc, options, selected, enabled, onSelect, recommendation)
        } else {
            ChoiceRow(title, desc, options, selected, enabled, onSelect, recommendation)
        }
    }

    fun <T> segmentedRow(
        id: String,
        title: String,
        keywords: String,
        desc: String?,
        options: List<Pair<T, String>>,
        selected: T,
        onSelect: (T) -> Unit,
    ) = RowDef(id, title, keywords, desc ?: "") {
        val suggested = options.firstOrNull { (candidate, _) ->
            candidate != selected && when (id) {
                "kolom-album" -> candidate == recommended.albumColumns && deviceProfile.screenWidthDp < 600
                "kolom-timeline" -> candidate == recommendedMomentColumns(s, deviceProfile) &&
                    (deviceProfile.screenWidthDp < 340 ||
                        deviceProfile.systemFontScale * s.fontScale >= 1.25f ||
                        deviceProfile.touchExploration || s.largeTouchTargets ||
                        galleryTileWidthDp(deviceProfile.screenWidthDp.toFloat(), 4f,
                            s.thumbSpacingDp, adaptiveGridColumns(effColumns, deviceProfile.screenWidthDp)) < 88f)
                "mode-bagikan" -> candidate == ShareMode.Aman && selected == ShareMode.Asli
                else -> false
            }
        }
        val recommendation = suggested?.let { (target, label) -> SettingRecommendation(label) { onSelect(target) } }
        if (options.size > 3 || id in setOf("tema", "kolom-timeline", "kolom-album", "layout-grid", "mode-bagikan")) {
            CompactChoiceRow(title, desc, options, selected, true, onSelect, recommendation)
        } else {
            SegmentedRow(title, desc, options, selected, onSelect, recommendation)
        }
    }

    fun actionRow(
        id: String,
        title: String,
        keywords: String,
        desc: String?,
        buttonLabel: String,
        enabled: Boolean = true,
        destructive: Boolean = false,
        onClick: () -> Unit,
    ) = RowDef(id, title, keywords, desc ?: "") {
        ActionRow(title, desc, buttonLabel, enabled, destructive, rowMinHeight, onClick)
    }

    val searching = query.isNotBlank()
    val tokens = remember(query) {
        query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
    }

    val sections: List<SectionDef> = listOf(
        // ---------------------------------------------------------- Tampilan
        SectionDef(
            id = "tampilan",
            title = t("Appearance", "Tampilan"),
            subtitle = t("Theme, app icon, and grid", "Tema, ikon aplikasi, dan grid"),
            icon = R.drawable.ic_wallpaper,
            resetNote = t(
                "Resets theme, accent, layout, and linked display options.",
                "Tema, aksen, tata letak, dan opsi tampilan terkait kembali ke bawaan.",
            ),
            onReset = {
                upd { it.resetSection(SettingsSection.Tampilan) }
                setTheme(ThemeMode.Sistem)
                setAccent(AccentMode.Samudra)
                setColumnsLocal(3)
            },
            rows = listOf(
                RowDef("photo-widget", t("Photo widget", "Widget foto"), "widget foto home screen layar utama wallpaper") {
                    ActionRow(
                        title = t("Home screen photo", "Foto layar utama"),
                        desc = null,
                        buttonLabel = t("Manage", "Kelola"), enabled = true, destructive = false,
                        minHeight = rowMinHeight, onClick = { showWidgetManager = true },
                    )
                },
                choiceRow(
                    id = "bahasa",
                    title = t("Language", "Bahasa"),
                    keywords = "bahasa language english indonesia inggris locale",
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
                RowDef("ikon-aplikasi", t("App icon", "Ikon aplikasi"),
                    "icon ikon launcher app logo bunga limaraya warna colorful") {
                    LauncherIconSetting(onAccent = { setAccent(it) })
                },
                RowDef("tema", t("Theme", "Tema"), "tema gelap terang sistem amoled dark light oled") {
                    ThemePreviewCarousel(effTheme, effAccent, s, onSelect = { setTheme(it) })
                },
                choiceRow(
                    id = "jenis-huruf",
                    title = t("Font family", "Jenis huruf"),
                    keywords = "font typography tipografi manrope dm sans sistem",
                    desc = null,
                    options = FontMode.entries.map { it to it.label },
                    selected = s.fontMode,
                    onSelect = { mode -> upd { it.copy(fontMode = mode) } },
                ),
                RowDef(
                    "aksen",
                    t("Accent color", "Aksen warna"),
                    "aksen warna material you biru limaraya monokrom monochrome hitam putih kustom palet",
                ) {
                    AccentRow(
                        selected = effAccent,
                        themeMode = effTheme,
                        highContrast = s.highContrast,
                        customArgb = s.customAccentArgb,
                        onSelectMode = { mode -> setAccent(mode) },
                        onCustomColor = { argb -> upd { it.copy(customAccentArgb = argb) } },
                        onCustomColorPreview = { argb ->
                            updPreview { it.copy(customAccentArgb = argb) }
                        },
                    )
                },
                switchRow(
                    "label-navigasi", t("Tab names", "Nama tab"),
                    "navigation labels bottom bar rail nama tab bilah navigasi",
                    null,
                    s.bottomBarLabels,
                ) { visible -> upd { it.copy(bottomBarLabels = visible) } },
                actionRow(
                    id = "urutan-navigasi",
                    title = t("Tab order", "Urutan tab"),
                    keywords = "reorder navigation urutan tab momen album kamu alat",
                    desc = null,
                    buttonLabel = t("Reorder", "Atur urutan"),
                    onClick = { reorderNavigation = true },
                ),
                segmentedRow(
                    id = "kolom-timeline",
                    title = t("Moments columns", "Kolom Momen"),
                    keywords = "kolom grid timeline pinch cubit jumlah",
                    desc = null,
                    options = (2..6).map { it to it.toString() },
                    selected = effColumns,
                    onSelect = { setColumnsLocal(it) },
                ),
                segmentedRow(
                    id = "kolom-album",
                    title = t("Album columns", "Kolom album"),
                    keywords = "kolom album daftar jumlah",
                    desc = t("Adapts to wider screens.", "Menyesuaikan layar lebar."),
                    options = (2..5).map { it to it.toString() },
                    selected = s.albumColumns.coerceAtLeast(2),
                    onSelect = { v -> upd { it.copy(albumColumns = v) } },
                ),
                segmentedRow(
                    id = "layout-grid",
                    title = t("Grid layout", "Layout grid"),
                    keywords = "layout grid mosaic mozaik aspect ratio aspek asli susunan thumbnail",
                    desc = null,
                    options = GridLayoutMode.entries.map { it to it.label },
                    selected = s.gridLayout,
                    onSelect = { v -> upd { it.copy(gridLayout = v) } },
                ),
                choiceRow(
                    id = "kepala-tanggal",
                    title = t("Date headers", "Kepala tanggal"),
                    keywords = "kepala tanggal header hari bulan lengkap ringkas sembunyi",
                    desc = null,
                    options = DateHeaderStyle.entries.map { it to it.label },
                    selected = s.dateHeader,
                    onSelect = { v -> upd { it.copy(dateHeader = v) } },
                ),
                sliderRow(
                    id = "sudut-thumbnail",
                    title = t("Thumbnail corners", "Sudut thumbnail"),
                    keywords = "sudut thumbnail rounded corner lengkung radius",
                    desc = null,
                    value = s.thumbCornerDp.toFloat(),
                    range = 0f..24f,
                    steps = 23,
                    format = { "${it.roundToInt()} dp" },
                    onPreview = { v -> updPreview { it.copy(thumbCornerDp = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(thumbCornerDp = v.roundToInt()) } },
                ),
                sliderRow(
                    id = "jarak-thumbnail",
                    title = t("Thumbnail spacing", "Jarak antar-thumbnail"),
                    keywords = "jarak thumbnail spacing gap renggang rapat",
                    desc = null,
                    value = s.thumbSpacingDp.toFloat(),
                    range = 0f..16f,
                    steps = 15,
                    format = { "${it.roundToInt()} dp" },
                    onPreview = { v -> updPreview { it.copy(thumbSpacingDp = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(thumbSpacingDp = v.roundToInt()) } },
                ),
                switchRow(
                    "badge-durasi", t("Video duration badge", "Badge durasi video"),
                    "badge durasi video lama waktu",
                    null, s.badgeDuration,
                ) { v -> upd { it.copy(badgeDuration = v) } },
                switchRow(
                    "badge-kualitas-video", t("Video quality", "Kualitas video"),
                    "badge kualitas video HD FHD 4K 8K resolusi resolution",
                    null, s.badgeVideoQuality,
                ) { v -> upd { it.copy(badgeVideoQuality = v) } },
                switchRow(
                    "badge-app-album", t("App icons on albums", "Ikon aplikasi pada album"),
                    "badge album app aplikasi ikon sumber folder cover sampul",
                    null, s.badgeAlbumApp,
                ) { v -> upd { it.copy(badgeAlbumApp = v) } },
                switchRow(
                    "badge-ai", t("AI label badge", "Badge label AI"),
                    "badge ai label c2pa generated buatan",
                    null, s.badgeAi,
                ) { v -> upd { it.copy(badgeAi = v) } },
                switchRow(
                    "badge-favorit", t("Favorite badge", "Badge favorit"),
                    "badge favorit hati suka",
                    null, s.badgeFavorite,
                ) { v -> upd { it.copy(badgeFavorite = v) } },
                switchRow(
                    "badge-format", t("File format badge", "Badge format file"),
                    "badge format file jpg png mp4 ekstensi",
                    null, s.badgeFormat,
                ) { v -> upd { it.copy(badgeFormat = v) } },
                switchRow(
                    "motif-bunga", t("Limaraya flower motif", "Motif bunga Limaraya"),
                    "motif bunga limaraya dekorasi header kosong",
                    null, s.showMotif,
                ) { v -> upd { it.copy(showMotif = v) } },
            ),
        ),
        // ------------------------------------------------------ Gerak & rasa
        SectionDef(
            id = "gerak",
            title = t("Motion & gestures", "Gerak & gestur"),
            subtitle = t("Animation, haptics, and gestures", "Animasi, getaran, dan gestur"),
            icon = R.drawable.ic_play_arrow,
            resetNote = t("Animation, haptics, gestures, and slideshow return to defaults.", "Animasi, getaran, gestur, dan slideshow kembali ke bawaan."),
            onReset = { upd { it.resetSection(SettingsSection.Gerak) } },
            rows = listOf(
                choiceRow(
                    id = "gerak-antarmuka",
                    title = t("Interface motion", "Gerak antarmuka"),
                    keywords = "gerak animasi transisi motion penuh ringan mati aksesibilitas kurangi gerak reduce motion",
                    desc = t("Respects Android’s motion setting.", "Mengikuti batas gerak Android."),
                    options = MotionMode.entries.map { it to it.label },
                    selected = s.motion,
                    onSelect = { v -> upd { it.copy(motion = v) } },
                ),
                switchRow(
                    "haptic", t("Touch haptics", "Getaran sentuh"),
                    "getaran sentuh haptic vibrasi umpan balik",
                    null, s.haptics,
                ) { v -> upd { it.copy(haptics = v) } },
                sliderRow(
                    id = "intensitas-haptic",
                    title = t("Haptic intensity", "Intensitas getaran"),
                    keywords = "intensitas getaran haptic kuat ringan sedang",
                    desc = null,
                    value = s.hapticIntensity.toFloat(),
                    range = 1f..3f,
                    steps = 1,
                    format = {
                        when (it.roundToInt()) {
                            1 -> t("Light", "Ringan")
                            3 -> t("Strong", "Kuat")
                            else -> t("Medium", "Sedang")
                        }
                    },
                    enabled = s.haptics,
                    onPreview = { v -> updPreview { it.copy(hapticIntensity = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(hapticIntensity = v.roundToInt()) } },
                ),
                switchRow(
                    "swipe-tabs", t("Swipe between tabs", "Geser antar tab"),
                    "swipe horizontal geser kiri kanan tab navigasi",
                    null,
                    s.swipeBetweenTabs,
                ) { v -> upd { it.copy(swipeBetweenTabs = v) } },
                sliderRow(
                    id = "sensitivitas-swipe",
                    title = t("Swipe-down sensitivity", "Sensitivitas swipe-down"),
                    keywords = "sensitivitas swipe down geser bawah tutup viewer",
                    desc = null,
                    value = s.swipeDownSensitivity,
                    range = 0.5f..2f,
                    steps = 14,
                    format = { "${fmt1(it)}×" },
                    onPreview = { v -> updPreview { it.copy(swipeDownSensitivity = v) } },
                    onCommit = { v -> upd { it.copy(swipeDownSensitivity = v) } },
                ),
                segmentedRow(
                    id = "ketuk-dua-kali",
                    title = t("Double tap", "Ketuk dua kali"),
                    keywords = "ketuk dua kali double tap zoom favorit",
                    desc = null,
                    options = DoubleTapAction.entries.map { it to it.label },
                    selected = s.doubleTapAction,
                    onSelect = { v -> upd { it.copy(doubleTapAction = v) } },
                ),
                choiceRow(
                    id = "gaya-slideshow",
                    title = t("Slideshow style", "Gaya tayangan"),
                    keywords = "slideshow motion style dissolve photo prints pan tayangan gerak cetakan",
                    desc = t("Photo effects only with Full motion. Videos keep normal playback.",
                        "Efek foto hanya saat gerak Penuh. Video tetap diputar seperti biasa."),
                    options = SlideshowStyle.entries.map { it to it.label },
                    selected = s.slideshowStyle,
                    onSelect = { v -> upd { it.copy(slideshowStyle = v) } },
                ),
                sliderRow(
                    id = "jeda-slideshow",
                    title = t("Slideshow interval", "Jeda slideshow"),
                    keywords = "jeda slideshow tayang otomatis detik interval",
                    desc = null,
                    value = s.slideshowSeconds.toFloat(),
                    range = 2f..15f,
                    steps = 12,
                    format = { t("${it.roundToInt()} sec", "${it.roundToInt()} detik") },
                    onPreview = { v -> updPreview { it.copy(slideshowSeconds = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(slideshowSeconds = v.roundToInt()) } },
                ),
            ),
        ),
        // ---------------------------------------------------- Viewer & video
        SectionDef(
            id = "viewer",
            title = t("Viewer & video", "Penampil & video"),
            subtitle = t("Full-screen photos and video playback", "Foto layar penuh dan pemutaran video"),
            icon = R.drawable.ic_movie,
            resetNote = t("All viewer and video settings return to defaults.", "Semua pengaturan viewer dan video kembali ke bawaan."),
            onReset = { upd { it.resetSection(SettingsSection.Viewer) } },
            rows = listOf(
                switchRow(
                    "filmstrip", t("Viewer filmstrip", "Filmstrip di viewer"),
                    "filmstrip strip thumbnail viewer bawah",
                    null, s.showFilmstrip,
                ) { v -> upd { it.copy(showFilmstrip = v) } },
                switchRow(
                    "panel-info", t("Info panel open by default", "Panel info terbuka bawaan"),
                    "panel info detail exif terbuka bawaan",
                    null, s.infoPanelDefault,
                ) { v -> upd { it.copy(infoPanelDefault = v) } },
                sliderRow(
                    id = "zoom-maks",
                    title = t("Maximum zoom", "Zoom maksimum"),
                    keywords = "zoom maksimum perbesar pinch kali",
                    desc = null,
                    value = s.maxZoom,
                    range = 2f..12f,
                    steps = 19,
                    format = { "${fmt1(it)}×" },
                    onPreview = { v -> updPreview { it.copy(maxZoom = v) } },
                    onCommit = { v -> upd { it.copy(maxZoom = v) } },
                ),
                switchRow(
                    "autoplay-video", t("Autoplay video", "Video diputar otomatis"),
                    "video autoplay putar otomatis mulai",
                    t("Starts muted.", "Mulai tanpa suara."), s.autoplayVideo,
                ) { v -> upd { it.copy(autoplayVideo = v) } },
                switchRow(
                    "resume-videos", t("Resume longer videos", "Lanjutkan video panjang"),
                    "resume video lanjut posisi menonton",
                    t("Turning off clears saved positions.", "Menonaktifkan menghapus posisi tersimpan."),
                    s.resumeVideos,
                ) { v -> upd { it.copy(resumeVideos = v) } },
                switchRow(
                    "gif-autoplay", t("Animated GIF autoplay", "GIF animasi diputar otomatis"),
                    "gif animated autoplay loop animasi webp",
                    null, s.gifAutoplay,
                ) { v -> upd { it.copy(gifAutoplay = v) } },
                switchRow(
                    "gif-grid-autoplay", t("Animate idle grid thumbnails", "Animasikan thumbnail saat diam"),
                    "gif webp thumbnail grid animasi diam performa scroll",
                    t("Pauses while scrolling.", "Berhenti saat menggulir."), s.gifGridAutoplay,
                ) { v -> upd { it.copy(gifGridAutoplay = v) } },
                switchRow(
                    "ulang-video", t("Loop video", "Ulang video (loop)"),
                    "ulang video loop putar terus",
                    null, s.loopVideo,
                ) { v -> upd { it.copy(loopVideo = v) } },
                switchRow(
                    "video-senyap", t("Start video muted", "Mulai video senyap"),
                    "video senyap mute bisu suara awal",
                    null, s.muteVideoStart,
                ) { v -> upd { it.copy(muteVideoStart = v) } },
                switchRow(
                    "pip-otomatis", t("Automatic Picture-in-Picture", "Picture-in-Picture otomatis"),
                    "picture in picture pip jendela kecil melayang video",
                    null, s.autoPip,
                ) { v -> upd { it.copy(autoPip = v) } },
                switchRow(
                    "photo-hdr", t("HDR photo display", "Tampilan foto HDR"),
                    "photo foto hdr sdr ultra",
                    t("Compatible Android 14+ displays.", "Layar yang mendukung, Android 14+."),
                    s.photoHdr,
                ) { v -> upd { it.copy(photoHdr = v) } },
                switchRow(
                    "editor-suggestions", t("Editor suggestions", "Saran editor"),
                    "editor suggestions auto filter enhance saran otomatis",
                    t("Filters and corrections, on-device.", "Filter dan koreksi di perangkat."),
                    s.smartEditorSuggestions,
                ) { v -> upd { it.copy(smartEditorSuggestions = v) } },
                choiceRow(
                    id = "lompatan-seek",
                    title = t("Video seek step", "Lompatan seek video"),
                    keywords = "lompatan seek video maju mundur detik skip",
                    desc = null,
                    options = listOf(5, 10, 15, 30).map { it to t("${it}s", "$it dtk") },
                    selected = s.seekStepSeconds,
                    onSelect = { v -> upd { it.copy(seekStepSeconds = v) } },
                ),
                switchRow(
                    "gestur-volume", t("Volume gesture", "Gestur volume"),
                    "gestur volume geser vertikal suara video",
                    null, s.gestureVolume,
                ) { v -> upd { it.copy(gestureVolume = v) } },
                switchRow(
                    "gestur-kecerahan", t("Brightness gesture", "Gestur kecerahan"),
                    "gestur kecerahan brightness geser vertikal video",
                    null, s.gestureBrightness,
                ) { v -> upd { it.copy(gestureBrightness = v) } },
                switchRow(
                    "layar-menyala", t("Keep screen on during video", "Layar tetap menyala saat video"),
                    "layar menyala video keep screen on tidur",
                    null, s.keepScreenOnVideo,
                ) { v -> upd { it.copy(keepScreenOnVideo = v) } },
            ),
        ),
        // ------------------------------------------------- Privasi & berbagi
        SectionDef(
            id = "privasi",
            title = t("Privacy & sharing", "Privasi & berbagi"),
            subtitle = t("Safe Share, app lock, and screenshots", "Share Aman, kunci app, dan tangkapan layar"),
            icon = R.drawable.ic_shield,
            resetNote = t("Sharing returns to Safe mode. Raya lock stays unchanged.", "Berbagi kembali ke mode Aman. Kunci Raya tidak berubah."),
            onReset = {
                upd { it.resetSection(SettingsSection.Privasi) }
                setShare(ShareMode.Aman)
            },
            rows = listOf(
                segmentedRow(
                    id = "mode-bagikan",
                    title = t("Default share mode", "Mode bagikan bawaan"),
                    keywords = "mode bagikan share asli aman aman+ kirim",
                    desc = when (effShare) {
                        ShareMode.Asli ->
                            t("Files are sent as-is, including GPS and EXIF.", "File dikirim apa adanya, termasuk GPS dan EXIF.")
                        ShareMode.Aman ->
                            t("Clean copy. Review remaining GPS and device traces.", "Salinan bersih. Tinjau sisa GPS dan data perangkat.")
                        ShareMode.AmanPlus ->
                            t("Checked clean copies with neutral file names.", "Salinan diperiksa dan nama file dinetralkan.")
                    },
                    options = ShareMode.entries.map { it to it.label },
                    selected = effShare,
                    onSelect = { mode -> setShare(mode) },
                ),
                switchRow(
                    "hapus-gps", t("Strip GPS when sharing", "Bersihkan GPS saat berbagi"),
                    "bersihkan gps lokasi koordinat share aman hapus jejak",
                    t("Off retains GPS in Safe JPEG; Void always removes it.", "Nonaktif menyimpan GPS di JPEG Aman; Void selalu membuangnya."), s.stripGps,
                ) { v -> upd { it.copy(stripGps = v) } },
                switchRow(
                    "hapus-exif", t("Strip device EXIF", "Bersihkan EXIF perangkat"),
                    "bersihkan exif perangkat kamera model share aman",
                    t("Off may retain capture data in Safe JPEG.", "Nonaktif dapat menyimpan data perangkat di JPEG Aman."), s.stripDeviceExif,
                ) { v -> upd { it.copy(stripDeviceExif = v) } },
                RowDef(
                    "metadata-tetap", t("Other metadata", "Metadata lain"),
                    "metadata xmp iptc ai c2pa provenance",
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        RowTitle(
                            t("Other metadata", "Metadata lain"),
                            t("Safe and Void remove XMP, IPTC and C2PA. Visible watermarks stay.", "Aman dan Void membuang XMP, IPTC dan C2PA. Watermark terlihat tetap ada."),
                        )
                    }
                },
                switchRow(
                    "nama-netral", t("Neutral file name", "Nama file netral"),
                    "nama file netral rename share aman",
                    null, s.stripFileName,
                ) { v -> upd { it.copy(stripFileName = v) } },
                choiceRow(
                    id = "amanplus-sisi",
                    title = t("Void longest side", "Sisi terpanjang Void"),
                    keywords = "aman+ sisi terpanjang resize ukuran piksel px",
                    desc = null,
                    options = listOf(1280, 1600, 2048, 2560, 4096).map { it to "$it px" },
                    selected = s.amanPlusMaxSide,
                    onSelect = { v -> upd { it.copy(amanPlusMaxSide = v) } },
                ),
                sliderRow(
                    id = "amanplus-kualitas",
                    title = t("Void quality", "Kualitas Void"),
                    keywords = "aman+ kualitas kompres jpeg webp persen",
                    desc = null,
                    value = s.amanPlusQuality.toFloat(),
                    range = 40f..100f,
                    steps = 11,
                    format = { "${it.roundToInt()}%" },
                    enabled = s.amanPlusFormat != ShareFormat.Png,
                    onPreview = { v -> updPreview { it.copy(amanPlusQuality = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(amanPlusQuality = v.roundToInt()) } },
                ),
                choiceRow(
                    id = "amanplus-format",
                    title = t("Void format", "Format Void"),
                    keywords = "aman+ format jpeg webp png konversi",
                    desc = t("PNG is lossless; quality affects JPEG and WebP.", "PNG tanpa kehilangan kualitas; pengaturan kualitas berlaku untuk JPEG dan WebP."),
                    options = ShareFormat.entries.map { it to it.label },
                    selected = s.amanPlusFormat,
                    onSelect = { v -> upd { it.copy(amanPlusFormat = v) } },
                ),
                switchRow(
                    "peringatan-gps-asli", t("GPS warning in Original mode", "Peringatan GPS di mode Asli"),
                    "peringatan gps mode asli share lokasi",
                    null,
                    s.warnShareOriginalGps,
                ) { v -> upd { it.copy(warnShareOriginalGps = v) } },
                actionRow(
                    id = "kunci-app",
                    title = t("Raya lock", "Kunci Raya"),
                    keywords = "security keamanan app lock fingerprint biometrik pin vault",
                    desc = if (!s.appLock) t("Off. Vault has its own lock.", "Mati. Vault punya kunci sendiri.")
                    else when (s.galleryLockMethod) {
                        GalleryLockMethod.Device -> t("Device screen lock", "Kunci layar perangkat")
                        GalleryLockMethod.RayaPin -> t("Raya PIN", "PIN Raya")
                        GalleryLockMethod.LegacyVaultPin -> t("Legacy Vault PIN", "PIN Vault lama")
                    },
                    buttonLabel = t("Manage", "Atur"),
                    onClick = { showAppLockInfo = true },
                ),
                choiceRow(
                    id = "kunci-otomatis",
                    title = t("Auto-lock", "Kunci otomatis"),
                    keywords = "kunci otomatis auto lock menit pin",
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
                    "blokir-ss-vault", t("Block screenshots in Vault", "Blokir tangkapan layar di Vault"),
                    "blokir tangkapan layar screenshot vault rekam",
                    t("Always blocked while Raya lock is on.", "Selalu diblokir selama Kunci Raya aktif."), s.blockScreenshotVault,
                ) { v -> upd { it.copy(blockScreenshotVault = v) } },
                switchRow(
                    "blokir-ss-app", t("Block screenshots app-wide", "Blokir tangkapan layar di seluruh app"),
                    "blokir tangkapan layar screenshot seluruh app rekam",
                    t("Always blocked while Raya lock is on.", "Selalu diblokir selama Kunci Raya aktif."), s.blockScreenshotApp,
                ) { v -> upd { it.copy(blockScreenshotApp = v) } },
                switchRow(
                    "sembunyi-pencarian", t("Hide private albums in search", "Sembunyikan album dari pencarian"),
                    "album tersembunyi pencarian hide search sembunyi",
                    null,
                    s.hideHiddenFromSearch,
                ) { v -> upd { it.copy(hideHiddenFromSearch = v) } },
            ),
        ),
        // ------------------------------------------- Organisasi & pencarian
        SectionDef(
            id = "organisasi",
            title = t("Organize & search", "Koleksi & pencarian"),
            subtitle = t("Collections and history", "Koleksi dan riwayat"),
            icon = R.drawable.ic_photo_album,
            resetNote = t("Organize and search settings return to defaults. ", "Pengaturan organisasi dan pencarian kembali ke bawaan. ") +
                t("Search history is not deleted.", "Riwayat pencarian tidak ikut dihapus."),
            onReset = { upd { it.resetSection(SettingsSection.Organisasi) } },
            rows = listOf(
                switchRow(
                    "album-pintar", t("Automatic collections", "Koleksi otomatis"),
                    "album pintar smart favorit screenshot video otomatis",
                    null,
                    s.showSmartAlbums,
                ) { v -> upd { it.copy(showSmartAlbums = v) } },
                switchRow(
                    "memory-shortcut", t("Memories shortcut", "Pintasan Kenangan"),
                    "memories kenangan momen pintasan kilas balik",
                    null,
                    s.showMemoryShortcut,
                ) { v -> upd { it.copy(showMemoryShortcut = v) } },
                switchRow(
                    "stack-bursts", t("Stack bursts", "Kelompokkan burst"),
                    "burst sequence photo stack foto beruntun tumpuk",
                    null, s.stackBursts,
                ) { v -> upd { it.copy(stackBursts = v) } },
                switchRow(
                    "stack-similar", t("Stack similar photos", "Kelompokkan foto serupa"),
                    "similar photo stack duplicate tampilan foto serupa tumpuk",
                    t("No photos are deleted.", "Tidak menghapus foto."), s.stackSimilarPhotos,
                ) { v -> upd { it.copy(stackSimilarPhotos = v) } },
                switchRow(
                    "pinch-bulan", t("Pinch-out groups by month", "Pinch-out mengelompokkan per bulan"),
                    "pinch out cubit bulan kelompok zoom grid",
                    null,
                    s.groupByMonthPinchOut,
                ) { v -> upd { it.copy(groupByMonthPinchOut = v) } },
                switchRow(
                    "simpan-riwayat", t("Save search history", "Simpan riwayat pencarian"),
                    "simpan riwayat pencarian history",
                    t("Existing history stays until cleared.", "Riwayat lama tetap ada hingga dihapus."),
                    s.saveSearchHistory,
                ) { v -> upd { it.copy(saveSearchHistory = v) } },
                switchRow(
                    "pencarian-lentur", t("Fuzzy search", "Pencarian lentur (fuzzy)"),
                    "pencarian lentur fuzzy typo toleran mirip",
                    t("Tolerates small typos.", "Toleran salah ketik."), s.fuzzySearch,
                ) { v -> upd { it.copy(fuzzySearch = v) } },
                actionRow(
                    id = "hapus-riwayat",
                    title = t("Clear search history", "Hapus riwayat pencarian"),
                    keywords = "hapus riwayat pencarian history bersihkan",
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
        SectionDef(
            id = "hapus-sampah",
            title = t("Delete & Trash", "Hapus & Sampah"),
            subtitle = t("Trash mode and confirmation", "Mode sampah dan konfirmasi"),
            icon = R.drawable.ic_delete,
            resetNote = t("This does not empty Trash.", "Ini tidak mengosongkan Sampah."),
            onReset = { upd { it.resetSection(SettingsSection.Sampah) } },
            rows = listOf(
                choiceRow(
                    id = "mode-sampah",
                    title = t("When deleting", "Saat menghapus"),
                    keywords = "trash sampah hapus permanen android galeri",
                    desc = t(
                        "Changing this does not empty existing Trash.",
                        "Mengganti mode tidak mengosongkan Sampah yang sudah ada.",
                    ),
                    options = listOf(
                        DeleteBehavior.AndroidTrash to t("Android Trash", "Sampah Android"),
                        DeleteBehavior.Permanent to t("No Trash", "Tanpa Sampah"),
                    ),
                    selected = s.deleteBehavior,
                ) { v -> upd { it.withDeleteBehavior(v) } },
                switchRow(
                    "konfirmasi-hapus", t("Move to Trash without asking", "Pindah ke Sampah tanpa tanya"),
                    "konfirmasi hapus sampah delete dialog skip tanpa tanya",
                    if (s.deleteBehavior == DeleteBehavior.AndroidTrash && manageMediaActive) t(
                        "Skips Raya’s prompt, and media management access keeps Android from asking too.",
                        "Melewati konfirmasi Raya, dan izin kelola media membuat Android juga tidak bertanya.",
                    ) else if (s.deleteBehavior == DeleteBehavior.AndroidTrash) t(
                        "Skips Raya’s prompt only. Android may still ask.",
                        "Hanya melewati konfirmasi Raya. Android mungkin tetap bertanya.",
                    ) else t(
                        "Turn on Android Trash to use this. Permanent deletion always asks.",
                        "Aktifkan Sampah Android untuk opsi ini. Hapus permanen selalu dikonfirmasi.",
                    ),
                    s.skipTrashPrompt,
                    enabled = s.deleteBehavior == DeleteBehavior.AndroidTrash,
                ) { v -> upd { it.withSkipTrashPrompt(v) } },
                actionRow(
                    id = "izin-kelola-media",
                    title = t("Media management access", "Izin kelola media"),
                    keywords = "izin kelola media manage media dialog android hapus tanpa tanya consent",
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
                    "sisa-hari-sampah", t("Days left in trash", "Sisa hari di sampah"),
                    "sisa hari sampah trash hapus permanen hitung mundur",
                    null, s.trashShowDaysLeft,
                ) { v -> upd { it.copy(trashShowDaysLeft = v) } },
            ),
        ),
        // ------------------------------------------- Perangkat & cadangan
        // Satu rumah untuk cadangan + pairing: keduanya urusan perangkat/
        // data, bukan koleksi. Tab Kamu fokus koleksi saja.
        SectionDef(
            id = "perangkat-cadangan",
            title = t("Device & backup", "Perangkat & cadangan"),
            subtitle = t("Local backup and phone-to-phone transfer",
                "Cadangan lokal dan kirim foto antar-HP"),
            icon = R.drawable.ic_raya_device_mobile_light,
            resetNote = null,
            onReset = null,
            rows = listOf(
                actionRow(
                    id = "cadangan-lokal",
                    title = t("Local backup", "Cadangan lokal"),
                    keywords = "cadangan backup rayabak terenkripsi ekspor impor pulihkan koleksi",
                    desc = t("Encrypted file, no cloud", "Berkas terenkripsi, tanpa cloud"),
                    buttonLabel = t("Open", "Buka"),
                    enabled = deviceLibrary != null,
                    onClick = { deviceUtility = "encbackup" },
                ),
                actionRow(
                    id = "pasangkan-hp",
                    title = t("Pair phones", "Pasangkan HP"),
                    keywords = "pasangkan pairing qr transfer kirim foto hp lain wifi lokal",
                    desc = t("Send photos by QR code", "Kirim foto lewat kode QR"),
                    buttonLabel = t("Open", "Buka"),
                    enabled = deviceLibrary != null,
                    onClick = { deviceUtility = "pairing" },
                ),
            ),
        ),
        // ------------------------------------------------------ Penyimpanan
        SectionDef(
            id = "penyimpanan",
            title = t("Storage", "Penyimpanan"),
            subtitle = t("Performance, cache, and backup", "Performa, cache, dan cadangan"),
            icon = R.drawable.ic_history,
            resetNote = t("Performance returns to Automatic and cache limit to 256 MB. ", "Performa kembali ke Otomatis dan batas cache ke 256 MB. ") +
                t("The existing cache is not cleared.", "Cache yang ada tidak ikut dibersihkan."),
            onReset = { upd { it.resetSection(SettingsSection.Penyimpanan) } },
            rows = listOf(
                choiceRow(
                    id = "gallery-performance",
                    title = t("Gallery performance", "Performa galeri"),
                    keywords = "performance battery speed quality thumbnail adaptive baterai cepat kualitas hemat",
                    desc = t("Only affects thumbnails, never originals.", "Hanya thumbnail, bukan foto asli."),
                    options = GalleryPerformanceMode.entries.map { it to it.label },
                    selected = s.galleryPerformance,
                    onSelect = { v -> upd { it.copy(galleryPerformance = v) } },
                ),
                RowDef(
                    "statistik-library",
                    t("Library statistics", "Statistik library"),
                    "statistik library jumlah media foto video ukuran album terbesar total",
                ) {
                    val favoriteKeys = prefs.favorites
                    val archivedKeys = prefs.archived
                    val usage by produceState<LibraryUsage?>(null, items, favoriteKeys, archivedKeys) {
                        value = null
                        value = withContext(Dispatchers.Default) {
                            var photos = 0
                            var favorites = 0
                            var archived = 0
                            var bytes = 0L
                            val albums = linkedMapOf<Long, StorageFolderTotals>()
                            for (item in items) {
                                val size = item.sizeBytes.coerceAtLeast(0L)
                                if (!item.isVideo) photos++
                                if (item.key in favoriteKeys) favorites++
                                if (item.key in archivedKeys) archived++
                                bytes += size
                                val folder = albums.getOrPut(item.bucketId) { StorageFolderTotals(item.bucketName) }
                                folder.items++
                                folder.bytes += size
                            }
                            LibraryUsage(
                                items.size, photos, items.size - photos, bytes, favorites, archived,
                                largestStorageAlbums(albums.map { (id, folder) ->
                                    StorageAlbumUsage(id, folder.name, folder.items, folder.bytes)
                                }),
                            )
                        }
                    }
                    val ready = usage
                    if (ready == null) {
                        Text(t("Calculating storage…", "Menghitung penyimpanan…"),
                            Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        LibraryStats(ready)
                    }
                },
                RowDef("voice-stories", t("Voice stories", "Cerita suara"), "audio cerita suara penyimpanan hapus") {
                    val usage by produceState<com.limaraya.raya.data.VoiceStoryUsage?>(null, voiceUsageRefresh) {
                        value = com.limaraya.raya.data.VoiceStoryStore.usage(context)
                    }
                    val current = usage
                    ActionRow(
                        title = t("Voice stories", "Cerita suara"),
                        desc = current?.let { "${it.count} · ${formatSize(it.bytes)}" }
                            ?: t("Calculating…", "Menghitung…"),
                        buttonLabel = t("Clear", "Bersihkan"),
                        enabled = current?.let { it.count > 0 || it.bytes > 0L } == true,
                        destructive = true, minHeight = rowMinHeight,
                        onClick = { askClearVoiceStories = true },
                    )
                },
                RowDef(
                    "cache-thumbnail",
                    t("Thumbnail cache", "Cache thumbnail"),
                    "cache thumbnail bersihkan ukuran disk memori coil hapus",
                ) {
                    val sizes = cacheSizes
                    ActionRow(
                        title = t("Thumbnail cache", "Cache thumbnail"),
                        desc = if (sizes == null) {
                            t("Calculating cache size…", "Menghitung ukuran cache…")
                        } else {
                            t(
                                "Disk ${formatSize(sizes.first)} · memory ${formatSize(sizes.second)}",
                                "Disk ${formatSize(sizes.first)} · memori ${formatSize(sizes.second)}",
                            )
                        },
                        buttonLabel = t("Clear", "Bersihkan"),
                        enabled = sizes != null && (sizes.first > 0 || sizes.second > 0),
                        destructive = false,
                        minHeight = rowMinHeight,
                        onClick = {
                            scope.launch {
                                val cleared = withContext(Dispatchers.IO) {
                                    try {
                                        val loader = SingletonImageLoader.get(context)
                                        loader.memoryCache?.clear()
                                        loader.diskCache?.clear()
                                        true
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        false
                                    }
                                }
                                cacheRefresh++
                                status = if (cleared) t("Thumbnail cache cleared.", "Cache thumbnail dibersihkan.")
                                else t("Couldn't clear the entire cache. Try again.", "Cache tidak dapat dibersihkan seluruhnya. Coba lagi.")
                            }
                        },
                    )
                },
                choiceRow(
                    id = "batas-cache",
                    title = t("Disk cache limit", "Batas cache disk"),
                    keywords = "batas cache thumbnail ukuran mb gb limit disk",
                    desc = t("Applies after restarting Raya.", "Berlaku setelah membuka ulang Raya."),
                    options = listOf(64, 128, 256, 384, 512, 1024, 2048).map { mb ->
                        mb to if (mb >= 1024) "${mb / 1024} GB" else "$mb MB"
                    },
                    selected = s.thumbCacheLimitMb,
                    onSelect = { v -> upd { it.copy(thumbCacheLimitMb = v) } },
                ),
                actionRow(
                    id = "ekspor-pengaturan",
                    title = t("Export settings", "Ekspor pengaturan"),
                    keywords = "ekspor export cadangan backup json simpan pengaturan",
                    desc = null,
                    buttonLabel = t("Export", "Ekspor"),
                    onClick = {
                        val started = !handlingDocument && documentHost?.launch(documentOwner, RayaDocumentKind.Json,
                            name = "raya-pengaturan.json", fingerprint = galleryToolRevision(listOf(latestExportJson))) == true
                        if (!started) status = t("Document picker unavailable or busy.", "Pemilih berkas tidak tersedia atau sedang digunakan.")
                    },
                ),
                actionRow(
                    id = "impor-pengaturan",
                    title = t("Import settings", "Impor pengaturan"),
                    keywords = "impor import pulihkan restore json muat pengaturan",
                    desc = t("App lock stays unchanged.", "Kunci aplikasi tetap."),
                    buttonLabel = t("Import", "Impor"),
                    onClick = {
                        val started = !handlingDocument && documentHost?.launch(documentOwner, RayaDocumentKind.Open,
                            mimeTypes = arrayOf("application/json", "application/octet-stream", "text/plain")) == true
                        if (!started) status = t("Document picker unavailable or busy.", "Pemilih berkas tidak tersedia atau sedang digunakan.")
                    },
                ),
            ),
        ),
        // ---------------------------------------------------- Aksesibilitas
        SectionDef(
            id = "aksesibilitas",
            title = t("Accessibility", "Aksesibilitas"),
            subtitle = t("Text, contrast and touch", "Teks, kontras dan sentuhan"),
            icon = R.drawable.ic_verified_user,
            resetNote = t("Reset text size, contrast and touch targets.", "Atur ulang teks, kontras dan target sentuh."),
            onReset = { upd { it.resetSection(SettingsSection.Aksesibilitas) } },
            rows = listOf(
                sliderRow(
                    id = "ukuran-huruf",
                    title = t("Font size", "Ukuran huruf"),
                    keywords = "ukuran huruf font teks besar kecil skala",
                    desc = null,
                    value = s.fontScale,
                    range = 0.85f..1.3f,
                    steps = 8,
                    format = { "${(it * 100).roundToInt()}%" },
                    onPreview = { v -> updPreview { it.copy(fontScale = v) } },
                    onCommit = { v -> upd { it.copy(fontScale = v) } },
                ),
                RowDef(
                    "contoh-teks",
                    t("Sample text", "Contoh teks"),
                    "contoh teks pratinjau ukuran huruf font",
                ) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(
                            t("Sample text ${(s.fontScale * 100).roundToInt()}%", "Contoh teks ${(s.fontScale * 100).roundToInt()}%"),
                            style = MaterialTheme.typography.bodyLarge,
                            fontSize = (17f * s.fontScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            t("Raya keeps your photos on this device.", "Raya menjaga fotomu tetap di perangkat ini."),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = (15f * s.fontScale).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                switchRow(
                    "kontras-tinggi", t("High contrast", "Kontras tinggi"),
                    "kontras tinggi high contrast jelas terbaca",
                    null, s.highContrast,
                ) { v -> upd { it.copy(highContrast = v) } },
                switchRow(
                    "target-sentuh", t("Large touch targets", "Target sentuh besar"),
                    "target sentuh besar tombol mudah tekan aksesibilitas",
                    null,
                    s.largeTouchTargets,
                ) { v -> upd { it.copy(largeTouchTargets = v) } },
            ),
        ),
        // ---------------------------------------------------------- Tentang
        SectionDef(
            id = "tentang",
            title = t("About", "Tentang"),
            subtitle = t("Version, release notes, and licenses", "Versi, catatan rilis, dan lisensi"),
            icon = R.drawable.ic_info,
            resetNote = null,
            onReset = null,
            rows = listOf(
                RowDef(
                    "tentang-raya",
                    t("About Raya Gallery", "Tentang Raya Gallery"),
                    "tentang about raya versi version limaraya bobby update pembaruan",
                ) {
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
                RowDef(
                    "kredit-raya",
                    t("Creator and project links", "Tautan kreator dan proyek"),
                    "bobby limaraya instagram github threads tiktok youtube akun sosial",
                ) { RayaAboutLinks(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) },
                choiceRow(
                    id = "kanal-update",
                    title = t("Update channel", "Kanal pembaruan"),
                    keywords = "update pembaruan kanal nightly release versi baru",
                    desc = null,
                    options = listOf(
                        UpdateChannel.Nightly to "Nightly",
                        UpdateChannel.ReleaseCandidate to "RC",
                        UpdateChannel.Release to "Stable",
                    ),
                    selected = s.updateChannel,
                    onSelect = { v -> upd { it.copy(updateChannel = v) } },
                ),
                RowDef(
                    "cek-update",
                    t("Check for updates", "Cek pembaruan"),
                    "nightly stable release update pembaruan periksa check",
                ) {
                    ActionRow(
                        t("Check for updates", "Cek pembaruan"),
                        null,
                        if (checkingUpdate) t("Checking…", "Mengecek…") else t("Check", "Cek"),
                        !checkingUpdate, false, rowMinHeight,
                        onClick = {
                            checkingUpdate = true
                            scope.launch {
                                try {
                                    when (val result = Updater.checkStatus(context, s.updateChannel)) {
                                        is UpdateCheck.Available -> updateInfo = result.release
                                        UpdateCheck.UpToDate -> {
                                            status = t("No newer ${channelLabel(s.updateChannel)} build.", "Belum ada build ${channelLabel(s.updateChannel)} yang lebih baru.")
                                        }
                                        UpdateCheck.NoRelease -> {
                                            status = t("No ${channelLabel(s.updateChannel)} release yet.", "Belum ada rilis ${channelLabel(s.updateChannel)}.")
                                        }
                                        UpdateCheck.NoApk -> {
                                            status = t("No installable APK on this release.", "Rilis ini belum punya APK yang bisa dipasang.")
                                        }
                                        UpdateCheck.Unreachable -> {
                                            status = t("Couldn't reach GitHub. Check your connection.", "GitHub tidak terjangkau. Cek koneksimu.")
                                        }
                                        UpdateCheck.RateLimited -> {
                                            status = t("GitHub's limit was reached. Try again later.", "Batas GitHub tercapai. Coba lagi nanti.")
                                        }
                                        is UpdateCheck.ServerError -> {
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
                    keywords = "catatan rilis changelog versi baru riwayat perubahan",
                    desc = null,
                    buttonLabel = t("Open", "Buka"),
                    onClick = { openAbout(RayaAboutPage.Notes) },
                ),
                actionRow(
                    id = "laporan-crash",
                    title = t("Crash report", "Laporan crash"),
                    keywords = "crash laporan error gagal tertutup force close log diagnostik",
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
                    keywords = "lisensi aplikasi apache legal",
                    desc = null,
                    buttonLabel = t("View", "Lihat"),
                    onClick = { openAbout(RayaAboutPage.Licenses) },
                ),
                RowDef(
                    "privasi-lokal",
                    t("Local-first privacy", "Privasi local-first"),
                    "privasi local first offline tanpa akun tracker update pembaruan",
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = rowMinHeight)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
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
                                t("Raya uses the network only for app updates.", "Raya memakai jaringan hanya untuk pembaruan."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            ),
        ),
    )

    val visibleSections = remember(sections, tokens) {
        if (tokens.isEmpty()) {
            sections
        } else {
            sections.mapNotNull { section ->
                val matched = section.rows.filter { row ->
                    val haystack =
                        ("${section.title} ${section.subtitle} ${row.title} " +
                            "${row.keywords} ${row.searchExtra}").lowercase()
                    tokens.all { it in haystack }
                }
                if (matched.isEmpty()) null else section.copy(rows = matched)
            }
        }
    }
    val matchCount = visibleSections.sumOf { it.rows.size }

    val openSection = sections.firstOrNull { it.id == openSectionId }
    val subpage = openSection != null && !searching
    val categoryScroll = rememberLazyListState()
    val searchScroll = rememberLazyListState()
    val sectionScroll = key(openSectionId) { rememberLazyListState() }
    val settingsScroll = when {
        searching -> searchScroll
        subpage -> sectionScroll
        else -> categoryScroll
    }
    LaunchedEffect(query) { if (searching) searchScroll.requestScrollToItem(0) }
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (s.highContrast) .72f else .38f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(Modifier.fillMaxSize().navigationBarsPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            // Kepala + pencarian tetap terlihat saat daftar digeser.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 16.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackHandler(enabled = searching) { query = "" }
                BackHandler(enabled = openSection != null && !searching && !startInAbout) {
                    openSectionId = null
                }
                IconButton(
                    onClick = {
                        when {
                            searching -> query = ""
                            openSection != null && !startInAbout -> openSectionId = null
                            else -> onBack()
                        }
                    },
                ) {
                    RayaIcon(R.drawable.ic_arrow_back, contentDescription = t("Back", "Kembali"))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (openSection != null && !searching) {
                            openSection.title
                        } else {
                            t("Settings", "Pengaturan")
                        },
                        modifier = Modifier.semantics { heading() },
                        style = if (subpage) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (subpage && openSection?.onReset != null) {
                    IconButton(onClick = { resetSectionId = openSection.id }) {
                        RayaIcon(R.drawable.ic_history, t("Reset this section", "Atur ulang bagian ini"))
                    }
                }
            }
            if (!subpage) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    placeholder = { Text(t("Search settings…", "Cari pengaturan…")) },
                    leadingIcon = { RayaIcon(R.drawable.ic_search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                RayaIcon(R.drawable.ic_close, t("Clear settings search", "Hapus pencarian pengaturan"))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(Bloom.toolRadius),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                )
            }
            status?.let { message ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(18.dp),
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

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().drawWithContent {
                    drawContent()
                    // Read scroll metrics in drawing, not composition. This is
                    // a passive affordance and does not consume vertical gestures.
                    val info = settingsScroll.scrollIndicatorState ?: return@drawWithContent
                    val total = info.contentSize.toFloat()
                    val viewport = info.viewportSize.toFloat()
                    if (viewport <= 0f || total <= viewport) return@drawWithContent
                    val track = (size.height - 12.dp.toPx()).coerceAtLeast(1f)
                    val thumb = (track * viewport / total).coerceIn(minOf(28.dp.toPx(), track), track)
                    val offset = (info.scrollOffset.toFloat() / (total - viewport)).coerceIn(0f, 1f) * (track - thumb)
                    val stroke = 3.dp.toPx()
                    drawRoundRect(thumbColor,
                        topLeft = Offset(if (rtl) 3.dp.toPx() else size.width - 6.dp.toPx(), 6.dp.toPx() + offset),
                        size = Size(stroke, thumb), cornerRadius = CornerRadius(stroke / 2, stroke / 2))
                },
                state = settingsScroll,
                contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(if (searching) Bloom.step else if (subpage) 0.dp else Bloom.fine),
            ) {
                if (searching) {
                    item(key = "hasil-cari") {
                        Text(
                            if (matchCount == 0) {
                                t(
                                    "No settings match \u201c${query.trim()}\u201d.",
                                    "Tidak ada pengaturan yang cocok dengan \u201c${query.trim()}\u201d.",
                                )
                            } else {
                                t(
                                    "$matchCount matching settings",
                                    "$matchCount pengaturan cocok",
                                )
                            },
                            Modifier.padding(horizontal = 20.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (matchCount == 0) {
                        item(key = "cari-kosong") {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 32.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                FlowerMotif(Modifier.size(56.dp), alpha = 0.85f)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    t("Try another word, e.g. \u201cgps\u201d, \u201czoom\u201d, or \u201ccache\u201d.", "Coba kata lain, misalnya \u201cgps\u201d, \u201czoom\u201d, atau \u201ccache\u201d."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                NativeIconAction(
                                    R.drawable.ic_close, t("Clear search", "Hapus pencarian"),
                                    onClick = { query = "" }, tonal = true,
                                )
                            }
                        }
                    }
                    items(visibleSections, key = { it.id }) { section ->
                        SectionCard(
                            section = section,
                            showReset = false,
                            onResetClick = { resetSectionId = section.id },
                        )
                    }
                } else if (openSection == null) {
                    items(sections, key = { it.id }) { section ->
                        CategoryCard(section = section) { openSectionId = section.id }
                    }
                } else {
                    settingGroups(openSection).forEachIndexed { index, group ->
                        if (group.first != null && group.second.isNotEmpty()) {
                            item(key = "group-title-${openSection.id}-$index") {
                                Text(
                                    group.first.orEmpty(), Modifier.padding(start = 20.dp, end = 20.dp, top = if (index == 0) 2.dp else 18.dp, bottom = 4.dp).semantics { heading() },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (openSection.id == "tampilan") {
                            val albumGrid = group.second.any { it.id == "kolom-album" }
                            val timelineGrid = group.second.any { it.id == "kolom-timeline" }
                            if (albumGrid || timelineGrid) {
                                item(key = if (albumGrid) "album-grid-preview" else "timeline-grid-preview") {
                                    SettingsGridPreview(
                                        s = s, columns = if (albumGrid) s.albumColumns else effColumns,
                                        themeMode = effTheme, accentMode = effAccent, album = albumGrid,
                                        grouping = galleryDateGrouping(
                                            prefs.sortMode == SortMode.TanggalBaru || prefs.sortMode == SortMode.TanggalLama,
                                            prefs.timelineGrouping, s.dateHeader, effColumns, s.groupByMonthPinchOut,
                                        ),
                                    )
                                }
                            }
                        }
                        itemsIndexed(group.second, key = { _, row -> "${openSection.id}-${row.id}" }) { rowIndex, row ->
                            Column(Modifier.fillMaxWidth().padding(horizontal = Bloom.fine)) {
                                if (rowIndex > 0) HorizontalDivider(Modifier.padding(horizontal = Bloom.gutter),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .56f))
                                row.content()
                            }
                        }
                    }
                }
            }
        }

    }

    if (reorderNavigation) BottomBarOrderDialog(
        initialOrder = s.bottomBarOrder,
        hapticsEnabled = s.haptics,
        hapticIntensity = s.hapticIntensity,
        onDismiss = { reorderNavigation = false },
        onSave = { order -> upd { it.copy(bottomBarOrder = order) }; reorderNavigation = false },
    )

    // --- Dialog atur ulang per bagian ---
    val resetTarget = sections.firstOrNull { it.id == resetSectionId }
    if (resetTarget != null && resetTarget.onReset != null) {
        AlertDialog(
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
    if (askClearVoiceStories) AlertDialog(
        onDismissRequest = { askClearVoiceStories = false },
        title = { Text(t("Clear voice stories?", "Bersihkan cerita suara?")) },
        text = { Text(t("All Raya voice-story copies will be removed. Your photos and original audio stay untouched.",
            "Seluruh salinan cerita suara Raya akan dihapus. Foto dan audio asli tetap utuh.")) },
        confirmButton = { TextButton(onClick = {
            askClearVoiceStories = false
            scope.launch {
                val ok = com.limaraya.raya.data.VoiceStoryStore.clear(context)
                voiceUsageRefresh++
                status = if (ok) t("Voice stories cleared.", "Cerita suara dibersihkan.")
                    else t("Couldn't clear every story. Try again.", "Tidak semua cerita berhasil dibersihkan. Coba lagi.")
            }
        }) { Text(t("Clear", "Bersihkan"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { askClearVoiceStories = false }) { Text(t("Cancel", "Batal")) } },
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
        AlertDialog(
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
    if (askClearCrash) AlertDialog(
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
// Model baris/bagian untuk pencarian lintas bagian
// ---------------------------------------------------------------------------

private data class RowDef(
    val id: String,
    val title: String,
    val keywords: String,
    val searchExtra: String = "",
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
            group(t("Style", "Gaya"), "tema", "ikon-aplikasi", "aksen", "jenis-huruf", "bahasa"),
            group(t("Navigation", "Navigasi"), "label-navigasi", "urutan-navigasi"),
            group(t("Moments grid", "Grid Momen"), "kolom-timeline", "layout-grid", "kepala-tanggal", "sudut-thumbnail", "jarak-thumbnail"),
            group(t("Album grid", "Grid album"), "kolom-album", "badge-app-album"),
            group(t("Badges", "Penanda"), "badge-durasi", "badge-kualitas-video", "badge-ai", "badge-favorit", "badge-format"),
            group(t("Personalization", "Personalisasi"), "motif-bunga", "photo-widget"),
        )
        "gerak" -> listOf(
            group(t("Motion", "Animasi"), "gerak-antarmuka"),
            group(t("Haptics", "Getaran"), "haptic", "intensitas-haptic"),
            group(t("Gestures", "Gestur"), "swipe-tabs", "sensitivitas-swipe", "ketuk-dua-kali"),
            group(t("Slideshow", "Tayangan"), "gaya-slideshow", "jeda-slideshow"),
        )
        "viewer" -> listOf(
            group(t("Photos", "Foto"), "filmstrip", "panel-info", "zoom-maks", "photo-hdr", "editor-suggestions"),
            group(t("Animation", "Animasi"), "gif-autoplay", "gif-grid-autoplay"),
            group(t("Playback", "Pemutaran"), "autoplay-video", "resume-videos", "ulang-video", "video-senyap", "pip-otomatis", "lompatan-seek", "layar-menyala"),
            group(t("Video gestures", "Gestur video"), "gestur-volume", "gestur-kecerahan"),
        )
        "privasi" -> listOf(
            group(t("Sharing", "Berbagi"), "mode-bagikan", "hapus-gps", "hapus-exif", "metadata-tetap", "nama-netral", "peringatan-gps-asli"),
            group("Void", "amanplus-sisi", "amanplus-kualitas", "amanplus-format"),
            group(t("Lock & protection", "Kunci & perlindungan"), "kunci-app", "kunci-otomatis", "blokir-ss-vault", "blokir-ss-app", "sembunyi-pencarian"),
        )
        "organisasi" -> listOf(
            group(t("Moments & collections", "Momen & koleksi"), "album-pintar", "memory-shortcut", "stack-bursts", "stack-similar", "pinch-bulan"),
            group(t("Search", "Pencarian"), "pencarian-lentur", "simpan-riwayat", "hapus-riwayat"),
        )
        "penyimpanan" -> listOf(
            group(t("Performance", "Performa"), "gallery-performance", "batas-cache", "cache-thumbnail"),
            group(t("Storage use", "Penggunaan ruang"), "statistik-library", "voice-stories"),
            group(t("Backup", "Cadangan"), "ekspor-pengaturan", "impor-pengaturan"),
        )
        "tentang" -> listOf(
            group(null, "tentang-raya", "kredit-raya"),
            group(t("Updates", "Pembaruan"), "kanal-update", "cek-update", "catatan-rilis"),
            group(t("Project", "Proyek"), "lisensi", "privasi-lokal", "laporan-crash"),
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
private fun CategoryCard(section: SectionDef, onClick: () -> Unit) {
    val interaction = remember(section.id) { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = Bloom.compactGutter)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp)
                .clip(RoundedCornerShape(Bloom.toolRadius))
                .pressScale(interaction, pressedScale = .985f)
                .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
                .padding(horizontal = Bloom.step, vertical = Bloom.step),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Bloom.gutter),
        ) {
            RayaIcon(section.icon, null, Modifier.size(Bloom.icon), colors.primary)
            Column(Modifier.weight(1f)) {
                Text(section.title, color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(section.subtitle, style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            RayaIcon(R.drawable.ic_keyboard_arrow_down, null,
                Modifier.size(Bloom.smallIcon).graphicsLayer { rotationZ = -90f }, colors.onSurfaceVariant)
        }
        HorizontalDivider(Modifier.padding(start = 46.dp), color = colors.outlineVariant.copy(alpha = .56f))
    }
}

@Composable
private fun SectionCard(
    section: SectionDef,
    showReset: Boolean,
    onResetClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        color = if (section.id == "tentang") MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    RayaIcon(
                        section.icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        section.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        section.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showReset) {
                    IconButton(onClick = onResetClick) {
                        RayaIcon(
                            R.drawable.ic_history,
                            contentDescription = t("Reset ${section.title} section", "Atur ulang bagian ${section.title}"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            section.rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(start = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
                // Key per baris: tanpa ini state slider (remember) menempel
                // pada posisi, bukan barisnya, saat pencarian menyaring daftar.
                key(row.id) {
                    row.content()
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Kontrol baris
// ---------------------------------------------------------------------------

private data class SettingRecommendation(val label: String, val apply: () -> Unit)

@Composable
private fun RecommendationIcon(title: String, recommendation: SettingRecommendation?) {
    if (recommendation == null) return
    IconButton(onClick = recommendation.apply, modifier = Modifier.size(48.dp)) {
        RayaIcon(
            R.drawable.ic_recommended_thumb,
            contentDescription = t(
                "Apply recommendation for $title: ${recommendation.label}",
                "Terapkan rekomendasi $title: ${recommendation.label}",
            ),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp),
        )
    }
}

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
    recommendation: SettingRecommendation? = null,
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
        if (recommendation != null) RecommendationIcon(title, recommendation)
        else Spacer(Modifier.width(14.dp))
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
    recommendation: SettingRecommendation? = null,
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
            if (recommendation != null) RecommendationIcon(title, recommendation)
            else Spacer(Modifier.width(12.dp))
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
    recommendation: SettingRecommendation? = null,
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
            RecommendationIcon(title, recommendation)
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
        AlertDialog(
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
                                if (label == recommendation?.label) Text(t("Recommended", "Disarankan"),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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
    recommendation: SettingRecommendation? = null,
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
            RecommendationIcon(title, recommendation)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            allOptions.forEach { (value, label) ->
                val chipInteraction = remember(label) {
                    androidx.compose.foundation.interaction
                        .MutableInteractionSource()
                }
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    enabled = enabled,
                    interactionSource = chipInteraction,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressScale(chipInteraction),
                    label = { Text(label, maxLines = 1, softWrap = false) },
                    leadingIcon = if (value == selected) {
                        {
                            RayaIcon(
                                R.drawable.ic_check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    } else {
                        null
                    },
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
    recommendation: SettingRecommendation? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { RowTitle(title, desc) }
            RecommendationIcon(title, recommendation)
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
                        FilterChip(selected = value == selected, onClick = { onSelect(value) },
                            label = { Text(label) })
                    }
                }
            } else {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, (value, label) ->
                        SegmentedButton(
                            selected = value == selected,
                            onClick = { onSelect(value) },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size),
                            modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                    }
                }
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
    val buttonInteraction = remember(title) {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    val control: @Composable () -> Unit = {
        if (destructive) {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                interactionSource = buttonInteraction,
                modifier = Modifier.heightIn(min = 48.dp).pressScale(buttonInteraction),
            ) { Text(buttonLabel, color = MaterialTheme.colorScheme.error) }
        } else {
            FilledTonalButton(
                onClick = onClick,
                enabled = enabled,
                interactionSource = buttonInteraction,
                modifier = Modifier.heightIn(min = 48.dp).pressScale(buttonInteraction),
            ) { Text(buttonLabel) }
        }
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
// Aksen warna: preset + kustom (palet swatch + slider hue)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentRow(
    selected: AccentMode,
    themeMode: ThemeMode,
    highContrast: Boolean,
    customArgb: Long,
    onSelectMode: (AccentMode) -> Unit,
    onCustomColor: (Long) -> Unit,
    onCustomColorPreview: (Long) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        RowTitle(t("Accent color", "Aksen warna"), null)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AccentMode.entries.forEach { mode ->
                val palette = rememberRayaColorScheme(themeMode, mode, customArgb, highContrast)
                Column(
                    Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .selectable(
                            selected = mode == selected,
                            role = Role.RadioButton,
                            onClick = { onSelectMode(mode) },
                        )
                        .padding(vertical = 6.dp)
                        .semantics { contentDescription = t("Accent ${mode.label}", "Aksen ${mode.label}") },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(palette.primary)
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
                                tint = palette.onPrimary,
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        mode.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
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

        if (selected == AccentMode.Kustom) {
            Spacer(Modifier.height(14.dp))
            Text(
                t("Custom color ${hexOf(customArgb)}", "Warna kustom ${hexOf(customArgb)}"),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CUSTOM_PALETTE.forEach { argb ->
                    val isCurrent = argb == customArgb
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .then(
                                if (isCurrent) {
                                    Modifier.border(
                                        3.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable(role = Role.Button) { onCustomColor(argb) }
                            .semantics {
                                contentDescription = t("Pick color ${hexOf(argb)}", "Pilih warna ${hexOf(argb)}")
                                this.selected = isCurrent
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isCurrent) {
                            RayaIcon(
                                R.drawable.ic_check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            CustomHueSlider(
                customArgb = customArgb,
                onCustomColor = onCustomColor,
                onCustomColorPreview = onCustomColorPreview,
            )
        }
    }
}

@Composable
private fun CustomHueSlider(
    customArgb: Long,
    onCustomColor: (Long) -> Unit,
    onCustomColorPreview: (Long) -> Unit,
) {
    val hsv = remember(customArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(customArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var dragging by remember { mutableStateOf(false) }
    // Ikuti warna dari luar (palet/reset/impor), tapi jangan reset hue
    // di tengah geseran: pratinjau optimistis mengubah customArgb tiap
    // gerakan dan remember(customArgb) lama membuat slider melompat.
    LaunchedEffect(customArgb) {
        if (!dragging) hue = hsv[0]
    }
    // Jaga warna tetap terbaca sebagai aksen: saturasi/nilai tidak terlalu pucat/gelap.
    val saturation = hsv[1].coerceIn(0.45f, 0.9f)
    val value = hsv[2].coerceIn(0.55f, 0.9f)
    val preview = Color(
        AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)).toLong()
            and 0xFFFFFFFFL,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(preview)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Hue ${hue.roundToInt()}°",
                style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
                value = hue,
                onValueChange = {
                    dragging = true
                    hue = it
                    onCustomColorPreview(
                        AndroidColor.HSVToColor(
                            floatArrayOf(it, saturation, value),
                        ).toLong() and 0xFFFFFFFFL,
                    )
                },
                onValueChangeFinished = {
                    dragging = false
                    onCustomColor(
                        AndroidColor.HSVToColor(
                            floatArrayOf(hue, saturation, value),
                        ).toLong() and 0xFFFFFFFFL,
                    )
                },
                valueRange = 0f..360f,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = t("Custom color hue slider", "Slider hue warna kustom") },
            )
        }
    }
}

private val CUSTOM_PALETTE: List<Long> = listOf(
    0xFF3D6FB4, 0xFF2E7D9B, 0xFF2E8B74, 0xFF5B8C3E,
    0xFF9B8A2E, 0xFFD97A2B, 0xFFC2543A, 0xFFB03A5B,
    0xFF7A2E3F, 0xFF8A4FA3, 0xFF6D4C9F, 0xFF4A5A8A,
)

private fun hexOf(argb: Long): String =
    String.format(Locale.US, "#%06X", argb and 0xFFFFFFL)

// ---------------------------------------------------------------------------
// Pratinjau grid, statistik, catatan rilis
// ---------------------------------------------------------------------------

/** A sample row uses exactly the same layout rules and badge composables as the gallery. */
@Composable
private fun SettingsGridPreview(
    s: RayaSettings,
    columns: Int,
    themeMode: ThemeMode,
    accentMode: AccentMode,
    album: Boolean,
    grouping: TimelineGrouping,
) {
    val config = LocalConfiguration.current
    val contentWidth = galleryContentWidthDp(config.screenWidthDp, config.screenHeightDp)
    val count = if (album) adaptiveAlbumColumns(
        columns, contentWidth, (config.screenHeightDp - 24).coerceAtLeast(1),
        LocalDensity.current.fontScale * s.fontScale,
    ) else adaptiveGridColumns(columns, contentWidth)
    val edge = if (album) ALBUM_GRID_EDGE_DP else 2
    val gap = if (album) ALBUM_GRID_GAP_DP else s.thumbSpacingDp
    val maximumWidth = (count * 110 + edge * 2 + gap * (count - 1)).coerceAtMost(620)
    val zone = remember { java.time.ZoneId.systemDefault() }
    val exampleTime = remember(zone) { java.time.LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli() }
    RayaTheme(themeMode = themeMode, accentMode = accentMode, settings = s) {
        val colors = MaterialTheme.colorScheme
        val tiles = listOf(colors.primaryContainer, colors.secondaryContainer, colors.tertiaryContainer)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            if (!album && grouping != TimelineGrouping.None) {
                GridDateHeading(grouping.headerLabel(exampleTime, zone))
            }
            if (!album && s.gridLayout != GridLayoutMode.Grid) {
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
                        val format = if (s.badgeFormat) when (sample) { 0 -> "MP4"; 1 -> "JPG"; else -> "GIF" } else null
                        ThumbnailBadgeRail(
                            ai = s.badgeAi && sample == 1,
                            favorite = s.badgeFavorite && sample == 1,
                            duration = if (s.badgeDuration && sample == 0) "0:42" else null,
                            gif = s.badgeDuration && sample == 2,
                            format = format,
                            compact = compact,
                            quality = "4K".takeIf { s.badgeVideoQuality && sample == 0 },
                        )
                    }
                }
            } else Row(
                Modifier.widthIn(max = maximumWidth.dp).fillMaxWidth().padding(horizontal = edge.dp),
                horizontalArrangement = Arrangement.spacedBy(gap.dp),
            ) {
                repeat(count) { index ->
                    Column(Modifier.weight(1f)) {
                        val ratio = 1f
                        val corner = if (album) ALBUM_COVER_CORNER_DP else s.thumbCornerDp
                        BoxWithConstraints(
                            Modifier.fillMaxWidth().aspectRatio(ratio)
                                .clip(RoundedCornerShape(corner.dp)).background(tiles[index % tiles.size]),
                        ) {
                            val compactBadges = compactGridBadges(maxWidth.value, LocalDensity.current.fontScale)
                            if (album) {
                                RayaIcon(R.drawable.ic_raya_folder_light, null,
                                    Modifier.align(Alignment.Center).size(24.dp), tint = colors.onPrimaryContainer)
                                AlbumCoverStatusBadge(pinned = index == 0, hidden = false, compact = compactBadges)
                                if (s.badgeAlbumApp && index == 0) ThumbnailBadgeIcon(
                                    R.drawable.ic_app_menu, null, compactBadges,
                                    Modifier.align(Alignment.TopStart).padding(thumbnailBadgeScale(compactBadges).insetDp.dp),
                                )
                            } else {
                                val samples = index % 3
                                val format = if (s.badgeFormat) when (samples) { 0 -> "MP4"; 1 -> "JPG"; else -> "GIF" } else null
                                ThumbnailBadgeRail(
                                    ai = s.badgeAi && samples == 1,
                                    favorite = s.badgeFavorite && samples == 1,
                                    duration = if (s.badgeDuration && samples == 0) "0:42" else null,
                                    gif = s.badgeDuration && samples == 2,
                                    format = format,
                                    compact = compactBadges,
                                    quality = "4K".takeIf { s.badgeVideoQuality && samples == 0 },
                                )
                            }
                        }
                        if (album) AlbumGridCaption(
                            when (index % 3) { 0 -> t("Camera", "Kamera"); 1 -> t("Downloads", "Unduhan"); else -> t("Screenshots", "Tangkapan layar") },
                            12 + index * 3,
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

private class StorageFolderTotals(val name: String, var items: Int = 0, var bytes: Long = 0L)

private data class LibraryUsage(
    val total: Int,
    val photos: Int,
    val videos: Int,
    val bytes: Long,
    val favorites: Int,
    val archived: Int,
    val largest: List<StorageAlbumUsage>,
)

@Composable
private fun LibraryStats(usage: LibraryUsage) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(formatSize(usage.bytes), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            t("${usage.total} items · ${usage.photos} photos · ${usage.videos} videos",
                "${usage.total} item · ${usage.photos} foto · ${usage.videos} video"),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (usage.favorites > 0 || usage.archived > 0) {
            Text(
                t("${usage.favorites} favorites · ${usage.archived} archived",
                    "${usage.favorites} favorit · ${usage.archived} diarsipkan"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (usage.largest.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(t("Largest folders by size", "Folder terbesar berdasarkan ukuran"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            val maxBytes = usage.largest.first().bytes.coerceAtLeast(1)
            usage.largest.forEach { folder ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(folder.name.ifBlank { t("Unnamed folder", "Folder tanpa nama") },
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(formatSize(folder.bytes), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    val fraction = (folder.bytes.toDouble() / maxBytes).toFloat().coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(MaterialTheme.colorScheme.primary))
                }
            }
        }
    }
}

private fun fmt1(value: Float): String =
    String.format(Locale.US, "%.1f", value).replace('.', ',')

/** Baca teks dengan batas ukuran supaya file impor raksasa tidak membanjiri memori. */
private fun readTextCapped(stream: InputStream, maxBytes: Int): String {
    val buffer = ByteArray(8192)
    val out = java.io.ByteArrayOutputStream()
    var total = 0
    while (true) {
        val read = stream.read(buffer)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { "file terlalu besar" }
        out.write(buffer, 0, read)
    }
    return out.toString(Charsets.UTF_8.name())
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
            failed = !icon.set(context, LauncherIconAppearance.Light)
            selection = RayaLauncherIcon.currentSelection(context)
            if (!failed && selection.icon == icon) icon.accentFor(android.os.Build.VERSION.SDK_INT)?.let(onAccent)
        }
        // Legacy Auto/Dark aliases still work until the user picks a color.
        if (active !in choices || !fixedLight) {
            Text(t("Select an icon to apply it.", "Pilih ikon untuk memakainya."),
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
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(t("Raya lock", "Kunci Raya")) },
        text = {
            Column {
                if (!verified) {
                    if (settings.galleryLockMethod != GalleryLockMethod.Device) {
                        PinBox(pin, if (settings.galleryLockMethod == GalleryLockMethod.RayaPin)
                            t("Raya PIN", "PIN Raya") else t("Existing Vault PIN", "PIN Vault lama")) { pin = it }
                    } else Text(t("Confirm your device lock to make changes.", "Konfirmasi kunci perangkat untuk mengubah pengaturan."))
                } else if (creatingPin) {
                    PinBox(pin, t("New Raya PIN (6–12 digits)", "PIN Raya baru (6–12 angka)")) { pin = it }
                    PinBox(confirmation, t("Confirm PIN", "Konfirmasi PIN")) { confirmation = it }
                } else {
                    Text(t("This locks Raya, not other gallery apps or the Vault.", "Ini mengunci Raya, bukan aplikasi galeri lain atau Vault."))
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
