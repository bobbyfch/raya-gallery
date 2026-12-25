package com.limaraya.raya.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.limaraya.raya.R
import com.limaraya.raya.data.ProfileStore
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ProfileStats(
    val photos: Int, val videos: Int, val albums: Int, val collections: Int,
)

/**
 * Kepala profil tab Kamu (ATM Google Photos/Immich, dimodifikasi lokal):
 * avatar + nama lokal, statistik library nyata, tanpa akun/cloud.
 */
@Composable
internal fun ProfileHeader(stats: ProfileStats) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { ProfileStore(context.applicationContext) }
    var name by remember { mutableStateOf("") }
    var avatarVersion by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(store) {
        name = withContext(Dispatchers.IO) { store.loadName() }
        if (withContext(Dispatchers.IO) { store.hasAvatar() }) avatarVersion = 1
    }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaPickerResultEffect("profile-avatar") { result ->
        val uri = result.uri ?: return@RayaPickerResultEffect
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                store.saveAvatarFrom(context.applicationContext, uri)
            }
            if (ok) avatarVersion++ else notice = t(
                "That photo could not be used as avatar.",
                "Foto itu tidak bisa dipakai sebagai avatar.")
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Bloom.sheetRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(role = Role.Button) { editing = true }
                        .semantics {
                            contentDescription = t("Edit local profile", "Ubah profil lokal")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarVersion > 0) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(store.avatarFile)
                                .memoryCacheKey("profile-avatar-$avatarVersion")
                                .crossfade(false)
                                .build(),
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        FlowerMotif(Modifier.size(44.dp), alpha = 0.9f)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        name.ifEmpty { t("You", "Kamu") },
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        t("Local gallery on this device · no account",
                            "Galeri lokal di perangkat ini · tanpa akun"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { editing = true }, modifier = Modifier.size(Bloom.target)) {
                    RayaIcon(R.drawable.ic_raya_pencil_simple_light,
                        t("Edit local profile", "Ubah profil lokal"), Modifier.size(20.dp))
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ProfileStat(stats.photos, t("Photos", "Foto"))
                ProfileStat(stats.videos, t("Videos", "Video"))
                ProfileStat(stats.albums, t("Albums", "Album"))
                ProfileStat(stats.collections, t("Collections", "Koleksi"))
            }
            notice?.let {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (editing) {
        var draftName by remember(name) { mutableStateOf(name) }
        RayaAlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(t("Local profile", "Profil lokal")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        t("Name and avatar stay only on this device. Nothing is uploaded.",
                            "Nama dan avatar hanya tersimpan di perangkat ini. Tidak ada yang diunggah."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        draftName, { draftName = it.take(60) }, singleLine = true,
                        label = { Text(t("Display name (optional)", "Nama tampilan (opsional)")) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                val launched = pickerHost?.launch(
                                    "profile-avatar", RayaDocumentKind.VisualImage) == true
                                if (!launched) notice = t(
                                    "Photo picker is busy. Try again in a moment.",
                                    "Pemilih foto sedang sibuk. Coba lagi sebentar lagi.")
                            },
                            modifier = Modifier.heightIn(min = Bloom.target),
                        ) { Text(t("Change photo", "Ganti foto")) }
                        if (avatarVersion > 0) {
                            TextButton(
                                onClick = {
                                    scope.launch(Dispatchers.IO) { store.deleteAvatar() }
                                    avatarVersion = 0
                                },
                                modifier = Modifier.heightIn(min = Bloom.target),
                            ) { Text(t("Remove photo", "Hapus foto")) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    name = draftName.trim()
                    scope.launch(Dispatchers.IO) { store.saveName(draftName) }
                    editing = false
                }) { Text(t("Save", "Simpan")) }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) { Text(t("Cancel", "Batal")) }
            },
        )
    }
}

@Composable
private fun ProfileStat(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("%,d".format(value), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Kartu koleksi otomatis (Orang/Sumber AI) + perangkat/cadangan. */
@Composable
internal fun ProfileActionCard(
    icon: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 92.dp),
        shape = RoundedCornerShape(Bloom.panelRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(icon, null, Modifier.size(21.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(title, style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        }
    }
}
