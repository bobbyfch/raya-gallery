package com.limaraya.raya.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.t

@Composable
internal fun RayaWelcomeHeader(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RayaLauncherArtwork(RayaLauncherIcon.Blue, Modifier.size(64.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Raya Gallery", modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            Text(t("Your photos stay on this device.", "Fotomu tetap di perangkat ini."),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
