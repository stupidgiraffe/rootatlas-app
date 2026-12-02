package com.vythera.modex.data.source

import com.vythera.modex.core.net.Http
import com.vythera.modex.core.util.LenientJson
import com.vythera.modex.core.util.arr
import com.vythera.modex.core.util.int
import com.vythera.modex.core.util.obj
import com.vythera.modex.core.util.string
import com.vythera.modex.core.util.str
import com.vythera.modex.core.util.strings
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.ModuleVersion
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFetch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * The official LSPosed module repository index.
 *
 * Unlike the Magisk repos, this index is generated from GitHub's GraphQL API
 * and its shape has moved more than once — releases have been nested under
 * `latestRelease` and under `releases[0]`, the display name has lived under
 * `name`, `summary` and `description`, and stargazer counts have been both a
 * bare int and a `{ totalCount }` object.
 *
 * So this parser reads *positionally* rather than by a fixed schema: for each
 * field it tries the spellings that have existed, in order, and falls back to
 * something usable. A module that loses its version to a schema change still
 * shows up and still links to its release page, which is a far better failure
 * than an empty screen.
 */
class LSPosedSource(override val descriptor: SourceDescriptor) : ModuleSource {

    override suspend fun fetch(
        http: Http,
        cursor: CrawlCursor?,
        onProgress: (Float) -> Unit,
    ): SourceFetch {
        val body = http.getText(descriptor.url)
        onProgress(0.6f)

        val root = LenientJson.parseToJsonElement(body)
        val entries = (root.obj()?.get("modules") ?: root).arr().orEmpty().mapNotNull { it.obj() }

        val modules = entries.mapNotNull(::parse)
        onProgress(1f)
        return SourceFetch(modules)
    }

    private fun parse(entry: JsonObject): Module? {
        // The Xposed module id is the Android package name. It has been
        // published under all three of these keys.
        val id = entry.string("name")
            ?: entry.string("pkgName")
            ?: entry.string("id")
            ?: return null

        val release = entry["latestRelease"].obj()
            ?: entry["releases"].arr()?.firstOrNull().obj()

        val version = release.string("tagName")
            ?: release.string("name")
            ?: entry.string("latestRelease").takeIf { it?.startsWith("v") == true }
            ?: ""

        val zipUrl = release?.let(::firstApkAsset)

        val title = entry.string("summary")
            ?: entry.string("title")
            ?: entry.string("displayName")
            ?: id.substringAfterLast('.').replaceFirstChar { it.uppercase() }

        val description = entry.string("description")
            ?: entry.string("summary")
            ?: ""

        val repoUrl = entry.string("sourceUrl")
            ?: entry.string("url")
            ?: entry.string("homepageUrl")

        val updatedAt = parseIso8601(entry.string("updatedAt") ?: entry.string("publishedAt"))

        return Module(
            uid = moduleUid(descriptor.id, id),
            moduleId = id,
            name = title,
            version = version,
            versionCode = versionOrdinal(version),
            author = entry["collaborators"].arr()
                ?.firstNotNullOfOrNull { it.obj().string("name") ?: it.str() }
                ?: entry.string("author")
                ?: repoUrl?.let { githubOwner(it) }
                ?: "",
            description = description,
            // Everything in this index is by definition an Xposed-family module,
            // regardless of what its blurb happens to mention.
            kind = ModuleKind.LSPOSED,
            sourceId = descriptor.id,
            sourceName = descriptor.name,
            homepage = repoUrl,
            readmeUrl = entry.string("readme"),
            downloadUrl = zipUrl,
            versions = if (version.isBlank()) emptyList() else listOf(
                ModuleVersion(
                    version = version,
                    versionCode = versionOrdinal(version),
                    zipUrl = zipUrl,
                    changelog = release.string("descriptionHTML") ?: release.string("body"),
                    timestamp = updatedAt,
                ),
            ),
            stars = entry["stargazers"].obj().int("totalCount")
                ?: entry.int("stargazers")
                ?: entry.int("stars")
                ?: 0,
            updatedAt = updatedAt,
            verified = true,
            // `scope` lists the packages a module hooks — the single most useful
            // thing to filter Xposed modules by.
            categories = entry.strings("scope"),
        )
    }

    /** LSPosed modules ship as APKs, not zips; take the first one offered. */
    private fun firstApkAsset(release: JsonElement?): String? {
        val assets = release.obj()?.get("assets").arr().orEmpty().mapNotNull { it.obj() }
        val apk = assets.firstOrNull { (it.string("name") ?: "").endsWith(".apk", true) }
        return (apk ?: assets.firstOrNull())?.let {
            it.string("downloadUrl") ?: it.string("browser_download_url") ?: it.string("url")
        }
    }

    private fun githubOwner(url: String): String? =
        Regex("github\\.com/([^/]+)").find(url)?.groupValues?.getOrNull(1)

    private fun parseIso8601(value: String?): Long {
        if (value.isNullOrBlank()) return 0L
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(value)?.time ?: 0L
        }.getOrDefault(0L)
    }
}
