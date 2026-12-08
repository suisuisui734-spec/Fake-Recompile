package org.fakerecompile.mediatek.backend.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AndroidLinkerCommandExecutorTest {
    @Test
    fun startsRuntimeThroughInjectedSystemLinkerAndCapturesOutput() {
        val root = Files.createTempDirectory("linker-executor").toFile()
        try {
            val script = File(root, "guest-tool").apply {
                writeText("#!/bin/sh\nprintf '%s' \"$GREETING\"\n")
                setExecutable(true)
            }
            val result = AndroidLinkerCommandExecutor(File("/bin/sh")).execute(
                RuntimeCommand(
                    executable = script,
                    arguments = emptyList(),
                    workingDirectory = root,
                    environment = mapOf("GREETING" to "hello"),
                    timeoutMs = 5000
                )
            )
            assertEquals(0, result.exitCode)
            assertTrue(result.succeeded)
            assertEquals("hello", result.stdout)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsMissingSystemLinker() {
        val root = Files.createTempDirectory("linker-executor").toFile()
        try {
            val tool = File(root, "tool").apply { writeText("unused") }
            val result = AndroidLinkerCommandExecutor(File(root, "missing-linker")).execute(
                RuntimeCommand(tool, emptyList(), root, emptyMap(), 5000)
            )
            assertTrue(result.stderr.contains("linker is unavailable"))
        } finally {
            root.deleteRecursively()
        }
    }
}
