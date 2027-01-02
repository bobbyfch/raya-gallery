package com.limaraya.raya.feature.editor

import com.limaraya.raya.data.safeString

import android.content.Context
import com.limaraya.raya.ui.components.LocalRayaDocumentPicker
import com.limaraya.raya.ui.components.RayaDocumentKind
import com.limaraya.raya.ui.components.RayaPickerResultEffect
import com.limaraya.raya.ui.components.uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val RECIPE_KEY = "local_recipes"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorRecipeDialog(current: EditAdjustments, onApply: (EditAdjustments) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) { context.getSharedPreferences("raya_editor_recipes", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val initial by produceState<List<EditorRecipe>?>(null, preferences) {
        value = withContext(Dispatchers.IO) { decodeEditorRecipes(preferences.safeString(RECIPE_KEY)) }
    }
    var loaded by remember { mutableStateOf<List<EditorRecipe>?>(null) }
    var label by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var importedJson by rememberSaveable { mutableStateOf<String?>(null) }
    val imported = remember(importedJson) {
        importedJson?.toByteArray(Charsets.UTF_8)?.let(::decodePortableEditorRecipe)
            ?.let { it as? RecipeImportResult.Accepted }?.recipe
    }
    val recipes = loaded ?: initial
    val documentHost = LocalRayaDocumentPicker.current
    // Pending picker work lives in the broker above the lock gate; busy
    // follows it so expiry/interruption can never leave the sheet stuck.
    val busy = saving || documentHost?.hasPendingOrReturned("editor-recipe") == true
    val listState = rememberLazyListState()
    LaunchedEffect(problem, notice) {
        // Report the result where the user can see it even from a long recipe list.
        if (problem != null || notice != null) listState.scrollToItem(0)
    }

    fun clearForm() {
        editing = false
        importedJson = null
        label = ""
        problem = null
    }

    fun save(values: List<EditorRecipe>) {
        if (busy) return
        saving = true
        problem = null
        notice = null
        scope.launch {
            val written = try {
                withContext(Dispatchers.IO) {
                    preferences.edit().putString(RECIPE_KEY, encodeEditorRecipes(values)).commit()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                saving = false
            }
            if (written) { loaded = values; clearForm() }
            else problem = t("Couldn’t save recipes", "Resep gagal disimpan")
        }
    }

    // Export payload rides the broker draft slot (owner + token) above the
    // lock gate; import/export results are consumed only under auth.
    RayaPickerResultEffect("editor-recipe") { returned ->
        val host = documentHost ?: return@RayaPickerResultEffect
        when (returned.request.kind) {
            RayaDocumentKind.Json -> {
                val payload = host.takeDraft<String>("editor-recipe", returned.request.token)
                val uri = returned.uri
                if (uri != null && payload == null) {
                    problem = t("Recipe data is no longer available, so nothing was written. The chosen file may be empty; export again.",
                        "Data resep sudah tidak tersedia, jadi tidak ada yang ditulis. Berkas pilihan mungkin kosong; ekspor kembali.")
                } else if (uri != null && payload != null) {
                    saving = true
                    problem = null
                    notice = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                context.contentResolver.openOutputStream(uri, "wt")?.buffered()?.use {
                                    it.write(payload.toByteArray(Charsets.UTF_8))
                                } ?: error("Cannot open recipe")
                            }
                            notice = t("Recipe exported. You can share the file from Files.", "Resep diekspor. Bagikan file melalui aplikasi File.")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            problem = t("Couldn’t export the recipe. Try another folder.", "Resep gagal diekspor. Coba folder lain.")
                        } finally {
                            saving = false
                        }
                    }
                }
            }
            RayaDocumentKind.Open -> {
                val uri = returned.uri
                if (uri != null) {
                    saving = true
                    problem = null
                    notice = null
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(uri)?.buffered()?.use(::readPortableEditorRecipe)
                                    ?: error("Cannot open recipe")
                            }
                            when (result) {
                                is RecipeImportResult.Accepted -> {
                                    // Keep the accepted color-only recipe through rotation until explicitly saved or applied.
                                    val payload = encodePortableEditorRecipe(result.recipe)
                                        ?: error("Cannot preserve recipe")
                                    importedJson = payload.toString(Charsets.UTF_8)
                                    editing = false
                                    label = result.recipe.name
                                }
                                is RecipeImportResult.Rejected -> problem = when (result.reason) {
                                    RecipeImportFailure.Invalid -> t("This is not a valid Raya recipe.", "Ini bukan file resep Raya yang valid.")
                                    RecipeImportFailure.TooLarge -> t("Recipe file is too large.", "File resep terlalu besar.")
                                    RecipeImportFailure.UnavailableLook -> t("This recipe uses a look that is not portable on this device.", "Resep memakai look yang tidak tersedia di perangkat ini.")
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            problem = t("Couldn’t read the recipe file.", "File resep gagal dibaca.")
                        } finally {
                            saving = false
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    fun requestExport(recipe: EditorRecipe) {
        val payload = encodePortableEditorRecipe(recipe)
        notice = null
        if (payload == null) {
            problem = t("This look uses an imported LUT. Choose a built-in look or no LUT to export.",
                "Gaya ini memakai LUT impor. Pilih gaya bawaan atau tanpa LUT untuk menyimpan resep.")
            return
        }
        problem = null
        val launched = documentHost?.launchWithDraft(
            "editor-recipe", RayaDocumentKind.Json,
            name = portableRecipeFileName(recipe.name),
            draftPayload = payload.toString(Charsets.UTF_8),
        ) == true
        if (!launched) problem = t("The file picker is unavailable.", "Pemilih file tidak tersedia.")
    }

    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetGesturesEnabled = !busy,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(t("My recipes", "Resepku"), style = MaterialTheme.typography.titleLarge)
                Text(t("Keep a color look or move it to another device. Original photos stay private.",
                    "Simpan look warna atau pindahkan ke perangkat lain. Foto asli tetap privat."),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            problem?.let { message -> item { Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) } }
            notice?.let { message -> item { Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (recipes == null) {
                item { Text(t("Recipes aren’t available yet.", "Resep belum bisa dibuka.")) }
            } else {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            clearForm()
                            editing = true
                            notice = null
                        }, modifier = Modifier.weight(1f), enabled = !busy && recipes.size < EDITOR_RECIPE_LIMIT) {
                            Text(t("Save look", "Simpan look"))
                        }
                        OutlinedButton(onClick = {
                            clearForm()
                            notice = null
                            // Some Android document providers may use an unspecified type for JSON files.
                            val launched = documentHost?.launch(
                                "editor-recipe", RayaDocumentKind.Open, mimeTypes = arrayOf("*/*"),
                            ) == true
                            if (!launched) problem = t("The file picker is unavailable.", "Pemilih file tidak tersedia.")
                        }, modifier = Modifier.weight(1f), enabled = !busy) { Text(t("Import file", "Impor file")) }
                    }
                    if (recipes.size >= EDITOR_RECIPE_LIMIT) {
                        Text(t("Recipe library full. You can still try an imported look without saving.",
                            "Penyimpanan resep penuh. Look impor tetap bisa dicoba tanpa disimpan."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (editing || imported != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (imported != null) t("Imported recipe", "Resep impor") else t("Save current look", "Simpan look ini"),
                                style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(label, { label = it.take(40); problem = null },
                                Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                                label = { Text(t("Recipe name", "Nama resep")) })
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = recipeName(label) != null && !busy && recipes.size < EDITOR_RECIPE_LIMIT,
                                    onClick = {
                                        val name = recipeName(label) ?: return@Button
                                        if (recipes.any { it.name.equals(name, ignoreCase = true) }) {
                                            problem = t("This name is already used. Choose another.", "Nama ini sudah dipakai. Pilih nama lain.")
                                        } else {
                                            val look = imported?.adjustments ?: current.copy(timestamp = false, timestampText = null)
                                            save(listOf(EditorRecipe(name, look)) + recipes)
                                        }
                                    }, modifier = Modifier.weight(1f)) { Text(t("Save recipe", "Simpan resep")) }
                                if (imported != null) {
                                    OutlinedButton(onClick = { onApply(imported.adjustments); onDismiss() },
                                        enabled = !busy, modifier = Modifier.weight(1f)) { Text(t("Try on photo", "Coba di foto")) }
                                }
                            }
                            TextButton(onClick = ::clearForm, enabled = !busy) { Text(t("Cancel", "Batal")) }
                        }
                    }
                    item { HorizontalDivider() }
                }
                if (recipes.isEmpty()) item {
                    Text(t("No saved recipes yet.", "Belum ada resep tersimpan."), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
                }
                items(recipes, key = { it.name }) { recipe ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onApply(recipe.adjustments); onDismiss() },
                            modifier = Modifier.weight(1f), enabled = !busy) {
                            Text(recipe.name, modifier = Modifier.fillMaxWidth(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { requestExport(recipe) }, enabled = !busy) {
                            RayaIcon(R.drawable.ic_raya_arrow_square_out_regular, t("Export recipe ${recipe.name}", "Ekspor resep ${recipe.name}"))
                        }
                        IconButton(onClick = { save(recipes.filterNot { it.name == recipe.name }) }, enabled = !busy) {
                            RayaIcon(R.drawable.ic_raya_trash_regular, t("Remove recipe ${recipe.name}", "Hapus resep ${recipe.name}"))
                        }
                    }
                }
            }
        }
    }
}
