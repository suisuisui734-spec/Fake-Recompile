package org.fakerecompile.mediatek.backend.prefix

import org.fakerecompile.mediatek.backend.runtime.RuntimeCommand
import org.fakerecompile.mediatek.backend.runtime.RuntimeCommandExecutor
import org.fakerecompile.mediatek.backend.runtime.RuntimeCommandResult
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class WinePrefixInitializerTest {
    @Test
    fun failsWhenNativeExecutorIsUnavailable() {
        val root = Files.createTempDirectory("wine-prefix-test").toFile()
        try {
            val runtime = File(root, "runtime").apply { mkdirs() }
            val prefix = File(root, "prefix").apply { mkdirs() }
            val initializer = WinePrefixInitializer(
                executor = object : RuntimeCommandExecutor {
                    override fun execute(command: RuntimeCommand) =
                        RuntimeCommandResult(null, false, "", "loader unavailable")
                },
                box64Executable = File(runtime, "box64"),
                winebootExecutable = File(runtime, "wineboot"),
                workingDirectory = runtime
            )
            val result = initializer.initialize(1, prefix)
            assertFalse(result.initialized)
            assertTrue(result.reason!!.contains("loader unavailable"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun onlyReportsInitializedAfterRegistryFilesExist() {
        val root = Files.createTempDirectory("wine-prefix-test").toFile()
        try {
            val runtime = File(root, "runtime").apply { mkdirs() }
            val prefix = File(root, "prefix").apply { mkdirs() }
            val initializer = WinePrefixInitializer(
                executor = object : RuntimeCommandExecutor {
                    override fun execute(command: RuntimeCommand) =
                        RuntimeCommandResult(0, false, "", "")
                },
                wineExecutable = File(runtime, "wine"),
                workingDirectory = runtime
            )
            assertFalse(initializer.initialize(1, prefix).initialized)
            File(prefix, "system.reg").writeText("registry")
            File(prefix, "user.reg").writeText("registry")
            File(prefix, "drive_c").mkdir()
            assertTrue(initializer.initialize(1, prefix).initialized)
        } finally {
            root.deleteRecursively()
        }
    }
}
