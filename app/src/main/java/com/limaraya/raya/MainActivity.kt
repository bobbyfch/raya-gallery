package com.limaraya.raya

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.launch
import com.limaraya.raya.data.AppLock
import com.limaraya.raya.ui.components.UpdateDialog
import com.limaraya.raya.data.shouldAutoCheck
import com.limaraya.raya.data.Updater
import com.limaraya.raya.data.ReleaseInfo
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.t
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.tabTransitionDirection
import com.limaraya.raya.feature.albums.AlbumDetailScreen
import com.limaraya.raya.feature.albums.AlbumsScreen
import com.limaraya.raya.feature.albums.TrashScreen
import com.limaraya.raya.feature.cleanup.CleanupScreen
import com.limaraya.raya.feature.editor.EditorScreen
import com.limaraya.raya.feature.memories.CollageScreen
import com.limaraya.raya.feature.memories.MemoriesScreen
import com.limaraya.raya.feature.memories.SlideshowScreen
import com.limaraya.raya.feature.search.SearchScreen
import com.limaraya.raya.feature.settings.SettingsScreen
import com.limaraya.raya.feature.timeline.TimelineScreen
import com.limaraya.raya.feature.tools.CollectionScreen
import com.limaraya.raya.feature.tools.ToolsScreen
import com.limaraya.raya.feature.vault.VaultScreen
import com.limaraya.raya.feature.viewer.ViewerScreen
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.RayaBottomBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.backdropSource
import com.limaraya.raya.ui.components.motionSpec
import com.limaraya.raya.ui.components.openAppSettings
import com.limaraya.raya.ui.components.rememberBackdropState
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.ui.theme.RayaTheme

private sealed interface Route : NavKey {
    data object Home : Route
    data class AlbumDetail(val bucketId: Long) : Route
    data object Trash : Route
    data object Favorites : Route
    data object Archive : Route
    data object Viewer : Route
    data object Editor : Route
    data object Settings : Route
    data object Vault : Route
    data object Cleanup : Route
    data object Memories : Route
    data object Slideshow : Route
    data object Collage : Route
}

/**
 * Transisi antar rute. Ke/dari Viewer: fade saja — morph
 * shared-element yang membawa gerak; slide/scale layar penuh bawaan
 * NavDisplay dulu bertarung dengan morph dan bikin kedip/lompat saat
 * back. Rute lain: shared-axis geser+fade halus. Predictive back
 * memakai bentuk yang sama, progresnya digerakkan gestur sistem.
 */
private fun routeTransition(
    scope: AnimatedContentTransitionScope<Scene<Route>>,
    motion: MotionMode,
    pop: Boolean,
): ContentTransform {
    val toViewer = scope.targetState.key == Route.Viewer
    val fromViewer = scope.initialState.key == Route.Viewer
    val duration = when (motion) {
        MotionMode.Mati -> 0
        MotionMode.Ringan -> 140
        MotionMode.Penuh -> 260
    }
    return if (toViewer || fromViewer) {
        fadeIn(tween(duration)) togetherWith fadeOut(tween(duration))
    } else if (pop) {
        (slideInHorizontally(tween(duration)) { -it / 8 } +
            fadeIn(tween(duration))) togetherWith
            (slideOutHorizontally(tween(duration)) { it / 6 } +
                fadeOut(tween(duration)))
    } else {
        (slideInHorizontally(tween(duration)) { it / 6 } +
            fadeIn(tween(duration))) togetherWith
            (slideOutHorizontally(tween(duration)) { -it / 8 } +
                fadeOut(tween(duration)))
    }
}

class MainActivity : ComponentActivity() {

    private var viewModelRef: RayaViewModel? = null
    private var pendingViewUri: android.net.Uri? = null
    private var pendingViewMime: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (intent?.action == android.content.Intent.ACTION_VIEW) {
            pendingViewUri = intent.data
            pendingViewMime = intent.type
        }
        enableEdgeToEdge()
        setContent {
            val vm: RayaViewModel = viewModel()
            viewModelRef = vm
            val prefs by vm.prefs.collectAsState()
            SideEffect { I18n.mode = prefs.settings.language }
            RayaTheme(themeMode = prefs.themeMode, accentMode = prefs.accentMode, settings = prefs.settings) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    RayaApp(vm, pendingViewUri, pendingViewMime)
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Video yang sedang diputar lanjut sebagai PiP saat keluar app.
        if (viewModelRef?.prefs?.value?.settings?.autoPip == false) return
        val video = viewModelRef?.pipVideo ?: return
        runCatching {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(
                        Rational(
                            video.width.coerceAtLeast(1),
                            video.height.coerceAtLeast(1),
                        ),
                    )
                    .build(),
            )
        }
    }
}


private fun requiredPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        Manifest.permission.ACCESS_MEDIA_LOCATION,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.ACCESS_MEDIA_LOCATION,
    )
    else -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.ACCESS_MEDIA_LOCATION,
    )
}

private fun hasMediaPermission(context: android.content.Context): Boolean {
    val mediaPerms = requiredPermissions()
        .filter { it != Manifest.permission.ACCESS_MEDIA_LOCATION }
    // Akses sebagian (Android 14+) juga dihitung boleh jalan.
    return mediaPerms.any {
        ContextCompat.checkSelfPermission(context, it) ==
            PackageManager.PERMISSION_GRANTED
    }
}


@Composable
private fun RayaApp(vm: RayaViewModel, viewUri: android.net.Uri? = null, viewMime: String? = null) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var granted by remember { mutableStateOf(hasMediaPermission(context)) }
    var askedOnce by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(RayaTab.Timeline) }
    val backStack = remember { mutableStateListOf<Route>(Route.Home) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        askedOnce = true
        granted = hasMediaPermission(context)
        if (granted) vm.reload()
    }

    var firstResume by remember { mutableStateOf(true) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = hasMediaPermission(context)
                if (nowGranted && !granted) granted = true
                // Resume pertama ditangani LaunchedEffect awal; reload
                // di sini hanya untuk kembali dari latar/pengaturan.
                if (nowGranted && !firstResume) vm.reload()
                firstResume = false
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (granted) {
            vm.reload()
        } else {
            permissionLauncher.launch(requiredPermissions())
        }
    }

    val prefs by vm.prefs.collectAsState()
    var updateInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    LaunchedEffect(prefs.settings.updateAutoCheck, prefs.settings.updateChannel) {
        if (prefs.settings.updateAutoCheck &&
            shouldAutoCheck(Updater.lastCheckMs(context), System.currentTimeMillis())
        ) {
            val info = Updater.check(context, prefs.settings.updateChannel)
            if (info != null && Updater.shouldPopup(context, info.apkName)) {
                Updater.markPopupShown(context, info.apkName)
                updateInfo = info
            }
        }
    }
    var unlocked by remember { mutableStateOf(false) }
    var lastPauseAt by remember { mutableStateOf(0L) }
    DisposableEffect(activity, prefs.settings.blockScreenshotApp) {
        if (prefs.settings.blockScreenshotApp) {
            activity.window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE,
            )
        } else {
            activity.window.clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE,
            )
        }
        onDispose { }
    }
    // Observer didaftarkan sekali, jadi prefs harus dibaca lewat
    // rememberUpdatedState: menangkap `prefs` langsung membekukan nilai
    // komposisi pertama (appLock/autoLock hasil ubahan pengguna tidak
    // pernah terlihat observer, kunci otomatis tidak pernah jalan).
    val latestPrefs by rememberUpdatedState(prefs)
    DisposableEffect(activity) {
        val lockObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE ->
                    lastPauseAt = System.currentTimeMillis()
                Lifecycle.Event.ON_RESUME -> {
                    val timeoutMs = latestPrefs.settings.autoLockMinutes * 60_000L
                    if (latestPrefs.settings.appLock && lastPauseAt > 0 &&
                        System.currentTimeMillis() - lastPauseAt > timeoutMs
                    ) {
                        unlocked = false
                    }
                }
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(lockObserver)
        onDispose { activity.lifecycle.removeObserver(lockObserver) }
    }
    if (prefs.settings.appLock && AppLock.hasPin(context) && !unlocked) {
        AppLockScreen(onUnlocked = { unlocked = true })
        return
    }

    updateInfo?.let { info ->
        UpdateDialog(info) { updateInfo = null }
    }

    if (!granted) {
        PermissionScreen(
            askedOnce = askedOnce,
            onRequest = { permissionLauncher.launch(requiredPermissions()) },
            onOpenSettings = { openAppSettings(context) },
        )
        return
    }

    fun openViewer(list: List<MediaItem>, item: MediaItem) {
        vm.clearSelection()
        vm.openViewer(list, item)
        backStack.add(Route.Viewer)
    }

    fun openSlideshow(list: List<MediaItem>) {
        if (list.isEmpty()) return
        vm.setSlideshowItems(list)
        backStack.add(Route.Slideshow)
    }

    fun openCollage(list: List<MediaItem>) {
        vm.setCollageItems(list)
        backStack.add(Route.Collage)
    }

    fun pop() {
        if (backStack.size <= 1) return
        val leaving = backStack.last()
        val below = backStack[backStack.lastIndex - 1]
        if (leaving == Route.Viewer) {
            // Grid asal scroll ke item yang terakhir dibuka di viewer
            // sebelum morph kembali (akar glitch back sesudah swipe).
            // Hanya rute grid yang mengonsumsi; rute lain fade saja.
            vm.pendingReturnKey = when (below) {
                Route.Home, is Route.AlbumDetail,
                Route.Favorites, Route.Archive -> vm.viewerCurrentKey
                else -> null
            }
        }
        backStack.removeAt(backStack.lastIndex)
    }

    val allItems by vm.items.collectAsState()
    var viewHandled by remember { mutableStateOf(false) }
    LaunchedEffect(viewUri, allItems) {
        if (viewUri != null && !viewHandled && allItems.isNotEmpty()) {
            viewHandled = true
            val found = allItems.firstOrNull { it.uri == viewUri }
            if (found != null) {
                openViewer(allItems.filter { !it.trashed }, found)
            } else {
                val mime = viewMime ?: "image/*"
                val external = MediaItem(
                    id = 0L,
                    uri = viewUri,
                    name = viewUri.lastPathSegment ?: "Media",
                    dateAddedSec = 0L,
                    dateTakenMs = 0L,
                    sizeBytes = 0L,
                    width = 0,
                    height = 0,
                    durationMs = 0L,
                    bucketId = 0L,
                    bucketName = t("From another app", "Dari aplikasi lain"),
                    mimeType = mime,
                    isVideo = mime.startsWith("video/"),
                )
                openViewer(listOf(external), external)
            }
        }
    }

    val motion = LocalMotionMode.current
    SharedTransitionLayout {
        NavDisplay(
            backStack = backStack,
            onBack = { pop() },
            sharedTransitionScope = this,
            transitionSpec = { routeTransition(this, motion, pop = false) },
            popTransitionSpec = { routeTransition(this, motion, pop = true) },
            predictivePopTransitionSpec = { _ ->
                routeTransition(this, motion, pop = true)
            },
            entryProvider = entryProvider {
                entry<Route.Home> {
                    val animatedScope = LocalNavAnimatedContentScope.current
                    // Seleksi permukaan aktif untuk morph bar bawah.
                    // Hanya perubahan hitungan/null yang diteruskan agar
                    // pendaftaran ulang tiap recompose tidak berputar.
                    var selectionState by remember {
                        mutableStateOf<SelectionBarState?>(null)
                    }
                    val onSelectionChange: (SelectionBarState?) -> Unit =
                        remember {
                            { next ->
                                if (next?.count != selectionState?.count ||
                                    (next == null) != (selectionState == null)
                                ) {
                                    selectionState = next
                                }
                            }
                        }
                    val vmSelected by vm.selected.collectAsState()
                    // Hierarki back di Home: marking dibatalkan dulu
                    // (contoh eksplisit Bobby — dulu swipe back saat
                    // marking malah keluar app), lalu tab bukan utama
                    // kembali ke Timeline, terakhir baru keluar.
                    BackHandler(
                        enabled = vmSelected.isNotEmpty() ||
                            tab != RayaTab.Timeline,
                    ) {
                        if (vmSelected.isNotEmpty()) {
                            vm.clearSelection()
                            selectionState = null
                        } else {
                            tab = RayaTab.Timeline
                        }
                    }
                    val backdrop = rememberBackdropState()
                    // Transisi antar menu: fade-through + geser shared-axis
                    // searah urutan tab, tanpa mengkomposisi dua grid.
                    var previousTab by remember { mutableStateOf(tab) }
                    val tabAlpha = remember { Animatable(1f) }
                    val tabOffset = remember { Animatable(0f) }
                    LaunchedEffect(tab) {
                        if (previousTab != tab) {
                            val direction = tabTransitionDirection(previousTab, tab)
                            previousTab = tab
                            if (motion != MotionMode.Mati) {
                                tabAlpha.snapTo(0.35f)
                                tabOffset.snapTo(direction * 42f)
                                launchTabAnimation(tabAlpha, tabOffset, motion)
                            }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .backdropSource(backdrop)
                                .graphicsLayer {
                                    alpha = tabAlpha.value
                                    translationX = tabOffset.value
                                },
                        ) {
                            when (tab) {
                                RayaTab.Timeline -> TimelineScreen(
                                    vm = vm,
                                    onOpenViewer = ::openViewer,
                                    onOpenSettings = {
                                        backStack.add(Route.Settings)
                                    },
                                    onSelectionChange = onSelectionChange,
                                    onSlideshow = ::openSlideshow,
                                    onCollage = ::openCollage,
                                    sharedTransitionScope =
                                        this@SharedTransitionLayout,
                                    animatedVisibilityScope = animatedScope,
                                )
                                RayaTab.Album -> AlbumsScreen(
                                    vm = vm,
                                    onOpenAlbum = { bucketId ->
                                        vm.clearSelection()
                                        backStack.add(
                                            Route.AlbumDetail(bucketId),
                                        )
                                    },
                                    onOpenViewer = ::openViewer,
                                    onSlideshow = ::openSlideshow,
                                )
                                RayaTab.Tools -> ToolsScreen(
                                    vm = vm,
                                    onOpenTool = { id ->
                                        vm.clearSelection()
                                        when (id) {
                                            "trash" -> backStack.add(Route.Trash)
                                            "archive" ->
                                                backStack.add(Route.Archive)
                                            "favorites" ->
                                                backStack.add(Route.Favorites)
                                            "settings" ->
                                                backStack.add(Route.Settings)
                                            "cleanup" ->
                                                backStack.add(Route.Cleanup)
                                            "vault" -> backStack.add(Route.Vault)
                                            "memories" ->
                                                backStack.add(Route.Memories)
                                            "slideshow" -> openSlideshow(
                                                allItems.filter {
                                                    !it.trashed &&
                                                        it.key !in prefs.archived
                                                },
                                            )
                                            "collage" -> openCollage(
                                                allItems.filter { !it.isVideo },
                                            )
                                            // "privacy" ditangani dialog Tools.
                                        }
                                    },
                                )
                                RayaTab.Cari -> SearchScreen(
                                    vm = vm,
                                    onOpenViewer = ::openViewer,
                                    onSelectionChange = onSelectionChange,
                                    onSlideshow = ::openSlideshow,
                                    onCollage = ::openCollage,
                                    sharedTransitionScope =
                                        this@SharedTransitionLayout,
                                    animatedVisibilityScope = animatedScope,
                                )
                            }
                        }
                        RayaBottomBar(
                            tab = tab,
                            onTab = { next ->
                                if (next != tab) {
                                    vm.clearSelection()
                                    selectionState = null
                                    tab = next
                                }
                            },
                            selection = if (vmSelected.isEmpty()) {
                                null
                            } else {
                                selectionState
                            },
                            showLabels = prefs.settings.bottomBarLabels,
                            largeTargets = prefs.settings.largeTouchTargets,
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                            backdrop = backdrop,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }
                entry<Route.AlbumDetail> { route ->
                    val animatedScope = LocalNavAnimatedContentScope.current
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        AlbumDetailScreen(
                            vm = vm,
                            bucketId = route.bucketId,
                            onBack = { pop() },
                            onOpenViewer = ::openViewer,
                            onSlideshow = ::openSlideshow,
                            onCollage = ::openCollage,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = animatedScope,
                        )
                    }
                }
                entry<Route.Trash> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        TrashScreen(
                            vm = vm,
                            onBack = { pop() },
                            onOpenViewer = ::openViewer,
                        )
                    }
                }
                entry<Route.Favorites> {
                    val animatedScope = LocalNavAnimatedContentScope.current
                    val items = remember(allItems, prefs.favorites) {
                        allItems.filter { it.key in prefs.favorites }
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        CollectionScreen(
                            vm = vm,
                            title = t("Favorites", "Favorit"),
                            subtitle = t("marked with a heart", "ditandai hati"),
                            emptyTitle = t("No favorites yet", "Belum ada favorit"),
                            emptyMessage = t("Mark photos with a heart when you ", "Tandai foto dengan hati saat ") +
                                t("open them, or through multi-select.", "membukanya, atau lewat seleksi banyak item."),
                            items = items,
                            collectionAction = SelectionAction(
                                SelectionActionId.Favorit,
                                R.drawable.ic_favorite, t("Remove", "Lepas"),
                            ) {
                                vm.setFavoritesFor(
                                    vm.selectedItems(items), favorite = false,
                                )
                                vm.clearSelection()
                            },
                            onBack = { pop() },
                            onOpenViewer = ::openViewer,
                            onSlideshow = ::openSlideshow,
                            onCollage = ::openCollage,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = animatedScope,
                        )
                    }
                }
                entry<Route.Archive> {
                    val animatedScope = LocalNavAnimatedContentScope.current
                    val items = remember(allItems, prefs.archived) {
                        allItems.filter { it.key in prefs.archived }
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        CollectionScreen(
                            vm = vm,
                            title = t("Archive", "Arsip"),
                            subtitle = t("hidden from the timeline", "tersembunyi dari timeline"),
                            emptyTitle = t("Archive is empty", "Arsip kosong"),
                            emptyMessage = t("Archive hides items from the ", "Arsip menyembunyikan item dari ") +
                                t("timeline without deleting them. Archive from ", "timeline tanpa menghapusnya. Arsipkan lewat ") +
                                t("selection in the timeline or the viewer Info panel.", "seleksi di timeline atau panel Info viewer."),
                            items = items,
                            collectionAction = SelectionAction(
                                SelectionActionId.Arsip,
                                R.drawable.ic_archive, t("Unarchive", "Keluarkan"),
                            ) {
                                vm.setArchivedFor(
                                    vm.selectedItems(items), archived = false,
                                )
                                vm.clearSelection()
                            },
                            onBack = { pop() },
                            onOpenViewer = ::openViewer,
                            onSlideshow = ::openSlideshow,
                            onCollage = ::openCollage,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = animatedScope,
                        )
                    }
                }
                entry<Route.Viewer> {
                    val animatedScope = LocalNavAnimatedContentScope.current
                    ViewerScreen(
                        vm = vm,
                        onBack = { pop() },
                        onOpenEditor = { backStack.add(Route.Editor) },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = animatedScope,
                    )
                }
                entry<Route.Editor> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        EditorScreen(vm = vm, onBack = { pop() })
                    }
                }
                entry<Route.Vault> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        VaultScreen(
                            items = allItems,
                            onBack = { pop() },
                            onChanged = { vm.reload() },
                            blockScreenshot = prefs.settings.blockScreenshotVault ||
                                prefs.settings.blockScreenshotApp,
                            keepSecureAfterExit = prefs.settings.blockScreenshotApp,
                            confirmPermanentDelete =
                                prefs.settings.confirmPermanentDelete,
                        )
                    }
                }
                entry<Route.Cleanup> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        CleanupScreen(
                            items = allItems,
                            onBack = { pop() },
                            onChanged = { vm.reload() },
                        )
                    }
                }
                entry<Route.Memories> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        MemoriesScreen(
                            items = allItems,
                            onBack = { pop() },
                            onOpenViewer = ::openViewer,
                            onSlideshow = ::openSlideshow,
                        )
                    }
                }
                entry<Route.Slideshow> {
                    SlideshowScreen(
                        items = vm.slideshowItems,
                        secondsPerPhoto = prefs.settings.slideshowSeconds,
                        onBack = { pop() },
                    )
                }
                entry<Route.Collage> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        CollageScreen(
                            items = vm.collageItems.ifEmpty {
                                allItems.filter { !it.isVideo }
                            },
                            onBack = { pop() },
                            onSaved = { vm.reload() },
                        )
                    }
                }
                entry<Route.Settings> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        SettingsScreen(vm = vm, onBack = { pop() })
                    }
                }
            },
        )
    }
}

private suspend fun launchTabAnimation(
    alpha: Animatable<Float, *>,
    offset: Animatable<Float, *>,
    motion: MotionMode,
) {
    kotlinx.coroutines.coroutineScope {
        launch { alpha.animateTo(1f, motionSpec(motion)) }
        launch { offset.animateTo(0f, motionSpec(motion)) }
    }
}

@Composable
private fun PermissionScreen(
    askedOnce: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FlowerMotif(Modifier.size(92.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            "Raya Gallery",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            t("To show your photos and videos, Raya needs media access permission. ", "Untuk menampilkan foto dan videomu, Raya butuh izin akses media. ") +
                t("Media location permission is only used to detect GPS traces ", "Izin lokasi media dipakai hanya untuk mendeteksi jejak GPS ") +
                t("in your own photos. Everything stays on this device — Raya ", "di fotomu sendiri. Semua tetap di perangkat ini — Raya ") +
                t("only uses the network to check for app updates.", "hanya memakai jaringan untuk cek pembaruan app."),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(26.dp))
        Button(onClick = onRequest) { Text(t("Allow media access", "Izinkan akses media")) }
        if (askedOnce) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpenSettings) {
                Text(t("Set up in Settings", "Atur lewat Pengaturan"))
            }
        }
    }
}


@Composable
private fun AppLockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FlowerMotif(Modifier.size(84.dp))
        Spacer(Modifier.height(18.dp))
        Text(
            t("Raya is locked", "Raya terkunci"),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            t("Enter your vault PIN to open the gallery.", "Masukkan PIN vault untuk membuka gallery."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        androidx.compose.material3.OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }.take(12) },
            label = { Text("PIN") },
            singleLine = true,
            visualTransformation =
                androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
        Button(
            enabled = pin.length >= 4,
            onClick = {
                if (AppLock.verifyPin(context, pin)) {
                    onUnlocked()
                } else {
                    error = t("Wrong PIN. Try again.", "PIN salah. Coba lagi.")
                    pin = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(t("Open", "Buka")) }
    }
}
