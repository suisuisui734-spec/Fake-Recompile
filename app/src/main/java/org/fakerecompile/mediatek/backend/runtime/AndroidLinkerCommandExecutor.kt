package org.fakerecompile.mediatek.backend.runtime

import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Executes an ARM64 Android ELF through Android's system dynamic linker.
 *
 * This mirrors the Android execution model used by Winlator-derived launchers:
 * the app starts /system/bin/linker64 (which is executable from the system partition),
 * and passes the app-private ARM64 runtime ELF as its program argument. It does not
 * attempt to execve an app-private ELF directly.
 *
 * This executor is for bounded setup commands such as wineboot. Long-running game
 * sessions need the separate process-session controller and must not use execute().
 */
class AndroidLinkerCommandExecutor(
    private val linker: File = File("/system/bin/linker64"),
    private val outputLimitChars: Int = DEFAULT_OUTPUT_LIMIT
) : RuntimeCommandExecutor {

    init {
        require(outputLimitChars in 1024..MAX_OUTPUT_LIMIT) { "Invalid output limit" }
    }

    override fun execute(command: RuntimeCommand): RuntimeCommandResult {
        if (!linker.isFile || !linker.canExecute()) {
            return failure("Android system linker is unavailable: ${linker.absolutePath}")
        }
        if (!command.executable.isFile || !command.executable.canRead()) {
            return failure("Runtime executable is missing or unreadable")
        }
        if (!command.workingDirectory.isDirectory) {
            return failure("Runtime working directory is missing")
        }

        val processBuilder = ProcessBuilder(
            buildList {
                add(linker.absolutePath)
                add(command.executable.absolutePath)
                addAll(command.arguments)
            }
        ).directory(command.workingDirectory)

        val environment = processBuilder.environment()
        environment.clear()
        environment.putAll(command.environment)

        val process = try {
            processBuilder.start()
        } catch (failure: Exception) {
            return failure("Cannot start runtime command: ${failure.message ?: failure.javaClass.simpleName}")
        }

        val stdout = BoundedCapture(outputLimitChars)
        val stderr = BoundedCapture(outputLimitChars)
        val stdoutThread = drain(process.inputStream, stdout, "runtime-stdout")
        val stderrThread = drain(process.errorStream, stderr, "runtime-stderr")

        var timedOut = false
        var exitCode: Int? = null
        try {
            if (process.waitFor(command.timeoutMs, TimeUnit.MILLISECONDS)) {
                exitCode = process.exitValue()
            } else {
                timedOut = true
                process.destroy()
                if (!process.waitFor(TERMINATE_GRACE_MS, TimeUnit.MILLISECONDS)) {
                    process.destroyForcibly()
                    process.waitFor(FORCE_TERMINATE_GRACE_MS, TimeUnit.MILLISECONDS)
                }
            }
        } catch (interrupted: InterruptedException) {
            process.destroyForcibly()
            Thread.currentThread().interrupt()
            return RuntimeCommandResult(
                exitCode = null,
                timedOut = false,
                stdout = stdout.value(),
                stderr = appendError(stderr.value(), "Command interrupted")
            )
        } finally {
            joinDrainer(stdoutThread)
            joinDrainer(stderrThread)
            runCatching { process.inputStream.close() }
            runCatching { process.errorStream.close() }
        }

        return RuntimeCommandResult(
            exitCode = exitCode,
            timedOut = timedOut,
            stdout = stdout.value(),
            stderr = if (timedOut) appendError(stderr.value(), "Command timed out") else stderr.value()
        )
    }

    private fun drain(input: InputStream, capture: BoundedCapture, threadName: String) =
        thread(start = true, isDaemon = true, name = threadName) {
            runCatching {
                InputStreamReader(input, Charsets.UTF_8).use { reader ->
                    val buffer = CharArray(2048)
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        capture.append(buffer, count)
                    }
                }
            }
        }

    private fun joinDrainer(worker: Thread) {
        try {
            worker.join(DRAINER_JOIN_MS)
            if (worker.isAlive) worker.interrupt()
        } catch (interrupted: InterruptedException) {
            worker.interrupt()
            Thread.currentThread().interrupt()
        }
    }

    private fun failure(message: String) = RuntimeCommandResult(
        exitCode = null,
        timedOut = false,
        stdout = "",
        stderr = message
    )

    private fun appendError(current: String, message: String): String =
        if (current.isBlank()) message else "$current\n$message"

    private class BoundedCapture(private val limit: Int) {
        private val buffer = StringBuilder(minOf(limit, 4096))
        private var truncated = false

        @Synchronized
        fun append(chars: CharArray, length: Int) {
            val remaining = limit - buffer.length
            if (remaining > 0) buffer.append(chars, 0, minOf(remaining, length))
            if (length > remaining) truncated = true
        }

        @Synchronized
        fun value(): String = if (truncated) {
            buffer.toString() + "\n[output truncated]"
        } else {
            buffer.toString()
        }
    }

    companion object {
        private const val DEFAULT_OUTPUT_LIMIT = 64 * 1024
        private const val MAX_OUTPUT_LIMIT = 1024 * 1024
        private const val TERMINATE_GRACE_MS = 500L
        private const val FORCE_TERMINATE_GRACE_MS = 1500L
        private const val DRAINER_JOIN_MS = 2000L
    }
}
