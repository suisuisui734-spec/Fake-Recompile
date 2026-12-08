package org.fakerecompile.mediatek.backend.runtime

import java.io.File

/** Canonical paths for the separated Box64 and x86-64 Proton/Wine payloads. */
class ProtonRuntimeLayout(runtimeRoot: File) {
    val root: File = runtimeRoot.canonicalFile
    val box64Root = child("box64")
    val box64Executable = child("box64/bin/box64")
    val protonRoot = child("proton")
    val protonLauncher = child("proton/proton")
    val wineExecutable = child("proton/files/bin/wine")
    val winebootExecutable = child("proton/files/bin/wineboot")

    val guestLibraryDirectories: List<File> = listOf(
        child("proton/files/lib/x86_64-linux-gnu"),
        child("proton/files/lib64"),
        child("proton/files/lib")
    ).filter { it.isDirectory }

    fun validate(): RuntimeLayoutValidation {
        val missing = listOf(
            "box64/bin/box64" to box64Executable,
            "proton/files/bin/wine" to wineExecutable,
            "proton/files/bin/wineboot" to winebootExecutable
        ).filterNot { (_, file) -> file.isFile && file.canRead() }.map { it.first }
        return RuntimeLayoutValidation(missing.isEmpty(), missing)
    }

    private fun child(relative: String): File {
        val file = File(root, relative).canonicalFile
        require(file.toPath().startsWith(root.toPath())) { "Runtime path escapes runtime root" }
        return file
    }
}

data class RuntimeLayoutValidation(
    val valid: Boolean,
    val missingFiles: List<String>
)
