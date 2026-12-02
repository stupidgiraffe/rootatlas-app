package com.vythera.modex.domain

import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SortOrder

/**
 * What the catalog screen is currently asking for.
 *
 * Empty sets mean "no restriction" rather than "nothing", which keeps the
 * default state trivially constructible and the filter logic free of
 * special-cased "all" sentinels.
 */
data class CatalogQuery(
    val text: String = "",
    val kinds: Set<ModuleKind> = emptySet(),
    val sourceIds: Set<String> = emptySet(),
    val verifiedOnly: Boolean = false,
    val downloadableOnly: Boolean = false,
    val sort: SortOrder = SortOrder.RECENT,
) {
    val isFiltered: Boolean
        get() = text.isNotBlank() || kinds.isNotEmpty() || sourceIds.isNotEmpty() ||
            verifiedOnly || downloadableOnly
}

/**
 * A module plus the other repos carrying the same thing.
 *
 * The same module genuinely appears in several repos, often at different
 * versions. Showing all of them turns a search for "adaway" into four
 * near-identical rows; hiding them loses the fact that another repo has a
 * newer build. So the list shows one row and names the alternatives on it.
 */
data class ModuleGroup(
    val primary: Module,
    val alternates: List<Module> = emptyList(),
) {
    val sourceCount: Int get() = 1 + alternates.size

    /** The newest build anywhere, which is what a version badge should show. */
    val best: Module
        get() = (alternates + primary).maxByOrNull { it.versionCode } ?: primary
}

fun List<Module>.applyQuery(query: CatalogQuery): List<Module> {
    val needles = query.text.trim().lowercase().split(' ').filter { it.isNotBlank() }

    val filtered = filter { module ->
        if (query.kinds.isNotEmpty() && module.kind !in query.kinds) return@filter false
        if (query.sourceIds.isNotEmpty() && module.sourceId !in query.sourceIds) return@filter false
        if (query.verifiedOnly && !module.verified) return@filter false
        // GitHub-sourced modules resolve their download lazily, so "has a
        // download" has to include them or the filter would hide the entire
        // long tail rather than the handful that genuinely have no release.
        if (query.downloadableOnly && !module.hasDownload && module.enriched) return@filter false
        // Every term must match somewhere, so "ad block" narrows rather than widens.
        needles.all { it in module.searchBlob }
    }

    return when (query.sort) {
        SortOrder.RECENT -> filtered.sortedWith(
            compareByDescending<Module> { it.updatedAt }.thenBy { it.displayName.lowercase() },
        )
        SortOrder.POPULAR -> filtered.sortedWith(
            compareByDescending<Module> { it.stars }.thenByDescending { it.updatedAt },
        )
        SortOrder.NAME -> filtered.sortedBy { it.displayName.lowercase() }
        SortOrder.AUTHOR -> filtered.sortedWith(
            compareBy<Module> { it.author.lowercase() }.thenBy { it.displayName.lowercase() },
        )
    }
}

/**
 * Collapses the same module appearing in several repos into one row.
 *
 * The kept entry is the one a user would rather land on: curated over
 * uncurated, then newer, then better documented. Note this groups on
 * [Module.moduleId] and not on name — two modules can share a display name
 * while being entirely different things, and merging those would be a lie.
 */
fun List<Module>.collapseDuplicates(): List<ModuleGroup> =
    groupBy { it.moduleId.lowercase() }
        .map { (_, entries) ->
            if (entries.size == 1) {
                ModuleGroup(entries.first())
            } else {
                val ranked = entries.sortedWith(
                    compareByDescending<Module> { it.verified }
                        .thenByDescending { it.versionCode }
                        .thenByDescending { it.description.length }
                        .thenByDescending { it.stars },
                )
                ModuleGroup(ranked.first(), ranked.drop(1))
            }
        }

/** Counts per kind, for the filter chips. Computed over the unfiltered set. */
fun List<Module>.countByKind(): Map<ModuleKind, Int> =
    groupingBy { it.kind }.eachCount()
