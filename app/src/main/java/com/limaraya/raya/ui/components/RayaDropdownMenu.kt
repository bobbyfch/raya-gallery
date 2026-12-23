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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.limaraya.raya.ui.theme.Bloom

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
    val indicator = palette.onSurfaceVariant.copy(alpha = 0.65f)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = 176.dp, max = 244.dp).heightIn(max = 300.dp)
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
        shape = RoundedCornerShape(18.dp),
        containerColor = palette.surface,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.22f)),
        content = content,
    )
}

@Composable
internal fun RayaDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    DropdownMenuItem(
        text = text,
        onClick = onClick,
        modifier = modifier,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = Bloom.compactGutter),
    )
}
