package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.t

@Composable
internal fun GridDateHeading(label: String, modifier: Modifier = Modifier) {
    Text(label, modifier.semantics { heading() }.padding(start = 14.dp, top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

/** Render flags supplied by each surface, never inspect media from a preview. */
@Composable
internal fun BoxScope.GridIdentityBadges(
    settings: RayaSettings,
    ai: Boolean,
    gps: Boolean,
    favorite: Boolean,
    compact: Boolean = false,
) {
    val showAi = settings.badgeAi && ai
    val showGps = settings.badgeGps && gps
    val showFavorite = settings.badgeFavorite && favorite
    if (!showAi && !showGps && !showFavorite) return
    val scale = thumbnailBadgeScale(compact)
    Layout(
        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(scale.insetDp.dp),
        content = {
            if (showAi) Box { ThumbnailBadgeText("AI", compact) }
            if (showGps) Box {
                ThumbnailBadgeIcon(R.drawable.ic_location_on, t("Has GPS location", "Ada lokasi GPS"), compact)
            }
            if (showFavorite) Box {
                ThumbnailBadgeIcon(R.drawable.ic_favorite, t("Favorite", "Favorit"), compact)
            }
        },
    ) { measurables, constraints ->
        val children = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val gap = scale.gapDp.dp.roundToPx()
        val rowHeight = children.maxOf { it.height }
        val width = constraints.constrainWidth(children.sumOf { it.width } + gap * (children.size - 1))
        val positions = thumbnailTopBadgePositions(width, maxOf(rowHeight, constraints.maxHeight / 2),
            children.map { it.width }, rowHeight, gap, showFavorite)
        val height = constraints.constrainHeight(positions.filterNotNull().maxOfOrNull { it.y + rowHeight } ?: 0)
        layout(width, height) {
            children.forEachIndexed { index, child ->
                positions[index]?.let { point -> child.placeRelative(point.x, point.y) }
            }
        }
    }
}

@Composable
internal fun BoxScope.AlbumCoverStatusBadge(pinned: Boolean, hidden: Boolean, compact: Boolean = false) {
    if (!pinned && !hidden) return
    val scale = thumbnailBadgeScale(compact)
    Row(
        Modifier.align(Alignment.BottomStart).padding(scale.insetDp.dp),
        horizontalArrangement = Arrangement.spacedBy(scale.gapDp.dp),
    ) {
        if (pinned) ThumbnailBadgeIcon(R.drawable.ic_raya_push_pin_fill, t("Pinned", "Disematkan"), compact)
        if (hidden) ThumbnailBadgeIcon(R.drawable.ic_visibility_off, t("Hidden", "Disembunyikan"), compact)
    }
}

@Composable
internal fun AlbumGridCaption(name: String, count: Int, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(modifier) {
        androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
        Text(name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (count == 1) t("1 item", "1 item") else t("$count items", "$count item"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
