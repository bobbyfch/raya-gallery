package com.limaraya.raya.ui.components

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.view.View
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.limaraya.raya.data.GalleryGlassMaterial
import com.limaraya.raya.data.GalleryGlassMode
import com.limaraya.raya.data.resolveGalleryGlassMaterial

/**
 * A route-local media display list, never a bitmap or an app screenshot.
 * Only the active gallery body's scrollable content may export a layer. Bars
 * stay siblings (never exported themselves), avoiding feedback and recursive
 * glass. Secure routes, editors and full-screen video are not hosted here.
 */
@Stable
private class GlassHostState(val material: GalleryGlassMaterial) {
    var source by mutableStateOf<LayerBackdrop?>(null)
}

private val LocalGalleryGlass = staticCompositionLocalOf<GlassHostState?> { null }
// Geometry must not change when glass falls back during thermal/energy change.
private val LocalGalleryGlassLayout = staticCompositionLocalOf { false }
private val TopUnderlay = 12.dp
private val ChromeShape = RoundedCornerShape(0.dp)

@Composable
internal fun GalleryGlassHost(
    highContrast: Boolean,
    mode: GalleryGlassMode = GalleryGlassMode.Auto,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current.applicationContext
    var hardwareAccelerated by remember(view) { mutableStateOf(view.isHardwareAccelerated) }
    var foreground by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(view, lifecycle) {
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                hardwareAccelerated = v.isHardwareAccelerated
            }
            override fun onViewDetachedFromWindow(v: View) { hardwareAccelerated = false }
        }
        val lifecycleObserver = LifecycleEventObserver { _, _ ->
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        view.addOnAttachStateChangeListener(attachListener)
        lifecycle.addObserver(lifecycleObserver)
        hardwareAccelerated = view.isHardwareAccelerated
        foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose {
            view.removeOnAttachStateChangeListener(attachListener)
            lifecycle.removeObserver(lifecycleObserver)
        }
    }

    val canRender = Build.VERSION.SDK_INT >= 31 && hardwareAccelerated && foreground &&
        !highContrast && mode != GalleryGlassMode.Solid
    val activityManager = remember(context) { context.getSystemService(ActivityManager::class.java) }
    val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
    val totalRam = remember(activityManager) {
        runCatching {
            ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }.totalMem
        }.getOrDefault(0L)
    }
    val lowRam = remember(activityManager) { activityManager?.isLowRamDevice ?: true }
    // Unknown/unobserved system state is intentionally conservative.
    var batterySaver by remember(powerManager) { mutableStateOf(true) }
    var thermalConstrained by remember(powerManager) { mutableStateOf(true) }

    // Do not watch system events when no renderer is in use or the app isn't
    // foreground. Refresh policy before reactivating the source after resume.
    DisposableEffect(context, powerManager, canRender) {
        if (!canRender || powerManager == null) {
            onDispose { }
        } else {
            batterySaver = runCatching { powerManager.isPowerSaveMode }.getOrDefault(true)
            thermalConstrained = runCatching {
                powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
            }.getOrDefault(true)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    batterySaver = runCatching { powerManager.isPowerSaveMode }.getOrDefault(true)
                }
            }
            val registered = runCatching {
                ContextCompat.registerReceiver(
                    context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
            }.isSuccess
            if (!registered) batterySaver = true
            val thermalListener = PowerManager.OnThermalStatusChangedListener { status ->
                thermalConstrained = status >= PowerManager.THERMAL_STATUS_MODERATE
            }
            val thermalRegistered = runCatching {
                powerManager.addThermalStatusListener(context.mainExecutor, thermalListener)
            }.isSuccess
            if (!thermalRegistered) thermalConstrained = true
            onDispose {
                if (registered) runCatching { context.unregisterReceiver(receiver) }
                if (thermalRegistered) runCatching { powerManager.removeThermalStatusListener(thermalListener) }
                batterySaver = true
                thermalConstrained = true
            }
        }
    }

    val material = if (canRender) resolveGalleryGlassMaterial(
        mode, Build.VERSION.SDK_INT, hardwareAccelerated, highContrast,
        batterySaver, lowRam, thermalConstrained, totalRam,
    ) else GalleryGlassMaterial.Solid
    val host = remember(material) {
        if (material == GalleryGlassMaterial.Solid) null else GlassHostState(material)
    }
    // One provider and one content call location. No Home subtree remount or
    // scroll reset when a preference, focus, power or thermal state changes.
    CompositionLocalProvider(
        LocalGalleryGlass provides host,
        LocalGalleryGlassLayout provides true,
        content = content,
    )
}

/** Apply to the real media/list body, outside of all chrome. */
@Composable
internal fun Modifier.galleryGlassSource(): Modifier {
    val host = LocalGalleryGlass.current ?: return this
    // Each mounted active body owns its layer. A newly mounted tab may register
    // before the departing tab disposes; don't accidentally clear its source.
    val backdrop = rememberLayerBackdrop()
    DisposableEffect(host, backdrop) {
        host.source = backdrop
        onDispose { if (host.source === backdrop) host.source = null }
    }
    return this.layerBackdrop(backdrop)
}

/**
 * Allow a small portion of the header to genuinely overlay the scrolling body.
 * Apply galleryGlassTopInset() in its lazy content padding, not outside the
 * scrolling viewport; the resting position remains unchanged.
 *
 * The underlay is always the same for hosted Home, including Solid mode. A
 * power/thermal fallback only stops recording/render effects, not reflow.
 */
@Composable
internal fun Modifier.galleryGlassTopOverlap(): Modifier {
    if (!LocalGalleryGlassLayout.current) return this
    return this.layout { measurable, constraints ->
        if (!constraints.hasBoundedHeight || constraints.maxHeight <= 0) {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
        } else {
            val overlap = TopUnderlay.roundToPx()
            val placeable = measurable.measure(
                constraints.copy(
                    minHeight = constraints.minHeight + overlap,
                    maxHeight = constraints.maxHeight + overlap,
                ),
            )
            layout(placeable.width, placeable.height - overlap) {
                placeable.placeRelative(0, -overlap)
            }
        }
    }
}

@Composable
internal fun galleryGlassTopInset(): Dp = if (LocalGalleryGlassLayout.current) TopUnderlay else 0.dp

/** One restrained effect per navigation surface, not per cell/control. */
@Composable
internal fun Modifier.renderGalleryGlass(top: Boolean, highContrast: Boolean): Modifier {
    val palette = MaterialTheme.colorScheme
    val host = LocalGalleryGlass.current
    val source = host?.source
    return if (highContrast || host == null || source == null) {
        // Solid really is solid: no media behind chrome in high contrast,
        // low resource conditions, unsupported Android or the selected mode.
        drawWithCache {
            onDrawBehind {
                drawRect(palette.surface)
                drawBoundary(top, highContrast, palette.onSurface)
            }
        }
    } else {
        // Backdrop 2.0.2 uses a bounded foreground RenderEffect layer and
        // stable Android 12+ blur. Its lens is API-guarded (API 33+). Use
        // drawPlainBackdrop to avoid extra shadow/highlight passes per bar.
        drawPlainBackdrop(
            backdrop = source,
            shape = { ChromeShape },
            effects = {
                val blurred = runCatching { blur(if (top) 10.dp.toPx() else 14.dp.toPx()) }.isSuccess
                if (blurred && host.material == GalleryGlassMaterial.Liquid &&
                    Build.VERSION.SDK_INT >= 33
                ) {
                    // Tiny bounded edge refraction. No chromatic aberration,
                    // full-screen shader or animated effect recompilation.
                    runCatching {
                        lens(
                            refractionHeight = if (top) 6.dp.toPx() else 10.dp.toPx(),
                            refractionAmount = if (top) 2.dp.toPx() else 4.dp.toPx(),
                        )
                    }
                }
            },
            onDrawBehind = { drawRect(palette.surface) },
            onDrawSurface = {
                // Preserve legible labels atop saturated real thumbnails.
                // Bottom chrome is frosted more heavily than the top.
                drawRect(palette.surface.copy(alpha = if (top) .73f else .82f))
            },
            onDrawFront = { drawBoundary(top, false, palette.onSurface) },
        )
    }
}

private fun DrawScope.drawBoundary(top: Boolean, highContrast: Boolean, ink: Color) {
    if (size.height >= 1f && (!top || highContrast)) {
        drawRect(
            ink.copy(alpha = if (highContrast) .28f else .08f),
            topLeft = Offset(0f, if (top) size.height - 1f else 0f),
            size = Size(size.width, 1f),
        )
    }
}
