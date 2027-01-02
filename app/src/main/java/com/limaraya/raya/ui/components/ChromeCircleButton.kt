package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.limaraya.raya.ui.theme.Bloom

/** Floating chrome geometry: a 40dp visual circle inside a 48dp touch target. */
internal object ChromeCircle {
    val target = Bloom.target
    val visual = 40.dp
}

/**
 * Shared floating chrome button (back / overflow / chrome actions).
 * Alpha only, no blur: translucent surface at [Bloom.chromeAlpha] (dark
 * variant picked by surface luminance, same recipe as the docked capsule),
 * 0.5dp hairline at onSurface 10%, small shadow. Callers over a forced
 * stage (viewer black/video, editor canvas) pass [containerColor] and
 * [borderColor] already alpha-applied so ink contrast stays theirs.
 */
@Composable
internal fun ChromeCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val container = containerColor ?: palette.surface.copy(
        alpha = if (palette.surface.luminance() < 0.5f) Bloom.chromeAlphaDark else Bloom.chromeAlpha,
    )
    val hairline = borderColor ?: palette.onSurface.copy(alpha = 0.10f)
    IconButton(
        onClick = onClick,
        modifier = modifier.size(ChromeCircle.target).rippleClip(CircleShape),
        enabled = enabled,
    ) {
        Box(
            Modifier
                .size(ChromeCircle.visual)
                .shadow(6.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .then(
                    if (containerColor == null) Modifier.rayaGlass(CircleShape, interactive = true)
                    else Modifier.background(container),
                )
                .border(0.5.dp, hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
internal fun ChromeCircleButton(
    @DrawableRes icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = LocalContentColor.current,
    containerColor: Color? = null,
    borderColor: Color? = null,
) {
    ChromeCircleButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        borderColor = borderColor,
    ) {
        RayaIcon(icon, contentDescription = contentDescription, tint = tint)
    }
}
