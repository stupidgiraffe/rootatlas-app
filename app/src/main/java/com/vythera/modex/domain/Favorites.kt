package com.vythera.modex.domain

import com.vythera.modex.data.model.Module
import java.net.URI
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A saved copy, never a pointer into the disposable catalogue or the watch list. */
@Serializable
data class FavoriteSnapshot(val module: Module, val savedAt: Long) {
    val key: String get() = favoriteKey(module)
}

@Serializable
private data class FavoritesDocument(
    val format: String = "rootatlas-favorites",
    val version: Int = 1,
    val favorites: List<FavoriteSnapshot>,
)

/** Repository ownership is significant: forks must not collapse on moduleId. */
fun favoriteKey(module: Module): String {
    val repository = repositoryUrl(module.homepage)
    if (repository != null) return "repo:$repository"
    // Length-prefixing prevents ambiguous source/id pairs containing separators.
    return "module:${module.sourceId.length}:${module.sourceId}:${module.moduleId}"
}

private fun repositoryUrl(value: String?): String? {
    val uri = value?.trim()?.let { runCatching { URI(it) }.getOrNull() } ?: return null
    if (uri.scheme?.lowercase(Locale.ROOT) !in setOf("http", "https")) return null
    if (uri.userInfo != null || uri.port != -1) return null
    val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return null
    val segments = uri.path.orEmpty().trim('/').split('/').filter { it.isNotEmpty() }
    // Only known forge repository paths, not generic project homepages or org pages.
    val path = when (host) {
        "github.com", "codeberg.org", "bitbucket.org" -> segments.take(2).takeIf { it.size == 2 }
        "gitlab.com" -> segments.takeWhile { it != "-" }.takeIf { it.size >= 2 }
        else -> null
    } ?: return null
    if (host == "github.com" && path.first().lowercase(Locale.ROOT) in
        setOf("search", "topics", "collections", "orgs", "users", "settings", "marketplace")) return null
    val canonical = path.joinToString("/").replace(Regex("\\.git$", RegexOption.IGNORE_CASE), "")
    if (canonical.isBlank()) return null
    return "https://$host/" + if (host == "github.com") canonical.lowercase(Locale.ROOT) else canonical
}

/** Evaluated inside DataStore.edit; rapid taps cannot read stale UI state. */
fun List<FavoriteSnapshot>.toggleFavorite(module: Module, savedAt: Long): List<FavoriteSnapshot> {
    val key = favoriteKey(module)
    return if (any { it.key == key }) filterNot { it.key == key }
    else this + FavoriteSnapshot(module, savedAt)
}

/** Import is additive and idempotent. Existing local snapshots always win. */
fun List<FavoriteSnapshot>.mergeFavorites(incoming: List<FavoriteSnapshot>): List<FavoriteSnapshot> =
    (this + incoming).distinctBy { it.key }

/** Do NOT collapseDuplicates here: moduleId grouping loses saved forks/primary changes. */
fun List<FavoriteSnapshot>.queryFavorites(query: CatalogQuery): List<FavoriteSnapshot> {
    val byKey = associateBy { it.key }
    return map { it.module }.applyQuery(query).mapNotNull { byKey[favoriteKey(it)] }
}

object FavoritesJson {
    const val MAX_BYTES = 8 * 1024 * 1024
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(favorites: List<FavoriteSnapshot>): String {
        val raw = json.encodeToString(
            FavoritesDocument.serializer(), FavoritesDocument(favorites = favorites),
        )
        // Never persist a document that this same codec would refuse to read.
        decode(raw)
        return raw
    }

    /** Blank/missing storage is empty; malformed documents are errors, not destructive resets. */
    fun decode(raw: String?): List<FavoriteSnapshot> {
        if (raw == null) return emptyList()
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Favorites file is too large" }
        val document = json.decodeFromString(FavoritesDocument.serializer(), raw)
        require(document.format == "rootatlas-favorites" && document.version == 1) {
            "Unsupported favorites format"
        }
        require(document.favorites.size <= 10000) { "Too many favorites" }
        require(document.favorites.all {
            it.module.sourceId.isNotBlank() && it.module.moduleId.isNotBlank() &&
                it.module.uid.isNotBlank() && it.savedAt >= 0
        }) { "Invalid favorite snapshot" }
        return document.favorites.distinctBy { it.key }
    }
}
