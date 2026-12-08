package org.fakerecompile.mediatek.runtime

import java.io.File
import java.util.concurrent.TimeUnit

data class RuntimeExecutionResult(
    val started: Boolean,
    val exitCode: Int?,
    val output: String,
    val timedOut: Boolean,
    val error: String? = null
)

class RuntimeExecutionProbe(
    private val runtimeRoot: File,
    private val outputDirectory: File
) {
    fun checkBox64Version(timeoutSeconds: Long = 8): RuntimeExecutionResult {
        require(timeoutSeconds in 1..30) { "Timeout must be between 1 and 30 seconds" }
        val executable = File(runtimeRoot, "box64/bin/box64")
        val canonicalRoot = runtimeRoot.canonicalFile.toPath()
        val canonicalExecutable = executable.canonicalFile.toPath()
        if (!canonicalExecutable.startsWith(canonicalRoot) || !executable.isFile) {
            return RuntimeExecutionResult(false, null, "", false, "Box64 payload is not installed")
        }
        if (!executable.canExecute()) {
            return RuntimeExecutionResult(false, null, "", false, "Box64 file is not executable")
        }
        if (!outputDirectory.exists() && !outputDirectory.mkdirs()) {
            return RuntimeExecutionResult(false, null, "", false, "Cannot create diagnostic output directory")
        }

        val outputFile = File.createTempFile("box64-probe-", ".log", outputDirectory)
        return try {
            val process = ProcessBuilder(executable.absolutePath, "--version")
                .directory(executable.parentFile)
                .redirectErrorStream(true)
                .redirectOutput(outputFile)
                .start()
            val completed = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!completed) {
                process.destroy()
                if (!process.waitFor(500, TimeUnit.MILLISECONDS)) process.destroyForcibly()
                RuntimeExecutionResult(
                    started = true,
                    exitCode = null,
                    output = readOutput(outputFile),
                    timedOut = true,
                    error = "Box64 did not exit before timeout"
                )
            } else {
                RuntimeExecutionResult(
                    started = true,
                    exitCode = process.exitValue(),
                    output = readOutput(outputFile),
                    timedOut = false
                )
            }
        } catch (failure: Exception) {
            RuntimeExecutionResult(
                started = false,
                exitCode = null,
                output = readOutput(outputFile),
                timedOut = false,
                error = failure.javaClass.simpleName + ": " + (failure.message ?: "execution failed")
            )
        } finally {
            outputFile.delete()
        }
    }

    private fun readOutput(file: File): String =
        runCatching { file.readText(Charsets.UTF_8).take(4000).trim() }.getOrDefault("")
}
