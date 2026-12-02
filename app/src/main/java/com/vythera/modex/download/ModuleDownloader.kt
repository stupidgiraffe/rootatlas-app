package com.vythera.modex.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.vythera.modex.data.model.Module

/**
 * Hands a module's zip to the system download manager.
 *
 * Deliberately not an in-app downloader. Modules are installed by Magisk,
 * KernelSU or a package installer — none of which Modex can or should drive —
 * so the job here ends at "the file is in Downloads, with a working notification
 * and a resumable transfer", which the platform already does better than a
 * hand-rolled OkHttp fetch would.
 */
object ModuleDownloader {

    /**
     * Queues [module]'s download.
     *
     * Returns the DownloadManager id, or null if the module has no resolved
     * download URL — which is the normal state for a GitHub-sourced module
     * whose release has not been looked up yet.
     */
    fun enqueue(context: Context, module: Module, url: String? = null): Long? {
        val target = url ?: module.downloadUrl ?: return null
        val manager = context.getSystemService(DownloadManager::class.java) ?: return null

        val request = DownloadManager.Request(Uri.parse(target))
            .setTitle(module.displayName)
            .setDescription(
                buildString {
                    append(module.version.ifBlank { "latest" })
                    if (module.sourceName.isNotBlank()) append(" · ").append(module.sourceName)
                },
            )
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName(module, target))
            .setAllowedOverRoaming(false)

        return runCatching { manager.enqueue(request) }.getOrNull()
    }

    /**
     * Builds a filename that says what the file is.
     *
     * Release assets are often called `module.zip`, and a Downloads folder with
     * six files by that name helps nobody. Keeps the original extension so
     * Magisk and the package installer still recognise it.
     */
    private fun fileName(module: Module, url: String): String {
        val extension = when {
            url.endsWith(".apk", true) -> "apk"
            url.endsWith(".zip", true) -> "zip"
            else -> "zip"
        }
        val safeName = module.displayName
            .replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .trim('-')
            .ifBlank { module.moduleId.substringAfterLast('/') }
        val version = module.version
            .replace(Regex("[^A-Za-z0-9._-]+"), "")
            .ifBlank { "latest" }
        return "$safeName-$version.$extension"
    }
}
