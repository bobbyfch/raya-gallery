package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** Real loading, not an artificial animation delay. Reduced/off mode keeps a
 * static mark and indeterminate accessibility state, without an endless loop. */
@Composable
internal fun GalleryLoading(
    modifier: Modifier = Modifier,
    label: String = t("Loading gallery", "Memuat galeri"),
) {
    val animate = LocalMotionMode.current == MotionMode.Penuh
    Box(modifier.clearAndSetSemantics {
        contentDescription = label
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }, contentAlignment = Alignment.Center) {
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
