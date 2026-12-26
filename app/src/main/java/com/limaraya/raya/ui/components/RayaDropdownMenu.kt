package com.limaraya.raya.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.limaraya.raya.ui.theme.Bloom

internal data class RayaMenuBounds(val minWidth: Int, val maxWidth: Int, val maxHeight: Int)

internal fun rayaMenuBounds(screenWidthDp: Int, screenHeightDp: Int): RayaMenuBounds {
    val width = minOf(320, (screenWidthDp - 32).coerceAtLeast(120))
    return RayaMenuBounds(minOf(184, width), width, minOf(360, (screenHeightDp - 72).coerceAtLeast(96)))
}

/**
 * Shared menu chrome. Keep the Material popup's anchoring, outside/back dismiss,
 * focus, intrinsic sizing and internal scroll; don't add a second scroll container.
 */
@Composable
internal fun RayaDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val window = LocalConfiguration.current
    // Preserve the platform's anchor and insets; wider content can wrap instead of
    // forcing two-column labels into a fixed 244dp menu at large text sizes.
    val bounds = rayaMenuBounds(window.screenWidthDp, window.screenHeightDp)
    val indicator = palette.onSurfaceVariant.copy(alpha = 0.65f)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = bounds.minWidth.dp, max = bounds.maxWidth.dp).heightIn(max = bounds.maxHeight.dp)
            .drawWithContent {
                drawContent()
                val range = scroll.maxValue
                val viewport = scroll.viewportSize
                if (range > 0 && range != Int.MAX_VALUE && viewport > 0) {
                    val inset = 6.dp.toPx()
                    val track = (size.height - inset * 2f).coerceAtLeast(0f)
                    if (track > 0f) {
                        val width = 3.dp.toPx()
                        val thumb = (track * viewport.toFloat() / (viewport.toFloat() + range))
                            .coerceIn(minOf(18.dp.toPx(), track), track)
                        val top = inset + (track - thumb) * (scroll.value.toFloat() / range).coerceIn(0f, 1f)
                        val x = if (layoutDirection == LayoutDirection.Rtl) 3.dp.toPx()
                            else size.width - width - 3.dp.toPx()
                        drawRoundRect(indicator, Offset(x, top), Size(width, thumb), CornerRadius(width / 2))
                    }
                }
            },
        scrollState = scroll,
        offset = offset,
        shape = RoundedCornerShape(Bloom.panelRadius),
        containerColor = palette.surface.copy(alpha = 0.94f),
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(0.5.dp, palette.onSurface.copy(alpha = 0.10f)),
        content = content,
    )
}

/** Menu anatomy is literal: action icons lead, selection checks trail.
 * The old remap moved every action icon to the checkmark slot and made
 * unrelated menus read backwards. */
internal enum class RayaMenuIconSlot { None, Leading, Trailing, Both }

internal fun rayaMenuIconSlot(hasLeading: Boolean, hasTrailing: Boolean): RayaMenuIconSlot = when {
    hasLeading && hasTrailing -> RayaMenuIconSlot.Both
    hasLeading -> RayaMenuIconSlot.Leading
    hasTrailing -> RayaMenuIconSlot.Trailing
    else -> RayaMenuIconSlot.None
}

@Composable
internal fun RayaDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    isSelected: Boolean? = null,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val ink = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        destructive -> colors.error
        else -> colors.onSurface
    }
    DropdownMenuItem(
        text = {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides ink,
            ) { text() }
        },
        onClick = onClick,
        modifier = modifier.heightIn(min = Bloom.target)
            .then(if (isSelected == null) Modifier else Modifier.semantics { selected = isSelected }),
        leadingIcon = leadingIcon?.let { icon ->
            {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides ink,
                ) { icon() }
            }
        },
        trailingIcon = trailingIcon?.let { icon ->
            {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides ink,
                ) { icon() }
            }
        },
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = Bloom.compactGutter, vertical = Bloom.fine),
    )
}
