package org.fakerecompile.mediatek.backend.diagnostics

import org.fakerecompile.mediatek.VulkanNative

/**
 * Converts the native Vulkan probe's diagnostic output into structured, conservative
 * capability facts. Presence of an extension is not treated as proof that a Windows
 * game or a particular DXVK/VKD3D version will work.
 */
class GraphicsDiagnostics(
    private val probe: () -> String = VulkanNative::probe
) {
    fun inspect(): GraphicsReport {
        val raw = runCatching(probe).getOrElse {
            "Vulkan probe failed: ${it.javaClass.simpleName}"
        }
        val devices = raw.split(Regex("(?=\\[GPU [0-9]+\\])"))
            .filter { it.startsWith("[GPU ") }
            .mapNotNull(::parseDevice)
        return GraphicsReport(
            vulkanAvailable = raw.contains("Vulkan loader: available"),
            devices = devices,
            diagnostic = if (devices.isEmpty()) raw.take(MAX_DIAGNOSTIC_LENGTH) else null
        )
    }

    private fun parseDevice(section: String): GraphicsDevice? {
        val name = lineValue(section, "Name:") ?: return null
        val api = lineValue(section, "API:")
        val extensions = listOf(
            "VK_KHR_swapchain",
            "VK_KHR_maintenance1",
            "VK_KHR_timeline_semaphore",
            "VK_EXT_descriptor_indexing",
            "VK_KHR_shader_float16_int8",
            "VK_EXT_memory_budget"
        ).filter { section.contains("$it=yes") }.toSet()
        return GraphicsDevice(
            name = name,
            type = lineValue(section, "Type:") ?: "unknown",
            apiVersion = api,
            isMali = name.contains("Mali", ignoreCase = true),
            vendorId = lineValue(section, "Vendor ID:"),
            extensions = extensions,
            hasGraphicsQueue = Regex("graphics=1").containsMatchIn(section),
            hasComputeQueue = Regex("compute=1").containsMatchIn(section)
        )
    }

    private fun lineValue(section: String, prefix: String): String? =
        section.lineSequence().firstOrNull { it.startsWith(prefix) }
            ?.removePrefix(prefix)?.trim()?.takeIf { it.isNotEmpty() }

    companion object {
        private const val MAX_DIAGNOSTIC_LENGTH = 4000
    }
}

data class GraphicsReport(
    val vulkanAvailable: Boolean,
    val devices: List<GraphicsDevice>,
    val diagnostic: String?
)

data class GraphicsDevice(
    val name: String,
    val type: String,
    val apiVersion: String?,
    val isMali: Boolean,
    val vendorId: String?,
    val extensions: Set<String>,
    val hasGraphicsQueue: Boolean,
    val hasComputeQueue: Boolean
)
