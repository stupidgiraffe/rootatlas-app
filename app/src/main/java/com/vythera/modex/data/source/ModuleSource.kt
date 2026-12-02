package com.vythera.modex.data.source

import com.vythera.modex.core.net.Http
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFetch
import com.vythera.modex.data.model.SourceFormat

/**
 * One scrapeable module repository.
 *
 * Implementations own their dialect end to end: fetching the index, any
 * second-phase enrichment, and normalising the result into [Module]. Nothing
 * above this layer knows what a module.prop is.
 */
interface ModuleSource {
    val descriptor: SourceDescriptor

    /**
     * Scrapes the source.
     *
     * [cursor] is where a previous run stopped, for sources that cannot finish
     * inside one sync; sources that fetch everything at once ignore it.
     * [onProgress] reports fractional completion so a long scrape drives a real
     * progress bar instead of an indeterminate spinner.
     *
     * Throwing is the correct way to report a source-level failure; the caller
     * isolates it so one dead repo never fails the whole sync.
     */
    suspend fun fetch(
        http: Http,
        cursor: CrawlCursor? = null,
        onProgress: (Float) -> Unit = {},
    ): SourceFetch

    companion object {
        /**
         * [env] carries the GitHub token and the budgets shared across every
         * source in a sync. Passing it in rather than reading settings inside a
         * source keeps sources free of any dependency on storage, and keeps the
         * rate limits — which are per account, not per source — in one place.
         */
        fun of(descriptor: SourceDescriptor, env: SourceEnv = SourceEnv()): ModuleSource =
            when (descriptor.format) {
                SourceFormat.MAGISK_ALT_REPO -> MagiskAltRepoSource(descriptor)
                SourceFormat.MMRL -> MmrlSource(descriptor)
                SourceFormat.LSPOSED -> LSPosedSource(descriptor)
                SourceFormat.GITHUB_SEARCH -> GitHubSearchSource(descriptor, env)
                SourceFormat.GITHUB_ORG -> GitHubOrgSource(descriptor, env)
            }
    }
}

/**
 * Parses a Magisk `module.prop` file.
 *
 * The format is `key=value` per line, but real files in the wild carry CRLF
 * endings, `#` comments, blank lines, leading BOMs, and values containing `=`
 * (URLs with query strings, mostly). Splitting on the *first* `=` only is the
 * whole trick.
 */
fun parseModuleProp(raw: String): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    raw.lineSequence().forEach { line ->
        val trimmed = line.trim().removePrefix("﻿")
        if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
        val split = trimmed.indexOf('=')
        if (split <= 0) return@forEach
        val key = trimmed.substring(0, split).trim()
        val value = trimmed.substring(split + 1).trim()
        if (key.isNotEmpty()) out[key] = value
    }
    return out
}

/**
 * Turns a version string into something comparable.
 *
 * Module authors publish `v2.7f`, `1.2.3-beta`, `20240115` and worse. This
 * pulls the numeric run out and packs the first three components, so ordering
 * is sane even when versionCode is missing or lies.
 */
fun versionOrdinal(version: String): Long {
    val parts = Regex("\\d+").findAll(version).map { it.value.toLongOrNull() ?: 0L }.take(3).toList()
    if (parts.isEmpty()) return 0L
    val major = parts.getOrElse(0) { 0L }
    val minor = parts.getOrElse(1) { 0L }
    val patch = parts.getOrElse(2) { 0L }
    return major * 1_000_000L + minor * 1_000L + patch
}

/** Source-qualified id, so the same module from two repos stays two entries. */
fun moduleUid(sourceId: String, moduleId: String): String = "$sourceId/$moduleId"

/** Shared kind inference that also respects what the source mostly carries. */
internal fun inferKind(default: ModuleKind, vararg text: String?): ModuleKind {
    val guess = ModuleKind.infer(*text)
    // A source that only ever carries one kind wins over a keyword match, but
    // only when the text gave nothing better than the generic Magisk default.
    return if (guess == ModuleKind.MAGISK && default != ModuleKind.MAGISK) default else guess
}
