@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.domain.collapseDuplicates
import com.vythera.modex.ui.NavBarClearance
import com.vythera.modex.ui.components.CompactModuleRow
import com.vythera.modex.ui.components.Eyebrow
import com.vythera.modex.ui.components.Hairline
import com.vythera.modex.ui.components.Masthead
import com.vythera.modex.ui.components.QuietChip
import com.vythera.modex.ui.components.ScreenMargin
import com.vythera.modex.ui.components.SearchEntryButton
import com.vythera.modex.ui.components.SectionHeading
import com.vythera.modex.ui.components.StatusBarScrim
import com.vythera.modex.ui.components.TextAction
import com.vythera.modex.ui.components.ThinProgress
import com.vythera.modex.ui.components.accent
import com.vythera.modex.ui.components.compact
import com.vythera.modex.ui.components.relativeAge
import com.vythera.modex.ui.state.ModexViewModel
import com.vythera.modex.ui.theme.PillShape

/**
 * The landing screen, as a front page.
 *
 * The horizontal card shelves are gone. Two rails of 160dp tiles let you see ten
 * modules and read none of them: at that width the name truncates, the version
 * does not fit and the whole rail exists to be swiped past. The same content as
 * a short ruled list shows six modules you can actually read, in a column that
 * lines up with everything else on the screen — and the section is finite, with
 * the rest one tap away in Browse, rather than an infinite sideways scroll.
 */
@Composable
fun HomeScreen(
    viewModel: ModexViewModel,
    onOpenModule: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenUpdates: () -> Unit,
    onBrowseKind: (ModuleKind) -> Unit,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val updates by viewModel.updates.collectAsStateWithLifecycle()

    val modules = catalog.modules
    val pendingUpdates = updates.count { !it.dismissed }

    val popular = remember(modules) {
        modules.asSequence()
            .filter { it.stars > 0 }
            .sortedByDescending { it.stars }
            .take(40)
            .toList()
            .collapseDuplicates()
            .take(6)
            .map { it.primary }
    }
    val recent = remember(modules) {
        modules.asSequence()
            .filter { it.updatedAt > 0 }
            .sortedByDescending { it.updatedAt }
            .take(30)
            .toList()
            .collapseDuplicates()
            .take(6)
            .map { it.primary }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(bottom = NavBarClearance)) {
            item {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = ScreenMargin)
                        .padding(top = 28.dp),
                ) {
                    Masthead(
                        title = "Modex",
                        eyebrow = "Modules. Rooted. Better.",
                        action = {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh catalogue",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(PillShape)
                                    .clickable(enabled = !catalog.syncing) { viewModel.sync() }
                                    .padding(10.dp),
                            )
                        },
                    )
                    Spacer(Modifier.height(24.dp))
                    SearchEntryButton(onClick = onOpenSearch)
                    Spacer(Modifier.height(28.dp))
                }
            }

            item {
                CatalogStatus(
                    total = modules.size,
                    syncing = catalog.syncing,
                    progress = catalog.progress,
                    crawlProgress = catalog.crawlProgress,
                    crawlIncomplete = catalog.crawlIncomplete,
                    error = catalog.lastError,
                    modifier = Modifier.padding(horizontal = ScreenMargin),
                )
            }

            if (pendingUpdates > 0) {
                item {
                    UpdateNudge(
                        count = pendingUpdates,
                        onOpen = onOpenUpdates,
                        modifier = Modifier.padding(horizontal = ScreenMargin),
                    )
                }
            }

            item {
                Spacer(Modifier.height(28.dp))
                KindRow(
                    counts = remember(modules) { modules.groupingBy { it.kind }.eachCount() },
                    onPick = onBrowseKind,
                )
            }

            if (popular.isNotEmpty()) {
                shelf("Most starred", popular, onOpenModule, onOpenSearch)
            }
            if (recent.isNotEmpty()) {
                shelf("Just updated", recent, onOpenModule, onOpenSearch)
            }
        }
        StatusBarScrim()
    }
}

/**
 * One line that answers "is my catalogue any good right now".
 *
 * The number is set at display size because it is the only figure on the screen
 * worth being large; the state underneath it is a sentence rather than a
 * progress widget, except while a sync is genuinely running.
 */
@Composable
private fun CatalogStatus(
    total: Int,
    syncing: Boolean,
    progress: Float,
    crawlProgress: Float,
    crawlIncomplete: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                total.compact(),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(12.dp))
            Eyebrow(
                "modules indexed",
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        when {
            error != null -> Text(
                error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )

            syncing -> {
                ThinProgress(progress)
                Spacer(Modifier.height(10.dp))
                Eyebrow("Scraping sources", color = MaterialTheme.colorScheme.primary)
            }

            crawlIncomplete -> Text(
                "GitHub crawl ${(crawlProgress * 100).toInt()}% complete — refresh again to " +
                    "pull in more. Rate limits mean it arrives over several syncs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> Text(
                "Every source is fully indexed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The one place on Home the accent is allowed to carry a whole row.
 *
 * It replaces a filled primaryContainer card. On a calm page a block of colour
 * is a shout, and this needs to be a raised voice at most — the rule above it
 * and the accent text do the work.
 */
@Composable
private fun UpdateNudge(count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Spacer(Modifier.height(28.dp))
        Hairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (count == 1) "1 module has an update" else "$count modules have updates",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "Review and install",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                null,
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Hairline()
    }
}

/** Family picker. One line, four words, straight into a filtered Browse. */
@Composable
private fun KindRow(counts: Map<ModuleKind, Int>, onPick: (ModuleKind) -> Unit) {
    val present = ModuleKind.entries.filter { (counts[it] ?: 0) > 0 }
    if (present.isEmpty()) return

    Column {
        SectionHeading(
            "Browse by family",
            modifier = Modifier.padding(horizontal = ScreenMargin),
        )
        Spacer(Modifier.height(4.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = ScreenMargin - 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(present) { kind ->
                QuietChip(
                    label = kind.label,
                    selected = false,
                    onClick = { onPick(kind) },
                    accent = kind.accent(),
                    count = counts[kind],
                )
            }
        }
    }
}

/**
 * A finite, readable section of the catalogue.
 *
 * Six rows and a way to see the rest, rather than a rail. Written as a
 * LazyListScope extension so the rows are real list items — nesting a column of
 * six rows inside a single item would compose all of them whether or not they
 * are on screen.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.shelf(
    title: String,
    modules: List<Module>,
    onOpen: (String) -> Unit,
    onSeeAll: () -> Unit,
) {
    item {
        Column {
            Spacer(Modifier.height(32.dp))
            SectionHeading(
                title,
                modifier = Modifier.padding(horizontal = ScreenMargin),
                action = { TextAction("See all", onSeeAll) },
            )
            Spacer(Modifier.height(4.dp))
            Hairline(Modifier.padding(horizontal = ScreenMargin))
        }
    }
    items(modules, key = { title + it.uid }) { module ->
        CompactModuleRow(
            name = module.displayName,
            // No version and no source here. Both truncated the line to "1y…"
            // on a long version string, and a source name clipped to "GitHub ·
            // …" in a 72dp column was noise rather than information — the detail
            // screen carries them in full.
            meta = listOfNotNull(
                module.kind.label,
                module.stars.takeIf { it > 0 }?.let { "★ ${it.compact()}" },
                relativeAge(module.updatedAt),
            ).joinToString(" · "),
            moduleId = module.moduleId,
            kind = module.kind,
            onOpen = { onOpen(module.uid) },
            modifier = Modifier.padding(horizontal = ScreenMargin),
        )
    }
}
