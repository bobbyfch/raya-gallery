package com.limaraya.raya.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.EditorialBlock
import com.limaraya.raya.data.MosaicTile
import com.limaraya.raya.data.mosaicGeometry

/** Only visible blocks compose cells. Exact native layout, no nested scroll
 * container and no per-tile size observer. Placement matches gesture geometry. */
@Composable
internal fun EditorialMosaicLayout(
    block: EditorialBlock,
    spacingDp: Int,
    modifier: Modifier = Modifier,
    tile: @Composable (MosaicTile) -> Unit,
) {
    Layout(
        modifier = modifier,
        content = { block.tiles.forEach { cell -> androidx.compose.runtime.key(cell.offset) { tile(cell) } } },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val geometry = mosaicGeometry(block, width, spacingDp.dp.roundToPx())
        val children = measurables.mapIndexed { index, measurable ->
            val rect = geometry.rects[index]
            measurable.measure(Constraints.fixed(rect.width, rect.height))
        }
        layout(width, constraints.constrainHeight(geometry.height)) {
            children.forEachIndexed { index, child ->
                val rect = geometry.rects[index]
                child.placeRelative(rect.x, rect.y)
            }
        }
    }
}
