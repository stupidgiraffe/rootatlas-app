package com.vythera.modex.data.source

import com.vythera.modex.core.net.Http
import com.vythera.modex.core.util.LenientJson
import com.vythera.modex.core.util.arr
import com.vythera.modex.core.util.bool
import com.vythera.modex.core.util.epochMillis
import com.vythera.modex.core.util.int
import com.vythera.modex.core.util.long
import com.vythera.modex.core.util.obj
import com.vythera.modex.core.util.string
import com.vythera.modex.core.util.strings
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.ModuleVersion
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFetch
import kotlinx.serialization.json.JsonObject

/**
 * The MMRL repo format — the de facto standard index in this ecosystem.
 *
 * One document carries everything, including full version history:
 *
 * ```json
 * { "name": "Googlers Repo", "modules": [ {
 *     "id": "BetterKnownInstalled", "name": "…", "version": "v1.5.0",
 *     "versionCode": 1500, "author": "@T3SL4", "description": "…",
 *     "readme": "…", "verified": false, "timestamp": 1786633618.0,
 *     "size": 3016586, "stars": 537, "track": { "source": "https://github.com/…" },
 *     "versions": [ { "version": "…", "versionCode": 1337,
 *                     "zipUrl": "…", "changelog": "…" } ] } ] }
 * ```
 *
 * No second phase, and this is also the format a user's own repo URL is parsed
 * as, so "add a source" costs no code.
 */
class MmrlSource(override val descriptor: SourceDescriptor) : ModuleSource {

    override suspend fun fetch(
        http: Http,
        cursor: CrawlCursor?,
        onProgress: (Float) -> Unit,
    ): SourceFetch {
        val body = http.getText(descriptor.url)
        onProgress(0.6f)

        val root = LenientJson.parseToJsonElement(body)
        // Some repos publish a bare array, others wrap it in an object that also
        // names the repo. Accept both.
        val entries = (root.obj()?.get("modules") ?: root).arr().orEmpty().mapNotNull { it.obj() }
        val repoName = root.obj().string("name") ?: descriptor.name

        val modules = entries.mapNotNull { parse(it, repoName) }
        onProgress(1f)
        return SourceFetch(modules)
    }

    private fun parse(entry: JsonObject, repoName: String): Module? {
        val id = entry.string("id") ?: return null
        val name = entry.string("name") ?: id
        val description = entry.string("description").orEmpty()

        val versions = entry["versions"].arr().orEmpty().mapNotNull { it.obj() }.map { v ->
            ModuleVersion(
                version = v.string("version").orEmpty(),
                versionCode = v.long("versionCode") ?: 0L,
                zipUrl = v.string("zipUrl"),
                changelog = v.string("changelog"),
                sizeBytes = v.long("size") ?: 0L,
                timestamp = v.epochMillis("timestamp"),
            )
        }.sortedByDescending { it.versionCode }

        val latest = versions.firstOrNull()
        val track = entry["track"].obj()

        return Module(
            uid = moduleUid(descriptor.id, id),
            moduleId = id,
            name = name,
            version = entry.string("version") ?: latest?.version.orEmpty(),
            versionCode = entry.long("versionCode") ?: latest?.versionCode ?: 0L,
            author = entry.string("author").orEmpty(),
            description = description,
            kind = inferKind(
                descriptor.defaultKind(),
                name,
                description,
                entry.strings("permissions").joinToString(" "),
            ),
            sourceId = descriptor.id,
            sourceName = repoName,
            homepage = track.string("source") ?: entry.string("homepage"),
            support = entry.string("support"),
            donate = entry.string("donate"),
            readmeUrl = entry.string("readme"),
            updateJson = entry.string("updateJson"),
            downloadUrl = latest?.zipUrl ?: entry.string("zipUrl"),
            versions = versions,
            stars = entry.int("stars") ?: 0,
            sizeBytes = entry.long("size") ?: latest?.sizeBytes ?: 0L,
            updatedAt = entry.epochMillis("timestamp"),
            // MMRL carries an explicit verified flag; a curated repo is still
            // more trustworthy than a raw GitHub hit either way.
            verified = entry.bool("verified") ?: descriptor.builtIn,
            categories = entry.strings("categories"),
        )
    }
}

/** Reads [SourceDescriptor.kindHint], defaulting to the generic Magisk family. */
internal fun SourceDescriptor.defaultKind(): ModuleKind =
    ModuleKind.entries.firstOrNull { it.name.equals(kindHint, ignoreCase = true) }
        ?: ModuleKind.MAGISK
