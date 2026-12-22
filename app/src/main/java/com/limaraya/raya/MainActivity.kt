package com.limaraya.raya

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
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
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.limaraya.raya.data.AppLock
import com.limaraya.raya.data.GalleryLockMethod
import com.limaraya.raya.data.authenticateGalleryDevice
import com.limaraya.raya.data.IncomingMedia
import com.limaraya.raya.data.incomingMedia
import com.limaraya.raya.data.resolve
import com.limaraya.raya.data.saveIncomingCopies
import com.limaraya.raya.ui.components.RayaWelcomeHeader
import com.limaraya.raya.ui.components.UpdateDialog
import com.limaraya.raya.data.shouldAutoCheck
import com.limaraya.raya.data.Updater
import com.limaraya.raya.data.PrefsStore
import com.limaraya.raya.data.ReleaseInfo
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.t
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.data.MediaAccess
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MediaRepository
import com.limaraya.raya.data.visibleLibrary
import com.limaraya.raya.data.resolveMediaAccess
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.QUICK_TAB_EXTRA
import com.limaraya.raya.data.quickTabDestination
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.tabTransitionDirection
import com.limaraya.raya.feature.albums.AlbumDetailScreen
import com.limaraya.raya.feature.albums.AlbumsScreen
import com.limaraya.raya.feature.albums.TrashScreen
import com.limaraya.raya.feature.cleanup.CleanupScreen
import com.limaraya.raya.feature.collections.CollectionsScreen
import com.limaraya.raya.feature.collections.BatchTagDialog
import com.limaraya.raya.feature.collections.BatchFileEditDialog
import com.limaraya.raya.feature.collections.SelectionTransferDialog
import com.limaraya.raya.feature.editor.EditorScreen
import com.limaraya.raya.feature.memories.CollageScreen
import com.limaraya.raya.feature.memories.MemoriesScreen
import com.limaraya.raya.feature.memories.SlideshowScreen
import com.limaraya.raya.feature.search.SearchScreen
import com.limaraya.raya.feature.settings.SettingsScreen
import com.limaraya.raya.feature.timeline.TimelineScreen
import com.limaraya.raya.feature.tools.CollectionScreen
import com.limaraya.raya.feature.tools.ToolsScreen
import com.limaraya.raya.feature.vault.VaultAlbumImport
import com.limaraya.raya.feature.vault.VaultScreen
import com.limaraya.raya.feature.viewer.ComparePhotosDialog
import com.limaraya.raya.feature.viewer.ViewerScreen
import com.limaraya.raya.feature.viewer.canComparePhotos
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.MetadataCopiesDialog
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.RayaBottomBar
import com.limaraya.raya.ui.components.RayaNavigationRail
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.motionSpec
import com.limaraya.raya.ui.components.openAppSettings
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.ui.theme.RayaTheme

private data class TransferRequest(
    val items: List<MediaItem>,
    val originCollectionId: String?,
    val fromInbox: Boolean,
)

private sealed interface Route : NavKey {
    data object Home : Route
    data object Search : Route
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
        MotionMode.Ringan -> 120
        MotionMode.Penuh -> 220
    }
    // The viewer's shared image supplies its own motion; a second transform jitters on Back.
    if (toViewer || fromViewer || motion != MotionMode.Penuh) {
        return fadeIn(tween(duration)) togetherWith fadeOut(tween(duration))
    }
    val ease = CubicBezierEasing(0.20f, 0.72f, 0.18f, 1f)
    return (slideInHorizontally(tween(duration, easing = ease)) { if (pop) -it / 12 else it / 10 } +
        fadeIn(tween(duration, easing = ease)) +
        scaleIn(tween(duration, easing = ease), initialScale = .985f)).togetherWith(
        slideOutHorizontally(tween(duration, easing = ease)) { if (pop) it / 9 else -it / 12 } +
            fadeOut(tween(duration)),
    )
}

class MainActivity : ComponentActivity() {

    private var viewModelRef: RayaViewModel? = null
    private var pendingMedia by mutableStateOf<IncomingMedia?>(null)
    private var pendingQuickTab by mutableStateOf<RayaTab?>(null)

    private fun shortcutTab(intent: Intent?): RayaTab? = runCatching {
        quickTabDestination(intent?.action, intent?.getStringExtra(QUICK_TAB_EXTRA))
    }.getOrNull()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            pendingMedia = intent?.let(::incomingMedia)
            pendingQuickTab = shortcutTab(intent)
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
                    RayaApp(
                        vm, pendingMedia, pendingQuickTab,
                        onIncomingHandled = { request -> if (pendingMedia === request) pendingMedia = null },
                        onQuickTabHandled = { target -> if (pendingQuickTab == target) pendingQuickTab = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingMedia = incomingMedia(intent)
        pendingQuickTab = shortcutTab(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Video yang sedang diputar lanjut sebagai PiP saat keluar app.
        if (viewModelRef?.prefs?.value?.settings?.let { !it.autoPip || it.appLock } != false) return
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

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun mediaAccess(context: Context): MediaAccess = resolveMediaAccess(
    apiLevel = Build.VERSION.SDK_INT,
    legacyStorage = context.hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE),
    photos = context.hasPermission(Manifest.permission.READ_MEDIA_IMAGES),
    videos = context.hasPermission(Manifest.permission.READ_MEDIA_VIDEO),
    selected = Build.VERSION.SDK_INT >= 34 &&
        context.hasPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
)


@Composable
private fun RayaApp(
    vm: RayaViewModel,
    incoming: IncomingMedia?,
    quickTab: RayaTab?,
    onIncomingHandled: (IncomingMedia) -> Unit,
    onQuickTabHandled: (RayaTab) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var access by remember { mutableStateOf(mediaAccess(context)) }
    var refreshTick by remember { mutableStateOf(0) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(RayaTab.Timeline) }
    val backStack = remember { mutableStateListOf<Route>(Route.Home) }
    var pendingVaultAlbum by remember { mutableStateOf<VaultAlbumImport?>(null) }
    var reviewingMediaScope by remember { mutableStateOf(false) }
    var scopeReviewNotice by remember { mutableStateOf(false) }
    var navigationGeneration by remember { mutableStateOf(0) }

    fun refreshPermissionScope() {
        access = mediaAccess(context)
        // Limited access can change without changing the permission enum. Keep
        // the editor/viewer composed but covered until the current scope is
        // checked; do not disturb an explicit incoming URI grant.
        reviewingMediaScope = access == MediaAccess.Limited
        refreshTick++
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshPermissionScope()
    }

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionScope()
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(access, refreshTick) {
        if (reviewingMediaScope) {
            val snapshot = vm.viewerItems
            val reviewViewer = Route.Viewer in backStack || Route.Editor in backStack
            val oldKeys = if (reviewViewer) snapshot.asSequence().filter { it.id >= 0 }.map { it.key }.toSet() else emptySet()
            val library = try {
                MediaRepository.loadLibrary(context)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                MediaRepository.Library(emptyList(), emptyList())
            }
            val allowedKeys = withContext(Dispatchers.Default) {
                val keys = library.items.mapTo(HashSet()) { it.key }
                library.trashed.mapTo(keys) { it.key }
                keys
            }
            // Publish the fresh allowed library before uncovering the screen.
            // A new explicit incoming grant can replace the old viewer while
            // this provider query runs; never discard that unrelated request.
            vm.acceptReviewedScope(library, allowedKeys)
            if (vm.viewerItems === snapshot && !oldKeys.all { it in allowedKeys }) {
                // Do not animate old, newly inaccessible media out. Dispose
                // the navigation composition, keep any persisted edit draft.
                backStack.clear()
                backStack.add(Route.Home)
                navigationGeneration++
                vm.clearRevokedViewer()
                scopeReviewNotice = true
            }
            reviewingMediaScope = false
            return@LaunchedEffect
        }
        if (access != MediaAccess.None) {
            // The system can deliver a permission result and resume together.
            delay(100)
            vm.reload()
        }
    }

    val prefs by vm.prefs.collectAsState()
    val storedPrefs by remember(context) { PrefsStore(context.applicationContext).prefs }
        .collectAsState(initial = null)
    val lockSettings = storedPrefs?.settings
    val launchChannel = lockSettings?.updateChannel
    var updateInfo by remember(launchChannel) { mutableStateOf<ReleaseInfo?>(null) }
    LaunchedEffect(launchChannel) {
        val channel = launchChannel ?: return@LaunchedEffect
        updateInfo = Updater.requiredRelease(context, channel)
        // Cold-launch check only. No mid-edit interrupt after returning from the picker or installer.
        when (val result = Updater.checkStatus(context, channel)) {
            is com.limaraya.raya.data.UpdateCheck.Available -> {
                if (Updater.rememberRequired(context, channel, result.release)) updateInfo = result.release
                else if (updateInfo?.apkName != result.release.apkName) {
                    Updater.clearRequired(context)
                    updateInfo = null
                }
            }
            com.limaraya.raya.data.UpdateCheck.UpToDate, com.limaraya.raya.data.UpdateCheck.NoRelease,
            com.limaraya.raya.data.UpdateCheck.NoApk -> {
                Updater.clearRequired(context)
                updateInfo = null
            }
            else -> Unit // A fresh offline launch is never blocked.
        }
    }
    var unlocked by remember { mutableStateOf(false) }
    var lastPauseAt by remember { mutableStateOf(0L) }
    DisposableEffect(activity, lockSettings?.blockScreenshotApp, lockSettings?.appLock) {
        if (lockSettings == null || lockSettings.blockScreenshotApp || lockSettings.appLock) {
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
    val latestLockSettings by rememberUpdatedState(lockSettings)
    DisposableEffect(activity) {
        val lockObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    lastPauseAt = android.os.SystemClock.elapsedRealtime()
                    if (latestLockSettings?.appLock == true && latestLockSettings?.autoLockMinutes == 0) unlocked = false
                }
                Lifecycle.Event.ON_RESUME -> {
                    val timeoutMinutes = latestLockSettings?.autoLockMinutes ?: 0
                    val timeoutMs = if (timeoutMinutes == -1) 30_000L else timeoutMinutes * 60_000L
                    if (latestLockSettings?.appLock == true && lastPauseAt > 0 &&
                        android.os.SystemClock.elapsedRealtime() - lastPauseAt >= timeoutMs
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
    if (lockSettings == null) return
    if (lockSettings.appLock && !unlocked &&
        (lockSettings.galleryLockMethod != GalleryLockMethod.LegacyVaultPin || AppLock.hasPin(context))
    ) {
        AppLockScreen(lockSettings.galleryLockMethod, onUnlocked = { unlocked = true })
        return
    }

    val requiredUpdate = updateInfo
    if (requiredUpdate != null && backStack.lastOrNull() == Route.Home && incoming == null) {
        UpdateDialog(
            requiredUpdate, required = true,
            onDismiss = { activity.finish() },
        )
        return
    }

    fun openViewer(list: List<MediaItem>, item: MediaItem) {
        vm.clearSelection()
        vm.openViewer(list, item)
        backStack.add(Route.Viewer)
    }

    var received by remember { mutableStateOf<List<MediaItem>?>(null) }
    var receivedFailed by remember { mutableStateOf(0) }
    var receivedMessage by remember { mutableStateOf<String?>(null) }
    var savingReceived by remember { mutableStateOf(false) }
    val incomingScope = rememberCoroutineScope()
    LaunchedEffect(incoming) {
        val request = incoming ?: return@LaunchedEffect
        val files = request.resolve(context)
        received = null
        receivedFailed = (request.uris.size - files.size).coerceAtLeast(0)
        if (files.isEmpty()) {
            receivedMessage = t("Raya couldn't read the shared media.", "Raya tidak bisa membaca media kiriman ini.")
        } else if (request.isShare) {
            received = files
        } else {
            openViewer(files.take(1), files.first())
        }
        onIncomingHandled(request)
    }
    received?.let { files ->
        fun showReceived(edit: Boolean) {
            received = null
            openViewer(files, files.first())
            if (edit) {
                vm.openEditor(files.first())
                backStack.add(Route.Editor)
            }
        }
        AlertDialog(
            onDismissRequest = { if (!savingReceived) received = null },
            title = { Text(t("Open in Raya", "Buka di Raya")) },
            text = {
                val count = files.size
                Text(
                    t("$count files. Nothing is saved unless you choose Save copy.",
                        "$count file. Tidak ada yang disimpan kecuali kamu memilih Simpan salinan.") +
                        if (receivedFailed > 0) t(" Some files couldn't be read.", " Sebagian file tidak bisa dibaca.") else "",
                )
            },
            confirmButton = {
                TextButton(enabled = !savingReceived, onClick = { showReceived(false) }) { Text(t("View", "Lihat")) }
            },
            dismissButton = {
                Row {
                    if (files.size == 1 && !files.first().isVideo) {
                        TextButton(enabled = !savingReceived, onClick = { showReceived(true) }) { Text(t("Edit", "Edit")) }
                    }
                    TextButton(enabled = !savingReceived, onClick = {
                        savingReceived = true
                        incomingScope.launch {
                            try {
                                val count = saveIncomingCopies(context, files)
                                received = null
                                if (count > 0 && access != MediaAccess.None) vm.reload()
                                receivedMessage = t("$count of ${files.size} copies saved.", "$count dari ${files.size} salinan disimpan.")
                            } finally {
                                savingReceived = false
                            }
                        }
                    }) { Text(if (savingReceived) t("Saving…", "Menyimpan…") else t("Save copy", "Simpan salinan")) }
                }
            },
        )
    }
    receivedMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { receivedMessage = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { receivedMessage = null }) { Text(t("OK", "Oke")) } },
        )
    }

    // A revoked library permission must not leave an existing MediaStore
    // viewer accessible. An explicitly received URI is a separate grant.
    val externalViewer = (Route.Viewer in backStack || Route.Editor in backStack) &&
        vm.viewerItems.isNotEmpty() && vm.viewerItems.all { it.id < 0 }
    if (access == MediaAccess.None && !externalViewer) {
        PermissionScreen(
            askedOnce = askedOnce,
            onRequest = {
                askedOnce = true
                permissionLauncher.launch(requiredPermissions())
            },
            onOpenSettings = { openAppSettings(context) },
        )
        return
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
        if (leaving == Route.Vault) pendingVaultAlbum = null
        if (leaving == Route.Viewer) {
            // Grid asal scroll ke item yang terakhir dibuka di viewer
            // sebelum morph kembali (akar glitch back sesudah swipe).
            // Hanya rute grid yang mengonsumsi; rute lain fade saja.
            vm.pendingReturnKey = when (below) {
                Route.Home, is Route.AlbumDetail,
                Route.Favorites, Route.Archive, Route.Search -> vm.viewerCurrentKey
                else -> null
            }
        }
        backStack.removeAt(backStack.lastIndex)
    }

    val allItems by vm.items.collectAsState()
    val scopeRevision = remember(allItems, prefs.hiddenBuckets, prefs.archived) { Any() }
    val scopedMedia by produceState<Pair<Any, Pair<List<MediaItem>, List<MediaItem>>>?>(null, scopeRevision) {
        value = withContext(Dispatchers.Default) {
            scopeRevision to allItems.visibleLibrary(prefs.hiddenBuckets, emptySet()).partition { it.key !in prefs.archived }
        }
    }
    // Do not render an obsolete library scope during a settings or media change.
    val currentMedia = scopedMedia?.takeIf { it.first === scopeRevision }?.second
    val visibleItems = currentMedia?.first.orEmpty()
    val archivedItems = currentMedia?.second.orEmpty()
    val manageMediaAccess = {
        if (Build.VERSION.SDK_INT >= 34) permissionLauncher.launch(requiredPermissions())
        else openAppSettings(context)
    }
    var metadataSelection by remember { mutableStateOf<List<MediaItem>?>(null) }
    fun openMetadataCopies(items: List<MediaItem>) {
        val current = items.filterNot(MediaItem::trashed)
        if (current.any { !it.isVideo && !it.isGif }) metadataSelection = current
    }
    var compareItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var batchTagItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var batchFileItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var transferSelection by remember { mutableStateOf<TransferRequest?>(null) }

    fun openTransfer(selection: List<MediaItem>, originCollectionId: String? = null, fromInbox: Boolean = false) {
        val safe = selection.asSequence().filterNot(MediaItem::trashed).distinctBy(MediaItem::key).toList()
        if (safe.isNotEmpty()) transferSelection = TransferRequest(safe, originCollectionId, fromInbox)
    }

    fun selectionActions(state: SelectionBarState?, chosen: Set<String>): SelectionBarState? {
        if (state == null || chosen.isEmpty() || state.count != chosen.size) return null
        fun selectionAtTap(): List<MediaItem> {
            if (vm.selected.value != chosen) return emptyList()
            val current = state.currentItems?.invoke() ?: vm.selectedItems(allItems)
            return current.takeIf { items -> items.mapTo(hashSetOf(), MediaItem::key) == chosen }.orEmpty()
        }
        val extra = buildList {
            if (chosen.size in 2..4) {
                val snapshot = allItems.filter { it.key in chosen }
                if (canComparePhotos(snapshot)) {
                    add(SelectionAction(
                        SelectionActionId.Bandingkan,
                        R.drawable.ic_photo_album,
                        t("Compare photos", "Bandingkan foto"),
                    ) {
                        val current = selectionAtTap()
                        if (canComparePhotos(current)) compareItems = current
                    })
                }
            }
            if (allItems.any { it.key in chosen && !it.trashed }) {
                add(SelectionAction(
                    SelectionActionId.Tags,
                    R.drawable.ic_raya_pencil_simple_light,
                    t("Tag photos", "Beri tag"),
                ) {
                    val current = selectionAtTap().filterNot(MediaItem::trashed)
                    if (current.isNotEmpty()) batchTagItems = current
                })
                add(SelectionAction(
                    SelectionActionId.BatchFileEdit, R.drawable.ic_native_edit,
                    t("Batch file edits", "Edit file sekaligus"),
                ) {
                    val current = selectionAtTap().filterNot(MediaItem::trashed)
                    if (current.isNotEmpty()) batchFileItems = current
                })
            }
            add(SelectionAction(
                SelectionActionId.PindahSalin,
                R.drawable.ic_native_move,
                t("Move or save", "Pindah atau simpan"),
            ) { openTransfer(selectionAtTap()) })
            if (allItems.any { it.key in chosen && !it.isVideo && !it.isGif && !it.trashed }) {
                add(SelectionAction(
                    SelectionActionId.BersihkanMetadata,
                    R.drawable.ic_shield,
                    t("Remove metadata", "Bersihkan metadata"),
                ) { openMetadataCopies(selectionAtTap()) })
            }
        }
        return state.copy(actions = state.actions + extra)
    }
    val libraryLoading by vm.loading.collectAsState()
    val motion = LocalMotionMode.current
    val hasTransientPanel = received != null || receivedMessage != null || metadataSelection != null ||
        compareItems != null || batchTagItems != null || batchFileItems != null || transferSelection != null
    val atHome = backStack.lastOrNull() == Route.Home
    val selectedNow by vm.selected.collectAsState()
    // Shortcut is an ordinary Home-tab request, never an authorization. Do not
    // close an editor, Vault, or a confirmation to satisfy an external intent.
    // If a task is active the request is consumed only when Home is safe again.
    LaunchedEffect(quickTab, atHome, hasTransientPanel, selectedNow.isEmpty(), reviewingMediaScope, incoming) {
        if (quickTab != null && atHome && !hasTransientPanel && selectedNow.isEmpty() &&
            !reviewingMediaScope && incoming == null && access != MediaAccess.None) {
            tab = quickTab
            onQuickTabHandled(quickTab)
        }
    }
    // Dispose any potentially stale preview synchronously during permission
    // review, not just after a LaunchedEffect. Match the source revision as
    // well as its key, so overwritten media cannot reuse old approvals.
    val hasSourcePanel = compareItems != null || batchTagItems != null || batchFileItems != null || metadataSelection != null || transferSelection != null
    val currentByKey = remember(allItems, hasSourcePanel) {
        if (hasSourcePanel) allItems.associateBy(MediaItem::key) else emptyMap()
    }
    fun valid(items: List<MediaItem>?): Boolean = items == null || items.all { item ->
        item.id < 0 || currentByKey[item.key] == item
    }
    fun present(items: List<MediaItem>?) = items == null || items.all { it.key in currentByKey }
    val showSourcePanels = !reviewingMediaScope
    LaunchedEffect(allItems, reviewingMediaScope, compareItems, batchTagItems, batchFileItems, metadataSelection, transferSelection) {
        if (!reviewingMediaScope) {
            if (!valid(compareItems)) compareItems = null
            if (!valid(batchTagItems)) batchTagItems = null
            if (!present(batchFileItems)) batchFileItems = null
            if (!valid(metadataSelection)) metadataSelection = null
            if (!valid(transferSelection?.items)) transferSelection = null
        }
    }
    // Keep an exact Android date-write authorization alive while the limited
    // permission scope is checked; the dialog itself is hidden during review.
    // Its callback waits for the fresh scope and revalidates each provider row.
    batchFileItems?.takeIf { reviewingMediaScope || present(it) }?.let { items ->
        CompositionLocalProvider(LocalMediaScopeReview provides reviewingMediaScope) {
            BatchFileEditDialog(vm, items, onDismiss = { batchFileItems = null }, onApplied = {
                batchFileItems = null
                vm.clearSelection()
            })
        }
    }
    if (showSourcePanels) {
        batchTagItems?.takeIf { valid(it) }?.let { items ->
            BatchTagDialog(vm, items, onDismiss = { batchTagItems = null }, onApplied = {
                batchTagItems = null
                vm.clearSelection()
            })
        }
        metadataSelection?.takeIf { valid(it) }?.let { items ->
            MetadataCopiesDialog(items, prefs.settings, onDismiss = { metadataSelection = null }, onSaved = vm::reload)
        }
        compareItems?.takeIf { valid(it) }?.let { snapshot ->
            ComparePhotosDialog(
                items = snapshot,
                isFavorite = { it.key in prefs.favorites },
                onToggleFavorite = vm::toggleFavorite,
                onDismiss = { compareItems = null },
            )
        }
        transferSelection?.takeIf { valid(it.items) }?.let { (files, origin, fromInbox) ->
            SelectionTransferDialog(
                items = files,
                libraryItems = visibleItems,
                originCollectionId = origin,
                preferCollections = fromInbox,
                fromInbox = fromInbox,
                onDismiss = { transferSelection = null },
                onCompleted = { vm.reload() },
            )
        }
    }
    if (reviewingMediaScope) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false, dismissOnClickOutside = false,
                usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
            ),
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text(t("Checking media access…", "Memeriksa akses media…"), Modifier.padding(top = 16.dp))
                    }
                }
            }
        }
    }
    if (scopeReviewNotice) {
        AlertDialog(
            onDismissRequest = { scopeReviewNotice = false },
            title = { Text(t("Media access changed", "Akses media berubah")) },
            text = { Text(t("Some items are no longer available. Your original files and saved edits are unchanged.",
                "Sebagian media tidak lagi tersedia. File asli dan edit yang tersimpan tidak berubah.")) },
            confirmButton = { TextButton(onClick = { scopeReviewNotice = false }) { Text(t("OK", "Oke")) } },
        )
    }
    CompositionLocalProvider(LocalMediaScopeReview provides reviewingMediaScope) {
    key(navigationGeneration) {
    SharedTransitionLayout {
        NavDisplay(
            backStack = backStack,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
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
                    // Keep the mounted selection state, including its action scope, not just its count.
                    var selectionState by remember {
                        mutableStateOf<SelectionBarState?>(null)
                    }
                    val onSelectionChange: (SelectionBarState?) -> Unit =
                        remember {
                            { next ->
                                if (next != selectionState) selectionState = next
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
                    // Transisi antar menu: fade-through + geser shared-axis
                    // searah urutan tab, tanpa mengkomposisi dua grid.
                    val window = LocalConfiguration.current
                    val useRail = com.limaraya.raya.data.usesGalleryRail(window.screenWidthDp, window.screenHeightDp)
                    val switchTab: (RayaTab) -> Unit = { next ->
                        if (next != tab) {
                            vm.clearSelection()
                            selectionState = null
                            tab = next
                        }
                    }
                    val tabState = rememberSaveableStateHolder()
                    var collectionPickerVisible by remember { mutableStateOf(false) }
                    val hideTabNavigation = tab == RayaTab.Collections && collectionPickerVisible
                    var previousTab by remember { mutableStateOf(tab) }
                    val tabAlpha = remember { Animatable(1f) }
                    val tabOffset = remember { Animatable(0f) }
                    val tabTravel = with(LocalDensity.current) { 18.dp.toPx() }
                    LaunchedEffect(tab, motion) {
                        val changed = previousTab != tab
                        val direction = tabTransitionDirection(previousTab, tab, prefs.settings.bottomBarOrder)
                        previousTab = tab
                        if (changed && motion != MotionMode.Mati) {
                            tabAlpha.snapTo(if (motion == MotionMode.Penuh) 0.82f else 0.90f)
                            tabOffset.snapTo(if (motion == MotionMode.Penuh) direction * tabTravel else 0f)
                            launchTabAnimation(tabAlpha, tabOffset, motion)
                        } else {
                            // Cancellation can leave an animation mid-flight, especially
                            // when the motion preference changes while a tab is opening.
                            tabAlpha.snapTo(1f)
                            tabOffset.snapTo(0f)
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
                                .padding(start = if (useRail && !hideTabNavigation) com.limaraya.raya.data.GALLERY_RAIL_WIDTH_DP.dp else 0.dp)
                                .graphicsLayer {
                                    alpha = tabAlpha.value
                                    translationX = tabOffset.value
                                },
                        ) {
                            MediaScopeContent(
                                access == MediaAccess.Limited && vmSelected.isEmpty() && tab != RayaTab.Tools,
                                manageMediaAccess,
                            ) {
                                tabState.SaveableStateProvider(tab.storageId) {
                                when (tab) {
                                    RayaTab.Timeline -> TimelineScreen(
                                        vm = vm,
                                        onOpenViewer = ::openViewer,
                                        onOpenSearch = {
                                            vm.clearSelection()
                                            backStack.add(Route.Search)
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
                                        onAddAlbumToVault = { album ->
                                            val snapshot = album.items.filterNot { it.trashed }
                                            if (snapshot.isNotEmpty()) {
                                                vm.clearSelection()
                                                pendingVaultAlbum = VaultAlbumImport(album.name, snapshot.toList())
                                                backStack.add(Route.Vault)
                                            }
                                        },
                                    )
                                    RayaTab.Tools -> ToolsScreen(
                                        vm = vm,
                                        onOpenCollage = {
                                            vm.clearSelection()
                                            openCollage(emptyList())
                                        },
                                        visibleItems = visibleItems,
                                        onOpenCleanup = {
                                            vm.clearSelection()
                                            backStack.add(Route.Cleanup)
                                        },
                                    )
                                    RayaTab.Collections -> CollectionsScreen(
                                        vm = vm,
                                        visibleLibraryItems = visibleItems,
                                        partialMediaAccess = access != MediaAccess.Full,
                                        onOpenSlideshow = ::openSlideshow,
                                        onOpenSettings = { backStack.add(Route.Settings) },
                                        onOpenVault = {
                                            vm.clearSelection()
                                            backStack.add(Route.Vault)
                                        },
                                        onOpenFavorites = {
                                            vm.clearSelection()
                                            backStack.add(Route.Favorites)
                                        },
                                        onOpenTrash = {
                                            vm.clearSelection()
                                            backStack.add(Route.Trash)
                                        },
                                        onOpenArchive = {
                                            vm.clearSelection()
                                            backStack.add(Route.Archive)
                                        },
                                        onOpenMemories = {
                                            vm.clearSelection()
                                            backStack.add(Route.Memories)
                                        },
                                        onOpenViewer = ::openViewer,
                                        onTransfer = { selection, origin -> openTransfer(selection, origin) },
                                        onMetadataCopies = ::openMetadataCopies,
                                        onInboxOrganize = { batch -> openTransfer(batch, fromInbox = true) },
                                        onPickerVisibilityChanged = { collectionPickerVisible = it },
                                    )
                                }
                                }
                            }
                        }
                        if (useRail && !hideTabNavigation) RayaNavigationRail(
                            tab = tab, order = prefs.settings.bottomBarOrder, onTab = switchTab,
                            enabled = vmSelected.isEmpty(),
                            modifier = Modifier.align(Alignment.CenterStart),
                            showLabels = prefs.settings.bottomBarLabels,
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                        )
                        if (!hideTabNavigation && (!useRail || vmSelected.isNotEmpty())) RayaBottomBar(
                            tab = tab,
                            onTab = switchTab,
                            order = prefs.settings.bottomBarOrder,
                            onOrderChange = { order -> vm.updateSettings { it.copy(bottomBarOrder = order) } },
                            selection = if (vmSelected.isEmpty()) null else selectionActions(selectionState, vmSelected),
                            largeTargets = prefs.settings.largeTouchTargets,
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                            highContrast = prefs.settings.highContrast,
                            showLabels = prefs.settings.bottomBarLabels,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
                entry<Route.Search> {
                    val animatedScope = LocalNavAnimatedContentScope.current
                    val selection by vm.selected.collectAsState()
                    var registered by remember { mutableStateOf<SelectionBarState?>(null) }
                    Box(Modifier.fillMaxSize().statusBarsPadding()) {
                        Box(Modifier.fillMaxSize()) {
                            MediaScopeContent(access == MediaAccess.Limited && selection.isEmpty(), manageMediaAccess) {
                                SearchScreen(
                                    vm = vm,
                                    limitedAccess = access == MediaAccess.Limited,
                                    onManageAccess = manageMediaAccess,
                                    onBack = { pop() },
                                    onOpenViewer = ::openViewer,
                                    onSelectionChange = { next ->
                                        if (next != registered) registered = next
                                    },
                                    onSlideshow = ::openSlideshow,
                                    onCollage = ::openCollage,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = animatedScope,
                                )
                            }
                        }
                        RouteSelectionBar(
                            state = if (selection.isEmpty()) null else selectionActions(registered, selection),
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                            modifier = Modifier.align(Alignment.BottomCenter).imePadding(),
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
                            onTransfer = { openTransfer(it) },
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
                    val items = remember(visibleItems, prefs.favorites) {
                        visibleItems.filter { it.key in prefs.favorites }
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
                                R.drawable.ic_favorite, t("Remove favorite", "Lepas favorit"),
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
                    // Opening Archive explicitly shows its media, including items archived from hidden albums.
                    val items = remember(allItems, prefs.archived) {
                        allItems.filter { !it.trashed && it.key in prefs.archived }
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
                                R.drawable.ic_archive, t("Unarchive", "Keluarkan dari arsip"),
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
                        EditorScreen(vm = vm, smartEditorSuggestions = prefs.settings.smartEditorSuggestions, onBack = { pop() })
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
                            incomingAlbum = pendingVaultAlbum,
                            onIncomingAlbumHandled = { pendingVaultAlbum = null },
                            onBack = { pop() },
                            onChanged = { vm.reload() },
                            blockScreenshot = prefs.settings.blockScreenshotVault ||
                                prefs.settings.blockScreenshotApp,
                            keepSecureAfterExit = prefs.settings.blockScreenshotApp || prefs.settings.appLock,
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
                            items = visibleItems,
                            allowTrash = prefs.settings.deleteBehavior == DeleteBehavior.AndroidTrash,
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
                            items = visibleItems,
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
                            items = vm.collageItems.ifEmpty { visibleItems },
                            archivedItems = if (vm.collageItems.isEmpty()) archivedItems else emptyList(),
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
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            RayaWelcomeHeader()
            androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant)
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                    PermissionReason(
                        t("Photos & videos", "Foto & video"),
                        if (Build.VERSION.SDK_INT >= 34) {
                            t(
                                "Show everything or just the items you pick.",
                                "Tampilkan semua atau hanya yang kamu pilih.",
                            )
                        } else {
                            t("Show media from this device.", "Tampilkan media dari perangkat ini.")
                        },
                    )
                    PermissionReason(
                        t("Photo location · optional", "Lokasi foto · opsional"),
                        t("Read GPS saved in the photo, not your current location.",
                            "Baca GPS yang tersimpan di foto, bukan lokasi kamu sekarang."),
                    )
            }
            Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
                Text(t("Allow photo & video access", "Izinkan akses foto & video"))
            }
            if (askedOnce) {
                TextButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                    Text(t("Open app settings", "Buka pengaturan aplikasi"))
                }
            }
        }
    }
}

@Composable
private fun PermissionReason(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MediaScopeContent(limited: Boolean, onManage: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        if (limited) LimitedMediaNotice(onManage = onManage)
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun LimitedMediaNotice(onManage: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                t("Limited media access", "Akses media terbatas"),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            TextButton(onClick = onManage) { Text(t("Manage", "Atur akses")) }
        }
    }
}


@Composable
private fun AppLockScreen(method: GalleryLockMethod, onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val signal = remember { android.os.CancellationSignal() }
    DisposableEffect(signal) { onDispose { signal.cancel() } }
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
            when (method) {
                GalleryLockMethod.Device -> t("Use your device screen lock.", "Gunakan kunci layar perangkat.")
                GalleryLockMethod.RayaPin -> t("Enter your Raya PIN.", "Masukkan PIN Raya.")
                GalleryLockMethod.LegacyVaultPin -> t("Enter your existing Vault PIN to open Raya.", "Masukkan PIN Vault yang lama untuk membuka Raya.")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        if (method == GalleryLockMethod.Device) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = { authenticateGalleryDevice(context, signal, onUnlocked) { error = it.toString() } },
            ) { Text(t("Unlock", "Buka kunci")) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            return@Column
        }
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
                if (AppLock.verifyPin(context, pin, gallery = method == GalleryLockMethod.RayaPin)) {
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
