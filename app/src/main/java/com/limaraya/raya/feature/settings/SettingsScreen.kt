package com.limaraya.raya.feature.settings

import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.DateHeaderStyle
import com.limaraya.raya.data.DoubleTapAction
import com.limaraya.raya.data.GridLayoutMode
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.SettingsSection
import com.limaraya.raya.data.ShareFormat
import com.limaraya.raya.data.ShareMode
import com.limaraya.raya.data.ThemeMode
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.mosaicAspectRatio
import com.limaraya.raya.data.resetSection
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.WovenPattern
import com.limaraya.raya.ui.theme.RayaTheme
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
fun SettingsScreen(vm: RayaViewModel, onBack: () -> Unit) {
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
    var previewExpanded by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var resetSectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    var showChangelog by rememberSaveable { mutableStateOf(false) }
    var showAppLockInfo by rememberSaveable { mutableStateOf(false) }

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

    // --- Ekspor / impor JSON lewat Storage Access Framework ---
    val latestExportJson by rememberUpdatedState(
        s.toJson(effTheme, effAccent, effColumns, effShare),
    )
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("stream kosong")
                    stream.use {
                        it.write(latestExportJson.toByteArray(Charsets.UTF_8))
                    }
                }.isSuccess
            }
            status = if (ok) {
                "Pengaturan diekspor, termasuk tema, aksen, kolom, dan mode bagikan."
            } else {
                "Ekspor gagal. Coba folder lain."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: error("stream kosong")
                    val text = stream.use { readTextCapped(it, 1_048_576) }
                    RayaSettings.parseExport(text)
                }.getOrNull()
            }
            if (imported == null) {
                status = "Impor gagal: file bukan JSON pengaturan Raya yang valid."
            } else {
                // Kunci app sengaja tidak diubah dari file: mengaktifkan kunci
                // tanpa PIN Vault bisa mengunci pemiliknya sendiri.
                val nextSettings = imported.settings.copy(appLock = s.appLock)
                settingsOverride = nextSettings
                vm.updateSettings { nextSettings }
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
                status = "Pengaturan diimpor. Kunci app tidak diubah dari file; " +
                    "field yang tidak ada di file kembali ke bawaan."
            }
        }
    }

    val rowMinHeight = if (s.largeTouchTargets) 64.dp else 56.dp

    var previewPersistJob by remember { mutableStateOf<Job?>(null) }

    /** Ubah + simpan sekarang (switch, pilihan, reset, impor). */
    fun upd(block: (RayaSettings) -> RayaSettings) {
        previewPersistJob?.cancel()
        settingsOverride = block(s)
        vm.updateSettings(block)
    }

    /**
     * Ubah lokal saja untuk pratinjau hidup (geseran slider/hue);
     * simpan ter-debounce, dan onCommit slider menyimpan finalnya.
     * Snapshot yang disimpan adalah nilai lokal terakhir; upd() lain
     * membatalkan job ini supaya snapshot lama tidak menimpa ubahan baru.
     */
    fun updPreview(block: (RayaSettings) -> RayaSettings) {
        val next = block(s)
        settingsOverride = next
        previewPersistJob?.cancel()
        previewPersistJob = scope.launch {
            delay(400)
            vm.updateSettings { next }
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
        SwitchRow(title, desc, checked, enabled, rowMinHeight, onChange)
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
        ChoiceRow(title, desc, options, selected, enabled, onSelect)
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
        SegmentedRow(title, desc, options, selected, onSelect)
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
            title = "Tampilan",
            subtitle = "Tema, aksen, dan grid",
            icon = R.drawable.ic_wallpaper,
            resetNote = "Tema, aksen, kolom, dan semua tampilan kembali ke bawaan. " +
                "Ukuran huruf, kontras, target sentuh, dan warna kustom ikut diatur ulang " +
                "karena satu kelompok di data.",
            onReset = {
                upd { it.resetSection(SettingsSection.Tampilan) }
                setTheme(ThemeMode.Sistem)
                setAccent(AccentMode.MaterialYou)
                setColumnsLocal(3)
            },
            rows = listOf(
                segmentedRow(
                    id = "tema",
                    title = "Tema",
                    keywords = "tema gelap terang sistem amoled dark light malam hitam oled mode",
                    desc = "AMOLED hitam pekat, hemat baterai di layar OLED.",
                    options = ThemeMode.entries.map { it to it.label },
                    selected = effTheme,
                    onSelect = { mode -> setTheme(mode) },
                ),
                RowDef(
                    "aksen",
                    "Aksen warna",
                    "aksen warna material you biru limaraya burgundy olive ungu oranye kustom hue palet",
                ) {
                    AccentRow(
                        selected = effAccent,
                        customArgb = s.customAccentArgb,
                        onSelectMode = { mode -> setAccent(mode) },
                        onCustomColor = { argb -> upd { it.copy(customAccentArgb = argb) } },
                        onCustomColorPreview = { argb ->
                            updPreview { it.copy(customAccentArgb = argb) }
                        },
                    )
                },
                segmentedRow(
                    id = "kolom-timeline",
                    title = "Kolom timeline",
                    keywords = "kolom grid timeline pinch cubit jumlah",
                    desc = "Juga bisa diubah dengan pinch dua jari di grid.",
                    options = (2..6).map { it to it.toString() },
                    selected = effColumns,
                    onSelect = { setColumnsLocal(it) },
                ),
                segmentedRow(
                    id = "kolom-album",
                    title = "Kolom album",
                    keywords = "kolom album daftar jumlah",
                    desc = null,
                    options = (1..5).map { it to it.toString() },
                    selected = s.albumColumns,
                    onSelect = { v -> upd { it.copy(albumColumns = v) } },
                ),
                segmentedRow(
                    id = "layout-grid",
                    title = "Layout grid",
                    keywords = "layout grid mosaic mozaik susunan thumbnail",
                    desc = "Mosaic membuat thumbnail berukuran bervariasi.",
                    options = GridLayoutMode.entries.map { it to it.label },
                    selected = s.gridLayout,
                    onSelect = { v -> upd { it.copy(gridLayout = v) } },
                ),
                choiceRow(
                    id = "kepala-tanggal",
                    title = "Kepala tanggal",
                    keywords = "kepala tanggal header hari bulan lengkap ringkas sembunyi",
                    desc = null,
                    options = DateHeaderStyle.entries.map { it to it.label },
                    selected = s.dateHeader,
                    onSelect = { v -> upd { it.copy(dateHeader = v) } },
                ),
                sliderRow(
                    id = "sudut-thumbnail",
                    title = "Sudut thumbnail",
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
                    title = "Jarak antar-thumbnail",
                    keywords = "jarak thumbnail spacing gap renggang rapat",
                    desc = null,
                    value = s.thumbSpacingDp.toFloat(),
                    range = 0f..16f,
                    steps = 15,
                    format = { "${it.roundToInt()} dp" },
                    onPreview = { v -> updPreview { it.copy(thumbSpacingDp = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(thumbSpacingDp = v.roundToInt()) } },
                ),
                RowDef(
                    "pratinjau-grid",
                    "Pratinjau langsung",
                    "pratinjau preview grid contoh thumbnail sudut jarak tema aksen badge",
                    "Pratinjau menempel di atas daftar dan berubah saat itu juga.",
                ) {
                    if (searching) {
                        LivePreview(s, effColumns, effTheme, effAccent)
                    } else {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                RowTitle(
                                    "Pratinjau langsung",
                                    "Menempel di atas daftar: geser slider atau ubah " +
                                        "pilihan apa pun, pratinjaunya bergerak saat itu juga.",
                                )
                            }
                            TextButton(onClick = { previewExpanded = !previewExpanded }) {
                                Text(if (previewExpanded) "Sembunyikan" else "Tampilkan")
                            }
                        }
                    }
                },
                switchRow(
                    "badge-durasi", "Badge durasi video",
                    "badge durasi video lama waktu",
                    null, s.badgeDuration,
                ) { v -> upd { it.copy(badgeDuration = v) } },
                switchRow(
                    "badge-gps", "Badge lokasi (GPS)",
                    "badge gps lokasi peta geotag",
                    "Penanda foto yang membawa koordinat lokasi.", s.badgeGps,
                ) { v -> upd { it.copy(badgeGps = v) } },
                switchRow(
                    "badge-ai", "Badge label AI",
                    "badge ai label c2pa generated buatan",
                    "Penanda media berlabel AI/C2PA.", s.badgeAi,
                ) { v -> upd { it.copy(badgeAi = v) } },
                switchRow(
                    "badge-favorit", "Badge favorit",
                    "badge favorit hati suka",
                    null, s.badgeFavorite,
                ) { v -> upd { it.copy(badgeFavorite = v) } },
                switchRow(
                    "badge-format", "Badge format file",
                    "badge format file jpg png mp4 ekstensi",
                    null, s.badgeFormat,
                ) { v -> upd { it.copy(badgeFormat = v) } },
                switchRow(
                    "label-bilah-bawah", "Label bilah bawah",
                    "label bilah bawah bottom bar navigasi teks menu",
                    "Teks di bawah ikon navigasi utama.", s.bottomBarLabels,
                ) { v -> upd { it.copy(bottomBarLabels = v) } },
                switchRow(
                    "motif-bunga", "Motif bunga Limaraya",
                    "motif bunga limaraya dekorasi header kosong",
                    "Aksen bunga lima kelopak di header dan keadaan kosong.", s.showMotif,
                ) { v -> upd { it.copy(showMotif = v) } },
            ),
        ),
        // ------------------------------------------------------ Gerak & rasa
        SectionDef(
            id = "gerak",
            title = "Gerak & rasa",
            subtitle = "Animasi, getaran, dan gestur",
            icon = R.drawable.ic_play_arrow,
            resetNote = "Animasi, getaran, gestur, dan slideshow kembali ke bawaan.",
            onReset = { upd { it.resetSection(SettingsSection.Gerak) } },
            rows = listOf(
                choiceRow(
                    id = "gerak-antarmuka",
                    title = "Gerak antarmuka",
                    keywords = "gerak animasi transisi motion penuh ringan mati",
                    desc = "Ringan dan Mati memakai gerak standar Material; " +
                        "animasi layar belum sepenuhnya bisa dimatikan.",
                    options = MotionMode.entries.map { it to it.label },
                    selected = s.motion,
                    onSelect = { v -> upd { it.copy(motion = v) } },
                ),
                switchRow(
                    "haptic", "Getaran sentuh",
                    "getaran sentuh haptic vibrasi umpan balik",
                    null, s.haptics,
                ) { v -> upd { it.copy(haptics = v) } },
                sliderRow(
                    id = "intensitas-haptic",
                    title = "Intensitas getaran",
                    keywords = "intensitas getaran haptic kuat ringan sedang",
                    desc = null,
                    value = s.hapticIntensity.toFloat(),
                    range = 1f..3f,
                    steps = 1,
                    format = {
                        when (it.roundToInt()) {
                            1 -> "Ringan"
                            3 -> "Kuat"
                            else -> "Sedang"
                        }
                    },
                    enabled = s.haptics,
                    onPreview = { v -> updPreview { it.copy(hapticIntensity = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(hapticIntensity = v.roundToInt()) } },
                ),
                sliderRow(
                    id = "sensitivitas-swipe",
                    title = "Sensitivitas swipe-down",
                    keywords = "sensitivitas swipe down geser bawah tutup viewer",
                    desc = "Seberapa mudah viewer tertutup saat digeser ke bawah.",
                    value = s.swipeDownSensitivity,
                    range = 0.5f..2f,
                    steps = 14,
                    format = { "${fmt1(it)}×" },
                    onPreview = { v -> updPreview { it.copy(swipeDownSensitivity = v) } },
                    onCommit = { v -> upd { it.copy(swipeDownSensitivity = v) } },
                ),
                segmentedRow(
                    id = "ketuk-dua-kali",
                    title = "Ketuk dua kali",
                    keywords = "ketuk dua kali double tap zoom favorit",
                    desc = "Aksi saat foto diketuk dua kali di viewer.",
                    options = DoubleTapAction.entries.map { it to it.label },
                    selected = s.doubleTapAction,
                    onSelect = { v -> upd { it.copy(doubleTapAction = v) } },
                ),
                sliderRow(
                    id = "jeda-slideshow",
                    title = "Jeda slideshow",
                    keywords = "jeda slideshow tayang otomatis detik interval",
                    desc = null,
                    value = s.slideshowSeconds.toFloat(),
                    range = 2f..15f,
                    steps = 12,
                    format = { "${it.roundToInt()} detik" },
                    onPreview = { v -> updPreview { it.copy(slideshowSeconds = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(slideshowSeconds = v.roundToInt()) } },
                ),
            ),
        ),
        // ---------------------------------------------------- Viewer & video
        SectionDef(
            id = "viewer",
            title = "Viewer & video",
            subtitle = "Foto layar penuh dan pemutaran video",
            icon = R.drawable.ic_movie,
            resetNote = "Semua pengaturan viewer dan video kembali ke bawaan.",
            onReset = { upd { it.resetSection(SettingsSection.Viewer) } },
            rows = listOf(
                switchRow(
                    "filmstrip", "Filmstrip di viewer",
                    "filmstrip strip thumbnail viewer bawah",
                    "Deretan thumbnail kecil di bawah foto layar penuh.", s.showFilmstrip,
                ) { v -> upd { it.copy(showFilmstrip = v) } },
                switchRow(
                    "panel-info", "Panel info terbuka bawaan",
                    "panel info detail exif terbuka bawaan",
                    null, s.infoPanelDefault,
                ) { v -> upd { it.copy(infoPanelDefault = v) } },
                sliderRow(
                    id = "zoom-maks",
                    title = "Zoom maksimum",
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
                    "autoplay-video", "Video diputar otomatis",
                    "video autoplay putar otomatis mulai",
                    null, s.autoplayVideo,
                ) { v -> upd { it.copy(autoplayVideo = v) } },
                switchRow(
                    "ulang-video", "Ulang video (loop)",
                    "ulang video loop putar terus",
                    null, s.loopVideo,
                ) { v -> upd { it.copy(loopVideo = v) } },
                switchRow(
                    "video-senyap", "Mulai video senyap",
                    "video senyap mute bisu suara awal",
                    null, s.muteVideoStart,
                ) { v -> upd { it.copy(muteVideoStart = v) } },
                switchRow(
                    "pip-otomatis", "Picture-in-Picture otomatis",
                    "picture in picture pip jendela kecil melayang video",
                    "Video lanjut di jendela kecil saat kamu keluar dari Raya.", s.autoPip,
                ) { v -> upd { it.copy(autoPip = v) } },
                choiceRow(
                    id = "lompatan-seek",
                    title = "Lompatan seek video",
                    keywords = "lompatan seek video maju mundur detik skip",
                    desc = null,
                    options = listOf(5, 10, 15, 30).map { it to "$it dtk" },
                    selected = s.seekStepSeconds,
                    onSelect = { v -> upd { it.copy(seekStepSeconds = v) } },
                ),
                switchRow(
                    "gestur-volume", "Gestur volume",
                    "gestur volume geser vertikal suara video",
                    "Geser vertikal di sisi video untuk volume.", s.gestureVolume,
                ) { v -> upd { it.copy(gestureVolume = v) } },
                switchRow(
                    "gestur-kecerahan", "Gestur kecerahan",
                    "gestur kecerahan brightness geser vertikal video",
                    "Geser vertikal di sisi video untuk kecerahan.", s.gestureBrightness,
                ) { v -> upd { it.copy(gestureBrightness = v) } },
                switchRow(
                    "layar-menyala", "Layar tetap menyala saat video",
                    "layar menyala video keep screen on tidur",
                    null, s.keepScreenOnVideo,
                ) { v -> upd { it.copy(keepScreenOnVideo = v) } },
            ),
        ),
        // ------------------------------------------------- Privasi & berbagi
        SectionDef(
            id = "privasi",
            title = "Privasi & berbagi",
            subtitle = "Share Aman, kunci app, dan tangkapan layar",
            icon = R.drawable.ic_shield,
            resetNote = "Mode bagikan, pembersihan jejak, kunci app, dan blokir " +
                "tangkapan layar kembali ke bawaan (mode Aman).",
            onReset = {
                upd { it.resetSection(SettingsSection.Privasi) }
                setShare(ShareMode.Aman)
            },
            rows = listOf(
                segmentedRow(
                    id = "mode-bagikan",
                    title = "Mode bagikan bawaan",
                    keywords = "mode bagikan share asli aman aman+ kirim",
                    desc = when (effShare) {
                        ShareMode.Asli ->
                            "File dikirim apa adanya, termasuk GPS dan EXIF."
                        ShareMode.Aman ->
                            "Salinan bersih tanpa jejak di bawah, nama file netral. " +
                                "Jejak terdeteksi ditandai merah sebelum mengirim."
                        ShareMode.AmanPlus ->
                            "Seperti Aman, plus diubah ukuran/format sesuai pengaturan Aman+."
                    },
                    options = ShareMode.entries.map { it to it.label },
                    selected = effShare,
                    onSelect = { mode -> setShare(mode) },
                ),
                switchRow(
                    "hapus-gps", "Bersihkan GPS saat berbagi",
                    "bersihkan gps lokasi koordinat share aman hapus jejak",
                    "Berlaku untuk mode Aman dan Aman+.", s.stripGps,
                ) { v -> upd { it.copy(stripGps = v) } },
                switchRow(
                    "hapus-exif", "Bersihkan EXIF perangkat",
                    "bersihkan exif perangkat kamera model share aman",
                    "Model HP/kamera dan data pengambilan.", s.stripDeviceExif,
                ) { v -> upd { it.copy(stripDeviceExif = v) } },
                switchRow(
                    "hapus-xmp", "Bersihkan XMP/IPTC",
                    "bersihkan xmp iptc metadata share aman",
                    "Salinan Aman/Aman+ hasil encode ulang selalu tanpa XMP/IPTC.",
                    s.stripXmpIptc,
                ) { v -> upd { it.copy(stripXmpIptc = v) } },
                switchRow(
                    "hapus-label-ai", "Bersihkan label AI/C2PA",
                    "bersihkan label ai c2pa provenance share aman",
                    "Salinan Aman/Aman+ hasil encode ulang selalu tanpa label AI/C2PA.",
                    s.stripAiLabel,
                ) { v -> upd { it.copy(stripAiLabel = v) } },
                switchRow(
                    "nama-netral", "Nama file netral",
                    "nama file netral rename share aman",
                    "Nama asli diganti nama generik saat berbagi.", s.stripFileName,
                ) { v -> upd { it.copy(stripFileName = v) } },
                choiceRow(
                    id = "amanplus-sisi",
                    title = "Sisi terpanjang Aman+",
                    keywords = "aman+ sisi terpanjang resize ukuran piksel px",
                    desc = null,
                    options = listOf(1280, 2048, 2560, 4096).map { it to "$it px" },
                    selected = s.amanPlusMaxSide,
                    onSelect = { v -> upd { it.copy(amanPlusMaxSide = v) } },
                ),
                sliderRow(
                    id = "amanplus-kualitas",
                    title = "Kualitas Aman+",
                    keywords = "aman+ kualitas kompres jpeg webp persen",
                    desc = null,
                    value = s.amanPlusQuality.toFloat(),
                    range = 40f..100f,
                    steps = 11,
                    format = { "${it.roundToInt()}%" },
                    onPreview = { v -> updPreview { it.copy(amanPlusQuality = v.roundToInt()) } },
                    onCommit = { v -> upd { it.copy(amanPlusQuality = v.roundToInt()) } },
                ),
                choiceRow(
                    id = "amanplus-format",
                    title = "Format Aman+",
                    keywords = "aman+ format jpeg webp png konversi",
                    desc = null,
                    options = ShareFormat.entries.map { it to it.label },
                    selected = s.amanPlusFormat,
                    onSelect = { v -> upd { it.copy(amanPlusFormat = v) } },
                ),
                switchRow(
                    "peringatan-gps-asli", "Peringatan GPS di mode Asli",
                    "peringatan gps mode asli share lokasi",
                    "Ingatkan sebelum mengirim file asli yang membawa lokasi.",
                    s.warnShareOriginalGps,
                ) { v -> upd { it.copy(warnShareOriginalGps = v) } },
                switchRow(
                    "kunci-app", "Kunci app",
                    "kunci app lock pin vault keamanan buka",
                    "PIN diatur lewat Vault, bukan di layar ini. " +
                        "Aktifkan di sini, lalu atur PIN-nya di Vault.",
                    s.appLock,
                ) { v ->
                    upd { it.copy(appLock = v) }
                    if (v) showAppLockInfo = true
                },
                choiceRow(
                    id = "kunci-otomatis",
                    title = "Kunci otomatis",
                    keywords = "kunci otomatis auto lock menit pin",
                    desc = if (s.appLock) {
                        "Setelah app ditinggal selama ini."
                    } else {
                        "Aktifkan kunci app dulu untuk memakai ini."
                    },
                    options = listOf(
                        0 to "Langsung", 1 to "1 mnt", 5 to "5 mnt",
                        15 to "15 mnt", 30 to "30 mnt", 60 to "60 mnt",
                    ),
                    selected = s.autoLockMinutes,
                    enabled = s.appLock,
                    onSelect = { v -> upd { it.copy(autoLockMinutes = v) } },
                ),
                switchRow(
                    "blokir-ss-vault", "Blokir tangkapan layar di Vault",
                    "blokir tangkapan layar screenshot vault rekam",
                    null, s.blockScreenshotVault,
                ) { v -> upd { it.copy(blockScreenshotVault = v) } },
                switchRow(
                    "blokir-ss-app", "Blokir tangkapan layar di seluruh app",
                    "blokir tangkapan layar screenshot seluruh app rekam",
                    null, s.blockScreenshotApp,
                ) { v -> upd { it.copy(blockScreenshotApp = v) } },
                switchRow(
                    "sembunyi-pencarian", "Album tersembunyi jauh dari pencarian",
                    "album tersembunyi pencarian hide search sembunyi",
                    "Media dari album tersembunyi tidak muncul di hasil pencarian.",
                    s.hideHiddenFromSearch,
                ) { v -> upd { it.copy(hideHiddenFromSearch = v) } },
            ),
        ),
        // ------------------------------------------- Organisasi & pencarian
        SectionDef(
            id = "organisasi",
            title = "Organisasi & pencarian",
            subtitle = "Album, sampah, dan riwayat",
            icon = R.drawable.ic_photo_album,
            resetNote = "Pengaturan organisasi dan pencarian kembali ke bawaan. " +
                "Riwayat pencarian tidak ikut dihapus.",
            onReset = { upd { it.resetSection(SettingsSection.Organisasi) } },
            rows = listOf(
                switchRow(
                    "album-pintar", "Album pintar",
                    "album pintar smart favorit screenshot video otomatis",
                    "Album otomatis seperti Favorit, Video, dan Screenshot.",
                    s.showSmartAlbums,
                ) { v -> upd { it.copy(showSmartAlbums = v) } },
                switchRow(
                    "sisa-hari-sampah", "Sisa hari di sampah",
                    "sisa hari sampah trash hapus permanen hitung mundur",
                    null, s.trashShowDaysLeft,
                ) { v -> upd { it.copy(trashShowDaysLeft = v) } },
                switchRow(
                    "konfirmasi-hapus", "Konfirmasi hapus permanen",
                    "konfirmasi hapus permanen delete dialog",
                    null, s.confirmPermanentDelete,
                ) { v -> upd { it.copy(confirmPermanentDelete = v) } },
                switchRow(
                    "pinch-bulan", "Pinch-out mengelompokkan per bulan",
                    "pinch out cubit bulan kelompok zoom grid",
                    "Cubit keluar di grid untuk tampilan per bulan.",
                    s.groupByMonthPinchOut,
                ) { v -> upd { it.copy(groupByMonthPinchOut = v) } },
                switchRow(
                    "simpan-riwayat", "Simpan riwayat pencarian",
                    "simpan riwayat pencarian history",
                    "Mematikan tidak menghapus riwayat lama; hapus lewat baris di bawah.",
                    s.saveSearchHistory,
                ) { v -> upd { it.copy(saveSearchHistory = v) } },
                switchRow(
                    "pencarian-lentur", "Pencarian lentur (fuzzy)",
                    "pencarian lentur fuzzy typo toleran mirip",
                    "Tetap menemukan hasil meski ada salah ketik kecil.", s.fuzzySearch,
                ) { v -> upd { it.copy(fuzzySearch = v) } },
                actionRow(
                    id = "hapus-riwayat",
                    title = "Hapus riwayat pencarian",
                    keywords = "hapus riwayat pencarian history bersihkan",
                    desc = if (prefs.searchHistory.isEmpty()) {
                        "Belum ada riwayat tersimpan."
                    } else {
                        "${prefs.searchHistory.size} riwayat tersimpan di perangkat ini."
                    },
                    buttonLabel = "Hapus",
                    enabled = prefs.searchHistory.isNotEmpty(),
                    destructive = true,
                    onClick = {
                        vm.clearSearchHistory()
                        status = "Riwayat pencarian dihapus."
                    },
                ),
            ),
        ),
        // ------------------------------------------------------ Penyimpanan
        SectionDef(
            id = "penyimpanan",
            title = "Penyimpanan",
            subtitle = "Cache thumbnail, statistik, dan cadangan pengaturan",
            icon = R.drawable.ic_history,
            resetNote = "Batas cache thumbnail kembali ke 256 MB. " +
                "Cache yang ada tidak ikut dibersihkan.",
            onReset = { upd { it.resetSection(SettingsSection.Penyimpanan) } },
            rows = listOf(
                RowDef(
                    "statistik-library",
                    "Statistik library",
                    "statistik library jumlah media foto video ukuran album terbesar total",
                ) {
                    LibraryStats(
                        total = items.size,
                        photos = items.count { !it.isVideo },
                        videos = items.count { it.isVideo },
                        totalBytes = items.sumOf { it.sizeBytes },
                        favorites = prefs.favorites.size,
                        archived = prefs.archived.size,
                        topAlbums = remember(items) {
                            items.groupBy { it.bucketName }
                                .map { (name, list) ->
                                    Triple(name, list.size, list.sumOf { it.sizeBytes })
                                }
                                .sortedByDescending { it.second }
                                .take(3)
                        },
                    )
                },
                RowDef(
                    "cache-thumbnail",
                    "Cache thumbnail",
                    "cache thumbnail bersihkan ukuran disk memori coil hapus",
                ) {
                    val sizes = cacheSizes
                    ActionRow(
                        title = "Cache thumbnail",
                        desc = if (sizes == null) {
                            "Menghitung ukuran cache…"
                        } else {
                            "Disk ${formatSize(sizes.first)} · memori " +
                                "${formatSize(sizes.second)}. Thumbnail dibuat ulang " +
                                "saat dibutuhkan; foto aslimu tidak disentuh."
                        },
                        buttonLabel = "Bersihkan",
                        enabled = sizes != null && (sizes.first > 0 || sizes.second > 0),
                        destructive = false,
                        minHeight = rowMinHeight,
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val loader = SingletonImageLoader.get(context)
                                        loader.memoryCache?.clear()
                                        loader.diskCache?.clear()
                                    }
                                }
                                cacheRefresh++
                                status = "Cache thumbnail dibersihkan."
                            }
                        },
                    )
                },
                choiceRow(
                    id = "batas-cache",
                    title = "Batas cache thumbnail",
                    keywords = "batas cache thumbnail ukuran mb gb limit disk",
                    desc = "Batas baru berlaku penuh setelah Raya dibuka ulang.",
                    options = listOf(64, 128, 256, 512, 1024, 2048).map { mb ->
                        mb to if (mb >= 1024) "${mb / 1024} GB" else "$mb MB"
                    },
                    selected = s.thumbCacheLimitMb,
                    onSelect = { v -> upd { it.copy(thumbCacheLimitMb = v) } },
                ),
                actionRow(
                    id = "ekspor-pengaturan",
                    title = "Ekspor pengaturan",
                    keywords = "ekspor export cadangan backup json simpan pengaturan",
                    desc = "Simpan semua pengaturan sebagai file JSON lokal, " +
                        "termasuk tema, aksen, kolom, dan mode bagikan.",
                    buttonLabel = "Ekspor",
                    onClick = { exportLauncher.launch("raya-pengaturan.json") },
                ),
                actionRow(
                    id = "impor-pengaturan",
                    title = "Impor pengaturan",
                    keywords = "impor import pulihkan restore json muat pengaturan",
                    desc = "Muat JSON hasil ekspor Raya. Kunci app tidak diubah dari file; " +
                        "field yang tidak ada di file kembali ke bawaan.",
                    buttonLabel = "Impor",
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                ),
            ),
        ),
        // ---------------------------------------------------- Aksesibilitas
        SectionDef(
            id = "aksesibilitas",
            title = "Aksesibilitas",
            subtitle = "Huruf, kontras, target sentuh, dan gerak",
            icon = R.drawable.ic_verified_user,
            resetNote = "Ukuran huruf, kontras, target sentuh, dan gerak kembali ke bawaan.",
            onReset = {
                upd {
                    it.copy(
                        fontScale = 1f,
                        highContrast = false,
                        largeTouchTargets = false,
                        motion = MotionMode.Penuh,
                    )
                }
            },
            rows = listOf(
                sliderRow(
                    id = "ukuran-huruf",
                    title = "Ukuran huruf",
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
                    "Contoh teks",
                    "contoh teks pratinjau ukuran huruf font",
                ) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(
                            "Contoh teks ${(s.fontScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodyLarge,
                            fontSize = (17f * s.fontScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Raya menjaga fotomu tetap di perangkat ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = (15f * s.fontScale).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                switchRow(
                    "kontras-tinggi", "Kontras tinggi",
                    "kontras tinggi high contrast jelas terbaca",
                    null, s.highContrast,
                ) { v -> upd { it.copy(highContrast = v) } },
                switchRow(
                    "target-sentuh", "Target sentuh besar",
                    "target sentuh besar tombol mudah tekan aksesibilitas",
                    "Baris pengaturan dan bilah bawah jadi lebih lega.",
                    s.largeTouchTargets,
                ) { v -> upd { it.copy(largeTouchTargets = v) } },
                choiceRow(
                    id = "kurangi-gerak",
                    title = "Kurangi gerak",
                    keywords = "kurangi gerak animasi aksesibilitas motion ringan mati",
                    desc = "Pengaturan yang sama dengan Gerak antarmuka di bagian Gerak & rasa.",
                    options = MotionMode.entries.map { it to it.label },
                    selected = s.motion,
                    onSelect = { v -> upd { it.copy(motion = v) } },
                ),
            ),
        ),
        // ---------------------------------------------------------- Tentang
        SectionDef(
            id = "tentang",
            title = "Tentang",
            subtitle = "Versi, catatan rilis, dan lisensi",
            icon = R.drawable.ic_info,
            resetNote = null,
            onReset = null,
            rows = listOf(
                RowDef(
                    "tentang-raya",
                    "Raya Gallery 0.3.1",
                    "tentang raya versi 0.3.1 limaraya gelombang lengkap",
                ) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FlowerMotif(Modifier.size(48.dp))
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    "Raya Gallery 0.3.1",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    "Gelombang Lengkap · Limaraya",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        WovenPattern(
                            Modifier
                                .fillMaxWidth()
                                .height(16.dp),
                            alpha = 0.14f,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "${items.size} media di perangkat ini. Raya tidak punya " +
                                "izin internet, tanpa akun, tanpa iklan, tanpa tracker. " +
                                "Semua pemrosesan — termasuk Share Aman — terjadi " +
                                "lokal di HP kamu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                RowDef(
                    "catatan-rilis",
                    "Catatan rilis",
                    "catatan rilis changelog versi baru riwayat perubahan",
                ) {
                    Column {
                        ActionRow(
                            title = "Catatan rilis",
                            desc = "Yang berubah di v0.3, v0.2, dan v0.1.",
                            buttonLabel = if (showChangelog) "Tutup" else "Lihat",
                            enabled = true,
                            destructive = false,
                            minHeight = rowMinHeight,
                            onClick = { showChangelog = !showChangelog },
                        )
                        if (showChangelog) {
                            ChangelogText()
                        }
                    }
                },
                actionRow(
                    id = "lisensi",
                    title = "Lisensi open source",
                    keywords = "lisensi open source apache library pustaka kredit",
                    desc = "Library yang dipakai Raya dan lisensinya.",
                    buttonLabel = "Lihat",
                    onClick = { showLicenses = true },
                ),
                RowDef(
                    "privasi-lokal",
                    "Privasi local-first",
                    "privasi local first nol izin internet offline tanpa akun tracker",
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
                                "Privasi local-first",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                "Nol izin internet: tidak ada yang bisa dikirim " +
                                    "keluar, bahkan oleh Raya sendiri.",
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

    Column(Modifier.fillMaxSize()) {
        // Kepala + pencarian tetap terlihat saat daftar digeser.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                RayaIcon(R.drawable.ic_arrow_back, contentDescription = "Kembali")
            }
            Column(Modifier.weight(1f)) {
                Text("Pengaturan", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Tersimpan otomatis · di perangkat ini",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (s.showMotif) {
                FlowerMotif(Modifier.size(36.dp), alpha = 0.9f)
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Cari pengaturan…") },
            leadingIcon = {
                RayaIcon(R.drawable.ic_search, contentDescription = null)
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = "" }) {
                        RayaIcon(
                            R.drawable.ic_close,
                            contentDescription = "Hapus pencarian pengaturan",
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )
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
                            contentDescription = "Tutup pesan",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!searching) {
                stickyHeader(key = "pratinjau-langsung") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(bottom = 4.dp),
                    ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                    ) {
                        Column {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 18.dp, end = 6.dp, top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Pratinjau langsung",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                TextButton(
                                    onClick = { previewExpanded = !previewExpanded },
                                ) {
                                    Text(
                                        if (previewExpanded) "Sembunyikan" else "Tampilkan",
                                    )
                                }
                            }
                            if (previewExpanded) {
                                LivePreview(s, effColumns, effTheme, effAccent)
                            }
                        }
                    }
                    }
                }
            }
            if (searching) {
                item(key = "hasil-cari") {
                    Text(
                        if (matchCount == 0) {
                            "Tidak ada pengaturan yang cocok dengan “${query.trim()}”."
                        } else {
                            "$matchCount pengaturan cocok"
                        },
                        Modifier.padding(horizontal = 20.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (searching && matchCount == 0) {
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
                            "Coba kata lain, misalnya “gps”, “zoom”, atau “cache”.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { query = "" }) {
                            Text("Hapus pencarian")
                        }
                    }
                }
            }
            items(visibleSections, key = { it.id }) { section ->
                SectionCard(
                    section = section,
                    showReset = !searching && section.onReset != null,
                    onResetClick = { resetSectionId = section.id },
                )
            }
        }
    }

    // --- Dialog atur ulang per bagian ---
    val resetTarget = sections.firstOrNull { it.id == resetSectionId }
    if (resetTarget != null && resetTarget.onReset != null) {
        AlertDialog(
            onDismissRequest = { resetSectionId = null },
            title = { Text("Atur ulang ${resetTarget.title}?") },
            text = { Text(resetTarget.resetNote ?: "") },
            confirmButton = {
                TextButton(
                    onClick = {
                        resetTarget.onReset?.invoke()
                        resetSectionId = null
                        status = "Bagian ${resetTarget.title} diatur ulang ke bawaan."
                    },
                ) { Text("Atur ulang") }
            },
            dismissButton = {
                TextButton(onClick = { resetSectionId = null }) { Text("Batal") }
            },
        )
    }

    if (showAppLockInfo) {
        AlertDialog(
            onDismissRequest = { showAppLockInfo = false },
            title = { Text("Kunci app aktif") },
            text = {
                Text(
                    "PIN-nya diatur lewat Vault, bukan di layar Pengaturan ini. " +
                        "Buka Vault untuk membuat atau mengganti PIN, lalu kunci " +
                        "otomatis di sini menentukan seberapa cepat Raya mengunci lagi.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showAppLockInfo = false }) { Text("Mengerti") }
            },
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Lisensi open source") },
            text = {
                Column {
                    Text(
                        "Raya Gallery adalah karya orisinal Limaraya. Library " +
                            "berikut dipakai apa adanya:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    listOf(
                        "Kotlin & kotlinx.coroutines" to "Apache License 2.0",
                        "AndroidX Compose & Material 3" to "Apache License 2.0",
                        "AndroidX Navigation 3, DataStore, ExifInterface" to
                            "Apache License 2.0",
                        "AndroidX Media3 (ExoPlayer)" to "Apache License 2.0",
                        "Coil (thumbnail & video)" to "Apache License 2.0",
                        "Material Symbols (ikon)" to "Apache License 2.0",
                    ).forEach { (name, license) ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(
                                name,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                license,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text("Tutup") }
            },
        )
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
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
                            contentDescription = "Atur ulang bagian ${section.title}",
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
                key(row.id) { row.content() }
            }
            Spacer(Modifier.height(6.dp))
        }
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
            .padding(horizontal = 18.dp, vertical = 12.dp),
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
        RowTitle(title, desc, enabled)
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
        RowTitle(title, desc)
        Spacer(Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                ) {
                    // Satu baris selalu: label pendek (Sistem/Terang/Gelap/AMOLED)
                    // tidak boleh patah seperti cacat v0.2.
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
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
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) { RowTitle(title, desc, enabled) }
        Spacer(Modifier.width(14.dp))
        val buttonInteraction = remember(title) {
            androidx.compose.foundation.interaction.MutableInteractionSource()
        }
        if (destructive) {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                interactionSource = buttonInteraction,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .pressScale(buttonInteraction),
            ) {
                Text(buttonLabel, color = MaterialTheme.colorScheme.error, maxLines = 1)
            }
        } else {
            Button(
                onClick = onClick,
                enabled = enabled,
                interactionSource = buttonInteraction,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .pressScale(buttonInteraction),
            ) {
                Text(buttonLabel, maxLines = 1)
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
        RowTitle(
            "Aksen warna",
            "Material You mengikuti warna wallpaper; Kustom bebas pilihanmu.",
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AccentMode.entries.forEach { mode ->
                val color = when (mode) {
                    AccentMode.MaterialYou -> MaterialTheme.colorScheme.primary
                    AccentMode.Limaraya -> Color(0xFF3D6FB4)
                    AccentMode.Burgundy -> Color(0xFF8E2A4C)
                    AccentMode.Olive -> Color(0xFF5C6B3C)
                    AccentMode.Ungu -> Color(0xFF6B4FA1)
                    AccentMode.Oranye -> Color(0xFFC25E1E)
                    AccentMode.Kustom -> Color(customArgb)
                }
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
                        .semantics { contentDescription = "Aksen ${mode.label}" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(color)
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
                                tint = Color.White,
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
                "Warna kustom ${hexOf(customArgb)}",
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
                            .clickable { onCustomColor(argb) }
                            .semantics {
                                contentDescription = "Pilih warna ${hexOf(argb)}"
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
                    .semantics { contentDescription = "Slider hue warna kustom" },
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

/**
 * Pratinjau hidup: miniatur app yang membaca state optimistis yang sama
 * dengan kontrolnya, dibungkus [RayaTheme] dengan tema/aksen/ukuran huruf/
 * kontras efektif. Semua setting visual terlihat di sini: tema, aksen
 * (+kustom), kolom timeline, kolom album, radius, jarak, mosaic, badge
 * durasi/GPS/AI/favorit/format, skala font, corak bunga, label bilah
 * bawah, dan kepala tanggal.
 */
@Composable
private fun LivePreview(
    s: RayaSettings,
    columns: Int,
    themeMode: ThemeMode,
    accentMode: AccentMode,
) {
    RayaTheme(themeMode = themeMode, accentMode = accentMode, settings = s) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (s.showMotif) {
                        FlowerMotif(Modifier.size(30.dp), alpha = 0.95f)
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Timeline",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            "${themeMode.label} · ${accentMode.label} · " +
                                "huruf ${(s.fontScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "$columns kolom",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                when (s.dateHeader) {
                    DateHeaderStyle.Lengkap -> Text(
                        "Sabtu, 19 Desember 2026",
                        Modifier.padding(top = 8.dp, bottom = 6.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    DateHeaderStyle.Ringkas -> Text(
                        "Desember 2026",
                        Modifier.padding(top = 8.dp, bottom = 6.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    DateHeaderStyle.Sembunyi -> Spacer(Modifier.height(6.dp))
                }
                val colors = listOf(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.surfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(s.thumbSpacingDp.dp)) {
                    repeat(2) { rowIndex ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.spacedBy(s.thumbSpacingDp.dp),
                        ) {
                            repeat(columns.coerceIn(2, 6)) { colIndex ->
                                val index = rowIndex * columns + colIndex
                                val cellHeight = if (
                                    s.gridLayout == GridLayoutMode.Mosaic
                                ) {
                                    (42f / mosaicAspectRatio(index)).dp
                                } else {
                                    42.dp
                                }
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(cellHeight)
                                        .clip(RoundedCornerShape(s.thumbCornerDp.dp))
                                        .background(colors[index % colors.size]),
                                ) {
                                    if (index == 0 && s.badgeGps) {
                                        RayaIcon(
                                            R.drawable.ic_location_on,
                                            contentDescription = "Badge GPS",
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(3.dp)
                                                .size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (index == 0 && s.badgeFormat) {
                                        PreviewBadge(
                                            "JPG",
                                            Modifier.align(Alignment.BottomStart),
                                        )
                                    }
                                    if (index == 0 && s.badgeDuration) {
                                        PreviewBadge(
                                            "0:42",
                                            Modifier.align(Alignment.BottomEnd),
                                        )
                                    }
                                    if (index == 1 && s.badgeAi) {
                                        PreviewBadge(
                                            "AI",
                                            Modifier.align(Alignment.TopEnd),
                                        )
                                    }
                                    if (index == 1 && s.badgeFavorite) {
                                        RayaIcon(
                                            R.drawable.ic_favorite,
                                            contentDescription = "Badge favorit",
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(3.dp)
                                                .size(14.dp),
                                            tint = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                    if (index == 2 && s.showMotif) {
                                        FlowerMotif(
                                            Modifier
                                                .align(Alignment.Center)
                                                .size(22.dp),
                                            alpha = 0.8f,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Album",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(8.dp))
                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement =
                            Arrangement.spacedBy(s.thumbSpacingDp.dp),
                    ) {
                        repeat(s.albumColumns.coerceIn(1, 5)) { index ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(s.thumbCornerDp.dp))
                                    .background(colors[(index + 1) % colors.size]),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${s.albumColumns} kolom",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        listOf(
                            R.drawable.ic_grid_view to "Timeline",
                            R.drawable.ic_photo_album to "Album",
                            R.drawable.ic_build to "Tools",
                            R.drawable.ic_search to "Cari",
                        ).forEachIndexed { index, (icon, label) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                RayaIcon(
                                    icon,
                                    contentDescription = label,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (index == 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                if (s.bottomBarLabels) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (index == 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier
            .padding(3.dp)
            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        color = Color.White,
        fontSize = 9.sp,
        maxLines = 1,
    )
}

@Composable
private fun LibraryStats(
    total: Int,
    photos: Int,
    videos: Int,
    totalBytes: Long,
    favorites: Int,
    archived: Int,
    topAlbums: List<Triple<String, Int, Long>>,
) {
    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
        RowTitle("Statistik library", null)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            StatCell("Media", total.toString(), Modifier.weight(1f))
            StatCell("Foto", photos.toString(), Modifier.weight(1f))
            StatCell("Video", videos.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            StatCell("Ukuran total", formatSize(totalBytes), Modifier.weight(1f))
            StatCell("Favorit", favorites.toString(), Modifier.weight(1f))
            StatCell("Diarsipkan", archived.toString(), Modifier.weight(1f))
        }
        if (topAlbums.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Album terbesar",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            val maxCount = topAlbums.maxOf { it.second }.coerceAtLeast(1)
            topAlbums.forEach { (name, count, bytes) ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        name.ifBlank { "Tanpa nama" },
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "$count · ${formatSize(bytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                        ),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(count.toFloat() / maxCount)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChangelogText() {
    Column(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
        ChangelogVersion(
            "v0.3.1 — Audit & optimasi",
            listOf(
                "Pratinjau pengaturan hidup real-time; audit 58 setting satu-satu.",
                "Load media & refresh gambar baru lebih cepat, pull-to-refresh.",
                "39 bug diperbaiki: duplikat palsu, OOM share, vault auto-lock, badge GPS/AI di grid.",
            ),
        )
        ChangelogVersion(
            "v0.3.0 — Gelombang Lengkap",
            listOf(
                "Pengaturan dalam: tampilan, gerak, viewer & video, privasi, " +
                    "organisasi, penyimpanan, dan aksesibilitas — lengkap dengan " +
                    "pencarian pengaturan dan atur ulang per bagian.",
                "Aksen warna preset + warna kustom (palet dan slider hue).",
                "Ekspor/impor pengaturan JSON lokal, statistik library, dan " +
                    "pengelolaan cache thumbnail.",
                "Kunci app dengan PIN di Vault dan kunci otomatis.",
            ),
        )
        ChangelogVersion(
            "v0.2.0 — Gelombang Rasa",
            listOf(
                "Material 3 Expressive, tema Sistem/Terang/Gelap/AMOLED, aksen warna.",
                "Share Aman: salinan foto tanpa GPS/EXIF/XMP/IPTC/label AI, " +
                    "nama netral, jejak terdeteksi ditandai merah.",
                "Viewer lebih hidup: shared-element, swipe-down, zoom, filmstrip, " +
                    "panel EXIF, video dengan Picture-in-Picture.",
                "Multi-select seret, filter & sortir, fast-scroll tanggal, " +
                    "badge GPS/AI, pencarian bahasa alami.",
            ),
        )
        ChangelogVersion(
            "v0.1.0 — Awal",
            listOf(
                "Timeline, album, viewer foto & video, favorit, sampah, " +
                    "panel EXIF, pencarian, dan pinch untuk mengubah kolom grid.",
                "Nol izin internet sejak hari pertama.",
            ),
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChangelogVersion(title: String, bullets: List<String>) {
    Spacer(Modifier.height(8.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
    bullets.forEach { bullet ->
        Row(Modifier.padding(top = 4.dp)) {
            Text(
                "•",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                bullet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Util kecil
// ---------------------------------------------------------------------------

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
