package com.vythera.modex.data.model

import kotlinx.serialization.Serializable

/**
 * What a module plugs into.
 *
 * The root ecosystem has drifted well past "Magisk module": Zygisk and KernelSU
 * modules install through the same zip and module.prop contract but need a
 * different manager, and LSPosed modules are ordinary APKs that hook other apps.
 * Modex keeps them in one catalog and lets the user filter, rather than
 * pretending the distinction does not exist.
 */
@Serializable
enum class ModuleKind(val label: String, val blurb: String) {
    MAGISK("Magisk", "Systemless module, installs through Magisk"),
    ZYGISK("Zygisk", "Runs inside the Zygote process"),
    LSPOSED("LSPosed", "Xposed-style hook module"),
    KERNELSU("KernelSU", "Built for the KernelSU manager"),
    OTHER("Other", "Unclassified");

    companion object {
        /**
         * Best-effort classification from free text.
         *
         * Repos rarely tag modules, so the kind has to be read out of the name
         * and blurb. Order matters: a description mentioning both Zygisk and
         * Magisk is a Zygisk module that happens to say what it needs.
         */
        fun infer(vararg text: String?): ModuleKind {
            val haystack = text.filterNotNull().joinToString(" ").lowercase()
            return when {
                "lsposed" in haystack || "xposed" in haystack -> LSPOSED
                "zygisk" in haystack -> ZYGISK
                "kernelsu" in haystack || "kernel su" in haystack -> KERNELSU
                else -> MAGISK
            }
        }
    }
}

/** One published build of a module. */
@Serializable
data class ModuleVersion(
    val version: String,
    val versionCode: Long,
    val zipUrl: String? = null,
    val changelog: String? = null,
    val sizeBytes: Long = 0L,
    val timestamp: Long = 0L,
)

/**
 * A module as Modex knows it, normalised across every source.
 *
 * [uid] is source-qualified because the same module genuinely appears in
 * several repos, often at different versions; collapsing them on [moduleId]
 * alone would silently hide the newer copy. Deduplication is a presentation
 * decision made in the repository, not a parsing one made here.
 */
@Serializable
data class Module(
    val uid: String,
    val moduleId: String,
    val name: String,
    val version: String = "",
    val versionCode: Long = 0L,
    val author: String = "",
    val description: String = "",
    val kind: ModuleKind = ModuleKind.MAGISK,
    val sourceId: String,
    val sourceName: String = "",
    val homepage: String? = null,
    val support: String? = null,
    val donate: String? = null,
    val readmeUrl: String? = null,
    /** Magisk's own update protocol endpoint, straight out of module.prop. */
    val updateJson: String? = null,
    val downloadUrl: String? = null,
    val versions: List<ModuleVersion> = emptyList(),
    val stars: Int = 0,
    val sizeBytes: Long = 0L,
    val updatedAt: Long = 0L,
    /** Curated by a maintained repo rather than found by scraping GitHub. */
    val verified: Boolean = false,
    val categories: List<String> = emptyList(),
    /**
     * Whether second-phase metadata has been fetched. Index-only entries carry
     * an id and little else until their module.prop is pulled.
     */
    val enriched: Boolean = true,
    /** module.prop key needed for the two-phase scrape; not shown in the UI. */
    val propUrl: String? = null,
) {
    val hasDownload: Boolean get() = !downloadUrl.isNullOrBlank()

    /**
     * What to call this module on screen.
     *
     * A large minority of entries carry no usable name. Some ship none at all;
     * far more ship one that is just the package again, because the upstream
     * index puts the id in the `summary` field the parser reads. Either way the
     * catalogue filled with rows reading `com.statusbarmod.hook` and
     * `dev.operit.fanqiehook` — unreadable, and too long for the row, so they
     * truncated on top of it.
     *
     * So a name that is *shaped like* a coordinate is treated as no name, and
     * [readableId] recovers a title from it. This cannot invent information that
     * was never published — `privacykit` stays one word — but "Privacykit" is a
     * name and `com.sal.privacykit` is an address.
     */
    val displayName: String
        get() = if (hasDerivedName) readableId(name.trim().ifEmpty { moduleId }) else name.trim()

    /**
     * True when the title on screen was recovered rather than published, which
     * means the id is still worth showing wherever there is room for it.
     */
    val hasDerivedName: Boolean
        get() {
            val given = name.trim()
            return given.isEmpty() || given == moduleId || looksLikeCoordinate(given)
        }

    val searchBlob: String by lazy {
        buildString {
            append(name).append(' ')
            append(moduleId).append(' ')
            append(author).append(' ')
            append(description).append(' ')
            append(categories.joinToString(" "))
        }.lowercase()
    }
}

/**
 * Whether a published name is really just the module's address.
 *
 * Two dots and no whitespace is the signature of reverse-DNS, and a slash is the
 * signature of `owner/repo`. Both are addresses. One dot is left alone on
 * purpose: `app.lawnchair` and `node.js` are things people actually call their
 * projects, and mangling a real name is worse than leaving one address through.
 */
internal fun looksLikeCoordinate(value: String): Boolean {
    if (value.any { it.isWhitespace() }) return false
    return value.count { it == '.' } >= 2 || '/' in value
}

/**
 * Turns a module coordinate into something that reads as a name.
 *
 * Ids arrive in three shapes and each needs different handling:
 *
 *  - `owner/repo` from the GitHub crawlers, where the repo half is the name.
 *  - `com.sal.privacykit`, a reverse-DNS package, where the leading segments are
 *    the author's domain and carry nothing a reader wants.
 *  - `AdGuardDNS4Magisk`, already a name, needing only its words separated.
 *
 * The last segment of a package is normally the whole name, but not always —
 * `com.statusbarmod.hook` ends in a word too generic to stand alone, so short
 * final segments keep the one before them. Words are then split on separators
 * and on camel-case boundaries and title-cased.
 */
internal fun readableId(id: String): String {
    val tail = id.substringAfterLast('/').trim()
    if (tail.isEmpty()) return id

    val segments = tail.split('.').filter { it.isNotBlank() }
    val meaningful = when {
        segments.size <= 1 -> segments
        // "hook", "app", "mod" and friends need their qualifier to mean anything.
        segments.last().length <= 4 -> segments.takeLast(2)
        else -> listOf(segments.last())
    }

    val words = meaningful.flatMap { splitWords(it) }.filter { it.isNotBlank() }
    if (words.isEmpty()) return tail

    return words.joinToString(" ") { word ->
        // Acronyms the source already capitalised stay as they are; DNS must not
        // become Dns.
        if (word.length > 1 && word.all { it.isUpperCase() || it.isDigit() }) {
            word
        } else {
            word.replaceFirstChar { it.uppercase() }
        }
    }
}

/**
 * Splits on separators, then on camel-case boundaries.
 *
 * A boundary is an upper-case letter following either a lower-case letter or a
 * digit, which breaks `adGuardDNS4Magisk` into `ad Guard DNS4 Magisk`. The split
 * is deliberately one-sided: breaking between a letter and a following digit
 * too would turn every `v2` and `x86` suffix in the ecosystem into two words.
 */
private fun splitWords(segment: String): List<String> {
    val separated = segment.split('_', '-', ' ').filter { it.isNotBlank() }
    return separated.flatMap { chunk ->
        val out = mutableListOf<String>()
        val current = StringBuilder()
        chunk.forEachIndexed { index, ch ->
            val previous = chunk.getOrNull(index - 1)
            val boundary = previous != null &&
                (previous.isLowerCase() || previous.isDigit()) &&
                ch.isUpperCase()
            if (boundary && current.isNotEmpty()) {
                out += current.toString()
                current.clear()
            }
            current.append(ch)
        }
        if (current.isNotEmpty()) out += current.toString()
        out
    }
}
