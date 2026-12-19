package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R

/** Compact secondary action. The readable label is still exposed to TalkBack. */
@Composable
internal fun NativeIconAction(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tonal: Boolean = false,
) {
    val content: @Composable () -> Unit = {
        RayaIcon(
            icon, label, Modifier.size(22.dp),
            tint = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        )
    }
    if (tonal) FilledTonalIconButton(onClick, modifier, enabled = enabled, content = content)
    else IconButton(onClick, modifier, enabled = enabled, content = content)
}

/** For a named destination or command whose meaning is not obvious from an icon. */
@Composable
internal fun NativeActionRow(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { RayaIcon(icon, null, Modifier.size(22.dp)) },
        trailingContent = { RayaIcon(R.drawable.ic_native_chevron_right, null, Modifier.size(20.dp)) },
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
    )
}
