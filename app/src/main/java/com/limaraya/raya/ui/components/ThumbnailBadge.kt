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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
                fontSize = textSize, lineHeight = textSize, fontFeatureSettings = "tnum",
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
