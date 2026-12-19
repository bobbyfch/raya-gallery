package com.limaraya.raya.feature.tools

import com.limaraya.raya.data.t

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PrivacyReport
import com.limaraya.raya.data.ToolEntry
import com.limaraya.raya.data.formatSize
import com.limaraya.raya.data.scanPrivacy
import com.limaraya.raya.data.toolsGrouped
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.theme.FrauncesAccentFamily

@DrawableRes
private fun toolIcon(id: String): Int = when (id) {
    "trash" -> R.drawable.ic_delete
    "archive" -> R.drawable.ic_archive
    "favorites" -> R.drawable.ic_favorite
    "settings" -> R.drawable.ic_settings
    "cleanup" -> R.drawable.ic_cleaning
    "vault" -> R.drawable.ic_shield
    "privacy" -> R.drawable.ic_verified_user
    "memories" -> R.drawable.ic_auto_awesome
    "slideshow" -> R.drawable.ic_slideshow
    "collage" -> R.drawable.ic_dashboard
    else -> R.drawable.ic_build
}

/**
 * Hub Tools: semua yang bukan album tinggal di sini, berkelompok
 * Kelola / Bersih-bersih / Privasi / Buat & lihat. Dulu Sampah, Vault,
 * Memories, Bersih-bersih, Arsip, Privasi, dan Kolase nyampur di tab
 * Album; sekarang Album murni album dan tidak ada fitur yang hilang —
 * katalognya [com.limaraya.raya.data.TOOL_CATALOG] dan diuji unit test.
 *
 * [onOpenTool] menerima id katalog; "privacy" ditangani lokal sebagai
 * dialog dashboard (seperti sebelumnya), sisanya rute di MainActivity.
 */
@Composable
fun ToolsScreen(
    vm: RayaViewModel,
    onOpenTool: (String) -> Unit,
) {
    val items by vm.items.collectAsStateWithLifecycle()
    val trashed by vm.trashed.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    var showPrivacy by remember { mutableStateOf(false) }

    val counts = remember(items, trashed, prefs) {
        mapOf(
            "trash" to trashed.size,
            "archive" to items.count { it.key in prefs.archived },
            "favorites" to items.count { it.key in prefs.favorites },
            "privacy" to items.size,
        )
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Tools",
            Modifier.padding(start = 18.dp, top = 14.dp),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            t("everything that is not an album, in one place", "semua yang bukan album, di satu tempat"),
            Modifier.padding(start = 18.dp, top = 2.dp, bottom = 6.dp),
            fontFamily = FrauncesAccentFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            toolsGrouped().forEach { (group, entries) ->
                item(key = "group-${group.name}") {
                    Column {
                        Text(
                            group.label,
                            Modifier.padding(start = 4.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                                .copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                entries.forEachIndexed { index, entry ->
                                    ToolRow(
                                        entry = entry,
                                        count = counts[entry.id],
                                        hapticsEnabled = prefs.settings.haptics,
                                        hapticIntensity =
                                            prefs.settings.hapticIntensity,
                                        onClick = {
                                            if (entry.id == "privacy") {
                                                showPrivacy = true
                                            } else {
                                                onOpenTool(entry.id)
                                            }
                                        },
                                    )
                                    if (index < entries.lastIndex) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(start = 68.dp, end = 16.dp)
                                                .height(1.dp)
                                                .background(
                                                    MaterialTheme.colorScheme
                                                        .outlineVariant
                                                        .copy(alpha = 0.5f),
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item(key = "tools-note") {
                Text(
                    t("All tools run locally on this device. ", "Semua tools berjalan lokal di perangkat ini. ") +
                        t("Network is only used to check for app updates.", "Jaringan hanya dipakai untuk cek pembaruan app."),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showPrivacy) {
        PrivacyDashboardDialog(
            items = items,
            onDismiss = { showPrivacy = false },
        )
    }
}

@Composable
private fun ToolRow(
    entry: ToolEntry,
    count: Int?,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    onClick: () -> Unit,
) {
    val interaction = remember(entry.id) { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(interaction, pressedScale = 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
            ) {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(
                        com.limaraya.raya.ui.components.hapticType(
                            hapticIntensity, longPress = false,
                        ),
                    )
                }
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            RayaIcon(
                toolIcon(entry.id),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                entry.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (count != null) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            Spacer(Modifier.size(6.dp))
        }
        RayaIcon(
            R.drawable.ic_keyboard_arrow_down,
            contentDescription = null,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer { rotationZ = -90f },
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Dashboard privasi lokal (dipindah dari tab Album ke Tools). */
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
        title = { Text(t("Privacy dashboard", "Dashboard privasi")) },
        text = {
            val r = report
            if (r == null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text(t("Scanning locally ${progress.first}/${progress.second} items…", "Memindai lokal ${progress.first}/${progress.second} item…"))
                    Text(
                        t("The scan only reads file headers on this device.", "Pemindaian hanya membaca header file di perangkat ini."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(t("Scanned: ${r.scanned} of ${r.total} items", "Total dipindai: ${r.scanned} dari ${r.total} item"))
                    Text(t("With GPS: ${r.withGps} items", "Ber-GPS: ${r.withGps} item"))
                    Text(t("AI/C2PA labeled: ${r.withAiLabel} items", "Berlabel AI/C2PA: ${r.withAiLabel} item"))
                    if (r.perAlbum.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            t("Albums with the most traces:", "Album paling banyak jejak:"),
                            fontWeight = FontWeight.SemiBold,
                        )
                        r.perAlbum.forEach { (name, count) ->
                            Text(t("• $name — $count items", "• $name — $count item"))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        t("Share with Safe/Safe+ mode to send a copy ", "Bagikan lewat mode Aman/Aman+ untuk mengirim salinan ") +
                            t("without traces. Library size: ", "tanpa jejak. Ukuran library: ") +
                            formatSize(items.sumOf { it.sizeBytes }) + ".",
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
