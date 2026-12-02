package com.vythera.modex.ui.components

import com.vythera.modex.data.model.Module
import java.util.concurrent.TimeUnit

/** 12400 -> "12.4k". Star counts are decoration; four digits of it are noise. */
fun Int.compact(): String = when {
    this >= 1_000_000 -> String.format("%.1fM", this / 1_000_000f)
    this >= 1_000 -> String.format("%.1fk", this / 1_000f)
    else -> toString()
}

/**
 * "3d ago" / "5mo ago", or null when the source published no timestamp — in
 * which case showing nothing is better than showing the epoch.
 */
fun relativeAge(epochMillis: Long): String? {
    if (epochMillis <= 0L) return null
    val delta = System.currentTimeMillis() - epochMillis
    if (delta < 0) return "just now"
    val days = TimeUnit.MILLISECONDS.toDays(delta)
    return when {
        days < 1 -> "today"
        days < 30 -> "${days}d ago"
        days < 365 -> "${days / 30}mo ago"
        else -> "${days / 365}y ago"
    }
}

/** Byte counts on module rows, where "3.0 MB" beats "3016586". */
fun Long.asFileSize(): String? {
    if (this <= 0L) return null
    val units = listOf("B", "KB", "MB", "GB")
    var value = toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return String.format(if (value >= 10 || unit == 0) "%.0f %s" else "%.1f %s", value, units[unit])
}

/** Extracted so [Module] stays free of formatting concerns. */
fun Module.subtitle(): String = buildString {
    if (author.isNotBlank()) append(author)
    if (sourceName.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append(sourceName)
    }
}
