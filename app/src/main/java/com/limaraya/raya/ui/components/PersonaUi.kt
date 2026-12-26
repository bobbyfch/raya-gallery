package com.limaraya.raya.ui.components

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.ProfileStore
import com.limaraya.raya.data.RayaPersona
import com.limaraya.raya.data.accentSeedArgb
import com.limaraya.raya.data.AvatarMode
import com.limaraya.raya.data.deriveAvatarIdentity
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.LocalMotionMode

/** Avatar bawaan mode Orang: slug -> drawable. */
internal val builtinAvatarDrawables = mapOf(
    "sarah" to R.drawable.avatar_sarah,
    "kirana" to R.drawable.avatar_kirana,
    "aluna" to R.drawable.avatar_aluna,
    "naya" to R.drawable.avatar_naya,
    "keira" to R.drawable.avatar_keira,
)

/** Avatar bawaan mode Pet: pasangan hewan tiap karakter, gaya sama. */
internal val builtinPetAvatarDrawables = mapOf(
    "sarah" to R.drawable.avatar_sarah_pet,
    "kirana" to R.drawable.avatar_kirana_pet,
    "aluna" to R.drawable.avatar_aluna_pet,
    "naya" to R.drawable.avatar_naya_pet,
    "keira" to R.drawable.avatar_keira_pet,
)

/** Avatar bawaan mode Tumbuhan: tanaman pot setema tiap member. */
internal val builtinPlantAvatarDrawables = mapOf(
    "sarah" to R.drawable.avatar_sarah_plant,
    "kirana" to R.drawable.avatar_kirana_plant,
    "aluna" to R.drawable.avatar_aluna_plant,
    "naya" to R.drawable.avatar_naya_plant,
    "keira" to R.drawable.avatar_keira_plant,
)

internal fun builtinAvatarDrawable(slug: String, mode: AvatarMode): Int =
    when (mode) {
        AvatarMode.Orang -> builtinAvatarDrawables
        AvatarMode.Pet -> builtinPetAvatarDrawables
        AvatarMode.Tumbuhan -> builtinPlantAvatarDrawables
    }.getValue(slug)

/**
 * Terapkan avatar saja: identitas visual, tidak menyentuh warna tema,
 * ikon, atau loading. You tidak menghapus kustomisasi yang ada.
 */
internal fun applyAvatar(context: Context, avatar: RayaPersona) {
    val store = ProfileStore(context.applicationContext)
    store.savePersonaSlug(avatar.slug)
    if (avatar != RayaPersona.You) store.saveBuiltinAvatar(avatar.slug)
}

/**
 * Terapkan warna tema: aksen + ikon aplikasi mengikuti warna yang sama
 * (bunga loading mengikuti aksen). Tidak menyentuh avatar/mode.
 * [applyIcon] false untuk pratinjau welcome agar pilihan ikon tidak
 * diganti-ganti selama pengguna masih memilih. Ikon sendiri diantrekan
 * dan baru diterapkan saat aplikasi ditinggalkan: mengganti alias yang
 * sedang menjalankan task mengeluarkan aplikasi di HyperOS.
 */
internal fun applyThemeColor(
    context: Context,
    accent: AccentMode,
    setAccent: (AccentMode) -> Unit,
    applyIcon: Boolean = true,
): Boolean {
    setAccent(accent)
    if (!applyIcon) return true
    val icon = RayaLauncherIcon.curatedEntries
        .firstOrNull { it.suggestedAccent == accent } ?: return false
    return icon.enqueue(context, LauncherIconAppearance.Light)
}

/** Aksi jelas satu ketuk: samakan warna tema dengan pasangan avatar. */
internal fun matchColorToAvatar(
    context: Context,
    avatar: RayaPersona,
    setAccent: (AccentMode) -> Unit,
): Boolean {
    val accent = avatar.suggestedAccent ?: return false
    return applyThemeColor(context, accent, setAccent, applyIcon = true)
}

/** Identitas avatar dari slug yang tampil; warna/ikon tidak ikut dinilai. */
internal fun currentAvatarIdentity(avatarSlug: String?): RayaPersona =
    deriveAvatarIdentity(avatarSlug)

/** Warna latar lingkaran persona: seed Kala-nya dilembutkan di atas permukaan. */
@Composable
internal fun personaCircleColor(persona: RayaPersona): Color {
    val seed = persona.suggestedAccent?.let { accentSeedArgb(it, 0L) }
    return if (seed != null) Color(seed).copy(alpha = 0.22f)
    else MaterialTheme.colorScheme.primaryContainer
}

@Composable
internal fun PersonaAvatarCircle(persona: RayaPersona, size: androidx.compose.ui.unit.Dp, mode: AvatarMode = AvatarMode.Orang) {
    Box(
        Modifier.size(size).clip(CircleShape).background(personaCircleColor(persona)),
        contentAlignment = Alignment.Center,
    ) {
        if (persona == RayaPersona.You) {
            // Bunga Limaraya lima kelopak sebagai figurine chibi 3D,
            // sekeluarga avatar lain; bentuknya bunga resmi, tanpa ring.
            Image(
                painter = painterResource(R.drawable.avatar_you),
                contentDescription = null,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        } else {
            Image(
                painter = painterResource(builtinAvatarDrawable(persona.slug, mode)),
                contentDescription = null,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** Cincin persona: seed Kala penuh; Kamu memakai primary tema aktif. */
@Composable
internal fun personaRingColor(persona: RayaPersona): Color {
    val seed = persona.suggestedAccent?.let { accentSeedArgb(it, 0L) }
    return if (seed != null) Color(seed) else MaterialTheme.colorScheme.primary
}

/**
 * Pemilih avatar satu halaman, tanpa tab/segmented: semua mode tampil
 * sebagai seksi berurutan Orang, Pet, Tumbuhan, lalu Kamu. Satu alur
 * gulir yang sama dipakai dialog Avatar dan welcome, jadi pilihan yang
 * sama tidak pernah muncul dua kali dengan nama berbeda. Pratinjau
 * besar hidup di pemanggil (dialog/welcome) mengikuti pilihan seketika.
 */
@Composable
internal fun AvatarPickerSections(
    selectedPersona: RayaPersona,
    selectedMode: AvatarMode,
    onPick: (RayaPersona, AvatarMode) -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    hapticIntensity: Int = 2,
    youActions: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        AvatarMode.entries.forEach { mode ->
            AvatarSection(
                title = mode.label,
                personas = RayaPersona.members,
                mode = mode,
                selectedPersona = selectedPersona,
                selectedMode = selectedMode,
                onPick = onPick,
                hapticsEnabled = hapticsEnabled,
                hapticIntensity = hapticIntensity,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AvatarSectionTitle(t("Your own", "Punyamu sendiri"))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Ubin Kamu selebar satu kolom grid seksi di atasnya.
                Box(Modifier.weight(1f)) {
                    AvatarChoiceTile(
                        persona = RayaPersona.You,
                        mode = selectedMode,
                        selected = selectedPersona == RayaPersona.You,
                        onPick = { onPick(RayaPersona.You, selectedMode) },
                        hapticsEnabled = hapticsEnabled,
                        hapticIntensity = hapticIntensity,
                    )
                }
                if (youActions != null) {
                    Column(
                        Modifier.weight(2f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) { youActions() }
                } else {
                    Spacer(Modifier.weight(2f))
                }
            }
        }
    }
}

@Composable
private fun AvatarSectionTitle(title: String) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AvatarSection(
    title: String,
    personas: List<RayaPersona>,
    mode: AvatarMode,
    selectedPersona: RayaPersona,
    selectedMode: AvatarMode,
    onPick: (RayaPersona, AvatarMode) -> Unit,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvatarSectionTitle(title)
        // Lima member: 3+2, kolom sama lebar, lingkaran sama ukuran.
        personas.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { persona ->
                    Box(Modifier.weight(1f)) {
                        AvatarChoiceTile(
                            persona = persona,
                            mode = mode,
                            selected = persona == selectedPersona && mode == selectedMode,
                            onPick = { onPick(persona, mode) },
                            hapticsEnabled = hapticsEnabled,
                            hapticIntensity = hapticIntensity,
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Satu ubin avatar: lingkaran 60dp berlatar warna pasangan, label di
 * bawah, cincin + centang saat terpilih. Character-select yang
 * delightful, bukan gamifikasi poin: terpilih membesar halus, bunga
 * mekar sekali, getaran ringan sekali. Mati/reduce-motion statis.
 */
@Composable
private fun AvatarChoiceTile(
    persona: RayaPersona,
    mode: AvatarMode,
    selected: Boolean,
    onPick: () -> Unit,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
) {
    val motion = LocalMotionMode.current
    val haptics = LocalHapticFeedback.current
    val description = if (persona == RayaPersona.You) {
        t("Avatar You, your own", "Avatar Kamu, punyamu sendiri")
    } else {
        t("Avatar ${persona.label}, ${mode.label}", "Avatar ${persona.label}, ${mode.label}")
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.RadioButton) {
                if (!selected) {
                    if (hapticsEnabled) haptics.performHapticFeedback(
                        hapticType(hapticIntensity, longPress = false))
                    onPick()
                }
            }
            .semantics {
                this.selected = selected
                contentDescription = description
            }
            .padding(vertical = 6.dp),
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(contentAlignment = Alignment.Center) {
                if (selected && motion == MotionMode.Penuh) {
                    val bloom = remember(persona, mode) { Animatable(0f) }
                    LaunchedEffect(persona, mode) {
                        bloom.snapTo(0f)
                        bloom.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
                    }
                    FlowerMotif(
                        Modifier.size(84.dp).graphicsLayer {
                            val f = bloom.value
                            scaleX = 0.55f + 0.75f * f
                            scaleY = 0.55f + 0.75f * f
                            alpha = 0.55f * (1f - f)
                            rotationZ = 24f * f
                        },
                        color = personaRingColor(persona),
                    )
                }
                val scale by animateFloatAsState(
                    targetValue = if (selected && motion == MotionMode.Penuh) 1.08f else 1f,
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    label = "avatarSelectScale",
                )
                Box(
                    Modifier.size(60.dp).graphicsLayer {
                        scaleX = scale; scaleY = scale
                    }.clip(CircleShape).then(
                        if (selected) Modifier.border(
                            3.dp, personaRingColor(persona), CircleShape)
                        else Modifier,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    PersonaAvatarCircle(persona, 60.dp, mode)
                }
            }
            if (selected) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    RayaIcon(
                        R.drawable.ic_raya_check_regular, null,
                        Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
        Text(
            persona.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Enam lingkaran warna tema Kala; memilih warna tidak mengubah avatar. */
@Composable
internal fun ThemeColorPicker(
    selected: AccentMode,
    onPick: (AccentMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Enam warna tema tetap ditawarkan walau avatar kini lima:
        // Nila (biru induk) tidak punya avatar pasangan, tetap pilihan.
        AccentMode.offered.forEach { accent ->
            val isSelected = accent == selected
            val seed = accentSeedArgb(accent, 0L)?.let { Color(it) }
                ?: MaterialTheme.colorScheme.primary
            Box(
                Modifier.size(48.dp).rippleClip(CircleShape)
                    .clickable(role = Role.RadioButton) { if (!isSelected) onPick(accent) }
                    .semantics {
                        this.selected = isSelected
                        contentDescription = t(
                            "Theme color ${accent.label}",
                            "Warna tema ${accent.label}")
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(seed)
                        .then(
                            if (isSelected) Modifier.border(
                                3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                if (isSelected) {
                    RayaIcon(
                        R.drawable.ic_raya_check_regular, null, Modifier.size(18.dp),
                        tint = Color.White,
                    )
                }
                }
            }
        }
    }
}
