package org.fakerecompile.mediatek.runtime

import java.io.File

enum class RuntimeComponent(val directoryName: String, val requiredFiles: List<String>) {
    BOX64("box64", listOf("bin/box64")),
    PROTON("proton", listOf("proton", "files/bin/wine", "files/bin/wineboot")),
    DXVK("dxvk", listOf("x64/dxgi.dll", "x64/d3d11.dll")),
    VKD3D("vkd3d", listOf("x64/d3d12.dll"))
}

data class ComponentStatus(
    val component: RuntimeComponent,
    val installed: Boolean,
    val missingFiles: List<String>
)

class RuntimeInspector(private val runtimeRoot: File) {
    fun inspect(component: RuntimeComponent): ComponentStatus {
        val componentRoot = File(runtimeRoot, component.directoryName)
        val missing = component.requiredFiles.filter { relative ->
            val candidate = File(componentRoot, relative)
            !candidate.isFile || candidate.length() <= 0L
        }
        return ComponentStatus(
            component = component,
            installed = componentRoot.isDirectory && missing.isEmpty(),
            missingFiles = missing
        )
    }

    fun inspectAll(): List<ComponentStatus> =
        RuntimeComponent.entries.map(::inspect)
}
