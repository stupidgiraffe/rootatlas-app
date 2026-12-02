package com.vythera.modex.data.repo

import android.util.Log
import com.vythera.modex.core.net.Http
import com.vythera.modex.data.local.CatalogCache
import com.vythera.modex.data.local.CatalogSnapshot
import com.vythera.modex.data.local.ModexStore
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFormat
import com.vythera.modex.data.model.SourceStatus
import com.vythera.modex.data.model.SourceSyncResult
import com.vythera.modex.data.source.BuiltInSources
import com.vythera.modex.data.source.GitHubRepos
import com.vythera.modex.data.source.ModuleSource
import com.vythera.modex.data.source.SourceEnv
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CatalogState(
    val modules: List<Module> = emptyList(),
    val statuses: Map<String, SourceStatus> = emptyMap(),
    val cursors: Map<String, CrawlCursor> = emptyMap(),
    val syncing: Boolean = false,
    val progress: Float = 0f,
    val lastSyncAt: Long = 0L,
    /** False until the disk cache has been read, so the UI can hold its splash. */
    val loaded: Boolean = false,
    val lastError: String? = null,
) {
    /** True while any resumable source still has ground to cover. */
    val crawlIncomplete: Boolean
        get() = cursors.any { (id, cursor) -> BuiltInSources.isIncremental(id) && !cursor.complete }

    val crawlProgress: Float
        get() {
            val incremental = BuiltInSources.all.filter { BuiltInSources.isIncremental(it.id) }
            if (incremental.isEmpty()) return 1f
            val done = incremental.count { cursors[it.id]?.complete == true }
            return done.toFloat() / incremental.size
        }
}

/**
 * Owns the module catalog: scraping it, caching it, and serving it.
 *
 * Two properties matter more than anything else here.
 *
 * **Failure isolation.** Sources are scraped concurrently but independently —
 * one repo being down, rate-limited or newly incompatible costs exactly that
 * repo. Half of them are community-run and something is always broken.
 *
 * **Accumulation.** The GitHub sources cannot finish inside one sync, so they
 * return only what a run managed to reach and are merged into what earlier runs
 * found. Replacing instead of merging would cap the catalog at whatever a
 * single rate-limited run could fetch.
 */
class CatalogRepository(
    private val http: Http,
    private val cache: CatalogCache,
    private val store: ModexStore,
) {
    private val _state = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    /** Guards against a pull-to-refresh landing on top of a scheduled sync. */
    private val syncLock = Mutex()

    suspend fun loadFromCache() {
        val snapshot = cache.load()
        _state.value = _state.value.copy(
            modules = snapshot.modules,
            statuses = snapshot.statuses.associateBy { it.sourceId },
            cursors = store.crawlCursors.first(),
            lastSyncAt = snapshot.savedAt,
            loaded = true,
        )
    }

    /** The sources currently switched on, built-in and user-added together. */
    suspend fun activeSources(): List<SourceDescriptor> {
        val enabled = store.enabledSourceIds.first()
        val custom = store.customSources.first()
        return (BuiltInSources.all + custom).filter { it.id in enabled }
    }

    suspend fun sync(): List<SourceSyncResult> = syncLock.withLock {
        val descriptors = activeSources()
        if (descriptors.isEmpty()) {
            _state.value = _state.value.copy(syncing = false, lastError = "No sources enabled")
            return emptyList()
        }

        val token = store.githubToken.first().takeIf { it.isNotBlank() }
        // One budget per sync, shared by every source, because GitHub counts
        // requests per account. Twelve sources with private budgets would fire
        // ten times the allowance and mostly collect 403s.
        val env = SourceEnv(token)
        val cursors = store.crawlCursors.first()
        _state.value = _state.value.copy(syncing = true, progress = 0f, lastError = null)

        // Each source owns one slot; overall progress is their mean, so a stuck
        // source visibly stalls the bar instead of the bar lying at 99%.
        val slots = FloatArray(descriptors.size)
        fun publishProgress() {
            _state.value = _state.value.copy(progress = slots.average().toFloat())
        }

        val results = coroutineScope {
            descriptors.mapIndexed { index, descriptor ->
                async {
                    val started = System.currentTimeMillis()
                    try {
                        val fetch = ModuleSource.of(descriptor, env)
                            .fetch(http, cursors[descriptor.id]) { fraction ->
                                slots[index] = fraction.coerceIn(0f, 1f)
                                publishProgress()
                            }
                        slots[index] = 1f
                        publishProgress()
                        SourceSyncResult(
                            sourceId = descriptor.id,
                            sourceName = descriptor.name,
                            modules = fetch.modules,
                            durationMs = System.currentTimeMillis() - started,
                            cursor = fetch.cursor,
                            incremental = fetch.incremental,
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "source ${descriptor.id} failed", e)
                        slots[index] = 1f
                        publishProgress()
                        SourceSyncResult(
                            sourceId = descriptor.id,
                            sourceName = descriptor.name,
                            modules = emptyList(),
                            error = e.message ?: e::class.simpleName ?: "Unknown error",
                            durationMs = System.currentTimeMillis() - started,
                        )
                    }
                }
            }.awaitAll()
        }

        val now = System.currentTimeMillis()
        val previous = _state.value.modules
        val merged = merge(previous, results)

        results.forEach { result ->
            result.cursor?.let { store.putCrawlCursor(result.sourceId, it) }
        }

        val statuses = results.associate { result ->
            val kept = merged.count { it.sourceId == result.sourceId }
            result.sourceId to SourceStatus(
                sourceId = result.sourceId,
                lastSyncAt = if (result.ok) now else _state.value.statuses[result.sourceId]?.lastSyncAt ?: 0L,
                lastError = result.error,
                moduleCount = kept,
                lastDurationMs = result.durationMs,
            )
        }

        _state.value = _state.value.copy(
            modules = merged,
            statuses = statuses,
            cursors = store.crawlCursors.first(),
            syncing = false,
            progress = 1f,
            lastSyncAt = now,
            loaded = true,
            lastError = results.filterNot { it.ok }
                .takeIf { it.size == results.size }
                ?.let { "Every source failed — check your connection" },
        )

        cache.save(CatalogSnapshot(merged, statuses.values.toList(), now))
        store.setLastSyncAt(now)
        results
    }

    /**
     * Folds a sync's results into the catalog.
     *
     * Three cases, and getting any of them wrong loses modules:
     * - **Failed source** keeps everything it contributed last time. Dropping it
     *   would make a flaky network look like modules being deleted.
     * - **Incremental source** adds this run's findings to what it already had,
     *   newer entry winning on collision. This is what lets a rate-limited
     *   crawl accumulate across syncs instead of resetting.
     * - **Whole-catalog source** replaces its own entries outright, so modules
     *   genuinely removed upstream disappear.
     */
    private fun merge(previous: List<Module>, results: List<SourceSyncResult>): List<Module> {
        val bySource = previous.groupBy { it.sourceId }
        val out = LinkedHashMap<String, Module>()

        results.forEach { result ->
            val existing = bySource[result.sourceId].orEmpty()
            val contribution = when {
                !result.ok -> existing
                result.incremental -> {
                    val map = LinkedHashMap<String, Module>()
                    existing.forEach { map[it.uid] = it }
                    // The fresh copy wins: it has newer stars and push dates,
                    // and may have gained a resolved download URL.
                    result.modules.forEach { fresh ->
                        val old = map[fresh.uid]
                        map[fresh.uid] = if (old?.hasDownload == true && !fresh.hasDownload) {
                            fresh.copy(downloadUrl = old.downloadUrl, version = old.version)
                        } else {
                            fresh
                        }
                    }
                    map.values.toList()
                }
                else -> result.modules
            }
            contribution.forEach { out[it.uid] = it }
        }

        return out.values.sortedWith(
            compareByDescending<Module> { it.verified }
                .thenByDescending { it.stars }
                .thenByDescending { it.updatedAt },
        )
    }

    /**
     * Fills in a download URL for modules that arrive without one.
     *
     * Only GitHub-sourced modules need this: the crawlers deliberately skip
     * per-repo release lookups, which would turn one sync into thousands of
     * requests, so the asset is resolved on the tap that actually needs it.
     */
    suspend fun resolveDownload(module: Module): Module {
        if (module.hasDownload) return module
        val descriptor = BuiltInSources.byId(module.sourceId) ?: return module
        if (descriptor.format != SourceFormat.GITHUB_SEARCH &&
            descriptor.format != SourceFormat.GITHUB_ORG
        ) {
            return module
        }

        val token = store.githubToken.first().takeIf { it.isNotBlank() }
        val resolved = GitHubRepos.resolveDownload(http, module, token) ?: return module

        val updated = module.copy(
            downloadUrl = resolved.first,
            version = module.version.ifBlank { resolved.second },
            enriched = true,
        )
        replace(updated)
        return updated
    }

    private suspend fun replace(module: Module) {
        val current = _state.value
        val updated = current.modules.map { if (it.uid == module.uid) module else it }
        _state.value = current.copy(modules = updated)
        cache.save(CatalogSnapshot(updated, current.statuses.values.toList(), current.lastSyncAt))
    }

    fun find(uid: String): Module? = _state.value.modules.firstOrNull { it.uid == uid }

    suspend fun clearCache() {
        cache.clear()
        http.evictCache()
        store.clearCrawlCursors()
        _state.value = CatalogState(loaded = true)
    }

    fun cacheBytes(): Long = cache.sizeBytes() + http.cacheSizeBytes()

    private companion object {
        const val TAG = "CatalogRepository"
    }
}
