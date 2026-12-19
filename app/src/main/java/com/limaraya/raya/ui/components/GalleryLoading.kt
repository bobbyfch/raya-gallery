package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.t

/** Centers initial loading within the caller's content area, not inside a lazy-grid cell. */
@Composable
internal fun GalleryLoading(
    modifier: Modifier = Modifier,
    label: String = t("Loading gallery", "Memuat galeri"),
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(28.dp).semantics { contentDescription = label }, strokeWidth = 2.5.dp)
    }
}
