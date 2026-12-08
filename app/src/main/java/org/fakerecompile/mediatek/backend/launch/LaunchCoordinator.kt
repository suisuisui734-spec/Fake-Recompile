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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Serializes launch/stop operations and publishes state changes on the main thread.
 * The coordinator does not invent a runtime command: a concrete RuntimeEngine must be supplied.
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
    @Volatile private var activeSession: RuntimeSession? = null

    fun currentState(): LaunchState = state.get()

    fun addListener(listener: Listener) {
        listeners.add(listener)
        dispatch(listener, state.get())
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    fun launch(game: GameRecord): Boolean {
        if (closed.get()) return false
        val valid = runCatching { game.validate() }.getOrElse {
            publish(LaunchState.Failed(game.id, it.message ?: "Invalid game record"))
            return false
        }
        if (valid.id <= 0) {
            publish(LaunchState.Failed(valid.id, "Save the game record before launching"))
            return false
        }

        while (true) {
            val previous = state.get()
            if (previous is LaunchState.Preparing ||
                previous is LaunchState.Running ||
                previous is LaunchState.Stopping
            ) return false
            if (state.compareAndSet(previous, LaunchState.Preparing(valid.id))) break
        }

        stopRequested.set(false)
        publish(LaunchState.Preparing(valid.id))
        worker.execute {
            try {
                val check = engine.inspect(valid)
                if (!check.ready) {
                    fail(valid.id, check.explanation
                        ?: check.missingRequirements.joinToString().ifBlank { "Runtime is not ready" })
                    return@execute
                }
                if (stopRequested.get() || closed.get()) {
                    publish(LaunchState.Stopped(valid.id))
                    return@execute
                }

                val preparation = engine.prepare(valid)
                if (!preparation.ready) {
                    fail(valid.id, preparation.explanation ?: "Runtime preparation failed")
                    return@execute
                }
                if (stopRequested.get() || closed.get()) {
                    publish(LaunchState.Stopped(valid.id))
                    return@execute
                }

                val session = engine.launch(valid)
                activeSession = session
                if (stopRequested.get() || closed.get()) {
                    publish(LaunchState.Stopping(valid.id))
                    runCatching { engine.stop(session) }
                    activeSession = null
                    publish(LaunchState.Stopped(valid.id))
                } else {
                    publish(LaunchState.Running(valid.id, session))
                }
            } catch (failure: Throwable) {
                fail(valid.id, failure.message ?: failure.javaClass.simpleName)
            }
        }
        return true
    }

    fun stop(): Boolean {
        if (closed.get()) return false
        return when (val current = state.get()) {
            is LaunchState.Preparing -> {
                stopRequested.set(true)
                publish(LaunchState.Stopping(current.gameId))
                true
            }
            is LaunchState.Running -> {
                if (!state.compareAndSet(current, LaunchState.Stopping(current.gameId))) {
                    return stop()
                }
                publish(LaunchState.Stopping(current.gameId))
                worker.execute {
                    val session = activeSession
                    val result = runCatching { if (session != null) engine.stop(session) }
                    activeSession = null
                    result.fold(
                        { publish(LaunchState.Stopped(current.gameId)) },
                        { fail(current.gameId, it.message ?: "Failed to stop game") }
                    )
                }
                true
            }
            else -> false
        }
    }

    private fun fail(gameId: Long, reason: String) {
        publish(LaunchState.Failed(gameId, reason.take(1000)))
    }

    private fun publish(next: LaunchState) {
        state.set(next)
        listeners.forEach { dispatch(it, next) }
    }

    private fun dispatch(listener: Listener, value: LaunchState) {
        mainHandler.post {
            if (!closed.get() && listeners.contains(listener)) listener.onStateChanged(value)
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        stopRequested.set(true)
        val session = activeSession
        if (session != null) {
            worker.execute { runCatching { engine.stop(session) } }
        }
        activeSession = null
        listeners.clear()
        worker.shutdown()
    }
}
