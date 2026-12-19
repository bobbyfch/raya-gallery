package com.limaraya.raya.feature.tools

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PrivacyReport
import com.limaraya.raya.data.TOOL_CATALOG
import com.limaraya.raya.data.ToolEntry
import com.limaraya.raya.data.ToolGroup
import com.limaraya.raya.data.scanPrivacy
import com.limaraya.raya.data.t
import com.limaraya.raya.data.toolsGrouped
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.hapticType
import com.limaraya.raya.ui.components.pressScale

@DrawableRes
private fun toolIcon(id: String): Int = when (id) {
    "trash" -> R.drawable.ic_delete
    "archive" -> R.drawable.ic_archive
    "favorites" -> R.drawable.ic_favorite
    "settings" -> R.drawable.ic_settings
    "cleanup" -> R.drawable.ic_cleaning
    "vault" -> R.drawable.ic_shield
    "privacy" -> R.drawable.ic_verified_user
    "memories" -> R.drawable.ic_memories
    "slideshow" -> R.drawable.ic_slideshow
    "collage" -> R.drawable.ic_dashboard
    "compress" -> R.drawable.ic_raya_compress
    else -> R.drawable.ic_build
}

private fun toolTitle(entry: ToolEntry): String = when (entry.id) {
    "privacy" -> t("Privacy scan", "Cek privasi")
    "memories" -> t("Memories", "Kenangan")
    "slideshow" -> t("Slideshow", "Tayangan foto")
    else -> entry.title
}

private fun toolSubtitle(id: String): String? = when (id) {
    "cleanup" -> t("Duplicates, screenshots, and large files", "Duplikat, tangkapan layar, dan file besar")
    "vault" -> t("Locked with PIN or biometrics", "Dikunci PIN atau biometrik")
    "privacy" -> t("Check location and AI labels", "Cek lokasi dan label AI")
    "memories" -> t("Around this day in past years", "Sekitar tanggal ini di tahun lalu")
    "collage" -> t("Grid and free arrangements", "Grid dan susunan bebas")
    "compress" -> t("Save a smaller copy", "Simpan salinan lebih kecil")
    else -> null
}

@Composable
fun ToolsScreen(vm: RayaViewModel, onOpenTool: (String) -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val trashed by vm.trashed.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    var showPrivacy by remember { mutableStateOf(false) }
    var showCompress by remember { mutableStateOf(false) }

    val archived = prefs.archived
    val favorites = prefs.favorites
    val counts = remember(items, trashed.size, archived, favorites) {
        var archiveCount = 0
        var favoriteCount = 0
        for (item in items) {
            if (item.key in archived) archiveCount++
            if (item.key in favorites) favoriteCount++
        }
        mapOf("trash" to trashed.size, "archive" to archiveCount, "favorites" to favoriteCount)
    }
    val cleanup = TOOL_CATALOG.first { it.id == "cleanup" }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val columns = if (maxWidth >= 600.dp) 2 else 1
        LazyColumn(
            Modifier.widthIn(max = 900.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            item(key = "tools-title") {
                Text(
                    t("Tools", "Alat"),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            item(key = "tools-cleanup") {
                ToolTile(cleanup, null, prefs.settings.haptics, prefs.settings.hapticIntensity, true) {
                    onOpenTool(cleanup.id)
                }
            }
            toolsGrouped().filter { (group, _) -> group != ToolGroup.BersihBersih }.forEach { (group, entries) ->
                item(key = "tools-${group.name}") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            group.label,
                            modifier = Modifier.padding(start = 2.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        entries.chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { entry ->
                                    Box(Modifier.weight(1f)) {
                                        ToolTile(
                                            entry = entry,
                                            count = counts[entry.id],
                                            hapticsEnabled = prefs.settings.haptics,
                                            hapticIntensity = prefs.settings.hapticIntensity,
                                        ) {
                                            when (entry.id) {
                                                "privacy" -> showPrivacy = true
                                                "compress" -> showCompress = true
                                                else -> onOpenTool(entry.id)
                                            }
                                        }
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item(key = "tools-bottom") { Spacer(Modifier.size(94.dp)) }
        }
    }

    if (showCompress) CompressPhotoDialog(item = null, onDismiss = { showCompress = false }, onSaved = { vm.reload() })
    if (showPrivacy) PrivacyDashboardDialog(items = items, onDismiss = { showPrivacy = false })
}

@Composable
private fun ToolTile(
    entry: ToolEntry,
    count: Int?,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    featured: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember(entry.id) { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (featured) 24.dp else 13.dp)
    val foreground = if (featured) colors.onPrimaryContainer else colors.onSurface

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (featured) 74.dp else 54.dp)
            .pressScale(interaction, pressedScale = 0.985f)
            .clip(shape)
            .background(if (featured) colors.primaryContainer else colors.surfaceContainer)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) {
                if (hapticsEnabled) haptics.performHapticFeedback(hapticType(hapticIntensity, longPress = false))
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(if (featured) 46.dp else 36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (featured) colors.onPrimaryContainer.copy(alpha = 0.08f) else colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            RayaIcon(toolIcon(entry.id), null, Modifier.size(if (featured) 24.dp else 20.dp),
                tint = if (featured) foreground else colors.primary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(toolTitle(entry), style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, color = foreground)
            toolSubtitle(entry.id)?.let { subtitle ->
                Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = if (featured) foreground else colors.onSurfaceVariant)
            }
        }
        if (count != null && count > 0) {
            Text(count.toString(), style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant, maxLines = 1)
        }
        RayaIcon(
            R.drawable.ic_keyboard_arrow_down, contentDescription = null,
            modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = -90f },
            tint = if (featured) foreground else colors.onSurfaceVariant,
        )
    }
}

@Composable
fun PrivacyDashboardDialog(items: List<MediaItem>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var report by remember { mutableStateOf<PrivacyReport?>(null) }
    var progress by remember { mutableStateOf(0 to items.size) }
    LaunchedEffect(items) {
        report = scanPrivacy(context, items) { done, total ->
            progress = done to total
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Privacy scan", "Cek privasi")) },
        text = {
            val r = report
            if (r == null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text(t("Checking ${progress.first}/${progress.second}…", "Memeriksa ${progress.first}/${progress.second}…"))
                }
            } else {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(t("Scanned: ${r.scanned} of ${r.total} items", "Total dipindai: ${r.scanned} dari ${r.total} item"))
                    Text(t("With GPS: ${r.withGps} items", "Ber-GPS: ${r.withGps} item"))
                    Text(t("AI/C2PA labeled: ${r.withAiLabel} items", "Berlabel AI/C2PA: ${r.withAiLabel} item"))
                    if (r.perAlbum.isNotEmpty()) {
                        Text(
                            t("Albums with the most traces:", "Album paling banyak jejak:"),
                            fontWeight = FontWeight.SemiBold,
                        )
                        r.perAlbum.forEach { (name, count) ->
                            Text(t("• $name — $count items", "• $name — $count item"))
                        }
                    }
                    Text(
                        t("Use Safe Share to remove metadata from a copy.", "Gunakan Bagikan Aman untuk menghapus metadata dari salinan."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("Close", "Tutup")) }
        },
    )
}
