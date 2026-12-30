package com.limaraya.raya.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.GALLERY_RAIL_WIDTH_DP
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.normalizeTabOrder
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.theme.LocalMotionMode

@Composable
internal fun RayaNavigationRail(
    tab: RayaTab,
    order: List<RayaTab>,
    onTab: (RayaTab) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
    hapticsEnabled: Boolean = false,
    hapticIntensity: Int = 2,
    highContrast: Boolean = false,
    toolsBusy: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotionMode.current
    val haptics = LocalHapticFeedback.current
    Surface(modifier.width(GALLERY_RAIL_WIDTH_DP.dp).fillMaxHeight(), color = colors.surface.copy(alpha = if (highContrast) 1f else if (colors.surface.luminance() < 0.5f) Bloom.chromeAlphaDark else Bloom.chromeAlpha)) {
        BoxWithConstraints(Modifier.fillMaxHeight().navigationBarsPadding()) {
            val railHeight = maxHeight
            val compact = railHeight < 360.dp
            // Destinations top-aligned leave unnecessary void under
            // the rail in landscape (550dp on a tablet). Center the
            // group when it fits (M3 rail anatomy); the min-height
            // inner column keeps every pill reachable by scroll when
            // large text makes the group taller than the window.
            Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = railHeight).selectableGroup()
                    .padding(vertical = if (compact) 0.dp else Bloom.step),
                // Celah antar-pill sama dengan dock (8dp), compact 4dp.
                verticalArrangement = Arrangement.spacedBy(
                    if (compact) 2.dp else Bloom.fine, Alignment.CenterVertically,
                ),
            ) {
                normalizeTabOrder(order).forEach { entry -> key(entry) {
                    val active = tab == entry
                    val labelColor by animateColorAsState(
                        (if (active && highContrast) colors.onSurface else if (active) colors.primary else colors.onSurfaceVariant)
                            .let { if (enabled) it else it.copy(alpha = .48f) },
                        motionEffectsSpec(motion), label = "railLabel",
                    )
                    val wash by animateColorAsState(
                        if (active && !highContrast) colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                        motionEffectsSpec(motion), label = "railWash",
                    )
                    val iconColor by animateColorAsState(
                        (if (active && highContrast) colors.onSurface else if (active) colors.onPrimaryContainer else colors.onSurfaceVariant)
                            .let { if (enabled) it else it.copy(alpha = .48f) },
                        motionEffectsSpec(motion), label = "railIcon",
                    )
                    val interaction = remember(entry) { MutableInteractionSource() }
                    // M3 rail anatomy: 56x32dp indicator pill behind the
                    // icon only, 10sp label below it, item 52dp tall in a
                    // 72dp rail. The old 68x52dp pill around icon+label
                    // read giant in 390dp-tall landscape. Ripple is
                    // clipped to the indicator, touch bounds stay the
                    // full 72x52dp item.
                    Column(
                        Modifier.fillMaxWidth()
                            .heightIn(min = if (compact) DockGeometry.railCompactItemHeight else DockGeometry.railItemHeight)
                            .pressScale(interaction, pressedScale = .96f)
                            .clickable(
                                enabled = enabled, role = Role.Tab,
                                interactionSource = interaction, indication = null,
                                onClick = {
                                    if (!active && hapticsEnabled) haptics.performHapticFeedback(
                                        hapticType(hapticIntensity, longPress = false))
                                    onTab(entry)
                                },
                            )
                            .semantics {
                                selected = active
                                if (entry == RayaTab.Tools && toolsBusy) stateDescription = t("Processing files", "Memproses file")
                                if (!showLabels || compact) contentDescription = entry.label
                            }
                            .padding(vertical = if (compact) 0.dp else Bloom.fine),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(DockGeometry.iconLabelGap, Alignment.CenterVertically),
                    ) {
                        Box(
                            Modifier.width(DockGeometry.railIndicatorWidth)
                                .height(if (compact) DockGeometry.railCompactIndicatorHeight else DockGeometry.railIndicatorHeight)
                                .clip(RoundedCornerShape(50))
                                .background(wash),
                            contentAlignment = Alignment.Center,
                        ) {
                            RayaIcon(tabIcon(entry, active), null, Modifier.size(DockGeometry.icon), iconColor)
                            if (entry == RayaTab.Tools && toolsBusy) ToolActivityDot(
                                Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 4.dp),
                            )
                        }
                        if (showLabels) Text(entry.label, style = dockLabelStyle(), color = labelColor,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                } }
            }
            }
        }
    }
}
