package org.fakerecompile.mediatek.backend.launch

import android.os.Handler
import android.os.Looper
import org.fakerecompile.mediatek.backend.model.GameRecord
import org.fakerecompile.mediatek.backend.runtime.LaunchState
import org.fakerecompile.mediatek.backend.runtime.RuntimeEngine
import org.fakerecompile.mediatek.backend.runtime.RuntimeSession
import java.io.Closeable
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Serializes launch/stop operations and publishes state changes on the main thread.
 * A concrete Android-compatible RuntimeEngine must be supplied by the application.
 */
class LaunchCoordinator(
    private val engine: RuntimeEngine,
    private val worker: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "game-launch-coordinator").apply { isDaemon = true }
    },
    private val mainHandler: Handler = Handler(Looper.getMainLooper())
) : Closeable {

    fun interface Listener {
        fun onStateChanged(state: LaunchState)
    }

    private val state = AtomicReference<LaunchState>(LaunchState.Idle)
    private val stopRequested = AtomicBoolean(false)
    private val listeners = CopyOnWriteArraySet<Listener>()
    private val closed = AtomicBoolean(false)
    private val lifecycleLock = Any()
    @Volatile private var activeSession: RuntimeSession? = null

    fun currentState(): LaunchState = state.get()

    fun addListener(listener: Listener) {
        if (closed.get()) return
        listeners.add(listener)
        dispatch(listener, state.get())
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    fun launch(game: GameRecord): Boolean {
        val valid = runCatching { game.validate() }.getOrElse {
            publish(LaunchState.Failed(game.id, it.message ?: "Invalid game record"))
            return false
        }
        if (valid.id <= 0) {
            publish(LaunchState.Failed(valid.id, "Save the game record before launching"))
            return false
        }

        synchronized(lifecycleLock) {
            if (closed.get()) return false
            val previous = state.get()
            if (previous is LaunchState.Preparing ||
                previous is LaunchState.Running ||
                previous is LaunchState.Stopping
            ) return false
            stopRequested.set(false)
            state.set(LaunchState.Preparing(valid.id))
            notifyListeners(LaunchState.Preparing(valid.id))
            return enqueueLocked {
                runLaunch(valid)
            }.also { accepted ->
                if (!accepted) publish(LaunchState.Failed(valid.id, "Launch worker is unavailable"))
            }
        }
    }

    private fun runLaunch(game: GameRecord) {
        try {
            val check = engine.inspect(game)
            if (!check.ready) {
                fail(game.id, check.explanation
                    ?: check.missingRequirements.joinToString().ifBlank { "Runtime is not ready" })
                return
            }
            if (stopRequested.get() || closed.get()) {
                publish(LaunchState.Stopped(game.id))
                return
            }

            val preparation = engine.prepare(game)
            if (!preparation.ready) {
                fail(game.id, preparation.explanation ?: "Runtime preparation failed")
                return
            }
            if (stopRequested.get() || closed.get()) {
                publish(LaunchState.Stopped(game.id))
                return
            }

            val session = engine.launch(game)
            activeSession = session
            if (stopRequested.get() || closed.get()) {
                publish(LaunchState.Stopping(game.id))
                engine.stop(session)
                activeSession = null
                publish(LaunchState.Stopped(game.id))
            } else {
                publish(LaunchState.Running(game.id, session))
            }
        } catch (failure: Exception) {
            fail(game.id, failure.message ?: failure.javaClass.simpleName)
        }
    }

    fun stop(): Boolean {
        synchronized(lifecycleLock) {
            if (closed.get()) return false
            return when (val current = state.get()) {
                is LaunchState.Preparing -> {
                    stopRequested.set(true)
                    publish(LaunchState.Stopping(current.gameId))
                    true
                }
                is LaunchState.Running -> {
                    if (!state.compareAndSet(current, LaunchState.Stopping(current.gameId))) {
                        return false
                    }
                    notifyListeners(LaunchState.Stopping(current.gameId))
                    enqueueLocked {
                        val result = runCatching {
                            activeSession?.let(engine::stop)
                        }
                        activeSession = null
                        result.fold(
                            { publish(LaunchState.Stopped(current.gameId)) },
                            { fail(current.gameId, it.message ?: "Failed to stop game") }
                        )
                    }.also { accepted ->
                        if (!accepted) fail(current.gameId, "Stop worker is unavailable")
                    }
                }
                else -> false
            }
        }
    }

    private fun enqueueLocked(task: () -> Unit): Boolean =
        try {
            worker.execute(task)
            true
        } catch (_: RejectedExecutionException) {
            false
        }

    private fun fail(gameId: Long, reason: String) {
        publish(LaunchState.Failed(gameId, reason.take(1000)))
    }

    private fun publish(next: LaunchState) {
        state.set(next)
        notifyListeners(next)
    }

    private fun notifyListeners(value: LaunchState) {
        listeners.forEach { dispatch(it, value) }
    }

    private fun dispatch(listener: Listener, value: LaunchState) {
        mainHandler.post {
            if (!closed.get() && listeners.contains(listener)) listener.onStateChanged(value)
        }
    }

    override fun close() {
        synchronized(lifecycleLock) {
            if (!closed.compareAndSet(false, true)) return
            stopRequested.set(true)
            val session = activeSession
            if (session != null) {
                enqueueLocked { runCatching { engine.stop(session) } }
            }
            activeSession = null
            listeners.clear()
            worker.shutdown()
        }
    }
}
