package com.limaraya.raya

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.feature.albums.AlbumDetailScreen
import com.limaraya.raya.feature.albums.AlbumsScreen
import com.limaraya.raya.data.AppLock
import com.limaraya.raya.feature.albums.TrashScreen
import com.limaraya.raya.feature.cleanup.CleanupScreen
import com.limaraya.raya.feature.memories.CollageScreen
import com.limaraya.raya.feature.memories.MemoriesScreen
import com.limaraya.raya.feature.memories.SlideshowScreen
import com.limaraya.raya.feature.vault.VaultScreen
import com.limaraya.raya.feature.search.SearchScreen
import com.limaraya.raya.feature.settings.SettingsScreen
import com.limaraya.raya.feature.timeline.TimelineScreen
import com.limaraya.raya.feature.viewer.ViewerScreen
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.GlassSurface
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.openAppSettings
import com.limaraya.raya.ui.theme.RayaTheme

private sealed interface Route : NavKey {
    data object Home : Route
    data class AlbumDetail(val bucketId: Long) : Route
    data object Trash : Route
    data object Viewer : Route
    data object Settings : Route
    data object Vault : Route
    data object Cleanup : Route
    data object Memories : Route
    data object Slideshow : Route
    data object Collage : Route
}

private enum class HomeTab(val label: String, val icon: Int) {
    Timeline("Timeline", R.drawable.ic_grid_view),
    Albums("Album", R.drawable.ic_photo_album),
    Search("Cari", R.drawable.ic_search),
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
    var tab by remember { mutableStateOf(HomeTab.Timeline) }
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

    fun pop() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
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
                    bucketName = "Dari aplikasi lain",
                    mimeType = mime,
                    isVideo = mime.startsWith("video/"),
                )
                openViewer(listOf(external), external)
            }
        }
    }

    SharedTransitionLayout {
        NavDisplay(
            backStack = backStack,
            onBack = { pop() },
            sharedTransitionScope = this,
            entryProvider = entryProvider {
                entry<Route.Home> {
                    val animatedScope = LocalNavAnimatedContentScope.current
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        when (tab) {
                            HomeTab.Timeline -> TimelineScreen(
                                vm = vm,
                                onOpenViewer = ::openViewer,
                                onOpenSettings = { backStack.add(Route.Settings) },
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = animatedScope,
                            )
                            HomeTab.Albums -> AlbumsScreen(
                                vm = vm,
                                onOpenAlbum = { bucketId ->
                                    vm.clearSelection()
                                    backStack.add(Route.AlbumDetail(bucketId))
                                },
                                onOpenTrash = {
                                    vm.clearSelection()
                                    backStack.add(Route.Trash)
                                },
                                onOpenVault = { backStack.add(Route.Vault) },
                                onOpenCleanup = { backStack.add(Route.Cleanup) },
                                onOpenMemories = { backStack.add(Route.Memories) },
                                onOpenViewer = ::openViewer,
                                onSlideshow = { list ->
                                    vm.setSlideshowItems(list)
                                    backStack.add(Route.Slideshow)
                                },
                                onCollage = { list ->
                                    vm.setCollageItems(list)
                                    backStack.add(Route.Collage)
                                },
                            )
                            HomeTab.Search -> SearchScreen(
                                vm = vm,
                                onOpenViewer = ::openViewer,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = animatedScope,
                            )
                        }
                        GlassSurface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 44.dp, vertical = 14.dp)
                                .fillMaxWidth(),
                            cornerRadius = 32.dp,
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    androidx.compose.foundation.layout.Arrangement
                                        .SpaceEvenly,
                            ) {
                                HomeTab.entries.forEach { option ->
                                    val selectedTab = tab == option
                                    Column(
                                        Modifier
                                            .padding(
                                                horizontal = 18.dp,
                                                vertical = if (
                                                    prefs.settings.largeTouchTargets
                                                ) {
                                                    8.dp
                                                } else {
                                                    4.dp
                                                },
                                            ),
                                        horizontalAlignment =
                                            Alignment.CenterHorizontally,
                                    ) {
                                        androidx.compose.material3.IconButton(
                                            onClick = {
                                                vm.clearSelection()
                                                tab = option
                                            },
                                            modifier = Modifier.size(
                                                if (prefs.settings.largeTouchTargets) {
                                                    56.dp
                                                } else {
                                                    48.dp
                                                },
                                            ),
                                        ) {
                                            RayaIcon(
                                                option.icon,
                                                contentDescription = option.label,
                                                modifier = Modifier.size(25.dp),
                                                tint = if (selectedTab) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme
                                                        .onSurfaceVariant
                                                },
                                            )
                                        }
                                        if (prefs.settings.bottomBarLabels) Text(
                                            option.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selectedTab) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = if (selectedTab) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }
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
                entry<Route.Viewer> {
                    val animatedScope = LocalNavAnimatedContentScope.current
                    ViewerScreen(
                        vm = vm,
                        onBack = { pop() },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = animatedScope,
                    )
                }
                entry<Route.Vault> {
                    val allItems by vm.items.collectAsState()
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
                    val allItems by vm.items.collectAsState()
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
                    val allItems by vm.items.collectAsState()
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        MemoriesScreen(
                            items = allItems,
                            onBack = { pop() },
                            onOpenViewer = ::openViewer,
                            onSlideshow = { list ->
                                vm.setSlideshowItems(list)
                                backStack.add(Route.Slideshow)
                            },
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
            "Untuk menampilkan foto dan videomu, Raya butuh izin akses media. " +
                "Izin lokasi media dipakai hanya untuk mendeteksi jejak GPS " +
                "di fotomu sendiri. Semua tetap di perangkat ini — Raya " +
                "tidak punya izin internet sama sekali.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(26.dp))
        Button(onClick = onRequest) { Text("Izinkan akses media") }
        if (askedOnce) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpenSettings) {
                Text("Atur lewat Pengaturan")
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
            "Raya terkunci",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Masukkan PIN vault untuk membuka gallery.",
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
                    error = "PIN salah. Coba lagi."
                    pin = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Buka") }
    }
}
