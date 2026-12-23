package com.limaraya.raya.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.Bloom

/** The subtle, stationary thumb shows when content continues, without adding
 * an animation, overlaying actions, or creating a second scrollable container. */
internal fun Modifier.rayaScrollCue(scroll: ScrollState, color: Color): Modifier = drawWithContent {
    drawContent()
    val range = scroll.maxValue
    val viewport = scroll.viewportSize
    if (range > 0 && range != Int.MAX_VALUE && viewport > 0) {
        val inset = 6.dp.toPx()
        val track = (size.height - inset * 2f).coerceAtLeast(0f)
        if (track > 0f) {
            val width = 3.dp.toPx()
            val thumb = (track * viewport.toFloat() / (viewport.toFloat() + range))
                .coerceIn(minOf(18.dp.toPx(), track), track)
            val top = inset + (track - thumb) * (scroll.value.toFloat() / range).coerceIn(0f, 1f)
            val x = if (layoutDirection == LayoutDirection.Rtl) inset else size.width - width - inset
            drawRoundRect(color, Offset(x, top), Size(width, thumb), CornerRadius(width / 2))
        }
    }
}

/** Drop-in styling for simple dialogs. Existing slots and window behavior are retained. */
@Composable
internal fun RayaAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
    modifier: Modifier = Modifier,
    editor: Boolean = false,
) {
    val colors = if (editor) editorDialogColors else MaterialTheme.colorScheme
    val accessibleTitle: @Composable (() -> Unit)? = if (title != null) {
        { Box(Modifier.semantics(mergeDescendants = true) { heading() }) { title() } }
    } else null
    MaterialTheme(colorScheme = colors) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            modifier = modifier.widthIn(max = 392.dp),
            title = accessibleTitle,
            text = text,
            icon = icon,
            shape = RoundedCornerShape(Bloom.sheetRadius),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            properties = properties,
        )
    }
}

/** For dialogs with three or more actions or dynamic bodies. One scroll surface at large fonts. */
@Composable
internal fun RayaDialog(
    title: String,
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    contextLabel: String? = null,
    message: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val generous = screenHeight >= 520 && LocalDensity.current.fontScale <= 1.3f
    val titleAndMessage: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(Bloom.compactGutter)) {
            Column(verticalArrangement = Arrangement.spacedBy(Bloom.fine)) {
                contextLabel?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.primary) }
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) { message() }
        }
    }
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        Surface(
            modifier = Modifier.widthIn(max = 392.dp).fillMaxWidth()
                .heightIn(max = (screenHeight - 56).coerceAtLeast(160).dp),
            shape = RoundedCornerShape(Bloom.sheetRadius),
            color = colors.surface,
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .48f)),
        ) {
            if (generous) {
                // Leave enough room for the action group on standard phones.
                // The body can scroll independently, keeping decisions available.
                Column(Modifier.padding(Bloom.gutter),
                    verticalArrangement = Arrangement.spacedBy(Bloom.compactGutter)) {
                    Column(
                        Modifier.fillMaxWidth().weight(1f, fill = false)
                            .rayaScrollCue(scroll, colors.onSurfaceVariant.copy(alpha = .62f))
                            .verticalScroll(scroll)
                    ) { titleAndMessage() }
                    Column(verticalArrangement = Arrangement.spacedBy(Bloom.fine)) { actions() }
                }
            } else {
                // At 200% font or in short windows, several action rows might
                // not fit either. One clearly scrollable surface avoids clipping
                // decisions and respects platform font scaling.
                Column(
                    Modifier.rayaScrollCue(scroll, colors.onSurfaceVariant.copy(alpha = .62f))
                        .verticalScroll(scroll).padding(Bloom.gutter),
                    verticalArrangement = Arrangement.spacedBy(Bloom.compactGutter),
                ) {
                    titleAndMessage()
                    Column(verticalArrangement = Arrangement.spacedBy(Bloom.fine)) { actions() }
                }
            }
        }
    }
}

@Composable
internal fun RayaDialogPrimary(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = Bloom.target)) {
        Text(label)
    }
}

@Composable
internal fun RayaDialogSecondary(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    TextButton(onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = Bloom.target)) {
        val colors = MaterialTheme.colorScheme
        Text(label, color = if (!enabled) Color.Unspecified else if (danger) colors.error else colors.onSurfaceVariant)
    }
}

private val editorDialogColors = darkColorScheme(
    surface = Color(0xFF202023),
    onSurface = Color(0xFFF5F4F1),
    onSurfaceVariant = Color(0xFFBBB8BC),
    primary = Color(0xFFBACBFF),
    onPrimary = Color(0xFF182341),
    secondaryContainer = Color(0xFF31343D),
    onSecondaryContainer = Color(0xFFF2F0F3),
    outlineVariant = Color(0xFF5A585D),
    error = Color(0xFFFFB4AB),
)

@Composable
internal fun RayaEditorExitDialog(
    canKeepDraft: Boolean,
    saving: Boolean,
    draftWriteFailed: Boolean,
    onKeepEditing: () -> Unit,
    onKeepDraft: () -> Unit,
    onDiscard: () -> Unit,
) {
    MaterialTheme(colorScheme = editorDialogColors) {
        RayaDialog(
            title = if (canKeepDraft) t("Leave editor?", "Keluar dari editor?") else t("Discard edits?", "Buang editan?"),
            onDismissRequest = { if (!saving) onKeepEditing() },
            message = {
                Text(
                    when {
                        draftWriteFailed -> t("The draft couldn't be saved. Your edits are still here.",
                            "Draf gagal disimpan. Editanmu masih ada.")
                        canKeepDraft -> t("Save a draft to pick up where you left off.",
                            "Simpan draf untuk lanjut nanti.")
                        else -> t("Your original photo stays unchanged.", "Foto asli tetap utuh.")
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            actions = {
                if (canKeepDraft) {
                    RayaDialogPrimary(
                        if (saving) t("Saving draft…", "Menyimpan draf…") else t("Keep draft", "Simpan draf"),
                        onClick = onKeepDraft, enabled = !saving,
                    )
                    FilledTonalButton(
                        onClick = onKeepEditing, enabled = !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Bloom.target),
                    ) { Text(t("Keep editing", "Lanjut edit")) }
                } else {
                    RayaDialogPrimary(t("Keep editing", "Lanjut edit"), onClick = onKeepEditing, enabled = !saving)
                }
                RayaDialogSecondary(t("Discard edits", "Buang editan"), onClick = onDiscard,
                    enabled = !saving, danger = true)
            },
        )
    }
}
