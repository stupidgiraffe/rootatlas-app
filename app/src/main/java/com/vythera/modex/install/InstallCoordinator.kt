package com.vythera.modex.install

import android.content.Context
import com.vythera.modex.core.net.Http
import com.vythera.modex.core.root.RootAccess
import com.vythera.modex.core.root.RootManager
import com.vythera.modex.data.model.Module
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** Where an install has got to, for the console sheet to render. */
sealed interface InstallPhase {
    data object Idle : InstallPhase
    data class Downloading(val fraction: Float, val bytes: Long, val total: Long) : InstallPhase
    data object Installing : InstallPhase
    data class Done(val success: Boolean) : InstallPhase
}

data class InstallState(
    val module: Module? = null,
    val phase: InstallPhase = InstallPhase.Idle,
    val log: List<String> = emptyList(),
    val manager: RootManager = RootManager.None,
) {
    val running: Boolean
        get() = phase is InstallPhase.Downloading || phase is InstallPhase.Installing

    val succeeded: Boolean get() = (phase as? InstallPhase.Done)?.success == true
    val finished: Boolean get() = phase is InstallPhase.Done
}

/**
 * Downloads a module and hands it to the device's root manager.
 *
 * Deliberately two separable steps: a failed download and a rejected install
 * are completely different problems, and collapsing them into one "install
 * failed" hides which happened. The manager's own output is streamed into
 * [state] so the user sees the same compatibility checks Magisk would show —
 * that output is usually the only explanation of why a module refused to
 * install.
 */
class InstallCoordinator(
    private val context: Context,
    private val http: Http,
) {
    private val _state = MutableStateFlow(InstallState())
    val state: StateFlow<InstallState> = _state.asStateFlow()

    /** Cached so the UI can show install affordances without re-probing su. */
    suspend fun detectManager(): RootManager {
        val manager = RootAccess.detectManager()
        _state.value = _state.value.copy(manager = manager)
        return manager
    }

    suspend fun install(module: Module, url: String) {
        val manager = _state.value.manager.takeIf { it.available } ?: detectManager()
        if (!manager.available) {
            _state.value = InstallState(
                module = module,
                phase = InstallPhase.Done(false),
                log = listOf("No root manager found — Modex can only download this module."),
            )
            return
        }

        _state.value = InstallState(
            module = module,
            phase = InstallPhase.Downloading(0f, 0, 0),
            log = listOf("Downloading ${module.displayName}…"),
            manager = manager,
        )

        val target = File(cacheDir(), fileNameFor(module, url))
        val downloaded = http.download(url, target) { read, total ->
            _state.value = _state.value.copy(
                phase = InstallPhase.Downloading(
                    fraction = if (total > 0) read.toFloat() / total else 0f,
                    bytes = read,
                    total = total,
                ),
            )
        }

        if (!downloaded) {
            append("Download failed.")
            _state.value = _state.value.copy(phase = InstallPhase.Done(false))
            return
        }

        append("Downloaded ${target.length() / 1024} KB")
        append("Installing with ${manager.label} ${manager.version}".trim())
        _state.value = _state.value.copy(phase = InstallPhase.Installing)

        val ok = RootAccess.installModule(target, manager, ::append)

        // The zip is disposable once the manager has unpacked it, and module
        // zips are big enough that keeping them adds up fast.
        runCatching { target.delete() }

        append(if (ok) "Done. Reboot to activate." else "Install failed.")
        _state.value = _state.value.copy(phase = InstallPhase.Done(ok))
    }

    suspend fun reboot(): Boolean = RootAccess.reboot()

    fun dismiss() {
        if (!_state.value.running) _state.value = InstallState(manager = _state.value.manager)
    }

    private fun append(line: String) {
        if (line.isBlank()) return
        _state.value = _state.value.copy(log = _state.value.log + line)
    }

    private fun cacheDir(): File = File(context.cacheDir, "modules").apply { mkdirs() }

    private fun fileNameFor(module: Module, url: String): String {
        val extension = if (url.endsWith(".apk", true)) "apk" else "zip"
        val safe = module.moduleId
            .substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .ifBlank { "module" }
        return "$safe.$extension"
    }
}
