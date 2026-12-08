package org.fakerecompile.mediatek.backend.runtime

import java.io.File

/**
 * Platform-neutral command description. It deliberately does not call ProcessBuilder:
 * Android app-private payloads are commonly mounted no-exec, so a real executor must
 * use a verified Android-compatible native loader rather than assuming execve works.
 */
data class RuntimeCommand(
    val executable: File,
    val arguments: List<String>,
    val workingDirectory: File,
    val environment: Map<String, String>,
    val timeoutMs: Long
) {
    init {
        require(executable.isAbsolute) { "Executable path must be absolute" }
        require(arguments.size <= MAX_ARGUMENTS) { "Too many command arguments" }
        require(arguments.all { it.length <= MAX_ARGUMENT_LENGTH && '\u0000' !in it }) {
            "Invalid command argument"
        }
        require(workingDirectory.isAbsolute) { "Working directory must be absolute" }
        require(timeoutMs in MIN_TIMEOUT_MS..MAX_TIMEOUT_MS) { "Invalid command timeout" }
        require(environment.size <= MAX_ENVIRONMENT_ENTRIES) { "Too many environment entries" }
        environment.forEach { (key, value) ->
            require(ENV_KEY.matches(key)) { "Invalid environment key" }
            require(value.length <= MAX_ENVIRONMENT_VALUE && '\u0000' !in value) {
                "Invalid environment value"
            }
        }
    }

    companion object {
        private const val MAX_ARGUMENTS = 256
        private const val MAX_ARGUMENT_LENGTH = 8192
        private const val MAX_ENVIRONMENT_ENTRIES = 128
        private const val MAX_ENVIRONMENT_VALUE = 8192
        private const val MIN_TIMEOUT_MS = 1000L
        private const val MAX_TIMEOUT_MS = 30L * 60L * 1000L
        private val ENV_KEY = Regex("[A-Za-z_][A-Za-z0-9_]*")
    }
}

data class RuntimeCommandResult(
    val exitCode: Int?,
    val timedOut: Boolean,
    val stdout: String,
    val stderr: String
) {
    val succeeded: Boolean get() = !timedOut && exitCode == 0
}

interface RuntimeCommandExecutor {
    fun execute(command: RuntimeCommand): RuntimeCommandResult
}

/** Fail-closed executor used until the native Android process-loader module is integrated. */
class UnavailableRuntimeCommandExecutor : RuntimeCommandExecutor {
    override fun execute(command: RuntimeCommand): RuntimeCommandResult =
        RuntimeCommandResult(
            exitCode = null,
            timedOut = false,
            stdout = "",
            stderr = "Native Android runtime process loader is not installed"
        )
}
