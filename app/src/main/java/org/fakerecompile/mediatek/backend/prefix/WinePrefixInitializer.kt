package org.fakerecompile.mediatek.backend.prefix

import org.fakerecompile.mediatek.backend.runtime.Box64WineCommandFactory
import org.fakerecompile.mediatek.backend.runtime.RuntimeCommandExecutor
import java.io.File

/**
 * Initializes a prefix with the Wine runtime shipped in the Proton payload.
 * The x86-64 wineboot guest is launched through ARM64 Box64 and Android linker64.
 */
class WinePrefixInitializer(
    private val executor: RuntimeCommandExecutor,
    private val commands: Box64WineCommandFactory
) {
    fun initialize(gameId: Long, prefixDirectory: File): PrefixInitializationResult {
        require(gameId > 0) { "Game id must be positive" }
        require(prefixDirectory.isDirectory) { "Prefix workspace is missing" }

        val result = executor.execute(commands.wineboot(prefixDirectory))
        if (!result.succeeded) {
            return PrefixInitializationResult(
                initialized = false,
                reason = when {
                    result.timedOut -> "Wine prefix initialization timed out"
                    result.stderr.isNotBlank() -> result.stderr.take(MAX_ERROR_LENGTH)
                    else -> "wineboot failed with exit code ${result.exitCode}"
                }
            )
        }

        val required = listOf("system.reg", "user.reg", "drive_c")
        val missing = required.filterNot { File(prefixDirectory, it).exists() }
        if (missing.isNotEmpty()) {
            return PrefixInitializationResult(
                initialized = false,
                reason = "wineboot exited successfully but prefix is incomplete: ${missing.joinToString()}"
            )
        }
        return PrefixInitializationResult(initialized = true)
    }

    companion object {
        private const val MAX_ERROR_LENGTH = 1000
    }
}

data class PrefixInitializationResult(
    val initialized: Boolean,
    val reason: String? = null
)
