package com.limaraya.raya.feature.shortcuts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.photoPickerIdentity

/** Existing Settings and viewer actions navigate to one full-screen studio. */
@Composable
internal fun PhotoWidgetDialog(
    item: MediaItem?,
    onDismiss: () -> Unit,
    isSourceCurrent: () -> Boolean = { false },
) {
    val context = LocalContext.current
    val latestItem by rememberUpdatedState(item)
    val currentCheck by rememberUpdatedState(isSourceCurrent)
    LaunchedEffect(Unit) {
        val selected = latestItem
        if (selected == null || (selected.isWidgetPhotoEligible() && currentCheck())) {
            PhotoWidgetStudioActivity.open(context, selected?.photoPickerIdentity())
        }
        onDismiss()
    }
}
