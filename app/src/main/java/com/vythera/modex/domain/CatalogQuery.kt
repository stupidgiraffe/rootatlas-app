package com.vythera.modex.domain

import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SortOrder

/** Empty sets mean no restriction. */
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

/** A project plus the alternate entries that point to the same project. */
data class ModuleGroup(
    val primary: Module,
    val alternates: List<Module> = emptyList(),
) {
    val sourceCount: Int get() = 1 + alternates.size

    val best: Module
        get() = (alternates + primary).maxByOrNull { it.versionCode } ?: primary
}

private val searchWhitespace = Regex("\\s+")

fun List<Module>.applyQuery(query: CatalogQuery): List<Module> {
    val needles = query.text.trim().lowercase().split(searchWhitespace).filter { it.isNotBlank() }

    val filtered = filter { module ->
        if (query.kinds.isNotEmpty() && module.kind !in query.kinds) return@filter false
        if (query.sourceIds.isNotEmpty() && module.sourceId !in query.sourceIds) return@filter false
        if (query.verifiedOnly && !module.verified) return@filter false
        // Unenriched entries may discover a download later.
        if (query.downloadableOnly && !module.hasDownload && module.enriched) return@filter false
        if (needles.isEmpty()) return@filter true
        val title = module.displayName.lowercase()
        val provenance = "${module.sourceName} ${module.homepage.orEmpty()}".lowercase()
        needles.all { it in module.searchBlob || it in title || it in provenance }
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

/** Group only entries with the same repository. A module ID alone cannot identify a fork. */
fun List<Module>.collapseDuplicates(): List<ModuleGroup> =
    groupBy { module -> favoriteKey(module).let { if (it.startsWith("repo:")) it else "uid:${module.uid}" } }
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

fun List<Module>.countByKind(): Map<ModuleKind, Int> = groupingBy { it.kind }.eachCount()
