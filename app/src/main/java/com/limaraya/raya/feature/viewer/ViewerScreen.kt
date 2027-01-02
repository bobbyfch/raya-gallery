package com.limaraya.raya.feature.viewer
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.PillShape
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.media3.common.C
import androidx.media3.common.AudioAttributes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks


import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.produceState
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.Image
import android.os.Build
import android.media.MediaMetadataRetriever
import android.graphics.ImageDecoder
import android.graphics.Bitmap
import android.content.pm.ActivityInfo
import androidx.compose.material3.HorizontalDivider
import com.limaraya.raya.data.ThemeMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.toArgb
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.ui.components.motionSpec
import com.limaraya.raya.ui.components.GalleryMotion
import com.limaraya.raya.ui.components.galleryMediaMorph
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.LocalRouteActive

import android.app.Activity
import android.widget.Toast
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.limaraya.raya.data.galleryImageModel
import com.limaraya.raya.data.jpegMayContainGainMap
import com.limaraya.raya.data.rawCacheSuffix
import coil3.gif.repeatCount
import coil3.request.ImageRequest
import coil3.decode.BitmapFactoryDecoder
import com.limaraya.raya.ui.components.thumbnailRevisionKey
import coil3.request.CachePolicy
import coil3.request.crossfade
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.DoubleTapAction
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.VideoResumeSession
import com.limaraya.raya.data.VideoResumeSource
import com.limaraya.raya.data.VideoResumeStore
import com.limaraya.raya.data.videoResumeSource
import com.limaraya.raya.data.inVisibleLibrary
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.data.saveIncomingCopies
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.fullDateLabel
import com.limaraya.raya.data.samePinchPair
import com.limaraya.raya.data.PhotoGestureOwner
import com.limaraya.raya.data.photoGestureOwner
import com.limaraya.raya.data.shouldDismissPinch
import com.limaraya.raya.data.pinchDismissStillEligible
import com.limaraya.raya.data.shouldCommitVerticalPhotoAction
import com.limaraya.raya.data.videoCaptionBottomFraction
import com.limaraya.raya.data.PINCH_DISMISS_THRESHOLD
import com.limaraya.raya.data.ZOOMED_THRESHOLD
import com.limaraya.raya.data.ZOOM_SNAP_BACK_THRESHOLD
import com.limaraya.raya.data.clampPanOffset
import com.limaraya.raya.data.doubleTapZoomTarget
import com.limaraya.raya.data.pinchZoomOffset
import com.limaraya.raya.data.viewerSharedElementEnabled
import com.limaraya.raya.data.videoPosterSharedElementEnabled
import com.limaraya.raya.data.zoomOffsetForTap
import com.limaraya.raya.data.fittedMediaSize
import com.limaraya.raya.feature.tools.CompressPhotoDialog
import com.limaraya.raya.feature.video.VideoEditorDialog
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.reconcileViewerSnapshot
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.ChromeCircleButton
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberGalleryDeletion
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.ui.components.openWith
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.rememberBrokerConsent
import com.limaraya.raya.ui.components.launchJournaled
import com.limaraya.raya.ui.components.clearJournal
import com.limaraya.raya.ui.components.consentBusyText
import com.limaraya.raya.ui.components.launchWallpaperCrop
import com.limaraya.raya.ui.components.setWallpaperDirect
import com.limaraya.raya.ui.components.trashRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Viewer chrome geometry. Totals deliberately equal the pre-capsule bars
 * (top 6+48+8, bottom filmstrip 52 + divider 1 + labelled row 51, or 52
 * without filmstrip) so topChromePx/bottomChromePx — and therefore the
 * photo fit rectangle — do not move.
 */
internal object ViewerChromeGeometry {
    val topPadding = 6.dp
    val bottomPadding = 8.dp
    val filmstripThumbWidth = 36.dp
    val filmstripThumbHeight = 44.dp
    val filmstripGap = 3.dp
    val capsuleHeight = 48.dp
    val capsuleGap = 4.dp
    val capsuleBottomWithFilmstrip = 8.dp
    val capsuleBottomWithoutFilmstrip = 4.dp
    val topTotal = topPadding + Bloom.target + bottomPadding
    val bottomTotalWithFilmstrip =
        filmstripThumbHeight + capsuleGap + capsuleHeight + capsuleBottomWithFilmstrip
    val bottomTotalWithoutFilmstrip = capsuleHeight + capsuleBottomWithoutFilmstrip
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    vm: RayaViewModel,
    onBack: () -> Unit,
    onOpenEditor: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    predictiveBackPreview: Boolean = false,
    onOpenRelated: ((List<MediaItem>, MediaItem) -> Unit)? = null,
    onShowInTimeline: ((MediaItem) -> Unit)? = null,
) {
    val context = LocalContext.current
    val pictureInPicture = LocalRayaPictureInPicture.current
    val snapshot = remember { vm.viewerItems }
    val liveItems by vm.items.collectAsState()
    val liveTrashed by vm.trashed.collectAsState()
    val libraryLoading by vm.loading.collectAsState()
    // Snapshot menyusut mengikuti library: yang sudah di-trash dari layar
    // lain atau hilang tidak tetap bisa dibuka dari daftar lama.
    val items = remember(snapshot, liveItems, liveTrashed, libraryLoading) {
        if (libraryLoading) snapshot
        else reconcileViewerSnapshot(snapshot, liveItems, liveTrashed, vm.viewerFromTrash)
    }
    val prefs by vm.prefs.collectAsState()
    val routeActive = LocalRouteActive.current
    if (items.isEmpty()) {
        // Do not reveal the gallery grid if the current media is revoked
        // or deleted while the system floating window is visible.
        LaunchedEffect(pictureInPicture) { if (!pictureInPicture) onBack() }
        if (pictureInPicture) Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    val pagerState = rememberPagerState(
        initialPage = items.indexOfFirst { it.key == vm.viewerCurrentKey }
            .takeIf { it >= 0 } ?: vm.viewerStartIndex.coerceIn(0, items.size - 1),
        pageCount = { items.size },
    )
    // Daftar menyusut (trash/hilang): tetap di item yang sama bila masih
    // ada, kalau tidak mundur ke halaman terakhir yang valid.
    var anchoredKey by remember { mutableStateOf(vm.viewerCurrentKey) }
    LaunchedEffect(items) {
        if (items.isEmpty()) return@LaunchedEffect
        val anchorIndex = items.indexOfFirst { it.key == anchoredKey }
        val target = when {
            anchorIndex >= 0 -> anchorIndex
            pagerState.currentPage > items.lastIndex -> items.lastIndex
            else -> pagerState.currentPage
        }
        if (target != pagerState.currentPage) pagerState.scrollToPage(target)
        anchoredKey = items[target].key
    }
    val scope = rememberCoroutineScope()
    val motion = LocalMotionMode.current
    var requestedChromeVisible by remember { mutableStateOf(true) }
    val chromeVisible = requestedChromeVisible && !pictureInPicture
    var zoomed by remember { mutableStateOf(false) }
    var photoGestureLocked by remember { mutableStateOf(false) }
    var photoPinchClosing by remember { mutableStateOf(false) }
    var showCompress by remember { mutableStateOf<MediaItem?>(null) }
    var wallpaperFallback by remember { mutableStateOf<MediaItem?>(null) }
    var showVideoEditor by remember { mutableStateOf<MediaItem?>(null) }
    var showInfo by remember(prefs.settings.infoPanelDefault) {
        mutableStateOf(prefs.settings.infoPanelDefault)
    }
    var showShare by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var savingExternal by remember { mutableStateOf(false) }
    var dismissOffset by remember { mutableFloatStateOf(0f) }
    var dismissReset by remember { mutableStateOf<Job?>(null) }
    val snapshotCurrent = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]
    // Nama/path/tanggal mengikuti data terbaru sesudah rename/pindah;
    // snapshot pager sendiri tetap untuk urutan halaman.
    val current = remember(snapshotCurrent, liveItems, liveTrashed, libraryLoading) {
        // Keep the external grant's read-only identity even if this URI also
        // appears in MediaStore under broad gallery access.
        if (!libraryLoading || snapshotCurrent.id < 0 || items === liveItems || items === liveTrashed) snapshotCurrent
        else liveItems.firstOrNull { it.key == snapshotCurrent.key }
            ?: liveTrashed.firstOrNull { it.key == snapshotCurrent.key }
            ?: snapshotCurrent
    }
    val motionUri = current.uri.takeIf {
        routeActive && !pictureInPicture && !current.isVideo && current.mimeType.equals("image/jpeg", ignoreCase = true) &&
            pagerState.currentPage == pagerState.settledPage
    }
    val confirmedMotion by produceState<android.net.Uri?>(null, motionUri, current.thumbnailRevisionKey()) {
        value = null
        val uri = motionUri ?: return@produceState
        if (hasJpegMotionPhoto(context, uri)) value = uri
    }
    var playMotion by remember(current.key) { mutableStateOf(false) }
    val motionAvailable = confirmedMotion != null && confirmedMotion == motionUri
    BackHandler(enabled = playMotion) { playMotion = false }
    val darkTheme = when (prefs.themeMode) {
        ThemeMode.Sistem -> isSystemInDarkTheme()
        ThemeMode.Terang -> false
        ThemeMode.Gelap, ThemeMode.Amoled -> true
    }
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // A short wide viewport loses most of the image to stacked chrome. Use a
    // side rail rather than shrinking the photo or its touch targets.
    val shortLandscape = landscape && configuration.screenHeightDp < 440
    val compactHeader = shortLandscape || configuration.screenWidthDp < 360 ||
        LocalDensity.current.fontScale >= 1.5f
    val keyboardConnected = configuration.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY
    val keyboardMode = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val sideRailWidth = if (prefs.settings.showFilmstrip) 118.dp else 56.dp
    var cinemaOverride by remember(current.key) { mutableStateOf<Boolean?>(null) }
    val videoCinema = current.isVideo && (pictureInPicture || (cinemaOverride ?: landscape))
    val overlayOpen = showInfo || showShare || showMenu || showVideoEditor != null || showCompress != null
    BackHandler(enabled = videoCinema && !overlayOpen && !pictureInPicture) {
        cinemaOverride = false
        requestedChromeVisible = true
    }
    val blackStage = pictureInPicture || !chromeVisible || zoomed || videoCinema
    val stageColor = when {
        blackStage -> Color.Black
        darkTheme -> MaterialTheme.colorScheme.background
        else -> Color.White
    }
    val chromeInk = if (blackStage || current.isVideo) Color.White else MaterialTheme.colorScheme.onSurface
    // Floating chrome over the stage: forced dark stage/video gets a dark
    // translucent container with white ink; otherwise the surface recipe
    // (alpha picked by surface luminance, as in the docked capsule).
    val palette = MaterialTheme.colorScheme
    val darkChrome = blackStage || current.isVideo
    val chromeContainer = if (darkChrome) Color.Black.copy(alpha = Bloom.chromeAlphaDark)
        else palette.surface.copy(
            alpha = if (palette.surface.luminance() < 0.5f) Bloom.chromeAlphaDark else Bloom.chromeAlpha,
        )
    val chromeHairline = if (darkChrome) Color.White.copy(alpha = 0.10f)
        else palette.onSurface.copy(alpha = 0.10f)
    // Hero entry: chrome is composed (and measured for the photo inset)
    // from the first frame, but its alpha waits out the morph start.
    val heroChromeAlpha = remember { Animatable(if (motion == MotionMode.Penuh) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (motion == MotionMode.Penuh) {
            delay(GalleryMotion.heroChromeDelayMillis.toLong())
            heroChromeAlpha.animateTo(1f, GalleryMotion.chrome(motion))
        }
    }
    val heroChromeFade = Modifier.graphicsLayer { alpha = heroChromeAlpha.value }
    val appearanceLightBars = !darkTheme && !blackStage && !current.isVideo
    var topChromePx by remember { mutableIntStateOf(0) }
    var bottomChromePx by remember { mutableIntStateOf(0) }
    val browseStripState = rememberLazyListState()
    var videoStripPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val fittedTop = with(density) { topChromePx.toDp() }
    // Keep the pager's own viewport unchanged. Only a photo's fit rectangle
    // follows the chrome, using the same clock as the bars. No gallery-grid
    // relayout or global pager resize when moving between video and photo.
    val photoChromeProgress = animateFloatAsState(
        targetValue = if (chromeVisible) 1f else 0f,
        animationSpec = if (motion == MotionMode.Penuh && !pictureInPicture) GalleryMotion.chrome(motion) else snap(),
        label = "photoChromeFit",
    )
    val photoChromeMoving by remember(photoChromeProgress) {
        derivedStateOf {
            abs(photoChromeProgress.value - if (chromeVisible) 1f else 0f) > .001f
        }
    }
    val animatedStageColor = animateColorAsState(
        targetValue = stageColor,
        animationSpec = if (motion == MotionMode.Penuh && !pictureInPicture) GalleryMotion.chrome(motion) else snap(),
        label = "viewerStage",
    )
    val photoFocus = remember { FocusRequester() }
    // Pindah halaman (filmstrip/geser) selalu melepas kunci zoom;
    // dulu zoomed bisa nyangkut true dan pager tidak bisa digeser.
    LaunchedEffect(pagerState.currentPage) {
        dismissReset?.cancel()
        dismissOffset = 0f
        zoomed = false
        photoGestureLocked = false
        photoPinchClosing = false
        requestedChromeVisible = true
    }

    // Pager already composes one neighboring photo per side. Let those
    // lifecycle-bound image requests prefetch; do not enqueue duplicate,
    // independently running full-size bitmaps on every swipe.
    // Target kembali = halaman yang benar-benar settle, bukan halaman
    // yang sedang disapu. Grid asal scroll ke item ini sebelum morph.
    LaunchedEffect(pagerState.settledPage, items) {
        items.getOrNull(pagerState.settledPage.coerceIn(0, items.lastIndex))?.let {
            anchoredKey = it.key
            vm.updateViewerPositionByKey(it.key)
        }
    }
    val haptics = LocalHapticFeedback.current

    // Sembunyikan system bar saat chrome disembunyikan.
    val activity = context as? Activity
    // Probe only the settled photo. JPEG/R gain-map presence, a capable display,
    // and Android 14+ are all required; Coil remains the SDR fallback.
    // Keep the settled source through the outgoing composition. Changing it
    // to null on pop discards HDR and late-registers an SDR shared bound.
    val hdrSource = current.takeIf {
        prefs.settings.photoHdr && !it.isVideo && !it.isAnimated &&
            (it.mimeType.equals("image/jpeg", true) || it.formatExt.lowercase() in setOf("jpg", "jpeg", "jpe")) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            activity?.display?.isHdr == true && pagerState.currentPage == pagerState.settledPage
    }?.uri
    val hdrRevision = current.thumbnailRevisionKey()
    val detectedHdr by produceState<Triple<android.net.Uri, String, Bitmap?>?>(null, hdrSource, hdrRevision) {
        value = null
        val source = hdrSource ?: return@produceState
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var undelivered: Bitmap? = null
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    val mayHaveGainMap = try {
                        context.contentResolver.openInputStream(source)?.buffered()?.use {
                            jpegMayContainGainMap(it)
                        } ?: true
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        true
                    }
                    if (mayHaveGainMap) decodeUltraHdrPhoto(context, source).also { undelivered = it }
                    else null
                }
                // Distinguish SDR from a probe still in flight.
                value = Triple(source, hdrRevision, bitmap)
                undelivered = null
            } finally {
                undelivered?.recycle()
            }
        }
    }
    val matchingHdr = detectedHdr?.takeIf { it.first == hdrSource && it.second == hdrRevision }
    val hdrPhoto = matchingHdr?.third
    val hdrProbeReady = hdrSource == null || matchingHdr != null
    val navTransition = animatedVisibilityScope?.transition
    val routeMoving = navTransition?.let { it.isRunning || it.currentState != it.targetState } == true
    val viewerRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    DisposableEffect(activity, hdrPhoto != null) {
        val window = activity?.window
        val previous = window?.colorMode
        if (hdrPhoto != null) window?.colorMode = ActivityInfo.COLOR_MODE_HDR
        onDispose {
            if (hdrPhoto != null && previous != null) window?.colorMode = previous
        }
    }
    LaunchedEffect(routeActive, current.isVideo, overlayOpen, keyboardConnected, keyboardMode) {
        if (routeActive && !current.isVideo && !overlayOpen && keyboardConnected && keyboardMode)
            photoFocus.requestFocus()
    }
    LaunchedEffect(routeActive, chromeVisible, appearanceLightBars, videoCinema, overlayOpen, pictureInPicture) {
        if (!routeActive || pictureInPicture) return@LaunchedEffect
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = appearanceLightBars
        controller.isAppearanceLightNavigationBars = appearanceLightBars
        if (overlayOpen || chromeVisible && !videoCinema) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(activity, routeActive) {
        // The activity restores the destination's bar style and visibility
        // on route change. Never restore a captured, potentially stale
        // light/dark flag from a previously visible gallery.
        onDispose {
            if (routeActive) vm.pipVideo = null
        }
    }
    // The destination owns system bars after a committed navigation pop.
    // Do not mutate chrome during predictive transition preview: cancellation
    // should leave the current viewer exactly as it was.

    lateinit var restoreConsent: com.limaraya.raya.ui.components.BrokerConsent
    restoreConsent = rememberBrokerConsent("viewer-restore") { ok, token ->
        restoreConsent.takeDraft<String>(token)
        restoreConsent.clearJournal(context)
        if (ok) {
            vm.reload()
            onBack()
        } else {
            android.widget.Toast.makeText(context, t(
                "Restore cancelled. 0 of 1 restored.",
                "Pemulihan dibatalkan. 0 dari 1 dipulihkan.",
            ), android.widget.Toast.LENGTH_LONG).show()
        }
    }
    fun launchRestore() {
        val item = current
        scope.launch {
            val launched = restoreConsent.launchJournaled(
                context,
                com.limaraya.raya.data.ConsentJournalEntry(
                    "viewer-restore", 0, 1,
                    listOf(com.limaraya.raya.data.ConsentCheck(
                        item.uri.toString(), com.limaraya.raya.data.ConsentCheckKind.Restored,
                    )),
                ),
                trashRequest(context, listOf(item), trash = false),
                draftPayload = item.key,
            )
            if (!launched) android.widget.Toast.makeText(
                context, consentBusyText(), android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }

    val deleteItem = rememberGalleryDeletion("gallery-delete-viewer", prefs.settings, { complete ->
        vm.reload()
        if (complete) onBack()
    }, forcePermanent = current.trashed)
    val deletePermanently = prefs.settings.deleteBehavior == DeleteBehavior.Permanent

    // Drag distance and thresholds are physical dp, not raw density-dependent pixels.
    val dismissDistance = with(density) { 270.dp.toPx() }
    val dismissInProgress by remember { derivedStateOf { dismissOffset != 0f } }
    fun settleDismiss() {
        // A committed route owns outgoing geometry; a pointer cancellation
        // during its removal must not pull the image back to the center.
        if (!routeActive) return
        dismissReset?.cancel()
        if (motion != MotionMode.Penuh) {
            dismissOffset = 0f
        } else if (dismissOffset != 0f) {
            dismissReset = scope.launch {
                Animatable(dismissOffset).animateTo(0f, motionSpec(motion)) {
                    dismissOffset = value
                }
            }
        }
    }

    // The draw/layer lambdas observe pixel progress directly: dragging at
    // 120 Hz does not need to recompose the pager and both chrome bars.
    val photoKeys = if (keyboardConnected && !current.isVideo) {
        Modifier.focusRequester(photoFocus).onKeyEvent { event ->
            if (!routeActive || pictureInPicture || overlayOpen || event.type != KeyEventType.KeyUp ||
                event.isCtrlPressed || event.isAltPressed || event.isMetaPressed
            ) return@onKeyEvent false
            when (event.key) {
                Key.DirectionLeft, Key.DirectionRight -> {
                    if (zoomed || photoGestureLocked || playMotion) return@onKeyEvent false
                    val delta = (if (event.key == Key.DirectionLeft) -1 else 1) * (if (viewerRtl) -1 else 1)
                    val target = (pagerState.currentPage + delta).coerceIn(0, items.lastIndex)
                    scope.launch { pagerState.scrollToPage(target) }
                    true
                }
                Key.Spacebar -> { requestedChromeVisible = !chromeVisible; true }
                Key.I -> {
                    if (!playMotion) showInfo = true
                    true
                }
                Key.Escape -> {
                    if (playMotion) playMotion = false else onBack()
                    true
                }
                else -> false
            }
        }.focusable()
    } else Modifier

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val alpha = (1f - dismissOffset / dismissDistance.coerceAtLeast(1f)).coerceIn(.25f, 1f)
                drawRect(animatedStageColor.value.copy(alpha = alpha))
            }
            .then(photoKeys),
    ) {
        // Keep the pager and adjacent pages stationary. Only the current
        // image receives the user's drag scale/offset in its own draw layer.
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = routeActive && !pictureInPicture && !overlayOpen && !zoomed &&
                    !photoGestureLocked && !videoCinema && !playMotion,
                key = { items.getOrNull(it)?.key ?: "page-$it" },
                beyondViewportPageCount = 1,
            ) { page ->
                val isCurrent = page == pagerState.currentPage
                val item = if (isCurrent) current else items[page]
                val isSettled = page == pagerState.settledPage
                // Video participates using only its static poster, never the
                // native player surface. Still photos keep their fit/SDR rules.
                val commonShared = motion == MotionMode.Penuh && isCurrent && isSettled &&
                    item.id >= 0 && !item.isAnimated && item.rawFormat == null &&
                    !item.needsExternalDecoder && !videoCinema && !overlayOpen
                val stillShared = !item.isVideo && hdrProbeReady &&
                    !playMotion && !photoGestureLocked && !photoPinchClosing &&
                    !dismissInProgress && !photoChromeMoving && viewerSharedElementEnabled(isSettledPage = true, isVideo = false, zoomed = zoomed)
                val canShare = commonShared && (stillShared || item.isVideo && videoPosterSharedElementEnabled(isSettled))
                // HDR/metadata/loading may resolve mid-opening. Attach a new
                // shared bound only before or after navigation, never while
                // an existing transition is moving. Revocations still disable it immediately.
                var shareLatched by remember(item.key, isCurrent) { mutableStateOf(canShare) }
                LaunchedEffect(canShare, routeMoving) {
                    if (!routeMoving) shareLatched = canShare
                }
                val sharedEnabled = canShare && shareLatched
                val sharedModifier = Modifier.galleryMediaMorph(
                    scope = sharedTransitionScope.takeIf { sharedEnabled },
                    visibility = animatedVisibilityScope,
                    mediaKey = item.key,
                )
                if (item.isVideo) {
                    VideoPage(
                        vm = vm,
                        item = item,
                        isCurrent = isCurrent && routeActive && showVideoEditor == null,
                        autoplayEligible = isCurrent && isSettled && routeActive && !routeMoving && !pictureInPicture && showVideoEditor == null,
                        showNativeSurface = !predictiveBackPreview && routeActive && !routeMoving,
                        chromeVisible = chromeVisible,
                        presentationFullscreen = videoCinema,
                        browseInset = if (prefs.settings.showFilmstrip && !videoCinema) with(density) { videoStripPx.toDp() } else 0.dp,
                        overlayOpen = overlayOpen,
                        pictureInPicture = pictureInPicture,
                        stageColor = stageColor,
                        onTap = { requestedChromeVisible = !chromeVisible },
                        onSwipeDown = {
                            if (routeActive && !overlayOpen) {
                                if (videoCinema) {
                                    cinemaOverride = false
                                    requestedChromeVisible = true
                                } else onBack()
                            }
                        },
                        onSwipeUp = {
                            if (routeActive && !overlayOpen) {
                                if (videoCinema) cinemaOverride = false
                                requestedChromeVisible = true
                                showInfo = true
                            }
                        },
                        onShowControls = { requestedChromeVisible = true },
                        onHideControls = { requestedChromeVisible = false },
                        onFullscreen = {
                            cinemaOverride = !videoCinema
                            requestedChromeVisible = true
                        },
                        modifier = sharedModifier,
                    )
                } else if (!pictureInPicture) {
                    Box(
                        Modifier.fillMaxSize()
                            .then(if (shortLandscape) Modifier.navigationBarsPadding() else Modifier)
                            .layout { measurable, constraints ->
                                val progress = photoChromeProgress.value.coerceIn(0f, 1f)
                                val top = (topChromePx * progress).roundToInt().coerceIn(0, constraints.maxHeight)
                                val end = if (shortLandscape) (sideRailWidth.roundToPx() * progress)
                                    .roundToInt().coerceIn(0, constraints.maxWidth) else 0
                                val bottom = if (shortLandscape) 0 else (bottomChromePx * progress)
                                    .roundToInt().coerceIn(0, constraints.maxHeight - top)
                                val photo = measurable.measure(constraints.offset(-end, -(top + bottom)))
                                layout(photo.width + end, photo.height + top + bottom) {
                                    photo.placeRelative(0, top)
                                }
                            },
                    ) {
                        PhotoPage(
                            item = item,
                            hdrPhoto = hdrPhoto.takeIf { isCurrent },
                            chromeInk = chromeInk,
                            isCurrent = isCurrent,
                            interactionEnabled = routeActive && !overlayOpen && !playMotion,
                            maxZoom = prefs.settings.maxZoom,
                            animateGif = prefs.settings.gifAutoplay && isCurrent && isSettled,
                            hapticsEnabled = prefs.settings.haptics,
                            hapticIntensity = prefs.settings.hapticIntensity,
                            doubleTapFavorite =
                                item.id >= 0 && prefs.settings.doubleTapAction == DoubleTapAction.Favorit,
                            onDoubleTapFavorite = { if (item.id >= 0) vm.toggleFavorite(item) },
                            onTap = { requestedChromeVisible = !chromeVisible },
                            onZoomChange = { if (isCurrent) zoomed = it },
                            onGestureLock = { if (isCurrent) photoGestureLocked = it },
                            onPinchDismiss = {
                                if (isCurrent && routeActive && !overlayOpen && !playMotion) {
                                    // Scale is below fit, not "zoomed". Keep
                                    // the photo out of shared registration until
                                    // this committed exit completes.
                                    photoPinchClosing = true
                                    onBack()
                                    true
                                } else false
                            },
                            onDismissCancel = ::settleDismiss,
                            dismissOffsetPx = { dismissOffset },
                            dismissScaleFactor = {
                                if (motion == MotionMode.Penuh)
                                    (1f - dismissOffset / (dismissDistance * 3.2f).coerceAtLeast(1f)).coerceIn(.82f, 1f)
                                else 1f
                            },
                            onSwipeUp = {
                                if (isCurrent && routeActive && !overlayOpen && !playMotion) showInfo = true
                            },
                            onDismissDrag = { delta ->
                                dismissReset?.cancel()
                                dismissOffset = (dismissOffset + delta).coerceAtLeast(0f)
                            },
                            onDismissRelease = release@{ velocity ->
                                if (!routeActive) return@release
                                if (overlayOpen || playMotion) {
                                    settleDismiss()
                                    return@release
                                }
                                val sensitivity =
                                    prefs.settings.swipeDownSensitivity.coerceAtLeast(0.2f)
                                val dragThreshold = with(density) { 112.dp.toPx() } / sensitivity
                                val velocityThreshold = with(density) { 760.dp.toPx() } / sensitivity
                                if (shouldCommitVerticalPhotoAction(
                                        dismissOffset, velocity, dragThreshold, velocityThreshold,
                                        with(density) { 24.dp.toPx() },
                                    )
                                ) {
                                    if (prefs.settings.haptics) {
                                        haptics.performHapticFeedback(
                                        com.limaraya.raya.ui.components.hapticType(
                                            prefs.settings.hapticIntensity, longPress = true,
                                        ),
                                    )
                                    }
                                    onBack()
                                } else {
                                    settleDismiss()
                                }
                            },
                            modifier = sharedModifier,
                        )
                    }
                }
            }
        }

        if (routeActive && !pictureInPicture && playMotion && motionAvailable) {
            MotionPhotoPlayer(current.uri, onStop = { playMotion = false })
        }

        // Chrome atas: no bar background. Floating circles at the edges,
        // date centred; the file name no longer lives in chrome (Info has it).
        if (!pictureInPicture) AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(GalleryMotion.chrome(motion)) + if (motion == MotionMode.Penuh)
                slideInVertically(GalleryMotion.chrome(motion)) { -it / 3 } else androidx.compose.animation.EnterTransition.None,
            exit = fadeOut(GalleryMotion.chrome(motion)) + if (motion == MotionMode.Penuh)
                slideOutVertically(GalleryMotion.chrome(motion)) { -it / 3 } else androidx.compose.animation.ExitTransition.None,
            modifier = Modifier.align(Alignment.TopStart).then(heroChromeFade),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { if (!current.isVideo) topChromePx = it.height }
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(start = 4.dp, end = 4.dp,
                        top = if (shortLandscape) 0.dp else ViewerChromeGeometry.topPadding,
                        bottom = if (shortLandscape) 0.dp else ViewerChromeGeometry.bottomPadding),
            ) {
                val hasDate = current.sortTimeMs > 0L
                if (hasDate || (current.isVideo && current.durationMs > 0L)) {
                    Column(
                        Modifier.align(Alignment.Center).fillMaxWidth()
                            .padding(horizontal = 104.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (hasDate) {
                            val headline = if (compactHeader) {
                                val locale = com.limaraya.raya.data.I18n.locale
                                remember(current.sortTimeMs, locale) {
                                    java.text.SimpleDateFormat("d MMM yyyy", locale)
                                        .format(java.util.Date(current.sortTimeMs))
                                }
                            } else fullDateLabel(current.sortTimeMs)
                            Text(
                                headline,
                                modifier = Modifier.semantics { heading() },
                                color = chromeInk,
                                // Over a bright video frame the plain date needs
                                // its own contrast; the circles already carry theirs.
                                style = MaterialTheme.typography.titleSmall.copy(
                                    shadow = if (darkChrome) Shadow(
                                        Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), 4f,
                                    ) else null,
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (current.isVideo && current.durationMs > 0L) {
                            Text(
                                formatDuration(current.durationMs),
                                color = chromeInk.copy(alpha = .80f),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ChromeCircleButton(
                        icon = R.drawable.ic_raya_arrow_left_regular,
                        contentDescription = t("Back", "Kembali"),
                        onClick = {
                            if (videoCinema) {
                                cinemaOverride = false
                                requestedChromeVisible = true
                            } else onBack()
                        },
                        tint = chromeInk,
                        containerColor = chromeContainer,
                        borderColor = chromeHairline,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (motionAvailable) {
                            ChromeCircleButton(
                                icon = if (playMotion) R.drawable.ic_raya_pause_regular
                                    else R.drawable.ic_raya_play_regular,
                                contentDescription = if (playMotion) t("Stop motion photo", "Hentikan foto gerak")
                                    else t("Play motion photo", "Putar foto gerak"),
                                onClick = { playMotion = !playMotion },
                                tint = chromeInk,
                                containerColor = chromeContainer,
                                borderColor = chromeHairline,
                            )
                        }
                        Box {
                            ChromeCircleButton(
                                icon = R.drawable.ic_raya_dots_three_light,
                                contentDescription = t("More options", "Opsi lain"),
                                onClick = { showMenu = true },
                                tint = chromeInk,
                                containerColor = chromeContainer,
                                borderColor = chromeHairline,
                            )
                    RayaDropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        if (current.isVideo && !current.trashed) {
                            RayaDropdownMenuItem(
                                text = { Text(t("Share", "Bagikan")) },
                                onClick = { showMenu = false; showShare = true },
                            )
                            RayaDropdownMenuItem(
                                text = { Text(t("Edit video", "Sunting video")) },
                                onClick = { showMenu = false; showVideoEditor = current },
                            )
                        }
                        if (current.isVideo && current.id >= 0) {
                            if (current.trashed) {
                                RayaDropdownMenuItem(
                                    text = { Text(t("Restore", "Pulihkan")) },
                                    onClick = {
                                        showMenu = false
                                        launchRestore()
                                    },
                                )
                            }
                            RayaDropdownMenuItem(
                                text = {
                                    Text(
                                        if (current.trashed || deletePermanently)
                                            t("Delete permanently", "Hapus permanen")
                                        else t("Move to Trash", "Pindahkan ke Sampah"),
                                    )
                                },
                                onClick = { showMenu = false; deleteItem(listOf(current)) },
                            )
                        }
                        if (!current.isVideo && !current.trashed) {
                            RayaDropdownMenuItem(
                                text = { Text(t("Edit photo", "Edit foto")) },
                                leadingIcon = {
                                    RayaIcon(
                                        R.drawable.ic_raya_sliders_horizontal_regular,
                                        contentDescription = null,
                                        modifier = Modifier.size(Bloom.smallIcon),
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    vm.openEditor(current)
                                    onOpenEditor()
                                },
                            )
                        }
                        if (!current.isVideo && !current.trashed && current.mimeType.startsWith("image/")) {
                            RayaDropdownMenuItem(
                                text = { Text(t("Set as wallpaper", "Jadikan wallpaper")) },
                                leadingIcon = {
                                    RayaIcon(
                                        R.drawable.ic_raya_device_mobile_light,
                                        contentDescription = null,
                                        modifier = Modifier.size(Bloom.smallIcon),
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    wallpaperFallback = current
                                },
                            )
                        }
                        if (!current.isVideo && !current.trashed && current.mimeType.startsWith("image/")) {
                            RayaDropdownMenuItem(
                                text = { Text(t("Set as contact photo", "Jadikan foto kontak")) },
                                leadingIcon = {
                                    RayaIcon(
                                        R.drawable.ic_raya_user_circle_light,
                                        contentDescription = null,
                                        modifier = Modifier.size(Bloom.smallIcon),
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    if (!com.limaraya.raya.ui.components.launchContactPhoto(context, current.uri)) {
                                        Toast.makeText(context,
                                            t("No contacts app available", "Tidak ada aplikasi kontak"),
                                            Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                            RayaDropdownMenuItem(
                                text = { Text(t("Print", "Cetak")) },
                                leadingIcon = {
                                    RayaIcon(
                                        R.drawable.ic_raya_images_light,
                                        contentDescription = null,
                                        modifier = Modifier.size(Bloom.smallIcon),
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    if (!com.limaraya.raya.ui.components.printPhoto(
                                            context, current.uri, current.name,
                                        )) {
                                        Toast.makeText(context,
                                            t("Printing is unavailable on this device", "Cetak tidak tersedia di perangkat ini"),
                                            Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                        }
                        if (!current.isVideo && !current.trashed) {
                            RayaDropdownMenuItem(
                                text = { Text(t("Compress photo", "Kompres foto")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_arrows_in_light, null, Modifier.size(20.dp)) },
                                onClick = { showMenu = false; showCompress = current },
                            )
                        }
                        if (current.id < 0 && '*' !in current.mimeType) {
                            RayaDropdownMenuItem(
                                text = { Text(if (savingExternal) t("Saving…", "Menyimpan…")
                                    else t("Save copy", "Simpan salinan")) },
                                enabled = !savingExternal,
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_copy_light, null) },
                                onClick = {
                                    showMenu = false
                                    if (!savingExternal) {
                                        val item = current
                                        savingExternal = true
                                        scope.launch {
                                            try {
                                                val count = saveIncomingCopies(context, listOf(item))
                                                if (count > 0) vm.reload()
                                                Toast.makeText(context,
                                                    if (count > 0) t("Copy saved", "Salinan disimpan")
                                                    else t("Could not save copy", "Gagal menyimpan salinan"),
                                                    Toast.LENGTH_SHORT).show()
                                            } finally { savingExternal = false }
                                        }
                                    }
                                },
                            )
                        }
                        RayaDropdownMenuItem(
                            text = { Text(t("Open with another app", "Buka dengan aplikasi lain")) },
                            leadingIcon = {
                                RayaIcon(
                                    R.drawable.ic_raya_arrow_square_out_regular,
                                    contentDescription = null,
                                    modifier = Modifier.size(Bloom.smallIcon),
                                )
                            },
                            onClick = {
                                showMenu = false
                                openWith(context, current)
                            },
                        )
                        RayaDropdownMenuItem(
                            text = { Text(t("Info & privacy traces", "Info & jejak privasi")) },
                            leadingIcon = {
                                RayaIcon(
                                    R.drawable.ic_raya_info_regular,
                                    contentDescription = null,
                                    modifier = Modifier.size(Bloom.smallIcon),
                                )
                            },
                            onClick = {
                                showMenu = false
                                showInfo = true
                            },
                        )
                    }
                        }
                    }
                }
            }
        }

        val selectPage: (Int) -> Unit = { index ->
            if (routeActive && !overlayOpen) scope.launch {
                if (motion == MotionMode.Penuh && abs(index - pagerState.currentPage) <= 3)
                    pagerState.animateScrollToPage(index)
                else pagerState.scrollToPage(index)
            }
        }
        if (current.isVideo && chromeVisible && prefs.settings.showFilmstrip && !videoCinema && !overlayOpen) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .then(heroChromeFade)
                    .background(chromeContainer)
                    .onSizeChanged { videoStripPx = it.height }
                    .navigationBarsPadding()
                    // 44dp thumbs + 4+4 keeps the old 52dp strip height, so
                    // the video browse inset does not move either.
                    .padding(vertical = 4.dp),
            ) {
                Filmstrip(items, pagerState.currentPage, browseStripState,
                    animate = motion == MotionMode.Penuh, onSelect = selectPage)
            }
        }
        // A single action definition serves bottom capsule and side rail.
        // Icon-only everywhere; labels stay in semantics.
        val photoActions: @Composable (Modifier) -> Unit = { actionModifier ->
            if (current.trashed) {
                ViewerAction(R.drawable.ic_raya_arrow_counter_clockwise_regular, t("Restore", "Pulihkan"),
                    actionModifier) {
                    launchRestore()
                }
                ViewerAction(R.drawable.ic_raya_info_regular, t("Info", "Info"),
                    actionModifier) { showInfo = true }
                ViewerAction(R.drawable.ic_delete_forever, t("Delete", "Hapus"), actionModifier,
                    actionLabel = t("Delete forever", "Hapus permanen"),
                    tint = MaterialTheme.colorScheme.error) {
                    deleteItem(listOf(current))
                }
            } else {
                ViewerAction(R.drawable.ic_raya_share_network_regular, t("Share", "Bagikan"),
                    actionModifier) { showShare = true }
                if (current.id >= 0) {
                    val favorite = current.key in prefs.favorites
                    ViewerAction(
                        if (favorite) R.drawable.ic_raya_heart_fill else R.drawable.ic_raya_heart_light,
                        if (favorite) t("Remove from favorites", "Lepas favorit")
                        else t("Add to favorites", "Tambah ke favorit"),
                        actionModifier,
                        tint = if (favorite) {
                            if (appearanceLightBars) Color(0xFFA92555) else Color(0xFFFF91B9)
                        } else chromeInk,
                        isSelected = favorite,
                    ) {
                        if (prefs.settings.haptics) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        vm.toggleFavorite(current)
                    }
                }
                ViewerAction(R.drawable.ic_raya_info_regular, t("Info", "Info"),
                    actionModifier) { showInfo = true }
                ViewerAction(R.drawable.ic_raya_sliders_horizontal_regular, t("Edit", "Edit"),
                    actionModifier) {
                    vm.openEditor(current)
                    onOpenEditor()
                }
                if (current.id >= 0) ViewerAction(
                    if (deletePermanently) R.drawable.ic_delete_forever else R.drawable.ic_raya_trash_regular,
                    if (deletePermanently) t("Delete", "Hapus") else t("Trash", "Sampah"),
                    actionModifier,
                    actionLabel = if (deletePermanently) t("Delete permanently", "Hapus permanen")
                        else t("Move to Trash", "Pindahkan ke Sampah"),
                ) { deleteItem(listOf(current)) }
            }
        }
        if (!pictureInPicture && !current.isVideo && shortLandscape) {
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(GalleryMotion.chrome(motion)), exit = fadeOut(GalleryMotion.chrome(motion)),
                modifier = Modifier.align(Alignment.CenterEnd).padding(top = fittedTop)
                    .navigationBarsPadding().width(sideRailWidth).fillMaxHeight()
                    .then(heroChromeFade),
            ) {
                Row(
                    Modifier.fillMaxSize().background(chromeContainer),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prefs.settings.showFilmstrip) Filmstrip(
                        items, pagerState.currentPage, browseStripState,
                        animate = motion == MotionMode.Penuh, vertical = true, onSelect = selectPage,
                    )
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides chromeInk,
                    ) {
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) { photoActions(Modifier.fillMaxWidth()) }
                    }
                }
            }
        } else if (!pictureInPicture && !current.isVideo) {
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(GalleryMotion.chrome(motion)) + if (motion == MotionMode.Penuh)
                    slideInVertically(GalleryMotion.chrome(motion)) { it / 3 } else androidx.compose.animation.EnterTransition.None,
                exit = fadeOut(GalleryMotion.chrome(motion)) + if (motion == MotionMode.Penuh)
                    slideOutVertically(GalleryMotion.chrome(motion)) { it / 3 } else androidx.compose.animation.ExitTransition.None,
                modifier = Modifier.align(Alignment.BottomCenter).then(heroChromeFade),
            ) {
                // Filmstrip floats outside the bar; the actions live in a
                // floating capsule. Stack height equals the old bar (see
                // ViewerChromeGeometry), so bottomChromePx is unchanged.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { bottomChromePx = it.height }
                        .navigationBarsPadding()
                        .padding(
                            bottom = if (prefs.settings.showFilmstrip)
                                ViewerChromeGeometry.capsuleBottomWithFilmstrip
                            else ViewerChromeGeometry.capsuleBottomWithoutFilmstrip,
                        ),
                ) {
                    if (prefs.settings.showFilmstrip) {
                        Filmstrip(
                            items, pagerState.currentPage, browseStripState,
                            animate = motion == MotionMode.Penuh, onSelect = selectPage,
                        )
                        Spacer(Modifier.height(ViewerChromeGeometry.capsuleGap))
                    }
                    // Floating toolbar, not a stretched bar: cap and centre
                    // it on tablet/landscape (1256dp wide at 1280dp before),
                    // like Apple/Google Photos. The filmstrip above stays
                    // full width so more thumbs are reachable.
                    Box(
                        Modifier.widthIn(max = 560.dp).fillMaxWidth()
                            .align(Alignment.CenterHorizontally)
                            .padding(horizontal = 12.dp),
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalContentColor provides chromeInk,
                        ) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .height(ViewerChromeGeometry.capsuleHeight)
                                    .shadow(12.dp, PillShape, clip = false)
                                    .clip(PillShape)
                                    .background(chromeContainer)
                                    .border(0.5.dp, chromeHairline,
                                        PillShape)
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) { photoActions(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }

    if (!pictureInPicture && showShare) {
        ShareSheet(
            items = listOf(current),
            defaultMode = prefs.shareMode,
            settings = prefs.settings,
            onDismiss = { showShare = false },
            onShared = {},
        )
    }
    showCompress?.takeUnless { pictureInPicture }?.let { photo ->
        CompressPhotoDialog(item = photo, onDismiss = { showCompress = null }, onSaved = { vm.reload() })
    }
    wallpaperFallback?.takeUnless { pictureInPicture }?.let { photo ->
        com.limaraya.raya.ui.components.WallpaperDestinationDialog(
            uri = photo.uri,
            onDismiss = { wallpaperFallback = null },
            onDestination = { destination, zoom, panX, panY ->
                wallpaperFallback = null
                scope.launch {
                    val ok = setWallpaperDirect(context, photo.uri, destination, zoom, panX, panY)
                    Toast.makeText(context, if (ok)
                        t("Wallpaper set", "Wallpaper terpasang")
                    else t("Could not set wallpaper on this device", "Wallpaper tidak bisa dipasang di perangkat ini"),
                        Toast.LENGTH_SHORT).show()
                }
            },
            onSystemPicker = {
                wallpaperFallback = null
                if (!launchWallpaperCrop(context, photo.uri)) {
                    Toast.makeText(context,
                        t("Wallpaper picker is unavailable on this device.", "Pemilih wallpaper tidak tersedia di perangkat ini."),
                        Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
    showVideoEditor?.takeUnless { pictureInPicture }?.let { video ->
        VideoEditorDialog(item = video, onDismiss = { showVideoEditor = null }, onSaved = { vm.reload() })
    }
    if (!pictureInPicture && showInfo) {
        InfoSheet(
            vm = vm,
            item = current,
            confirmedMotionPhoto = motionAvailable,
            confirmedUltraHdr = hdrPhoto != null,
            onDismiss = { showInfo = false },
            onShare = {
                showInfo = false
                showShare = true
            },
            onEdit = if (current.trashed) null else ({
                showInfo = false
                if (current.isVideo) {
                    showVideoEditor = current
                } else {
                    vm.openEditor(current)
                    onOpenEditor()
                }
            }),
            onOpenRelated = onOpenRelated?.let { callback ->
                { rows, chosen -> showInfo = false; callback(rows, chosen) }
            },
            onShowInTimeline = onShowInTimeline?.let { callback ->
                { chosen -> showInfo = false; callback(chosen) }
            },
            onToggleArchive = { if (current.id >= 0) vm.toggleArchived(current) },
            onDelete = {
                showInfo = false
                if (current.id >= 0) deleteItem(listOf(current))
            },
        )
    }
}

@Composable
private fun ViewerAction(
    icon: Int,
    label: String,
    modifier: Modifier,
    actionLabel: String = label,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
    isSelected: Boolean? = null,
    onClick: () -> Unit,
) {
    val interaction = remember(label) {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    // Icon-only capsule/rail action: 48dp target, label in semantics only.
    Box(
        modifier
            .clip(PillShape)
            .pressScale(interaction, pressedScale = 0.90f)
            .then(
                if (isSelected == null) Modifier
                else Modifier.semantics { selected = isSelected },
            )
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClickLabel = actionLabel,
                onClick = onClick,
            )
            .heightIn(min = Bloom.target),
        contentAlignment = Alignment.Center,
    ) {
        RayaIcon(icon, contentDescription = label, modifier = Modifier.size(24.dp), tint = tint)
    }
}

@Composable
private fun Filmstrip(
    items: List<MediaItem>,
    currentPage: Int,
    listState: androidx.compose.foundation.lazy.LazyListState,
    animate: Boolean,
    vertical: Boolean = false,
    onSelect: (Int) -> Unit,
) {
    LaunchedEffect(currentPage, animate, vertical) {
        val visible = listState.layoutInfo.visibleItemsInfo
            .any { it.index == currentPage }
        if (!visible && items.isNotEmpty()) {
            val firstIndex = (currentPage.coerceIn(0, items.lastIndex) - 3).coerceAtLeast(0)
            if (animate && abs(listState.firstVisibleItemIndex - firstIndex) <= 12)
                listState.animateScrollToItem(firstIndex)
            else listState.scrollToItem(firstIndex)
        }
    }
    val thumbnails: LazyListScope.() -> Unit = {
        itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
            val isCurrent = index == currentPage
            Box(
                Modifier
                    .size(
                        width = ViewerChromeGeometry.filmstripThumbWidth,
                        height = ViewerChromeGeometry.filmstripThumbHeight,
                    )
                    .graphicsLayer { alpha = if (isCurrent) 1f else 0.55f }
                    .then(
                        if (isCurrent) Modifier.shadow(4.dp, RoundedCornerShape(4.dp), clip = false)
                        else Modifier,
                    )
                    .clip(RoundedCornerShape(4.dp))
                    .then(
                        if (isCurrent) {
                            Modifier.border(2.dp, Color.White, RoundedCornerShape(4.dp))
                        } else {
                            Modifier
                        },
                    )
                    .selectable(selected = isCurrent, role = Role.RadioButton) { onSelect(index) },
            ) {
                MediaThumb(
                    item = item,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = item.name,
                    cornerRadius = 4,
                    compactDuration = true,
                    animateGif = false,
                )
            }
        }
    }
    if (vertical) LazyColumn(
        state = listState,
        modifier = Modifier.width(62.dp).fillMaxHeight().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(ViewerChromeGeometry.filmstripGap),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Bloom.compactGutter, vertical = Bloom.fine),
        content = thumbnails,
    ) else LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ViewerChromeGeometry.filmstripGap),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        content = thumbnails,
    )
}

/**
 * Halaman foto: satu sistem gesture yang koheren.
 *
 * Root cause bug v0.3.1 (double-tap tidak bisa zoom out): detector
 * pan/pinch lama meng-consume SETIAP gerakan satu jari saat zoom,
 * termasuk jitter 1px di dalam tap, sehingga detector tap membatalkan
 * tap kedua dan onDoubleTap tidak pernah terpanggil saat zoom.
 * Sekarang pan/dismiss baru meng-consume sesudah jari melewati touch
 * slop; tap dan double-tap di bawah slop selalu sampai.
 *
 * Semua callback/setting dibaca lewat rememberUpdatedState: dulu
 * pointerInput(item.key) menangkap lambda lama (mis. onZoomChange
 * dengan isCurrent=false dari saat halaman masih tetangga pager),
 * sehingga kunci zoom pager bisa tidak pernah menyala.
 */
private val viewerStillDecoder = BitmapFactoryDecoder.Factory()

@Composable
private fun PhotoPage(
    item: MediaItem,
    hdrPhoto: Bitmap?,
    chromeInk: Color,
    isCurrent: Boolean,
    interactionEnabled: Boolean,
    maxZoom: Float = 6f,
    animateGif: Boolean = true,
    hapticsEnabled: Boolean = true,
    hapticIntensity: Int = 2,
    doubleTapFavorite: Boolean = false,
    onDoubleTapFavorite: () -> Unit = {},
    onTap: () -> Unit,
    onZoomChange: (Boolean) -> Unit,
    onGestureLock: (Boolean) -> Unit,
    onPinchDismiss: () -> Boolean,
    onDismissCancel: () -> Unit,
    dismissOffsetPx: () -> Float,
    dismissScaleFactor: () -> Float,
    onSwipeUp: () -> Unit,
    onDismissDrag: (Float) -> Unit,
    onDismissRelease: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Gesture values update synchronously; graphicsLayer reads them without
    // a per-frame coroutine, recomposition or stale animation state.
    val scale = remember(item.key) { mutableFloatStateOf(1f) }
    val offset = remember(item.key) { mutableStateOf(Offset.Zero) }
    var transformJob by remember(item.key) { mutableStateOf<Job?>(null) }
    val currentIsCurrent by rememberUpdatedState(isCurrent)
    val currentCanInteract by rememberUpdatedState(isCurrent && interactionEnabled)
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val mediaRevision = item.thumbnailRevisionKey()
    // Decoder dimensions are authoritative (including EXIF rotation). Metadata
    // supplies an initial fit rectangle before the full image has decoded.
    var decodedAspect by remember(item.key, mediaRevision) { mutableStateOf<Float?>(null) }
    val aspect = hdrPhoto?.let { bitmap -> bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1) }
        ?: decodedAspect ?: if (item.width > 0 && item.height > 0) item.width.toFloat() / item.height else null
    val currentAspect by rememberUpdatedState(aspect)

    val currentMaxZoom by rememberUpdatedState(maxZoom)
    val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val currentHapticIntensity by rememberUpdatedState(hapticIntensity)
    val currentDoubleTapFavorite by rememberUpdatedState(doubleTapFavorite)
    val currentOnDoubleTapFavorite by rememberUpdatedState(onDoubleTapFavorite)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnZoomChange by rememberUpdatedState(onZoomChange)
    val currentOnGestureLock by rememberUpdatedState(onGestureLock)
    val currentOnPinchDismiss by rememberUpdatedState(onPinchDismiss)
    val currentOnDismissCancel by rememberUpdatedState(onDismissCancel)
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val currentOnDismissDrag by rememberUpdatedState(onDismissDrag)
    val currentOnDismissRelease by rememberUpdatedState(onDismissRelease)

    LaunchedEffect(isCurrent) {
        if (!isCurrent) {
            transformJob?.cancel()
            scale.floatValue = 1f
            offset.value = Offset.Zero
        }
    }

    fun clampOffset(value: Offset, atScale: Float): Offset {
        val (fitW, fitH) = fittedMediaSize(containerSize.width.toFloat(), containerSize.height.toFloat(), currentAspect)
        val (x, y) = clampPanOffset(
            x = value.x,
            y = value.y,
            scale = atScale,
            containerWidth = containerSize.width.toFloat(),
            containerHeight = containerSize.height.toFloat(),
            fittedWidth = fitW,
            fittedHeight = fitH,
        )
        return Offset(x, y)
    }

    val zoomMotion by rememberUpdatedState(LocalMotionMode.current)

    fun animateTransform(targetScale: Float, targetOffset: Offset) {
        transformJob?.cancel()
        if (zoomMotion == MotionMode.Mati) {
            scale.floatValue = targetScale
            offset.value = targetOffset
            currentOnZoomChange(targetScale > ZOOMED_THRESHOLD)
        } else {
            val startScale = scale.floatValue
            val startOffset = offset.value
            currentOnZoomChange(startScale > ZOOMED_THRESHOLD || targetScale > ZOOMED_THRESHOLD)
            transformJob = scope.launch {
                Animatable(0f).animateTo(1f, motionSpec(zoomMotion)) {
                    val fraction = value.coerceIn(0f, 1f)
                    scale.floatValue = startScale + (targetScale - startScale) * fraction
                    offset.value = startOffset + (targetOffset - startOffset) * fraction
                }
                currentOnZoomChange(targetScale > ZOOMED_THRESHOLD)
            }
        }
    }

    fun snapBackToFit() { animateTransform(1f, Offset.Zero) }

    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.key, isCurrent, interactionEnabled) {
                if (!isCurrent || !interactionEnabled) return@pointerInput
                detectTapGestures(
                    onTap = { if (currentCanInteract) currentOnTap() },
                    onDoubleTap = { tap ->
                        if (!currentCanInteract) return@detectTapGestures
                        if (currentDoubleTapFavorite &&
                            scale.value <= ZOOMED_THRESHOLD
                        ) {
                            currentOnDoubleTapFavorite()
                            return@detectTapGestures
                        }
                        val target = doubleTapZoomTarget(
                            currentScale = scale.value,
                            maxZoom = currentMaxZoom,
                        )
                        if (target <= 1f) {
                            snapBackToFit()
                        } else {
                            val (fitW, fitH) = fittedMediaSize(size.width.toFloat(), size.height.toFloat(), currentAspect)
                            val (x, y) = zoomOffsetForTap(
                                tapX = tap.x, tapY = tap.y,
                                containerWidth = size.width.toFloat(),
                                containerHeight = size.height.toFloat(),
                                targetScale = target,
                                fittedWidth = fitW,
                                fittedHeight = fitH,
                            )
                            animateTransform(target, Offset(x, y))
                        }
                    },
                )
            }
            .pointerInput(item.key, isCurrent, interactionEnabled) {
                if (!isCurrent || !interactionEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    transformJob?.cancel()
                    // A new contact interrupts a snap-back animation; reset
                    // residual below-fit scale so a tiny next pinch cannot exit.
                    if (scale.floatValue < 1f) {
                        scale.floatValue = 1f
                        offset.value = Offset.Zero
                    }
                    currentOnZoomChange(scale.floatValue > ZOOMED_THRESHOLD)
                    var owner = PhotoGestureOwner.Pending
                    val startScale = scale.floatValue
                    val startOffset = offset.value
                    var lastDistance = 0f
                    var lastCentroid = Offset.Zero
                    var firstId = 0L
                    var secondId = 0L
                    var hasPair = false
                    var pinchEligible = pinchDismissStillEligible(true, startScale)
                    var infoEligible = true
                    var infoDistance = 0f
                    var pinchPairEnded = false
                    var hitZoomLimit = false
                    var pinchHaptic = false
                    var released = false
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                // An already-consumed up is normal for an
                                // unowned tap, but not a valid owned dismiss.
                                released = event.changes.none { it.isConsumed }
                                // Tracking the release sample avoids interpreting a stale
                                // high velocity as a fling after the finger pauses.
                                event.changes.firstOrNull { it.id == down.id }?.let {
                                    velocityTracker.addPosition(it.uptimeMillis, it.position)
                                }
                                if (owner != PhotoGestureOwner.Pending && owner != PhotoGestureOwner.Pager) {
                                    event.changes.forEach { it.consume() }
                                }
                                break
                            }
                            // Child/parent scroll or system input won the
                            // movement; never turn that into a photo action.
                            if (!currentCanInteract || event.changes.any {
                                    it.isConsumed && it.previousPressed && it.pressed
                                }) break
                            if (owner == PhotoGestureOwner.Pager) continue

                            if (pressed.size >= 2 && owner != PhotoGestureOwner.Info) {
                                if (owner != PhotoGestureOwner.Pinch) {
                                    if (owner == PhotoGestureOwner.Dismiss) {
                                        // Cancellation is not release: a large
                                        // swipe must never commit on second finger.
                                        currentOnDismissCancel()
                                        pinchEligible = false
                                    }
                                    owner = PhotoGestureOwner.Pinch
                                    currentOnGestureLock(true)
                                }
                                val first = pressed[0]
                                val second = pressed[1]
                                // A changed pair or a third finger invalidates both
                                // the dismissal and further geometry for this contact.
                                // Do not jump to an unrelated centroid when it drops out.
                                if (pressed.size != 2 || pinchPairEnded ||
                                    (hasPair && !samePinchPair(firstId, secondId, first.id.value, second.id.value))) {
                                    pinchEligible = false
                                    pinchPairEnded = true
                                    event.changes.forEach { it.consume() }
                                    continue
                                }
                                val centroid = (first.position + second.position) / 2f
                                val distance = (first.position - second.position).getDistance()
                                if (hasPair && lastDistance > 0f && distance > 0f) {
                                    val oldScale = scale.floatValue
                                    val raw = oldScale * (distance / lastDistance)
                                    val maxScale = currentMaxZoom.coerceAtLeast(1.5f)
                                    val newScale = raw.coerceIn(0.5f, maxScale)
                                    pinchEligible = pinchDismissStillEligible(pinchEligible, newScale)
                                    if (raw > maxScale && !hitZoomLimit && currentHapticsEnabled) {
                                        hitZoomLimit = true
                                        haptics.performHapticFeedback(com.limaraya.raya.ui.components.hapticType(
                                            currentHapticIntensity, longPress = false))
                                    }
                                    if (newScale <= PINCH_DISMISS_THRESHOLD && pinchEligible &&
                                        !pinchHaptic && currentHapticsEnabled) {
                                        pinchHaptic = true
                                        haptics.performHapticFeedback(com.limaraya.raya.ui.components.hapticType(
                                            currentHapticIntensity, longPress = false))
                                    }
                                    val (fitW, fitH) = fittedMediaSize(size.width.toFloat(), size.height.toFloat(), currentAspect)
                                    val (x, y) = pinchZoomOffset(
                                        offsetX = offset.value.x, offsetY = offset.value.y,
                                        oldScale = oldScale, newScale = newScale,
                                        oldCentroidX = lastCentroid.x, oldCentroidY = lastCentroid.y,
                                        newCentroidX = centroid.x, newCentroidY = centroid.y,
                                        containerWidth = size.width.toFloat(),
                                        containerHeight = size.height.toFloat(),
                                        fittedWidth = fitW,
                                        fittedHeight = fitH,
                                    )
                                    scale.floatValue = newScale
                                    offset.value = Offset(x, y)
                                    currentOnZoomChange(newScale > ZOOMED_THRESHOLD)
                                }
                                firstId = first.id.value
                                secondId = second.id.value
                                hasPair = true
                                lastCentroid = centroid
                                lastDistance = distance
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            if (owner == PhotoGestureOwner.Pinch || owner == PhotoGestureOwner.Info) {
                                // The last finger after a pinch stays locked.
                                // An Info swipe also stays owned, but only
                                // opens when released after a deliberate drag.
                                if (owner == PhotoGestureOwner.Pinch) {
                                    // One lifted finger is a valid pinch release;
                                    // a later replacement cannot re-start its geometry.
                                    lastDistance = 0f
                                    pinchPairEnded = true
                                } else {
                                    val infoFinger = pressed.singleOrNull()?.takeIf { it.id == down.id }
                                    if (infoFinger == null) infoEligible = false
                                    else {
                                        infoDistance = down.position.y - infoFinger.position.y
                                        velocityTracker.addPosition(infoFinger.uptimeMillis, infoFinger.position)
                                    }
                                }
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            val change = pressed.singleOrNull() ?: continue
                            if (change.id != down.id) break
                            val delta = change.positionChange()
                            val total = change.position - down.position
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            if (owner == PhotoGestureOwner.Pending) {
                                owner = photoGestureOwner(total.x, total.y, viewConfiguration.touchSlop, scale.floatValue)
                                when (owner) {
                                    PhotoGestureOwner.Dismiss -> {
                                        currentOnGestureLock(true)
                                        currentOnDismissDrag(total.y)
                                        change.consume()
                                        continue
                                    }
                                    PhotoGestureOwner.Info -> {
                                        currentOnGestureLock(true)
                                        infoDistance = -total.y
                                        change.consume()
                                        continue
                                    }
                                    PhotoGestureOwner.Pan -> currentOnGestureLock(true)
                                    else -> Unit
                                }
                            }
                            when (owner) {
                                PhotoGestureOwner.Pan -> {
                                    offset.value = clampOffset(offset.value + delta, scale.floatValue)
                                    change.consume()
                                }
                                PhotoGestureOwner.Dismiss -> {
                                    currentOnDismissDrag(delta.y)
                                    change.consume()
                                }
                                PhotoGestureOwner.Pending -> {
                                    val final = awaitPointerEvent(PointerEventPass.Final)
                                    if (final.changes.any { it.isConsumed && it.previousPressed && it.pressed }) {
                                        owner = PhotoGestureOwner.Pager
                                    }
                                }
                                else -> Unit
                            }
                        }
                        when (owner) {
                            PhotoGestureOwner.Dismiss -> if (released && currentCanInteract)
                                currentOnDismissRelease(velocityTracker.calculateVelocity().y)
                            else currentOnDismissCancel()
                            PhotoGestureOwner.Info -> {
                                if (released && currentCanInteract && infoEligible &&
                                    shouldCommitVerticalPhotoAction(
                                        infoDistance, -velocityTracker.calculateVelocity().y,
                                        64.dp.toPx(), 640.dp.toPx(), 24.dp.toPx(),
                                    )
                                ) currentOnSwipeUp()
                            }
                            PhotoGestureOwner.Pinch -> {
                                val closed = shouldDismissPinch(scale.floatValue, pinchEligible && currentCanInteract, released) &&
                                    currentOnPinchDismiss()
                                if (released && !closed && scale.floatValue < ZOOM_SNAP_BACK_THRESHOLD)
                                    snapBackToFit()
                            }
                            PhotoGestureOwner.Pan -> if (released && currentCanInteract && zoomMotion == MotionMode.Penuh) {
                                val velocity = velocityTracker.calculateVelocity()
                                if (hypot(velocity.x, velocity.y) > 240.dp.toPx())
                                    animateTransform(scale.floatValue, clampOffset(
                                        offset.value + Offset(velocity.x * .16f, velocity.y * .16f), scale.floatValue))
                            }
                            PhotoGestureOwner.Pending -> {
                                if (scale.floatValue > 1f && scale.floatValue < ZOOM_SNAP_BACK_THRESHOLD)
                                    snapBackToFit()
                            }
                            else -> Unit
                        }
                    } finally {
                        if (!released && owner == PhotoGestureOwner.Dismiss) currentOnDismissCancel()
                        if (!released && owner == PhotoGestureOwner.Pinch && currentIsCurrent)
                            animateTransform(startScale, startOffset)
                        currentOnGestureLock(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val photoMotion = LocalMotionMode.current
        val revisionKey = item.thumbnailRevisionKey()
        val animate = item.isAnimated && animateGif && photoMotion != MotionMode.Mati
        val animationKey = if (item.isAnimated) if (animate) "-animated" else "-still" else ""
        val request = remember(item.uri, item.id, revisionKey, item.rawCacheSuffix(), animationKey, photoMotion) {
            ImageRequest.Builder(context)
                .data(item.galleryImageModel(2560))
                .apply {
                    if (item.id < 0) {
                        memoryCachePolicy(CachePolicy.DISABLED)
                        diskCachePolicy(CachePolicy.DISABLED)
                    }
                }
                .apply {
                    if (item.isAnimated) {
                        if (animate) repeatCount(-1)
                        else decoderFactory(viewerStillDecoder)
                    }
                }
                // Decode dibatasi 2560px sisi terpanjang: di layar POCO
                // (1220px) itu >2x lebar layar sehingga zoom tetap
                // crisp, tapi foto 50MP tidak lagi menelan ratusan MB.
                .size(2560, 2560)
                .scale(coil3.size.Scale.FIT)
                .crossfade(false)
                .memoryCacheKey("full-${item.uri}" + revisionKey + item.rawCacheSuffix() + animationKey)
                .build()
        }
        var loadError by remember(request) { mutableStateOf(false) }
        var loadingPhoto by remember(request) { mutableStateOf(true) }
        var showLoadingPhoto by remember(request) { mutableStateOf(false) }
        LaunchedEffect(loadingPhoto, item.needsExternalDecoder, hdrPhoto != null) {
            showLoadingPhoto = false
            if (loadingPhoto && !item.needsExternalDecoder && hdrPhoto == null) {
                delay(180)
                showLoadingPhoto = true
            }
        }
        // Place the shared bound around only the fitted image, not the full
        // gesture viewport (including its empty letterbox). The outer layout
        // continues to receive full-screen gestures without changing pager size.
        val imageModifier = Modifier.fillMaxSize().layout { measurable, constraints ->
            if (constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val (fitW, fitH) = fittedMediaSize(width.toFloat(), height.toFloat(), currentAspect)
                val photo = measurable.measure(Constraints.fixed(
                    fitW.roundToInt().coerceIn(0, width), fitH.roundToInt().coerceIn(0, height)))
                layout(width, height) {
                    photo.placeRelative((width - photo.width) / 2, (height - photo.height) / 2)
                }
            } else {
                val photo = measurable.measure(constraints)
                layout(photo.width, photo.height) { photo.placeRelative(0, 0) }
            }
        }.then(modifier).graphicsLayer {
            val dragScale = if (isCurrent) dismissScaleFactor() else 1f
            scaleX = scale.value * dragScale
            scaleY = scale.value * dragScale
            translationX = offset.value.x
            translationY = offset.value.y + if (isCurrent) dismissOffsetPx() else 0f
        }
        if (hdrPhoto != null) {
            Image(hdrPhoto.asImageBitmap(), contentDescription = item.name,
                modifier = imageModifier, contentScale = ContentScale.Fit)
        } else if (!item.needsExternalDecoder) {
            AsyncImage(
                model = request, contentDescription = item.name, modifier = imageModifier,
                contentScale = ContentScale.Fit,
                onLoading = { loadingPhoto = true; loadError = false },
                onError = { loadingPhoto = false; loadError = true },
                onSuccess = { result ->
                    loadingPhoto = false
                    loadError = false
                    val image = result.result.image
                    if (image.width > 0 && image.height > 0) decodedAspect = image.width.toFloat() / image.height
                },
            )
        }
        if (showLoadingPhoto && hdrPhoto == null && !loadError)
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp), strokeWidth = 2.dp)
        if (hdrPhoto == null && (loadError || item.needsExternalDecoder)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(32.dp),
            ) {
                Text(
                    item.rawFormat ?: item.formatExt.ifEmpty { t("File", "Berkas") },
                    color = chromeInk,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (item.rawFormat != null) {
                        t(
                            "No RAW preview available. Open this file with another app.",
                            "Pratinjau RAW tidak tersedia. Buka berkas ini dengan aplikasi lain.",
                        )
                    } else if (item.needsExternalDecoder) {
                        t(
                            "Raya cannot decode this format on this device yet. " +
                                "Open it with another app, or use Share to send the original file.",
                            "Raya belum bisa membuka format ini di perangkat ini. " +
                                "Buka dengan aplikasi lain, atau pakai Bagikan untuk mengirim berkas aslinya.",
                        )
                    } else {
                        t(
                            "This photo cannot be opened. Its format may be unsupported, " +
                                "the file may be damaged, or access expired.",
                            "Foto tidak bisa dibuka. Format mungkin tidak didukung, " +
                                "berkas rusak, atau akses telah berakhir.",
                        )
                    },
                    color = chromeInk,
                )
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.Button(onClick = { openWith(context, item) }) {
                    Text(t("Open with another app", "Buka dengan aplikasi lain"))
                }
            }
        }
    }
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
private fun decodeUltraHdrPhoto(context: android.content.Context, uri: android.net.Uri): Bitmap? {
    return try {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            // Bound the display bitmap, preserving the original gain map if the decoder can.
            // A plain SDR decode is discarded rather than causing an HDR window change.
            val side = maxOf(info.size.width, info.size.height)
            val sample = ((side.toLong() + 2559L) / 2560L).toInt().coerceAtLeast(1)
            decoder.setTargetSampleSize(sample)
        }
        if (bitmap.hasGainmap()) bitmap else { bitmap.recycle(); null }
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}

@Composable
private fun MotionPhotoPlayer(uri: android.net.Uri, onStop: () -> Unit) {
    val context = LocalContext.current
    val stop by rememberUpdatedState(onStop)
    val player = remember(uri) { ExoPlayer.Builder(context).build() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) stop()
        }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) stop()
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) = stop()
            override fun onTracksChanged(tracks: Tracks) {
                if (!tracks.isEmpty && !tracks.containsType(C.TRACK_TYPE_VIDEO)) stop()
            }
        }
        lifecycle.addObserver(observer)
        player.addListener(listener)
        player.volume = 0f
        player.setMediaItem(ExoMediaItem.fromUri(uri))
        player.prepare()
        player.play()
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    AndroidView(factory = { ctx -> PlayerView(ctx).apply {
        useController = false
        this.player = player
    } }, update = { it.player = player }, onRelease = { it.player = null },
        modifier = Modifier.fillMaxSize().background(Color.Black).clickable(role = Role.Button, onClickLabel = t("Stop", "Hentikan"), onClick = onStop))
}

// Media3 marks only the shutter-color setter as unstable; keep the opt-in local.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun PlayerView.applyVideoPresentation(argb: Int, captionInset: Float) {
    setBackgroundColor(argb)
    setShutterBackgroundColor(argb)
    subtitleView?.setBottomPaddingFraction(captionInset)
}

internal fun videoPauseAction(playWhenReady: Boolean, playbackState: Int): Boolean =
    playWhenReady && (playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_READY)

@Composable
private fun VideoPage(
    vm: RayaViewModel,
    item: MediaItem,
    isCurrent: Boolean,
    autoplayEligible: Boolean,
    showNativeSurface: Boolean,
    chromeVisible: Boolean,
    presentationFullscreen: Boolean,
    browseInset: androidx.compose.ui.unit.Dp,
    overlayOpen: Boolean,
    pictureInPicture: Boolean,
    stageColor: Color,
    onTap: () -> Unit,
    onSwipeDown: () -> Unit,
    onSwipeUp: () -> Unit,
    onShowControls: () -> Unit,
    onHideControls: () -> Unit,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val prefs by vm.prefs.collectAsState()
    val settings = prefs.settings
    // pointerInput(item.key) tidak di-restart saat setting berubah;
    // baca lewat updated-state agar langkah seek dan saklar gesture
    // volume/kecerahan yang baru langsung berlaku.
    val currentSettings by rememberUpdatedState(settings)
    // isPlaying stops during buffering, but the transport action remains Pause.
    var pauseAction by remember(item.key) { mutableStateOf(false) }
    var playing by remember(item.key) { mutableStateOf(false) }
    var positionMs by remember(item.key) { mutableLongStateOf(0L) }
    var durationMs by remember(item.key) { mutableLongStateOf(item.durationMs) }
    var scrubbing by remember(item.key) { mutableStateOf(false) }
    var seekFrame by remember(item.key) { mutableStateOf<Bitmap?>(null) }
    var controllerInteraction by remember(item.key) { mutableIntStateOf(0) }
    var activeSubtitle by remember(item.key) { mutableStateOf<RayaSubtitle?>(null) }
    var tracks by remember(item.key) { mutableStateOf(Tracks.EMPTY) }
    var savedTrackParameters by remember(item.key) { mutableStateOf<TrackSelectionParameters?>(null) }
    var subtitleMenu by remember(item.key) { mutableStateOf(false) }
    var subtitleNotice by remember(item.key) { mutableStateOf<String?>(null) }
    var speedMenu by remember(item.key) { mutableStateOf(false) }
    var preferredSpeed by remember(item.key) { mutableFloatStateOf(1f) }
    var volumeOff by remember(item.key) { mutableStateOf(settings.muteVideoStart) }
    var buffering by remember(item.key) { mutableStateOf(false) }
    var started by remember(item.key) { mutableStateOf(false) }
    var autoPlayConsumed by remember(item.key) { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    val supportsPip = remember(activity) { supportsVideoPictureInPicture(activity) }
    // Only settled in-view video, opted in, foreground and not behind another
    // overlay. Never start a neighboring decoder or auto-resume after STOP.
    LaunchedEffect(autoplayEligible, overlayOpen, settings.autoplayVideo, resumed, pictureInPicture) {
        if (autoplayEligible && resumed && !pictureInPicture && !overlayOpen && settings.autoplayVideo && !autoPlayConsumed &&
            !started && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            autoPlayConsumed = true
            volumeOff = true
            started = true
        }
    }
    val accessibilityManager = remember(context) { context.getSystemService(android.view.accessibility.AccessibilityManager::class.java) }
    val actionScope = rememberCoroutineScope()
    val requestOpenControls by rememberUpdatedState(onShowControls)
    val requestHideControls by rememberUpdatedState(onHideControls)
    LaunchedEffect(isCurrent, chromeVisible, playing, scrubbing, controllerInteraction, overlayOpen, subtitleMenu, subtitleNotice, speedMenu, pictureInPicture, resumed) {
        if (isCurrent && resumed && !pictureInPicture && chromeVisible && playing && !scrubbing && !overlayOpen && !subtitleMenu &&
            subtitleNotice == null && !speedMenu && accessibilityManager?.isTouchExplorationEnabled != true
        ) {
            delay(3200)
            requestHideControls()
        }
    }
    LaunchedEffect(isCurrent, playing, pictureInPicture) {
        if (isCurrent && !pictureInPicture && !playing) requestOpenControls()
    }
    LaunchedEffect(item.uri, isCurrent, scrubbing, chromeVisible, resumed, pictureInPicture, overlayOpen) {
        seekFrame = null
        if (!isCurrent || !resumed || pictureInPicture || overlayOpen || !scrubbing || !chromeVisible) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, item.uri)
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return@withContext
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return@withContext
                if (com.limaraya.raya.data.videoFrameMaxEdge(width, height) == null) return@withContext
                snapshotFlow { positionMs / 500L * 500L }.collectLatest { position ->
                    delay(120)
                    val frame = runCatching {
                        retriever.getScaledFrameAtTime(com.limaraya.raya.data.videoFrameTimeUs(position, durationMs), MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 192, 108)
                    }.getOrNull()
                    withContext(Dispatchers.Main) { seekFrame = frame }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Unreadable or unsupported video: timestamp-only scrubbing.
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
    var indicator by remember { mutableStateOf<String?>(null) }
    var playerError by remember(item.key) { mutableStateOf<String?>(null) }
    val currentIsCurrent by rememberUpdatedState(isCurrent)

    // Player dibuat malas: halaman tetangga di pager (beyondViewport)
    // tidak ikut prepare ExoPlayer; dulu 3 player hidup bersamaan.
    var player by remember(item.key) { mutableStateOf<ExoPlayer?>(null) }
    val resumeScopeReviewing by rememberUpdatedState(LocalMediaScopeReview.current)
    val pipCandidate = videoAutoPictureInPictureAllowed(
        isCurrent = isCurrent && resumed,
        playing = playing,
        obstructed = overlayOpen || subtitleMenu || speedMenu || subtitleNotice != null ||
            scrubbing || resumeScopeReviewing || pictureInPicture,
        privacyProtected = settings.appLock || settings.blockScreenshotApp,
        supported = supportsPip,
    )
    DisposableEffect(item.key, pipCandidate) {
        if (pipCandidate) vm.pipVideo = item
        else if (vm.pipVideo?.key == item.key) vm.pipVideo = null
        onDispose { if (vm.pipVideo?.key == item.key) vm.pipVideo = null }
    }
    var resumeSession by remember(item.key) { mutableStateOf<VideoResumeSession?>(null) }
    var resumeSource by remember(item.key) { mutableStateOf<VideoResumeSource?>(null) }
    var resumeAttempted by remember(item.key) { mutableStateOf(false) }
    var resumeReady by remember(item.key) { mutableStateOf(false) }
    fun resumeAuthorized(source: VideoResumeSource): Boolean {
        val livePrefs = vm.prefs.value
        if (!livePrefs.settings.resumeVideos || resumeScopeReviewing) return false
        val live = vm.items.value.firstOrNull { it.key == source.uriKey } ?: return false
        return live.videoResumeSource() == source && inVisibleLibrary(
            live.key, live.bucketId, live.trashed, livePrefs.hiddenBuckets, livePrefs.archived,
        )
    }
    fun checkpoint(active: ExoPlayer, completed: Boolean = false) {
        val source = resumeSource ?: return
        val session = resumeSession ?: return
        if ((!resumeReady && !completed) || (playerError != null && !completed) || !resumeAuthorized(source)) return
        val duration = active.duration.takeIf { it > 0L } ?: durationMs
        VideoResumeStore.checkpoint(context, session, active.currentPosition, duration, completed)
    }
    fun setVideoSubtitle(exo: ExoPlayer, subtitle: RayaSubtitle?, targetMs: Long = exo.currentPosition) {
        val continuePlaying = exo.playWhenReady
        activeSubtitle = subtitle
        // Overrides belong to the previous media item's track groups.
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .apply { if (subtitle != null) setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false) }
            .build()
        val source = ExoMediaItem.Builder().setUri(item.uri).apply {
            if (subtitle != null) setSubtitleConfigurations(listOf(subtitle.configuration()))
        }.build()
        exo.setMediaItem(source, targetMs.coerceAtLeast(0L))
        exo.prepare()
        exo.playWhenReady = continuePlaying
    }
    val pickerHost = LocalRayaDocumentPicker.current
    // Pager neighbors are composed too. They must never consume this result.
    val subtitleOwner = remember(item.key) { subtitlePickerOwner(item.key) }
    if (isCurrent) RayaPickerResultEffect(subtitleOwner) { returned ->
        val selected = returned.uri
        if (selected != null && isCurrent) actionScope.launch {
            val subtitle = readRayaSubtitle(context, selected)
            if (!currentIsCurrent || pickerHost?.canProcess(returned.request) != true) return@launch
            if (subtitle == null) {
                subtitleNotice = t("That subtitle is unreadable or unsupported.", "Subtitle tidak bisa dibaca atau formatnya belum didukung.")
            } else {
                // The document picker can stop this Activity and release the
                // decoder. Keep the selected subtitle even if no player survives.
                activeSubtitle = subtitle
                savedTrackParameters = savedTrackParameters?.buildUpon()
                    ?.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    ?.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    ?.build()
                playerError = null
                player?.let { setVideoSubtitle(it, subtitle) }
            }
        }
    }
    LaunchedEffect(isCurrent, started) {
        if (isCurrent && started && player == null) {
            playerError = null
            resumeReady = false
            resumeSession = null
            resumeSource = null
            val source = item.videoResumeSource()
            if (source != null && resumeAuthorized(source)) {
                val session = VideoResumeStore.lookup(context, source)
                // Lookup suspends; never start a now-inactive/revoked decoder.
                if (!currentIsCurrent || resumeScopeReviewing ||
                    vm.items.value.none { it.key == source.uriKey }
                ) {
                    started = false
                    return@LaunchedEffect
                }
                if (session != null && resumeAuthorized(source)) {
                    resumeSession = session
                    resumeSource = source
                    if (!resumeAttempted && positionMs == 0L) session.positionMs?.let { previous ->
                        positionMs = previous
                        indicator = t("Continue from ${formatDuration(previous)}",
                            "Lanjut dari ${formatDuration(previous)}")
                    }
                }
            }
            // ON_STOP can invalidate a suspended lookup before Compose cancels
            // this effect. A paused host must not acquire a fresh decoder either.
            if (!started || !currentIsCurrent ||
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            ) {
                started = false
                return@LaunchedEffect
            }
            resumeAttempted = true
            val exo = ExoPlayer.Builder(context)
                .setAudioAttributes(AudioAttributes.DEFAULT, true)
                .setHandleAudioBecomingNoisy(true)
                .build()
            exo.addListener(object : Player.Listener {
                override fun onEvents(sourcePlayer: Player, events: Player.Events) {
                    if (player === exo) pauseAction = videoPauseAction(exo.playWhenReady, exo.playbackState)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (!playWhenReady && player === exo) checkpoint(exo)
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int,
                ) {
                    if (!scrubbing) positionMs = newPosition.positionMs.coerceAtLeast(0L)
                    if (player === exo && reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                        exo.repeatMode == Player.REPEAT_MODE_ONE && oldPosition.positionMs > newPosition.positionMs
                    ) checkpoint(exo, completed = true)
                }

                override fun onPlaybackStateChanged(state: Int) {
                    buffering = state == Player.STATE_IDLE || state == Player.STATE_BUFFERING
                    if (state == Player.STATE_READY) {
                        playerError = null
                        durationMs = exo.duration.coerceAtLeast(0)
                        resumeReady = durationMs > 0L
                    }
                    if (state == Player.STATE_ENDED) {
                        playing = false
                        positionMs = durationMs
                        if (player === exo) checkpoint(exo, completed = true)
                    }
                }

                override fun onTracksChanged(current: Tracks) { tracks = current }

                override fun onPlayerError(
                    error: androidx.media3.common.PlaybackException,
                ) {
                    if (activeSubtitle != null) {
                        subtitleNotice = t("Couldn't load that subtitle. The video has no added file now.", "Subtitle gagal dimuat. Video kembali tanpa file tambahan.")
                        setVideoSubtitle(exo, null, positionMs)
                        return
                    }
                    playing = false
                    buffering = false
                    playerError = t(
                        "This video cannot be played. The file may be " +
                            "damaged, deleted, or in a format this " +
                            "device does not support.",
                        "Video tidak bisa diputar. Berkas " +
                            "mungkin rusak, sudah dihapus, atau formatnya " +
                            "tidak didukung perangkat.",
                    )
                }
            })
            savedTrackParameters?.let { exo.trackSelectionParameters = it }
            exo.setMediaItem(ExoMediaItem.Builder().setUri(item.uri).apply {
                activeSubtitle?.let { setSubtitleConfigurations(listOf(it.configuration())) }
            }.build(), positionMs.takeUnless { durationMs > 0 && it >= durationMs } ?: 0)
            exo.setPlaybackSpeed(preferredSpeed)
            exo.repeatMode = if (settings.loopVideo) {
                Player.REPEAT_MODE_ONE
            } else {
                Player.REPEAT_MODE_OFF
            }
            exo.volume = if (volumeOff) 0f else 1f
            buffering = true
            player = exo
            exo.prepare()
            exo.play()
        }
    }
    // Releasing on page exit and on host stop gives the decoder back promptly.
    // The next explicit Play resumes the remembered position, not stale autoplay.
    fun releaseCurrentPlayer() {
        val leaving = player
        player = null
        if (leaving != null) {
            checkpoint(leaving, completed = leaving.playbackState == Player.STATE_ENDED)
            positionMs = leaving.currentPosition.coerceAtLeast(0L)
            savedTrackParameters = leaving.trackSelectionParameters
            leaving.release()
        }
        resumeSession = null
        resumeSource = null
        resumeReady = false
        started = false
        buffering = false
        playing = false
        pauseAction = false
        tracks = Tracks.EMPTY
        scrubbing = false
        seekFrame = null
        subtitleMenu = false
        speedMenu = false
        if (vm.pipVideo?.key == item.key) vm.pipVideo = null
    }
    DisposableEffect(item.key, isCurrent) {
        onDispose { if (isCurrent) releaseCurrentPlayer() }
    }
    var appliedMuteStart by remember(item.key) { mutableStateOf(settings.muteVideoStart) }
    LaunchedEffect(settings.muteVideoStart) {
        if (appliedMuteStart != settings.muteVideoStart) {
            appliedMuteStart = settings.muteVideoStart
            volumeOff = settings.muteVideoStart
            player?.volume = if (volumeOff) 0f else 1f
        }
    }
    // Perubahan pengaturan loop berlaku tanpa membuat ulang player.
    LaunchedEffect(player, settings.loopVideo) {
        player?.repeatMode = if (settings.loopVideo) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
    }
    DisposableEffect(isCurrent, playing, settings.keepScreenOnVideo, pictureInPicture, resumed) {
        val window = activity?.window
        val ownsKeepScreen = isCurrent && resumed && !pictureInPicture && playing && settings.keepScreenOnVideo
        if (ownsKeepScreen) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            // Neighbor pages do not own this flag and cannot clear the
            // active video's request when a pager composition is recycled.
            if (ownsKeepScreen) window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    var originalBrightness by remember(item.key) { mutableStateOf<Float?>(null) }
    fun restoreBrightness() {
        val original = originalBrightness ?: return
        val window = activity?.window ?: return
        val attrs = window.attributes
        attrs.screenBrightness = original
        window.attributes = attrs
        originalBrightness = null
    }
    var wasPlayingBeforePause by remember(item.key) { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner, isCurrent) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    resumed = false
                    if (isCurrent) restoreBrightness()
                    // Masuk PiP juga memicu ON_PAUSE; jangan jeda di sana.
                    val inPip = activity?.isInPictureInPictureMode == true
                    if (isCurrent && !inPip) {
                        wasPlayingBeforePause = player?.let {
                            videoPauseAction(it.playWhenReady, it.playbackState)
                        } == true
                        player?.pause()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    resumed = false
                    if (isCurrent) restoreBrightness()
                    // A visible picture-in-picture Activity stays STARTED. Once
                    // stopped, release media resources and require a new Play.
                    if (isCurrent) releaseCurrentPlayer()
                    wasPlayingBeforePause = false
                }
                Lifecycle.Event.ON_RESUME -> {
                    resumed = true
                    if (isCurrent && wasPlayingBeforePause) player?.play()
                    wasPlayingBeforePause = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(isCurrent, playing, scrubbing, player, chromeVisible) {
        val active = player ?: return@LaunchedEffect
        if (!isCurrent || scrubbing || !chromeVisible) return@LaunchedEffect
        positionMs = active.currentPosition
        while (playing) {
            delay(250)
            if (player !== active || !playing || scrubbing) break
            positionMs = active.currentPosition
        }
    }
    LaunchedEffect(isCurrent, playing, scrubbing, player) {
        val active = player ?: return@LaunchedEffect
        if (!isCurrent || scrubbing) return@LaunchedEffect
        while (playing) {
            delay(15_000)
            if (player !== active || !playing || scrubbing) break
            checkpoint(active)
        }
    }
    // Do not retain a scrub preview or window brightness after leaving
    // the interactive video surface (including system PiP).
    LaunchedEffect(isCurrent, resumed, chromeVisible, pictureInPicture, overlayOpen, player) {
        if (!isCurrent || !resumed || !chromeVisible || pictureInPicture || overlayOpen) {
            if (scrubbing) player?.let { positionMs = it.currentPosition.coerceAtLeast(0L) }
            scrubbing = false
            seekFrame = null
        }
        if (isCurrent && pictureInPicture) restoreBrightness()
    }
    DisposableEffect(isCurrent, activity) {
        onDispose { if (isCurrent) restoreBrightness() }
    }
    LaunchedEffect(indicator) {
        if (indicator != null) {
            delay(750)
            indicator = null
        }
    }

    fun nudge(delta: Long) {
        val active = player ?: return
        if (durationMs <= 0L) return
        active.seekTo((active.currentPosition + delta).coerceIn(0L, durationMs))
        controllerInteraction++
    }
    fun togglePlay() {
        val active = player ?: run {
            if (!started) {
                autoPlayConsumed = true
                started = true
                controllerInteraction++
            }
            return
        }
        if (videoPauseAction(active.playWhenReady, active.playbackState)) {
            active.pause()
        } else {
            if (active.playbackState == Player.STATE_ENDED) active.seekTo(0)
            if (playerError != null) { playerError = null; active.prepare() }
            active.play()
        }
        controllerInteraction++
    }
    val videoFocus = remember { FocusRequester() }
    val keyboardConnected =
        LocalConfiguration.current.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY
    val keyboardMode = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    LaunchedEffect(keyboardConnected, keyboardMode, isCurrent, overlayOpen, subtitleMenu, speedMenu, subtitleNotice, pictureInPicture) {
        if (keyboardConnected && keyboardMode && isCurrent && !pictureInPicture && !overlayOpen &&
            !subtitleMenu && !speedMenu && subtitleNotice == null
        )
            videoFocus.requestFocus()
    }
    val videoKeys = if (keyboardConnected) Modifier.focusRequester(videoFocus).onKeyEvent { event ->
        if (!isCurrent || pictureInPicture || overlayOpen || subtitleMenu || speedMenu || subtitleNotice != null ||
            event.type != KeyEventType.KeyUp || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed
        ) return@onKeyEvent false
        when (event.key) {
            Key.Spacebar, Key.K -> { togglePlay(); true }
            Key.DirectionLeft, Key.J -> {
                nudge(-settings.seekStepSeconds * 1000L)
                true
            }
            Key.DirectionRight, Key.L -> {
                nudge(settings.seekStepSeconds * 1000L)
                true
            }
            Key.F -> { onFullscreen(); true }
            Key.M -> {
                player?.let { active ->
                    volumeOff = !volumeOff
                    active.volume = if (volumeOff) 0f else 1f
                    controllerInteraction++
                }
                true
            }
            else -> false
        }
    }.focusable() else Modifier
    val currentVideoTap by rememberUpdatedState(onTap)
    val currentVideoSwipeDown by rememberUpdatedState(onSwipeDown)
    val currentVideoSwipeUp by rememberUpdatedState(onSwipeUp)
    val currentVideoGestureEnabled by rememberUpdatedState(
        isCurrent && resumed && !pictureInPicture && !overlayOpen && !subtitleMenu && !speedMenu && subtitleNotice == null
    )
    val videoHaptics = LocalHapticFeedback.current
    var viewportPx by remember { mutableIntStateOf(0) }
    var bottomControlsPx by remember { mutableIntStateOf(0) }
    val captionMarginPx = with(LocalDensity.current) { 8.dp.toPx() }
    val subtitleInset = videoCaptionBottomFraction(
        viewportPx, bottomControlsPx, captionMarginPx, chromeVisible && !overlayOpen,
    )

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { viewportPx = it.height }
            .then(videoKeys)
            .pointerInput(item.key) {
                detectTapGestures(
                    onTap = { if (currentVideoGestureEnabled) currentVideoTap() },
                    onDoubleTap = { tap ->
                        if (!currentVideoGestureEnabled || player == null || durationMs <= 0L)
                            return@detectTapGestures
                        val stepMs = currentSettings.seekStepSeconds * 1000L
                        val delta = if (tap.x < size.width / 2) -stepMs else stepMs
                        player?.seekTo(
                            ((player?.currentPosition ?: 0L) + delta)
                                .coerceIn(0, durationMs.coerceAtLeast(0)),
                        )
                        controllerInteraction++
                        val direction = if (delta < 0) "−" else "+"
                        indicator = t(
                            "$direction${currentSettings.seekStepSeconds}s",
                            "$direction${currentSettings.seekStepSeconds} dtk",
                        )
                    },
                )
            }
            .pointerInput(item.key) {
                // Geser vertikal: kiri = kecerahan, kanan = volume.
                val audio = context.getSystemService(AudioManager::class.java)
                var volumeRemainder = 0f
                var maxVolume: Int? = null
                fun adjust(brightness: Boolean, dragAmount: Float) {
                    if (brightness) {
                        val window = activity?.window
                        if (window != null) {
                            val attrs = window.attributes
                            if (originalBrightness == null) {
                                originalBrightness = attrs.screenBrightness
                            }
                            val current = if (attrs.screenBrightness < 0) {
                                android.provider.Settings.System.getInt(
                                    context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, 128,
                                ).coerceIn(0, 255) / 255f
                            } else attrs.screenBrightness
                            val next = (current - dragAmount / size.height.coerceAtLeast(1).toFloat())
                                .coerceIn(0.02f, 1f)
                            attrs.screenBrightness = next
                            window.attributes = attrs
                            indicator = t("Brightness ${(next * 100).toInt()}%", "Kecerahan ${(next * 100).toInt()}%")
                        }
                    } else if (audio != null) {
                        // Query the range once per gesture. Read the actual volume
                        // only when crossing a step, not on every pointer event.
                        val max = maxVolume ?: run {
                            if (audio.isVolumeFixed) 0 else audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        }.also { maxVolume = it }
                        if (max <= 0) return
                        // Akumulasi: dragAmount per event kecil, dulu
                        // (-drag/60).toInt() hampir selalu 0.
                        volumeRemainder += -dragAmount * max / size.height.coerceAtLeast(1).toFloat()
                        val step = volumeRemainder.toInt()
                        if (step != 0) {
                            volumeRemainder -= step
                            val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val next = (current + step).coerceIn(0, max)
                            try {
                                if (next != current) audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                indicator = "Volume ${next * 100 / max}%"
                            } catch (_: SecurityException) {
                                maxVolume = 0
                                indicator = t("Volume locked", "Volume terkunci")
                            }
                        }
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val edge = minOf(size.width * .28f, 140.dp.toPx())
                    val brightness = down.position.x <= edge && currentSettings.gestureBrightness
                    val volume = down.position.x >= size.width - edge && currentSettings.gestureVolume
                    val edgeAction = brightness || volume
                    if (!currentVideoGestureEnabled) return@awaitEachGesture
                    volumeRemainder = 0f
                    maxVolume = null
                    var verticalOwned = false
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!currentVideoGestureEnabled || change.isConsumed ||
                            event.changes.any { it.id != down.id && it.pressed }) break
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed) {
                            // Central vertical gesture navigates only on a deliberate
                            // release. Horizontal paging and edge controls keep their owners.
                            if (verticalOwned && !edgeAction) {
                                val deltaY = change.position.y - down.position.y
                                val direction = if (deltaY < 0f) -1f else 1f
                                val sensitivity = currentSettings.swipeDownSensitivity.coerceAtLeast(.2f)
                                val distance = if (direction > 0f) 112.dp.toPx() / sensitivity else 64.dp.toPx()
                                val velocity = if (direction > 0f) 760.dp.toPx() / sensitivity else 640.dp.toPx()
                                if (shouldCommitVerticalPhotoAction(
                                        deltaY * direction, velocityTracker.calculateVelocity().y * direction,
                                        distance, velocity, 24.dp.toPx(),
                                    )
                                ) {
                                    if (currentSettings.haptics) videoHaptics.performHapticFeedback(
                                        com.limaraya.raya.ui.components.hapticType(
                                            currentSettings.hapticIntensity, longPress = true,
                                        ),
                                    )
                                    if (direction > 0f) currentVideoSwipeDown() else currentVideoSwipeUp()
                                }
                                change.consume()
                            }
                            break
                        }
                        if (!verticalOwned) {
                            val delta = change.position - down.position
                            if (delta.getDistance() <= viewConfiguration.touchSlop) continue
                            if (kotlin.math.abs(delta.y) <= kotlin.math.abs(delta.x) * 1.4f) break
                            verticalOwned = true
                            if (edgeAction) {
                                val over = delta.y - kotlin.math.sign(delta.y) * viewConfiguration.touchSlop
                                adjust(brightness, over)
                            }
                        } else if (edgeAction) adjust(brightness, change.positionChange().y)
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Poster thumbnail selalu di belakang pemutar dan dialah yang
        // ikut shared-element. Dulu modifier shared menempel di
        // AndroidView/PlayerView: surface tidak bisa morph, hasilnya
        // frame hitam berkedip saat back dari video.
        // Provider thumbnails are bounded and can be center-cropped by
        // the provider itself. Keep the presentation box at the video's
        // known aspect ratio so it no longer stretches/crops to the screen.
        val posterAspect = if (item.width > 0 && item.height > 0)
            (item.width.toFloat() / item.height).coerceIn(.1f, 10f) else 16f / 9f
        MediaThumb(
            item = item,
            modifier = Modifier.aspectRatio(posterAspect),
            imageModifier = modifier,
            contentDescription = item.name,
            cornerRadius = 0,
            showDurationBadge = false,
            sizePx = 720,
        )
        if (isCurrent && player != null && showNativeSurface) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                    }
                },
                update = { view ->
                    view.applyVideoPresentation(stageColor.toArgb(), subtitleInset)
                    view.player = player
                },
                onRelease = { view -> view.player = null },
                modifier = Modifier.fillMaxSize(),
            )
            playerError?.takeUnless { pictureInPicture }?.let { message ->
                Column(
                    Modifier.padding(16.dp).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xDE16181D)).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(message, color = Color.White)
                    TextButton(onClick = { openWith(context, item) }) {
                        Text(t("Open with another app", "Buka dengan aplikasi lain"), color = Color.White)
                    }
                    TextButton(onClick = {
                        playerError = null
                        player?.prepare()
                        player?.play()
                    }) { Text(t("Retry", "Coba lagi"), color = Color.White) }
                }
            }
        }

        indicator?.takeUnless { pictureInPicture }?.let { text ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }

        if (isCurrent && !pictureInPicture && buffering && playerError == null && (!chromeVisible || player == null)) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (isCurrent && !pictureInPicture && chromeVisible && !overlayOpen) {
            val exo = player
            val stepMs = settings.seekStepSeconds * 1000L
            val shortViewport = LocalConfiguration.current.screenHeightDp < 380
            val playSize = if (shortViewport) 56.dp else 68.dp
            val navInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
            if (!scrubbing && playerError == null) Row(
                Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(if (shortViewport) 10.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoControl(
                    R.drawable.ic_raya_player_seek_back, t("Back ${settings.seekStepSeconds} seconds", "Mundur ${settings.seekStepSeconds} detik"),
                    enabled = exo != null && durationMs > 0L, onClick = { nudge(-stepMs) },
                )
                IconButton(
                    onClick = ::togglePlay,
                    enabled = !started || exo != null,
                    modifier = Modifier.size(playSize).clip(CircleShape).background(Color(0xEEFCFCFF)),
                ) {
                    RayaIcon(
                        if (pauseAction) R.drawable.ic_raya_pause_regular else R.drawable.ic_raya_play_regular,
                        contentDescription = if (pauseAction) t("Pause", "Jeda") else t("Play", "Putar"),
                        modifier = Modifier.size(if (shortViewport) 27.dp else 32.dp),
                        tint = Color(0xFF141519),
                    )
                }
                VideoControl(
                    R.drawable.ic_raya_player_seek_forward, t("Forward ${settings.seekStepSeconds} seconds", "Maju ${settings.seekStepSeconds} detik"),
                    enabled = exo != null && durationMs > 0L, onClick = { nudge(stepMs) },
                )
            }

            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .onSizeChanged { bottomControlsPx = it.height }
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000), Color(0xEF000000))))
                    .then(if (browseInset > 0.dp) Modifier.padding(bottom = browseInset) else Modifier.windowInsetsPadding(navInsets))
                    .padding(horizontal = if (shortViewport) 18.dp else 12.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (scrubbing) Column(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xEA17191E)).padding(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    seekFrame?.let { frame ->
                        Image(
                            frame.asImageBitmap(), contentDescription = null,
                            modifier = Modifier.size(
                                width = if (shortViewport) 116.dp else 144.dp,
                                height = if (shortViewport) 65.dp else 81.dp,
                            ),
                            contentScale = ContentScale.Fit,
                        )
                    }
                    Text(formatDuration(positionMs), color = Color.White, fontSize = 12.sp)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text(formatDuration(positionMs), color = Color.White, fontSize = 11.sp, maxLines = 1)
                    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                    CinemaScrub(
                        progress,
                        timestamp = t("${formatDuration(positionMs)} of ${formatDuration(durationMs)}",
                            "${formatDuration(positionMs)} dari ${formatDuration(durationMs)}"),
                        enabled = exo != null && durationMs > 0,
                        onScrub = { fraction ->
                            scrubbing = true
                            positionMs = (fraction * durationMs).toLong()
                        },
                        onSeek = {
                            exo?.seekTo(positionMs)
                            scrubbing = false
                            controllerInteraction++
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Text(formatDuration(durationMs), color = Color.White.copy(alpha = .8f), fontSize = 11.sp, maxLines = 1)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VideoControl(
                            R.drawable.ic_raya_player_cc, t("Audio tracks and subtitles", "Trek audio dan subtitle"),
                            enabled = exo != null, onClick = { subtitleMenu = true },
                            tint = if (tracks.isTypeSelected(C.TRACK_TYPE_TEXT))
                                Color(0xFFACD5FF) else Color.White,
                        )
                        Box {
                            TextButton(onClick = { speedMenu = true }, enabled = exo != null) {
                                val speed = java.text.NumberFormat.getNumberInstance(
                                    java.util.Locale.forLanguageTag(t("en-US", "id-ID")),
                                ).apply { maximumFractionDigits = 2 }.format(preferredSpeed)
                                Text(
                                    "${speed}×", color = Color.White,
                                    modifier = Modifier.semantics {
                                        contentDescription = t("Playback speed $speed", "Kecepatan putar $speed")
                                    },
                                )
                            }
                            RayaDropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                                    RayaDropdownMenuItem(
                                        text = { Text(if (speed == 1f) t("Normal (1×)", "Normal (1×)") else "${speed}×") },
                                        onClick = {
                                            preferredSpeed = speed
                                            exo?.setPlaybackSpeed(speed)
                                            speedMenu = false
                                            controllerInteraction++
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VideoControl(
                            if (volumeOff) R.drawable.ic_raya_player_volume_off else R.drawable.ic_raya_player_volume,
                            if (volumeOff) t("Unmute", "Nyalakan suara") else t("Mute", "Senyapkan"),
                            enabled = exo != null,
                            onClick = {
                                volumeOff = !volumeOff
                                exo?.volume = if (volumeOff) 0f else 1f
                                controllerInteraction++
                            },
                        )
                        if (!prefs.settings.appLock && !prefs.settings.blockScreenshotApp && supportsPip && activity != null) {
                            VideoControl(
                                R.drawable.ic_raya_picture_in_picture_regular, t("Picture in picture", "Gambar dalam gambar"),
                                enabled = exo != null && playerError == null,
                                onClick = {
                                    val videoSize = exo?.videoSize
                                    val w = videoSize?.width?.takeIf { it > 0 } ?: item.width
                                    val h = videoSize?.height?.takeIf { it > 0 } ?: item.height
                                    if (!enterVideoPictureInPicture(activity, w, h)) {
                                        Toast.makeText(context,
                                            t("Picture-in-picture is unavailable.", "Gambar dalam gambar tidak tersedia."),
                                            Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                        }
                        VideoControl(
                            if (presentationFullscreen) R.drawable.ic_raya_player_fullscreen_exit else R.drawable.ic_raya_player_fullscreen,
                            if (presentationFullscreen) t("Exit fullscreen", "Keluar layar penuh") else t("Fullscreen", "Layar penuh"),
                            enabled = true,
                            onClick = onFullscreen,
                        )
                    }
                }
            }
        }
    }

    val subtitlePlayer = player
    if (isCurrent && !pictureInPicture && subtitleMenu && subtitlePlayer != null) {
        RayaAlertDialog(
            onDismissRequest = { subtitleMenu = false },
            title = { Text(t("Audio and subtitles", "Audio dan subtitle")) },
            text = {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val embedded = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                    val parameters = subtitlePlayer.trackSelectionParameters
                    val disabled = C.TRACK_TYPE_TEXT in parameters.disabledTrackTypes
                    val manual = parameters.overrides.values.any { it.type == C.TRACK_TYPE_TEXT }
                    Text(t("Subtitles", "Subtitle"), style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() })
                    activeSubtitle?.let {
                        Text(
                            t("External subtitle", "Subtitle eksternal"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            it.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Column(Modifier.selectableGroup()) {
                        SubtitleChoice(t("Off", "Mati"), selected = disabled) {
                            subtitlePlayer.trackSelectionParameters = subtitlePlayer.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                            subtitleMenu = false
                        }
                        SubtitleChoice(t("Automatic", "Otomatis"), selected = !disabled && !manual) {
                            subtitlePlayer.trackSelectionParameters = subtitlePlayer.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
                            subtitleMenu = false
                        }
                        embedded.forEachIndexed { groupIndex, group ->
                            for (index in 0 until group.length) {
                                if (!group.isTrackSupported(index)) continue
                                val format = group.getTrackFormat(index)
                                val title = format.label ?: format.language?.takeUnless { it == "und" }
                                    ?.let { java.util.Locale.forLanguageTag(it).displayLanguage.takeIf(String::isNotBlank) }
                                    ?: t("Track ${groupIndex + 1}.${index + 1}", "Trek ${groupIndex + 1}.${index + 1}")
                                SubtitleChoice(title, selected = !disabled && manual && group.isTrackSelected(index)) {
                                    subtitlePlayer.trackSelectionParameters = subtitlePlayer.trackSelectionParameters
                                        .buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index)).build()
                                    subtitleMenu = false
                                }
                            }
                        }
                    }
                    if (activeSubtitle != null) {
                        TextButton(onClick = { setVideoSubtitle(subtitlePlayer, null); subtitleMenu = false }) {
                            Text(t("Remove subtitle file", "Lepas file subtitle"))
                        }
                    }
                    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                    if (audioGroups.any { group -> (0 until group.length).any { group.isTrackSupported(it) } }) {
                        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Text(t("Audio tracks", "Trek audio"), style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.semantics { heading() })
                        val audioManual = parameters.overrides.values.any { it.type == C.TRACK_TYPE_AUDIO }
                        Column(Modifier.selectableGroup()) {
                            SubtitleChoice(t("Automatic", "Otomatis"), selected = !audioManual) {
                                subtitlePlayer.trackSelectionParameters = subtitlePlayer.trackSelectionParameters
                                    .buildUpon().clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false).build()
                                subtitleMenu = false
                            }
                            audioGroups.forEachIndexed { groupIndex, group ->
                                for (index in 0 until group.length) {
                                    if (!group.isTrackSupported(index)) continue
                                    val format = group.getTrackFormat(index)
                                    val label = format.label?.takeIf(String::isNotBlank)
                                        ?: format.language?.takeUnless { it == "und" }
                                            ?.let { java.util.Locale.forLanguageTag(it).displayLanguage.takeIf(String::isNotBlank) }
                                        ?: t("Track ${groupIndex + 1}.${index + 1}", "Trek ${groupIndex + 1}.${index + 1}")
                                    SubtitleChoice(label, selected = audioManual && group.isTrackSelected(index)) {
                                        subtitlePlayer.trackSelectionParameters = subtitlePlayer.trackSelectionParameters
                                            .buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index)).build()
                                        subtitleMenu = false
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    subtitleMenu = false
                    if (pickerHost?.launch(
                        subtitleOwner, RayaDocumentKind.Open,
                        mimeTypes = arrayOf("*/*"),
                    ) != true) {
                        subtitleNotice = t("Couldn't open the file picker.", "Pemilih file tidak bisa dibuka.")
                    }
                }) { Text(if (activeSubtitle == null) t("Add file", "Tambah file") else t("Replace file", "Ganti file")) }
            },
            dismissButton = {
                TextButton(onClick = { subtitleMenu = false }) { Text(t("Close", "Tutup")) }
            },
        )
    }
    if (isCurrent && !pictureInPicture) subtitleNotice?.let { note ->
        RayaAlertDialog(
            onDismissRequest = { subtitleNotice = null },
            title = { Text(t("Subtitle file", "File subtitle")) },
            text = { Text(note) },
            confirmButton = { TextButton(onClick = { subtitleNotice = null }) { Text(t("OK", "Oke")) } },
        )
    }
}

@Composable
private fun SubtitleChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun VideoControl(
    icon: Int,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    IconButton(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.size(48.dp),
    ) {
        RayaIcon(icon, label, Modifier.size(Bloom.icon), tint = tint.copy(alpha = if (enabled) 1f else .45f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CinemaScrub(
    progress: Float,
    timestamp: String,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onSeek: () -> Unit,
    modifier: Modifier,
) {
    val progressInk = if (enabled) Color(0xFFC6E0FD) else Color.White.copy(alpha = .36f)
    val slider = rememberSliderState()
    SideEffect { slider.value = progress }
    Slider(
        state = slider,
        enabled = enabled,
        onValueChange = { value ->
            slider.value = value
            onScrub(value)
        },
        onValueChangeFinished = onSeek,
        modifier = modifier.height(48.dp).semantics {
            contentDescription = t("Playback position", "Posisi putar")
            stateDescription = timestamp
        },
        thumb = {
            Box(Modifier.size(12.dp).clip(CircleShape).background(progressInk))
        },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val center = size.height / 2f
                val stroke = 3.dp.toPx()
                val start = Offset(0f, center)
                drawLine(Color.White.copy(alpha = .34f), start, Offset(size.width, center), stroke, StrokeCap.Round)
                if (state.value > 0f) {
                    drawLine(progressInk, start, Offset(size.width * state.value, center), stroke, StrokeCap.Round)
                }
            }
        },
    )
}
