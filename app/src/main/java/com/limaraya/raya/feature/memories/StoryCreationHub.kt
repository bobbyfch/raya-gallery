package com.limaraya.raya.feature.memories

import android.widget.Toast
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.NativeActionRow
import com.limaraya.raya.ui.components.RayaDialog
import com.limaraya.raya.ui.components.RayaDialogSecondary

internal fun canCreateStory(items: List<MediaItem>): Boolean =
    canCreateMemoryPostcard(items) || canCreateMemoryFilm(items) || canCreateMemoryZine(items) || canCreateMemoryVideo(items)

private enum class StoryOutput { Choose, Maker, Postcard, Film, Zine }

/** A single entry point for creative output. Existing local renderers still own
 * their preview, validation and saving. Cancelling a sub-tool returns here. */
@Composable
internal fun StoryCreationHub(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    sourceReady: Boolean = true,
    soundtrack: Uri? = null,
    onChooseSoundtrack: ((MakerDraft) -> Unit)? = null,
    onClearSoundtrack: (() -> Unit)? = null,
    resumeMaker: MakerDraft? = null,
) {
    val context = LocalContext.current
    var output by remember { mutableStateOf(if (resumeMaker != null) StoryOutput.Maker else StoryOutput.Choose) }
    // Do not switch an active exporter back into a chooser on a scope change:
    // its own dialog cancels in-flight work when its live input changes.
    when (output) {
        StoryOutput.Maker -> MemoryVideoMakerDialog(items, { output = StoryOutput.Choose }, { onSaved() },
            externalSoundtrack = soundtrack, onChooseSoundtrack = onChooseSoundtrack,
            onClearSoundtrack = onClearSoundtrack, sourceReady = sourceReady, initialDraft = resumeMaker ?: MakerDraft())
        StoryOutput.Postcard -> MemoryPostcardDialog(items, { output = StoryOutput.Choose }, { onSaved() })
        StoryOutput.Film -> MemoryFilmDialog(items, { output = StoryOutput.Choose }, { onSaved() })
        StoryOutput.Zine -> MemoryZineDialog(items, { output = StoryOutput.Choose }, {
            Toast.makeText(context, t("Saved in Downloads/Raya.", "Tersimpan di Download/Raya."), Toast.LENGTH_LONG).show()
            onSaved()
        })
        StoryOutput.Choose -> RayaDialog(
            title = t("Create from moments", "Berkarya dari momen"),
            onDismissRequest = onDismiss,
            message = {
                if (items.isEmpty()) Text(t("These photos are no longer available.", "Foto ini tidak lagi tersedia."))
                else Text(t("${items.size} selected · originals stay untouched", "${items.size} pilihan · berkas asli tetap utuh"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            actions = {
                Column {
                    if (canCreateMemoryVideo(items)) NativeActionRow(
                        R.drawable.ic_movie, t("Video Maker · Story & Reels", "Video Maker · Story & Reels"),
                    ) { output = StoryOutput.Maker }
                    if (canCreateMemoryPostcard(items)) NativeActionRow(
                        R.drawable.ic_dashboard, t("Photo postcard", "Kartu foto"),
                    ) { output = StoryOutput.Postcard }
                    if (canCreateMemoryFilm(items)) NativeActionRow(
                        R.drawable.ic_movie, t("Photo film · one a day", "Film foto · satu per hari"),
                    ) { output = StoryOutput.Film }
                    if (canCreateMemoryZine(items)) NativeActionRow(
                        R.drawable.ic_raya_notebook_light, t("Photo journal", "Jurnal foto"),
                    ) { output = StoryOutput.Zine }
                    if (items.isNotEmpty() && !canCreateStory(items)) {
                        Text(t("These formats aren't supported for this creation.", "Format ini belum didukung untuk karya ini."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                RayaDialogSecondary(t("Close", "Tutup"), onDismiss)
            },
        )
    }
}
