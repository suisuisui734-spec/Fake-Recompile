package org.fakerecompile.mediatek.backend.prefix

import org.fakerecompile.mediatek.backend.runtime.Box64WineCommandFactory
import org.fakerecompile.mediatek.backend.runtime.ProtonRuntimeLayout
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
        val root = createRuntimeTree()
        try {
            val prefix = File(root, "prefix").apply { mkdirs() }
            val initializer = WinePrefixInitializer(
                executor = object : RuntimeCommandExecutor {
                    override fun execute(command: RuntimeCommand) =
                        RuntimeCommandResult(null, false, "", "loader unavailable")
                },
                commands = commandFactory(root)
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
        val root = createRuntimeTree()
        try {
            val prefix = File(root, "prefix").apply { mkdirs() }
            val initializer = WinePrefixInitializer(
                executor = object : RuntimeCommandExecutor {
                    override fun execute(command: RuntimeCommand) =
                        RuntimeCommandResult(0, false, "", "")
                },
                commands = commandFactory(root)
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

    private fun createRuntimeTree(): File {
        val root = Files.createTempDirectory("wine-prefix-test").toFile()
        File(root, "box64/bin/box64").apply { parentFile.mkdirs(); writeText("box64") }
        File(root, "proton/files/bin/wine").apply { parentFile.mkdirs(); writeText("wine") }
        File(root, "proton/files/bin/wineboot").writeText("wineboot")
        File(root, "home").mkdirs()
        File(root, "tmp").mkdirs()
        return root
    }

    private fun commandFactory(root: File) = Box64WineCommandFactory(
        ProtonRuntimeLayout(root),
        File(root, "home"),
        File(root, "tmp")
    )
}
