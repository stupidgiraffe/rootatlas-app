package com.vythera.modex.domain

import com.vythera.modex.core.net.Http
import com.vythera.modex.core.root.RootAccess
import com.vythera.modex.core.util.LenientJson
import com.vythera.modex.core.util.long
import com.vythera.modex.core.util.obj
import com.vythera.modex.core.util.string
import com.vythera.modex.data.local.ModexStore
import com.vythera.modex.data.model.InstalledModule
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.UpdateRecord
import com.vythera.modex.data.repo.CatalogRepository
import com.vythera.modex.data.source.versionOrdinal
import kotlinx.coroutines.flow.first

/**
 * What one module's latest published build looks like.
 *
 * [source] records how the answer was obtained, because the two routes have
 * very different confidence: `updateJson` is the module author's own
 * declaration, while a catalog entry is whatever a repo last indexed.
 */
data class LatestBuild(
    val version: String,
    val versionCode: Long,
    val zipUrl: String?,
    val changelog: String?,
    val source: String,
)

data class UpdateCheckOutcome(
    val records: List<UpdateRecord>,
    val checked: Int,
    val rootUsed: Boolean,
    val installed: List<InstalledModule> = emptyList(),
)

/**
 * Decides which tracked modules have something newer available.
 *
 * The comparison has three inputs, in descending order of authority:
 *
 * 1. **`updateJson`** — the endpoint Magisk itself polls, declared by the
 *    module author in module.prop. If a module publishes one, it is the truth.
 * 2. **The catalog** — what the repo last indexed. Used when there is no
 *    updateJson, or when fetching it failed.
 * 3. **The baseline** — the installed versionCode when root is available,
 *    otherwise the version the module was at when the user started tracking it.
 *
 * Versions are compared on versionCode where both sides publish one, because
 * that is the field Magisk itself orders by. Where it is missing or obviously
 * unmaintained (a great many modules ship `versionCode=1` forever), the
 * comparison falls back to a numeric reading of the version string.
 */
class UpdateChecker(
    private val http: Http,
    private val store: ModexStore,
    private val catalog: CatalogRepository,
) {

    suspend fun check(useRoot: Boolean = true): UpdateCheckOutcome {
        val trackedUids = store.trackedUids.first()
        val baselines = store.trackedBaselines.first()

        val installed = if (useRoot && RootAccess.isAvailable()) {
            RootAccess.listInstalledModules()
        } else {
            emptyList()
        }
        val installedById = installed.associateBy { it.moduleId }

        // Anything installed that also exists in the catalog is worth checking
        // even if the user never explicitly tracked it — having it on the device
        // is a stronger signal of interest than a bookmark.
        val candidates = catalog.state.value.modules.filter { module ->
            module.uid in trackedUids || module.moduleId in installedById
        }

        val records = candidates.mapNotNull { module ->
            val latest = latestBuildFor(module) ?: return@mapNotNull null

            val current = installedById[module.moduleId]
            val currentCode = current?.versionCode ?: baselines[module.uid] ?: 0L
            val currentVersion = current?.version ?: "tracked at ${module.version}"

            if (!isNewer(latest, currentCode, current?.version ?: module.version)) {
                return@mapNotNull null
            }

            UpdateRecord(
                uid = module.uid,
                moduleId = module.moduleId,
                name = module.displayName,
                sourceName = module.sourceName,
                installedVersion = currentVersion,
                availableVersion = latest.version,
                availableVersionCode = latest.versionCode,
                downloadUrl = latest.zipUrl ?: module.downloadUrl,
                changelog = latest.changelog,
                foundAt = System.currentTimeMillis(),
            )
        }

        // Records the user already dismissed stay dismissed unless the version
        // moved again — otherwise every check resurrects the same nag.
        val previous = store.updateRecords.first().associateBy { it.uid }
        val merged = records.map { record ->
            val old = previous[record.uid]
            if (old != null && old.dismissed && old.availableVersionCode >= record.availableVersionCode) {
                record.copy(dismissed = true)
            } else {
                record
            }
        }

        store.putUpdateRecords(merged)
        store.setLastCheckAt(System.currentTimeMillis())

        return UpdateCheckOutcome(
            records = merged,
            checked = candidates.size,
            rootUsed = installed.isNotEmpty(),
            installed = installed,
        )
    }

    /** Prefers the author's own updateJson, falling back to the indexed entry. */
    private suspend fun latestBuildFor(module: Module): LatestBuild? {
        module.updateJson?.takeIf { it.isNotBlank() }?.let { url ->
            fetchUpdateJson(url)?.let { return it }
        }

        val newest = module.versions.maxByOrNull { it.versionCode }
        return when {
            newest != null && newest.versionCode > 0 -> LatestBuild(
                version = newest.version,
                versionCode = newest.versionCode,
                zipUrl = newest.zipUrl,
                changelog = newest.changelog,
                source = "catalog",
            )
            module.version.isNotBlank() -> LatestBuild(
                version = module.version,
                versionCode = module.versionCode,
                zipUrl = module.downloadUrl,
                changelog = null,
                source = "catalog",
            )
            else -> null
        }
    }

    /**
     * The Magisk update protocol:
     * `{ "version": "…", "versionCode": 27, "zipUrl": "…", "changelog": "…" }`
     *
     * `versionCode` is documented as an integer but ships as a quoted string
     * often enough that reading it strictly loses real modules — hence the
     * lenient accessor.
     */
    private suspend fun fetchUpdateJson(url: String): LatestBuild? {
        val body = http.getTextOrNull(url) ?: return null
        val json = runCatching { LenientJson.parseToJsonElement(body).obj() }.getOrNull() ?: return null
        val version = json.string("version") ?: return null

        return LatestBuild(
            version = version,
            versionCode = json.long("versionCode") ?: versionOrdinal(version),
            zipUrl = json.string("zipUrl"),
            changelog = json.string("changelog"),
            source = "updateJson",
        )
    }

    /**
     * Whether [latest] genuinely supersedes what is installed.
     *
     * versionCode first — it is what Magisk orders by and what authors bump.
     * When neither side has a usable code (both zero, or both stuck at 1), fall
     * back to parsing the version strings, which catches the very common case
     * of an author who bumps `version` and forgets `versionCode`.
     */
    private fun isNewer(latest: LatestBuild, currentCode: Long, currentVersion: String): Boolean {
        if (latest.versionCode > 0 && currentCode > 0 && latest.versionCode != currentCode) {
            return latest.versionCode > currentCode
        }
        val latestOrdinal = versionOrdinal(latest.version)
        val currentOrdinal = versionOrdinal(currentVersion)
        if (latestOrdinal != currentOrdinal) return latestOrdinal > currentOrdinal

        // Identical on both readings. A brand-new tracked module with no
        // baseline at all is not an update, it is just a module.
        return false
    }
}
