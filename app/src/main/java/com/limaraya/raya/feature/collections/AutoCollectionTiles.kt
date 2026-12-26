package com.limaraya.raya.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.limaraya.raya.R
import com.limaraya.raya.data.AiCollectionsCache
import com.limaraya.raya.data.FaceRecord
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.PeopleStore
import com.limaraya.raya.data.clusterFaces
import com.limaraya.raya.data.faceCoverTransform
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Kartu koleksi otomatis (Orang, Sumber AI) sekeluarga persis dengan kartu
 * koleksi lain di grid Koleksi: sampul rasio 1,65 lalu judul + meta di
 * bawah kiri, jadi tingginya sama. Bedanya sampul bukan satu foto melainkan
 * permukaan tema dengan lingkaran-lingkaran melayang tumpang tindih di kanan
 * (wajah orang teratas / contoh berkas berlabel AI) dan angka jujur di kiri.
 * Pola wajah lingkaran mengikuti Google Photos People & Apple Photos
 * People and Pets; isinya tetap lokal dan tanpa gradasi/blur.
 */
internal data class AutoCircle(val item: MediaItem?, val face: FaceRecord? = null)

@Composable
internal fun PeopleCollectionTile(library: List<MediaItem>, onClick: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val progress by AutoCollectionsState.progress.collectAsState()
    val paused by AutoCollectionsState.paused.collectAsState()
    val peopleVersion by AutoCollectionsState.peopleVersion.collectAsState()
    val revision = remember(library, peopleVersion) { Any() }
    val preview by produceState<PeoplePreview?>(null, revision) {
        value = withContext(Dispatchers.Default) {
            val state = withContext(Dispatchers.IO) { PeopleStore(context).load() }
            val photos = library.filter { !it.isVideo && !it.trashed }
            val byKey = photos.associateBy { it.key }
            val groups = clusterFaces(state.faces.filter { it.itemKey in byKey }, state.peopleMeta)
                .filter { !it.hidden }
            PeoplePreview(
                optedIn = state.optedIn,
                people = groups.size,
                photos = groups.flatMap { it.itemKeys }.distinct().size,
                circles = groups.take(3).map { group ->
                    val cover = group.coverFace?.let { byKey[it.itemKey] }
                        ?: group.itemKeys.firstNotNullOfOrNull { byKey[it] }
                    AutoCircle(cover, group.coverFace?.takeIf { it.itemKey == cover?.key })
                },
            )
        }
    }
    val scanning = progress?.phase == AutoScanPhase.People
    val p = preview
    val subtitle = when {
        scanning -> t(
            "Grouping… ${progress?.processed ?: 0}/${progress?.total ?: 0}",
            "Mengelompokkan… ${progress?.processed ?: 0}/${progress?.total ?: 0}")
        p == null -> t("Loading…", "Memuat…")
        !p.optedIn && p.people == 0 -> t("Not on yet · tap to start", "Belum aktif · ketuk untuk mulai")
        paused -> t("Paused · ${p.people} people", "Dijeda · ${p.people} orang")
        p.people == 0 -> t("No people yet", "Belum ada orang")
        else -> t("${p.people} people · ${p.photos} photos", "${p.people} orang · ${p.photos} foto")
    }
    AutoCollectionTile(
        title = t("People", "Orang"),
        subtitle = subtitle,
        heroValue = p?.people?.takeIf { it > 0 }?.toString() ?: "—",
        heroUnit = t("people", "orang"),
        icon = R.drawable.ic_raya_user_circle_light,
        circles = p?.circles.orEmpty(),
        onClick = onClick,
    )
}

private data class PeoplePreview(
    val optedIn: Boolean,
    val people: Int,
    val photos: Int,
    val circles: List<AutoCircle>,
)

@Composable
internal fun AiCollectionTile(library: List<MediaItem>, onClick: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val progress by AutoCollectionsState.progress.collectAsState()
    val paused by AutoCollectionsState.paused.collectAsState()
    val aiVersion by AutoCollectionsState.aiVersion.collectAsState()
    val revision = remember(library, aiVersion) { Any() }
    val preview by produceState<AiPreview?>(null, revision) {
        val prepared = AiCollectionsCache.prepare(context, library)
        value = withContext(Dispatchers.Default) {
            val labelled = prepared.sources.mapNotNull { source ->
                prepared.cached[source.revision]?.group?.let { it to source.item }
            }
            val byGroup = labelled.groupBy({ it.first }, { it.second })
            AiPreview(
                sources = byGroup.size,
                files = labelled.size,
                checked = prepared.cached.values.count { !it.unreadable },
                total = prepared.sources.size,
                circles = byGroup.values.take(3).map { AutoCircle(it.firstOrNull()) },
            )
        }
    }
    val scanning = progress?.phase == AutoScanPhase.Ai
    val p = preview
    val subtitle = when {
        scanning -> t(
            "Grouping… ${progress?.processed ?: 0}/${progress?.total ?: 0}",
            "Mengelompokkan… ${progress?.processed ?: 0}/${progress?.total ?: 0}")
        p == null -> t("Loading…", "Memuat…")
        paused -> t("Paused · ${p.sources} sources", "Dijeda · ${p.sources} sumber")
        p.sources == 0 && p.checked >= p.total && p.total > 0 ->
            t("No AI hints found", "Tidak ada petunjuk AI")
        p.sources == 0 -> t("Checking metadata…", "Memeriksa metadata…")
        else -> t("${p.sources} sources · ${p.files} files", "${p.sources} sumber · ${p.files} file")
    }
    AutoCollectionTile(
        title = t("AI sources", "Sumber AI"),
        subtitle = subtitle,
        heroValue = p?.sources?.takeIf { it > 0 }?.toString() ?: "—",
        heroUnit = t("sources", "sumber"),
        icon = R.drawable.ic_raya_sparkle_light,
        circles = p?.circles.orEmpty(),
        onClick = onClick,
    )
}

private data class AiPreview(
    val sources: Int,
    val files: Int,
    val checked: Int,
    val total: Int,
    val circles: List<AutoCircle>,
)

@Composable
private fun AutoCollectionTile(
    title: String,
    subtitle: String,
    heroValue: String,
    heroUnit: String,
    icon: Int,
    circles: List<AutoCircle>,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxHeight().clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$title, $subtitle" },
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.65f).clip(shape)
                .background(colors.primaryContainer),
        ) {
            // Bunga tema samar di kiri sebagai identitas, bukan dekorasi acak.
            FlowerMotif(
                Modifier.align(Alignment.CenterStart).offset(x = (-14).dp).size(72.dp),
                color = colors.primary, alpha = 0.14f,
            )
            Column(
                Modifier.align(Alignment.CenterStart).padding(start = 12.dp, end = 76.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                RayaIcon(icon, null, Modifier.size(18.dp), tint = colors.onPrimaryContainer)
                Text(
                    heroValue,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    heroUnit,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onPrimaryContainer,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            CircleStack(
                circles = circles,
                placeholderIcon = icon,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp),
            )
        }
        Text(
            title,
            Modifier.padding(start = 2.dp, end = 2.dp, top = 6.dp),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            Modifier.padding(start = 2.dp, end = 2.dp, bottom = 7.dp),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Tiga lingkaran melayang tumpang tindih; kosong tetap rapi dengan ikon tema. */
@Composable
private fun CircleStack(
    circles: List<AutoCircle>,
    placeholderIcon: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shown = (circles + List(3) { AutoCircle(null) }).take(3)
    // Lingkaran terbesar di depan kanan, dua pendamping mengintip di kiri
    // atas/bawah. Ukuran tetap agar kartu sempit 390dp tidak sesak dan
    // font besar tidak menggeser sampul.
    val sizes = listOf(56.dp, 42.dp, 34.dp)
    val offsets = listOf(0.dp to 0.dp, (-34).dp to (-16).dp, (-30).dp to 18.dp)
    Box(modifier.size(width = 64.dp, height = 72.dp), contentAlignment = Alignment.CenterEnd) {
        shown.forEachIndexed { index, circle ->
            val size = sizes[index]
            val (dx, dy) = offsets[index]
            Box(
                Modifier.offset(x = dx, y = dy).size(size)
                    .zIndex((3 - index).toFloat())
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .border(2.dp, colors.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val item = circle.item
                if (item != null) {
                    val transform = circle.face?.let { faceCoverTransform(it, item.width, item.height) }
                    MediaThumb(
                        item,
                        Modifier.fillMaxSize(),
                        contentDescription = null,
                        cornerRadius = 999,
                        sizePx = 168,
                        showDurationBadge = false,
                        animateGif = false,
                        imageModifier = if (transform != null) {
                            Modifier.graphicsLayer {
                                scaleX = transform.scale
                                scaleY = transform.scale
                                translationX = transform.shiftX * this.size.width
                                translationY = transform.shiftY * this.size.height
                            }
                        } else Modifier,
                    )
                } else {
                    RayaIcon(
                        placeholderIcon, null, Modifier.size(size * 0.45f),
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
