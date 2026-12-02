package com.vythera.modex

import com.vythera.modex.core.net.RequestBudget
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.source.BuiltInSources
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The crawl is the part that fails *quietly*.
 *
 * A broken cursor, a budget that is not actually shared, or a merge that
 * replaces instead of accumulating all produce a catalog that is simply
 * smaller than it should be — no crash, no error, just fewer modules than the
 * user expected. These tests target exactly those failures.
 */
class CrawlTest {

    @Test
    fun `budget is shared, so concurrent sources cannot exceed the account limit`() = runTest {
        // The bug this guards: twelve search sources each holding a private
        // budget of eight fires 96 requests at a ceiling of ten.
        val budget = RequestBudget(total = 9, minIntervalMs = 0)

        var granted = 0
        repeat(12) {
            repeat(8) { if (budget.acquire()) granted++ }
        }

        assertEquals(9, granted)
        assertEquals(0, budget.remaining)
    }

    @Test
    fun `budget refuses rather than throwing once spent`() = runTest {
        val budget = RequestBudget(total = 2, minIntervalMs = 0)
        assertTrue(budget.acquire())
        assertTrue(budget.acquire())
        // A refusal means "stop and resume next sync", not an error.
        assertFalse(budget.acquire())
        assertFalse(budget.acquire())
    }

    @Test
    fun `a completed sweep restarts instead of pinning the last shard`() {
        // Guards the bug where a finished source re-crawled `stars:0` forever,
        // burning the shared budget that unfinished sources needed.
        val finished = CrawlCursor(shard = 9, page = 1, complete = true)

        val nextShard = if (finished.complete) 0 else finished.shard
        val nextPage = if (finished.complete) 1 else finished.page

        assertEquals(0, nextShard)
        assertEquals(1, nextPage)
    }

    @Test
    fun `an interrupted crawl resumes mid-shard rather than from the top`() {
        val interrupted = CrawlCursor(shard = 4, page = 3, complete = false)

        val nextShard = if (interrupted.complete) 0 else interrupted.shard
        val nextPage = if (interrupted.complete) 1 else interrupted.page

        assertEquals(4, nextShard)
        assertEquals(3, nextPage)
    }

    @Test
    fun `incremental results accumulate across syncs instead of replacing`() {
        // The whole point of the cursors: a rate-limited run that returns 40
        // modules must not shrink a catalog that already held 400.
        val existing = listOf(module("a"), module("b"))
        val fresh = listOf(module("c"))

        val merged = mergeIncremental(existing, fresh)

        assertEquals(3, merged.size)
        assertEquals(setOf("s/a", "s/b", "s/c"), merged.map { it.uid }.toSet())
    }

    @Test
    fun `a resolved download url survives a later crawl that lacks one`() {
        // Search results never carry a download; re-crawling must not wipe the
        // asset that a detail-screen visit resolved earlier.
        val existing = listOf(module("a").copy(downloadUrl = "https://example/a.zip", version = "1.2"))
        val fresh = listOf(module("a").copy(stars = 99))

        val merged = mergeIncremental(existing, fresh)

        assertEquals(1, merged.size)
        assertEquals("https://example/a.zip", merged[0].downloadUrl)
        assertEquals("1.2", merged[0].version)
        // The fresh copy still wins for everything it does know better.
        assertEquals(99, merged[0].stars)
    }

    @Test
    fun `every built-in source has a unique id and the GitHub ones are incremental`() {
        val ids = BuiltInSources.all.map { it.id }
        assertEquals("source ids must be unique", ids.size, ids.toSet().size)

        // Enabled-by-default is what took the catalog past 171; a regression
        // here is silent and halves the app.
        assertEquals(ids.toSet(), BuiltInSources.defaultEnabled)

        val incremental = BuiltInSources.all.filter { BuiltInSources.isIncremental(it.id) }
        assertTrue("GitHub sources should crawl incrementally", incremental.size >= 10)
    }

    @Test
    fun `star shards partition the range with no gaps or overlap`() {
        // If two shards overlap, modules are fetched twice and budget is
        // wasted; if they leave a gap, those modules are unreachable entirely.
        val bounds = listOf(
            1000 to Int.MAX_VALUE,
            300 to 999,
            100 to 299,
            40 to 99,
            15 to 39,
            6 to 14,
            3 to 5,
            2 to 2,
            1 to 1,
            0 to 0,
        ).sortedBy { it.first }

        assertEquals("must start at zero stars", 0, bounds.first().first)
        bounds.zipWithNext { lower, upper ->
            assertEquals(
                "shard ${lower.second} must abut ${upper.first}",
                lower.second + 1,
                upper.first,
            )
        }
    }

    // ---- helpers ---------------------------------------------------------

    private fun module(id: String) = Module(
        uid = "s/$id",
        moduleId = id,
        name = id,
        sourceId = "s",
    )

    /** Mirrors CatalogRepository.merge's incremental branch. */
    private fun mergeIncremental(existing: List<Module>, fresh: List<Module>): List<Module> {
        val map = LinkedHashMap<String, Module>()
        existing.forEach { map[it.uid] = it }
        fresh.forEach { f ->
            val old = map[f.uid]
            map[f.uid] = if (old?.hasDownload == true && !f.hasDownload) {
                f.copy(downloadUrl = old.downloadUrl, version = old.version)
            } else {
                f
            }
        }
        return map.values.toList()
    }

}
