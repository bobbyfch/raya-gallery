package com.limaraya.raya.ui.components

import com.limaraya.raya.R
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.SelectionMembership
import com.limaraya.raya.data.t

/** Mixed selections offer both explicit operations; no per-item inversion. */
internal fun favoriteSelectionActions(
    membership: SelectionMembership,
    onSet: (Boolean) -> Unit,
): List<SelectionAction> = when (membership) {
    SelectionMembership.Empty -> emptyList()
    SelectionMembership.All -> listOf(
        SelectionAction(SelectionActionId.Favorit, R.drawable.ic_raya_heart_light,
            t("Remove from favorites", "Lepas favorit"), shortLabel = t("Remove", "Lepas")) { onSet(false) },
    )
    SelectionMembership.None, SelectionMembership.Some -> buildList {
        add(SelectionAction(SelectionActionId.Favorit, R.drawable.ic_raya_heart_fill,
            t("Add to favorites", "Tambahkan ke favorit"), shortLabel = t("Favorite", "Favorit")) { onSet(true) })
        if (membership == SelectionMembership.Some) add(
            SelectionAction(SelectionActionId.LepasFavorit, R.drawable.ic_raya_heart_light,
                t("Remove from favorites", "Lepas favorit")) { onSet(false) },
        )
    }
}
