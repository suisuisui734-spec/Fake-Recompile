package org.fakerecompile.mediatek.backend

import android.content.Context
import org.fakerecompile.mediatek.backend.diagnostics.DeviceCompatibilityInspector
import org.fakerecompile.mediatek.backend.diagnostics.GraphicsDiagnostics
import org.fakerecompile.mediatek.backend.diagnostics.GraphicsReport
import org.fakerecompile.mediatek.backend.diagnostics.DeviceCompatibilityReport
import org.fakerecompile.mediatek.backend.launch.LaunchCoordinator
import org.fakerecompile.mediatek.backend.prefix.GamePrefixStore
import org.fakerecompile.mediatek.backend.prefix.WinePrefixInitializer
import org.fakerecompile.mediatek.backend.runtime.AndroidLinkerCommandExecutor
import org.fakerecompile.mediatek.backend.runtime.AndroidLinkerProcessController
import org.fakerecompile.mediatek.backend.runtime.Box64WineCommandFactory
import org.fakerecompile.mediatek.backend.runtime.ProtonRuntimeLayout
import org.fakerecompile.mediatek.backend.runtime.RuntimeEngine
import org.fakerecompile.mediatek.backend.runtime.RuntimeInventory
import org.fakerecompile.mediatek.backend.runtime.RuntimeInventoryReport
import org.fakerecompile.mediatek.backend.store.GameCatalogDatabase
import org.fakerecompile.mediatek.backend.validation.GameExecutableValidator
import org.fakerecompile.mediatek.runtime.RuntimePaths
import java.io.Closeable
import java.io.File

/**
 * Application-scoped composition root for the GameNative-inspired backend.
 * UI code talks to this facade rather than constructing storage/runtime classes itself.
 */
class GameBackend(
    context: Context,
    runtimeEngine: RuntimeEngine? = null
) : Closeable {
    private val appContext = context.applicationContext
    private val runtimeRoot = RuntimePaths(appContext).root

    val catalog = GameCatalogDatabase(appContext)
    val prefixes = GamePrefixStore(appContext)
    val executableValidator = GameExecutableValidator(appContext)
    val graphics = GraphicsDiagnostics()
    val runtimeLayout = ProtonRuntimeLayout(runtimeRoot)
    val commandExecutor = AndroidLinkerCommandExecutor()
    val processController = AndroidLinkerProcessController()
    val runtimeCommands: Box64WineCommandFactory by lazy {
        val home = File(appContext.filesDir, "runtime-home").apply { mkdirs() }
        val temporary = File(appContext.cacheDir, "runtime-tmp").apply { mkdirs() }
        Box64WineCommandFactory(runtimeLayout, home, temporary)
    }
    val prefixInitializer: WinePrefixInitializer by lazy {
        WinePrefixInitializer(commandExecutor, runtimeCommands)
    }
    val launches: LaunchCoordinator? = runtimeEngine?.let { engine -> LaunchCoordinator(engine) }

    fun inspectRuntimes(): RuntimeInventoryReport =
        RuntimeInventory(runtimeRoot).inspect()

    fun inspectGraphics(): GraphicsReport = graphics.inspect()

    fun inspectDevice(): DeviceCompatibilityReport =
        DeviceCompatibilityInspector(appContext).inspect(inspectRuntimes())

    override fun close() {
        launches?.close()
        catalog.close()
    }
}
