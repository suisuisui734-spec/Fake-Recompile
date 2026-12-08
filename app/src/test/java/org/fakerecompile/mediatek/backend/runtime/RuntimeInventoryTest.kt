package org.fakerecompile.mediatek.backend.runtime

import org.fakerecompile.mediatek.runtime.RuntimeComponent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class RuntimeInventoryTest {
    @Test
    fun rejectsMissingRuntimePayloads() {
        val root = Files.createTempDirectory("runtime-inventory").toFile()
        try {
            val report = RuntimeInventory(root).inspect()
            assertFalse(report.isInstalled(RuntimeComponent.BOX64))
            assertFalse(report.canAttemptWindowsLaunch)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun acceptsArm64ElfBox64AndWineWhenRequiredFilesExist() {
        val root = Files.createTempDirectory("runtime-inventory").toFile()
        try {
            writeElf(File(root, "box64/bin/box64"))
            File(root, "proton/proton").apply {
                parentFile?.mkdirs()
                writeText("#!/system/bin/sh\nexit 0\n")
            }
            writeElf(File(root, "proton/files/bin/wine"), 62)
            writeElf(File(root, "proton/files/bin/wineboot"), 62)

            val report = RuntimeInventory(root).inspect()
            assertTrue(report.isInstalled(RuntimeComponent.BOX64))
            assertTrue(report.isInstalled(RuntimeComponent.PROTON))
            assertTrue(report.canAttemptWindowsLaunch)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsWrongElfMachine() {
        val root = Files.createTempDirectory("runtime-inventory").toFile()
        try {
            val binary = File(root, "box64/bin/box64")
            binary.parentFile?.mkdirs()
            val header = ByteArray(64)
            header[0] = 0x7f
            header[1] = 'E'.code.toByte()
            header[2] = 'L'.code.toByte()
            header[3] = 'F'.code.toByte()
            header[4] = 2
            header[5] = 1
            header[18] = 0x3e
            binary.writeBytes(header)

            val report = RuntimeInventory(root).inspect()
            assertFalse(report.isInstalled(RuntimeComponent.BOX64))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun writeElf(file: File, machine: Int = 183) {
        file.parentFile?.mkdirs()
        val header = ByteArray(64)
        header[0] = 0x7f
        header[1] = 'E'.code.toByte()
        header[2] = 'L'.code.toByte()
        header[3] = 'F'.code.toByte()
        header[4] = 2
        header[5] = 1
        header[18] = machine.toByte()
        header[19] = (machine ushr 8).toByte()
        file.writeBytes(header)
    }
}
