package com.vythera.modex.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/**
 * How often Modex re-checks tracked modules for new versions.
 *
 * WorkManager will not schedule anything below 15 minutes and coalesces work
 * into maintenance windows anyway, so these are floors rather than promises —
 * a daily check fires roughly once a day, not at a fixed hour.
 */
@Serializable
enum class UpdateFrequency(val label: String, val hours: Long, val blurb: String) {
    MANUAL("Manual", 0, "Only when you pull to refresh"),
    DAILY("Daily", 24, "Once a day, in the background"),
    WEEKLY("Weekly", 24 * 7, "Once a week"),
    MONTHLY("Monthly", 24 * 30, "Once every 30 days");

    val isAutomatic: Boolean get() = this != MANUAL
}

/** Ordering for the catalog list. */
@Serializable
enum class SortOrder(val label: String) {
    RECENT("Recently updated"),
    POPULAR("Most starred"),
    NAME("Name (A–Z)"),
    AUTHOR("Author"),
}

/**
 * A newer version of a module the user tracks.
 *
 * Kept as its own record rather than recomputed on the fly so the Updates
 * screen still has something to show when the app opens offline, and so a
 * notification can survive being tapped hours later.
 */
@Serializable
data class UpdateRecord(
    val uid: String,
    val moduleId: String,
    val name: String,
    val sourceName: String,
    val installedVersion: String,
    val availableVersion: String,
    val availableVersionCode: Long,
    val downloadUrl: String? = null,
    val changelog: String? = null,
    val foundAt: Long = 0L,
    /** Set once the user downloads it, so it stops nagging. */
    val dismissed: Boolean = false,
)

/** A module found installed on the device, read from /data/adb/modules. */
@Serializable
data class InstalledModule(
    val moduleId: String,
    val name: String,
    val version: String,
    val versionCode: Long,
    val author: String = "",
    val description: String = "",
    val enabled: Boolean = true,
    val updateJson: String? = null,
)
