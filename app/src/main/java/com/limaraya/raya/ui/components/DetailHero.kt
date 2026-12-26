package com.limaraya.raya.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.Bloom
import java.text.DateFormat
import java.util.Date

/**
 * Hero detail album/koleksi: sampul foto nyata selebar layar, satu-satunya
 * judul besar dan meta satu baris di permukaan tema di bawahnya (kontras
 * tidak bergantung foto). Bar atas tidak mengulang judul: cukup tombol
 * kembali dan aksi melayang lingkaran kaca ([DetailOverlayBar]).
 * Kosong memakai bunga tema, bukan foto karangan. Dipakai sebagai header
 * item di dalam grid agar ikut scroll dan kolaps alami.
 */
@Composable
internal fun DetailHero(
    title: String,
    kindLabel: String,
    items: List<MediaItem>,
    cover: MediaItem?,
    description: String = "",
    metaSuffix: String = "",
    onCoverClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val meta = remember(items, kindLabel, metaSuffix) {
        val count = if (items.size == 1) t("1 item", "1 berkas")
            else t("${items.size} items", "${items.size} item")
        var min = Long.MAX_VALUE
        var max = Long.MIN_VALUE
        for (item in items) {
            if (item.sortTimeMs in 1 until min) min = item.sortTimeMs
            if (item.sortTimeMs > max) max = item.sortTimeMs
        }
        // Meta satu baris: bila ada suffix (mis. petunjuk metadata AI),
        // rentang tanggal mengalah agar suffix tidak terpotong ellipsis.
        val range = if (max == Long.MIN_VALUE || metaSuffix.isNotEmpty()) null else {
            val format = DateFormat.getDateInstance(DateFormat.MEDIUM, I18n.locale)
            val end = format.format(Date(max))
            if (min == max) end else "${format.format(Date(min))} – $end"
        }
        listOfNotNull(kindLabel, count, range, metaSuffix.takeIf { it.isNotEmpty() })
            .joinToString(" · ")
    }
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Sampul tidak menelan layar: ±44% lebar (172dp di 390dp),
            // tombol melayang 48dp di atasnya, judul/meta dapat ruang
            // napas dan grid tetap terlihat.
            val heroHeight = (maxWidth * 0.44f).coerceIn(160.dp, 240.dp)
            val coverModifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .then(
                    if (cover != null && onCoverClick != null) Modifier
                        .clickable(
                            role = Role.Button,
                            onClickLabel = t("Open cover photo", "Buka foto sampul"),
                            onClick = onCoverClick,
                        )
                    else Modifier
                )
            if (cover != null) {
                MediaThumb(
                    cover,
                    modifier = coverModifier,
                    contentDescription = null,
                    cornerRadius = 0,
                    sizePx = 1024,
                )
            } else {
                Box(
                    coverModifier.background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    FlowerMotif(Modifier.size(64.dp))
                }
            }
        }
        Column(
            Modifier
                .widthIn(max = 720.dp)
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                meta,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (description.isNotEmpty()) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}


/**
 * Bar atas detail: kembali + aksi melayang lingkaran kaca, tanpa judul
 * (judul tunggal ada di [DetailHero]; jumlah pilihan ada di bar seleksi
 * bawah). Geometri sama persis overlay detail album: target 48dp,
 * visual lingkaran 40dp, inset 8/12/8dp. Di dialog smart/AI bar ini
 * melayang di atas sampul; di koleksi ia terpin di atas tab/shelf.
 */
@Composable
internal fun DetailOverlayBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChromeCircleButton(
            icon = R.drawable.ic_raya_arrow_left_regular,
            contentDescription = t("Back", "Kembali"),
            onClick = onBack,
        )
        Spacer(Modifier.weight(1f))
        actions()
    }
}

/** Pil kaca untuk aksi teks di bar detail (Pilih/Selesai/Lepas album). */
@Composable
internal fun DetailGlassPill(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        val palette = MaterialTheme.colorScheme
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(50),
            color = palette.surface.copy(
                alpha = if (palette.surface.luminance() < 0.5f)
                    Bloom.chromeAlphaDark else Bloom.chromeAlpha,
            ),
            border = BorderStroke(0.5.dp, palette.onSurface.copy(alpha = 0.10f)),
            shadowElevation = 6.dp,
        ) {
            Text(
                text,
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
