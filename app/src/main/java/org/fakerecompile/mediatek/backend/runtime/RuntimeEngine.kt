package org.fakerecompile.mediatek.backend.runtime

import org.fakerecompile.mediatek.backend.model.GameRecord

/**
 * Boundary between app orchestration and a concrete Android-compatible Wine/Proton + Box64
 * implementation. Runtime-specific command construction belongs in an adapter, not the UI.
 */
interface RuntimeEngine {
    fun inspect(game: GameRecord): RuntimeCheck
    fun prepare(game: GameRecord): RuntimePreparation
    fun launch(game: GameRecord): RuntimeSession
    fun stop(session: RuntimeSession)
}

data class RuntimeCheck(
    val ready: Boolean,
    val runtimeId: String,
    val missingRequirements: List<String> = emptyList(),
    val explanation: String? = null
)

data class RuntimePreparation(
    val ready: Boolean,
    val prefixPath: String? = null,
    val explanation: String? = null
)

data class RuntimeSession(
    val sessionId: String,
    val processId: Long?,
    val startedAtEpochMs: Long,
    val runtimeId: String
) {
    init {
        require(sessionId.isNotBlank())
        require(startedAtEpochMs > 0)
        require(runtimeId.isNotBlank())
    }
}

sealed interface LaunchState {
    data object Idle : LaunchState
    data class Preparing(val gameId: Long) : LaunchState
    data class Running(val gameId: Long, val session: RuntimeSession) : LaunchState
    data class Stopping(val gameId: Long) : LaunchState
    data class Stopped(val gameId: Long) : LaunchState
    data class Failed(val gameId: Long, val reason: String) : LaunchState
}
