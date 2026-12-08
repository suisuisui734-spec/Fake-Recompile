package org.fakerecompile.mediatek.backend.prefix

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Owns one isolated prefix directory per catalog game.
 *
 * Creating a directory is NOT equivalent to initializing a Wine prefix. The returned
 * state explicitly reports that wineboot/runtime initialization is still required.
 */
class GamePrefixStore(context: Context) {
    private val root = File(context.applicationContext.filesDir, "game-prefixes")
    private val locks = Array(64) { Any() }

    init {
        ensureDirectory(root)
    }

    fun inspect(gameId: Long): PrefixStatus = synchronized(lockFor(gameId)) {
        val prefix = prefixDirectory(gameId)
        when {
            !prefix.exists() -> PrefixStatus(gameId, prefix, PrefixState.MISSING)
            !prefix.isDirectory -> PrefixStatus(gameId, prefix, PrefixState.INVALID)
            File(prefix, "system.reg").isFile &&
                File(prefix, "user.reg").isFile &&
                File(prefix, "drive_c").isDirectory ->
                PrefixStatus(gameId, prefix, PrefixState.INITIALIZED)
            else -> PrefixStatus(gameId, prefix, PrefixState.INITIALIZATION_REQUIRED)
        }
    }

    /**
     * Creates a private, empty prefix workspace. A concrete Wine engine must run
     * wineboot and validate registry files before this prefix can be launched.
     */
    fun createWorkspace(gameId: Long): PrefixStatus = synchronized(lockFor(gameId)) {
        val prefix = prefixDirectory(gameId)
        if (prefix.exists()) return@synchronized inspectUnlocked(gameId, prefix)
        ensureDirectory(prefix)
        ensureDirectory(File(prefix, "drive_c"))
        ensureDirectory(File(prefix, "dosdevices"))
        ensureDirectory(File(prefix, "drive_c/windows"))
        ensureDirectory(File(prefix, "drive_c/users"))
        PrefixStatus(gameId, prefix, PrefixState.INITIALIZATION_REQUIRED)
    }

    fun delete(gameId: Long): Boolean = synchronized(lockFor(gameId)) {
        val prefix = prefixDirectory(gameId)
        if (!prefix.exists()) return@synchronized false
        deleteTree(prefix)
        true
    }

    private fun inspectUnlocked(gameId: Long, prefix: File): PrefixStatus =
        when {
            !prefix.isDirectory -> PrefixStatus(gameId, prefix, PrefixState.INVALID)
            File(prefix, "system.reg").isFile &&
                File(prefix, "user.reg").isFile &&
                File(prefix, "drive_c").isDirectory ->
                PrefixStatus(gameId, prefix, PrefixState.INITIALIZED)
            else -> PrefixStatus(gameId, prefix, PrefixState.INITIALIZATION_REQUIRED)
        }

    private fun prefixDirectory(gameId: Long): File {
        require(gameId > 0) { "Game id must be positive" }
        val candidate = File(root, "game-$gameId").canonicalFile
        require(candidate.parentFile == root.canonicalFile) { "Invalid prefix path" }
        return candidate
    }

    private fun lockFor(gameId: Long): Any {
        require(gameId > 0) { "Game id must be positive" }
        return locks[(gameId % locks.size).toInt()]
    }

    private fun ensureDirectory(directory: File) {
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Cannot create directory: ${directory.absolutePath}")
        }
        check(directory.isDirectory) { "Path is not a directory: ${directory.absolutePath}" }
    }

    private fun deleteTree(file: File) {
        if (file.isDirectory) {
            file.listFiles()?.forEach(::deleteTree)
        }
        if (!file.delete()) throw IOException("Cannot delete prefix entry: ${file.absolutePath}")
    }
}

enum class PrefixState {
    MISSING,
    INITIALIZATION_REQUIRED,
    INITIALIZED,
    INVALID
}

data class PrefixStatus(
    val gameId: Long,
    val directory: File,
    val state: PrefixState
)
