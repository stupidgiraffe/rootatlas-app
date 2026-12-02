@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vythera.modex.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SortOrder
import com.vythera.modex.domain.CatalogQuery
import com.vythera.modex.domain.ModuleGroup
import com.vythera.modex.domain.queryFavorites
import com.vythera.modex.ui.NavBarClearance
import com.vythera.modex.ui.components.EmptyState
import com.vythera.modex.ui.components.ModexSearchField
import com.vythera.modex.ui.components.ModuleRow
import com.vythera.modex.ui.components.QuietChip
import com.vythera.modex.ui.components.ScreenMargin
import com.vythera.modex.ui.components.TextAction
import com.vythera.modex.ui.state.ModexViewModel

/** Saved snapshots are searched directly, never joined against the active catalogue. */
@Composable
fun FavoritesScreen(viewModel: ModexViewModel, onOpenFavorite: (String) -> Unit) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val tracked by viewModel.trackedUids.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf(CatalogQuery()) }
    var sortOpen by remember { mutableStateOf(false) }
    val results = remember(favorites, query) { favorites.queryFavorites(query) }
    val sources = remember(favorites) {
        favorites.map { it.module }.distinctBy { it.sourceId }.sortedBy { it.sourceName }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importFavorites(uri)
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportFavorites(uri)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            "Favorites",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = ScreenMargin, vertical = 12.dp),
        )
        ModexSearchField(
            value = query.text,
            onValueChange = { query = query.copy(text = it) },
            onSubmit = {},
            modifier = Modifier.padding(horizontal = ScreenMargin),
        )
        LazyColumn(
            contentPadding = PaddingValues(bottom = NavBarClearance),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp)) {
                    TextAction("Import JSON", onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
                    Spacer(Modifier.weight(1f))
                    TextAction("Export JSON", onClick = { exporter.launch("rootatlas-favorites.json") })
                }
                Text(
                    "Saved copies, separate from Watch. Import adds saves; it does not replace them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = ScreenMargin),
                )
            }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = ScreenMargin)) {
                    item {
                        QuietChip("Curated", query.verifiedOnly, { query = query.copy(verifiedOnly = !query.verifiedOnly) })
                    }
                    items(ModuleKind.entries) { kind ->
                        QuietChip(kind.label, kind in query.kinds, {
                            query = query.copy(kinds = if (kind in query.kinds) query.kinds - kind else query.kinds + kind)
                        })
                    }
                }
            }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = ScreenMargin)) {
                    items(sources, key = { it.sourceId }) { source ->
                        QuietChip(source.sourceName.ifBlank { source.sourceId }, source.sourceId in query.sourceIds, {
                            query = query.copy(sourceIds = if (source.sourceId in query.sourceIds) query.sourceIds - source.sourceId else query.sourceIds + source.sourceId)
                        })
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = ScreenMargin)) {
                    Text("${results.size} of ${favorites.size}", Modifier.weight(1f))
                    if (query.isFiltered) TextAction("Clear", onClick = { query = CatalogQuery(sort = query.sort) })
                    Column {
                        TextAction(query.sort.label, onClick = { sortOpen = true })
                        DropdownMenu(sortOpen, onDismissRequest = { sortOpen = false }) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(text = { Text(order.label) }, onClick = {
                                    query = query.copy(sort = order)
                                    sortOpen = false
                                })
                            }
                        }
                    }
                }
            }
            if (results.isEmpty()) item {
                EmptyState(
                    icon = Icons.Rounded.BookmarkBorder,
                    title = if (favorites.isEmpty()) "No favorites yet" else "Nothing matches",
                    body = if (favorites.isEmpty()) "Save a module from Browse or its details. Saved copies remain available when sources are disabled." else "Try another search or clear the filters.",
                )
            }
            items(results, key = { it.key }) { favorite ->
                val module = favorite.module
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    ModuleRow(
                        group = ModuleGroup(module),
                        tracked = module.uid in tracked,
                        onOpen = { onOpenFavorite(favorite.key) },
                        onToggleTrack = { viewModel.toggleTracked(module) },
                        onDownload = { viewModel.installModule(module) },
                    )
                    Row {
                        TextAction("Unsave favorite", onClick = { viewModel.toggleFavorite(module) })
                        Spacer(Modifier.weight(1f))
                        TextAction(if (module.uid in tracked) "Stop watching" else "Watch for updates", onClick = { viewModel.toggleTracked(module) })
                    }
                }
            }
        }
    }
}
