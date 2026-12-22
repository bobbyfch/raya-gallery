package com.limaraya.raya.feature.memories

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.limaraya.raya.data.formatDuration
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.RayaIcon
import kotlin.math.abs

/**
 * Slideshow layar penuh: crossfade + zoom perlahan (Ken Burns ringan),
 * ketuk untuk jeda/lanjut, geser untuk pindah manual, layar tetap menyala.
 *
 * Video tidak diputar di sini — ditampilkan thumbnail-nya dengan ikon
 * video dan label durasi, lalu lanjut seperti foto (jujur, bukan diam
 * seolah-olah memutar).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SlideshowScreen(
    items: List<MediaItem>,
    secondsPerPhoto: Int,
    onBack: () -> Unit,
) {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val motion = LocalMotionMode.current
    var foreground by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var playing by remember { mutableStateOf(true) }
    val advancing = playing && foreground && items.size > 1
    DisposableEffect(view, advancing) {
        val previous = view.keepScreenOn
        if (advancing) view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }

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
        var touching by remember { mutableStateOf(false) }
        val progress = remember { Animatable(0f) }

        // Satu efek timer: ganti halaman = progres mulai lagi; jeda
        // saat pengguna menahan/menggeser pager; lompat dari halaman
        // terakhir ke pertama tanpa animasi mundur melewati semua.
        var lastPage by remember { mutableStateOf(-1) }
        LaunchedEffect(
            pagerState.currentPage, advancing, touching, pagerState.isScrollInProgress, motion, items.size,
        ) {
            if (pagerState.currentPage != lastPage) {
                lastPage = pagerState.currentPage
                progress.snapTo(0f)
            }
            if (!advancing || touching || pagerState.isScrollInProgress) {
                return@LaunchedEffect
            }
            val remainingMs = ((1f - progress.value) * seconds * 1000).toInt()
                .coerceAtLeast(1)
            progress.animateTo(1f, tween(remainingMs, easing = LinearEasing))
            val next = slideshowAdvance(pagerState.currentPage, items.size, motion == MotionMode.Penuh)
                ?: return@LaunchedEffect
            if (next.animate) pagerState.animateScrollToPage(next.page)
            else pagerState.scrollToPage(next.page)
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                // Deteksi ketuk tanpa mengonsumsi event, supaya geser
                // manual pager tetap bekerja.
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent().changes
                                .firstOrNull { it.pressed } ?: continue
                            val downTime = down.uptimeMillis
                            val downPos = down.position
                            var isTap = true
                            var released = false
                            var upTime = downTime
                            touching = true
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    upTime = change.uptimeMillis
                                    if (event.changes.any { it.id != down.id && it.pressed } ||
                                        (change.position - downPos).getDistance() > viewConfiguration.touchSlop
                                    ) isTap = false
                                    if (!change.pressed) {
                                        released = true
                                        break
                                    }
                                }
                                if (released && items.size > 1 && isTap && upTime - downTime < 350) {
                                    playing = !playing
                                }
                            } finally {
                                touching = false
                            }
                        }
                    }
                },
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            val isCurrent = page == pagerState.currentPage
            val zoom = remember(item.key) { Animatable(1f) }
            LaunchedEffect(isCurrent, advancing, touching, motion, seconds) {
                if (motion != MotionMode.Penuh) {
                    zoom.snapTo(1f)
                } else if (isCurrent && advancing && !touching) {
                    val remaining = ((1.10f - zoom.value) / 0.10f * seconds * 1000)
                        .toInt().coerceAtLeast(1)
                    zoom.animateTo(1.10f, tween(remaining, easing = LinearEasing))
                } else if (!isCurrent) {
                    zoom.snapTo(1f)
                }
            }
            val offset = pagerState.getOffsetDistanceInPages(page)
            SlideshowPage(
                item = item,
                crossfadeMs = if (motion == MotionMode.Penuh) 400 else 0,
                modifier = Modifier.graphicsLayer {
                    scaleX = zoom.value
                    scaleY = zoom.value
                    // Crossfade ringan mengikuti jarak halaman dari tengah.
                    alpha = if (motion == MotionMode.Penuh) 1f - abs(offset).coerceIn(0f, 1f) * 0.55f else 1f
                },
            )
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
                playing = if (items.size > 1) playing else null,
                onToggle = { playing = !playing },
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
                            index < pagerState.currentPage -> 1f
                            index == pagerState.currentPage -> progress.value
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
                        (pagerState.currentPage + progress.value) / items.size
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.30f),
                )
            }
        }

        if (!playing) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(
                    R.drawable.ic_pause,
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
    val request = remember(item.uri, crossfadeMs) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .crossfade(crossfadeMs)
            .build()
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = request,
            contentDescription = item.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
        if (item.isVideo) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 64.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RayaIcon(
                        R.drawable.ic_movie,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = Color.White,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "Video ${formatDuration(item.durationMs)}",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    t(
                        "Videos don't play in the slideshow",
                        "Video tidak diputar di slideshow",
                    ),
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
