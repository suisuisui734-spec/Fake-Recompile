package org.fakerecompile.mediatek.backend.runtime

import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Long-running ARM64 processes are started via linker64; the target is normally Box64. */
class AndroidLinkerProcessController(
    private val linker: File = File("/system/bin/linker64")
) {
    fun start(command: RuntimeCommand): RuntimeProcessHandle {
        require(linker.isFile && linker.canExecute()) { "Android linker is unavailable" }
        require(command.executable.isFile && command.executable.canRead()) { "Runtime executable is missing" }
        require(command.workingDirectory.isDirectory) { "Working directory is missing" }
        val args = buildList {
            add(linker.absolutePath)
            add(command.executable.absolutePath)
            addAll(command.arguments)
        }
        val builder = ProcessBuilder(args).directory(command.workingDirectory)
        builder.environment().apply { clear(); putAll(command.environment) }
        return RuntimeProcessHandle(UUID.randomUUID().toString(), builder.start())
    }
}

class RuntimeProcessHandle internal constructor(
    val sessionId: String,
    private val process: Process
) {
    val isAlive: Boolean get() = process.isAlive

    fun awaitExit(timeoutMs: Long): Int? {
        require(timeoutMs >= 0)
        return if (process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) process.exitValue() else null
    }

    fun stop(gracePeriodMs: Long = 1500): Int? {
        require(gracePeriodMs in 0..30000)
        if (process.isAlive) {
            process.destroy()
            if (!process.waitFor(gracePeriodMs, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                process.waitFor(1500, TimeUnit.MILLISECONDS)
            }
        }
        return runCatching { process.exitValue() }.getOrNull()
    }
}
