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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.limaraya.raya.R
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.ProfileStore
import com.limaraya.raya.data.AvatarMode
import com.limaraya.raya.data.RayaPersona
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.AvatarModeSegmented
import com.limaraya.raya.ui.components.PersonaPicker
import com.limaraya.raya.ui.components.applyAvatar
import com.limaraya.raya.ui.components.builtinAvatarDrawable
import com.limaraya.raya.ui.components.currentAvatarIdentity
import com.limaraya.raya.ui.components.matchColorToAvatar
import com.limaraya.raya.ui.components.personaRingColor
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.uri
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Profil lokal tinggal di Pengaturan. Tab Kamu hanya menyisakan avatar
 * kecil berlencana gerigi sebagai satu-satunya pintu Pengaturan; kartu
 * avatar besar ada di paling atas Pengaturan. Dialog edit yang sama
 * dipakai kartu itu, tidak ada duplikasi logika ProfileStore.
 */
private class ProfileState(val store: ProfileStore) {
    var name by mutableStateOf("")
    // avatarVersion > 0: foto sendiri terpasang. builtinSlug: avatar bawaan
    // terpilih; keduanya kosong -> bawaan default (Sarah).
    var avatarVersion by mutableIntStateOf(0)
    var builtinSlug by mutableStateOf<String?>(null)
    var avatarMode by mutableStateOf(AvatarMode.Orang)
    val shownBuiltin: String get() = builtinSlug ?: ProfileStore.DEFAULT_BUILTIN
    val ownPhoto: Boolean get() = avatarVersion > 0 && builtinSlug == null

    suspend fun reload() {
        name = withContext(Dispatchers.IO) { store.loadName() }
        builtinSlug = withContext(Dispatchers.IO) { store.loadBuiltinAvatar() }
        avatarMode = withContext(Dispatchers.IO) { store.loadAvatarMode() }
        if (withContext(Dispatchers.IO) { store.hasAvatar() }) {
            if (avatarVersion == 0) avatarVersion = 1
        } else avatarVersion = 0
    }
}

@Composable
private fun rememberProfileState(reloadOnResume: Boolean = false): ProfileState {
    val context = LocalContext.current
    val store = remember(context) { ProfileStore(context.applicationContext) }
    val state = remember(store) { ProfileState(store) }
    LaunchedEffect(state) { state.reload() }
    if (reloadOnResume) {
        // Kembali dari Pengaturan sesudah edit: avatar pintu harus segar.
        val lifecycleOwner = LocalLifecycleOwner.current
        val scope = rememberCoroutineScope()
        DisposableEffect(lifecycleOwner, state) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) scope.launch { state.reload() }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }
    return state
}

@Composable
private fun ProfileAvatarImage(state: ProfileState, size: Dp) {
    val context = LocalContext.current
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (state.ownPhoto) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(state.store.avatarFile)
                    .memoryCacheKey("profile-avatar-${state.avatarVersion}")
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        } else {
            Image(
                painter = painterResource(builtinAvatarDrawable(state.shownBuiltin, state.avatarMode)),
                contentDescription = null,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * Pintu Pengaturan dari tab Kamu: avatar 40dp berlencana gerigi kecil.
 * Lencana perlu ada agar avatar tidak dikira tombol profil biasa;
 * label aksesibilitasnya "Pengaturan", target sentuh penuh 48dp.
 */
@Composable
internal fun ProfileSettingsButton(onClick: () -> Unit) {
    val state = rememberProfileState(reloadOnResume = true)
    Box(
        Modifier.size(Bloom.target).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = t("Settings", "Pengaturan") },
        contentAlignment = Alignment.Center,
    ) {
        ProfileAvatarImage(state, 40.dp)
        Box(
            Modifier.align(Alignment.BottomEnd).offset(x = (-2).dp, y = (-2).dp)
                .size(18.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            RayaIcon(
                R.drawable.ic_raya_gear_six_light, null, Modifier.size(11.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Kartu Avatar paling atas Pengaturan, di atas semua section. Bukan baris
 * pengaturan: hitungan 41 baris tidak berubah karenanya. Ketuk kartu atau
 * pensil membuka edit nama + avatar yang sama.
 */
@Composable
internal fun ProfileSettingsCard(
    accent: AccentMode,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    onAccent: (AccentMode) -> Unit,
) {
    val context = LocalContext.current
    val state = rememberProfileState()
    var editing by remember { mutableStateOf(false) }
    // Identitas avatar saja; warna tema pilihan terpisah di Tampilan.
    val persona = currentAvatarIdentity(
        avatarSlug = if (state.ownPhoto) null else state.shownBuiltin,
    )
    Surface(
        onClick = { editing = true },
        modifier = Modifier.fillMaxWidth().padding(horizontal = Bloom.compactGutter)
            .semantics {
                contentDescription = t("Edit avatar and local profile", "Ubah avatar dan profil lokal")
            },
        shape = RoundedCornerShape(Bloom.toolRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(70.dp).clip(CircleShape)
                    .border(3.dp, personaRingColor(persona), CircleShape)
                    .padding(3.dp),
                contentAlignment = Alignment.Center,
            ) { ProfileAvatarImage(state, 64.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    state.name.ifEmpty { persona.label },
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (state.name.isEmpty()) t("Local profile", "Profil lokal")
                    else t("Avatar ${persona.label}", "Avatar ${persona.label}"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { editing = true }, modifier = Modifier.size(Bloom.target)) {
                RayaIcon(
                    R.drawable.ic_raya_pencil_simple_light,
                    t("Edit avatar and local profile", "Ubah avatar dan profil lokal"), Modifier.size(20.dp))
            }
        }
    }
    if (editing) ProfileEditDialog(state, persona, hapticsEnabled, hapticIntensity, onAccent) { editing = false }
}

@Composable
private fun ProfileEditDialog(
    state: ProfileState,
    persona: RayaPersona,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    onAccent: (AccentMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notice by remember { mutableStateOf<String?>(null) }
    var draftName by remember(state.name) { mutableStateOf(state.name) }
    val pickerHost = LocalRayaDocumentPicker.current
    RayaPickerResultEffect("profile-avatar") { result ->
        val uri = result.uri ?: return@RayaPickerResultEffect
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                state.store.saveAvatarFrom(context.applicationContext, uri)
            }
            if (ok) {
                state.builtinSlug = null
                state.avatarVersion++
            } else notice = t(
                "That photo could not be used as avatar.",
                "Foto itu tidak bisa dipakai sebagai avatar.")
        }
    }
    RayaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Avatar & local profile", "Avatar & profil lokal")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    t("Avatar and theme color are separate. Changing one never changes the other; match them only if you want.",
                        "Avatar dan warna tema terpisah. Mengganti satu tidak mengubah yang lain; samakan hanya bila kamu mau."),
                    style = MaterialTheme.typography.bodyMedium,
                )
                AvatarModeSegmented(mode = state.avatarMode, onMode = { mode ->
                    state.avatarMode = mode
                    scope.launch(Dispatchers.IO) { state.store.saveAvatarMode(mode) }
                })
                PersonaPicker(selected = persona, mode = state.avatarMode,
                    hapticsEnabled = hapticsEnabled,
                    hapticIntensity = hapticIntensity, onPick = { picked ->
                    // Avatar saja: warna/ikon tidak ikut berubah.
                    applyAvatar(context, picked)
                    if (picked != RayaPersona.You) state.builtinSlug = picked.slug
                })
                if (persona != RayaPersona.You) {
                    TextButton(
                        onClick = { matchColorToAvatar(context, persona, onAccent) },
                        modifier = Modifier.heightIn(min = Bloom.target),
                    ) {
                        Text(t("Match color to avatar", "Samakan warna dengan avatar"))
                    }
                }
                Text(
                    t("Pick a built-in avatar or use your own photo. " +
                        "It stays only on this device.",
                        "Pilih avatar bawaan atau pakai foto sendiri. " +
                        "Hanya tersimpan di perangkat ini."),
                    style = MaterialTheme.typography.bodyMedium,
                )
                BuiltinAvatarPicker(
                    mode = state.avatarMode,
                    selectedSlug = if (state.ownPhoto) null else state.shownBuiltin,
                    onPick = { slug ->
                        state.builtinSlug = slug
                        scope.launch(Dispatchers.IO) { state.store.saveBuiltinAvatar(slug) }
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
                    if (state.ownPhoto) {
                        TextButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) { state.store.deleteAvatar() }
                                state.avatarVersion = 0
                                state.builtinSlug = ProfileStore.DEFAULT_BUILTIN
                                scope.launch(Dispatchers.IO) {
                                    state.store.saveBuiltinAvatar(ProfileStore.DEFAULT_BUILTIN)
                                }
                            },
                            modifier = Modifier.heightIn(min = Bloom.target),
                        ) { Text(t("Remove photo", "Hapus foto")) }
                    }
                }
                notice?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                state.name = draftName.trim()
                scope.launch(Dispatchers.IO) { state.store.saveName(draftName) }
                onDismiss()
            }) { Text(t("Save", "Simpan")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("Cancel", "Batal")) }
        },
    )
}

@Composable
private fun BuiltinAvatarPicker(mode: AvatarMode, selectedSlug: String?, onPick: (String) -> Unit) {
    // Grid 3 kolom berbobot sama persis, satu grup enam avatar
    // (lima member + Bobby): selalu penuh 3+3, tidak ada yatim.
    Column(
        Modifier.fillMaxWidth().heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      listOf(
        t("Limaraya", "Limaraya") to ProfileStore.BUILTIN_AVATARS,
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
                                painter = painterResource(builtinAvatarDrawable(slug, mode)),
                                contentDescription = null,
                                // Latar avatar transparan: warna lingkaran
                                // mengikuti warna tema aktif.
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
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
