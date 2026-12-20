package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.GALLERY_RAIL_WIDTH_DP
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.normalizeTabOrder
import com.limaraya.raya.ui.theme.Bloom

@Composable
internal fun RayaNavigationRail(
    tab: RayaTab,
    order: List<RayaTab>,
    onTab: (RayaTab) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.width(GALLERY_RAIL_WIDTH_DP.dp).fillMaxHeight(), color = colors.surface) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).selectableGroup().padding(vertical = Bloom.step),
            verticalArrangement = Arrangement.spacedBy(Bloom.fine),
        ) {
            normalizeTabOrder(order).forEach { entry ->
                val active = tab == entry
                val tint = (if (active) colors.primary else colors.onSurfaceVariant)
                    .let { if (enabled) it else it.copy(alpha = .48f) }
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .selectable(selected = active, enabled = enabled, role = Role.Tab, onClick = { onTab(entry) })
                        .semantics { if (!showLabels) contentDescription = entry.label },
                    contentAlignment = Alignment.Center,
                ) {
                    if (active) Box(Modifier.align(Alignment.CenterStart).size(width = 2.dp, height = 20.dp).background(tint))
                    Column(
                        Modifier.padding(horizontal = Bloom.fine, vertical = Bloom.step),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Bloom.fine),
                    ) {
                        RayaIcon(tabIcon(entry, active), null, Modifier.size(Bloom.icon), tint)
                        if (showLabels) Text(entry.label, style = MaterialTheme.typography.labelSmall, color = tint,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
