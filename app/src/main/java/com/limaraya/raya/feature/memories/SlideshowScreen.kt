package com.limaraya.raya.feature.memories

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem as PlayerMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.data.t
import com.limaraya.raya.data.dayLabel
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.LocalRouteActive
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.thumbnailRevisionKey
import com.limaraya.raya.data.galleryImageModel
import kotlin.math.abs

/** One video decoder for the settled page; photo time and real end-of-media
 * are different clocks. Never prepare a video from a neighboring pager page. */
private class SlideshowVideoSession {
    var player by mutableStateOf<ExoPlayer?>(null)
    var phase by mutableStateOf(SlideshowVideoPhase.Loading)
    var progress by mutableFloatStateOf(0f)
    var attempt by mutableIntStateOf(0)
    var resumePosition = 0L

    fun retry() {
        resumePosition = 0L
        progress = 0f
        phase = SlideshowVideoPhase.Loading
        attempt++
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SlideshowScreen(
    items: List<MediaItem>,
    secondsPerPhoto: Int,
    onBack: () -> Unit,
    startPaused: Boolean = false,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val motion = LocalMotionMode.current
    val routeActive = LocalRouteActive.current
    val reviewingScope = LocalMediaScopeReview.current
    val scope = rememberCoroutineScope()
    var foreground by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var playing by rememberSaveable(startPaused) { mutableStateOf(!startPaused) }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                if (items.isEmpty()) {
                    MaterialTheme.colorScheme.background
                } else {
                    Color.Black
                },
            ),
    ) {
        if (items.isEmpty()) {
            Column(Modifier.fillMaxSize()) {
                SlideshowTopBar(
                    title = "Slideshow",
                    subtitle = null,
                    onBack = onBack,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                )
                EmptyState(
                    title = t("Nothing to play", "Tidak ada yang diputar"),
                    message = t(
                        "Pick an album or a memory.",
                        "Pilih album atau kenangan.",
                    ),
                    modifier = Modifier.weight(1f),
                    icon = R.drawable.ic_slideshow,
                )
            }
            return@Box
        }

        val seconds = secondsPerPhoto.coerceIn(1, 60)
        val pagerState = rememberPagerState(pageCount = { items.size })
        val settledIndex = pagerState.settledPage.coerceIn(0, items.lastIndex)
        val settled = items[settledIndex]
        val settledRevision = settled.thumbnailRevisionKey()
        val video = remember(settledIndex, settled.key, settledRevision) { SlideshowVideoSession() }
        val progress = remember(settledIndex, settled.key, settledRevision) { Animatable(0f) }
        var touching by remember { mutableStateOf(false) }
        var pageAdvanceJob by remember { mutableStateOf<Job?>(null) }
        LaunchedEffect(foreground, routeActive, reviewingScope, playing, touching) {
            if (!foreground || !routeActive || reviewingScope || !playing || touching)
                pageAdvanceJob?.cancel()
        }
        var advanceIssued by remember(settledIndex, settled.key, settledRevision) { mutableStateOf(false) }
        val canRun = slideshowCanRun(playing, foreground, routeActive, reviewingScope,
            touching, pagerState.isScrollInProgress)
        val keepAwake = playing && foreground && routeActive && !reviewingScope &&
            (items.size > 1 || settled.isVideo) &&
            (!settled.isVideo || video.phase != SlideshowVideoPhase.Failed)
        DisposableEffect(view, keepAwake) {
            val previous = view.keepScreenOn
            if (keepAwake) view.keepScreenOn = true
            onDispose { view.keepScreenOn = previous }
        }

        // Own the sole decoder outside pager content: release before the next
        // settled item, whenever permission/route/foreground changes, or exit.
        val prepareVideo = settled.isVideo && foreground && routeActive && !reviewingScope
        val attempt = video.attempt
        DisposableEffect(video, prepareVideo, attempt) {
            if (!prepareVideo || video.phase == SlideshowVideoPhase.Ended ||
                video.phase == SlideshowVideoPhase.Failed) {
                onDispose {}
            } else {
                val exo = runCatching {
                    ExoPlayer.Builder(context).setAudioAttributes(AudioAttributes.DEFAULT, true)
                        .setHandleAudioBecomingNoisy(true).build()
                }.getOrNull()
                if (exo == null) {
                    video.phase = SlideshowVideoPhase.Failed
                    onDispose {}
                } else {
                    video.phase = SlideshowVideoPhase.Loading
                    var live = true
                    var wasReady = false
                    val listener = object : Player.Listener {
                        override fun onPlaybackStateChanged(state: Int) {
                            if (!live) return
                            when (state) {
                                Player.STATE_READY -> {
                                    wasReady = true
                                    video.phase = SlideshowVideoPhase.Ready
                                }
                                Player.STATE_BUFFERING -> video.phase = SlideshowVideoPhase.Loading
                                Player.STATE_ENDED -> {
                                    video.phase = if (wasReady) SlideshowVideoPhase.Ended else SlideshowVideoPhase.Failed
                                    if (wasReady) video.progress = 1f
                                }
                            }
                        }
                        override fun onPlayerError(error: PlaybackException) {
                            if (live) video.phase = SlideshowVideoPhase.Failed
                        }
                        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                            if (live && !playWhenReady && (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)) playing = false
                        }
                    }
                    exo.addListener(listener)
                    video.player = exo
                    runCatching {
                        exo.setMediaItem(PlayerMediaItem.fromUri(settled.uri))
                        if (video.resumePosition > 0L) exo.seekTo(video.resumePosition)
                        exo.prepare()
                    }.onFailure { video.phase = SlideshowVideoPhase.Failed }
                    onDispose {
                        live = false
                        exo.removeListener(listener)
                        if (video.attempt == attempt && video.phase != SlideshowVideoPhase.Ended &&
                            video.phase != SlideshowVideoPhase.Failed) {
                            video.resumePosition = exo.currentPosition.coerceAtLeast(0L)
                        }
                        video.player = null
                        exo.release()
                    }
                }
            }
        }
        // Pause immediately at lifecycle loss, not merely once a recomposition
        // disposes the decoder. No audio or video continues in background.
        val activePlayer = video.player
        DisposableEffect(lifecycle, activePlayer) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) activePlayer?.pause()
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }
        val action = slideshowPlaybackAction(settled.isVideo, video.phase, canRun, items.size)
        LaunchedEffect(activePlayer, action) {
            val player = activePlayer ?: return@LaunchedEffect
            player.playWhenReady = action == SlideshowPlaybackAction.PlayVideo
            if (action == SlideshowPlaybackAction.PlayVideo) {
                while (true) {
                    video.progress = slideshowVideoProgress(player.currentPosition, player.duration)
                    delay(250)
                }
            }
        }
        fun togglePlayback() {
            if (!playing && settled.isVideo &&
                (video.phase == SlideshowVideoPhase.Failed ||
                    (items.size == 1 && video.phase == SlideshowVideoPhase.Ended))) video.retry()
            playing = !playing
        }
        fun advance() {
            val next = slideshowAdvance(settledIndex, items.size, motion == MotionMode.Penuh) ?: return
            if (advanceIssued) return
            advanceIssued = true
            // Separate from the timer effect: starting a pager animation changes
            // isScrollInProgress, which would otherwise cancel its own coroutine.
            pageAdvanceJob = scope.launch {
                try {
                    if (next.animate) pagerState.animateScrollToPage(next.page)
                    else pagerState.scrollToPage(next.page)
                } finally {
                    if (pagerState.settledPage == settledIndex) advanceIssued = false
                }
            }
        }
        LaunchedEffect(action, settledIndex, settled.key, seconds, motion, advanceIssued) {
            if (advanceIssued) return@LaunchedEffect
            when (action) {
                SlideshowPlaybackAction.PhotoTimer -> {
                    val remainingMs = ((1f - progress.value) * seconds * 1000).toInt().coerceAtLeast(1)
                    progress.animateTo(1f, tween(remainingMs, easing = LinearEasing))
                    advance()
                }
                SlideshowPlaybackAction.AdvanceVideo -> advance()
                SlideshowPlaybackAction.SkipFailedVideo -> {
                    // Display a real failure notice, never a fake photo timer
                    // as though the video played. Skip after a brief pause.
                    delay(3000)
                    advance()
                }
                SlideshowPlaybackAction.Stop -> playing = false
                else -> Unit
            }
        }
        val canToggle by rememberUpdatedState(items.size > 1 || settled.isVideo)
        val currentToggle by rememberUpdatedState<() -> Unit>({ togglePlayback() })

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                // Deteksi ketuk tanpa mengonsumsi event, supaya geser
                // manual pager tetap bekerja.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downTime = down.uptimeMillis
                        val downPos = down.position
                        var isTap = !down.isConsumed
                        touching = true
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || change.isConsumed ||
                                    event.changes.any { it.id != down.id && it.pressed } ||
                                    (change.position - downPos).getDistance() > viewConfiguration.touchSlop)
                                    isTap = false
                                // Keep playback paused until every contact is
                                // lifted, not just the original finger.
                                if (event.changes.none { it.pressed }) {
                                    if (canToggle && isTap && change != null && change.uptimeMillis - downTime < 350)
                                        currentToggle()
                                    break
                                }
                            }
                        } finally {
                            touching = false
                        }
                    }
                },
            key = { index -> "${index}:${items[index].key}" },
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            val isSettled = page == settledIndex
            val zoom = remember(item.key) { Animatable(1f) }
            LaunchedEffect(isSettled, canRun, motion, seconds, item.isVideo) {
                if (item.isVideo || motion != MotionMode.Penuh || !isSettled) {
                    zoom.snapTo(1f)
                } else if (canRun && items.size > 1) {
                    val remaining = ((1.10f - zoom.value) / 0.10f * seconds * 1000)
                        .toInt().coerceAtLeast(1)
                    zoom.animateTo(1.10f, tween(remaining, easing = LinearEasing))
                }
            }
            if (item.isVideo) {
                SlideshowVideoPage(
                    item = item,
                    player = activePlayer.takeIf {
                        isSettled && prepareVideo && !pagerState.isScrollInProgress &&
                            video.phase != SlideshowVideoPhase.Failed
                    },
                    phase = video.phase.takeIf { isSettled },
                    canSkip = items.size > 1 && playing,
                    onRetry = { if (isSettled) { video.retry(); playing = true } },
                )
            } else {
                val offset = pagerState.getOffsetDistanceInPages(page)
                SlideshowPage(
                    item = item,
                    crossfadeMs = if (motion == MotionMode.Penuh) 200 else 0,
                    modifier = Modifier.graphicsLayer {
                        scaleX = zoom.value
                        scaleY = zoom.value
                        alpha = if (motion == MotionMode.Penuh) 1f - abs(offset).coerceIn(0f, 1f) * 0.55f else 1f
                    },
                )
            }
        }

        val current = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]

        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .background(Color.Black.copy(alpha = 0.35f)),
        ) {
            SlideshowTopBar(
                title = current.name,
                subtitle = "${dayLabel(current.sortTimeMs)} · " +
                    t(
                        "${pagerState.currentPage + 1} of ${items.size}",
                        "${pagerState.currentPage + 1} dari ${items.size}",
                    ),
                onBack = onBack,
                playing = if (items.size > 1 || settled.isVideo) playing else null,
                onToggle = { togglePlayback() },
            )
            if (items.size in 2..24) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items.indices.forEach { index ->
                        val fill = when {
                            index < settledIndex -> 1f
                            index == settledIndex -> if (settled.isVideo) video.progress else progress.value
                            else -> 0f
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.30f)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(fill.coerceIn(0f, 1f))
                                    .height(3.dp)
                                    .background(Color.White),
                            )
                        }
                    }
                }
            } else if (items.size > 24) {
                LinearProgressIndicator(
                    progress = {
                        (settledIndex + if (settled.isVideo) video.progress else progress.value) / items.size
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.30f),
                )
            }
        }

        if (!playing && !(settled.isVideo && video.phase == SlideshowVideoPhase.Failed)) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(
                    R.drawable.ic_play_arrow,
                    contentDescription = t(
                        "Slideshow paused, tap to resume",
                        "Slideshow dijeda, ketuk untuk lanjut",
                    ),
                    modifier = Modifier.size(40.dp),
                    tint = Color.White,
                )
            }
        }

        Text(
            if (playing) {
                t(
                    "Tap to pause · swipe to move",
                    "Ketuk untuk jeda · geser untuk pindah",
                )
            } else {
                t("Paused · tap to resume", "Dijeda · ketuk untuk lanjut")
            },
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun SlideshowTopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    contentColor: Color = Color.White,
    playing: Boolean? = null,
    onToggle: () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            RayaIcon(
                R.drawable.ic_close,
                contentDescription = t("Close slideshow", "Tutup slideshow"),
                tint = contentColor,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = contentColor,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = contentColor.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (playing != null) {
            IconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) {
                RayaIcon(
                    if (playing) R.drawable.ic_pause else R.drawable.ic_play_arrow,
                    contentDescription = if (playing) t("Pause slideshow", "Jeda tayangan")
                        else t("Resume slideshow", "Lanjutkan tayangan"),
                    tint = contentColor,
                )
            }
        }
    }
}

@Composable
private fun SlideshowPage(item: MediaItem, crossfadeMs: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val revision = item.thumbnailRevisionKey()
    val request = remember(item.uri, revision, crossfadeMs) {
        ImageRequest.Builder(context)
            .data(item.galleryImageModel(1600))
            .size(1600, 1600)
            .crossfade(crossfadeMs)
            .build()
    }
    AsyncImage(model = request, contentDescription = item.name,
        modifier = modifier.fillMaxSize(), contentScale = ContentScale.Fit)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun SlideshowVideoPage(
    item: MediaItem,
    player: ExoPlayer?,
    phase: SlideshowVideoPhase?,
    canSkip: Boolean,
    onRetry: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        MediaThumb(item = item, modifier = Modifier
            .fillMaxWidth().aspectRatio(
                if (item.width > 0 && item.height > 0) (item.width.toFloat() / item.height).coerceIn(.25f, 4f)
                else 16f / 9f),
            contentDescription = item.name, cornerRadius = 0, showDurationBadge = false, sizePx = 720)
        if (player != null) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply {
                    useController = false
                    isClickable = false
                    isFocusable = false
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                } },
                update = { it.player = player },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (phase == SlideshowVideoPhase.Loading && player != null) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(30.dp))
        } else if (phase == SlideshowVideoPhase.Failed) {
            Column(
                Modifier.padding(24.dp).clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = .78f)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(t("Video cannot play", "Video tidak bisa diputar"),
                    color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(if (canSkip) t("Skipping in a moment", "Segera dilewati")
                    else t("Try again or swipe to another item", "Coba lagi atau geser ke item lain"),
                    color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry) { Text(t("Retry", "Coba lagi"), color = Color.White) }
            }
        }
    }
}
