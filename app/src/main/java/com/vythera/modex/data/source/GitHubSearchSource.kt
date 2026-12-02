package com.vythera.modex.data.source

import android.util.Log
import com.vythera.modex.core.net.Http
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFetch

/**
 * GitHub repository search — where the bulk of the catalog comes from.
 *
 * Two limits shape this entirely:
 *
 * **The 1000-result ceiling.** GitHub will not page a search past 1000 hits, no
 * matter how many match. `topic:magisk-module` alone is several thousand repos,
 * so a plain paged search sees a third of them and stops. The fix is to shard
 * the query by star count — `stars:0`, `stars:1`, `stars:2` and so on. Each
 * shard is its own search with its own 1000-result budget, and together they
 * partition the whole result set exactly once, with no overlap and no gaps.
 *
 * **Ten searches a minute, for the whole account.** A full sweep cannot happen
 * in one sync, and the allowance is shared with every other search source
 * running alongside this one — which is why the budget arrives in [SourceEnv]
 * rather than being a constant here. Each run spends what it can, saves a
 * [CrawlCursor] and returns; the next run resumes mid-shard. Results are
 * [SourceFetch.incremental], so the catalog accumulates across syncs instead of
 * being replaced by whatever one throttled run managed to reach.
 */
class GitHubSearchSource(
    override val descriptor: SourceDescriptor,
    private val env: SourceEnv = SourceEnv(),
) : ModuleSource {

    override suspend fun fetch(
        http: Http,
        cursor: CrawlCursor?,
        onProgress: (Float) -> Unit,
    ): SourceFetch {
        val start = cursor ?: CrawlCursor()

        // A previous run hit the limit and was told when it lifts. Coming back
        // early just spends the shared budget on 403s that other sources could
        // have used.
        if (start.blockedUntil > System.currentTimeMillis()) {
            onProgress(1f)
            return SourceFetch(emptyList(), start, incremental = true)
        }

        val base = descriptor.query.ifBlank { "topic:magisk-module" }
        val collected = mutableListOf<Module>()

        // A finished sweep starts over rather than sitting on the last shard.
        // Without this, a completed source re-crawls `stars:0` on every sync
        // forever, spending budget the unfinished sources need — and new
        // modules in the earlier bands would never be picked up.
        val sweepDone = start.complete
        var shard = if (sweepDone) 0 else start.shard.coerceIn(0, SHARDS.lastIndex)
        var page = if (sweepDone) 1 else start.page.coerceAtLeast(1)

        var blockedUntil = 0L
        var exhaustedBudget = false

        while (shard <= SHARDS.lastIndex) {
            if (!env.searchBudget.acquire()) {
                exhaustedBudget = true
                break
            }

            val query = "$base ${SHARDS[shard]}"
            val url = "https://api.github.com/search/repositories" +
                "?q=" + encode(query) +
                "&sort=updated&order=desc&per_page=$PER_PAGE&page=$page"

            val result = http.get(url, GitHubRepos.authHeaders(env.githubToken))

            if (result.rateLimited) {
                blockedUntil = (result.rateResetAt?.times(1000))
                    ?: (System.currentTimeMillis() + DEFAULT_BACKOFF_MS)
                Log.i(TAG, "${descriptor.id}: rate limited on shard $shard")
                break
            }

            if (!result.ok) {
                Log.w(TAG, "${descriptor.id}: HTTP ${result.code} on shard $shard page $page")
                // Move on rather than letting one bad shard wedge the crawl.
                shard++
                page = 1
                continue
            }

            val items = GitHubRepos.items(result, key = "items")
            collected += items.mapNotNull { GitHubRepos.parseRepo(it, descriptor) }

            if (items.size < PER_PAGE || page >= MAX_PAGES_PER_SHARD) {
                shard++
                page = 1
            } else {
                page++
            }

            onProgress((shard.toFloat() / SHARDS.size).coerceIn(0f, 1f))
        }

        val finishedSweep = shard > SHARDS.lastIndex
        onProgress(1f)

        return SourceFetch(
            modules = collected,
            cursor = CrawlCursor(
                shard = if (finishedSweep) 0 else shard.coerceAtMost(SHARDS.lastIndex),
                page = if (finishedSweep) 1 else page,
                // Sticky: once a full sweep has happened the source counts as
                // indexed, and later runs are refreshes rather than backfill.
                complete = finishedSweep || sweepDone && !exhaustedBudget && blockedUntil == 0L,
                collected = start.collected + collected.size,
                blockedUntil = blockedUntil,
            ),
            incremental = true,
        )
    }

    private fun encode(query: String): String =
        java.net.URLEncoder.encode(query, "UTF-8").replace("+", "%20")

    private companion object {
        const val TAG = "GitHubSearchSource"
        const val PER_PAGE = 100

        /** 1000 results / 100 per page. GitHub refuses page 11 regardless. */
        const val MAX_PAGES_PER_SHARD = 10

        /**
         * Star buckets, high to low. Disjoint and exhaustive, so every matching
         * repo lands in exactly one shard. Most modules sit in the bottom few,
         * which is also why the crawl starts at the top: the modules people
         * actually want show up in the first sync.
         */
        val SHARDS = listOf(
            "stars:>=1000",
            "stars:300..999",
            "stars:100..299",
            "stars:40..99",
            "stars:15..39",
            "stars:6..14",
            "stars:3..5",
            "stars:2",
            "stars:1",
            "stars:0",
        )

        const val DEFAULT_BACKOFF_MS = 90_000L
    }
}
