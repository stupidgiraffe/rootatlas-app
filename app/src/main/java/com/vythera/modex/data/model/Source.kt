package com.vythera.modex.data.model

import kotlinx.serialization.Serializable

/**
 * How a repository's index is laid out.
 *
 * Each value maps to one parser. Adding a repo that speaks an existing dialect
 * is a data change; adding a new dialect is the only thing that needs code.
 */
@Serializable
enum class SourceFormat(val label: String) {
    /** Magisk Modules Alt Repo: a thin index that points at per-module module.prop. */
    MAGISK_ALT_REPO("Alt Repo"),

    /** MMRL / Googlers Repo: one fat JSON carrying full metadata and version history. */
    MMRL("MMRL"),

    /** The official LSPosed module repository index. */
    LSPOSED("LSPosed"),

    /** GitHub repository search — the long tail nobody has curated. */
    GITHUB_SEARCH("GitHub search"),

    /**
     * Every repository in a GitHub organisation.
     *
     * Whole orgs exist purely to hold modules — Xposed-Modules-Repo and the
     * original Magisk-Modules-Repo between them are a couple of thousand. Org
     * listing is also far cheaper than search: no 1000-result ceiling, and it
     * draws on the 60/hour core limit rather than search's 10/minute.
     */
    GITHUB_ORG("GitHub org"),
}

/**
 * Where a resumable crawl got to.
 *
 * GitHub's limits make a full sweep impossible inside one sync, so the big
 * sources crawl a slice per run and pick up where they stopped. Without this
 * every sync would re-fetch page 1 forever and the catalog would never grow
 * past the first few hundred.
 */
@Serializable
data class CrawlCursor(
    /** Index into the source's shard list; ignored by sources without shards. */
    val shard: Int = 0,
    val page: Int = 1,
    val complete: Boolean = false,
    /** Modules seen across every run so far, for reporting progress. */
    val collected: Int = 0,
    /** Epoch millis before which the next request would just be rate-limited. */
    val blockedUntil: Long = 0L,
) {
    val started: Boolean get() = shard > 0 || page > 1 || complete
}

/**
 * One source's contribution to a sync.
 *
 * [incremental] sources hand back only what this run fetched; the repository
 * merges it with what earlier runs found instead of replacing. Non-incremental
 * sources return their whole catalog every time, so replacing is correct.
 */
data class SourceFetch(
    val modules: List<Module>,
    val cursor: CrawlCursor? = null,
    val incremental: Boolean = false,
)

/**
 * A configured place to scrape from.
 *
 * Built-in sources ship with the app and cannot be deleted, only switched off.
 * Anything the user adds is an [SourceFormat.MMRL] URL, which is the closest
 * thing the ecosystem has to a standard index format.
 */
@Serializable
data class SourceDescriptor(
    val id: String,
    val name: String,
    val url: String,
    val format: SourceFormat,
    val blurb: String = "",
    val homepage: String? = null,
    val builtIn: Boolean = false,
    /**
     * Format-specific argument: a search expression, or an organisation name.
     * One parser then serves every source that speaks the same dialect.
     */
    val query: String = "",
    /**
     * The family this source only ever carries, if it only carries one. An
     * Xposed module org holds Xposed modules whatever an individual repo's
     * description happens to mention, and that beats any keyword guess.
     */
    val kindHint: String = "",
)

/** Outcome of scraping one source, kept per-source so one failure is legible. */
data class SourceSyncResult(
    val sourceId: String,
    val sourceName: String,
    val modules: List<Module>,
    val error: String? = null,
    val durationMs: Long = 0L,
    val cursor: CrawlCursor? = null,
    /** Whether [modules] is a slice to merge, or this source's whole catalog. */
    val incremental: Boolean = false,
) {
    val ok: Boolean get() = error == null
}

/** Persisted sync bookkeeping, shown on the Sources screen. */
@Serializable
data class SourceStatus(
    val sourceId: String,
    val lastSyncAt: Long = 0L,
    val lastError: String? = null,
    val moduleCount: Int = 0,
    val lastDurationMs: Long = 0L,
)
