package com.limaraya.raya.feature.settings

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon

private data class AboutLink(val label: String, val url: String, val icon: Int)

@Composable
internal fun RayaAboutLinks(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Published destinations from limaraya.com creator.ts and site.ts.
        AboutLinkGroup(
            "Bobby Fajar Christian",
            listOf(
                AboutLink("Instagram @bobby.fch", "https://instagram.com/bobby.fch", R.drawable.ic_raya_image_regular),
                AboutLink("GitHub @bobbyfch", "https://github.com/bobbyfch", R.drawable.ic_raya_user_circle_light),
            ),
        )
        AboutLinkGroup(
            t("Limaraya official", "Limaraya resmi"),
            listOf(
                AboutLink("limaraya.com", "https://limaraya.com", R.drawable.ic_raya_flower_light),
                AboutLink("Instagram", "https://www.instagram.com/limarayaworks/", R.drawable.ic_raya_image_regular),
                AboutLink("Threads", "https://www.threads.com/@limarayaproject", R.drawable.ic_raya_list_light),
                AboutLink("TikTok", "https://www.tiktok.com/@limarayaproject", R.drawable.ic_movie),
                AboutLink("YouTube", "https://youtube.com/channel/UCZwduh5OJja1ShPWJ2KEcjA", R.drawable.ic_raya_play_regular),
            ),
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun AboutLinkGroup(title: String, links: List<AboutLink>) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val errorMessage = t("Couldn't open the link", "Tautan tidak bisa dibuka")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            links.forEach { link ->
                Surface(
                    onClick = {
                        try {
                            uriHandler.openUri(link.url)
                        } catch (_: IllegalArgumentException) {
                            Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Row(
                        Modifier.heightIn(min = 48.dp).padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        RayaIcon(link.icon, null, Modifier.size(18.dp))
                        Text(link.label, style = MaterialTheme.typography.labelLarge)
                        RayaIcon(R.drawable.ic_raya_arrow_square_out_regular, null, Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
