package com.limaraya.raya.feature.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.searchMedia
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.SelectionBar
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
import com.limaraya.raya.ui.components.trashRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    vm: RayaViewModel,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val context = LocalContext.current
    val items by vm.items.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val selected by vm.selected.collectAsState()
    var query by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf("")
    }
    var shareItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    // Pencarian fuzzy 4.808 item tidak lagi di main thread per
    // keystroke: debounce singkat + Dispatchers.Default, hasil lama
    // tetap tampil sampai hasil baru siap.
    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    val archived = prefs.archived
    val hiddenBuckets = prefs.hiddenBuckets
    val hideHidden = prefs.settings.hideHiddenFromSearch
    val fuzzy = prefs.settings.fuzzySearch
    LaunchedEffect(items, query, archived, hiddenBuckets, hideHidden, fuzzy) {
        if (query.isBlank()) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(120)
        results = withContext(Dispatchers.Default) {
            val pool = items.filter { item ->
                item.key !in archived &&
                    (!hideHidden || item.bucketId !in hiddenBuckets)
            }
            searchMedia(pool, query, fuzzy = fuzzy)
        }
    }
    val selectedInResults = remember(results, selected) {
        results.filter { it.key in selected }
    }
    val launchRequest = rememberMediaRequestLauncher { ok ->
        if (ok) {
            vm.clearSelection()
            vm.reload()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Cari",
            Modifier.padding(start = 18.dp, top = 14.dp, bottom = 10.dp),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Coba: video minggu lalu, >50mb, screenshot kemarin") },
            leadingIcon = {
                RayaIcon(R.drawable.ic_search, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        RayaIcon(R.drawable.ic_close, contentDescription = "Bersihkan")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (query.isNotBlank()) vm.addSearchHistory(query.trim())
                },
            ),
        )
        Spacer(Modifier.size(10.dp))

        Box(Modifier.weight(1f)) {
            when {
                query.isBlank() -> Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                ) {
                    if (prefs.searchHistory.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RayaIcon(
                                R.drawable.ic_history,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                "Terakhir dicari",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = vm::clearSearchHistory) {
                                Text("Hapus")
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            prefs.searchHistory.forEach { past ->
                                AssistChip(
                                    onClick = { query = past },
                                    label = { Text(past) },
                                )
                            }
                        }
                        Spacer(Modifier.size(22.dp))
                    }
                    Text(
                        "Pencarian pintar lokal",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "Gabungkan jenis, waktu, dan ukuran: \"video minggu lalu\", " +
                            "\"screenshot kemarin\", \"foto >50mb\", \"2024\". " +
                            "Nama file dan album dicari fuzzy. Semua di perangkat, " +
                            "tanpa AI cloud.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "video minggu lalu",
                            "screenshot kemarin",
                            ">50mb",
                            "foto bulan ini",
                        ).forEach { example ->
                            AssistChip(
                                onClick = { query = example },
                                label = { Text(example) },
                            )
                        }
                    }
                }
                else -> {
                    Column(Modifier.fillMaxSize()) {
                        Text(
                            "${results.size} hasil",
                            Modifier.padding(start = 18.dp, bottom = 6.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(Modifier.weight(1f)) {
                            MediaGrid(
                                items = results,
                                columns = prefs.columns,
                                grouped = false,
                                onColumnsChange = vm::setColumns,
                                favorites = prefs.favorites,
                    settings = prefs.settings,
                                selected = selected,
                                selectionMode = selected.isNotEmpty(),
                                onOpen = { item ->
                                    vm.addSearchHistory(query)
                                    onOpenViewer(results, item)
                                },
                                onToggleSelect = vm::toggleSelect,
                                onStartSelection = vm::startSelection,
                                onDragSelect = { anchor, current, isStart ->
                                    vm.dragSelect(results, anchor, current, isStart)
                                },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                contentPadding = PaddingValues(
                                    start = 2.dp, end = 2.dp, top = 2.dp, bottom = 110.dp,
                                ),
                                emptyContent = {
                                    EmptyState(
                                        title = "Tidak ada hasil",
                                        message = "Tidak ada media yang cocok " +
                                            "dengan \"$query\".",
                                    )
                                },
                            )
                            if (selectedInResults.isNotEmpty()) {
                                SelectionBar(
                                    count = selectedInResults.size,
                                    onClose = vm::clearSelection,
                                    onSelectAll = { vm.selectAll(results) },
                                    onShare = {
                                        if (selectedInResults.isNotEmpty()) {
                                            shareItems = selectedInResults
                                        }
                                    },
                                    onFavorite = {
                                        vm.setFavoritesFor(
                                            selectedInResults, favorite = true,
                                        )
                                        vm.clearSelection()
                                    },
                                    onTrash = {
                                        if (selectedInResults.isNotEmpty()) {
                                            launchRequest(
                                                trashRequest(
                                                    context, selectedInResults,
                                                    trash = true,
                                                ),
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    shareItems?.let { chosen ->
        ShareSheet(
            items = chosen,
            defaultMode = prefs.shareMode,
            settings = prefs.settings,
            onDismiss = { shareItems = null },
            onShared = { vm.clearSelection() },
        )
    }
}
