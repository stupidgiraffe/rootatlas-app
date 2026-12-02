@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.vythera.modex.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SortOrder
import com.vythera.modex.domain.favoriteKey
import com.vythera.modex.domain.applyQuery
import com.vythera.modex.domain.collapseDuplicates
import com.vythera.modex.ui.NavBarClearance
import com.vythera.modex.ui.components.EdgeScrim
import com.vythera.modex.ui.components.EmptyState
import com.vythera.modex.ui.components.Eyebrow
import com.vythera.modex.ui.components.Hairline
import com.vythera.modex.ui.components.ModexSearchField
import com.vythera.modex.ui.components.ModuleRow
import com.vythera.modex.ui.components.QuietChip
import com.vythera.modex.ui.components.QuietLoaderBlock
import com.vythera.modex.ui.components.ScreenMargin
import com.vythera.modex.ui.components.TextAction
import com.vythera.modex.ui.components.ThinProgress
import com.vythera.modex.ui.components.accent
import com.vythera.modex.ui.components.compact
import com.vythera.modex.ui.state.ModexViewModel

/**
 * The catalogue, searched.
 *
 * Search runs over the in-memory list rather than a query language: the whole
 * catalogue is already resident, scanning ten thousand entries per keystroke is
 * nothing, and it means search behaves identically offline.
 *
 * The search field floats — it is pinned over the list rather than pushing it
 * down, so results pass behind the glass as you scroll. Everything else that
 * used to live in a fixed header (families, result count, sort) now scrolls with
 * the results, because a four-row control panel above a list is a wall you have
 * to read past before you can reach a single module.
 */
@Composable
fun BrowseScreen(
    viewModel: ModexViewModel,
    onOpenModule: (String) -> Unit,
    autoFocus: Boolean = false,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteKeys = remember(favorites) { favorites.map { it.key }.toSet() }
    val tracked by viewModel.trackedUids.collectAsStateWithLifecycle()
    val recents by viewModel.recentSearches.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }
    var sortOpen by remember { mutableStateOf(false) }

    LaunchedEffect(autoFocus) {
        if (autoFocus) runCatching { focusRequester.requestFocus() }
    }

    val kindCounts = remember(catalog.modules) {
        catalog.modules.groupingBy { it.kind }.eachCount()
    }
    val results = remember(catalog.modules, query) {
        catalog.modules.applyQuery(query).collapseDuplicates()
    }

    // The list starts below the floating field. Measured from the inset rather
    // than hard-coded so the first row is never hidden under a tall status bar.
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val headerHeight = statusBar + 56.dp + 24.dp

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = headerHeight, bottom = NavBarClearance),
        ) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ScreenMargin - 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        QuietChip(
                            label = "Curated",
                            selected = query.verifiedOnly,
                            onClick = { viewModel.setVerifiedOnly(!query.verifiedOnly) },
                        )
                    }
                    items(ModuleKind.entries.filter { (kindCounts[it] ?: 0) > 0 }) { kind ->
                        QuietChip(
                            label = kind.label,
                            selected = kind in query.kinds,
                            onClick = { viewModel.toggleKind(kind) },
                            accent = kind.accent(),
                            count = kindCounts[kind],
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .padding(horizontal = ScreenMargin)
                        .padding(top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Eyebrow(
                        "${results.size.compact()} of ${catalog.modules.size.compact()}",
                        modifier = Modifier.weight(1f),
                    )
                    if (query.isFiltered) {
                        TextAction(
                            "Clear",
                            onClick = viewModel::clearFilters,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box {
                        TextAction(
                            query.sort.label,
                            onClick = { sortOpen = true },
                            icon = Icons.Rounded.ExpandMore,
                        )
                        DropdownMenu(
                            expanded = sortOpen,
                            onDismissRequest = { sortOpen = false },
                        ) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    onClick = {
                                        viewModel.setSort(order)
                                        sortOpen = false
                                    },
                                )
                            }
                        }
                    }
                }
                if (catalog.syncing) {
                    ThinProgress(
                        catalog.progress,
                        modifier = Modifier.padding(horizontal = ScreenMargin),
                    )
                }
                Hairline(Modifier.padding(horizontal = ScreenMargin))
            }

            when {
                // Recent searches only while the field is empty; once someone is
                // typing, results are more useful than history.
                query.text.isBlank() && !query.isFiltered && recents.isNotEmpty() &&
                    results.isEmpty() -> {
                    item {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = ScreenMargin)
                                .padding(top = 22.dp, bottom = 4.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Eyebrow("Recent searches", modifier = Modifier.weight(1f))
                            TextAction(
                                "Clear",
                                onClick = viewModel::clearRecentSearches,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(recents) { term ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setQuery(term) }
                                .padding(horizontal = ScreenMargin, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                null,
                                Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(term, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                results.isEmpty() && catalog.syncing -> item {
                    Spacer(Modifier.height(72.dp))
                    QuietLoaderBlock("Building the catalogue")
                }

                results.isEmpty() -> item {
                    EmptyState(
                        icon = Icons.Rounded.SearchOff,
                        title = if (query.isFiltered) "Nothing matches" else "Catalogue is empty",
                        body = if (query.isFiltered) {
                            "Try a different search, or clear the filters."
                        } else {
                            "Pull the catalogue in from Settings › Sources, then search here."
                        },
                        action = {
                            if (query.isFiltered) {
                                TextAction("Clear filters", onClick = viewModel::clearFilters)
                            } else {
                                TextAction("Refresh", onClick = viewModel::sync)
                            }
                        },
                    )
                }

                else -> items(results, key = { it.primary.uid }) { group ->
                    Column {
                        ModuleRow(
                            group = group,
                            tracked = group.primary.uid in tracked,
                            onOpen = { onOpenModule(group.primary.uid) },
                            onToggleTrack = { viewModel.toggleTracked(group.primary) },
                            onDownload = { viewModel.installModule(group.primary) },
                            modifier = Modifier.padding(horizontal = ScreenMargin),
                        )
                        Row(Modifier.padding(horizontal = ScreenMargin, vertical = 6.dp)) {
                            TextAction(
                                if (favoriteKey(group.primary) in favoriteKeys) "Unsave favorite" else "Save favorite",
                                onClick = { viewModel.toggleFavorite(group.primary) },
                            )
                            Spacer(Modifier.weight(1f))
                            TextAction(
                                if (group.primary.uid in tracked) "Stop watching" else "Watch for updates",
                                onClick = { viewModel.toggleTracked(group.primary) },
                            )
                        }
                    }
                }
            }
        }

        // Drawn last so it sits above the list, which is what lets it blur.
        // The scrim goes under it: without one, rows slide out from behind the
        // field and straight through the status bar.
        EdgeScrim(height = headerHeight, fromTop = true)

        Column(
            Modifier
                .statusBarsPadding()
                .padding(horizontal = ScreenMargin)
                .padding(top = 8.dp),
        ) {
            ModexSearchField(
                value = query.text,
                onValueChange = viewModel::setQuery,
                onSubmit = viewModel::rememberSearch,
                focusRequester = focusRequester,
            )
        }
    }
}
