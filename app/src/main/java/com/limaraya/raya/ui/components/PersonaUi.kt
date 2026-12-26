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
import com.limaraya.raya.data.bundle
import com.limaraya.raya.data.derivePersona
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.LocalMotionMode

/** Avatar bawaan ilustrasi Limaraya: slug -> drawable. */
internal val builtinAvatarDrawables = mapOf(
    "sarah" to R.drawable.avatar_sarah,
    "kirana" to R.drawable.avatar_kirana,
    "aluna" to R.drawable.avatar_aluna,
    "naya" to R.drawable.avatar_naya,
    "keira" to R.drawable.avatar_keira,
    "bobby" to R.drawable.avatar_bobby,
)

/**
 * Terapkan bundel persona: avatar + warna tema (+ ikon alias jalur yang
 * sama dengan pemilih ikon manual, varian terang). You tidak menerapkan
 * apa pun dan tidak menghapus kustomisasi yang ada; hanya pilihannya
 * yang diingat. [applyIcon] false untuk pratinjau welcome: alias ikon
 * tidak diganti-ganti selama pengguna masih mengetuk-ngetuk pilihan,
 * diterapkan sekali saat dikonfirmasi.
 */
internal fun applyPersona(
    context: Context,
    persona: RayaPersona,
    setAccent: (AccentMode) -> Unit,
    applyIcon: Boolean = true,
): Boolean {
    val store = ProfileStore(context.applicationContext)
    store.savePersonaSlug(persona.slug)
    val bundle = persona.bundle() ?: return true
    store.saveBuiltinAvatar(bundle.avatarSlug)
    setAccent(bundle.accent)
    if (!applyIcon) return true
    val icon = RayaLauncherIcon.curatedEntries
        .firstOrNull { it.suggestedAccent == bundle.accent } ?: return false
    return icon.set(context, LauncherIconAppearance.Light)
}

/** Persona dari keadaan nyata: avatar tampil + aksen + ikon aktif. */
internal fun currentPersona(
    context: Context,
    avatarSlug: String?,
    accent: AccentMode,
): RayaPersona = derivePersona(
    avatarSlug = avatarSlug,
    accent = accent,
    iconSuffix = RayaLauncherIcon.currentSelection(context).icon.componentSuffix,
)

/** Warna latar lingkaran persona: seed Kala-nya dilembutkan di atas permukaan. */
@Composable
internal fun personaCircleColor(persona: RayaPersona): Color {
    val seed = persona.accent?.let { accentSeedArgb(it, 0L) }
    return if (seed != null) Color(seed).copy(alpha = 0.22f)
    else MaterialTheme.colorScheme.primaryContainer
}

@Composable
internal fun PersonaAvatarCircle(persona: RayaPersona, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(personaCircleColor(persona)),
        contentAlignment = Alignment.Center,
    ) {
        if (persona == RayaPersona.You) {
            FlowerMotif(Modifier.size(size * 0.62f))
            RayaIcon(
                R.drawable.ic_raya_user_circle_light, null, Modifier.size(size * 0.52f),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            Image(
                painter = painterResource(builtinAvatarDrawables.getValue(persona.slug)),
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
    val seed = persona.accent?.let { accentSeedArgb(it, 0L) }
    return if (seed != null) Color(seed) else MaterialTheme.colorScheme.primary
}

/**
 * Pemilih persona: enam member + Kamu/You, lingkaran avatar berlatar
 * warna masing-masing. Dipakai welcome langkah 1 dan dialog Persona di
 * Pengaturan agar tidak ada dua pemilih yang berbeda rasa.
 */
@Composable
internal fun PersonaPicker(
    selected: RayaPersona,
    onPick: (RayaPersona) -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    hapticIntensity: Int = 2,
) {
    // Character-select yang delightful, bukan gamifikasi poin: terpilih
    // membesar halus, cincin warna persona, bunga mekar sekali, getaran
    // ringan sekali. Ringan tanpa bloom; Mati/reduce-motion statis.
    val motion = LocalMotionMode.current
    val haptics = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RayaPersona.choices.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { persona ->
                    val isSelected = persona == selected
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.RadioButton) {
                                if (persona != selected) {
                                    if (hapticsEnabled) haptics.performHapticFeedback(
                                        hapticType(hapticIntensity, longPress = false))
                                    onPick(persona)
                                }
                            }
                            .semantics {
                                this.selected = isSelected
                                contentDescription = t(
                                    "Persona ${persona.label}", "Persona ${persona.label}")
                            }
                            .padding(vertical = 6.dp),
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSelected && motion == MotionMode.Penuh) {
                                    val bloom = remember(selected) { Animatable(0f) }
                                    LaunchedEffect(selected) {
                                        bloom.snapTo(0f)
                                        bloom.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
                                    }
                                    FlowerMotif(
                                        Modifier.size(88.dp).graphicsLayer {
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
                                    targetValue = if (isSelected && motion == MotionMode.Penuh) 1.08f else 1f,
                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                    label = "personaSelectScale",
                                )
                                Box(
                                    Modifier.size(64.dp).graphicsLayer {
                                        scaleX = scale; scaleY = scale
                                    }.clip(CircleShape).then(
                                        if (isSelected) Modifier.border(
                                            3.dp, personaRingColor(persona), CircleShape)
                                        else Modifier,
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PersonaAvatarCircle(persona, 64.dp)
                                }
                            }
                            if (isSelected) {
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
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // Baris kedua 3 pilihan: sisa ruang kosong agar lingkaran
                // tetap seukuran baris pertama.
                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
