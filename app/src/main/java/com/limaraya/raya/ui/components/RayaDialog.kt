package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.limaraya.raya.R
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
            val width = 2.dp.toPx()
            val thumb = (track * viewport.toFloat() / (viewport.toFloat() + range))
                .coerceIn(minOf(18.dp.toPx(), track), track)
            val top = inset + (track - thumb) * (scroll.value.toFloat() / range).coerceIn(0f, 1f)
            val x = if (layoutDirection == LayoutDirection.Rtl) inset else size.width - width - inset
            drawRoundRect(color, Offset(x, top), Size(width, thumb), CornerRadius(width / 2))
        }
    }
}

/** Shared dialog with one bounded vertical scroll owner.
 * Supply plain Column/Row content to [text]; do not add another verticalScroll
 * to the body. Horizontal strips and deliberately bounded lazy pickers can
 * still scroll independently. The outer body already handles short windows.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    // Short landscape windows (844×390dp) cannot fit a tall body plus
    // title and actions: cap the dialog and scroll only the body, so
    // the decision buttons never clip off-screen. Tall windows keep
    // the natural height; the caps only bite when space runs out.
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val bodyScroll = rememberScrollState()
    val accessibleText: @Composable (() -> Unit)? = if (text != null) {
        {
            Box(
                Modifier.heightIn(max = (screenHeight - 184).coerceIn(96, 640).dp)
                    .rayaScrollCue(bodyScroll, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .32f))
                    .verticalScroll(bodyScroll),
            ) { text() }
        }
    } else null
    MaterialTheme(colorScheme = colors) {
        // Material AlertDialog's fixed title/spacing/CTA consumes most of a
        // 320dp landscape window. Put the title and fields in one bounded
        // scroll surface, with the action group always reachable.
        if (screenHeight < 420 || LocalDensity.current.fontScale > 1.45f) {
            val largeText = LocalDensity.current.fontScale > 1.45f
            val content: @Composable () -> Unit = {
                icon?.invoke()
                ProvideTextStyle(MaterialTheme.typography.titleLarge) { accessibleTitle?.invoke() }
                if (text != null) ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() }
            }
            val actions: @Composable () -> Unit = {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
            Dialog(onDismissRequest = onDismissRequest, properties = properties) {
                Surface(
                    modifier = modifier.widthIn(max = 392.dp).fillMaxWidth()
                        .heightIn(max = (screenHeight - 24).coerceAtLeast(160).dp),
                    shape = RoundedCornerShape(Bloom.sheetRadius),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    if (largeText) {
                        Column(Modifier.rayaScrollCue(bodyScroll, colors.onSurfaceVariant.copy(alpha = .32f))
                            .verticalScroll(bodyScroll).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            content()
                            actions()
                        }
                    } else {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.fillMaxWidth().weight(1f, fill = false)
                                .rayaScrollCue(bodyScroll, colors.onSurfaceVariant.copy(alpha = .32f))
                                .verticalScroll(bodyScroll),
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                content()
                            }
                            actions()
                        }
                    }
                }
            }
        } else AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            modifier = modifier.widthIn(max = 392.dp)
                .heightIn(max = (screenHeight - 56).coerceAtLeast(160).dp),
            title = accessibleTitle,
            text = accessibleText,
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
                            .rayaScrollCue(scroll, colors.onSurfaceVariant.copy(alpha = .32f))
                            .verticalScroll(scroll)
                    ) { titleAndMessage() }
                    Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) { actions() }
                }
            } else {
                // At 200% font or in short windows, several action rows might
                // not fit either. One clearly scrollable surface avoids clipping
                // decisions and respects platform font scaling.
                Column(
                    Modifier.rayaScrollCue(scroll, colors.onSurfaceVariant.copy(alpha = .32f))
                        .verticalScroll(scroll).padding(Bloom.gutter),
                    verticalArrangement = Arrangement.spacedBy(Bloom.compactGutter),
                ) {
                    titleAndMessage()
                    Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) { actions() }
                }
            }
        }
    }
}

@Composable
internal fun RayaDialogPrimary(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    RayaPrimaryButton(
        label = label,
        onClick = onClick,
        enabled = enabled,
        danger = danger,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun RayaDialogSecondary(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    RayaSecondaryButton(
        label = label,
        onClick = onClick,
        enabled = enabled,
        danger = danger,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Human breadcrumb for a MediaStore relative path, never the raw string:
 * "DCIM/Camera/" -> "DCIM › Camera", deep paths keep only the last two
 * folders ("… › Media › WhatsApp Images"). Absolute storage prefixes are
 * dropped. Display only; identity/search keep using the raw path.
 */
internal fun rayaDisplayPath(path: String): String {
    var parts = path.trim().trim('/').split('/').filter { it.isNotBlank() && it != "." }
    if (parts.size >= 3 && parts[0] == "storage" && parts[1] == "emulated") parts = parts.drop(3)
    else if (parts.firstOrNull() == "sdcard") parts = parts.drop(1)
    return when {
        parts.isEmpty() -> ""
        parts.size <= 3 -> parts.joinToString(" › ")
        else -> "… › " + parts.takeLast(2).joinToString(" › ")
    }
}

/** Volume names are storage jargon ("primary"); only real card ids pass through. */
internal fun rayaStorageLabel(volume: String): String = when (volume.lowercase()) {
    "primary", "external_primary", "external", "internal" ->
        t("Internal storage", "Penyimpanan internal")
    else -> volume
}

/**
 * Apple action-sheet language, shared: one grouped card of compact rows
 * (icon + title, subtitle only when it earns its line), hairline dividers
 * inset to the text, and a separate full-width Batal card below. Replaces
 * stacked full-width outlined pills in dialogs/sheets.
 */
@Composable
internal fun RayaActionGroup(
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(Bloom.cardRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            header?.invoke()
            content()
        }
    }
}

@Composable
internal fun RayaActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    subtitle: String? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    chevron: Boolean = false,
    centered: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val ink = when {
        !enabled -> colors.onSurface.copy(alpha = .38f)
        danger -> colors.error
        else -> colors.onSurface
    }
    if (showDivider) HorizontalDivider(
        Modifier.padding(start = when {
            centered -> 0.dp
            iconRes != null -> 50.dp
            else -> Bloom.gutter
        }),
        color = colors.outlineVariant.copy(alpha = .56f),
    )
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Bloom.gutter, vertical = Bloom.compactGutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Bloom.compactGutter),
    ) {
        if (iconRes != null) RayaIcon(iconRes, null, Modifier.size(Bloom.icon), tint = ink)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (centered) FontWeight.SemiBold else FontWeight.Normal,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                modifier = if (centered) Modifier.fillMaxWidth() else Modifier,
            )
            if (subtitle != null) Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) colors.onSurfaceVariant else ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (chevron) RayaIcon(
            R.drawable.ic_native_chevron_right, null,
            Modifier.size(Bloom.smallIcon), tint = colors.onSurfaceVariant,
        )
    }
}

/** The separate Batal card: always full width, semibold, never a floating text button. */
@Composable
internal fun RayaActionCancel(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(Bloom.cardRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            label,
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = Bloom.gutter),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = .38f),
            textAlign = TextAlign.Center,
        )
    }
}

private val editorDialogColors = darkColorScheme(
    surface = Color(0xFF161D42),
    onSurface = Color(0xFFF2F4FF),
    onSurfaceVariant = Color(0xFFA6AED6),
    primary = Color(0xFF8195E7),
    onPrimary = Color(0xFF182341),
    secondaryContainer = Color(0xFF1E2757),
    onSecondaryContainer = Color(0xFFF2F4FF),
    outlineVariant = Color(0xFF2E3763),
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
                    RayaDialogSecondary(
                        t("Keep editing", "Lanjut edit"),
                        onClick = onKeepEditing, enabled = !saving,
                    )
                } else {
                    RayaDialogPrimary(t("Keep editing", "Lanjut edit"), onClick = onKeepEditing, enabled = !saving)
                }
                RayaDialogSecondary(t("Discard edits", "Buang editan"), onClick = onDiscard,
                    enabled = !saving, danger = true)
            },
        )
    }
}
