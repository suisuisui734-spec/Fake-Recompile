package org.fakerecompile.mediatek.backend.runtime

import java.io.File

/**
 * Builds commands for the supported architecture chain:
 * Android linker64 -> ARM64 Box64 -> x86-64 Proton/Wine -> Windows PE executable.
 *
 * Game executables must already be staged into app-private storage. SAF URIs are not
 * Linux paths and must never be passed directly to Wine.
 */
class Box64WineCommandFactory(
    private val layout: ProtonRuntimeLayout,
    private val homeDirectory: File,
    private val temporaryDirectory: File
) {
    fun wineboot(prefixDirectory: File): RuntimeCommand =
        command(
            guestExecutable = layout.winebootExecutable,
            arguments = listOf("--init"),
            prefixDirectory = prefixDirectory,
            workingDirectory = layout.protonRoot
        )

    fun launch(
        gameExecutable: File,
        prefixDirectory: File,
        workingDirectory: File
    ): RuntimeCommand {
        require(gameExecutable.isFile && gameExecutable.canRead()) {
            "Staged Windows executable is missing or unreadable"
        }
        require(gameExecutable.extension.equals("exe", ignoreCase = true)) {
            "Selected game entry point must be an .exe file"
        }
        require(workingDirectory.isDirectory) { "Game working directory is missing" }
        return command(
            guestExecutable = layout.wineExecutable,
            arguments = listOf(gameExecutable.absolutePath),
            prefixDirectory = prefixDirectory,
            workingDirectory = workingDirectory
        )
    }

    private fun command(
        guestExecutable: File,
        arguments: List<String>,
        prefixDirectory: File,
        workingDirectory: File
    ): RuntimeCommand {
        require(layout.validate().valid) {
            "Runtime payload is incomplete: ${layout.validate().missingFiles.joinToString()}"
        }
        require(prefixDirectory.isDirectory) { "Wine prefix directory is missing" }
        require(homeDirectory.isDirectory) { "Runtime HOME directory is missing" }
        require(temporaryDirectory.isDirectory) { "Runtime temporary directory is missing" }

        val guestLibraryPath = layout.guestLibraryDirectories.joinToString(File.pathSeparator) {
            it.absolutePath
        }
        val environment = linkedMapOf(
            "HOME" to homeDirectory.absolutePath,
            "USER" to "app",
            "TMPDIR" to temporaryDirectory.absolutePath,
            "PATH" to listOf(
                File(layout.protonRoot, "files/bin").absolutePath,
                "/system/bin",
                "/system/xbin"
            ).joinToString(File.pathSeparator),
            "WINEPREFIX" to prefixDirectory.absolutePath,
            "WINEARCH" to "win64",
            "WINEDEBUG" to "-all",
            "BOX64_NOBANNER" to "1",
            "BOX64_DYNAREC" to "1",
            "BOX64_LD_LIBRARY_PATH" to guestLibraryPath
        )
        return RuntimeCommand(
            executable = layout.box64Executable,
            arguments = listOf(guestExecutable.absolutePath) + arguments,
            workingDirectory = workingDirectory,
            environment = environment,
            timeoutMs = GAME_COMMAND_TIMEOUT_MS
        )
    }

    companion object {
        private const val GAME_COMMAND_TIMEOUT_MS = 30L * 60L * 1000L
    }
}
