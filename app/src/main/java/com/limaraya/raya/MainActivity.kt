package com.limaraya.raya

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.limaraya.raya.ui.components.homeTabSwipe
import com.limaraya.raya.data.isRelatedMomentVisible
import com.limaraya.raya.data.photoPickerIdentity
import com.limaraya.raya.data.MediaFilter
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import com.limaraya.raya.ui.components.LocalRayaGlassUnoccluded
import com.limaraya.raya.ui.components.drawerOccludesGlass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation3.runtime.entryProvider
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import androidx.navigationevent.NavigationEventTransitionState
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.limaraya.raya.data.AppLock
import com.limaraya.raya.data.VaultStore
import com.limaraya.raya.data.ConsentJournal
import com.limaraya.raya.data.sweepRedactWorkspaces
import com.limaraya.raya.data.GalleryLockMethod
import com.limaraya.raya.data.authenticateGalleryDevice
import com.limaraya.raya.data.IncomingMedia
import com.limaraya.raya.data.incomingMedia
import com.limaraya.raya.data.hasIncomingReadGrant
import com.limaraya.raya.data.resolve
import com.limaraya.raya.data.saveIncomingCopies
import com.limaraya.raya.ui.components.RayaLauncherIcon
import com.limaraya.raya.ui.components.RayaWelcomeScreen
import com.limaraya.raya.ui.components.applyAvatar
import com.limaraya.raya.ui.components.applyThemeColor
import com.limaraya.raya.data.ProfileStore
import com.limaraya.raya.data.AvatarMode
import com.limaraya.raya.data.RayaPersona
import com.limaraya.raya.data.welcomeSuggestedAccent
import com.limaraya.raya.data.OnboardingStage
import com.limaraya.raya.data.OnboardingStore
import com.limaraya.raya.data.WelcomeGate
import com.limaraya.raya.data.welcomeGate
import com.limaraya.raya.data.RayaNotifications
import com.limaraya.raya.ui.components.UpdateDialog
import com.limaraya.raya.data.shouldAutoCheck
import com.limaraya.raya.data.Updater
import com.limaraya.raya.data.ReleaseInfo
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.t
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.data.MediaAccess
import com.limaraya.raya.data.gallerySnapshotRevoked
import com.limaraya.raya.data.localViewerRestoreWindow
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MediaRepository
import com.limaraya.raya.data.partitionGalleryScope
import com.limaraya.raya.data.resolveMediaAccess
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.QUICK_TAB_EXTRA
import com.limaraya.raya.data.QuickDestination
import com.limaraya.raya.data.quickDestination
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.Album
import com.limaraya.raya.feature.albums.AlbumDetailScreen
import com.limaraya.raya.feature.albums.AlbumsScreen
import com.limaraya.raya.feature.albums.TrashScreen
import com.limaraya.raya.feature.cleanup.CleanupScreen
import com.limaraya.raya.feature.collections.AutoCollections
import com.limaraya.raya.feature.collections.CollectionsScreen
import com.limaraya.raya.feature.collections.ProfileDrawerContent
import com.limaraya.raya.feature.collections.BatchTagDialog
import com.limaraya.raya.feature.collections.BatchFileEditDialog
import com.limaraya.raya.feature.collections.SelectionTransferDialog
import com.limaraya.raya.feature.editor.EditorMode
import com.limaraya.raya.feature.editor.EditorScreen
import com.limaraya.raya.feature.memories.CollageScreen
import com.limaraya.raya.feature.memories.StoryCreationHub
import com.limaraya.raya.feature.memories.MakerDraft
import com.limaraya.raya.feature.memories.exactMakerSources
import com.limaraya.raya.feature.memories.makerPickerCanRestore
import com.limaraya.raya.data.inVisibleLibrary
import com.limaraya.raya.feature.memories.SaveMemoryCollectionDialog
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
import com.limaraya.raya.feature.viewer.LocalRayaPictureInPicture
import com.limaraya.raya.feature.viewer.enterVideoPictureInPicture
import com.limaraya.raya.feature.viewer.canComparePhotos
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.MetadataCopiesDialog
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.rememberRayaDocumentPickerHost
import com.limaraya.raya.ui.components.RayaDocumentInterruptionNotice
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaReopenEffect
import com.limaraya.raya.feature.collections.BatchFileSession
import com.limaraya.raya.feature.collections.SelectionTransferSession
import com.limaraya.raya.ui.components.FavoriteUndoHost
import com.limaraya.raya.ui.components.RayaBottomBar
import com.limaraya.raya.ui.components.rayaTabEnter
import com.limaraya.raya.ui.components.RayaNavigationRail
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.openAppSettings
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.ui.components.GalleryMotion
import com.limaraya.raya.ui.components.GalleryOpenIntent
import com.limaraya.raya.ui.components.LocalGalleryOpenIntent
import com.limaraya.raya.ui.components.LocalGalleryPredictiveMotion
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.theme.RayaTheme

private data class TransferRequest(
    val items: List<MediaItem>,
    val originCollectionId: String?,
    val fromInbox: Boolean,
)

/** One pending system audio picker. Never saved across process death and never
 * holds a preview, bitmap, renderer, or URI grant beyond this activity. */
private data class PendingMakerAudio(
    val serial: Long,
    val expected: List<MediaItem>,
    val route: Route?,
    val tab: RayaTab,
    val navigationGeneration: Int,
    val draft: MakerDraft,
    val previousAudio: Uri?,
    val returned: Boolean = false,
    val selected: Uri? = null,
)

class MainActivity : ComponentActivity() {

    private var viewModelRef: RayaViewModel? = null
    @Volatile private var lockSettingsReady = false
    private var pendingMedia by mutableStateOf<IncomingMedia?>(null)
    private var pendingQuickTab by mutableStateOf<QuickDestination?>(null)
    private var pictureInPicture by mutableStateOf(false)

    private fun shortcutTab(intent: Intent?): QuickDestination? = runCatching {
        quickDestination(intent?.action, intent?.getStringExtra(QUICK_TAB_EXTRA))
    }.getOrNull()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        pictureInPicture = isInPictureInPictureMode
        // Hold the branded splash only until lock settings are known, so
        // cold start goes splash -> gallery/lock with no blank frame in
        // between. Capped: a slow DataStore must never trap the splash.
        val splashStart = android.os.SystemClock.elapsedRealtime()
        splashScreen.setKeepOnScreenCondition {
            !lockSettingsReady &&
                android.os.SystemClock.elapsedRealtime() - splashStart < 1_200
        }
        if (savedInstanceState == null) {
            pendingMedia = runCatching { intent?.let(::incomingMedia) }.getOrNull()
            pendingQuickTab = shortcutTab(intent)
        }
        enableEdgeToEdge()
        // Start the cold library query before first composition so it runs
        // in parallel with DataStore and Compose setup. A direct external
        // open keeps its existing deferral: no full scan competing with it.
        val vm = androidx.lifecycle.ViewModelProvider(this)[RayaViewModel::class.java]
        viewModelRef = vm
        if (pendingMedia == null && mediaAccess(this) == MediaAccess.Full) {
            vm.requestInitialLoad()
        }
        setContent {
            val prefs by vm.prefs.collectAsState()
            // Bahasa per-aplikasi dari Pengaturan sistem (Android 13+)
            // diadopsi, bukan diabaikan: satu sumber kebenaran.
            val systemLanguageMode = androidx.compose.runtime.remember {
                com.limaraya.raya.data.readPerAppLanguageMode(this@MainActivity)
            }
            androidx.compose.runtime.LaunchedEffect(systemLanguageMode, prefs.settings.language) {
                if (systemLanguageMode != null && systemLanguageMode != prefs.settings.language) {
                    vm.updateSettings { it.copy(language = systemLanguageMode) }
                }
            }
            SideEffect { I18n.mode = systemLanguageMode ?: prefs.settings.language }
            RayaTheme(themeMode = prefs.themeMode, accentMode = prefs.accentMode, settings = prefs.settings) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    CompositionLocalProvider(LocalRayaPictureInPicture provides pictureInPicture) {
                        RayaApp(
                            vm, pendingMedia, pendingQuickTab,
                            onIncomingHandled = { request -> if (pendingMedia === request) pendingMedia = null },
                            isIncomingCurrent = { request -> pendingMedia === request },
                            onQuickTabHandled = { target -> if (pendingQuickTab == target) pendingQuickTab = null },
                            onLockSettingsReady = { lockSettingsReady = true },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingMedia = runCatching { incomingMedia(intent) }.getOrNull()
        pendingQuickTab = shortcutTab(intent)
    }

    override fun onStart() {
        super.onStart()
        // Kembali ke depan membatalkan penerapan ikon yang belum jalan:
        // alias lama tetap hidup, antrean dicoba lagi saat keluar
        // berikutnya.
        RayaLauncherIcon.cancelScheduledApply()
    }

    override fun onStop() {
        super.onStop()
        // Ikon pilihan dijadwalkan bertahap sesudah aplikasi benar-benar
        // di latar, bukan diterapkan seketika di sini: menonaktifkan
        // alias yang menjalankan task mengeluarkan aplikasi di HyperOS,
        // dan mematikan alias root task yang masih hidup membuat
        // ketukan ikon berikutnya gagal sekali. Ganti konfigurasi bukan
        // meninggalkan aplikasi.
        runCatching {
            RayaLauncherIcon.scheduleApplyPending(this, isChangingConfigurations)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pictureInPicture = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Candidate belongs only to the currently playing, unobstructed video.
        val settings = viewModelRef?.prefs?.value?.settings ?: return
        if (!settings.autoPip || settings.appLock || settings.blockScreenshotApp) return
        val video = viewModelRef?.pipVideo ?: return
        enterVideoPictureInPicture(this, video.width, video.height)
    }

}


private fun requiredPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
    )
    else -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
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


@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun RayaApp(
    vm: RayaViewModel,
    incoming: IncomingMedia?,
    quickTab: QuickDestination?,
    onIncomingHandled: (IncomingMedia) -> Unit,
    isIncomingCurrent: (IncomingMedia) -> Boolean,
    onQuickTabHandled: (QuickDestination) -> Unit,
    onLockSettingsReady: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val pictureInPicture = LocalRayaPictureInPicture.current
    var access by remember { mutableStateOf(mediaAccess(context)) }
    var previousAccess by remember { mutableStateOf<MediaAccess?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    var askedOnce by rememberSaveable {
        mutableStateOf(OnboardingStore.flag(context, OnboardingStore.KEY_ASKED_MEDIA))
    }
    var welcomePersona by remember {
        mutableStateOf(
            RayaPersona.fromSlug(ProfileStore(context.applicationContext).loadPersonaSlug())
                ?: RayaPersona.Sarah)
    }
    var welcomeAvatarMode by remember {
        mutableStateOf(ProfileStore(context.applicationContext).loadAvatarMode())
    }
    // Warna welcome mengikuti saran avatar sampai pengguna memilih
    // warna sendiri; sesudah itu terkunci pilihan pengguna, termasuk
    // sesudah proses mati di tengah welcome.
    var welcomeColorChosen by rememberSaveable {
        mutableStateOf(OnboardingStore.flag(context, OnboardingStore.KEY_COLOR_CHOSEN))
    }
    var onboardingStage by remember {
        mutableStateOf(
            when {
                OnboardingStore.stage(context) != OnboardingStage.NotStarted ->
                    OnboardingStore.stage(context)
                incoming != null -> OnboardingStage.NotStarted
                access != MediaAccess.None -> {
                    OnboardingStore.setStage(context, OnboardingStage.Done)
                    OnboardingStage.Done
                }
                else -> {
                    OnboardingStore.setStage(context, OnboardingStage.Started)
                    OnboardingStage.Started
                }
            },
        )
    }
    var tab by rememberSaveable { mutableStateOf(RayaTab.Timeline) }
    var albumDetailId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Back stack + posisi viewer bertahan melewati process death lewat
    // saved state (bukan disk). Route transient dibuang saat restore.
    val backStack = rememberSaveable(
        saver = listSaver<SnapshotStateList<Route>, String>(
            save = { stack -> stack.map(::encodeRoute) },
            restore = { saved -> restorableBackStack(saved).toMutableStateList() },
        ),
    ) { mutableStateListOf<Route>(Route.Home) }
    var savedViewerKeys by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var savedViewerKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVaultAlbum by remember { mutableStateOf<VaultAlbumImport?>(null) }
    // Sel kolase yang dikirim ke editor mode CollageCell dan item
    // internal hasil editnya. Entri kolase tetap di bawah editor, jadi
    // kembali mendarat di kolase utuh lalu hasil mengganti selnya.
    // Hasil edit tidak pernah masuk MediaStore/album. Session-local.
    var collageEditSlot by remember { mutableStateOf<String?>(null) }
    var collageEditedItem by remember { mutableStateOf<MediaItem?>(null) }
    var collageEditedItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var editorFromCollage by remember { mutableStateOf(false) }
    var reviewingMediaScope by remember { mutableStateOf(access != MediaAccess.Full) }
    var scopeReviewNotice by remember { mutableStateOf(false) }
    var navigationGeneration by remember { mutableStateOf(0) }
    var viewerSessionEpoch by remember { mutableStateOf(0) }
    var slideshowStartsPaused by remember { mutableStateOf(false) }
    var directExternalOpen by remember { mutableStateOf(false) }
    val gridOpenIntent = remember { GalleryOpenIntent() }
    var viewerOrigin by remember { mutableStateOf<Route?>(null) }
    var viewerOriginTab by remember { mutableStateOf<RayaTab?>(null) }
    // Restore-anchor lifetime is separate from the short shared animation.
    var returnOrigin by remember { mutableStateOf<Route?>(null) }
    var returnOriginTab by remember { mutableStateOf<RayaTab?>(null) }
    var morphEpoch by remember { mutableStateOf(0) }
    // Native video surfaces cannot participate in shared transitions. Keep
    // their poster visible during the gesture, but DO NOT disable shared media.
    var viewerPredictivePreview by remember { mutableStateOf(false) }
    LaunchedEffect(activity) {
        activity.navigationEventDispatcher.transitionState
            .map { it is NavigationEventTransitionState.InProgress }
            .distinctUntilChanged()
            .collectLatest { inProgress ->
                if (inProgress && backStack.lastOrNull() == Route.Viewer) {
                    viewerPredictivePreview = true
                } else if (!inProgress && viewerPredictivePreview) {
                    val finishingEpoch = morphEpoch
                    delay(GalleryMotion.settleGuardMillis.toLong())
                    if (finishingEpoch == morphEpoch) viewerPredictivePreview = false
                }
            }
    }
    val morphScopeJob = rememberCoroutineScope()
    var deferredInitialGalleryReload by remember { mutableStateOf(false) }

    fun hasIncomingViewer(): Boolean = (Route.Viewer in backStack || Route.Editor in backStack) &&
        vm.viewerItems.isNotEmpty() && vm.viewerItems.all { it.id < 0 }

    // An incoming viewer may be above a now-revoked slideshow/collage/album.
    // Drop those older routes without disposing the still-authorized incoming
    // viewer/editor, so a new external grant or unsaved edit is not discarded.
    fun retireGalleryRoutes(keepIncomingViewer: Boolean) {
        if (keepIncomingViewer) {
            val viewerIndex = backStack.indexOfLast { it == Route.Viewer }
            for (i in viewerIndex - 1 downTo 1) backStack.removeAt(i)
        } else {
            backStack.clear()
            backStack.pushRoute(Route.Home)
            navigationGeneration++
        }
        pendingVaultAlbum = null
    }

    fun refreshPermissionScope() {
        access = mediaAccess(context)
        // Limited access can change without changing the permission enum. Keep
        // the editor/viewer composed but covered until the current scope is
        // checked; do not disturb an explicit incoming URI grant.
        reviewingMediaScope = access != MediaAccess.Full
        refreshTick++
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshPermissionScope()
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        refreshPermissionScope()
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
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
        // A cold, direct single-file open should not compete with a full
        // MediaStore scan. Only defer when there's no previously shown library
        // or private selection; warm access reviews still run normally.
        if (incoming?.isShare == false && backStack.size == 1 &&
            backStack.lastOrNull() == Route.Home && vm.items.value.isEmpty() &&
            vm.trashed.value.isEmpty() && vm.selected.value.isEmpty() && vm.viewerItems.isEmpty() &&
            vm.slideshowItems.isEmpty() && vm.collageItems.isEmpty()
        ) {
            deferredInitialGalleryReload = access != MediaAccess.None
            reviewingMediaScope = false
            return@LaunchedEffect
        }
        val previous = previousAccess
        previousAccess = access
        // An external content grant has a separate lifetime from READ_MEDIA_*.
        // If it has expired, dispose the viewer even if gallery access is unchanged.
        val external = vm.viewerItems.takeIf { it.isNotEmpty() && it.all { item -> item.id < 0 } }
        val externalCurrent = if (Route.Editor in backStack) vm.editorItem
            else external?.firstOrNull { it.key == vm.viewerCurrentKey } ?: external?.firstOrNull()
        if (external != null && Route.Viewer in backStack && externalCurrent != null &&
            !hasIncomingReadGrant(context, externalCurrent.uri)
        ) {
            backStack.clear()
            backStack.pushRoute(Route.Home)
            navigationGeneration++
            vm.clearRevokedViewer()
            scopeReviewNotice = true
        }
        if (access == MediaAccess.None) {
            // Full revocation must also retire old navigation/session snapshots.
            // Explicit incoming URI grants have an independent lifetime.
            val keepIncomingViewer = hasIncomingViewer()
            if (keepIncomingViewer || backStack.lastOrNull() != Route.Home) {
                retireGalleryRoutes(keepIncomingViewer)
                if (!keepIncomingViewer) scopeReviewNotice = true
            }
            vm.clearDeniedGallery(keepIncomingViewer)
            reviewingMediaScope = false
            return@LaunchedEffect
        }
        if (reviewingMediaScope) {
            val snapshot = vm.viewerItems
            val slideshowSnapshot = vm.slideshowItems
            val collageSnapshot = vm.collageItems
            val editorSnapshot = vm.editorItem
            val vaultAlbumSnapshot = pendingVaultAlbum
            var library = try {
                MediaRepository.loadLibrary(context)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                MediaRepository.Library(emptyList(), emptyList()).apply { loadFailed = true }
            }
            // Query gagal bukan library kosong yang otoritatif:
            // menerima itu mencabut sesi viewer/editor dan membatalkan
            // job padahal akses tidak berubah. Coba lagi, lalu
            // pertahankan keadaan lama apa adanya.
            var attempt = 0
            while (library.loadFailed && attempt < 2) {
                attempt++
                delay(500)
                library = try {
                    MediaRepository.loadLibrary(context)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    MediaRepository.Library(emptyList(), emptyList()).apply { loadFailed = true }
                }
            }
            if (library.loadFailed) {
                reviewingMediaScope = false
                return@LaunchedEffect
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
            fun galleryKey(item: MediaItem): String? = item.key.takeIf { item.id >= 0 }
            val viewerRevoked = (Route.Viewer in backStack || Route.Editor in backStack) &&
                gallerySnapshotRevoked(snapshot, vm.viewerItems, allowedKeys, ::galleryKey)
            val editorRevoked = Route.Editor in backStack && editorSnapshot != null &&
                vm.editorItem === editorSnapshot && galleryKey(editorSnapshot)?.let { it !in allowedKeys } == true
            val slideshowRevoked = Route.Slideshow in backStack &&
                gallerySnapshotRevoked(slideshowSnapshot, vm.slideshowItems, allowedKeys, ::galleryKey)
            val collageRevoked = Route.Collage in backStack &&
                gallerySnapshotRevoked(collageSnapshot, vm.collageItems, allowedKeys, ::galleryKey)
            val vaultAlbumRevoked = vaultAlbumSnapshot != null && pendingVaultAlbum === vaultAlbumSnapshot &&
                gallerySnapshotRevoked(vaultAlbumSnapshot.items, vaultAlbumSnapshot.items, allowedKeys, ::galleryKey)
            if (viewerRevoked || editorRevoked || slideshowRevoked || collageRevoked || vaultAlbumRevoked) {
                // Do not animate old, newly inaccessible media out. Dispose
                // the transient session, keep persisted edits and vault data.
                val keepIncomingViewer = hasIncomingViewer() && !viewerRevoked && !editorRevoked
                retireGalleryRoutes(keepIncomingViewer)
                vm.clearRevokedGallerySession(keepIncomingViewer)
                if (!keepIncomingViewer) scopeReviewNotice = true
            }
            reviewingMediaScope = false
            return@LaunchedEffect
        }
        if (access != MediaAccess.None) {
            // No artificial delay and no redundant scan: a hot resume with
            // unchanged full access is covered by the ContentObserver, and
            // the single-flight reload absorbs permission+resume bursts.
            when (com.limaraya.raya.data.startupLoadAction(previous, access, reviewingMediaScope)) {
                com.limaraya.raya.data.StartupLoadAction.Reload ->
                    if (previous == null) vm.requestInitialLoad() else vm.reload()
                else -> Unit
            }
        }
    }

    LaunchedEffect(incoming, backStack.lastOrNull(), deferredInitialGalleryReload) {
        if (deferredInitialGalleryReload && incoming == null && backStack.lastOrNull() == Route.Home) {
            deferredInitialGalleryReload = false
            refreshPermissionScope()
        }
    }

    val prefs by vm.prefs.collectAsState()
    // enableEdgeToEdge initially follows the DEVICE theme. Raya may use a
    // different theme (including AMOLED), so visible icon contrast belongs
    // to the active route and effective app theme, not the device defaults.
    val activeRoute = backStack.lastOrNull()
    val systemDark = isSystemInDarkTheme()
    val darkChrome = com.limaraya.raya.data.isDarkTheme(prefs.themeMode, systemDark) ||
        activeRoute == Route.Editor || (activeRoute == Route.Slideshow && vm.slideshowItems.isNotEmpty())
    LaunchedEffect(activity, activeRoute, darkChrome, refreshTick, pictureInPicture) {
        if (activeRoute != Route.Viewer && !pictureInPicture) {
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            controller.isAppearanceLightStatusBars = !darkChrome
            controller.isAppearanceLightNavigationBars = !darkChrome
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    val storedPrefs by vm.storedPrefs.collectAsState()
    val lockSettings = storedPrefs?.settings
    SideEffect { if (lockSettings != null) onLockSettingsReady() }
    LaunchedEffect(lockSettings?.resumeVideos) {
        if (lockSettings?.resumeVideos == false)
            com.limaraya.raya.data.VideoResumeStore.clear(context)
    }
    var updateInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    LaunchedEffect(lockSettings != null) {
        val settings = lockSettings ?: return@LaunchedEffect
        if (!settings.updateAutoCheck) return@LaunchedEffect
        delay(600)
        // Cek update tiap cold start tidak boleh menjatuhkan aplikasi.
        runCatching {
            if (!shouldAutoCheck(Updater.lastCheckMs(context), System.currentTimeMillis())) return@LaunchedEffect
            val result = Updater.checkStatus(context)
            if (result is com.limaraya.raya.data.UpdateCheck.Available) {
                if (settings.notifyUpdates) RayaNotifications.notifyUpdateAvailable(context, result.release)
                updateInfo = result.release
            }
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
    val lockingScope = rememberCoroutineScope()
    DisposableEffect(activity) {
        var lockTimer: Job? = null
        fun enforceLock() {
            val settings = latestLockSettings ?: return
            if (settings.appLock &&
                (settings.galleryLockMethod != GalleryLockMethod.LegacyVaultPin || AppLock.hasPin(context))) {
                unlocked = false
                vm.lockTransientWork()
            }
        }
        val lockObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    lastPauseAt = android.os.SystemClock.elapsedRealtime()
                    lockTimer?.cancel()
                    val settings = latestLockSettings
                    if (settings?.appLock == true) {
                        val timeout = if (settings.autoLockMinutes == -1) 30_000L else settings.autoLockMinutes * 60_000L
                        if (timeout <= 0L) enforceLock()
                        else lockTimer = lockingScope.launch {
                            delay(timeout)
                            enforceLock()
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    lockTimer?.cancel()
                    val timeoutMinutes = latestLockSettings?.autoLockMinutes ?: 0
                    val timeoutMs = if (timeoutMinutes == -1) 30_000L else timeoutMinutes * 60_000L
                    if (latestLockSettings?.appLock == true && lastPauseAt > 0 &&
                        android.os.SystemClock.elapsedRealtime() - lastPauseAt >= timeoutMs
                    ) {
                        enforceLock()
                    }
                }
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(lockObserver)
        onDispose { lockTimer?.cancel(); activity.lifecycle.removeObserver(lockObserver) }
    }
    // The system document picker can stop the activity and trigger an immediate
    // lock. Its result receiver and the small draft must survive *above* auth,
    // but the gallery/Maker itself must still be uncomposed while locked.
    var pendingMakerAudio by remember { mutableStateOf<PendingMakerAudio?>(null) }
    var makerAudioOrphan by remember { mutableStateOf(false) }
    var makerPickerInFlight by remember { mutableStateOf(false) }
    var makerPickerSerial by remember { mutableStateOf(0L) }
    val storyAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (!makerPickerInFlight && uri != null) {
            // Orphan result after process death: explicit notice below
            // auth instead of silently dropping the chosen audio.
            makerAudioOrphan = true
        }
        if (makerPickerInFlight) {
            makerPickerInFlight = false
            pendingMakerAudio?.let { request ->
                pendingMakerAudio = request.copy(returned = true, selected = uri)
            }
        }
    }
    val latestIncomingForMaker by rememberUpdatedState(incoming)
    fun makerOriginMatches(request: PendingMakerAudio): Boolean =
        request.route == backStack.lastOrNull() && request.tab == tab &&
            request.navigationGeneration == navigationGeneration && latestIncomingForMaker == null

    LaunchedEffect(activeRoute, tab, navigationGeneration, incoming) {
        if (pendingMakerAudio?.let(::makerOriginMatches) == false) pendingMakerAudio = null
    }
    val pendingAudioId = pendingMakerAudio?.serial
    val pendingAudioReturned = pendingMakerAudio?.returned == true
    // Do not time out while browsing the picker. Bound returned results waiting
    // for unlock separately (5 minutes, same as the document picker broker);
    // expiry is silent behind the authentication screen.
    LaunchedEffect(pendingAudioId, pendingAudioReturned) {
        if (pendingAudioId != null && pendingAudioReturned) {
            delay(300_000L)
            if (pendingMakerAudio?.serial == pendingAudioId) pendingMakerAudio = null
        }
    }

    val documentPicker = rememberRayaDocumentPickerHost(
        origin = { if (latestIncomingForMaker == null) "${backStack.lastOrNull()}|${tab}|${navigationGeneration}" else null },
        authorized = {
            val current = latestLockSettings
            current != null && (!current.appLock || unlocked ||
                (current.galleryLockMethod == GalleryLockMethod.LegacyVaultPin && !AppLock.hasPin(context)))
        },
    )
    if (lockSettings == null) return
    if (lockSettings.appLock && !unlocked &&
        (lockSettings.galleryLockMethod != GalleryLockMethod.LegacyVaultPin || AppLock.hasPin(context))
    ) {
        LaunchedEffect(vm) { vm.lockTransientWork() }
        AppLockScreen(lockSettings.galleryLockMethod, onUnlocked = { unlocked = true })
        return
    }

    // Pengelompokan Sumber AI otomatis di belakang layar.
    // Ditunda sesudah galeri termuat dan hanya sesudah gerbang kunci
    // lewat, agar tidak berebut jalur startup dan tidak jalan diam-diam
    // saat aplikasi terkunci. Progresnya di bilah notifikasi.
    LaunchedEffect(access) {
        if (access != MediaAccess.None) {
            delay(20_000)
            runCatching { AutoCollections.enqueueThrottled(context.applicationContext) }
        }
    }

    // Catat jendela snapshot + posisi viewer untuk restore process death.
    LaunchedEffect(backStack.lastOrNull(), vm.viewerCurrentKey) {
        if (backStack.lastOrNull() == Route.Viewer && vm.viewerItems.isNotEmpty()) {
            savedViewerKeys = localViewerRestoreWindow(
                vm.viewerItems, vm.viewerCurrentKey, MediaItem::key, MediaItem::id,
            )
            savedViewerKey = vm.viewerCurrentKey?.takeIf { it in savedViewerKeys }
        }
    }
    // Sesudah process death route Viewer bisa kembali sebelum snapshot-nya:
    // bangun ulang dari kunci tersimpan begitu library selesai dimuat.
    // Efek ini sesudah gerbang kunci, jadi tidak ada media ter-compose
    // sebelum autentikasi.
    val restoreLibraryLoading by vm.loading.collectAsState()
    val libraryItems by vm.items.collectAsState()
    LaunchedEffect(backStack.lastOrNull(), restoreLibraryLoading, libraryItems) {
        if (backStack.lastOrNull() == Route.Viewer && vm.viewerItems.isEmpty() &&
            !restoreLibraryLoading
        ) {
            if (!canRestoreViewerSession(savedViewerKeys, savedViewerKey) || !vm.restoreViewer(savedViewerKeys, savedViewerKey)) {
                backStack.removeAt(backStack.lastIndex)
                if (backStack.isEmpty()) backStack.pushRoute(Route.Home)
            }
        }
    }

    if (!pictureInPicture && backStack.lastOrNull() == Route.Home && incoming == null) {
        updateInfo?.let { UpdateDialog(it) { updateInfo = null } }
    }

    if (!pictureInPicture) RayaDocumentInterruptionNotice(documentPicker)

    // Below the lock gate only: settle a Vault delete-originals journal
    // left by a lost consent callback (process death) from MediaStore
    // truth. Cheap when no journal exists; never relaunches consent.
    LaunchedEffect(access) {
        val reconciled = withContext(Dispatchers.IO) {
            runCatching { VaultStore.reconcilePendingDeleteOriginals(context) }.getOrDefault(0)
        }
        if (reconciled != 0) {
            android.widget.Toast.makeText(context, t(
                if (reconciled > 0)
                    "Vault checked an earlier delete request and updated its labels."
                else
                    "An earlier Vault delete request couldn't be verified.",
                if (reconciled > 0)
                    "Brankas sudah memeriksa permintaan hapus sebelumnya dan memperbarui labelnya."
                else
                    "Permintaan hapus Brankas sebelumnya tidak bisa diverifikasi.",
            ), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    // Below the lock gate only: reconcile a broker-consent journal left by
    // process death mid-consent from MediaStore truth and report explicit
    // partial counts. Once per process; never replays consent.
    LaunchedEffect(access) {
        val result = withContext(Dispatchers.IO) { runCatching { ConsentJournal.reconcileAtStart(context) }.getOrNull() }
        if (result != null) {
            android.widget.Toast.makeText(context, t(
                "An earlier operation was interrupted: ${result.verifiedDone} of " +
                    "${result.entry.total} verified done, ${result.failedOrUnverified} " +
                    "failed or unverified, ${result.notAttempted} not attempted. " +
                    "It was not repeated automatically.",
                "Operasi sebelumnya terputus: ${result.verifiedDone} dari " +
                    "${result.entry.total} terverifikasi selesai, " +
                    "${result.failedOrUnverified} gagal atau belum terverifikasi, " +
                    "${result.notAttempted} belum diproses. " +
                    "Operasi tidak diulang otomatis.",
            ), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(makerAudioOrphan) {
        if (makerAudioOrphan) {
            makerAudioOrphan = false
            android.widget.Toast.makeText(context, t(
                "The audio choice didn't finish. Choose it again in the maker.",
                "Pilihan audio belum selesai. Pilih lagi di pembuat video.",
            ), android.widget.Toast.LENGTH_LONG).show()
        }
    }
    // Process death can orphan plaintext redact snapshots in private
    // cache; sweep them below auth unless a live draft session holds one.
    LaunchedEffect(Unit) {
        if (!documentPicker.hasSessionDraft("redact-tools") &&
            !documentPicker.hasSessionDraft("redact-quick")) {
            withContext(Dispatchers.IO) { runCatching { sweepRedactWorkspaces(context) } }
        }
    }

    fun openViewer(list: List<MediaItem>, item: MediaItem) {
        morphEpoch++
        viewerPredictivePreview = false
        returnOrigin = null
        returnOriginTab = null
        viewerOrigin = backStack.lastOrNull().takeIf {
            item.id >= 0 && it != Route.Viewer && gridOpenIntent.mediaKey == item.key
        }
        viewerOriginTab = tab
        vm.clearSelection()
        vm.openViewer(list, item)
        savedViewerKeys = localViewerRestoreWindow(
            vm.viewerItems, vm.viewerCurrentKey, MediaItem::key, MediaItem::id,
        )
        savedViewerKey = vm.viewerCurrentKey?.takeIf { it in savedViewerKeys }
        backStack.pushRoute(Route.Viewer)
    }

    // A new Open with request replaces a previous viewer route rather than
    // stacking two routes backed by the same mutable viewer snapshot.
    fun openIncomingViewer(list: List<MediaItem>, item: MediaItem, direct: Boolean = false) {
        directExternalOpen = direct
        val previousViewer = backStack.indexOfLast { it == Route.Viewer }
        if (previousViewer >= 0) {
            while (backStack.size > previousViewer) backStack.removeAt(backStack.lastIndex)
            if (backStack.isEmpty()) backStack.pushRoute(Route.Home)
            navigationGeneration++
            vm.clearRevokedViewer()
        }
        openViewer(list, item)
    }

    var received by remember { mutableStateOf<List<MediaItem>?>(null) }
    var deferredIncoming by remember { mutableStateOf<Pair<Boolean, List<MediaItem>>?>(null) }
    var receivedFailed by remember { mutableStateOf(0) }
    var receivedMessage by remember { mutableStateOf<String?>(null) }
    var savingReceived by remember { mutableStateOf(false) }
    val incomingScope = rememberCoroutineScope()
    fun handleIncomingFiles(isShare: Boolean, files: List<MediaItem>) {
        val first = files.firstOrNull()
        if (first == null || !isShare && !hasIncomingReadGrant(context, first.uri)) {
            receivedMessage = t("Raya couldn't read the media. Open it again from the source app.",
                "Raya tidak dapat membaca media. Buka kembali dari aplikasi asal.")
        } else if (isShare) {
            received = files
        } else {
            openIncomingViewer(listOf(first), first, direct = true)
        }
    }
    LaunchedEffect(incoming) {
        val request = incoming ?: return@LaunchedEffect
        received = null
        receivedMessage = null
        deferredIncoming = null
        val files = request.resolve(context)
        if (!isIncomingCurrent(request)) return@LaunchedEffect
        receivedFailed = (request.uris.size - files.size).coerceAtLeast(0)
        if (files.isEmpty()) {
            receivedMessage = t("Raya couldn't read the media. Check access or format.",
                "Raya tidak dapat membaca media. Periksa akses atau formatnya.")
        } else if (Route.Editor in backStack) {
            // Never discard an in-progress edit to satisfy an incoming request.
            // The existing editor's normal Save draft/Discard flow stays in charge.
            deferredIncoming = request.isShare to files
            receivedMessage = t("Finish your current edit first. Raya will open the new media when you leave the editor.",
                "Selesaikan edit saat ini dahulu. Raya akan membuka media baru saat kamu keluar dari editor.")
        } else {
            handleIncomingFiles(request.isShare, files)
        }
        onIncomingHandled(request)
    }
    LaunchedEffect(backStack.lastOrNull(), deferredIncoming, incoming) {
        if (incoming != null) return@LaunchedEffect
        val next = deferredIncoming ?: return@LaunchedEffect
        if (Route.Editor in backStack) return@LaunchedEffect
        deferredIncoming = null
        receivedMessage = null
        handleIncomingFiles(next.first, next.second)
    }
    // Keep the previous editing composition while a slow provider resolves.
    // For a cold Open with, this replaces a misleading broad-permission prompt.
    var showIncomingProgress by remember(incoming) { mutableStateOf(false) }
    LaunchedEffect(incoming) {
        if (incoming != null) {
            delay(150)
            if (isIncomingCurrent(incoming)) showIncomingProgress = true
        }
    }
    if (incoming != null && showIncomingProgress) {
        Dialog(onDismissRequest = { onIncomingHandled(incoming) }) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(t("Opening media…", "Membuka media…"), Modifier.padding(top = 12.dp))
                    TextButton(onClick = { onIncomingHandled(incoming) }) { Text(t("Cancel", "Batal")) }
                }
            }
        }
    }
    received?.let { files ->
        fun showReceived(edit: Boolean) {
            if (savingReceived) return
            savingReceived = true
            incomingScope.launch {
                try {
                    val readable = withContext(Dispatchers.IO) { files.filter { hasIncomingReadGrant(context, it.uri) } }
                    if (received !== files) return@launch
                    received = null
                    if (readable.isEmpty()) {
                        receivedMessage = t("Access expired. Open the media again from the source app.",
                            "Akses sudah berakhir. Buka kembali media dari aplikasi asal.")
                        return@launch
                    }
                    openIncomingViewer(readable, readable.first())
                    if (edit) {
                        vm.openEditor(readable.first())
                        backStack.pushRoute(Route.Editor)
                    }
                } finally { savingReceived = false }
            }
        }
        RayaAlertDialog(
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
                                if (received === files) received = null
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
        RayaAlertDialog(
            onDismissRequest = { receivedMessage = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { receivedMessage = null }) { Text(t("OK", "Oke")) } },
        )
    }

    // A revoked library permission must not leave an existing MediaStore
    // viewer accessible. An explicitly received URI is a separate grant.
    val externalViewer = (Route.Viewer in backStack || Route.Editor in backStack) &&
        vm.viewerItems.isNotEmpty() && vm.viewerItems.all { it.id < 0 }
    if (!pictureInPicture && access == MediaAccess.None && !externalViewer && scopeReviewNotice &&
        incoming == null && received == null && receivedMessage == null) {
        RayaAlertDialog(
            onDismissRequest = { scopeReviewNotice = false; if (directExternalOpen) activity.finish() },
            title = { Text(t("Media access changed", "Akses media berubah")) },
            text = {
                Text(if (directExternalOpen) t("The media is no longer available. Open it again from the source app.",
                    "Media tidak lagi tersedia. Buka kembali dari aplikasi asal.")
                else t("Gallery access was removed. Grant access again to browse your media. Your files are unchanged.",
                    "Akses galeri dicabut. Beri akses lagi untuk melihat media. Berkas tidak diubah."))
            },
            confirmButton = { TextButton(onClick = {
                scopeReviewNotice = false
                if (directExternalOpen) activity.finish()
            }) { Text(t("Close", "Tutup")) } },
        )
        return
    }
    if (access == MediaAccess.None && !externalViewer &&
        (incoming != null || received != null || receivedMessage != null)) {
        // Opening an explicitly granted file never needs full gallery permission.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(t("Open in Raya", "Buka di Raya"), style = MaterialTheme.typography.titleLarge)
        }
        return
    }
    val gate = welcomeGate(
        stage = onboardingStage,
        hasMediaAccess = access != MediaAccess.None,
        external = externalViewer || incoming != null ||
            received != null || receivedMessage != null,
    )
    if (gate == WelcomeGate.ShowWelcome || gate == WelcomeGate.ShowPermissionGate) {
        RayaWelcomeScreen(
            mediaGranted = access != MediaAccess.None,
            mediaLimited = access == MediaAccess.Limited,
            locationGranted = context.hasPermission(
                Manifest.permission.ACCESS_MEDIA_LOCATION),
            notificationGranted = RayaNotifications.granted(context),
            askedMediaOnce = askedOnce,
            revokedGate = gate == WelcomeGate.ShowPermissionGate,
            // Avatar default Sarah + warna tema tersimpan; keduanya
            // bebas diganti terpisah, warna mengikuti saran avatar
            // sampai pengguna memilih warna sendiri.
            persona = welcomePersona,
            avatarMode = welcomeAvatarMode,
            themeColor = prefs.accentMode,
            hapticsEnabled = prefs.settings.haptics,
            hapticIntensity = prefs.settings.hapticIntensity,
            onPersonaPreview = { picked ->
                welcomePersona = picked
                applyAvatar(context, picked)
                val suggested = welcomeSuggestedAccent(
                    picked, prefs.accentMode, welcomeColorChosen)
                if (suggested != prefs.accentMode) {
                    applyThemeColor(context, suggested, setAccent = { mode ->
                        vm.updatePrefs { it.setAccentMode(mode) }
                    }, applyIcon = false)
                }
            },
            onAvatarMode = { mode ->
                welcomeAvatarMode = mode
                ProfileStore(context.applicationContext).saveAvatarMode(mode)
            },
            onThemeColorPick = { accent ->
                welcomeColorChosen = true
                OnboardingStore.setFlag(context, OnboardingStore.KEY_COLOR_CHOSEN, true)
                applyThemeColor(context, accent, setAccent = { mode ->
                    vm.updatePrefs { it.setAccentMode(mode) }
                }, applyIcon = false)
            },
            onPersonaConfirm = {
                applyAvatar(context, welcomePersona)
                // Ikon mengikuti warna tema terpilih; diantrekan dan baru
                // diterapkan saat aplikasi ditinggalkan, jadi langkah izin
                // tidak pernah mengeluarkan aplikasi.
                applyThemeColor(context, prefs.accentMode, setAccent = { mode ->
                    vm.updatePrefs { it.setAccentMode(mode) }
                }, applyIcon = true)
            },
            onRequestMedia = {
                askedOnce = true
                OnboardingStore.setFlag(context, OnboardingStore.KEY_ASKED_MEDIA, true)
                permissionLauncher.launch(requiredPermissions())
            },
            onRequestLocation = {
                locationPermissionLauncher.launch(
                    Manifest.permission.ACCESS_MEDIA_LOCATION)
            },
            onRequestNotification = {
                if (Build.VERSION.SDK_INT >= 33) {
                    notificationPermissionLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onOpenSettings = { openAppSettings(context) },
            onStart = {
                OnboardingStore.setStage(context, OnboardingStage.Done)
                onboardingStage = OnboardingStage.Done
            },
        )
        return
    }

    fun openSlideshow(list: List<MediaItem>) {
        if (list.isEmpty()) return
        slideshowStartsPaused = false
        vm.setSlideshowItems(list)
        backStack.pushRoute(Route.Slideshow)
    }
    fun showSelected(list: List<MediaItem>) {
        if (list.isEmpty()) return
        openSlideshow(list)
        slideshowStartsPaused = true
    }

    fun openCollage(list: List<MediaItem>) {
        collageEditSlot = null
        collageEditedItem = null
        collageEditedItems = emptyList()
        vm.setCollageItems(list)
        backStack.pushRoute(Route.Collage)
    }

    fun pop() {
        if (backStack.size <= 1) return
        val leaving = backStack.last()
        val below = backStack[backStack.lastIndex - 1]
        if (leaving == Route.Viewer && directExternalOpen && access == MediaAccess.None && below == Route.Home) {
            // Returning from a direct file grant must not demand gallery access.
            vm.clearRevokedViewer()
            activity.finish()
            return
        }
        if (leaving == Route.Viewer) directExternalOpen = false
        if (leaving == Route.Vault) pendingVaultAlbum = null
        if (leaving == Route.Editor) {
            editorFromCollage = false
            if (collageEditedItem == null) collageEditSlot = null
        }
        if (leaving == Route.Viewer) {
            // Grid asal scroll ke item yang terakhir dibuka di viewer
            // sebelum morph kembali (akar glitch back sesudah swipe).
            // Hanya rute grid yang mengonsumsi; rute lain fade saja.
            vm.pendingReturnKey = when (below) {
                Route.Home, is Route.AlbumDetail,
                Route.Favorites, Route.Archive, Route.Search, Route.Trash -> vm.viewerCurrentKey
                    .takeIf { below == viewerOrigin && (below != Route.Home || viewerOriginTab == tab) }
                else -> null
            }
            returnOrigin = below.takeIf { vm.pendingReturnKey != null }
            returnOriginTab = tab.takeIf { returnOrigin == Route.Home }
            val closedEpoch = morphEpoch
            morphScopeJob.launch {
                // The source may not be visible (removed or filtered item).
                // Never retain the morph target on unrelated screens.
                delay(GalleryMotion.returnMorphRetireMillis.toLong())
                if (morphEpoch == closedEpoch && Route.Viewer !in backStack) {
                    viewerOrigin = null
                    viewerOriginTab = null
                }
            }
        }
        backStack.removeAt(backStack.lastIndex)
    }

    val allItems by vm.items.collectAsState()
    val restrictedScope = prefs.hiddenBuckets.isNotEmpty() || prefs.archived.isNotEmpty()
    // The repository's active list excludes Trash. Most users have no hidden
    // or archived items; reuse that authoritative snapshot immediately, with
    // no redundant copying, filtering, coroutine hop, or empty intermediate.
    val currentMedia = if (!restrictedScope) {
        allItems to emptyList()
    } else {
        val scopeRevision = remember(allItems, prefs.hiddenBuckets, prefs.archived) { Any() }
        val scopedMedia by produceState<Pair<Any, Pair<List<MediaItem>, List<MediaItem>>>?>(null, scopeRevision) {
            value = withContext(Dispatchers.Default) {
                scopeRevision to partitionGalleryScope(allItems, prefs.hiddenBuckets, prefs.archived)
            }
        }
        // Hidden/archived or revoked source changes must never reveal the old projection.
        scopedMedia?.takeIf { it.first === scopeRevision }?.second
    }
    val visibleItems = currentMedia?.first.orEmpty()
    val archivedItems = currentMedia?.second.orEmpty()
    var storyItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var storySoundtrack by remember { mutableStateOf<Uri?>(null) }
    var resumedMakerDraft by remember { mutableStateOf<MakerDraft?>(null) }
    var storySession by remember { mutableStateOf(0L) }
    val storySources = remember(storyItems, visibleItems, reviewingMediaScope) {
        storyItems?.takeUnless { reviewingMediaScope }?.let { group ->
            exactMakerSources(group, visibleItems.asSequence(), MediaItem::key)
        }.orEmpty()
    }
    val storyReady = !reviewingMediaScope && access != MediaAccess.None && storyItems != null &&
        storySources.isNotEmpty() && storySources.size == storyItems?.size
    val latestVisibleItems by rememberUpdatedState(visibleItems)
    val latestProjectionReady by rememberUpdatedState(currentMedia != null && !reviewingMediaScope)
    fun clearStory() {
        storyItems = null
        storySoundtrack = null
        resumedMakerDraft = null
    }

    LaunchedEffect(activeRoute, tab) { clearStory() }
    LaunchedEffect(reviewingMediaScope) {
        if (reviewingMediaScope) clearStory()
    }

    // This effect is *below* the lock gate. A picker return alone cannot restore
    // private UI. Wait for unlock/RESUMED and scope refresh, then independently
    // read the provider even on full access (same permission != same revisions).
    LaunchedEffect(pendingAudioId, pendingAudioReturned) {
        val request = pendingMakerAudio?.takeIf { it.returned } ?: return@LaunchedEffect
        if (!makerOriginMatches(request)) {
            pendingMakerAudio = null
            return@LaunchedEffect
        }
        var inaccessibleAudio = false
        val restored = try {
            withTimeoutOrNull(15_000L) {
                activity.lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
                withFrameNanos { }
                snapshotFlow { !reviewingMediaScope }.first { it }
                if (access == MediaAccess.None || !makerOriginMatches(request)) return@withTimeoutOrNull null
                val selectedRows = MediaRepository.loadActiveRows(context, request.expected.map { it.id })
                val currentPrefs = vm.prefs.value
                val fresh = withContext(Dispatchers.Default) {
                    exactMakerSources(request.expected, selectedRows.asSequence().filter { item ->
                        item.id >= 0 && inVisibleLibrary(item.key, item.bucketId, item.trashed,
                            currentPrefs.hiddenBuckets, currentPrefs.archived)
                    }, MediaItem::key)
                } ?: return@withTimeoutOrNull null
                // Wait for the displayed projection, not a stale retained media list.
                snapshotFlow { latestProjectionReady &&
                    exactMakerSources(fresh, latestVisibleItems.asSequence(), MediaItem::key) != null }.first { it }
                suspend fun readableAudio(uri: Uri?): Uri? {
                    if (uri == null) return null
                    if (uri.scheme != "content") return null
                    return uri.takeIf { withContext(Dispatchers.IO) {
                        runCatching { context.contentResolver.openInputStream(uri)?.use { it.read() >= 0 } == true }
                            .getOrDefault(false)
                    } }
                }
                val requestedAudio = request.selected
                val readable = readableAudio(requestedAudio ?: request.previousAudio)
                    ?: if (requestedAudio != null) readableAudio(request.previousAudio) else null
                inaccessibleAudio = (requestedAudio != null && readable != requestedAudio) ||
                    (requestedAudio == null && request.previousAudio != null && readable == null)
                // The source and route may change while opening the picked file.
                val now = vm.prefs.value
                if (!makerPickerCanRestore(request.serial, pendingMakerAudio?.serial,
                        makerOriginMatches(request), !reviewingMediaScope && access != MediaAccess.None &&
                            mediaAccess(context) != MediaAccess.None && latestProjectionReady) ||
                    exactMakerSources(fresh, latestVisibleItems.asSequence(), MediaItem::key) == null ||
                    fresh.any { !inVisibleLibrary(it.key, it.bucketId, it.trashed, now.hiddenBuckets, now.archived) })
                    return@withTimeoutOrNull null
                fresh to readable
            }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { null }
        if (pendingMakerAudio?.serial != request.serial) return@LaunchedEffect
        pendingMakerAudio = null
        if (restored != null) {
            clearStory()
            resumedMakerDraft = request.draft
            storySoundtrack = restored.second
            storyItems = restored.first
            storySession++
            if (inaccessibleAudio) android.widget.Toast.makeText(context,
                t("Could not open the selected audio.", "Audio pilihan tidak dapat dibuka."),
                android.widget.Toast.LENGTH_LONG).show()
        } else {
            android.widget.Toast.makeText(context, t("Media access changed or the request expired. Open the creation again.",
                "Akses media berubah atau permintaan kedaluwarsa. Buka kembali karya."),
                android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun createStory(rows: List<MediaItem>) {
        if (!reviewingMediaScope && rows.isNotEmpty() && !makerPickerInFlight && pendingMakerAudio == null) {
            clearStory()
            storyItems = rows.distinctBy { it.key }
            storySession++
        }
    }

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

    // Reopen waiting batch/transfer dialogs below auth after an unlock.
    RayaReopenEffect(documentPicker, "batch-file-date", batchFileItems != null) {
        documentPicker.peekSessionDraft<BatchFileSession>("batch-file-date")
            ?.let { batchFileItems = it.items }
    }
    RayaReopenEffect(documentPicker, "selection-transfer", transferSelection != null) {
        documentPicker.peekSessionDraft<SelectionTransferSession>("selection-transfer")
            ?.let { transferSelection = TransferRequest(it.items, it.originCollectionId, it.fromInbox) }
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
    val returnProjectionReady = !libraryLoading && !reviewingMediaScope && currentMedia != null
    // Only the original active destination (and Home tab) may consume its
    // one-shot anchor. Do not time it out while a library refresh or
    // hidden/archive projection is still in progress.
    LaunchedEffect(backStack.lastOrNull(), tab, vm.pendingReturnKey, returnOrigin,
        returnOriginTab, returnProjectionReady, morphEpoch) {
        val target = vm.pendingReturnKey
        if (target == null) {
            returnOrigin = null
            returnOriginTab = null
        } else if (backStack.lastOrNull() != returnOrigin ||
            (returnOrigin == Route.Home && returnOriginTab != tab)) {
            vm.pendingReturnKey = null
            returnOrigin = null
            returnOriginTab = null
        } else if (returnProjectionReady) {
            // A route can contain no mounted grid (e.g. a closed nested smart
            // album). Bound orphaned anchors once the source is authoritative,
            // not while the library is simply empty/pending.
            val epoch = morphEpoch
            delay(10_000)
            if (morphEpoch == epoch && vm.pendingReturnKey == target) vm.pendingReturnKey = null
        }
    }
    val motion = LocalMotionMode.current
    val motionRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    var quickPanel by remember { mutableStateOf<QuickDestination?>(null) }
    val appHasFocus = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val hasTransientPanel = quickPanel != null || received != null || receivedMessage != null || metadataSelection != null ||
        compareItems != null || batchTagItems != null || batchFileItems != null || transferSelection != null ||
        storyItems != null || pendingMakerAudio != null || makerPickerInFlight
    val atHome = backStack.lastOrNull() == Route.Home
    val selectedNow by vm.selected.collectAsState()
    // A shortcut conveys a public destination, never authority. This effect
    // runs below lock & permission gates. Defer while another task owns Home.
    LaunchedEffect(quickTab, atHome, hasTransientPanel, selectedNow.isEmpty(), reviewingMediaScope,
        incoming, access, appHasFocus, returnProjectionReady) {
        if (quickTab != null && atHome && appHasFocus && !hasTransientPanel && selectedNow.isEmpty() &&
            !reviewingMediaScope && incoming == null && access != MediaAccess.None &&
            (quickTab !in setOf(QuickDestination.Editor, QuickDestination.Redact) || returnProjectionReady)) {
            val targetTab = quickTab.tab
            if (targetTab != null) tab = targetTab else when (quickTab) {
                QuickDestination.Search -> tab = RayaTab.Search
                QuickDestination.Collage -> { tab = RayaTab.Tools; openCollage(emptyList()) }
                QuickDestination.Editor -> quickPanel = quickTab
                QuickDestination.Redact, QuickDestination.Compress -> {
                    tab = RayaTab.Tools
                    quickPanel = quickTab
                }
                else -> Unit
            }
            onQuickTabHandled(quickTab)
        }
    }
    // Never leave a quick picker bound to a different navigation/session.
    LaunchedEffect(atHome, incoming, navigationGeneration) {
        if (!atHome || incoming != null) quickPanel = null
    }
    RayaReopenEffect(documentPicker, "redact-quick", quickPanel != null) {
        if (atHome) quickPanel = QuickDestination.Redact
    }
    if (atHome && !reviewingMediaScope && access != MediaAccess.None && incoming == null) {
        CompositionLocalProvider(LocalRayaDocumentPicker provides documentPicker) {
        when (quickPanel) {
            QuickDestination.Editor -> com.limaraya.raya.ui.components.RayaPhotoPicker(
                photos = visibleItems.filterNot { it.isVideo || it.trashed }, existing = emptyList(),
                title = t("Edit photo", "Edit foto"), minimum = 1, maximum = 1,
                onDismiss = { quickPanel = null }, onApply = { choices ->
                    val chosen = choices.singleOrNull()
                    if (chosen != null && latestProjectionReady && mediaAccess(context) != MediaAccess.None &&
                        backStack.lastOrNull() == Route.Home && latestVisibleItems.any { it == chosen && !it.isVideo && !it.trashed }) {
                        quickPanel = null
                        vm.openEditor(chosen)
                        backStack.pushRoute(Route.Editor)
                    }
                },
            )
            QuickDestination.Redact -> com.limaraya.raya.feature.tools.RedactDialog(items = visibleItems, onDismiss = { quickPanel = null }, onSaved = { vm.reload() }, reopenOwner = "redact-quick")
            QuickDestination.Compress -> com.limaraya.raya.feature.tools.CompressMediaDialog(onDismiss = { quickPanel = null }, onSaved = { vm.reload() }, items = visibleItems, operations = vm.operations)
            else -> Unit
        }
        }
    }
    // Dispose any potentially stale preview synchronously during permission
    // review, not just after a LaunchedEffect. Match the source revision as
    // well as its key, so overwritten media cannot reuse old approvals.
    if (storyItems != null && !reviewingMediaScope) key(storySession) {
        StoryCreationHub(
            items = storySources,
            sourceReady = storyReady,
            soundtrack = storySoundtrack,
            resumeMaker = resumedMakerDraft,
            onChooseSoundtrack = { draft ->
                if (storyReady && pendingMakerAudio == null && !makerPickerInFlight && incoming == null) {
                    val request = PendingMakerAudio(++makerPickerSerial, storySources.toList(),
                        activeRoute, tab, navigationGeneration, draft, storySoundtrack)
                    pendingMakerAudio = request
                    makerPickerInFlight = true
                    try {
                        storyAudioPicker.launch(arrayOf("audio/*"))
                        // No actual Maker, preview, or player survives a lock.
                        // Recreate only after the refreshed exact-source proof.
                        clearStory()
                    } catch (_: Exception) {
                        pendingMakerAudio = null
                        makerPickerInFlight = false
                    }
                }
            },
            onClearSoundtrack = { storySoundtrack = null },
            onOpenSlideshow = { rows -> clearStory(); openSlideshow(rows) },
            onDismiss = ::clearStory,
            onSaved = { clearStory(); vm.reload() },
        )
    }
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
        CompositionLocalProvider(
            LocalMediaScopeReview provides reviewingMediaScope,
            LocalRayaDocumentPicker provides documentPicker,
        ) {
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
            CompositionLocalProvider(LocalRayaDocumentPicker provides documentPicker) {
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
    }
    if (reviewingMediaScope && !externalViewer && !pictureInPicture) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false, dismissOnClickOutside = false,
                usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
            ),
        ) {
            com.limaraya.raya.ui.components.RayaFullscreenDialogBars(MaterialTheme.colorScheme.background)
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text(t("Checking media access…", "Memeriksa akses media…"), Modifier.padding(top = 16.dp))
                    }
                }
            }
        }
    }
    if (scopeReviewNotice && !pictureInPicture) {
        RayaAlertDialog(
            onDismissRequest = { scopeReviewNotice = false },
            title = { Text(t("Media access changed", "Akses media berubah")) },
            text = { Text(t("Some items are no longer available. Your original files and saved edits are unchanged.",
                "Sebagian media tidak lagi tersedia. File asli dan edit yang tersimpan tidak berubah.")) },
            confirmButton = { TextButton(onClick = { scopeReviewNotice = false }) { Text(t("OK", "Oke")) } },
        )
    }
    Box(Modifier.fillMaxSize()) {
    CompositionLocalProvider(
        LocalMediaScopeReview provides (reviewingMediaScope && !externalViewer),
        LocalRayaDocumentPicker provides documentPicker,
        LocalGalleryOpenIntent provides gridOpenIntent,
        LocalGalleryPredictiveMotion provides viewerPredictivePreview,
    ) {
    key(navigationGeneration) {
        SharedTransitionLayout {
        val morphScope = this
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), remember { OpaqueRouteDecorator() }),
            onBack = { pop() },
            transitionSpec = { routeTransition(this, motion, rtl = motionRtl) },
            popTransitionSpec = { routeTransition(this, motion, popping = true, rtl = motionRtl) },
            predictivePopTransitionSpec = { swipeEdge ->
                predictiveRouteTransition(
                    motion, swipeEdge, initialState.rayaMotionRoute(),
                    targetState.rayaMotionRoute(),
                )
            },
            entryProvider = activeRouteProvider(backStack, morphScope, { route ->
                vm.viewerCurrentKey.takeIf {
                    motion == MotionMode.Penuh && !reviewingMediaScope &&
                        route == viewerOrigin && (route != Route.Home || viewerOriginTab == tab)
                }
            }, { route ->
                returnProjectionReady && (
                    route == returnOrigin && backStack.lastOrNull() == route &&
                        (route != Route.Home || returnOriginTab == tab) ||
                    viewerPredictivePreview && backStack.lastOrNull() == Route.Viewer &&
                        route == viewerOrigin && (route != Route.Home || viewerOriginTab == tab)
                )
            }, { route ->
                vm.viewerCurrentIndex.takeIf {
                    it >= 0 && (route == returnOrigin && vm.pendingReturnKey != null ||
                        viewerPredictivePreview && route == viewerOrigin)
                }
            }, { route ->
                vm.viewerCurrentKey.takeIf {
                    viewerPredictivePreview && backStack.lastOrNull() == Route.Viewer &&
                        !reviewingMediaScope && route == viewerOrigin &&
                        (route != Route.Home || viewerOriginTab == tab)
                }
            }, entryProvider {
                entry<Route.Home> {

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
                    val toolsBusy by vm.copyJobsBusy.collectAsState()
                    val drawerState = rememberDrawerState(DrawerValue.Closed)
                    var drawerWidthPx by remember { mutableIntStateOf(0) }
                    // A partial edge drag also obscures content even when both
                    // semantic drawer values still say Closed. Observe only the
                    // boolean boundary, not one recomposition per animation frame.
                    val drawerObscuresHome by remember(drawerState) {
                        derivedStateOf {
                            drawerOccludesGlass(drawerWidthPx, drawerState.currentOffset,
                                drawerState.currentValue == DrawerValue.Closed,
                                drawerState.targetValue == DrawerValue.Closed)
                        }
                    }
                    val drawerScope = rememberCoroutineScope()
                    val openProfileDrawer: () -> Unit = {
                        drawerScope.launch { drawerState.open() }
                    }
                    fun closeDrawerThen(action: () -> Unit) {
                        drawerScope.launch {
                            drawerState.close()
                            vm.clearSelection()
                            selectionState = null
                            action()
                        }
                    }
                    // Hierarki back di Home: marking dibatalkan dulu
                    // (contoh eksplisit Bobby — dulu swipe back saat
                    // marking malah keluar app), lalu tab bukan utama
                    // kembali ke Timeline, terakhir baru keluar.
                    BackHandler(
                        enabled = drawerState.isOpen || vmSelected.isNotEmpty() ||
                            tab != RayaTab.Timeline,
                    ) {
                        if (drawerState.isOpen) {
                            drawerScope.launch { drawerState.close() }
                        } else if (vmSelected.isNotEmpty()) {
                            vm.clearSelection()
                            selectionState = null
                        } else {
                            tab = RayaTab.Timeline
                        }
                    }
                    // Konten masuk beranimasi ringan; indikator pill meluncur spring.
                    val window = LocalConfiguration.current
                    val switchTab: (RayaTab) -> Unit = { next ->
                        if (next != tab) {
                            vm.clearSelection()
                            selectionState = null
                            tab = next
                        }
                    }
                    val tabState = rememberSaveableStateHolder()
                    var collectionPickerVisible by remember { mutableStateOf(false) }
                    var collectionRootVisible by remember { mutableStateOf(false) }
                    val hideTabNavigation = tab == RayaTab.Collections && collectionPickerVisible
                    val galleryStatusEdge = com.limaraya.raya.data.galleryUsesStatusUnderlay(tab, access)
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = atHome && !hasTransientPanel && !reviewingMediaScope &&
                            incoming == null && vmSelected.isEmpty() && !hideTabNavigation &&
                            (tab != RayaTab.Collections || collectionRootVisible),
                        drawerContent = {
                            ModalDrawerSheet(
                                Modifier.widthIn(max = 320.dp).onSizeChanged { drawerWidthPx = it.width }
                                    // Closed/off-route drawer is not an interactive
                                    // accessibility pane, even if Nav retains Home.
                                    .then(if (atHome && drawerObscuresHome) Modifier
                                        else Modifier.clearAndSetSemantics {}),
                                drawerShape = androidx.compose.foundation.shape.RoundedCornerShape(
                                    topEnd = Bloom.sheetRadius, bottomEnd = Bloom.sheetRadius),
                            ) {
                                ProfileDrawerContent(
                                    onOpenSettings = { closeDrawerThen { backStack.pushRoute(Route.Settings()) } },
                                    onOpenFavorites = { closeDrawerThen { backStack.pushRoute(Route.Favorites) } },
                                    onOpenVault = { closeDrawerThen { backStack.pushRoute(Route.Vault) } },
                                    onOpenArchive = { closeDrawerThen { backStack.pushRoute(Route.Archive) } },
                                    onOpenTrash = { closeDrawerThen { backStack.pushRoute(Route.Trash) } },
                                    onOpenMemories = { closeDrawerThen { backStack.pushRoute(Route.Memories) } },
                                    onOpenBackup = { closeDrawerThen { backStack.pushRoute(Route.Settings("perangkat-cadangan")) } },
                                    darkTheme = com.limaraya.raya.data.isDarkTheme(prefs.themeMode, systemDark),
                                    onToggleTheme = {
                                        vm.updatePrefs {
                                            it.setThemeMode(
                                                if (com.limaraya.raya.data.isDarkTheme(prefs.themeMode, systemDark)) com.limaraya.raya.data.ThemeMode.Terang
                                                else com.limaraya.raya.data.ThemeMode.Gelap,
                                            )
                                        }
                                    },
                                )
                            }
                        },
                    ) {
                    CompositionLocalProvider(LocalRayaGlassUnoccluded provides !drawerObscuresHome) {
                    BoxWithConstraints(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .then(if (galleryStatusEdge) Modifier else Modifier.statusBarsPadding()),
                    ) {
                        val useRail = com.limaraya.raya.data.usesGalleryRail(maxWidth.value.toInt(), maxHeight.value.toInt())
                        val galleryContentWidthDp = maxWidth.value.toInt() -
                            if (useRail) com.limaraya.raya.data.GALLERY_RAIL_WIDTH_DP else 0
                        val bottomDockVisible = (!useRail || vmSelected.isNotEmpty()) &&
                            drawerState.targetValue == DrawerValue.Closed
                        val railOnly = useRail && !hideTabNavigation && vmSelected.isEmpty()
                        val homeGlassEnabled = atHome && !useRail && !hideTabNavigation &&
                            !drawerObscuresHome &&
                            vmSelected.isEmpty() && !prefs.settings.highContrast
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(start = if (useRail && !hideTabNavigation) com.limaraya.raya.data.GALLERY_RAIL_WIDTH_DP.dp else 0.dp)
                                .then(if (railOnly) Modifier.navigationBarsPadding() else Modifier)
                                .homeTabSwipe(
                                    enabled = prefs.settings.swipeBetweenTabs && atHome && !hasTransientPanel && !reviewingMediaScope && incoming == null &&
                                        vmSelected.isEmpty() && !hideTabNavigation &&
                                        (tab != RayaTab.Collections || collectionRootVisible),
                                    tab = tab, order = prefs.settings.bottomBarOrder, onTab = switchTab,
                                ),
                        ) {
                            MediaScopeContent(
                                access == MediaAccess.Limited && vmSelected.isEmpty() && tab != RayaTab.Tools,
                                manageMediaAccess,
                            ) {
                                Box(
                                    Modifier.fillMaxSize().rayaTabEnter(
                                        tab = tab,
                                        order = prefs.settings.bottomBarOrder,
                                        motion = motion,
                                    ),
                                ) {
                                tabState.SaveableStateProvider(tab.storageId) {
                                when (tab) {
                                    RayaTab.Timeline -> TimelineScreen(
                                        vm = vm,
                                        bottomDockVisible = bottomDockVisible,
                                        statusUnderlay = galleryStatusEdge,
                                        onOpenViewer = ::openViewer,
                                        onOpenSearch = { switchTab(RayaTab.Search) },
                                        onOpenProfileDrawer = openProfileDrawer,
                                        onSelectionChange = onSelectionChange,
                                        onOpenMemories = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Memories)
                                        },
                                        onJumpToKey = { key ->
                                            returnOrigin = Route.Home
                                            returnOriginTab = RayaTab.Timeline
                                            vm.pendingReturnKey = key
                                        },
                                        onSlideshow = ::openSlideshow,
                                        onPresent = ::showSelected,
                                        onCollage = ::openCollage,
                                        sharedTransitionScope = null,
                                        animatedVisibilityScope = null,
                                    )
                                    RayaTab.Search -> SearchScreen(
                                        vm = vm,
                                        limitedAccess = access == MediaAccess.Limited,
                                        onManageAccess = manageMediaAccess,
                                        embedded = true,
                                        onOpenProfileDrawer = openProfileDrawer,
                                        bottomDockVisible = bottomDockVisible,
                                        onBack = { switchTab(RayaTab.Timeline) },
                                        onOpenViewer = ::openViewer,
                                        onSelectionChange = onSelectionChange,
                                        onSlideshow = ::openSlideshow,
                                        onCollage = ::openCollage,
                                        sharedTransitionScope = null,
                                        animatedVisibilityScope = null,
                                    )
                                    RayaTab.Album -> {
                                        val contentWidthDp = galleryContentWidthDp
                                        val addToVault: (Album) -> Unit = { album ->
                                            val snapshot = album.items.filterNot { it.trashed }
                                            if (snapshot.isNotEmpty()) {
                                                vm.clearSelection()
                                                pendingVaultAlbum = VaultAlbumImport(album.name, snapshot.toList())
                                                backStack.pushRoute(Route.Vault)
                                            }
                                        }
                                        if (contentWidthDp >= 840) {
                                            // M3 canonical list-detail on expanded:
                                            // album list stays visible beside detail.
                                            val (listWidthDp, _) =
                                                com.limaraya.raya.data.albumPaneWidthsDp(contentWidthDp)
                                            BackHandler(
                                                enabled = albumDetailId != null && vmSelected.isEmpty(),
                                            ) { albumDetailId = null }
                                            Row(Modifier.fillMaxSize()) {
                                                Box(Modifier.width(listWidthDp.dp).fillMaxHeight()) {
                                                    AlbumsScreen(
                                                        vm = vm,
                                                        bottomDockVisible = bottomDockVisible,
                                                        statusUnderlay = galleryStatusEdge,
                                                        onOpenAlbum = { bucketId ->
                                                            vm.clearSelection()
                                                            albumDetailId = bucketId
                                                        },
                                                        onAddAlbumToVault = addToVault,
                                                        onOpenProfileDrawer = openProfileDrawer,
                                                    )
                                                }
                                                Box(
                                                    Modifier.width(1.dp).fillMaxHeight()
                                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                                )
                                                Box(Modifier.weight(1f).fillMaxHeight()) {
                                                    val detailId = albumDetailId
                                                    if (detailId != null) {
                                                        AlbumDetailScreen(
                                                            vm = vm,
                                                            bucketId = detailId,
                                                            onBack = { albumDetailId = null },
                                                            onOpenViewer = ::openViewer,
                                                            onSlideshow = ::openSlideshow,
                                                            onCollage = ::openCollage,
                                                            onTransfer = { openTransfer(it) },
                                                            onMetadataCopies = ::openMetadataCopies,
                                                            onCompare = { compareItems = it },
                                                            sharedTransitionScope = null,
                                                            animatedVisibilityScope = null,
                                                        )
                                                    } else {
                                                        Box(
                                                            Modifier.fillMaxSize(),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                t("Pick an album to see its photos here.",
                                                                    "Pilih album untuk melihat fotonya di sini."),
                                                                style = MaterialTheme.typography.bodyLarge,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            AlbumsScreen(
                                                vm = vm,
                                                bottomDockVisible = bottomDockVisible,
                                                statusUnderlay = galleryStatusEdge,
                                                onOpenAlbum = { bucketId ->
                                                    vm.clearSelection()
                                                    backStack.pushRoute(Route.AlbumDetail(bucketId))
                                                },
                                                onAddAlbumToVault = addToVault,
                                                onOpenProfileDrawer = openProfileDrawer,
                                            )
                                        }
                                    }
                                    RayaTab.Tools -> ToolsScreen(
                                        vm = vm,
                                        onOpenProfileDrawer = openProfileDrawer,
                                        onOpenStory = ::createStory,
                                        bottomDockVisible = bottomDockVisible,
                                        onOpenCollage = {
                                            vm.clearSelection()
                                            openCollage(emptyList())
                                        },
                                        visibleItems = visibleItems,
                                        onOpenCleanup = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Cleanup)
                                        },
                                        onOpenMemories = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Memories)
                                        },
                                        onOpenVault = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Vault)
                                        },
                                    )
                                    RayaTab.Collections -> CollectionsScreen(
                                        vm = vm,
                                        bottomDockVisible = bottomDockVisible,
                                        visibleLibraryItems = visibleItems,
                                        partialMediaAccess = access != MediaAccess.Full,
                                        onOpenSlideshow = ::openSlideshow,
                                        onPresent = ::showSelected,
                                        onCreateStory = ::createStory,
                                        onOpenCollage = ::openCollage,
                                        onCompare = { compareItems = it },
                                        onOpenProfileDrawer = openProfileDrawer,
                                        onOpenAlbum = { bucketId ->
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.AlbumDetail(bucketId))
                                        },
                                        onAddAlbumToVault = { album ->
                                            val snapshot = album.items.filterNot { it.trashed }
                                            if (snapshot.isNotEmpty()) {
                                                vm.clearSelection()
                                                pendingVaultAlbum = VaultAlbumImport(album.name, snapshot.toList())
                                                backStack.pushRoute(Route.Vault)
                                            }
                                        },
                                        onOpenVault = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Vault)
                                        },
                                        onOpenFavorites = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Favorites)
                                        },
                                        onOpenTrash = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Trash)
                                        },
                                        onOpenArchive = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Archive)
                                        },
                                        onOpenMemories = {
                                            vm.clearSelection()
                                            backStack.pushRoute(Route.Memories)
                                        },
                                        onOpenViewer = ::openViewer,
                                        onTransfer = { selection, origin -> openTransfer(selection, origin) },
                                        onMetadataCopies = ::openMetadataCopies,
                                        onInboxOrganize = { batch -> openTransfer(batch, fromInbox = true) },
                                        onPickerVisibilityChanged = { collectionPickerVisible = it },
                                        onRootVisibilityChanged = { collectionRootVisible = it },
                                    )
                                }
                                }
                                }
                            }
                        }
                        if (useRail && !hideTabNavigation) RayaNavigationRail(
                            tab = tab, order = prefs.settings.bottomBarOrder, onTab = switchTab,
                            enabled = vmSelected.isEmpty(),
                            modifier = Modifier.align(Alignment.CenterStart)
                                .then(if (galleryStatusEdge) Modifier.windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top)) else Modifier),
                            highContrast = prefs.settings.highContrast,
                            showLabels = prefs.settings.bottomBarLabels,
                            toolsBusy = toolsBusy,
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                        )
                        if (!hideTabNavigation && bottomDockVisible) RayaBottomBar(
                            tab = tab,
                            onTab = switchTab,
                            order = prefs.settings.bottomBarOrder,
                            selection = if (vmSelected.isEmpty()) null else selectionActions(selectionState, vmSelected),
                            largeTargets = prefs.settings.largeTouchTargets,
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                            highContrast = prefs.settings.highContrast,
                            showLabels = prefs.settings.bottomBarLabels,
                            toolsBusy = toolsBusy,
                            glassEnabled = homeGlassEnabled,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(
                                start = if (useRail) com.limaraya.raya.data.GALLERY_RAIL_WIDTH_DP.dp else 0.dp),
                        )
                    }
                    }
                    }
                }
                entry<Route.Search> {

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
                                    sharedTransitionScope = null,
                                    animatedVisibilityScope = null,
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
                            onMetadataCopies = ::openMetadataCopies,
                            onCompare = { compareItems = it },
                            sharedTransitionScope = null,
                            animatedVisibilityScope = null,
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
                            onTransfer = { openTransfer(it) },
                            onMetadataCopies = ::openMetadataCopies,
                            onCompare = { compareItems = it },
                            sharedTransitionScope = null,
                            animatedVisibilityScope = null,
                        )
                    }
                }
                entry<Route.Archive> {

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
                            onTransfer = { openTransfer(it) },
                            onMetadataCopies = ::openMetadataCopies,
                            onCompare = { compareItems = it },
                            sharedTransitionScope = null,
                            animatedVisibilityScope = null,
                        )
                    }
                }
                entry<Route.Viewer> {

                    key(viewerSessionEpoch) { ViewerScreen(
                        vm = vm,
                        onBack = { pop() },
                        onOpenEditor = { backStack.pushRoute(Route.Editor) },
                        sharedTransitionScope = morphScope.takeIf {
                            viewerOrigin != null && !reviewingMediaScope &&
                                motion == MotionMode.Penuh
                        },
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        predictiveBackPreview = viewerPredictivePreview,
                        onOpenRelated = { rows, chosen ->
                            if (!reviewingMediaScope && backStack.lastOrNull() == Route.Viewer) {
                                val p = vm.prefs.value
                                val wanted = rows.mapTo(HashSet()) { it.key }
                                val live = vm.items.value.asSequence()
                                    .filter { it.key in wanted && it.isRelatedMomentVisible(p.hiddenBuckets, p.archived) }
                                    .associateBy { it.key }
                                val target = live[chosen.key]?.takeIf { it == chosen }
                                if (target != null) {
                                    val ordered = rows.mapNotNull { expected ->
                                        live[expected.key]?.takeIf { it == expected }
                                    }.distinctBy { it.key }
                                    if (ordered.any { it.key == target.key }) {
                                        // Keep the original back-stack, not two viewers sharing a VM.
                                        morphEpoch++
                                        viewerOrigin = null
                                        viewerOriginTab = null
                                        returnOrigin = null
                                        returnOriginTab = null
                                        vm.openViewer(ordered, target)
                                        viewerSessionEpoch++
                                    }
                                }
                            }
                        },
                        onShowInTimeline = { chosen ->
                            val p = vm.prefs.value
                            if (!reviewingMediaScope && backStack.lastOrNull() == Route.Viewer &&
                                vm.items.value.any { it == chosen && it.isRelatedMomentVisible(p.hiddenBuckets, p.archived) }) {
                                // New intentional destination, not a shared-element returning to an old route.
                                morphEpoch++
                                viewerOrigin = null
                                viewerOriginTab = null
                                vm.clearSelection()
                                vm.setFilter(MediaFilter.Semua)
                                tab = RayaTab.Timeline
                                while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                returnOrigin = Route.Home
                                returnOriginTab = RayaTab.Timeline
                                vm.pendingReturnKey = chosen.key
                            }
                        },
                    ) }
                }
                entry<Route.Editor> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xFF111111))
                            .statusBarsPadding(),
                    ) {
                        EditorScreen(
                            vm = vm,
                            smartEditorSuggestions = prefs.settings.smartEditorSuggestions,
                            // Cara masuk menentukan workflow: dari sel
                            // kolase berarti mode CollageCell (Selesai
                            // menerapkan ke sel, tanpa Export); selain
                            // itu editor mandiri dengan Export.
                            mode = if (editorFromCollage && Route.Collage in backStack)
                                EditorMode.CollageCell else EditorMode.Standalone,
                            onBack = { pop() },
                            onAppliedToCell = { item ->
                                if (editorFromCollage && Route.Collage in backStack) {
                                    collageEditedItem = item
                                    if (collageEditedItems.none { it.key == item.key })
                                        collageEditedItems = collageEditedItems + item
                                }
                            },
                        )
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
                    var saveMemory by remember { mutableStateOf<Pair<String, List<MediaItem>>?>(null) }
                    val memoryMeta by vm.itemMeta.collectAsState()
                    LaunchedEffect(reviewingMediaScope) { if (reviewingMediaScope) saveMemory = null }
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
                            onSaveCollection = { title, rows -> saveMemory = title to rows },
                            itemMeta = memoryMeta,
                            onCreateStory = ::createStory,
                            onPresent = ::showSelected,
                        )
                        saveMemory?.takeUnless { reviewingMediaScope }?.let { (title, rows) ->
                            SaveMemoryCollectionDialog(
                                title = title, items = rows,
                                currentItems = {
                                    val p = vm.prefs.value
                                    val keys = rows.mapTo(HashSet()) { it.key }
                                    val live = vm.items.value.asSequence()
                                        .filter { it.key in keys && it.isRelatedMomentVisible(p.hiddenBuckets, p.archived) }
                                        .associateBy { it.key }
                                    if (reviewingMediaScope) emptyList()
                                    else rows.mapNotNull { expected -> live[expected.key]?.takeIf { it == expected } }.distinctBy { it.key }
                                },
                                onDismiss = { saveMemory = null },
                                onSaved = {
                                    saveMemory = null
                                    android.widget.Toast.makeText(activity,
                                        t("Saved to collections", "Tersimpan di koleksi"),
                                        android.widget.Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }
                }
                entry<Route.Slideshow> {
                    SlideshowScreen(
                        items = vm.slideshowItems,
                        secondsPerPhoto = prefs.settings.slideshowSeconds,
                        onBack = { pop() },
                        startPaused = slideshowStartsPaused,
                        style = prefs.settings.slideshowStyle,
                        onStyleChange = { value -> vm.updateSettings { it.copy(slideshowStyle = value) } },
                    )
                }
                entry<Route.Collage> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        CollageScreen(
                            items = visibleItems,
                            initialPhotos = remember(vm.collageItems, allItems) {
                                val wanted = vm.collageItems.mapTo(HashSet()) { it.key }
                                val live = allItems.asSequence().filter { !it.trashed && it.key in wanted }.associateBy { it.key }
                                vm.collageItems.mapNotNull { expected -> live[expected.key]?.takeIf { it == expected } }
                            },
                            archivedItems = archivedItems,
                            onBack = { pop() },
                            onSaved = { vm.reload() },
                            onEditPhoto = { item ->
                                collageEditSlot = item.photoPickerIdentity()
                                collageEditedItem = null
                                editorFromCollage = true
                                vm.openEditor(item)
                                backStack.pushRoute(Route.Editor)
                            },
                            editedSlotIdentity = collageEditSlot,
                            editedItem = collageEditedItem,
                            editedItems = collageEditedItems,
                            onEditedItemApplied = {
                                collageEditSlot = null
                                collageEditedItem = null
                            },
                        )
                    }
                }
                entry<Route.Settings> { route ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        SettingsScreen(vm = vm, onBack = { pop() }, initialSection = route.section)
                    }
                }
            }),
        )
        }
    }
    }
        FavoriteUndoHost(
            vm = vm, visible = !reviewingMediaScope && !pictureInPicture,
            modifier = Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
                .padding(bottom = if (atHome) 66.dp else 0.dp)
                .widthIn(max = 560.dp),
        )
        if (pictureInPicture && (activeRoute != Route.Viewer || (reviewingMediaScope && !externalViewer))) {
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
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
internal fun AppLockScreen(method: GalleryLockMethod, onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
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
                GalleryLockMethod.LegacyVaultPin -> t("Enter your existing Vault PIN to open Raya.", "Masukkan PIN Brankas yang lama untuk membuka Raya.")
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
            enabled = pin.length >= 4 && !checking,
            onClick = {
                // PBKDF2 600 ribu iterasi tidak boleh di main thread:
                // freeze/ANR persis di layar pertama.
                checking = true
                val entered = pin
                scope.launch {
                    val ok = runCatching {
                        withContext(Dispatchers.Default) {
                            AppLock.verifyPin(context, entered, gallery = method == GalleryLockMethod.RayaPin)
                        }
                    }.getOrDefault(false)
                    checking = false
                    if (ok) onUnlocked() else {
                        error = t("Wrong PIN. Try again.", "PIN salah. Coba lagi.")
                        pin = ""
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (checking) t("Checking…", "Memeriksa…") else t("Open", "Buka")) }
    }
}
