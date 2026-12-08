package org.fakerecompile.mediatek.backend.prefix

import org.fakerecompile.mediatek.backend.runtime.RuntimeCommand
import org.fakerecompile.mediatek.backend.runtime.RuntimeCommandExecutor
import java.io.File

/**
 * Initializes a prefix through Wine's wineboot command.
 * A directory skeleton alone is never treated as a working Wine prefix.
 */
class WinePrefixInitializer(
    private val executor: RuntimeCommandExecutor,
    private val wineExecutable: File,
    private val workingDirectory: File
) {
    fun initialize(gameId: Long, prefixDirectory: File): PrefixInitializationResult {
        require(gameId > 0) { "Game id must be positive" }
        require(wineExecutable.isAbsolute) { "Wine executable must be absolute" }
        require(workingDirectory.isDirectory) { "Runtime working directory is missing" }
        require(prefixDirectory.isDirectory) { "Prefix workspace is missing" }

        val command = RuntimeCommand(
            executable = wineExecutable,
            arguments = listOf("wineboot", "--init"),
            workingDirectory = workingDirectory,
            environment = mapOf(
                "WINEPREFIX" to prefixDirectory.absolutePath,
                "WINEARCH" to "win64",
                "WINEDEBUG" to "-all"
            ),
            timeoutMs = PREFIX_INIT_TIMEOUT_MS
        )

        val result = executor.execute(command)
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
        private const val PREFIX_INIT_TIMEOUT_MS = 5L * 60L * 1000L
        private const val MAX_ERROR_LENGTH = 1000
    }
}

data class PrefixInitializationResult(
    val initialized: Boolean,
    val reason: String? = null
)
