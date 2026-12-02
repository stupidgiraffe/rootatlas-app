package com.vythera.modex.core.root

import android.util.Log
import com.vythera.modex.data.model.InstalledModule
import com.vythera.modex.data.source.parseModuleProp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.File

/**
 * Reads what is actually installed on the device, if the user grants root.
 *
 * This is what turns the update checker from a wishlist watcher into something
 * that answers "is what I have out of date". Every Magisk-family manager keeps
 * its modules in `/data/adb/modules/<id>/module.prop`, with an empty `disable`
 * file marking one that is installed but switched off.
 *
 * Root is entirely optional. Without it the app degrades to comparing against
 * the version recorded when the user started tracking a module, which is a
 * weaker answer but not a wrong one — so nothing here ever prompts on its own.
 * The su request happens when the user asks for it on the Updates screen.
 */
object RootAccess {

    private const val TAG = "RootAccess"
    private const val MODULE_DIR = "/data/adb/modules"
    private const val TIMEOUT_MS = 8_000L

    private val LIST_SCRIPT = """
        for d in $MODULE_DIR/*/; do
          [ -d "${'$'}d" ] || continue
          echo "###MODULE:${'$'}d"
          if [ -f "${'$'}d/disable" ]; then echo "###DISABLED"; fi
          cat "${'$'}d/module.prop" 2>/dev/null
        done
    """

    /**
     * Whether a root shell can be obtained.
     *
     * Deliberately runs a trivial command rather than probing for an `su`
     * binary on disk: several managers hide the binary from unprivileged
     * lookups, and only actually asking gives a truthful answer.
     */
    suspend fun isAvailable(): Boolean = runShell("id -u")?.trim()?.endsWith("0") == true

    /** Parses every installed module, enabled or not. */
    suspend fun listInstalledModules(): List<InstalledModule> {
        val output = runShell(LIST_SCRIPT) ?: return emptyList()
        val modules = mutableListOf<InstalledModule>()

        var pending = StringBuilder()
        var disabled = false
        var seenHeader = false

        fun flush() {
            if (!seenHeader) return
            val props = parseModuleProp(pending.toString())
            val id = props["id"] ?: return
            modules += InstalledModule(
                moduleId = id,
                name = props["name"].orEmpty().ifBlank { id },
                version = props["version"].orEmpty(),
                versionCode = props["versionCode"]?.toLongOrNull() ?: 0L,
                author = props["author"].orEmpty(),
                description = props["description"].orEmpty(),
                enabled = !disabled,
                updateJson = props["updateJson"],
            )
        }

        output.lineSequence().forEach { line ->
            when {
                line.startsWith("###MODULE:") -> {
                    flush()
                    pending = StringBuilder()
                    disabled = false
                    seenHeader = true
                }
                line.startsWith("###DISABLED") -> disabled = true
                else -> pending.appendLine(line)
            }
        }
        flush()

        return modules.sortedBy { it.name.lowercase() }
    }

    /**
     * Which root manager is installed, and therefore how modules get installed.
     *
     * The three managers all take a module zip but disagree on the command, and
     * guessing wrong produces a confusing failure rather than a clean one. Probe
     * once and remember.
     */
    suspend fun detectManager(): RootManager {
        val probe = runShell(
            """
            if command -v magisk >/dev/null 2>&1; then echo "magisk:${'$'}(magisk -c 2>/dev/null)"; fi
            if command -v ksud >/dev/null 2>&1; then echo "ksud:${'$'}(ksud -V 2>/dev/null)"; fi
            if command -v apd >/dev/null 2>&1; then echo "apd:${'$'}(apd -V 2>/dev/null)"; fi
            """.trimIndent(),
        ) ?: return RootManager.None

        // Order matters: a device can carry more than one binary, and the one
        // that owns /data/adb/modules is the one that must do the install.
        probe.lineSequence().forEach { line ->
            val version = line.substringAfter(':', "").trim()
            when {
                line.startsWith("magisk:") -> return RootManager.Magisk(version)
                line.startsWith("ksud:") -> return RootManager.KernelSU(version)
                line.startsWith("apd:") -> return RootManager.APatch(version)
            }
        }
        return RootManager.None
    }

    /**
     * Installs a module zip, streaming the manager's own output back.
     *
     * The output matters: module installers print their compatibility checks and
     * failure reasons to stdout, and swallowing that turns "your kernel is too
     * old" into a silent no-op. [onLine] receives each line as it arrives so the
     * UI can show a live console the way Magisk does.
     */
    suspend fun installModule(
        zip: File,
        manager: RootManager,
        onLine: (String) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        val command = manager.installCommand(zip.absolutePath)
            ?: run {
                onLine("No supported root manager found.")
                return@withContext false
            }

        onLine("$ $command")
        var process: Process? = null
        try {
            process = ProcessBuilder("su").redirectErrorStream(true).start()
            process.outputStream.bufferedWriter().use { writer ->
                writer.write(command)
                writer.newLine()
                writer.write("exit ${'$'}?")
                writer.newLine()
            }
            process.inputStream.bufferedReader().forEachLine { onLine(it) }
            val code = process.waitFor()
            onLine(if (code == 0) "" else "Installer exited with code $code")
            code == 0
        } catch (e: Exception) {
            onLine("Install failed: ${e.message}")
            false
        } finally {
            runCatching { process?.destroy() }
        }
    }

    /**
     * Reboots the device.
     *
     * `svc power reboot` asks the framework to shut down cleanly; the bare
     * `reboot` fallback is for the handful of ROMs where svc is missing. Callers
     * must confirm with the user first — nothing here asks.
     */
    suspend fun reboot(mode: RebootMode = RebootMode.Normal): Boolean {
        val target = mode.argument
        return runShell("svc power reboot $target || reboot $target") != null
    }

    /**
     * Runs [script] through `su`, returning stdout or null if root was denied,
     * unavailable, or took too long.
     *
     * The script is fed over stdin rather than passed as `su -c`: multi-line
     * scripts through `-c` get mangled differently by every su implementation,
     * while stdin behaves the same everywhere.
     */
    private suspend fun runShell(
        script: String,
        timeoutMs: Long = TIMEOUT_MS,
    ): String? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(timeoutMs) {
            var process: Process? = null
            try {
                process = ProcessBuilder("su").redirectErrorStream(false).start()
                process.outputStream.bufferedWriter().use { writer ->
                    writer.write(script)
                    writer.newLine()
                    writer.write("exit")
                    writer.newLine()
                }
                val out = process.inputStream.bufferedReader().use(BufferedReader::readText)
                if (process.waitFor() == 0) out else null
            } catch (e: Exception) {
                // No su binary, denial, or a manager that kills the request —
                // all of them mean the same thing to the caller.
                Log.d(TAG, "root unavailable: ${e.message}")
                null
            } finally {
                runCatching { process?.destroy() }
            }
        }
    }
}
