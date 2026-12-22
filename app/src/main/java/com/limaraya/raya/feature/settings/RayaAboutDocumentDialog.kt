package com.limaraya.raya.feature.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.t
import com.limaraya.raya.R
import com.limaraya.raya.ui.components.RayaIcon
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class RayaAboutPage(val assetPath: String? = null, val legalText: Boolean = false) {
    Notes("about/release-notes.md"),
    PhotoCredits("about/filter-photo-credits.md"),
    Licenses,
    FilmLab("film-stock/NOTICE.md"),
    Apache("about/apache-2.0.txt", true),
    CreativeCommonsShareAlike("licenses/CC-BY-SA-4.0.txt", true),
    CreativeCommonsAttribution("licenses/CC-BY-4.0.txt", true),
    CreativeCommonsAttribution2("licenses/CC-BY-2.0.txt", true),
    CreativeCommonsZero("licenses/CC0-1.0.txt", true),
    CalSans("licenses/OFL-CalSans.txt", true),
    DmSans("licenses/OFL-DMSans.txt", true),
    Fraunces("licenses/OFL-Fraunces.txt", true),
    Phosphor("licenses/phosphor-icons.txt", true),
    AboutIcons("licenses/about_icon_notice.txt", true);

    val title: String get() = when (this) {
        Notes -> t("Release notes", "Catatan rilis")
        PhotoCredits -> t("Filter photo credits", "Kredit foto filter")
        Licenses -> t("Licenses and credits", "Lisensi dan kredit")
        FilmLab -> t("Film Lab sources", "Sumber Film Lab")
        Apache -> "Apache License 2.0"
        CreativeCommonsShareAlike -> "CC BY-SA 4.0"
        CreativeCommonsAttribution -> "CC BY 4.0"
        CreativeCommonsAttribution2 -> "CC BY 2.0"
        CreativeCommonsZero -> "CC0 1.0"
        CalSans -> "Cal Sans · OFL 1.1"
        DmSans -> "DM Sans · OFL 1.1"
        Fraunces -> "Fraunces · OFL 1.1"
        Phosphor -> "Phosphor Icons · MIT"
        AboutIcons -> t("Platform icons · notice", "Ikon platform · notice")
    }
}

@Composable
internal fun RayaAboutDocumentDialog(
    page: RayaAboutPage,
    onClose: () -> Unit,
    onNavigate: (RayaAboutPage) -> Unit,
    onBack: (() -> Unit)?,
) {
    val context = LocalContext.current
    // Parsing and reading run only when the user opens a document. No
    // network or WebView; all bytes come from the APK.
    val loaded by key(page) {
        produceState<Result<List<AboutBlock>>?>(null, page, context) {
            value = page.assetPath?.let { path ->
                withContext(Dispatchers.IO) { loadAboutDocument(context, path, page.legalText) }
            }
        }
    }
    var query by rememberSaveable(page.name) { mutableStateOf("") }
    Dialog(onDismissRequest = onBack ?: onClose, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onBack != null) TextButton(onClick = onBack) { Text(t("Back", "Kembali")) }
                        Text(page.title, style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f).semantics { heading() })
                        IconButton(onClick = onClose) { RayaIcon(R.drawable.ic_close, t("Close", "Tutup")) }
                    }
                    HorizontalDivider()
                    key(page) {
                        val result = loaded
                        when {
                            page == RayaAboutPage.Licenses -> LicenseIndex(onNavigate, Modifier.weight(1f))
                            result == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                            result.isFailure -> Text(t("This bundled document couldn't be read.", "Dokumen bawaan ini tidak dapat dibaca."),
                                modifier = Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.error)
                            else -> {
                                val blocks = result.getOrThrow()
                                val displayed = if (!page.legalText && blocks.firstOrNull() is AboutBlock.Heading) blocks.drop(1) else blocks
                                OutlinedTextField(value = query, onValueChange = { query = it },
                                    singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    placeholder = { Text(t("Search this document", "Cari di dokumen ini")) },
                                    leadingIcon = { RayaIcon(R.drawable.ic_search, null) },
                                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                                        RayaIcon(R.drawable.ic_close, t("Clear search", "Bersihkan pencarian"))
                                    } },
                                )
                                val matches = remember(displayed, query) { displayed.filter { matchesAboutSearch(it, query) } }
                                LazyColumn(Modifier.weight(1f).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (matches.isEmpty()) item {
                                        Text(t("No matching sections", "Tidak ada bagian yang cocok"),
                                            modifier = Modifier.padding(vertical = 24.dp))
                                    }
                                    items(matches) { block -> AboutBlockContent(block) }
                                    if (query.isBlank()) when (page) {
                                        RayaAboutPage.FilmLab -> item { DocumentDestination(RayaAboutPage.CreativeCommonsShareAlike, onNavigate) }
                                        RayaAboutPage.PhotoCredits -> item {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                DocumentDestination(RayaAboutPage.CreativeCommonsShareAlike, onNavigate)
                                                DocumentDestination(RayaAboutPage.CreativeCommonsAttribution, onNavigate)
                                                DocumentDestination(RayaAboutPage.CreativeCommonsAttribution2, onNavigate)
                                            }
                                        }
                                        RayaAboutPage.AboutIcons -> item { DocumentDestination(RayaAboutPage.CreativeCommonsZero, onNavigate) }
                                        else -> Unit
                                    }
                                    item { Box(Modifier.padding(bottom = 20.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadAboutDocument(context: Context, path: String, legalText: Boolean): Result<List<AboutBlock>> =
    runCatching {
        val source = context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val blocks = if (legalText) parseAboutLegalText(source) else parseAboutDocument(source)
        check(blocks.isNotEmpty())
        blocks
    }

@Composable
private fun LicenseIndex(onNavigate: (RayaAboutPage) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                t("Raya and open-source libraries", "Raya dan pustaka open source"),
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() },
            )
            Text(
                "Raya Gallery · Kotlin & kotlinx.coroutines · AndroidX Compose, Material 3, Navigation 3, DataStore, ExifInterface, Media3, Profile Installer · Coil · Material Symbols",
                style = MaterialTheme.typography.bodyMedium,
            )
            DocumentDestination(RayaAboutPage.Apache, onNavigate)
        }
        item { HorizontalDivider() }
        item {
            Text(t("Film Lab and photography", "Film Lab dan fotografi"),
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Text("RawTherapee Film Simulation Collection · Pat David, Pavlov Dmitry, Michael Ezra",
                style = MaterialTheme.typography.bodyMedium)
            DocumentDestination(RayaAboutPage.FilmLab, onNavigate)
            DocumentDestination(RayaAboutPage.PhotoCredits, onNavigate)
        }
        item { HorizontalDivider() }
        item {
            Text(t("Fonts", "Huruf"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            DocumentDestination(RayaAboutPage.CalSans, onNavigate)
            DocumentDestination(RayaAboutPage.DmSans, onNavigate)
            DocumentDestination(RayaAboutPage.Fraunces, onNavigate)
        }
        item { HorizontalDivider() }
        item {
            Text(t("Icon artwork", "Karya ikon"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            DocumentDestination(RayaAboutPage.Phosphor, onNavigate)
            DocumentDestination(RayaAboutPage.AboutIcons, onNavigate)
        }
    }
}

@Composable
private fun DocumentDestination(page: RayaAboutPage, onNavigate: (RayaAboutPage) -> Unit) {
    OutlinedButton(onClick = { onNavigate(page) }, modifier = Modifier.fillMaxWidth()) {
        Text(page.title)
    }
}

@Composable
private fun AboutBlockContent(block: AboutBlock) {
    when (block) {
        is AboutBlock.Heading -> Text(
            block.title, fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        is AboutBlock.Paragraph -> {
            Column {
                Row {
                    if (block.bullet) Text("•", modifier = Modifier.padding(end = 9.dp),
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                    SelectionContainer(Modifier.weight(1f)) {
                        Text(block.inline.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                AboutSources(block.inline.links)
            }
        }
        is AboutBlock.TableEntry -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HorizontalDivider()
            block.cells.forEachIndexed { index, inline ->
                SelectionContainer {
                    Text(
                        if (index == 2) "SHA-256: ${inline.text}" else inline.text,
                        style = if (index == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                        fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
                AboutSources(inline.links)
            }
        }
    }
}

@Composable
private fun AboutSources(links: List<AboutSourceLink>) {
    if (links.isEmpty()) return
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val errorMessage = t("Couldn't open the link", "Tautan tidak bisa dibuka")
    links.forEach { source ->
        // Source URLs are optional actions, not required for viewing the
        // credits or legal text. The literal URL remains selectable offline.
        if (mayOpenAboutSource(source.url)) TextButton(onClick = {
            runCatching { uriHandler.openUri(source.url) }
                .onFailure { Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show() }
        }) { Text(source.label) }
        SelectionContainer {
            Text(source.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
