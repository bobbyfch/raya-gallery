package com.limaraya.raya.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.grid.LazyGridState
import com.limaraya.raya.data.GalleryPreviewPolicy
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Observe actual OS signals; no polling, wake locks or new permission. */
@Composable
internal fun rememberGalleryPowerSave(): Boolean {
    val context = LocalContext.current.applicationContext
    val manager = remember(context) { context.getSystemService(PowerManager::class.java) }
    fun conserving(): Boolean {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 0) ?: 0
        val charging = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        return manager?.isPowerSaveMode == true || (!charging && level >= 0 && scale > 0 && level * 100L <= scale * 15L)
    }
    var saving by remember(context) { mutableStateOf(conserving()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                saving = conserving()
            }
        }
        val filter = IntentFilter().apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        saving = conserving()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return saving
}


/** One observer per visible grid: do not request higher-detail previews until a fling settles. */
@Composable
internal fun rememberGallerySettled(gridState: LazyGridState): Boolean {
    val settled by produceState(!gridState.isScrollInProgress, gridState) {
        snapshotFlow { gridState.isScrollInProgress }.distinctUntilChanged().collectLatest { scrolling ->
            if (scrolling) value = false
            else {
                delay(220)
                value = true
            }
        }
    }
    return settled
}

@Composable
internal fun rememberGalleryPreviewSize(key: Any, policy: GalleryPreviewPolicy, settled: Boolean): Int {
    var previewSize by remember(key, policy) {
        mutableIntStateOf(if (settled) policy.settledSize else policy.movingSize)
    }
    LaunchedEffect(settled, policy) {
        // Never downgrade an already loaded cell just because browsing starts.
        if (settled) previewSize = policy.settledSize
    }
    return previewSize
}
