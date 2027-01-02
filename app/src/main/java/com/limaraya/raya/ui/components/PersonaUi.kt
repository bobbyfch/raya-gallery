package com.limaraya.raya.ui.components

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.data.MotionMode

/**
 * Terapkan avatar saja: identitas visual, tidak menyentuh warna tema,
 * ikon, atau loading. You tidak menghapus kustomisasi yang ada.
 */
internal fun applyAvatar(context: Context, avatar: RayaPersona) {
    val store = ProfileStore(context.applicationContext)
    store.savePersonaSlug(avatar.slug)
    store.saveBuiltinAvatar(avatar.slug)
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

/** Portraits share one framing and the original Raya mark for the neutral avatar. */
@Composable
internal fun PersonaAvatarCircle(
    persona: RayaPersona,
    size: androidx.compose.ui.unit.Dp,
    mode: AvatarMode = AvatarMode.Orang,
) {
    val colors = MaterialTheme.colorScheme
    if (persona == RayaPersona.You) {
        Box(
            Modifier.size(size).clip(CircleShape).background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            FlowerMotif(Modifier.size(size * 0.52f), color = colors.onPrimaryContainer)
        }
    } else {
        // Maskot shapes v6 vektor; mode lama apa pun tampil maskot sama.
        MascotAvatar(persona, size)
    }
}

/** Cincin persona: seed Kala penuh; Kamu memakai primary tema aktif. */
@Composable
internal fun personaRingColor(persona: RayaPersona): Color {
    val seed = persona.suggestedAccent?.let { accentSeedArgb(it, 0L) }
    return if (seed != null) Color(seed) else MaterialTheme.colorScheme.primary
}

/**
 * Pemilih avatar maskot: berlima sejajar satu baris (geometri terkunci,
 * lingkaran sama persis, terpilih hanya ring + centang + label tebal,
 * tidak pernah membesar/menggeser), lalu dua pill Foto saya / Kamu.
 * Satu koleksi maskot shapes v6; tidak ada tab Orang/Pet lagi.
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
    ownPhotoSelected: Boolean = false,
    onOwnPhoto: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(Bloom.compactGutter),
    ) {
        // Lingkaran adaptif dari lebar nyata: di dialog sempit tile
        // hanya ~47dp, lingkaran tetap 52dp kemarin mepet dan ring
        // terpilih kepotong tepi (vonis Bobby 2 Jan 2027 siang).
        // Tanpa kartu per tile; napas datang dari gap + lingkaran
        // yang selalu muat dengan sisa ruang di kedua sisi.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 8.dp
            val tileWidth = (maxWidth - gap * 4) / 5
            val circleSize = (tileWidth - 8.dp).coerceIn(38.dp, 52.dp)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                RayaPersona.members.forEach { persona ->
                    Box(Modifier.weight(1f)) {
                        AvatarChoiceTile(
                            persona = persona,
                            circleSize = circleSize,
                            selected = !ownPhotoSelected && persona == selectedPersona,
                            onPick = { onPick(persona, AvatarMode.Orang) },
                            hapticsEnabled = hapticsEnabled,
                            hapticIntensity = hapticIntensity,
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Bloom.step)) {
            if (onOwnPhoto != null) {
                AvatarPillChoice(
                    label = t("My photo", "Foto saya"),
                    icon = R.drawable.ic_raya_image_regular,
                    selected = ownPhotoSelected,
                    modifier = Modifier.weight(1f),
                    onPick = onOwnPhoto,
                )
            }
            AvatarPillChoice(
                label = RayaPersona.You.label,
                icon = null,
                selected = !ownPhotoSelected && selectedPersona == RayaPersona.You,
                modifier = Modifier.weight(1f),
                onPick = { onPick(RayaPersona.You, AvatarMode.Orang) },
            )
        }
        if (youActions != null) youActions()
    }
}

/** Pill pilihan Foto saya / Kamu: tinggi tetap, ring saat terpilih. */
@Composable
private fun AvatarPillChoice(
    label: String,
    icon: Int?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val pillBg by animateColorAsState(
        if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        motionEffectsSpec(LocalMotionMode.current), label = "avatarPillBg",
    )
    Row(
        modifier.height(52.dp).clip(PillShape)
            .background(pillBg)
            .then(
                if (selected) Modifier.border(2.dp, colors.primary, PillShape) else Modifier,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = Bloom.gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            RayaIcon(icon, null, Modifier.size(Bloom.smallIcon))
            Spacer(Modifier.size(Bloom.step))
        } else {
            FlowerMotif(Modifier.size(18.dp))
            Spacer(Modifier.size(Bloom.step))
        }
        Text(
            label, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        )
    }
}

/**
 * Satu ubin maskot: lingkaran 52dp tetap, label satu baris tetap.
 * Terpilih = ring Biru Rumah + centang overlay; ukuran dan posisi
 * tidak berubah sedikit pun (vonis anjlok 28 Des 2026).
 */
@Composable
private fun AvatarChoiceTile(
    persona: RayaPersona,
    circleSize: androidx.compose.ui.unit.Dp,
    selected: Boolean,
    onPick: () -> Unit,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotionMode.current
    val pop by animateFloatAsState(
        if (selected && motion == MotionMode.Penuh) 1.05f else 1f,
        if (motion == MotionMode.Penuh) spring(dampingRatio = 0.62f, stiffness = 520f)
        else motionSpec(motion),
        label = "avatarPop",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Bloom.fine),
        modifier = Modifier.fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .selectable(selected = selected, role = Role.RadioButton) {
                if (!selected) {
                    if (hapticsEnabled) haptics.performHapticFeedback(
                        hapticType(hapticIntensity, longPress = false))
                    onPick()
                }
            }
            .semantics {
                contentDescription = t(
                    "Mascot avatar ${persona.label}", "Avatar maskot ${persona.label}")
            }
            .padding(vertical = 6.dp),
    ) {
        Box(
            Modifier.graphicsLayer { scaleX = pop; scaleY = pop },
            contentAlignment = Alignment.BottomEnd,
        ) {
            Box(
                Modifier.size(circleSize).clip(CircleShape)
                    .then(
                        if (selected) Modifier.border(2.5.dp, colors.primary, CircleShape)
                        else Modifier.border(1.dp, colors.outlineVariant, CircleShape),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                PersonaAvatarCircle(persona, circleSize)
            }
            val badgeScale by animateFloatAsState(
                if (selected) 1f else 0f,
                spring(dampingRatio = 0.58f, stiffness = 560f), label = "avatarBadge",
            )
            if (badgeScale > 0.01f) {
                Box(
                    Modifier.align(Alignment.BottomEnd)
                        .graphicsLayer {
                            scaleX = badgeScale; scaleY = badgeScale
                            alpha = badgeScale.coerceIn(0f, 1f)
                        }
                        .size(20.dp).clip(CircleShape).background(colors.primary)
                        .border(2.dp, colors.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    RayaIcon(
                        R.drawable.ic_raya_check_regular, null,
                        Modifier.size(13.dp), tint = colors.onPrimary,
                    )
                }
            }
        }
        Text(
            persona.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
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
    BoxWithConstraints(modifier) {
    val slot = ((maxWidth - 8.dp * (AccentMode.offered.size - 1)) /
        AccentMode.offered.size).coerceAtMost(48.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Material You + enam warna kalav2; slot adaptif agar tujuh
        // swatch tidak mepet di dialog sempit.
        AccentMode.offered.forEach { accent ->
            val isSelected = accent == selected
            val seed = accentSeedArgb(accent, 0L)?.let { Color(it) }
                ?: MaterialTheme.colorScheme.primary
            Box(
                Modifier.size(slot).rippleClip(CircleShape)
                    .clickable(role = Role.RadioButton) { if (!isSelected) onPick(accent) }
                    .semantics {
                        this.selected = isSelected
                        contentDescription = t(
                            "Theme color ${accent.label}",
                            "Warna tema ${accent.label}")
                    },
                contentAlignment = Alignment.Center,
            ) {
                val swatchScale by animateFloatAsState(
                    if (isSelected && LocalMotionMode.current == MotionMode.Penuh) 1.08f else 1f,
                    spring(dampingRatio = 0.62f, stiffness = 520f), label = "swatchPop",
                )
                Box(
                    Modifier.size(slot - 4.dp).graphicsLayer { scaleX = swatchScale; scaleY = swatchScale }
                        .clip(CircleShape).background(seed)
                        .then(
                            if (isSelected) Modifier.border(
                                3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                if (isSelected) {
                    RayaIcon(
                        R.drawable.ic_raya_check_regular, null, Modifier.size(18.dp),
                        tint = if (seed.luminance() > 0.45f) Color(0xFF131A3A) else Color.White,
                    )
                }
                }
            }
        }
    }
}
}
