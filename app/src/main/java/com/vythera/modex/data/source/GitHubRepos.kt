package com.vythera.modex.data.source

import com.vythera.modex.core.net.Http
import com.vythera.modex.core.net.HttpResult
import com.vythera.modex.core.util.LenientJson
import com.vythera.modex.core.util.arr
import com.vythera.modex.core.util.bool
import com.vythera.modex.core.util.int
import com.vythera.modex.core.util.obj
import com.vythera.modex.core.util.string
import com.vythera.modex.core.util.strings
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SourceDescriptor
import kotlinx.serialization.json.JsonObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Shared plumbing for the two GitHub-backed sources.
 *
 * Both walk paginated repository lists and normalise a repo object into a
 * [Module]; they differ only in which endpoint they page through and how they
 * break past its ceiling.
 */
internal object GitHubRepos {

    fun authHeaders(token: String?): Map<String, String> = buildMap {
        put("Accept", "application/vnd.github+json")
        put("X-GitHub-Api-Version", "2022-11-28")
        // Clipboard/IME paste can contain embedded newlines or spaces. Never pass
        // such characters to OkHttp headers: it rejects the entire source sync.
        val normalized = token?.filterNot(Char::isWhitespace)
        if (!normalized.isNullOrEmpty()) put("Authorization", "Bearer $normalized")
    }

    /**
     * Turns a GitHub repository object into a module entry.
     *
     * Returns null for empty repos. Forks remain discoverable because the
     * `magisk-module` is roughly a third forks of the same handful of popular
     * modules, and shipping those would pad the catalog with duplicates the
     * user has to scroll past.
     */
    fun parseRepo(
        repo: JsonObject,
        descriptor: SourceDescriptor,
        kindHint: ModuleKind? = null,
    ): Module? {
        val fullName = repo.string("full_name") ?: return null
        if (repo.int("size") == 0) return null

        val name = repo.string("name") ?: fullName.substringAfterLast('/')
        val description = repo.string("description").orEmpty()
        val topics = repo.strings("topics")

        // Topics are far more reliable than prose: a Zygisk module's blurb
        // almost always mentions Magisk too, because that is what it installs
        // through.
        val kind = kindHint ?: when {
            topics.any { it.contains("xposed") || it.contains("lsposed") } -> ModuleKind.LSPOSED
            topics.any { it.contains("zygisk") } -> ModuleKind.ZYGISK
            topics.any { it.contains("kernelsu") || it.contains("apatch") } -> ModuleKind.KERNELSU
            else -> ModuleKind.infer(name, description, topics.joinToString(" "))
        }

        val branch = repo.string("default_branch") ?: "main"

        return Module(
            uid = moduleUid(descriptor.id, fullName),
            moduleId = fullName,
            name = prettyName(name),
            author = repo["owner"].obj().string("login").orEmpty(),
            description = description,
            kind = kind,
            sourceId = descriptor.id,
            sourceName = descriptor.name,
            homepage = repo.string("html_url"),
            support = repo.string("html_url")?.plus("/issues"),
            readmeUrl = "https://raw.githubusercontent.com/$fullName/$branch/README.md",
            // Resolved on demand — see GitHubSearchSource.resolveDownload.
            downloadUrl = null,
            stars = repo.int("stargazers_count") ?: 0,
            updatedAt = parseIso8601(repo.string("pushed_at") ?: repo.string("updated_at")),
            verified = false,
            categories = topics,
            enriched = false,
        )
    }

    /** `AdAway-Magisk-Module` reads better as `AdAway Magisk Module` in a list. */
    private fun prettyName(raw: String): String =
        raw.replace('_', ' ').replace('-', ' ').trim().ifBlank { raw }

    fun parseIso8601(value: String?): Long {
        if (value.isNullOrBlank()) return 0L
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(value)?.time ?: 0L
        }.getOrDefault(0L)
    }

    fun items(result: HttpResult, key: String? = null): List<JsonObject> {
        val body = result.body ?: return emptyList()
        val root = runCatching { LenientJson.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
        val array = if (key != null) root.obj()?.get(key).arr() else root.arr()
        return array.orEmpty().mapNotNull { it.obj() }
    }

    /**
     * Finds a module's actual download, on demand.
     *
     * Prefers a real release asset — `.apk` for Xposed modules, `.zip` for the
     * Magisk family — and falls back to the default branch's source archive,
     * which installs for a fair number of modules and is at least honest about
     * what it is.
     */
    suspend fun resolveDownload(
        http: Http,
        module: Module,
        token: String?,
    ): Pair<String, String>? {
        val result = http.get(
            "https://api.github.com/repos/${module.moduleId}/releases/latest",
            authHeaders(token),
        )
        if (!result.ok) return null

        val release = runCatching { LenientJson.parseToJsonElement(result.body!!).obj() }
            .getOrNull() ?: return null
        val tag = release.string("tag_name").orEmpty()
        val assets = release["assets"].arr().orEmpty().mapNotNull { it.obj() }

        val wanted = if (module.kind == ModuleKind.LSPOSED) ".apk" else ".zip"
        val asset = assets.firstOrNull { (it.string("name") ?: "").endsWith(wanted, true) }
            ?: assets.firstOrNull()

        val url = asset?.string("browser_download_url")
            ?: release.string("zipball_url")
            ?: return null

        return url to tag
    }
}
