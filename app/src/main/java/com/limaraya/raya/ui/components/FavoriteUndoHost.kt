package com.limaraya.raya.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.t
import kotlinx.coroutines.flow.collectLatest

/** One host for reversible app-local membership actions. */
@Composable
internal fun FavoriteUndoHost(vm: RayaViewModel, visible: Boolean, modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    LaunchedEffect(vm, host, visible) {
        if (!visible) return@LaunchedEffect
        vm.favoriteUndo.collectLatest { pending ->
            if (pending != null) {
                val result = host.showSnackbar(
                    message = if (pending.favorite)
                        t("${pending.change.count} added to favorites", "${pending.change.count} masuk favorit")
                    else t("${pending.change.count} removed from favorites", "${pending.change.count} lepas favorit"),
                    actionLabel = t("Undo", "Urungkan"),
                    withDismissAction = true,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) vm.undoFavorites(pending.id)
                else vm.dismissFavoriteUndo(pending.id)
            }
        }
    }
    if (visible) SnackbarHost(hostState = host, modifier = modifier)
}
