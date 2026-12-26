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
import androidx.compose.foundation.layout.width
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
            val compact = maxHeight < 360.dp
            Column(
                Modifier.verticalScroll(rememberScrollState()).selectableGroup().padding(vertical = if (compact) 4.dp else Bloom.step),
                // Celah antar-pill sama dengan dock (8dp), compact 4dp.
                verticalArrangement = Arrangement.spacedBy(if (compact) Bloom.fine else Bloom.step),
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
                    // Sekeluarga dock: pill 68×56dp (compact 68×48dp) di
                    // rail 84dp, tepi 8dp, radius kapsul penuh, ikon 24dp
                    // + label 10sp sama dengan dock, bounds clickable =
                    // pill aktif sehingga ripple terpotong pill.
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = DockGeometry.railHorizontalPadding)
                            .heightIn(min = if (compact) DockGeometry.railCompactPillHeight else DockGeometry.railPillHeight)
                            .rippleClip()
                            .background(wash)
                            .pressScale(interaction, pressedScale = .96f)
                            .clickable(
                                enabled = enabled, role = Role.Tab,
                                interactionSource = interaction, indication = androidx.compose.material3.ripple(),
                                onClick = {
                                    if (!active && hapticsEnabled) haptics.performHapticFeedback(
                                        hapticType(hapticIntensity, longPress = false))
                                    onTab(entry)
                                },
                            )
                            .semantics {
                                selected = active
                                if (entry == RayaTab.Tools && toolsBusy) stateDescription = t("Processing files", "Memproses file")
                                if (!showLabels) contentDescription = entry.label
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            Modifier.padding(horizontal = Bloom.fine, vertical = Bloom.fine),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(DockGeometry.iconLabelGap),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                RayaIcon(tabIcon(entry, active), null, Modifier.size(DockGeometry.icon), iconColor)
                                if (entry == RayaTab.Tools && toolsBusy) ToolActivityDot(
                                    Modifier.align(Alignment.TopEnd).offset(x = 9.dp, y = (-2).dp),
                                )
                            }
                            if (showLabels) Text(entry.label, style = dockLabelStyle(), color = labelColor,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                } }
            }
        }
    }
}
