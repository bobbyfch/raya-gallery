package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R

/** Bar aksi seleksi melayang (liquid glass): hitungan + batch actions. */
@Composable
fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    onTrash: () -> Unit,
    onArchive: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    GlassSurface(modifier = modifier.fillMaxWidth(), cornerRadius = 30.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                RayaIcon(R.drawable.ic_close, contentDescription = "Tutup seleksi")
            }
            Text(
                "$count terpilih",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            BarAction(R.drawable.ic_done_all, "Semua", onSelectAll)
            BarAction(R.drawable.ic_share, "Bagikan", onShare)
            BarAction(R.drawable.ic_favorite, "Favorit", onFavorite)
            if (onArchive != null) {
                BarAction(R.drawable.ic_visibility_off, "Arsip", onArchive)
            }
            BarAction(R.drawable.ic_delete, "Hapus", onTrash)
        }
    }
}

@Composable
private fun BarAction(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
            RayaIcon(icon, contentDescription = label)
        }
    }
}

/** Empty state dengan motif bunga + anyaman halus. */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FlowerMotif(Modifier.size(84.dp), alpha = 0.9f)
            Spacer(Modifier.height(14.dp))
            WovenPattern(
                Modifier
                    .fillMaxWidth(0.55f)
                    .height(18.dp),
            )
            Spacer(Modifier.height(18.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
