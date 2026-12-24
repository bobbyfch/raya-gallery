package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limaraya.raya.R
import com.limaraya.raya.data.t

private val ThumbnailBadgeBackground = Color.Black.copy(alpha = 0.74f)

/** The same fixed-height capsule for text, status icons and native app icons.
 * A text capsule grows horizontally; icon-only capsules stay square. */
@Composable
internal fun ThumbnailBadgeFrame(
    compact: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val scale = thumbnailBadgeScale(compact)
    Box(
        modifier.height(scale.heightDp.dp).widthIn(min = scale.heightDp.dp)
            .clip(RoundedCornerShape(scale.radiusDp.dp)).background(ThumbnailBadgeBackground),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
internal fun ThumbnailBadgeText(label: String, compact: Boolean, modifier: Modifier = Modifier) {
    val scale = thumbnailBadgeScale(compact)
    ThumbnailBadgeFrame(compact, modifier) {
        val textSize = scale.textSp.sp
        BasicText(
            text = label,
            modifier = Modifier.padding(horizontal = scale.paddingDp.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White, fontWeight = FontWeight.Medium,
                fontSize = textSize, lineHeight = TextUnit.Unspecified, fontFeatureSettings = "tnum",
            ),
            maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = textSize, stepSize = 1.sp),
        )
    }
}

@Composable
internal fun ThumbnailBadgeIcon(
    @DrawableRes icon: Int,
    description: String?,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val scale = thumbnailBadgeScale(compact)
    ThumbnailBadgeFrame(compact, modifier) {
        RayaIcon(icon, description, Modifier.size(scale.iconDp.dp), tint = Color.White)
    }
}

private data class MediaBadge(val label: String, @DrawableRes val icon: Int? = null)

/** One shared overlay for real thumbnails and the settings examples.
 * It is passive: no gesture interceptor or per-tile animation. */
@Composable
internal fun BoxScope.ThumbnailBadgeRail(
    ai: Boolean = false,
    gps: Boolean = false,
    favorite: Boolean = false,
    duration: String? = null,
    gif: Boolean = false,
    format: String? = null,
    stackCount: Int = 0,
    quality: String? = null,
    compact: Boolean = false,
    selectionIndicatorVisible: Boolean = false,
) {
    if (!ai && !gps && !favorite && duration == null && !gif && format.isNullOrBlank() &&
        stackCount <= 1 && quality.isNullOrBlank()) return
    val gpsLabel = t("Has GPS location", "Ada lokasi GPS")
    val favoriteLabel = t("Favorite", "Favorit")
    val top = remember(ai, gps, favorite, gpsLabel, favoriteLabel) {
        buildList {
            if (ai) add(MediaBadge("AI"))
            if (gps) add(MediaBadge(gpsLabel, R.drawable.ic_location_on))
            if (favorite) add(MediaBadge(favoriteLabel, R.drawable.ic_favorite))
        }
    }
    val trailing = duration ?: if (gif) "GIF" else null
    val bottom = remember(stackCount, quality, format, trailing) {
        buildList {
            if (stackCount > 1) add(MediaBadge("×$stackCount"))
            quality?.takeIf { it.isNotBlank() }?.let { add(MediaBadge(it)) }
            format?.takeIf { it.isNotBlank() && it != trailing }?.let { add(MediaBadge(it)) }
            trailing?.let { add(MediaBadge(it)) }
        }
    }
    if (top.isEmpty() && bottom.isEmpty()) return
    val badges = remember(top, bottom) { top + bottom }
    val accessibleLabel = remember(badges) { badges.joinToString(", ") { it.label } }
    val scale = thumbnailBadgeScale(compact)
    Layout(
        modifier = Modifier.matchParentSize().padding(scale.insetDp.dp)
            .clearAndSetSemantics { contentDescription = accessibleLabel },
        content = {
            badges.forEach { badge ->
                if (badge.icon != null) ThumbnailBadgeIcon(badge.icon, badge.label, compact)
                else ThumbnailBadgeText(badge.label, compact)
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val children = measurables.map { it.measure(loose) }
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val rowHeight = children.maxOf { it.height }
        val positions = thumbnailBadgeRailPositions(
            width, height, children.take(top.size).map { it.width },
            children.drop(top.size).map { it.width },
            rowHeight, scale.gapDp.dp.roundToPx(), favorite, trailing != null,
            reservedTopHeight = if (selectionIndicatorVisible) 29.dp.roundToPx() else 0,
        )
        layout(width, height) {
            children.forEachIndexed { index, child ->
                positions[index]?.let { point -> child.placeRelative(point.x, point.y) }
            }
        }
    }
}
