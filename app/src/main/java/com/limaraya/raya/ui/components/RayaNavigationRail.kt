package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.normalizeTabOrder

@Composable
internal fun RayaNavigationRail(
    tab: RayaTab,
    order: List<RayaTab>,
    onTab: (RayaTab) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.width(84.dp).fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(vertical = 10.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            normalizeTabOrder(order).forEach { entry ->
                val icon = when (entry) {
                    RayaTab.Timeline -> if (entry == tab) R.drawable.ic_raya_grid_four_fill else R.drawable.ic_raya_grid_four_light
                    RayaTab.Album -> if (entry == tab) R.drawable.ic_raya_folder_fill else R.drawable.ic_raya_folder_light
                    RayaTab.Collections -> if (entry == tab) R.drawable.ic_raya_user_circle_fill else R.drawable.ic_raya_user_circle_light
                    RayaTab.Tools -> if (entry == tab) R.drawable.ic_raya_wrench_fill else R.drawable.ic_raya_wrench_light
                }
                NavigationRailItem(
                    selected = tab == entry, onClick = { onTab(entry) }, enabled = enabled,
                    icon = { RayaIcon(icon, contentDescription = null) },
                    label = { Text(entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
    }
}
