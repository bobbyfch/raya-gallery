package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.limaraya.raya.R
import com.limaraya.raya.data.RayaPersona

/**
 * Avatar maskot plush Limaraya kalav2.
 *
 * Aset raster 288x288 WebP dari master plush berlima kalav2, bukan
 * gambar vektor: tekstur plush, mata bordir, dan pipi pink adalah
 * kelucuannya. Kelima berkas total sekitar 32 KB di drawable-nodpi,
 * jadi tajam di picker/welcome tanpa membengkakkan APK. Anatomi satu
 * template: kepala shapes v6 berwarna penuh, wajah langsung di plush,
 * kaos merah berbunga putih; yang berubah hanya bentuk kepala.
 */
internal fun mascotShapeColor(persona: RayaPersona): Color = when (persona) {
    RayaPersona.Sarah -> Color(0xFF5B7FE8)
    RayaPersona.Kirana -> Color(0xFFE63A2E)
    RayaPersona.Aluna -> Color(0xFF131A3A)
    RayaPersona.Naya -> Color(0xFF8195E7)
    RayaPersona.Keira -> Color(0xFFFF7A66)
    RayaPersona.You -> Color(0xFF2948B8)
}

internal fun mascotTintColor(persona: RayaPersona): Color = when (persona) {
    RayaPersona.Sarah -> Color(0xFFE8F2FA)
    RayaPersona.Kirana -> Color(0xFFFDECEA)
    RayaPersona.Aluna -> Color(0xFFE9EDF6)
    RayaPersona.Naya -> Color(0xFFEAF4FB)
    RayaPersona.Keira -> Color(0xFFFFF0EA)
    RayaPersona.You -> Color(0xFFE8EDFC)
}

@DrawableRes
internal fun mascotAvatarResource(persona: RayaPersona): Int = when (persona) {
    RayaPersona.Sarah, RayaPersona.You -> R.drawable.avatar_mascot_sarah
    RayaPersona.Kirana -> R.drawable.avatar_mascot_kirana
    RayaPersona.Aluna -> R.drawable.avatar_mascot_aluna
    RayaPersona.Naya -> R.drawable.avatar_mascot_naya
    RayaPersona.Keira -> R.drawable.avatar_mascot_keira
}

@Composable
internal fun MascotAvatar(persona: RayaPersona, size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(mascotAvatarResource(persona)),
        contentDescription = null,
        modifier = modifier.size(size).clip(CircleShape),
        contentScale = ContentScale.Crop,
    )
}
