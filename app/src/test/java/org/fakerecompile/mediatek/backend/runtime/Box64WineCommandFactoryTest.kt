package org.fakerecompile.mediatek.backend.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class Box64WineCommandFactoryTest {
    @Test
    fun buildsWineCommandWithBox64AsHostExecutable() {
        val root = Files.createTempDirectory("box64-wine-layout").toFile()
        try {
            val box64 = File(root, "box64/bin/box64").apply { parentFile.mkdirs(); writeText("box64") }
            val wine = File(root, "proton/files/bin/wine").apply { parentFile.mkdirs(); writeText("wine") }
            File(root, "proton/files/bin/wineboot").writeText("wineboot")
            val game = File(root, "game.exe").apply { writeText("MZ") }
            val prefix = File(root, "prefix").apply { mkdir() }
            val home = File(root, "home").apply { mkdir() }
            val temp = File(root, "tmp").apply { mkdir() }
            val working = File(root, "working").apply { mkdir() }
            val factory = Box64WineCommandFactory(
                ProtonRuntimeLayout(root), home, temp
            )

            val command = factory.launch(game, prefix, working)
            assertEquals(box64.canonicalFile, command.executable.canonicalFile)
            assertEquals(wine.canonicalPath, command.arguments.first())
            assertEquals(game.canonicalPath, command.arguments.last())
            assertEquals(prefix.absolutePath, command.environment["WINEPREFIX"])
            assertTrue(command.environment["BOX64_DYNAREC"] == "1")
        } finally {
            root.deleteRecursively()
        }
    }
}
