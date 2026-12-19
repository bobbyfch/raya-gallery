package com.limaraya.raya.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.limaraya.raya.R
import com.limaraya.raya.data.DEFAULT_TAB_ORDER
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.moveTab
import com.limaraya.raya.data.normalizeTabOrder
import com.limaraya.raya.data.t
import kotlin.math.abs

@Composable
internal fun BottomBarOrderDialog(
    initialOrder: List<RayaTab>,
    onDismiss: () -> Unit,
    onSave: (List<RayaTab>) -> Unit,
) {
    var order by remember(initialOrder) { mutableStateOf(normalizeTabOrder(initialOrder)) }
    var draggedTab by remember { mutableStateOf<RayaTab?>(null) }
    var dragTravelPx by remember { mutableFloatStateOf(0f) }
    fun finishDrag() {
        draggedTab = null
        dragTravelPx = 0f
    }
    val rowHeight = 52.dp
    val spacing = 4.dp
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Tab order", "Urutan tab")) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                Text(
                    t("Drag a handle or use the arrows.", "Geser pegangan atau gunakan panah."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                order.forEach { tab ->
                    key(tab) {
                        val index = order.indexOf(tab)
                        val active = draggedTab == tab
                        Surface(
                            Modifier.fillMaxWidth().height(rowHeight).zIndex(if (active) 1f else 0f)
                                .graphicsLayer { translationY = if (active) dragTravelPx else 0f },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                            shadowElevation = if (active) 4.dp else 0.dp,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(48.dp)
                                        .semantics {
                                            contentDescription = t("Drag ${tab.label}", "Geser ${tab.label}")
                                        }
                                        .pointerInput(tab) {
                                            val stepPx = (rowHeight + spacing).toPx()
                                            try {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggedTab = tab
                                                        dragTravelPx = 0f
                                                    },
                                                    onDragEnd = ::finishDrag,
                                                    onDragCancel = ::finishDrag,
                                                    onDrag = { change, delta ->
                                                        change.consume()
                                                        dragTravelPx += delta.y
                                                        while (abs(dragTravelPx) > stepPx / 2f) {
                                                            val direction = if (dragTravelPx > 0f) 1 else -1
                                                            val target = order.indexOf(tab) + direction
                                                            if (target !in order.indices) {
                                                                dragTravelPx = 0f
                                                                break
                                                            }
                                                            order = moveTab(order, tab, target)
                                                            dragTravelPx -= direction * stepPx
                                                        }
                                                    },
                                                )
                                            } finally {
                                                if (draggedTab == tab) finishDrag()
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    RayaIcon(
                                        R.drawable.raya_albums_drag,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    tab.label,
                                    Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = { order = moveTab(order, tab, index - 1) },
                                    enabled = index > 0 && draggedTab == null,
                                ) {
                                    RayaIcon(
                                        R.drawable.ic_keyboard_arrow_down,
                                        t("Move ${tab.label} earlier", "Majukan ${tab.label}"),
                                        Modifier.rotate(180f),
                                        tint = if (index > 0) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
                                    )
                                }
                                IconButton(
                                    onClick = { order = moveTab(order, tab, index + 1) },
                                    enabled = index < order.lastIndex && draggedTab == null,
                                ) {
                                    RayaIcon(
                                        R.drawable.ic_keyboard_arrow_down,
                                        t("Move ${tab.label} later", "Mundurkan ${tab.label}"),
                                        tint = if (index < order.lastIndex) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
                                    )
                                }
                            }
                        }
                    }
                }
                TextButton(
                    onClick = { order = DEFAULT_TAB_ORDER },
                    enabled = order != DEFAULT_TAB_ORDER && draggedTab == null,
                    modifier = Modifier.align(Alignment.End),
                ) { Text(t("Reset order", "Reset urutan")) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(order) }, enabled = draggedTab == null) {
                Text(t("Save", "Simpan"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) } },
    )
}
