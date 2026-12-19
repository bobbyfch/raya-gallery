package com.limaraya.raya.feature.viewer

import com.limaraya.raya.data.t

import android.app.Activity
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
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
import coil3.gif.repeatCount
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaInfo
import com.limaraya.raya.data.AiConfidence
import com.limaraya.raya.data.DoubleTapAction
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MediaOps
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.fullDateLabel
import com.limaraya.raya.data.ZOOMED_THRESHOLD
import com.limaraya.raya.data.ZOOM_SNAP_BACK_THRESHOLD
import com.limaraya.raya.data.clampPanOffset
import com.limaraya.raya.data.doubleTapZoomTarget
import com.limaraya.raya.data.pinchZoomOffset
import com.limaraya.raya.data.readMediaInfo
import com.limaraya.raya.data.videoPosterSharedElementEnabled
import com.limaraya.raya.data.viewerSharedElementEnabled
import com.limaraya.raya.data.zoomOffsetForTap
import com.limaraya.raya.ui.components.GlassSurface
import com.limaraya.raya.ui.components.NativeIconAction
import com.limaraya.raya.ui.components.NativeActionRow
import com.limaraya.raya.ui.components.AiBrandMark
import com.limaraya.raya.feature.tools.CompressPhotoDialog
import com.limaraya.raya.feature.privacy.SensitivePreviewState
import com.limaraya.raya.feature.privacy.SensitivePreviewCover
import com.limaraya.raya.feature.privacy.rememberSensitivePreview
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.TraceBadge
import com.limaraya.raya.ui.components.deleteRequest
import com.limaraya.raya.ui.components.openWith
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
import com.limaraya.raya.ui.components.setWallpaper
import com.limaraya.raya.ui.components.trashRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    vm: RayaViewModel,
    onBack: () -> Unit,
    onOpenEditor: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val context = LocalContext.current
    val items = remember { vm.viewerItems }
    val prefs by vm.prefs.collectAsState()
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val pagerState = rememberPagerState(
        initialPage = vm.viewerStartIndex.coerceIn(0, items.size - 1),
        pageCount = { items.size },
    )
    val scope = rememberCoroutineScope()
    val motion = prefs.settings.motion
    val chromeMs = when (motion) {
        MotionMode.Mati -> 0
        MotionMode.Ringan -> 105
        MotionMode.Penuh -> 170
    }
    var chromeVisible by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    var showCompress by remember { mutableStateOf<MediaItem?>(null) }
    var showInfo by remember(prefs.settings.infoPanelDefault) {
        mutableStateOf(prefs.settings.infoPanelDefault)
    }
    var showShare by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var dismissOffset by remember { mutableFloatStateOf(0f) }
    val snapshotCurrent = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]
    // Nama/path/tanggal mengikuti data terbaru sesudah rename/pindah;
    // snapshot pager sendiri tetap untuk urutan halaman.
    val liveItems by vm.items.collectAsState()
    val liveTrashed by vm.trashed.collectAsState()
    val current = remember(snapshotCurrent.key, liveItems, liveTrashed) {
        liveItems.firstOrNull { it.key == snapshotCurrent.key }
            ?: liveTrashed.firstOrNull { it.key == snapshotCurrent.key }
            ?: snapshotCurrent
    }
    // Pindah halaman (filmstrip/geser) selalu melepas kunci zoom;
    // dulu zoomed bisa nyangkut true dan pager tidak bisa digeser.
    LaunchedEffect(pagerState.currentPage) { zoomed = false }

    // Preload foto tetangga pada ukuran decode viewer yang sama, supaya
    // swipe berikutnya langsung tampil tanpa decode dari nol. Video
    // dilewati (ExoPlayer menyiapkan sendiri saat halaman jadi aktif).
    val preloadContext = LocalContext.current
    LaunchedEffect(pagerState.settledPage, items) {
        val loader = coil3.SingletonImageLoader.get(preloadContext)
        for (index in listOf(pagerState.settledPage - 1, pagerState.settledPage + 1)) {
            val neighbor = items.getOrNull(index) ?: continue
            if (neighbor.isVideo) continue
            loader.enqueue(
                ImageRequest.Builder(preloadContext)
                    .data(neighbor.uri)
                    .size(2560, 2560)
                    .memoryCacheKey("full-${neighbor.uri}")
                    .build(),
            )
        }
    }
    // Target kembali = halaman yang benar-benar settle, bukan halaman
    // yang sedang disapu. Grid asal scroll ke item ini sebelum morph.
    LaunchedEffect(pagerState.settledPage) {
        vm.viewerCurrentKey =
            items[pagerState.settledPage.coerceIn(0, items.lastIndex)].key
    }
    val haptics = LocalHapticFeedback.current

    // Sembunyikan system bar saat chrome disembunyikan.
    val activity = context as? Activity
    LaunchedEffect(chromeVisible) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            WindowCompat.getInsetsController(window, window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
            vm.pipVideo = null
        }
    }
    // Begitu transisi keluar mulai (back sistem/predictive/tombol/
    // swipe-down), kembalikan system bar + chrome SEKARANG. Dulu baru
    // di onDispose sesudah transisi selesai, sehingga konten asal yang
    // memakai statusBarsPadding melompat di akhir morph.
    val exitTransition = animatedVisibilityScope?.transition
    LaunchedEffect(exitTransition?.targetState) {
        if (exitTransition != null &&
            exitTransition.targetState !=
            androidx.compose.animation.EnterExitState.Visible
        ) {
            chromeVisible = true
            val window = activity?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val launchRequest = rememberMediaRequestLauncher { ok ->
        if (ok) {
            vm.reload()
            onBack()
        }
    }

    val bgAlpha = (1f - (dismissOffset / 700f)).coerceIn(0.25f, 1f)
    val contentScale = (1f - (dismissOffset / 2400f)).coerceIn(0.82f, 1f)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = bgAlpha)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = dismissOffset
                    scaleX = contentScale
                    scaleY = contentScale
                    // Tanpa alpha di sini: shared-element dirender di
                    // overlay lepas dari alpha induk, jadi foto dulu
                    // berkedip kembali pekat saat morph mulai. Alpha
                    // cukup di latar hitam di belakangnya.
                },
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !zoomed,
                key = { items[it].key },
                beyondViewportPageCount = 1,
            ) { page ->
                val item = items[page]
                val isCurrent = page == pagerState.currentPage
                val isSettled = page == pagerState.settledPage
                // Shared-element hanya di halaman settle. Dulu mengikuti
                // currentPage yang flip di tengah swipe (modifier
                // berpindah saat gestur), ikut zoom (bounds ter-zoom
                // melompat ke thumbnail), dan menempel di surface video
                // (frame hitam). Video morph lewat poster thumbnail;
                // zoom back fade jujur tanpa lompatan bounds.
                val preview = rememberSensitivePreview(item)
                var reveal by remember(item.key, preview) { mutableStateOf(false) }
                if (!isCurrent && reveal) LaunchedEffect(Unit) { reveal = false }
                val protectedPlayback = preview != SensitivePreviewState.Off && item.isVideo
                val concealed = !(reveal && isCurrent) && (preview.conceal || protectedPlayback)
                val sharedEnabled = if (preview != SensitivePreviewState.Off || motion == MotionMode.Mati) {
                    false
                } else if (item.isVideo) {
                    videoPosterSharedElementEnabled(isSettled)
                } else {
                    viewerSharedElementEnabled(
                        isSettledPage = isSettled,
                        isVideo = false,
                        zoomed = zoomed && isCurrent,
                    )
                }
                val sharedModifier =
                    if (sharedEnabled && sharedTransitionScope != null &&
                        animatedVisibilityScope != null
                    ) {
                        with(sharedTransitionScope) {
                            Modifier.sharedBounds(
                                rememberSharedContentState(key = "media-${item.key}"),
                                animatedVisibilityScope = animatedVisibilityScope,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                resizeMode = SharedTransitionScope.ResizeMode
                                    .scaleToBounds(),
                                boundsTransform = { _, _ ->
                                    spring(
                                        dampingRatio = 0.9f,
                                        stiffness =
                                            androidx.compose.animation.core
                                                .Spring.StiffnessMediumLow,
                                    )
                                },
                            )
                        }
                    } else {
                        Modifier
                    }
                if (concealed) {
                    ProtectedViewerPreview(item, preview, item.isVideo || item.isAnimated) { reveal = true }
                } else if (item.isVideo) {
                    VideoPage(
                        vm = vm,
                        item = item,
                        isCurrent = isCurrent,
                        chromeVisible = chromeVisible,
                        onTap = { chromeVisible = !chromeVisible },
                        modifier = sharedModifier,
                    )
                } else {
                    PhotoPage(
                        item = item,
                        isCurrent = isCurrent,
                        maxZoom = prefs.settings.maxZoom,
                        animateGif = prefs.settings.gifAutoplay,
                        hapticsEnabled = prefs.settings.haptics,
                        hapticIntensity = prefs.settings.hapticIntensity,
                        doubleTapFavorite =
                            prefs.settings.doubleTapAction == DoubleTapAction.Favorit,
                        onDoubleTapFavorite = { vm.toggleFavorite(item) },
                        onTap = { chromeVisible = !chromeVisible },
                        onZoomChange = { if (isCurrent) zoomed = it },
                        onSwipeUp = { showInfo = true },
                        onDismissDrag = { delta ->
                            dismissOffset = (dismissOffset + delta).coerceAtLeast(0f)
                        },
                        onDismissRelease = { velocity ->
                            val sensitivity =
                                prefs.settings.swipeDownSensitivity.coerceAtLeast(0.2f)
                            if (dismissOffset > 190f / sensitivity ||
                                velocity > 900f / sensitivity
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
                                scope.launch {
                                    val anim = Animatable(dismissOffset)
                                    anim.animateTo(0f, spring()) {
                                        dismissOffset = value
                                    }
                                }
                            }
                        },
                        modifier = sharedModifier,
                    )
                }
            }
        }

        // Chrome atas
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(tween(chromeMs)) + if (motion == MotionMode.Penuh)
                slideInVertically(tween(chromeMs)) { -it / 3 } else androidx.compose.animation.EnterTransition.None,
            exit = fadeOut(tween(chromeMs)) + if (motion == MotionMode.Penuh)
                slideOutVertically(tween(chromeMs)) { -it / 3 } else androidx.compose.animation.ExitTransition.None,
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.38f))
                    .statusBarsPadding()
                    .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    RayaIcon(
                        R.drawable.ic_arrow_back,
                        contentDescription = t("Back", "Kembali"),
                        tint = Color.White,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        current.name,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        fullDateLabel(current.sortTimeMs),
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                    )
                }
                if (!current.trashed) {
                    val favorite = current.key in prefs.favorites
                    IconButton(onClick = {
                        if (prefs.settings.haptics) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        vm.toggleFavorite(current)
                    }) {
                        RayaIcon(
                            if (favorite) R.drawable.ic_favorite else R.drawable.ic_favorite_outline,
                            contentDescription = if (favorite) {
                                t("Remove from favorites", "Hapus dari favorit")
                            } else {
                                t("Add to favorites", "Tambah ke favorit")
                            },
                            tint = if (favorite) Color(0xFFFF91B9) else Color.White,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        RayaIcon(
                            R.drawable.ic_more_vert,
                            contentDescription = t("More options", "Opsi lain"),
                            tint = Color.White,
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        if (!current.isVideo && !current.trashed) {
                            DropdownMenuItem(
                                text = { Text(t("Edit photo", "Edit foto")) },
                                leadingIcon = {
                                    RayaIcon(
                                        R.drawable.ic_tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp),
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    vm.openEditor(current)
                                    onOpenEditor()
                                },
                            )
                        }
                        if (!current.isVideo) {
                            DropdownMenuItem(
                                text = { Text(t("Set as wallpaper", "Jadikan wallpaper")) },
                                leadingIcon = {
                                    RayaIcon(
                                        R.drawable.ic_wallpaper,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp),
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    setWallpaper(context, current)
                                },
                            )
                        }
                        if (!current.isVideo && !current.trashed) {
                            DropdownMenuItem(
                                text = { Text(t("Compress photo", "Kompres foto")) },
                                leadingIcon = { RayaIcon(R.drawable.ic_raya_compress, null, Modifier.size(20.dp)) },
                                onClick = { showMenu = false; showCompress = current },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(t("Open with another app", "Buka dengan aplikasi lain")) },
                            leadingIcon = {
                                RayaIcon(
                                    R.drawable.ic_open_in_new,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            onClick = {
                                showMenu = false
                                openWith(context, current)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(t("Info & privacy traces", "Info & jejak privasi")) },
                            leadingIcon = {
                                RayaIcon(
                                    R.drawable.ic_info,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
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

        // Chrome bawah: filmstrip + aksi
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(tween(chromeMs)) + if (motion == MotionMode.Penuh)
                slideInVertically(tween(chromeMs)) { it / 3 } else androidx.compose.animation.EnterTransition.None,
            exit = fadeOut(tween(chromeMs)) + if (motion == MotionMode.Penuh)
                slideOutVertically(tween(chromeMs)) { it / 3 } else androidx.compose.animation.ExitTransition.None,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp),
            ) {
                if (prefs.settings.showFilmstrip) Filmstrip(
                    items = items,
                    currentPage = pagerState.currentPage,
                    onSelect = { index ->
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                )
                Spacer(Modifier.height(10.dp))
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = 30.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (current.trashed) {
                            ViewerAction(R.drawable.ic_restore_from_trash, t("Restore", "Pulihkan")) {
                                launchRequest(
                                    trashRequest(context, listOf(current), trash = false),
                                )
                            }
                            ViewerAction(R.drawable.ic_info, t("Info", "Info")) { showInfo = true }
                            ViewerAction(
                                R.drawable.ic_delete_forever,
                                t("Delete", "Hapus"),
                                tint = MaterialTheme.colorScheme.error,
                            ) {
                                launchRequest(deleteRequest(context, listOf(current)))
                            }
                        } else {
                            ViewerAction(R.drawable.ic_share, t("Share", "Bagikan")) {
                                showShare = true
                            }
                            if (!current.isVideo) {
                                ViewerAction(R.drawable.ic_tune, t("Edit", "Edit")) {
                                    vm.openEditor(current)
                                    onOpenEditor()
                                }
                            }
                            ViewerAction(R.drawable.ic_info, t("Info", "Info")) { showInfo = true }
                            ViewerAction(R.drawable.ic_delete, t("Delete", "Hapus")) {
                                launchRequest(
                                    trashRequest(context, listOf(current), trash = true),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShare) {
        ShareSheet(
            items = listOf(current),
            defaultMode = prefs.shareMode,
            settings = prefs.settings,
            onDismiss = { showShare = false },
            onShared = {},
        )
    }
    showCompress?.let { photo ->
        CompressPhotoDialog(item = photo, onDismiss = { showCompress = null }, onSaved = { vm.reload() })
    }
    if (showInfo) {
        InfoSheet(
            vm = vm,
            item = current,
            onDismiss = { showInfo = false },
            onShare = {
                showInfo = false
                showShare = true
            },
            onEdit = if (current.isVideo || current.trashed) {
                null
            } else {
                {
                    showInfo = false
                    vm.openEditor(current)
                    onOpenEditor()
                }
            },
            onToggleArchive = { vm.toggleArchived(current) },
            onDelete = {
                showInfo = false
                launchRequest(trashRequest(context, listOf(current), trash = true))
            },
        )
    }
}

@Composable
private fun ProtectedViewerPreview(item: MediaItem, state: SensitivePreviewState, video: Boolean, onReveal: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (state == SensitivePreviewState.Sensitive) {
            SensitivePreviewCover(item, Modifier.fillMaxSize(), pixelate = true)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RayaIcon(R.drawable.ic_shield, null, Modifier.size(28.dp), tint = Color.White.copy(alpha = 0.82f))
            Text(
                when (state) {
                    SensitivePreviewState.Checking -> t("Checking on device…", "Sedang diperiksa di perangkat…")
                    SensitivePreviewState.Unavailable -> t("Couldn't scan this file", "File ini tidak bisa diperiksa")
                    SensitivePreviewState.Sensitive -> t("Sensitive preview", "Pratinjau sensitif")
                    else -> t("Tap to play this file", "Ketuk untuk memutar file ini")
                },
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            if (state != SensitivePreviewState.Checking) {
                androidx.compose.material3.OutlinedButton(onClick = onReveal) {
                    Text(if (video) t("Open media", "Buka media") else t("Show photo", "Tampilkan foto"), color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ViewerAction(
    icon: Int,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    val interaction = remember(label) {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .pressScale(interaction, pressedScale = 0.90f)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RayaIcon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = tint)
        Text(label, fontSize = 11.sp, color = tint)
    }
}

@Composable
private fun Filmstrip(
    items: List<MediaItem>,
    currentPage: Int,
    onSelect: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentPage) {
        val visible = listState.layoutInfo.visibleItemsInfo
            .any { it.index == currentPage }
        if (!visible) {
            listState.animateScrollToItem(
                (currentPage - 3).coerceAtLeast(0),
            )
        }
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 16.dp,
        ),
    ) {
        itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
            val isCurrent = index == currentPage
            Box(
                Modifier
                    .size(width = if (isCurrent) 52.dp else 44.dp, height = 52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (isCurrent) {
                            Modifier.border(
                                2.dp,
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(10.dp),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(index) },
            ) {
                MediaThumb(
                    item = item,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = item.name,
                    cornerRadius = 10,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoSheet(
    vm: RayaViewModel,
    item: MediaItem,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onEdit: (() -> Unit)?,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val prefs by vm.prefs.collectAsState()
    var info by remember(item.key) { mutableStateOf<MediaInfo?>(null) }
    LaunchedEffect(item.key) {
        info = readMediaInfo(context, item)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp),
        ) {
            Text(
                fullDateLabel(item.sortTimeMs),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                item.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.MiddleEllipsis,
            )
            if (!item.trashed) {
                Spacer(Modifier.height(12.dp))
                val archived = item.key in prefs.archived
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.IconButton(onClick = onShare) {
                        RayaIcon(R.drawable.ic_share, t("Share", "Bagikan"), Modifier.size(22.dp))
                    }
                    if (onEdit != null) androidx.compose.material3.IconButton(onClick = onEdit) {
                        RayaIcon(R.drawable.ic_tune, t("Edit", "Edit"), Modifier.size(22.dp))
                    }
                    androidx.compose.material3.IconButton(onClick = onToggleArchive) {
                        RayaIcon(
                            R.drawable.ic_archive,
                            if (archived) t("Unarchive", "Keluarkan dari arsip") else t("Archive", "Arsipkan"),
                            Modifier.size(22.dp),
                            tint = if (archived) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.material3.IconButton(onClick = onDelete) {
                        RayaIcon(R.drawable.ic_delete, t("Move to trash", "Buang ke sampah"),
                            Modifier.size(22.dp), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            DetailGroup(t("Summary", "Ringkasan"))
            InfoRow(t("Size", "Ukuran"), formatSize(item.sizeBytes))
            if (item.width > 0 && item.height > 0) {
                InfoRow(t("Dimensions", "Dimensi"), "${item.width} × ${item.height}")
            }
            if (item.isVideo && item.durationMs > 0) {
                InfoRow(t("Duration", "Durasi"), formatDuration(item.durationMs))
            }
            InfoRow("Album", item.bucketName)
            if (item.mimeType.isNotBlank()) {
                InfoRow(t("Type", "Jenis"), item.mimeType)
            }

            val exif = info
            if (exif == null) {
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(t("Reading metadata…", "Membaca metadata…"))
                }
            } else {
                // Asal-usul AI + jejak privasi
                DetailGroup(t("Source & privacy", "Sumber & privasi"))
                if (exif.aiName != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AiBrandMark()
                        Column {
                            val source = exif.aiName
                            val filenameOnly = exif.aiConfidence == AiConfidence.Rendah
                            Text(
                                when {
                                    source == null || source == "AI" ->
                                        t("AI detected", "AI terdeteksi")
                                    filenameOnly ->
                                        t("Possible AI · $source", "Kemungkinan AI · $source")
                                    else ->
                                        t("AI source: $source", "Sumber AI: $source")
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                if (filenameOnly) t("File name only", "Nama file saja")
                                else t("Based on file metadata", "Dari metadata file"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val otherTraces = if (exif.aiName != null) {
                    exif.traces.filterNot {
                        it.label.startsWith("AI") ||
                            it.label.startsWith("Label AI")
                    }
                } else {
                    exif.traces
                }
                if (otherTraces.isEmpty() && exif.aiName == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RayaIcon(
                            R.drawable.ic_check_circle,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            t(
                                "No GPS/AI-label traces detected.",
                                "Tidak ada jejak GPS/label AI yang terdeteksi.",
                            ),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        otherTraces.forEach { TraceBadge(it, Modifier.fillMaxWidth()) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    t(
                        "File metadata only. This doesn't verify C2PA or detect visual watermarks.",
                        "Hanya metadata. Tidak memvalidasi C2PA atau mendeteksi watermark visual.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val hasCamera = listOf(
                    exif.camera, exif.lens, exif.aperture, exif.shutter,
                    exif.iso, exif.focal, exif.software,
                ).any { !it.isNullOrBlank() }
                if (hasCamera) {
                    DetailGroup(t("Camera", "Kamera"))
                    exif.camera?.let { InfoRow(t("Camera", "Kamera"), it) }
                    exif.lens?.let { InfoRow(t("Lens", "Lensa"), it) }
                    val exposure = listOfNotNull(exif.aperture, exif.shutter, exif.iso)
                        .joinToString(" · ")
                    if (exposure.isNotBlank()) InfoRow(t("Exposure", "Eksposur"), exposure)
                    exif.focal?.let { InfoRow(t("Focal length", "Panjang fokal"), it) }
                    exif.software?.let { InfoRow(t("Software", "Perangkat lunak"), it) }
                }

                exif.location?.let { location ->
                    DetailGroup(t("Location", "Lokasi"))
                    InfoRow(t("Coordinates", "Koordinat"), location)
                    NativeActionRow(
                        R.drawable.ic_location_on,
                        t("Open in maps app", "Buka di aplikasi peta"),
                    ) {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("geo:$location?q=$location"),
                                ),
                            )
                        }.onFailure {
                            android.widget.Toast.makeText(
                                context, t("No maps app available", "Tidak ada aplikasi peta"),
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            }

            if (item.relativePath.isNotBlank()) {
                DetailGroup(t("File", "Berkas"))
                InfoRow(t("File location", "Lokasi file"), item.relativePath)
            }

            if (!item.trashed) OrganizeSection(vm = vm, item = item)
        }
    }
}

@Composable
private fun DetailGroup(title: String) {
    Spacer(Modifier.height(18.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label,
            Modifier.weight(0.4f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(value, Modifier.weight(0.6f), style = MaterialTheme.typography.bodyMedium)
    }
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
@Composable
private fun PhotoPage(
    item: MediaItem,
    isCurrent: Boolean,
    maxZoom: Float = 6f,
    animateGif: Boolean = true,
    hapticsEnabled: Boolean = true,
    hapticIntensity: Int = 2,
    doubleTapFavorite: Boolean = false,
    onDoubleTapFavorite: () -> Unit = {},
    onTap: () -> Unit,
    onZoomChange: (Boolean) -> Unit,
    onSwipeUp: () -> Unit,
    onDismissDrag: (Float) -> Unit,
    onDismissRelease: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val scale = remember(item.key) { Animatable(1f) }
    val offset = remember(item.key) {
        Animatable(Offset.Zero, Offset.VectorConverter)
    }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val currentMaxZoom by rememberUpdatedState(maxZoom)
    val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val currentHapticIntensity by rememberUpdatedState(hapticIntensity)
    val currentDoubleTapFavorite by rememberUpdatedState(doubleTapFavorite)
    val currentOnDoubleTapFavorite by rememberUpdatedState(onDoubleTapFavorite)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnZoomChange by rememberUpdatedState(onZoomChange)
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val currentOnDismissDrag by rememberUpdatedState(onDismissDrag)
    val currentOnDismissRelease by rememberUpdatedState(onDismissRelease)

    LaunchedEffect(isCurrent) {
        if (!isCurrent) {
            scale.snapTo(1f)
            offset.snapTo(Offset.Zero)
        }
    }

    fun clampOffset(value: Offset, atScale: Float): Offset {
        val (x, y) = clampPanOffset(
            x = value.x,
            y = value.y,
            scale = atScale,
            containerWidth = containerSize.width.toFloat(),
            containerHeight = containerSize.height.toFloat(),
        )
        return Offset(x, y)
    }

    fun snapBackToFit() {
        scope.launch {
            launch { scale.animateTo(1f, spring()) }
            offset.animateTo(Offset.Zero, spring())
        }
        currentOnZoomChange(false)
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.key) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { tap ->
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
                        // Kunci/lepas pager sejak animasi mulai, bukan
                        // sesudahnya, agar swipe tidak nyangkut di tengah.
                        currentOnZoomChange(target > ZOOMED_THRESHOLD)
                        scope.launch {
                            if (target <= 1f) {
                                launch { scale.animateTo(1f, spring()) }
                                offset.animateTo(Offset.Zero, spring())
                            } else {
                                val (x, y) = zoomOffsetForTap(
                                    tapX = tap.x,
                                    tapY = tap.y,
                                    containerWidth = size.width.toFloat(),
                                    containerHeight = size.height.toFloat(),
                                    targetScale = target,
                                )
                                launch { scale.animateTo(target, spring()) }
                                offset.animateTo(Offset(x, y), spring())
                            }
                        }
                    },
                )
            }
            .pointerInput(item.key) {
                // Gesture utama: pinch zoom ke centroid, pan+fling saat
                // zoom, swipe-down tutup / swipe-up info saat skala 1.
                // Satu jari baru di-consume sesudah touch slop (lihat
                // catatan di atas), jadi tap/double-tap tidak berebut.
                val velocityTracker = VelocityTracker()
                awaitPointerEventScope {
                    var lastCentroid: Offset? = null
                    var lastDistance = 0f
                    var pinching = false
                    var panning = false
                    var dismissing = false
                    var dismissStarted = false
                    var decidedVertical = false
                    var downPos: Offset? = null
                    var totalDy = 0f
                    var totalDx = 0f
                    var hitZoomLimit = false
                    // snapTo tidak boleh dipanggil langsung dari scope
                    // pointer yang restricted; satu job diganti tiap
                    // event agar tidak menumpuk/menyalip.
                    var snapJob: kotlinx.coroutines.Job? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (dismissing) {
                                val velocity =
                                    velocityTracker.calculateVelocity()
                                currentOnDismissRelease(velocity.y)
                            } else if (scale.value > 1f &&
                                scale.value < ZOOM_SNAP_BACK_THRESHOLD
                            ) {
                                snapBackToFit()
                            } else if (panning &&
                                scale.value > ZOOMED_THRESHOLD
                            ) {
                                // Fling pan: lanjutkan gerak lalu berhenti
                                // di dalam batas.
                                val velocity =
                                    velocityTracker.calculateVelocity()
                                if (hypot(velocity.x, velocity.y) > 240f) {
                                    scope.launch {
                                        val target = clampOffset(
                                            offset.value + Offset(
                                                velocity.x * 0.16f,
                                                velocity.y * 0.16f,
                                            ),
                                            scale.value,
                                        )
                                        offset.animateTo(target, spring())
                                    }
                                }
                            }
                            lastCentroid = null
                            lastDistance = 0f
                            pinching = false
                            panning = false
                            dismissing = false
                            dismissStarted = false
                            decidedVertical = false
                            downPos = null
                            totalDy = 0f
                            totalDx = 0f
                            hitZoomLimit = false
                            velocityTracker.resetTracking()
                            continue
                        }
                        // Velocity hanya dari satu jari; dua jari pinch
                        // membuat tracker membaca lompatan antar jari.
                        if (pressed.size == 1) {
                            velocityTracker.addPosition(
                                pressed[0].uptimeMillis, pressed[0].position,
                            )
                        } else {
                            velocityTracker.resetTracking()
                        }
                        if (pressed.size >= 2) {
                            if (!pinching) {
                                pinching = true
                                hitZoomLimit = false
                                panning = false
                                decidedVertical = false
                                totalDy = 0f
                                totalDx = 0f
                                if (dismissing) {
                                    // Jari kedua membatalkan swipe-down.
                                    dismissing = false
                                    dismissStarted = false
                                    currentOnDismissRelease(0f)
                                }
                            }
                            val centroid = pressed
                                .map { it.position }
                                .reduce { acc, pos -> acc + pos } /
                                pressed.size.toFloat()
                            val distance = hypot(
                                pressed[0].position.x - pressed[1].position.x,
                                pressed[0].position.y - pressed[1].position.y,
                            )
                            val prevCentroid = lastCentroid
                            if (prevCentroid != null && lastDistance > 0f) {
                                val maxScale =
                                    currentMaxZoom.coerceAtLeast(1.5f)
                                val rawScale =
                                    scale.value * (distance / lastDistance)
                                val newScale = rawScale.coerceIn(1f, maxScale)
                                if ((rawScale > maxScale || rawScale < 1f) &&
                                    !hitZoomLimit && currentHapticsEnabled
                                ) {
                                    hitZoomLimit = true
                                    haptics.performHapticFeedback(
                                        com.limaraya.raya.ui.components
                                            .hapticType(
                                                currentHapticIntensity,
                                                longPress = false,
                                            ),
                                    )
                                }
                                val (x, y) = pinchZoomOffset(
                                    offsetX = offset.value.x,
                                    offsetY = offset.value.y,
                                    oldScale = scale.value,
                                    newScale = newScale,
                                    oldCentroidX = prevCentroid.x,
                                    oldCentroidY = prevCentroid.y,
                                    newCentroidX = centroid.x,
                                    newCentroidY = centroid.y,
                                    containerWidth = size.width.toFloat(),
                                    containerHeight = size.height.toFloat(),
                                )
                                snapJob?.cancel()
                                snapJob = scope.launch {
                                    scale.snapTo(newScale)
                                    offset.snapTo(Offset(x, y))
                                }
                                currentOnZoomChange(
                                    newScale > ZOOMED_THRESHOLD,
                                )
                            }
                            lastCentroid = centroid
                            lastDistance = distance
                            downPos = null
                            pressed.forEach { it.consume() }
                        } else {
                            val change = pressed[0]
                            if (pinching) {
                                // Pinch berakhir, satu jari tersisa:
                                // mulai ukur slop dari posisi jari ini,
                                // dan zoom tipis langsung kembali fit.
                                pinching = false
                                lastCentroid = null
                                lastDistance = 0f
                                downPos = change.position
                                totalDy = 0f
                                totalDx = 0f
                                velocityTracker.resetTracking()
                                if (scale.value > 1f &&
                                    scale.value < ZOOM_SNAP_BACK_THRESHOLD
                                ) {
                                    snapBackToFit()
                                }
                            }
                            if (downPos == null) downPos = change.position
                            val delta = change.positionChange()
                            val start = downPos ?: change.position
                            val travelled =
                                (change.position - start).getDistance()
                            if (scale.value > ZOOMED_THRESHOLD) {
                                if (!panning &&
                                    travelled > viewConfiguration.touchSlop
                                ) {
                                    panning = true
                                }
                                if (panning) {
                                    val target = clampOffset(
                                        offset.value + delta, scale.value,
                                    )
                                    snapJob?.cancel()
                                    snapJob = scope.launch {
                                        offset.snapTo(target)
                                    }
                                    change.consume()
                                }
                                // Di bawah slop: jangan consume, ini bisa
                                // jadi tap/double-tap zoom-out.
                            } else {
                                totalDy += delta.y
                                totalDx += delta.x
                                if (!decidedVertical &&
                                    abs(totalDy) >
                                    viewConfiguration.touchSlop &&
                                    abs(totalDy) > abs(totalDx) * 1.4f
                                ) {
                                    decidedVertical = true
                                    dismissing = totalDy > 0
                                    if (!dismissing) currentOnSwipeUp()
                                }
                                if (dismissing) {
                                    if (!dismissStarted) {
                                        dismissStarted = true
                                        currentOnDismissDrag(totalDy)
                                    } else {
                                        currentOnDismissDrag(delta.y)
                                    }
                                    change.consume()
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val request = remember(item.uri, animateGif) {
            ImageRequest.Builder(context)
                .data(item.uri)
                .crossfade(160)
                .apply { if (item.isAnimated && animateGif) repeatCount(-1) }
                // Decode dibatasi 2560px sisi terpanjang: di layar POCO
                // (1220px) itu >2x lebar layar sehingga zoom tetap
                // crisp, tapi foto 50MP tidak lagi menelan ratusan MB.
                .size(2560, 2560)
                .memoryCacheKey("full-${item.uri}")
                .build()
        }
        var loadError by remember(item.key) { mutableStateOf(false) }
        AsyncImage(
            model = request,
            contentDescription = item.name,
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    translationX = offset.value.x
                    translationY = offset.value.y
                },
            contentScale = ContentScale.Fit,
            onError = { loadError = true },
            onSuccess = { loadError = false },
        )
        if (loadError || item.needsExternalDecoder) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(32.dp),
            ) {
                Text(
                    item.formatExt.ifEmpty { "FILE" },
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (item.needsExternalDecoder) {
                        t(
                            "Raya cannot decode this format on this device yet. " +
                                "Open it with another app, or use Share to send the original file.",
                            "Raya belum bisa membuka format ini di perangkat ini. " +
                                "Buka dengan aplikasi lain, atau pakai Bagikan untuk mengirim berkas aslinya.",
                        )
                    } else {
                        t(
                            "This photo cannot be opened. The file may have been " +
                                "deleted or its permission revoked.",
                            "Foto tidak bisa dibuka. Berkas mungkin sudah " +
                                "dihapus atau izinnya dicabut.",
                        )
                    },
                    color = Color.White,
                )
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.Button(onClick = {
                    val intent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                    ).apply {
                        setDataAndType(item.uri, item.mimeType)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(
                            android.content.Intent.createChooser(
                                intent, t("Open with", "Buka dengan"),
                            ),
                        )
                    }
                }) {
                    Text(t("Open with another app", "Buka dengan aplikasi lain"))
                }
            }
        }
    }
}

@Composable
private fun VideoPage(
    vm: RayaViewModel,
    item: MediaItem,
    isCurrent: Boolean,
    chromeVisible: Boolean,
    onTap: () -> Unit,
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
    var playing by remember(item.key) { mutableStateOf(false) }
    var positionMs by remember(item.key) { mutableLongStateOf(0L) }
    var durationMs by remember(item.key) { mutableLongStateOf(item.durationMs) }
    var scrubbing by remember(item.key) { mutableStateOf(false) }
    var indicator by remember { mutableStateOf<String?>(null) }
    var playerError by remember(item.key) { mutableStateOf<String?>(null) }
    val currentIsCurrent by rememberUpdatedState(isCurrent)

    // Player dibuat malas: halaman tetangga di pager (beyondViewport)
    // tidak ikut prepare ExoPlayer; dulu 3 player hidup bersamaan.
    var player by remember(item.key) { mutableStateOf<ExoPlayer?>(null) }
    LaunchedEffect(isCurrent) {
        if (isCurrent && player == null) {
            val exo = ExoPlayer.Builder(context).build()
            exo.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                    vm.pipVideo =
                        if (isPlaying && currentIsCurrent) item else null
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) {
                        durationMs = exo.duration.coerceAtLeast(0)
                    }
                    if (state == Player.STATE_ENDED) {
                        playing = false
                        positionMs = durationMs
                    }
                }

                override fun onPlayerError(
                    error: androidx.media3.common.PlaybackException,
                ) {
                    playing = false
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
            exo.setMediaItem(ExoMediaItem.fromUri(item.uri))
            exo.repeatMode = if (settings.loopVideo) {
                Player.REPEAT_MODE_ONE
            } else {
                Player.REPEAT_MODE_OFF
            }
            exo.volume = if (settings.muteVideoStart) 0f else 1f
            exo.prepare()
            player = exo
        }
    }
    DisposableEffect(item.key) {
        onDispose {
            player?.release()
            player = null
            if (vm.pipVideo?.key == item.key) vm.pipVideo = null
        }
    }
    LaunchedEffect(player, isCurrent, settings.autoplayVideo) {
        val exo = player ?: return@LaunchedEffect
        if (isCurrent && settings.autoplayVideo) {
            exo.play()
        } else if (!isCurrent) {
            exo.pause()
        }
    }
    LaunchedEffect(player, settings.muteVideoStart) {
        player?.volume = if (settings.muteVideoStart) 0f else 1f
    }
    // Perubahan pengaturan loop berlaku tanpa membuat ulang player.
    LaunchedEffect(player, settings.loopVideo) {
        player?.repeatMode = if (settings.loopVideo) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
    }
    DisposableEffect(isCurrent, settings.keepScreenOnVideo) {
        val window = activity?.window
        if (isCurrent && settings.keepScreenOnVideo) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var wasPlayingBeforePause by remember(item.key) { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner, isCurrent) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    // Masuk PiP juga memicu ON_PAUSE; jangan jeda di sana.
                    val inPip = activity?.isInPictureInPictureMode == true
                    if (isCurrent && !inPip) {
                        wasPlayingBeforePause = player?.isPlaying == true
                        player?.pause()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isCurrent && wasPlayingBeforePause) player?.play()
                    wasPlayingBeforePause = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(playing, scrubbing, player) {
        while (playing && !scrubbing) {
            positionMs = player?.currentPosition ?: 0L
            delay(300)
        }
    }
    // Kecerahan gesture dikembalikan seperti semula saat keluar.
    var originalBrightness by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            val original = originalBrightness
            val window = activity?.window
            if (original != null && window != null) {
                val attrs = window.attributes
                attrs.screenBrightness = original
                window.attributes = attrs
            }
        }
    }
    var volumeRemainder by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(indicator) {
        if (indicator != null) {
            delay(750)
            indicator = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(item.key) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        val stepMs = currentSettings.seekStepSeconds * 1000L
                        val delta = if (tap.x < size.width / 2) -stepMs else stepMs
                        player?.seekTo(
                            ((player?.currentPosition ?: 0L) + delta)
                                .coerceIn(0, durationMs.coerceAtLeast(0)),
                        )
                        indicator = if (delta < 0) "−${currentSettings.seekStepSeconds} dtk" else "+${currentSettings.seekStepSeconds} dtk"
                    },
                )
            }
            .pointerInput(item.key) {
                // Geser vertikal: kiri = kecerahan, kanan = volume.
                val audio = context.getSystemService(AudioManager::class.java)
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    if (change.position.x < size.width / 2) {
                        if (!currentSettings.gestureBrightness) return@detectVerticalDragGestures
                        val window = activity?.window
                        if (window != null) {
                            val attrs = window.attributes
                            if (originalBrightness == null) {
                                originalBrightness = attrs.screenBrightness
                            }
                            val current = if (attrs.screenBrightness < 0) 0.5f
                            else attrs.screenBrightness
                            val next = (current - dragAmount / 900f)
                                .coerceIn(0.02f, 1f)
                            attrs.screenBrightness = next
                            window.attributes = attrs
                            indicator = t("Brightness ${(next * 100).toInt()}%", "Kecerahan ${(next * 100).toInt()}%")
                        }
                    } else if (audio != null && currentSettings.gestureVolume) {
                        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                        // Akumulasi: dragAmount per event kecil, dulu
                        // (-drag/60).toInt() hampir selalu 0.
                        volumeRemainder += -dragAmount / 60f
                        val step = volumeRemainder.toInt()
                        if (step != 0) {
                            volumeRemainder -= step
                            val next = (current + step).coerceIn(0, max)
                            audio.setStreamVolume(
                                AudioManager.STREAM_MUSIC, next, 0,
                            )
                            indicator = "Volume ${(next * 100 / max.coerceAtLeast(1))}%"
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Poster thumbnail selalu di belakang pemutar dan dialah yang
        // ikut shared-element. Dulu modifier shared menempel di
        // AndroidView/PlayerView: surface tidak bisa morph, hasilnya
        // frame hitam berkedip saat back dari video.
        MediaThumb(
            item = item,
            modifier = modifier.fillMaxSize(),
            contentDescription = item.name,
            cornerRadius = 0,
            sizePx = 720,
        )
        if (isCurrent) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { view -> view.player = player },
                onRelease = { view -> view.player = null },
                modifier = Modifier.fillMaxSize(),
            )
            playerError?.let { message ->
                Text(
                    message,
                    color = Color.White,
                    modifier = Modifier.padding(32.dp),
                )
            }
        }

        indicator?.let { text ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }

        if (isCurrent && chromeVisible) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 168.dp),
            ) {
                Slider(
                    value = if (durationMs > 0) {
                        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                    onValueChange = { fraction ->
                        scrubbing = true
                        positionMs = (fraction * durationMs).toLong()
                    },
                    onValueChangeFinished = {
                        player?.seekTo(positionMs)
                        scrubbing = false
                    },
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${formatDuration(positionMs)} / ${formatDuration(durationMs)}",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        player?.seekTo(
                            ((player?.currentPosition ?: 0L) - settings.seekStepSeconds * 1000L).coerceAtLeast(0),
                        )
                    }) {
                        RayaIcon(
                            R.drawable.ic_replay_10,
                            contentDescription = t("Back ${settings.seekStepSeconds} seconds", "Mundur ${settings.seekStepSeconds} detik"),
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = {
                        if (player?.isPlaying == true) {
                            player?.pause()
                        } else {
                            if (positionMs >= durationMs && durationMs > 0) {
                                player?.seekTo(0)
                            }
                            player?.play()
                        }
                    }) {
                        RayaIcon(
                            if (playing) R.drawable.ic_pause else R.drawable.ic_play_arrow,
                            contentDescription = if (playing) t("Pause", "Jeda") else t("Play", "Putar"),
                            modifier = Modifier.size(34.dp),
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = {
                        player?.seekTo(
                            ((player?.currentPosition ?: 0L) + settings.seekStepSeconds * 1000L)
                                .coerceAtMost(durationMs.coerceAtLeast(0)),
                        )
                    }) {
                        RayaIcon(
                            R.drawable.ic_forward_10,
                            contentDescription = t("Forward ${settings.seekStepSeconds} seconds", "Maju ${settings.seekStepSeconds} detik"),
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = {
                        val act = activity ?: return@IconButton
                        runCatching {
                            // Rational PiP wajib 0,418..2,39; video
                            // ultrawide/portret ekstrem dulu gagal diam.
                            val ratio = (item.width.coerceAtLeast(1).toFloat() /
                                item.height.coerceAtLeast(1))
                                .coerceIn(0.42f, 2.38f)
                            val params = android.app.PictureInPictureParams.Builder()
                                .setAspectRatio(
                                    android.util.Rational(
                                        (ratio * 1000).toInt().coerceAtLeast(1),
                                        1000,
                                    ),
                                )
                                .build()
                            act.enterPictureInPictureMode(params)
                        }
                    }) {
                        RayaIcon(
                            R.drawable.ic_picture_in_picture_alt,
                            contentDescription = t("Picture in picture", "Gambar dalam gambar"),
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun OrganizeSection(vm: RayaViewModel, item: MediaItem) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val metaMap by vm.itemMeta.collectAsState()
    val albums by vm.albums.collectAsState()
    val meta = metaMap[item.key] ?: ItemMeta()
    var tagsText by remember(item.key) {
        mutableStateOf(meta.tags.joinToString(", "))
    }
    var caption by remember(item.key) { mutableStateOf(meta.caption) }
    var metaEdited by remember(item.key) { mutableStateOf(false) }
    // Sinkron dari store hanya sebelum pengguna mengetik: dulu mengetuk
    // rating me-reset teks tag/caption yang belum disimpan. Meta yang
    // datang terlambat dari DataStore tetap terisi selama belum diedit.
    LaunchedEffect(item.key, meta.tags, meta.caption) {
        if (!metaEdited) {
            tagsText = meta.tags.joinToString(", ")
            caption = meta.caption
        }
    }
    var showRename by remember { mutableStateOf(false) }
    var showMoveCopy by remember { mutableStateOf(false) }
    var confirmDate by remember { mutableStateOf(false) }
    var status by remember(item.key) { mutableStateOf<String?>(null) }

    DetailGroup(t("Organize", "Kelola"))
    Text(
        t("Rating", "Rating"),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        (1..5).forEach { star ->
            IconButton(
                onClick = {
                    vm.setItemMeta(item, meta.copy(rating = if (meta.rating == star) 0 else star))
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                RayaIcon(
                    if (star <= meta.rating) R.drawable.ic_star_fill else R.drawable.ic_star_outline,
                    contentDescription = t("Rate $star out of 5", "Beri nilai $star dari 5"),
                    modifier = Modifier.size(22.dp),
                    tint = if (star <= meta.rating) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
    OutlinedTextField(
        value = tagsText,
        onValueChange = { tagsText = it; metaEdited = true },
        label = { Text(t("Tags (comma-separated)", "Tag (pisahkan koma)")) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = caption,
        onValueChange = { caption = it; metaEdited = true },
        label = { Text(t("Caption / note", "Caption / catatan")) },
        modifier = Modifier.fillMaxWidth(),
    )
    NativeIconAction(
        icon = R.drawable.ic_check,
        label = t("Save tags and note", "Simpan tag dan catatan"),
        tonal = true,
        enabled = metaEdited,
        onClick = {
            vm.setItemMeta(
                item,
                meta.copy(
                    tags = tagsText.split(",").map(String::trim)
                        .filter { it.isNotEmpty() }.toSet(),
                    caption = caption.trim(),
                ),
            )
            metaEdited = false
            status = t("Saved", "Tersimpan")
        },
    )

    DetailGroup(t("File actions", "Tindakan file"))
    Column(Modifier.fillMaxWidth()) {
        NativeActionRow(R.drawable.ic_native_edit, t("Rename", "Ganti nama")) { showRename = true }
        NativeActionRow(R.drawable.ic_photo_album, t("Move or copy to album", "Pindah atau salin ke album")) { showMoveCopy = true }
        NativeActionRow(R.drawable.ic_native_calendar, t("Set date to today", "Ubah tanggal ke hari ini")) { confirmDate = true }
    }
    status?.let {
        Text(it, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (confirmDate) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDate = false },
            title = { Text(t("Set date to today?", "Ubah tanggal ke hari ini?")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDate = false
                    scope.launch {
                        status = MediaOps.setDateTaken(context, item, System.currentTimeMillis())
                            ?: t("Date updated", "Tanggal diperbarui")
                        vm.reload()
                    }
                }) { Text(t("Change date", "Ubah tanggal")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDate = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }

    if (showRename) {
        var name by remember { mutableStateOf(item.name.substringBeforeLast('.')) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(t("Rename", "Ganti nama")) },
            text = {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(t("New name", "Nama baru")) }, singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRename = false
                    scope.launch {
                        status = MediaOps.rename(context, item, name)
                            ?: t("Renamed", "Nama diganti")
                        vm.reload()
                    }
                }) { Text(t("Save", "Simpan")) }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }

    if (showMoveCopy) {
        var newAlbum by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showMoveCopy = false },
            title = { Text(t("Move / copy to album", "Pindah / salin ke album")) },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    albums.filter { it.bucketId != item.bucketId }.forEach { album ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(album.name, Modifier.weight(1f), maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            NativeIconAction(R.drawable.ic_native_move, t("Move to ${album.name}", "Pindah ke ${album.name}"), onClick = {
                                showMoveCopy = false
                                scope.launch {
                                    val path = album.items.firstOrNull()?.relativePath
                                        ?.ifBlank { MediaOps.albumPath(album.name) }
                                        ?: MediaOps.albumPath(album.name)
                                    status = MediaOps.moveToFolder(context, item, path)
                                        ?: t("Moved to ${album.name}.", "Dipindah ke ${album.name}.")
                                    vm.reload()
                                }
                            })
                            NativeIconAction(R.drawable.ic_native_copy, t("Copy to ${album.name}", "Salin ke ${album.name}"), onClick = {
                                showMoveCopy = false
                                scope.launch {
                                    val path = album.items.firstOrNull()?.relativePath
                                        ?.ifBlank { MediaOps.albumPath(album.name) }
                                        ?: MediaOps.albumPath(album.name)
                                    status = MediaOps.copyToFolder(context, item, path)
                                        ?: t("Copied to ${album.name}.", "Disalin ke ${album.name}.")
                                    vm.reload()
                                }
                            })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newAlbum, onValueChange = { newAlbum = it },
                        label = { Text(t("New album (folder name)", "Album baru (nama folder)")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    Row {
                        NativeIconAction(
                            icon = R.drawable.ic_native_move,
                            label = t("Move to new album", "Pindah ke album baru"),
                            tonal = true,
                            enabled = newAlbum.isNotBlank(),
                            onClick = {
                                showMoveCopy = false
                                scope.launch {
                                    status = MediaOps.moveToFolder(
                                        context, item, MediaOps.albumPath(newAlbum),
                                    ) ?: t("Moved to new album $newAlbum.", "Dipindah ke album baru $newAlbum.")
                                    vm.reload()
                                }
                            },
                        )
                        NativeIconAction(
                            icon = R.drawable.ic_native_copy,
                            label = t("Copy to new album", "Salin ke album baru"),
                            tonal = true,
                            enabled = newAlbum.isNotBlank(),
                            onClick = {
                                showMoveCopy = false
                                scope.launch {
                                    status = MediaOps.copyToFolder(
                                        context, item, MediaOps.albumPath(newAlbum),
                                    ) ?: t("Copied to new album $newAlbum.", "Disalin ke album baru $newAlbum.")
                                    vm.reload()
                                }
                            },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMoveCopy = false }) { Text(t("Close", "Tutup")) }
            },
        )
    }
}
