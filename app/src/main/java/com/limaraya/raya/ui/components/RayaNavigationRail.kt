package com.limaraya.raya.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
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
    onOrderChange: (List<RayaTab>) -> Unit,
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
    var editingOrder by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) { if (!enabled) editingOrder = false }
    if (enabled && editingOrder) {
        BottomBarOrderDialog(
            initialOrder = order,
            onDismiss = { editingOrder = false },
            onSave = { next -> onOrderChange(next); editingOrder = false },
            hapticsEnabled = hapticsEnabled,
            hapticIntensity = hapticIntensity,
        )
    }
    Surface(modifier.width(GALLERY_RAIL_WIDTH_DP.dp).fillMaxHeight(), color = colors.surface) {
        BoxWithConstraints(Modifier.fillMaxHeight().navigationBarsPadding()) {
            val compact = maxHeight < 360.dp
            Column(
                Modifier.verticalScroll(rememberScrollState()).selectableGroup().padding(vertical = if (compact) 3.dp else Bloom.step),
                verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else Bloom.fine),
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
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = if (compact) Bloom.target else 56.dp)
                            .pressScale(interaction, pressedScale = .96f)
                            .combinedClickable(
                                enabled = enabled, role = Role.Tab,
                                onLongClickLabel = t("Reorder tabs", "Atur urutan tab"),
                                onLongClick = {
                                    if (hapticsEnabled) haptics.performHapticFeedback(hapticType(hapticIntensity, longPress = true))
                                    editingOrder = true
                                },
                                hapticFeedbackEnabled = false,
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
                        if (active) Box(Modifier.align(Alignment.CenterStart).size(width = 2.dp, height = 20.dp).background(labelColor))
                        Column(
                            Modifier.padding(horizontal = Bloom.fine, vertical = if (compact) 2.dp else Bloom.step),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else Bloom.fine),
                        ) {
                            Box(
                                Modifier.size(width = 48.dp, height = if (compact) 26.dp else 32.dp)
                                    .clip(RoundedCornerShape(50)).background(wash),
                                contentAlignment = Alignment.Center,
                            ) {
                                RayaIcon(tabIcon(entry, active), null, Modifier.size(Bloom.icon), iconColor)
                                if (entry == RayaTab.Tools && toolsBusy) ToolActivityDot(
                                    Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 5.dp),
                                )
                            }
                            if (showLabels) Text(entry.label, style = MaterialTheme.typography.labelSmall, color = labelColor,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } }
            }
        }
    }
}
