package com.limaraya.raya.feature.editor

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.EditAdjustments
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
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
        value = withContext(Dispatchers.IO) { decodeEditorRecipes(preferences.getString(RECIPE_KEY, null)) }
    }
    var loaded by remember { mutableStateOf<List<EditorRecipe>?>(null) }
    var label by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val recipes = loaded ?: initial

    fun save(values: List<EditorRecipe>) {
        if (saving) return
        saving = true
        scope.launch {
            val written = try {
                withContext(Dispatchers.IO) { preferences.edit().putString(RECIPE_KEY, encodeEditorRecipes(values)).commit() }
            } catch (_: IllegalStateException) {
                false
            } finally {
                saving = false
            }
            if (written) { loaded = values; editing = false; label = ""; problem = null }
            else problem = t("Couldn’t save recipes", "Resep gagal disimpan")
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetGesturesEnabled = !saving) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t("My recipes", "Resepku"), style = MaterialTheme.typography.titleLarge)
            if (recipes == null) {
                Text(t("Recipes aren’t available yet.", "Resep belum bisa dibuka."))
            } else {
                if (recipes.isEmpty()) Text(t("Save this look to use it on another photo.", "Simpan look ini untuk foto lain."),
                    style = MaterialTheme.typography.bodyMedium)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                    items(recipes, key = { it.name }) { recipe ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onApply(recipe.adjustments); onDismiss() }, modifier = Modifier.weight(1f), enabled = !saving) {
                                Text(recipe.name, modifier = Modifier.fillMaxWidth())
                            }
                            IconButton(onClick = { save(recipes.filterNot { it.name == recipe.name }) }, enabled = !saving) {
                                RayaIcon(R.drawable.ic_raya_trash_regular, t("Remove recipe ${recipe.name}", "Hapus resep ${recipe.name}"))
                            }
                        }
                    }
                }
                if (!editing) Button(onClick = { editing = true }, enabled = !saving && recipes.size < EDITOR_RECIPE_LIMIT) {
                    Text(t("Save current look", "Simpan look ini"))
                } else {
                    OutlinedTextField(label, { label = it.take(40); problem = null },
                        Modifier.fillMaxWidth(), enabled = !saving, singleLine = true,
                        label = { Text(t("Recipe name", "Nama resep")) })
                    Button(enabled = recipeName(label) != null && !saving, onClick = {
                        val name = recipeName(label) ?: return@Button
                        if (recipes.any { it.name.equals(name, ignoreCase = true) }) {
                            problem = t("This name is already used", "Nama ini sudah dipakai")
                        } else save(listOf(EditorRecipe(name, current.copy(timestamp = false, timestampText = null))) + recipes)
                    }) { Text(t("Save recipe", "Simpan resep")) }
                }
                problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
