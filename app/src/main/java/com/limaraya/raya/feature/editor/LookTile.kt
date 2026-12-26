package com.limaraya.raya.feature.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.FilmFilter
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.CancellationException

/** Warna tile per permukaan: editor selalu gelap, kolase mengikuti tema. */
internal data class LookTileColors(
    val container: Color,
    val preview: Color,
    val label: Color,
    val selectedLabel: Color,
    val reference: Color,
    val ring: Color,
    val hairline: Color,
    val checkContainer: Color,
    val checkTint: Color,
)

/**
 * Tile look bersama. Pemanggil menentukan lebar lewat [modifier]
 * (strip: [LookTileSpec.stripWidthDp]; grid: fillMaxWidth) dan warna
 * lewat [colors]; geometri, slot label, ring terpilih dan badge cek
 * selalu sama di editor maupun kolase.
 *
 * [showReference] menambah slot referensi dua baris di bawah nama
 * (grid preset), tetap dengan tinggi yang sama untuk semua tile.
 */
@Composable
internal fun LookTile(
    previews: EditorLookPreviews?,
    filter: FilmFilter?,
    name: String,
    selected: Boolean,
    colors: LookTileColors,
    modifier: Modifier = Modifier,
    strength: Float = 1f,
    tileEdge: Int = 80,
    referenceLabel: String? = null,
    showReference: Boolean = false,
    enabled: Boolean = true,
    description: String = name,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(LookTileSpec.cornerDp.dp)
    val frame = key(previews, filter?.id, strength, tileEdge) {
        val cached = remember { previews?.cachedTile(filter, strength, tileEdge) }
        produceState<Bitmap?>(cached) {
            if (previews != null && cached == null) value = try {
                previews.tile(filter, strength, tileEdge)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }.value
    }
    val previewImage = remember(frame) { frame?.asImageBitmap() }
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.container)
            .border(
                width = if (selected) LookTileSpec.selectedRingDp.dp else LookTileSpec.hairlineDp.dp,
                color = if (selected) colors.ring else colors.hairline,
                shape = shape,
            )
            .alpha(if (enabled) 1f else 0.45f)
            .semantics { contentDescription = description }
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(colors.preview)) {
            previewImage?.let { Image(it, null, Modifier.fillMaxSize()) }
            if (selected) Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp)
                    .background(colors.checkContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(R.drawable.ic_check, null, Modifier.size(12.dp), tint = colors.checkTint)
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                name,
                modifier = Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = if (selected) colors.selectedLabel else colors.label,
                minLines = LookTileSpec.labelLines,
                maxLines = LookTileSpec.labelLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (showReference) Text(
                referenceLabel.orEmpty(),
                modifier = Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                color = colors.reference,
                minLines = LookTileSpec.referenceLines,
                maxLines = LookTileSpec.referenceLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Lebar strip sebagai Dp, satu nilai untuk semua tile dalam strip. */
internal fun lookTileStripWidth(fontScale: Float): Dp = LookTileSpec.stripWidthDp(fontScale).dp
