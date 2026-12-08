package org.fakerecompile.mediatek.backend.runtime

import org.fakerecompile.mediatek.runtime.ComponentStatus
import org.fakerecompile.mediatek.runtime.RuntimeComponent
import org.fakerecompile.mediatek.runtime.RuntimeInspector
import java.io.File
import java.io.RandomAccessFile

/**
 * Performs structural checks on extracted runtime payloads.
 * This is deliberately stricter than checking whether a directory exists:
 * Box64 must be an AArch64 ELF, while Proton Wine and wineboot must be x86-64 ELF guests.
 */
class RuntimeInventory(private val runtimeRoot: File) {

    fun inspect(): RuntimeInventoryReport {
        val inspector = RuntimeInspector(runtimeRoot)
        val statuses = RuntimeComponent.entries.associateWith { component ->
            val status = inspector.inspect(component)
            val invalid = when (component) {
                RuntimeComponent.BOX64 -> listOf("bin/box64").filterNot { isElfMachine(File(runtimeRoot, "${component.directoryName}/$it"), EM_AARCH64) }
                RuntimeComponent.PROTON -> listOf("files/bin/wine", "files/bin/wineboot").filterNot { isElfMachine(File(runtimeRoot, "${component.directoryName}/$it"), EM_X86_64) }
                else -> emptyList()
            }
            status.copy(
                installed = status.installed && invalid.isEmpty(),
                missingFiles = status.missingFiles + invalid.map { "invalid ELF/ABI: $it" }
            )
        }
        return RuntimeInventoryReport(statuses)
    }

    private fun isElfMachine(file: File, expectedMachine: Int): Boolean {
        if (!file.isFile || file.length() < ELF_HEADER_SIZE || !file.canRead()) return false
        return runCatching {
            RandomAccessFile(file, "r").use { input ->
                val header = ByteArray(20)
                input.readFully(header)
                header[0] == 0x7f.toByte() &&
                    header[1] == 'E'.code.toByte() &&
                    header[2] == 'L'.code.toByte() &&
                    header[3] == 'F'.code.toByte() &&
                    header[4] == ELFCLASS64 &&
                    header[5] == ELFDATA2LSB &&
                    header[18] == expectedMachine.toByte() &&
                    header[19] == (expectedMachine ushr 8).toByte()
            }
        }.getOrDefault(false)
    }

    companion object {
        private const val ELF_HEADER_SIZE = 64L
        private const val ELFCLASS64: Byte = 2
        private const val ELFDATA2LSB: Byte = 1
        private const val EM_AARCH64 = 183
        private const val EM_X86_64 = 62
    }
}

data class RuntimeInventoryReport(
    val components: Map<RuntimeComponent, ComponentStatus>
) {
    fun isInstalled(component: RuntimeComponent): Boolean =
        components[component]?.installed == true

    fun missingComponents(): List<RuntimeComponent> =
        components.filterValues { !it.installed }.keys.toList()

    val canAttemptWindowsLaunch: Boolean
        get() = isInstalled(RuntimeComponent.BOX64) && isInstalled(RuntimeComponent.PROTON)
}
