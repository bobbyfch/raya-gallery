package com.limaraya.raya.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Enter-always overlay: observe the grid's actual movement, never consume it.
 * Header placement is independent of the lazy viewport and content padding.
 * This keeps media beneath the opaque bar without scroll jumps.
 */
internal class HeaderScrollState : NestedScrollConnection {
    private var heightPx = 0f
    private var forced = false
    private var gesture = false
    private var epoch = 0L
    private var snapMillis = 120
    private var lastUserDelta = 0f
    // Actual leading content depth (not derived from requested pointer
    // movement). The header may only leave pixels that the grid has covered.
    private var leadingDepthPx by mutableFloatStateOf(0f)
    val visibleCollapsePx: Float get() = collapsedPx.coerceAtMost(leadingDepthPx)

    fun setLeadingContentDepth(depthPx: Float) {
        leadingDepthPx = depthPx.coerceAtLeast(0f)
    }
    var collapsedPx by mutableFloatStateOf(0f)
        private set

    fun configure(forceVisible: Boolean, durationMillis: Int) {
        snapMillis = durationMillis.coerceAtLeast(0)
        if (forced != forceVisible) {
            forced = forceVisible
            epoch++
            gesture = false
            lastUserDelta = 0f
            if (forced) collapsedPx = 0f
        }
    }

    fun setMeasuredHeight(height: Int) {
        val next = height.coerceAtLeast(0).toFloat()
        if (heightPx != next) {
            val fraction = if (heightPx > 0f) collapsedPx / heightPx else 0f
            heightPx = next
            collapsedPx = if (forced) 0f else (next * fraction).coerceIn(0f, next)
            epoch++
        }
    }

    private fun vertical(offset: Offset): Boolean =
        offset.y.isFinite() && offset.x.isFinite() && offset.y != 0f && abs(offset.y) >= abs(offset.x)

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!forced && vertical(available) && source == NestedScrollSource.UserInput) {
            if (!gesture) lastUserDelta = 0f
            gesture = true
            epoch++ // a new drag invalidates a settling animation
        }
        return Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (forced || !gesture) return Offset.Zero
        val movement = when {
            vertical(consumed) -> consumed.y
            // At the very top a downward pull can reveal a hidden header.
            source == NestedScrollSource.UserInput && vertical(available) && available.y > 0f -> available.y
            else -> return Offset.Zero
        }
        if (source == NestedScrollSource.UserInput) lastUserDelta = movement
        collapsedPx = (collapsedPx - movement).coerceIn(0f, heightPx)
        return Offset.Zero
    }

    /** Explicit return to the top invalidates an interrupted settle animation. */
    fun reveal() {
        epoch++
        gesture = false
        lastUserDelta = 0f
        collapsedPx = 0f
    }

    internal fun settleTarget(): Float = when {
        lastUserDelta > 0f -> 0f // a short reverse drag reveals the whole bar
        collapsedPx >= heightPx * .5f && leadingDepthPx >= heightPx -> heightPx
        else -> 0f
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!gesture || forced) return Velocity.Zero
        gesture = false
        val target = settleTarget()
        val generation = ++epoch
        if (target != collapsedPx) {
            if (snapMillis == 0) collapsedPx = target
            else animate(collapsedPx, target, animationSpec = GalleryMotion.timed(snapMillis)) { value, _ ->
                if (generation == epoch && !forced) collapsedPx = value.coerceIn(0f, heightPx)
            }
        }
        return Velocity.Zero
    }
}

/** LayoutInfo includes items still inside the leading content padding.
 * The first item's negative content-origin offset is the real distance by
 * which that padding has scrolled. Once item 0 leaves, the inset is covered. */
internal fun leadingGridDepthPx(layout: LazyGridLayoutInfo): Float {
    if (layout.totalItemsCount == 0 || layout.visibleItemsInfo.isEmpty()) return 0f
    val first = layout.visibleItemsInfo.firstOrNull { it.index == 0 }
    return first?.let { (-it.offset.y).coerceAtLeast(0).toFloat() } ?: Float.POSITIVE_INFINITY
}

internal fun HeaderScrollState.placementOffsetPx(height: Int, forceVisible: Boolean): Int =
    if (forceVisible) 0 else visibleCollapsePx.roundToInt().coerceIn(0, height)

@Composable
internal fun rememberHeaderScrollState(): HeaderScrollState = remember { HeaderScrollState() }

/**
 * Measure both siblings once at the same size. The body uses the expanded
 * header height as leading content padding, so its first row starts below the
 * bar; scrolling takes that padding away naturally. Only placement observes
 * collapsedPx: no per-frame viewport resize, remount or change to lazy padding.
 */
@Composable
internal fun GalleryScrollLayout(
    state: HeaderScrollState,
    forceVisible: Boolean = false,
    modifier: Modifier = Modifier,
    statusUnderlay: Boolean = false,
    highContrast: Boolean = false,
    header: @Composable () -> Unit,
    body: @Composable (Dp) -> Unit,
) {
    val motion = LocalMotionMode.current
    SideEffect {
        state.configure(forceVisible, when (motion) {
            MotionMode.Mati -> 0
            MotionMode.Ringan -> 80
            MotionMode.Penuh -> 120
        })
    }
    val safeDrawing = WindowInsets.safeDrawing
    val surface = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    SubcomposeLayout(modifier.fillMaxSize().clipToBounds().nestedScroll(state)) { constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        // Take the real status/cutout/caption inset, never a fixed dp. The
        // media can scroll through it, while chrome controls always start below it.
        val statusPx = if (statusUnderlay) safeDrawing.getTop(this).coerceIn(0, height) else 0
        val headerPlaceable = subcompose("header") {
            if (statusUnderlay) {
                // A fixed viewport begins below the system icons. Only its child
                // moves, so both drawing and pointer bounds stay out of that strip.
                Layout(content = { Box(Modifier.fillMaxWidth()) { header() } },
                    modifier = Modifier.fillMaxWidth().clipToBounds()) { measurables, headerConstraints ->
                    val child = measurables.single().measure(headerConstraints)
                    layout(child.width, child.height) {
                        child.placeRelative(0, -state.placementOffsetPx(child.height, forceVisible))
                    }
                }
            } else Box(Modifier.fillMaxWidth()) { header() }
        }.single().measure(constraints.copy(minHeight = 0, maxHeight = height - statusPx))
        state.setMeasuredHeight(headerPlaceable.height)
        val inset = (headerPlaceable.height + statusPx).toDp()
        val bodyPlaceable = subcompose("body") {
            Box(Modifier.fillMaxSize()) { body(inset) }
        }.single().measure(Constraints.fixed(width, height))
        val headerHeightPx = headerPlaceable.height
        val chromeHeightPx = statusPx + headerHeightPx
        // One opaque strip covers the status area and visible header. Its
        // draw extent follows placement; the lazy viewport never resizes.
        val topChrome = if (statusUnderlay && chromeHeightPx > 0) subcompose("connected-top-chrome") {
            Box(Modifier.fillMaxSize().drawWithCache {
                onDrawBehind {
                    val offset = state.placementOffsetPx(headerHeightPx, forceVisible)
                    val visible = (size.height - offset).coerceAtLeast(0f)
                    val chromeAlpha = if (highContrast) 1f else if (surface.luminance() < 0.5f) Bloom.chromeAlphaDark else Bloom.chromeAlpha
                    drawRect(surface.copy(alpha = chromeAlpha), size = Size(size.width, visible))
                    if (highContrast && visible >= 1f) {
                        drawRect(ink.copy(alpha = .28f), topLeft = Offset(0f, visible - 1f),
                            size = Size(size.width, 1f))
                    }
                }
            })
        }.single().measure(Constraints.fixed(width, chromeHeightPx)) else null
        layout(width, height) {
            bodyPlaceable.placeRelative(0, 0)
            topChrome?.placeRelative(0, 0, zIndex = 1f)
            val offset = state.placementOffsetPx(headerHeightPx, forceVisible)
            headerPlaceable.placeRelative(0, if (statusUnderlay) statusPx else -offset, zIndex = 2f)
        }
    }
}

/**
 * Flat gallery bar, anatomi X yang beneran: slot kiri (avatar di root,
 * back di detail), judul persis di tengah layar, aksi di kanan.
 * Judul tidak digeser lebar slot — ia overlay di tengah dengan ruang
 * aman simetris, jadi "Momen" di tab mana pun selalu satu sumbu.
 * Root/detail memakai anatomi yang sama; yang beda hanya isi slot kiri.
 */
@Composable
internal fun CenteredGalleryBar(
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
    paintSurface: Boolean = true,
    highContrast: Boolean = false,
    root: Boolean = false,
    hasStart: Boolean = true,
    hasEnd: Boolean = true,
    title: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().zIndex(1f)
            .then(if (paintSurface) Modifier.galleryChrome(top = true, highContrast = highContrast) else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = Bloom.step),
    ) {
        Box(
            Modifier.align(Alignment.Center)
                .padding(horizontal = 72.dp),
            contentAlignment = Alignment.Center,
        ) { title() }
        if (hasStart) {
            Box(
                Modifier.align(Alignment.CenterStart).width(Bloom.target),
                contentAlignment = Alignment.Center,
            ) { start() }
        }
        if (hasEnd) {
            Row(
                Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) { end() }
        }
    }
}

/** Satu suara judul untuk semua bar: tengah, 20sp semibold, subjudul
 *  kecil di bawahnya bila ada (hitungan Momen). */
@Composable
internal fun GalleryBarTitle(text: String, subtitle: String? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Tanda tangan Raya di setiap judul: bunga lima kelopak Kala
        // menemani judul tengah, bukan logo besar yang berteriak.
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            if (com.limaraya.raya.ui.theme.LocalBloomMotif.current) {
                FlowerMotif(Modifier.size(18.dp))
            }
            androidx.compose.material3.Text(
            text,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                lineHeight = 24.sp,
            ),
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        if (subtitle != null) {
            androidx.compose.material3.Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** Translucent chrome (alpha only, no blur): content tints the bar
 *  while scroll cost stays one rect; glass blur is reserved for the
 *  bottom bar strip. High contrast opaque. */
@Composable
internal fun Modifier.galleryChrome(top: Boolean, highContrast: Boolean): Modifier {
    val palette = MaterialTheme.colorScheme
    return drawWithCache {
        onDrawBehind {
            val chromeAlpha = if (highContrast) 1f else if (palette.surface.luminance() < 0.5f) Bloom.chromeAlphaDark else Bloom.chromeAlpha
            drawRect(palette.surface.copy(alpha = chromeAlpha))
            if (size.height >= 1f && (!top || highContrast)) {
                drawRect(
                    palette.onSurface.copy(alpha = if (highContrast) .28f else .08f),
                    topLeft = Offset(0f, if (top) size.height - 1f else 0f),
                    size = Size(size.width, 1f),
                )
            }
        }
    }
}
