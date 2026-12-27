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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import com.limaraya.raya.ui.components.AvatarPickerSections
import com.limaraya.raya.ui.components.PersonaAvatarCircle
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
 * Avatar kiri atas ala X: satu pintu ke drawer profil. Tanpa lencana
 * gerigi lagi karena drawer-nya sendiri memuat Pengaturan; target
 * sentuh penuh 48dp, avatar tampil 36dp agar tidak menyaingi judul.
 */
@Composable
internal fun ProfileDrawerButton(onClick: () -> Unit) {
    val state = rememberProfileState(reloadOnResume = true)
    Box(
        Modifier.size(Bloom.target).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = t("Profile and shortcuts", "Profil dan pintasan") },
        contentAlignment = Alignment.Center,
    ) {
        ProfileAvatarImage(state, 36.dp)
    }
}

/**
 * Isi drawer profil: identitas lokal di atas, lalu rumah-rumah pribadi
 * yang dulu tersebar (Favorit, Brankas, Arsip, Sampah, Kenangan,
 * Cadangan, Pengaturan). Tab Kamu fokus ke koleksi.
 */
@Composable
internal fun ProfileDrawerContent(
    onOpenSettings: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenBackup: () -> Unit,
) {
    val state = rememberProfileState(reloadOnResume = true)
    val persona = currentAvatarIdentity(
        avatarSlug = if (state.ownPhoto) null else state.shownBuiltin,
    )
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        // Kepala drawer ala X: avatar 52, nama, satu baris subjudul
        // pendek. Kemarin avatar 64 + subjudul dua baris + baris menu
        // 56dp bikin drawer terasa kosong dan melar.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onOpenSettings)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .border(2.dp, personaRingColor(persona), CircleShape)
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) { ProfileAvatarImage(state, 48.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    state.name.ifEmpty { persona.label },
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    t("Local profile", "Profil lokal"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            RayaIcon(R.drawable.ic_native_chevron_right, null, Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
        DrawerRow(R.drawable.ic_raya_heart_light, t("Favorites", "Favorit"), onOpenFavorites)
        DrawerRow(R.drawable.ic_raya_lock_key_light, t("Vault", "Brankas"), onOpenVault)
        DrawerRow(R.drawable.ic_archive, t("Archive", "Arsip"), onOpenArchive)
        DrawerRow(R.drawable.ic_raya_trash_light, t("Trash", "Sampah"), onOpenTrash)
        DrawerRow(R.drawable.ic_raya_calendar_blank_regular, t("Memories", "Kenangan"), onOpenMemories)
        HorizontalDivider(Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
        DrawerRow(R.drawable.ic_raya_stack_light, t("Backup and pairing", "Cadangan dan pairing"), onOpenBackup)
        DrawerRow(R.drawable.ic_raya_gear_six_light, t("Settings", "Pengaturan"), onOpenSettings)
    }
}

@Composable
private fun DrawerRow(icon: Int, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RayaIcon(icon, null, Modifier.size(22.dp))
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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

/**
 * Dialog Avatar satu halaman tanpa tab: pratinjau hidup di atas, lalu
 * seksi Orang, Pet, Tumbuhan, Punyamu sendiri (Kamu + unggah foto),
 * nama, samakan warna. Semua perubahan adalah draf sampai Simpan;
 * Batal (termasuk geser/back) membuang draf dan memulihkan foto lama.
 */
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
    // Draf pilihan; state tersimpan tidak disentuh sampai Simpan.
    var draftPersona by remember { mutableStateOf(persona) }
    var draftMode by remember { mutableStateOf(state.avatarMode) }
    var draftOwnPhoto by remember { mutableStateOf(state.ownPhoto) }
    var photoRemoved by remember { mutableStateOf(false) }
    var photoUploaded by remember { mutableStateOf(false) }
    var uploadVersion by remember { mutableIntStateOf(0) }
    var matchColorPending by remember { mutableStateOf(false) }
    val originalBuiltin = remember { state.builtinSlug }
    val pickerHost = LocalRayaDocumentPicker.current
    // Foto lama dicadangkan sekali agar Batal sesudah unggah tetap jujur.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { state.store.backupAvatarForEdit() }
    }
    fun cancel() {
        scope.launch(Dispatchers.IO) {
            state.store.restoreAvatarBackup()
            // Unggah menghapus penanda bawaan; kembalikan keadaan awal.
            if (originalBuiltin != null) state.store.saveBuiltinAvatar(originalBuiltin)
            else state.store.clearBuiltinAvatar()
        }
        onDismiss()
    }
    RayaPickerResultEffect("profile-avatar") { result ->
        val uri = result.uri ?: return@RayaPickerResultEffect
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                state.store.saveAvatarFrom(context.applicationContext, uri)
            }
            if (ok) {
                draftPersona = RayaPersona.You
                draftOwnPhoto = true
                photoRemoved = false
                photoUploaded = true
                uploadVersion++
                matchColorPending = false
            } else notice = t(
                "That photo could not be used as avatar.",
                "Foto itu tidak bisa dipakai sebagai avatar.")
        }
    }
    RayaAlertDialog(
        onDismissRequest = { cancel() },
        title = { Text(t("Avatar & local profile", "Avatar & profil lokal")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Pratinjau hidup: persis lingkaran yang akan tampil.
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        Modifier.size(76.dp).clip(CircleShape)
                            .border(3.dp, personaRingColor(draftPersona), CircleShape)
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (draftOwnPhoto) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(state.store.avatarFile)
                                    .memoryCacheKey(
                                        "profile-avatar-draft-${state.avatarVersion}-$uploadVersion")
                                    .crossfade(false)
                                    .build(),
                                contentDescription = null,
                                modifier = Modifier.size(70.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            PersonaAvatarCircle(draftPersona, 70.dp, draftMode)
                        }
                    }
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            draftName.trim().ifEmpty { draftPersona.label },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            when {
                                draftOwnPhoto -> t("Your photo", "Foto saya")
                                draftPersona == RayaPersona.You ->
                                    t("Your own photo and name", "Foto dan namamu sendiri")
                                else -> "${draftPersona.label} · ${draftMode.label}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AvatarPickerSections(
                    selectedPersona = draftPersona,
                    selectedMode = draftMode,
                    hapticsEnabled = hapticsEnabled,
                    hapticIntensity = hapticIntensity,
                    onPick = { picked, mode ->
                        draftPersona = picked
                        draftMode = mode
                        draftOwnPhoto = picked == RayaPersona.You &&
                            state.store.hasAvatar() && !photoRemoved
                        if (picked == RayaPersona.You) matchColorPending = false
                    },
                    youActions = {
                        TextButton(
                            onClick = {
                                val launched = pickerHost?.launch(
                                    "profile-avatar", RayaDocumentKind.VisualImage) == true
                                if (!launched) notice = t(
                                    "Photo picker is busy. Try again in a moment.",
                                    "Pemilih foto sedang sibuk. Coba lagi sebentar lagi.")
                            },
                            modifier = Modifier.heightIn(min = Bloom.target),
                        ) {
                            RayaIcon(
                                R.drawable.ic_raya_image_regular, null,
                                Modifier.size(Bloom.smallIcon))
                            Text(
                                t("  Use my photo", "  Pakai foto saya"),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (draftOwnPhoto) {
                            TextButton(
                                onClick = {
                                    draftOwnPhoto = false
                                    photoRemoved = true
                                    draftPersona = persona.takeIf {
                                        it != RayaPersona.You
                                    } ?: RayaPersona.Sarah
                                },
                                modifier = Modifier.heightIn(min = Bloom.target),
                            ) {
                                RayaIcon(
                                    R.drawable.ic_raya_trash_light, null,
                                    Modifier.size(Bloom.smallIcon))
                                Text(
                                    t("  Remove photo", "  Hapus foto"),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                )
                OutlinedTextField(
                    draftName, { draftName = it.take(60) }, singleLine = true,
                    label = { Text(t("Display name (optional)", "Nama tampilan (opsional)")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (draftPersona != RayaPersona.You) {
                    TextButton(
                        onClick = { matchColorPending = !matchColorPending },
                        modifier = Modifier.heightIn(min = Bloom.target),
                    ) {
                        if (matchColorPending) {
                            RayaIcon(
                                R.drawable.ic_raya_check_regular, null,
                                Modifier.size(Bloom.smallIcon))
                        }
                        Text(
                            if (matchColorPending) t(
                                "  Color will match this avatar",
                                "  Warna akan disamakan dengan avatar ini")
                            else t(
                                "Match color to avatar",
                                "Samakan warna dengan avatar"),
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    t("Stays only on this device.", "Hanya tersimpan di perangkat ini."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                notice?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val picked = draftPersona
                val mode = draftMode
                val own = draftOwnPhoto
                val removed = photoRemoved && !own
                val uploaded = photoUploaded
                state.name = draftName.trim()
                state.avatarMode = mode
                if (own) {
                    state.builtinSlug = null
                    if (state.avatarVersion == 0 || uploaded) state.avatarVersion++
                } else {
                    state.builtinSlug = picked.slug
                    if (removed) state.avatarVersion = 0
                }
                scope.launch(Dispatchers.IO) {
                    state.store.saveName(draftName)
                    state.store.saveAvatarMode(mode)
                    if (own) {
                        state.store.clearBuiltinAvatar()
                        state.store.savePersonaSlug(RayaPersona.You.slug)
                    } else {
                        if (removed) state.store.deleteAvatar()
                        applyAvatar(context, picked)
                    }
                    state.store.discardAvatarBackup()
                }
                if (matchColorPending && picked != RayaPersona.You) {
                    matchColorToAvatar(context, picked, onAccent)
                }
                onDismiss()
            }) { Text(t("Save", "Simpan")) }
        },
        dismissButton = {
            TextButton(onClick = { cancel() }) { Text(t("Cancel", "Batal")) }
        },
    )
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
