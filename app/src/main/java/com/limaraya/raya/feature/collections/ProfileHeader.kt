package com.limaraya.raya.feature.collections

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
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

/** Avatar bawaan ilustrasi Limaraya: slug -> drawable + nama tampil. */
internal val builtinAvatarDrawables = mapOf(
    "sarah" to R.drawable.avatar_sarah,
    "kirana" to R.drawable.avatar_kirana,
    "aluna" to R.drawable.avatar_aluna,
    "naya" to R.drawable.avatar_naya,
    "keira" to R.drawable.avatar_keira,
    "bobby" to R.drawable.avatar_bobby,
    "cat_orange" to R.drawable.avatar_cat_orange,
    "cat_grey" to R.drawable.avatar_cat_grey,
    "dog" to R.drawable.avatar_dog,
    "panda" to R.drawable.avatar_panda,
    "rabbit" to R.drawable.avatar_rabbit,
    "owl" to R.drawable.avatar_owl,
    "dragon" to R.drawable.avatar_dragon,
    "leaf_spirit" to R.drawable.avatar_leaf_spirit,
    "blob" to R.drawable.avatar_blob,
    "kitsune" to R.drawable.avatar_kitsune,
    "unicorn" to R.drawable.avatar_unicorn,
    "axolotl" to R.drawable.avatar_axolotl,
)

/**
 * Kepala tab Kamu: avatar + nama saja. Tab ini pekerjaannya koleksi;
 * statistik dan penjelasan tidak melayani itu, jadi dibuang.
 */
@Composable
internal fun ProfileHeader() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { ProfileStore(context.applicationContext) }
    var name by remember { mutableStateOf("") }
    // avatarVersion > 0: foto sendiri terpasang. builtinSlug: avatar bawaan
    // terpilih; keduanya kosong -> bawaan default (Sarah).
    var avatarVersion by remember { mutableIntStateOf(0) }
    var builtinSlug by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(store) {
        name = withContext(Dispatchers.IO) { store.loadName() }
        builtinSlug = withContext(Dispatchers.IO) { store.loadBuiltinAvatar() }
        if (withContext(Dispatchers.IO) { store.hasAvatar() }) avatarVersion = 1
    }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaPickerResultEffect("profile-avatar") { result ->
        val uri = result.uri ?: return@RayaPickerResultEffect
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                store.saveAvatarFrom(context.applicationContext, uri)
            }
            if (ok) {
                builtinSlug = null
                avatarVersion++
            } else notice = t(
                "That photo could not be used as avatar.",
                "Foto itu tidak bisa dipakai sebagai avatar.")
        }
    }
    val shownBuiltin = builtinSlug ?: ProfileStore.DEFAULT_BUILTIN
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(role = Role.Button) { editing = true }
                        .semantics {
                            contentDescription = t("Change avatar", "Ganti avatar")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarVersion > 0 && builtinSlug == null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(store.avatarFile)
                                .memoryCacheKey("profile-avatar-$avatarVersion")
                                .crossfade(false)
                                .build(),
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Image(
                            painter = painterResource(
                                builtinAvatarDrawables.getValue(shownBuiltin)),
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            contentScale = ContentScale.Crop,
                        )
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
                }
                IconButton(onClick = { editing = true }, modifier = Modifier.size(Bloom.target)) {
                    RayaIcon(R.drawable.ic_raya_pencil_simple_light,
                        t("Edit local profile", "Ubah profil lokal"), Modifier.size(20.dp))
                }
            }
            notice?.let {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
    }
    if (editing) {
        var draftName by remember(name) { mutableStateOf(name) }
        RayaAlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(t("Local profile", "Profil lokal")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        t("Pick a built-in avatar or use your own photo. " +
                            "It stays only on this device.",
                            "Pilih avatar bawaan atau pakai foto sendiri. " +
                            "Hanya tersimpan di perangkat ini."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    BuiltinAvatarPicker(
                        selectedSlug = if (avatarVersion > 0 && builtinSlug == null) null
                            else shownBuiltin,
                        onPick = { slug ->
                            builtinSlug = slug
                            scope.launch(Dispatchers.IO) { store.saveBuiltinAvatar(slug) }
                        },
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
                        ) { Text(t("Use my photo", "Pakai foto saya")) }
                        if (avatarVersion > 0 && builtinSlug == null) {
                            TextButton(
                                onClick = {
                                    scope.launch(Dispatchers.IO) { store.deleteAvatar() }
                                    avatarVersion = 0
                                    builtinSlug = ProfileStore.DEFAULT_BUILTIN
                                    scope.launch(Dispatchers.IO) {
                                        store.saveBuiltinAvatar(ProfileStore.DEFAULT_BUILTIN)
                                    }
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
private fun BuiltinAvatarPicker(selectedSlug: String?, onPick: (String) -> Unit) {
    // Grid 3 kolom berbobot sama persis: kolom lama tanpa bobot
    // lebarnya mengikuti label terpanjang sampai kolom terakhir
    // kepencet ("Anjing" jadi "An...", screenshot Bobby 26 Des 2026).
    // Tiga grup 6/6/6 selalu penuh 3+3, tidak ada yatim di tengah.
    Column(
        Modifier.fillMaxWidth().heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      listOf(
        t("Limaraya", "Limaraya") to ProfileStore.LIMARAYA_AVATARS,
        t("Cute animals", "Hewan lucu") to ProfileStore.ANIMAL_AVATARS,
        t("Fantasy creatures", "Makhluk fantasi") to ProfileStore.CREATURE_AVATARS,
      ).forEach { (groupLabel, slugs) ->
        Text(groupLabel, style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        slugs.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { slug ->
                    val selected = slug == selectedSlug
                    val label = builtinAvatarName(slug)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Bloom.panelRadius))
                            .clickable(role = Role.RadioButton) { onPick(slug) }
                            .semantics {
                                this.selected = selected
                                contentDescription = t("Avatar $label", "Avatar $label")
                            }
                            .padding(4.dp),
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Image(
                                painter = painterResource(builtinAvatarDrawables.getValue(slug)),
                                contentDescription = null,
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                                    .then(
                                        if (selected) Modifier.border(
                                            3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        else Modifier,
                                    ),
                                contentScale = ContentScale.Crop,
                            )
                            if (selected) {
                                Box(
                                    Modifier.size(20.dp).clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    RayaIcon(R.drawable.ic_raya_check_regular, null,
                                        Modifier.size(13.dp),
                                        tint = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                        Text(
                            label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
      }
    }
}

private fun builtinAvatarName(slug: String): String = when (slug) {
    "sarah" -> "Sarah"; "kirana" -> "Kirana"; "aluna" -> "Aluna"
    "naya" -> "Naya"; "keira" -> "Keira"; "bobby" -> "Bobby"
    "cat_orange" -> t("Orange cat", "Kucing oren")
    "cat_grey" -> t("Grey cat", "Kucing abu")
    "dog" -> t("Dog", "Anjing"); "panda" -> "Panda"
    "rabbit" -> t("Rabbit", "Kelinci"); "owl" -> t("Owl", "Hantu")
    "dragon" -> t("Dragon", "Naga")
    "leaf_spirit" -> t("Leaf spirit", "Roh daun")
    "blob" -> "Blob"; "kitsune" -> "Kitsune"
    "unicorn" -> "Unicorn"; "axolotl" -> "Axolotl"
    else -> slug
}

/** Kartu aksi ringkas satu baris: ikon lingkaran + judul + penjelasan. */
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
        modifier = modifier.heightIn(min = 64.dp),
        shape = RoundedCornerShape(Bloom.panelRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(icon, null, Modifier.size(21.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
