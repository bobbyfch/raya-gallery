package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    aiName: String? = null,
    compact: Boolean = false,
) {
    val showAi = settings.badgeAi && ai
    val showGps = settings.badgeGps && gps
    val showFavorite = settings.badgeFavorite && favorite
    if (showAi || showGps) Row(
        Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 4.dp, end = if (showFavorite) 20.dp else 4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val sourceLabel = aiName?.takeIf { !compact && !showGps && !showFavorite && it.isNotBlank() && it != "AI" } ?: "AI"
        if (showAi) Text(sourceLabel,
            Modifier.widthIn(max = 76.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 5.dp, vertical = 2.dp),
            color = Color.White, fontSize = 9.sp, lineHeight = 11.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        if (showGps) Box(
            Modifier.size(18.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.58f)),
            contentAlignment = Alignment.Center,
        ) {
            RayaIcon(R.drawable.ic_location_on, t("Has GPS location", "Ada lokasi GPS"),
                Modifier.size(10.dp), tint = Color(0xFFFFB4A2))
        }
    }
    if (showFavorite) RayaIcon(
        R.drawable.ic_favorite, t("Favorite", "Favorit"),
        Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp), tint = MaterialTheme.colorScheme.secondary,
    )
}

@Composable
internal fun BoxScope.AlbumCoverStatusBadge(pinned: Boolean, hidden: Boolean) {
    if (!pinned && !hidden) return
    Surface(
        Modifier.align(Alignment.BottomStart).padding(6.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (pinned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
            RayaIcon(if (pinned) R.drawable.ic_raya_push_pin_fill else R.drawable.ic_visibility_off,
                contentDescription = null, modifier = Modifier.size(16.dp),
                tint = if (pinned) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
