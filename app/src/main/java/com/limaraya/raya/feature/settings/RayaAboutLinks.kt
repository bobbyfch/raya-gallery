package com.limaraya.raya.feature.settings

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon

private data class AboutLink(val label: String, val url: String, val icon: Int, val handle: String? = null)

// Canonical creator.ts and site.ts destinations. Never infer the same handle across platforms.
private val creatorLinks = listOf(
    AboutLink("Instagram", "https://instagram.com/bobby.fch", R.drawable.ic_about_instagram, "@bobby.fch"),
    AboutLink("GitHub", "https://github.com/bobbyfch", R.drawable.ic_about_github, "@bobbyfch"),
)
private val limarayaLinks = listOf(
    AboutLink("limaraya.com", "https://limaraya.com", R.drawable.ic_raya_flower_light),
    AboutLink("Instagram", "https://www.instagram.com/limarayaworks/", R.drawable.ic_about_instagram, "@limarayaworks"),
    AboutLink("Threads", "https://www.threads.com/@limarayaproject", R.drawable.ic_about_threads, "@limarayaproject"),
    AboutLink("TikTok", "https://www.tiktok.com/@limarayaproject", R.drawable.ic_about_tiktok, "@limarayaproject"),
    AboutLink("YouTube", "https://youtube.com/channel/UCZwduh5OJja1ShPWJ2KEcjA", R.drawable.ic_about_youtube),
)

private val projectLinks = listOf(
    AboutLink("GitHub", "https://github.com/bobbyfch/raya-gallery", R.drawable.ic_about_github, "raya-gallery"),
)

@Composable
internal fun RayaAboutLinks(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AboutLinkGroup("Bobby Fajar Christian", creatorLinks)
        AboutLinkGroup("Limaraya", limarayaLinks)
        AboutLinkGroup("Raya Gallery", projectLinks)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutLinkGroup(title: String, links: List<AboutLink>) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val errorMessage = t("Couldn't open the link", "Tautan tidak bisa dibuka")
    val titleSlot = 146.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val targets: @Composable () -> Unit = {
        links.forEach { link ->
            val destination = listOfNotNull(title, link.label, link.handle).joinToString(", ")
            IconButton(
                onClick = {
                    try {
                        uriHandler.openUri(link.url)
                    } catch (_: IllegalArgumentException) {
                        Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.size(48.dp),
            ) {
                RayaIcon(link.icon, destination, Modifier.size(19.dp))
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= titleSlot + 48.dp * links.size) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall)
                targets()
            }
        } else {
            Column {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
                FlowRow { targets() }
            }
        }
    }
}
