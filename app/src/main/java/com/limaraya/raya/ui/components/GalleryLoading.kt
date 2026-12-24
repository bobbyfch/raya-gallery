package com.limaraya.raya.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.theme.LocalBloomMotif
import com.limaraya.raya.ui.theme.LocalMotionMode

/** Real loading, not an artificial animation delay. With [skeletonColumns]
 *  the wait is shaped like the grid that is about to appear, which reads
 *  as content arriving instead of a spinner gate; the pulse follows the
 *  motion setting and reduced/off mode stays static. */
@Composable
internal fun GalleryLoading(
    modifier: Modifier = Modifier,
    label: String = t("Loading gallery", "Memuat galeri"),
    skeletonColumns: Int? = null,
) {
    val animate = LocalMotionMode.current == MotionMode.Penuh
    Box(modifier.clearAndSetSemantics {
        contentDescription = label
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }, contentAlignment = Alignment.Center) {
        if (skeletonColumns != null) {
            SkeletonGrid(skeletonColumns.coerceIn(1, 8), animate)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Bloom.compactGutter)) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    if (animate) CircularProgressIndicator(Modifier.size(44.dp), strokeWidth = 2.dp)
                    if (LocalBloomMotif.current) FlowerMotif(Modifier.size(23.dp))
                    else if (!animate) RayaIcon(R.drawable.ic_raya_arrow_clockwise_regular, null, Modifier.size(Bloom.icon))
                }
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SkeletonGrid(columns: Int, animate: Boolean) {
    val pulse = if (animate) {
        val transition = rememberInfiniteTransition(label = "gallerySkeleton")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.7f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "gallerySkeletonAlpha",
        )
    } else null
    val tile = MaterialTheme.colorScheme.surfaceVariant
    Column(
        Modifier.fillMaxSize().padding(2.dp)
            .graphicsLayer { alpha = pulse?.value ?: 0.5f },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(9) {
            Row(
                Modifier.fillMaxWidth().aspectRatio(columns.toFloat()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                repeat(columns) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(tile))
                }
            }
        }
    }
}
