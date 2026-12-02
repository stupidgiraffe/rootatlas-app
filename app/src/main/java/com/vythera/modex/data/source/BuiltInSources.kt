package com.vythera.modex.data.source

import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFormat

/**
 * The repositories Modex ships knowing about.
 *
 * Curated indexes between them carry only a couple of hundred modules — that is
 * genuinely all there is in reviewed repos. The ecosystem's real size lives in
 * two other places, and both are on by default because a catalog of 170 is not
 * a catalog:
 *
 * - **Module organisations.** `Xposed-Modules-Repo` and the original
 *   `Magisk-Modules-Repo` are whole GitHub orgs with one repo per module,
 *   thousands between them, enumerable without a search-result ceiling.
 * - **Repository search**, sharded by star count so it can page past GitHub's
 *   1000-result limit, across every topic and phrasing the community uses.
 *
 * Uncurated entries are marked unverified and sort below reviewed ones, so
 * breadth never costs the user trust in what is at the top of the list.
 */
object BuiltInSources {

    const val ALT_REPO = "magisk-alt-repo"
    const val GOOGLERS = "googlers-repo"
    const val ORG_XPOSED = "org-xposed-modules"
    const val ORG_MAGISK_LEGACY = "org-magisk-modules"
    const val ORG_ALT_REPO = "org-magisk-alt-repo"

    val all: List<SourceDescriptor> = listOf(
        // ---- curated indexes ------------------------------------------------
        SourceDescriptor(
            id = ALT_REPO,
            name = "Magisk Modules Alt Repo",
            url = "https://raw.githubusercontent.com/Magisk-Modules-Alt-Repo/json/main/modules.json",
            format = SourceFormat.MAGISK_ALT_REPO,
            blurb = "The community continuation of the original Magisk repo. " +
                "Every module here is a reviewed submission.",
            homepage = "https://github.com/Magisk-Modules-Alt-Repo",
            builtIn = true,
        ),
        SourceDescriptor(
            id = GOOGLERS,
            name = "Googlers Repo",
            url = "https://raw.githubusercontent.com/Googlers-Repo/gmr/master/json/modules.json",
            format = SourceFormat.MMRL,
            blurb = "MMRL-format repo carrying full version history and " +
                "changelogs for everything it lists.",
            homepage = "https://github.com/Googlers-Repo",
            builtIn = true,
        ),

        // ---- module organisations -------------------------------------------
        SourceDescriptor(
            id = ORG_XPOSED,
            name = "Xposed Modules Repository",
            url = "https://api.github.com",
            format = SourceFormat.GITHUB_ORG,
            blurb = "The LSPosed module repository. Every module in it is a " +
                "repo in this organisation — over a thousand of them.",
            homepage = "https://github.com/Xposed-Modules-Repo",
            builtIn = true,
            query = "Xposed-Modules-Repo",
            kindHint = ModuleKind.LSPOSED.name,
        ),
        SourceDescriptor(
            id = ORG_MAGISK_LEGACY,
            name = "Magisk Modules Repo (original)",
            url = "https://api.github.com",
            format = SourceFormat.GITHUB_ORG,
            blurb = "The original official repo. Archived, but still the " +
                "single largest collection of Magisk modules anywhere.",
            homepage = "https://github.com/Magisk-Modules-Repo",
            builtIn = true,
            query = "Magisk-Modules-Repo",
            kindHint = ModuleKind.MAGISK.name,
        ),
        SourceDescriptor(
            id = ORG_ALT_REPO,
            name = "Alt Repo (all repositories)",
            url = "https://api.github.com",
            format = SourceFormat.GITHUB_ORG,
            blurb = "Everything in the Alt Repo organisation, including modules " +
                "not yet listed in its curated index.",
            homepage = "https://github.com/Magisk-Modules-Alt-Repo",
            builtIn = true,
            query = "Magisk-Modules-Alt-Repo",
            kindHint = ModuleKind.MAGISK.name,
        ),

        // ---- sharded repository search --------------------------------------
        searchSource(
            id = "gh-magisk-module",
            name = "GitHub · magisk-module",
            query = "topic:magisk-module",
            blurb = "The main Magisk module topic.",
        ),
        searchSource(
            id = "gh-magisk-modules",
            name = "GitHub · magisk-modules",
            query = "topic:magisk-modules",
            blurb = "The plural spelling of the topic, which many authors use instead.",
        ),
        searchSource(
            id = "gh-zygisk",
            name = "GitHub · zygisk",
            query = "topic:zygisk topic:zygisk-module",
            blurb = "Modules that load into Zygote — the modern shape of " +
                "process-level hooking.",
            kind = ModuleKind.ZYGISK,
        ),
        searchSource(
            id = "gh-lsposed",
            name = "GitHub · lsposed-module",
            query = "topic:lsposed-module",
            blurb = "Xposed modules published straight to GitHub without a " +
                "repository submission.",
            kind = ModuleKind.LSPOSED,
        ),
        searchSource(
            id = "gh-xposed",
            name = "GitHub · xposed-module",
            query = "topic:xposed-module",
            blurb = "The older Xposed topic, covering modules predating LSPosed.",
            kind = ModuleKind.LSPOSED,
        ),
        searchSource(
            id = "gh-kernelsu",
            name = "GitHub · kernelsu",
            query = "topic:kernelsu-module",
            blurb = "Modules built for the KernelSU manager.",
            kind = ModuleKind.KERNELSU,
        ),
        searchSource(
            id = "gh-apatch",
            name = "GitHub · apatch",
            query = "topic:apatch topic:apatch-module",
            blurb = "Modules for APatch, the kernel-patching root manager.",
            kind = ModuleKind.KERNELSU,
        ),
        searchSource(
            id = "gh-riru",
            name = "GitHub · riru",
            query = "topic:riru-module",
            blurb = "Riru modules — Zygisk's predecessor. Largely historical, " +
                "but plenty still work.",
        ),
        searchSource(
            id = "gh-magisk-generic",
            name = "GitHub · magisk (all)",
            query = "topic:magisk",
            blurb = "The broad Magisk topic. Wider and noisier than the module " +
                "topics, and catches modules that tagged themselves loosely.",
        ),
        searchSource(
            id = "gh-name-search",
            name = "GitHub · named modules",
            query = "magisk module in:name,description",
            blurb = "Free-text sweep for repos that describe themselves as a " +
                "Magisk module but never added a topic.",
        ),
        searchSource(
            id = "gh-systemless",
            name = "GitHub · systemless",
            query = "topic:systemless topic:magisk-modules-repo",
            blurb = "Systemless patches and repo mirrors that sit outside the " +
                "main topics.",
        ),
    )

    private fun searchSource(
        id: String,
        name: String,
        query: String,
        blurb: String,
        kind: ModuleKind? = null,
    ) = SourceDescriptor(
        id = id,
        name = name,
        url = "https://api.github.com",
        format = SourceFormat.GITHUB_SEARCH,
        blurb = blurb,
        homepage = "https://github.com/search?q=" + query.replace(" ", "+"),
        builtIn = true,
        query = query,
        kindHint = kind?.name.orEmpty(),
    )

    /**
     * Enabled on a fresh install: everything.
     *
     * The uncurated sources used to be opt-in, which left a first run showing
     * 171 modules and no hint that the other several thousand existed. Breadth
     * is the whole point of the app; trust is handled by marking entries
     * unverified and ranking them below reviewed ones, not by hiding them.
     */
    val defaultEnabled: Set<String> = all.map { it.id }.toSet()

    fun byId(id: String): SourceDescriptor? = all.firstOrNull { it.id == id }

    /** Sources that crawl across several syncs rather than finishing in one. */
    fun isIncremental(id: String): Boolean =
        byId(id)?.format in setOf(SourceFormat.GITHUB_SEARCH, SourceFormat.GITHUB_ORG)
}
