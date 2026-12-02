package com.vythera.modex.core.root

/**
 * The root manager that owns `/data/adb/modules` on this device.
 *
 * All three install the same module zips but through different binaries, and
 * running the wrong one fails in a way that reads like the module is broken
 * rather than the command being wrong.
 */
sealed interface RootManager {
    val label: String
    val version: String

    data object None : RootManager {
        override val label = "None"
        override val version = ""
    }

    data class Magisk(override val version: String) : RootManager {
        override val label = "Magisk"
    }

    data class KernelSU(override val version: String) : RootManager {
        override val label = "KernelSU"
    }

    data class APatch(override val version: String) : RootManager {
        override val label = "APatch"
    }

    val available: Boolean get() = this !is None

    /** Single-quoted so paths with spaces survive the trip through `su`. */
    fun installCommand(zipPath: String): String? = when (this) {
        is Magisk -> "magisk --install-module '$zipPath'"
        is KernelSU -> "ksud module install '$zipPath'"
        is APatch -> "apd module install '$zipPath'"
        None -> null
    }
}

enum class RebootMode(val argument: String, val label: String) {
    Normal("", "Reboot"),
    Recovery("recovery", "Reboot to recovery"),
    Bootloader("bootloader", "Reboot to bootloader"),
}
