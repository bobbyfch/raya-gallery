package com.limaraya.raya.feature.albums

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.limaraya.raya.data.Album
import com.limaraya.raya.data.albumAppPackage
import com.limaraya.raya.ui.components.ThumbnailBadgeFrame
import com.limaraya.raya.ui.components.thumbnailBadgeScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AppBadge(val icon: Bitmap, val label: String, val loadedAt: Long)
private val badgeCache = LruCache<String, AppBadge>(48)

private fun installedBadge(context: Context, packageName: String): AppBadge? = runCatching {
    val pm = context.packageManager
    // The system enforces visibility. Never enumerate installed applications.
    val info = pm.getApplicationInfo(packageName, 0)
    if (!info.enabled) { badgeCache.remove(packageName); return@runCatching null }
    badgeCache.get(packageName)?.takeIf { SystemClock.elapsedRealtime() - it.loadedAt < 60_000L } ?: run {
        val icon = pm.getApplicationIcon(info).toBitmap(64, 64, Bitmap.Config.ARGB_8888)
        AppBadge(icon, pm.getApplicationLabel(info).toString(), SystemClock.elapsedRealtime())
            .also { badgeCache.put(packageName, it) }
    }
}.getOrNull()

@Composable
internal fun BoxScope.AlbumAppBadge(album: Album, enabled: Boolean, compact: Boolean = false) {
    if (!enabled || album.items.isEmpty()) return
    val context = LocalContext.current.applicationContext
    val badge by produceState<AppBadge?>(null, album.items, enabled) {
        value = null
        value = withContext(Dispatchers.IO) {
            val volume = album.items.firstOrNull()?.volumeName ?: return@withContext null
            if (volume.isBlank() || album.items.any { it.volumeName != volume }) return@withContext null
            val owner = albumAppPackage(album.items.asSequence().map { it.relativePath }.asIterable())
                ?: return@withContext null
            installedBadge(context, owner)
        }
    }
    badge?.let { result ->
        val scale = thumbnailBadgeScale(compact)
        ThumbnailBadgeFrame(compact, Modifier.align(Alignment.TopStart).padding(scale.insetDp.dp)) {
            // Native app artwork stays recognizable; the capsule uses the same
            // neutral surface and height as the other passive badges.
            Image(result.icon.asImageBitmap(), contentDescription = result.label,
                modifier = Modifier.size((scale.heightDp - 4).dp))
        }
    }
}
