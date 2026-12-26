package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.t

@Composable
internal fun GridDateHeading(label: String, modifier: Modifier = Modifier) {
    Text(label, modifier.semantics { heading() }.padding(start = 14.dp, top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
        Text(if (count == 1) t("1 item", "1 berkas") else t("$count items", "$count item"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
