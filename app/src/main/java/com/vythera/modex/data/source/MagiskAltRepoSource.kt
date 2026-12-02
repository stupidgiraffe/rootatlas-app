package com.vythera.modex.data.source

import com.vythera.modex.core.net.Http
import com.vythera.modex.core.util.LenientJson
import com.vythera.modex.core.util.arr
import com.vythera.modex.core.util.epochMillis
import com.vythera.modex.core.util.int
import com.vythera.modex.core.util.obj
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFetch
import com.vythera.modex.core.util.string
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * Magisk Modules Alt Repo — the community continuation of the original repo.
 *
 * Its index is deliberately thin:
 *
 * ```json
 * { "id": "AdGuardDNS4Magisk", "last_update": 1702463603000,
 *   "prop_url": ".../module.prop", "notes_url": ".../README.md",
 *   "stars": 43, "zip_url": ".../archive/main.zip" }
 * ```
 *
 * Everything a user actually reads — name, version, author, description — lives
 * in the linked `module.prop`, so this is a genuine two-phase scrape: one index
 * fetch, then a bounded-concurrency fan-out over a couple of hundred tiny text
 * files. That is only tolerable because [Http] caches conditionally: the first
 * sync pays for all of them, later syncs pay for the handful that changed.
 */
class MagiskAltRepoSource(override val descriptor: SourceDescriptor) : ModuleSource {

    override suspend fun fetch(
        http: Http,
        cursor: CrawlCursor?,
        onProgress: (Float) -> Unit,
    ): SourceFetch {
        val root = LenientJson.parseToJsonElement(http.getText(descriptor.url)).obj()
        val entries = root?.get("modules").arr().orEmpty().mapNotNull { it.obj() }
        if (entries.isEmpty()) return SourceFetch(emptyList())

        onProgress(INDEX_SHARE)

        val done = AtomicInteger(0)
        val gate = Semaphore(MAX_CONCURRENT_PROPS)

        val modules = coroutineScope {
            entries.map { entry ->
                async {
                    val module = gate.withPermit { enrich(http, entry) }
                    val finished = done.incrementAndGet()
                    onProgress(INDEX_SHARE + (1f - INDEX_SHARE) * finished / entries.size)
                    module
                }
            }.awaitAll().filterNotNull()
        }
        return SourceFetch(modules)
    }

    private suspend fun enrich(http: Http, entry: JsonObject): Module? {
        val id = entry.string("id") ?: return null
        val propUrl = entry.string("prop_url")
        val props = propUrl?.let { http.getTextOrNull(it) }?.let(::parseModuleProp).orEmpty()

        // The index's zip_url points at a source archive rather than a built
        // module for some entries, but it is the only download the repo
        // guarantees, so it stands in until updateJson offers something better.
        val zipUrl = entry.string("zip_url")
        val name = props["name"].orEmpty().ifBlank { id }
        val description = props["description"].orEmpty()

        return Module(
            uid = moduleUid(descriptor.id, id),
            moduleId = props["id"].orEmpty().ifBlank { id },
            name = name,
            version = props["version"].orEmpty(),
            versionCode = props["versionCode"]?.toLongOrNull() ?: 0L,
            author = props["author"].orEmpty(),
            description = description,
            kind = inferKind(ModuleKind.MAGISK, name, description, id),
            sourceId = descriptor.id,
            sourceName = descriptor.name,
            homepage = "https://github.com/Magisk-Modules-Alt-Repo/$id",
            support = props["support"],
            donate = props["donate"],
            readmeUrl = entry.string("notes_url"),
            updateJson = props["updateJson"],
            downloadUrl = zipUrl,
            stars = entry.int("stars") ?: 0,
            updatedAt = entry.epochMillis("last_update"),
            verified = true,
            // An entry whose module.prop could not be read still belongs in the
            // catalog — it just shows as un-enriched rather than vanishing.
            enriched = props.isNotEmpty(),
            propUrl = propUrl,
        )
    }

    private companion object {
        /**
         * Politeness cap for the module.prop fan-out. raw.githubusercontent
         * tolerates far more, but 8 keeps a cold sync off the main thread's
         * conscience and well clear of any abuse heuristics.
         */
        const val MAX_CONCURRENT_PROPS = 8

        /** Fraction of reported progress attributed to the index fetch itself. */
        const val INDEX_SHARE = 0.08f
    }
}
