package org.fakerecompile.mediatek.backend.model

/**
 * Persistent reference to a game owned and selected by the user.
 *
 * SAF URIs are retained instead of assuming that a game lives at a filesystem path.
 */
data class GameRecord(
    val id: Long = 0,
    val title: String,
    val executableUri: String,
    val installLocationUri: String? = null,
    val launchArguments: String = "",
    val runtimeId: String = "default",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun validate(): GameRecord {
        require(id >= 0) { "Game id cannot be negative" }
        require(title.isNotBlank() && title.length <= MAX_TITLE_LENGTH) { "Invalid game title" }
        require(executableUri.isNotBlank() && executableUri.length <= MAX_URI_LENGTH) {
            "Executable URI is missing or too long"
        }
        require(launchArguments.length <= MAX_ARGUMENT_LENGTH) { "Launch arguments are too long" }
        require(runtimeId.matches(Regex("[A-Za-z0-9._-]{1,64}"))) { "Invalid runtime id" }
        require(createdAtEpochMs > 0 && updatedAtEpochMs >= createdAtEpochMs) {
            "Invalid game timestamps"
        }
        return this
    }

    companion object {
        const val MAX_TITLE_LENGTH = 160
        const val MAX_URI_LENGTH = 8192
        const val MAX_ARGUMENT_LENGTH = 8192
    }
}
