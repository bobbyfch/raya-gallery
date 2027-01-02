package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.t
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.theme.LocalMotionMode

/**
 * Shared Raya controls: one geometry language for segmented choices,
 * primary actions, search, compact tiles, captions and sheet headers.
 *
 * Painted capsules use [PillShape], so the corner radius is always half
 * the visual height. Invisible touch bounds never drop below 48dp.
 */
internal object RayaControlGeometry {
    val touchHeight: Dp = Bloom.target
    val segmentedTrackHeight: Dp = Bloom.segmentedTrackHeight
    val segmentedActiveHeight: Dp = Bloom.segmentedActiveHeight
    val segmentedTrackRadius: Dp = segmentedTrackHeight / 2
    val segmentedActiveRadius: Dp = segmentedActiveHeight / 2
    val primaryHeight: Dp = Bloom.controlHeight
    val primaryRadius: Dp = primaryHeight / 2
    val searchHeight: Dp = Bloom.searchHeight
    val searchRadius: Dp = searchHeight / 2
    val choiceChipHeight: Dp = Bloom.choiceChipHeight
    val choiceChipRadius: Dp = choiceChipHeight / 2

    fun pickerColumns(widthDp: Float): Int =
        ((widthDp + 6f) / 90f).toInt().coerceIn(3, 8)

    fun wallpaperColumns(widthDp: Float): Int =
        ((widthDp + 8f) / 92f).toInt().coerceIn(3, 6)
}

@Composable
internal fun <T> RayaSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icons: Map<T, Int> = emptyMap(),
) {
    if (options.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    // Touch bounds are the full 48dp row; the painted track is 44dp and
    // the active pill 36dp, all concentric. Press/focus feedback is
    // painted on the 36dp pill itself, never on the invisible touch box.
    BoxWithConstraints(
        modifier.fillMaxWidth().height(RayaControlGeometry.touchHeight),
        contentAlignment = Alignment.Center,
    ) {
        // An inline track is a sibling beneath the indicator and labels.
        // The root glass overlay paints after the whole tree, sampling those
        // foreground siblings back into the track (blurred text in Collage).
        // Use a tonal local surface here; actual floating chrome keeps glass.
        Box(
            Modifier.fillMaxWidth().height(RayaControlGeometry.segmentedTrackHeight)
                .background(colors.surfaceContainer, PillShape),
        )
        // Pill aktif meluncur spring, sama seperti dock bawah.
        val motion = LocalMotionMode.current
        val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val physical = if (rtl) options.lastIndex - selectedIndex else selectedIndex
        val indicator by animateFloatAsState(
            physical.toFloat(),
            if (motion == MotionMode.Penuh) spring(dampingRatio = 0.84f, stiffness = 460f)
            else snap(),
            label = "segmentedIndicator",
        )
        val itemWidth = (maxWidth - Bloom.fine * 2) / options.size
        val density = LocalDensity.current
        Box(
            Modifier.align(Alignment.CenterStart)
                .offset {
                    IntOffset(
                        with(density) { (Bloom.fine + itemWidth * indicator).roundToPx() }, 0,
                    )
                }
                .width(itemWidth)
                .height(RayaControlGeometry.segmentedActiveHeight)
                .shadow(2.dp, PillShape, clip = false)
                .clip(PillShape)
                .background(if (enabled) colors.primary else colors.onSurface.copy(alpha = 0.24f)),
        )
        Row(
            Modifier.fillMaxWidth().fillMaxHeight()
                .padding(horizontal = Bloom.fine)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { (value, label) ->
                val active = value == selected
                val interaction = remember(value) { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val focused by interaction.collectIsFocusedAsState()
                val itemColor by animateColorAsState(
                    when {
                        !enabled -> colors.onSurface.copy(alpha = 0.38f)
                        active -> colors.onPrimary
                        else -> colors.onSurfaceVariant
                    },
                    motionEffectsSpec(LocalMotionMode.current), label = "segmentedColor",
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .pressScale(interaction, pressedScale = 0.97f)
                        .selectable(
                            selected = active,
                            enabled = enabled,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.RadioButton,
                        ) { onSelect(value) }
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(RayaControlGeometry.segmentedActiveHeight)
                            .clip(PillShape)
                            .background(
                                if (!active && (pressed || focused))
                                    colors.onSurface.copy(alpha = 0.08f)
                                else Color.Transparent
                            )
                            .then(
                                if (active || focused) Modifier.border(
                                    0.5.dp,
                                    colors.onSurface.copy(alpha = if (focused) 0.24f else 0.08f),
                                    PillShape,
                                ) else Modifier
                            )
                            .padding(horizontal = Bloom.step),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        icons[value]?.let { icon ->
                            RayaIcon(
                                icon,
                                null,
                                Modifier.size(Bloom.smallIcon),
                                tint = itemColor,
                            )
                            Spacer(Modifier.width(Bloom.fine))
                        }
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = itemColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RayaChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember(label, selected) { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val chipBg by animateColorAsState(
        when {
            selected -> colors.primary
            pressed || focused -> colors.onSurface.copy(alpha = 0.10f)
            else -> colors.surfaceContainerHigh
        },
        motionEffectsSpec(LocalMotionMode.current), label = "chipBg",
    )
    val chipFg by animateColorAsState(
        when {
            !enabled -> colors.onSurface.copy(alpha = 0.38f)
            selected -> colors.onPrimary
            else -> colors.onSurfaceVariant
        },
        motionEffectsSpec(LocalMotionMode.current), label = "chipFg",
    )
    // 48dp touch bounds, 36dp painted pill; feedback stays on the pill.
    Box(
        modifier.heightIn(min = RayaControlGeometry.touchHeight)
            .pressScale(interaction, pressedScale = 0.97f)
            .selectable(
                selected = selected,
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(RayaControlGeometry.choiceChipHeight)
                .clip(PillShape)
                .background(chipBg)
                .then(
                    if (focused) Modifier.border(
                        0.5.dp, colors.onSurface.copy(alpha = 0.24f), PillShape,
                    ) else Modifier
                )
                .padding(horizontal = Bloom.compactGutter),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                RayaIcon(
                    icon,
                    null,
                    Modifier.size(Bloom.smallIcon),
                    tint = chipFg,
                )
                Spacer(Modifier.width(Bloom.fine))
            } else if (leading != null) {
                leading()
                Spacer(Modifier.width(Bloom.fine))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = chipFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun RayaPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    @DrawableRes icon: Int? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember(label) { MutableInteractionSource() }
    val container = when {
        !enabled -> colors.onSurface.copy(alpha = 0.12f)
        danger -> colors.error
        else -> colors.primary
    }
    val content = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        danger -> colors.onError
        else -> colors.onPrimary
    }
    Box(
        modifier.heightIn(min = RayaControlGeometry.primaryHeight)
            .pressScale(interaction, pressedScale = 0.98f)
            .rippleClip(PillShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .background(container, PillShape)
            .padding(horizontal = Bloom.area),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                RayaIcon(icon, null, Modifier.size(Bloom.smallIcon), tint = content)
                Spacer(Modifier.width(Bloom.step))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun RayaSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    @DrawableRes icon: Int? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember(label) { MutableInteractionSource() }
    val content = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        danger -> colors.error
        else -> colors.onSurface
    }
    Box(
        modifier.heightIn(min = RayaControlGeometry.primaryHeight)
            .pressScale(interaction, pressedScale = 0.98f)
            .rippleClip(PillShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .rayaGlass(PillShape, interactive = true)
            .padding(horizontal = Bloom.area),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                RayaIcon(icon, null, Modifier.size(Bloom.smallIcon), tint = content)
                Spacer(Modifier.width(Bloom.step))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Filled search/text pill. No outline, no floating label, 48dp tall. */
@Composable
internal fun RayaSearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = R.drawable.ic_raya_magnifying_glass_light,
    clearContentDescription: String = t("Clear search", "Hapus pencarian"),
    imeAction: ImeAction = ImeAction.Search,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().height(RayaControlGeometry.searchHeight)
            .clip(PillShape)
            .rayaGlass(PillShape, clarity = 0.2f, interactive = true)
            .padding(start = Bloom.gutter, end = Bloom.fine),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            RayaIcon(
                leadingIcon,
                null,
                Modifier.size(Bloom.icon),
                tint = colors.onSurfaceVariant,
            )
            Spacer(Modifier.width(Bloom.step))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }, enabled = enabled) {
                RayaIcon(
                    R.drawable.ic_raya_x_regular,
                    clearContentDescription,
                    Modifier.size(Bloom.smallIcon),
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** Locked two-line card caption: title and meta baselines never drift. */
@Composable
internal fun RayaCardCaption(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().heightIn(min = Bloom.captionHeight)
            .padding(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Compact shortcut tile with a locked one-line anatomy. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RayaCompactTile(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    pinned: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember(title) { MutableInteractionSource() }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(Bloom.panelRadius)
    Box(
        modifier.fillMaxWidth().heightIn(min = Bloom.compactTileHeight)
            .pressScale(interaction, pressedScale = 0.985f)
            .rippleClip(shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = longClickLabel,
            )
            .background(colors.surfaceContainer, shape)
            // 48dp content + 4dp top/bottom = 56dp.
            .padding(horizontal = Bloom.compactGutter, vertical = Bloom.fine),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Bloom.target),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Bloom.step),
        ) {
            if (icon != null) RayaIcon(icon, null, Modifier.size(Bloom.icon), tint = colors.primary)
            Text(
                title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (pinned) RayaIcon(
                R.drawable.ic_raya_push_pin_fill,
                t("Pinned", "Disematkan"),
                Modifier.size(15.dp),
                tint = colors.primary,
            )
        }
    }
}

/**
 * One utility row for Memories, Tools and similar shortcuts: circled icon,
 * one-line title and subtitle, chevron. Optional pin mark and long-press
 * manage action keep the same anatomy.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RayaUtilityRow(
    title: String,
    subtitle: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pinned: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(Bloom.panelRadius)
    Row(
        modifier.fillMaxWidth().heightIn(min = Bloom.utilityRowHeight)
            .pressScale(interaction, pressedScale = 0.985f)
            .rippleClip(shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = longClickLabel,
            )
            .background(colors.surfaceContainer, shape)
            .padding(horizontal = Bloom.compactGutter, vertical = Bloom.step),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Bloom.step),
    ) {
        Box(
            Modifier.size(36.dp).clip(PillShape).background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            RayaIcon(icon, null, Modifier.size(Bloom.icon), tint = colors.onPrimaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (pinned) RayaIcon(
            R.drawable.ic_raya_push_pin_fill,
            t("Pinned", "Disematkan"),
            Modifier.size(15.dp),
            tint = colors.primary,
        )
        RayaIcon(
            R.drawable.ic_native_chevron_right,
            null,
            Modifier.size(Bloom.smallIcon),
            tint = colors.onSurfaceVariant,
        )
    }
}

/** Sheet/dialog header: title left, one 48dp close target right. */
@Composable
internal fun RayaSheetHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    closeEnabled: Boolean = true,
    closeContentDescription: String = t("Close", "Tutup"),
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Bloom.step),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ChromeCircleButton(
            icon = R.drawable.ic_raya_x_regular,
            contentDescription = closeContentDescription,
            onClick = onClose,
            enabled = closeEnabled,
        )
    }
}
