package com.vythera.modex.data.source

import android.util.Log
import com.vythera.modex.core.net.Http
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFetch

/**
 * Every repository in a GitHub organisation.
 *
 * Several orgs exist purely to hold modules — one repo per module — and listing
 * an org is a far better deal than searching for its contents:
 *
 * - **No 1000-result ceiling.** Org listing pages until it runs out, so a
 *   1200-module org yields all 1200.
 * - **60 requests/hour instead of 10/minute**, and counted against a different
 *   ceiling from search, so this can finish in a sync or two while the search
 *   sources are still inching through their first shards.
 *
 * That makes it the right way to reach the Xposed module repository — whose
 * every module is a repo under `Xposed-Modules-Repo` — and the original
 * `Magisk-Modules-Repo`, which is archived but still the largest single
 * collection of Magisk modules anywhere.
 *
 * Archived repos are kept deliberately. An unmaintained module is still an
 * installable module, and hiding it would silently shrink the catalog people
 * come here to search.
 */
class GitHubOrgSource(
    override val descriptor: SourceDescriptor,
    private val env: SourceEnv = SourceEnv(),
) : ModuleSource {

    override suspend fun fetch(
        http: Http,
        cursor: CrawlCursor?,
        onProgress: (Float) -> Unit,
    ): SourceFetch {
        val start = cursor ?: CrawlCursor()

        if (start.blockedUntil > System.currentTimeMillis()) {
            onProgress(1f)
            return SourceFetch(emptyList(), start, incremental = true)
        }

        val org = descriptor.query.ifBlank { return SourceFetch(emptyList()) }
        // Everything under an Xposed module org is an Xposed module, whatever
        // an individual repo's description happens to mention.
        val kindHint = ModuleKind.entries.firstOrNull { it.name == descriptor.kindHint }
        val collected = mutableListOf<com.vythera.modex.data.model.Module>()

        // A finished enumeration restarts from page 1 next time. The listing is
        // sorted by last push, so a fresh pass is also how newly-added and
        // newly-updated modules in the org get picked up.
        var page = if (start.complete) 1 else start.page.coerceAtLeast(1)
        var complete = false
        var blockedUntil = 0L
        var pages = 0

        while (true) {
            if (!env.coreBudget.acquire()) break

            val url = "https://api.github.com/orgs/$org/repos" +
                "?per_page=$PER_PAGE&page=$page&sort=updated&direction=desc&type=public"

            val result = http.get(url, GitHubRepos.authHeaders(env.githubToken))
            pages++

            if (result.rateLimited) {
                blockedUntil = (result.rateResetAt?.times(1000))
                    ?: (System.currentTimeMillis() + DEFAULT_BACKOFF_MS)
                Log.i(TAG, "$org: rate limited at page $page")
                break
            }

            if (!result.ok) {
                // A 404 means the org name is wrong, which is a permanent
                // problem — say so rather than retrying it every sync forever.
                if (result.code == 404) {
                    throw IllegalStateException("GitHub organisation '$org' not found")
                }
                Log.w(TAG, "$org: HTTP ${result.code} on page $page")
                break
            }

            val items = GitHubRepos.items(result)
            collected += items.mapNotNull { GitHubRepos.parseRepo(it, descriptor, kindHint) }

            if (items.size < PER_PAGE) {
                complete = true
                break
            }
            page++
            // No total to divide by, so report movement rather than a fraction
            // that would have to be invented.
            onProgress((pages.toFloat() / (pages + 4f)).coerceIn(0f, 0.95f))
        }

        onProgress(1f)
        return SourceFetch(
            modules = collected,
            cursor = CrawlCursor(
                page = if (complete) 1 else page,
                // Sticky, like the search source: once the org has been walked
                // end to end it counts as indexed, and later passes refresh it.
                complete = complete || start.complete && blockedUntil == 0L,
                collected = start.collected + collected.size,
                blockedUntil = blockedUntil,
            ),
            incremental = true,
        )
    }

    private companion object {
        const val TAG = "GitHubOrgSource"
        const val PER_PAGE = 100
        const val DEFAULT_BACKOFF_MS = 15 * 60_000L
    }
}
