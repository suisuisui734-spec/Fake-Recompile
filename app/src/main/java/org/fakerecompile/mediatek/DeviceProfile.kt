package org.fakerecompile.mediatek

import android.content.Context
import android.os.Build
import android.hardware.vulkan.VulkanHardwareLevel
import android.hardware.vulkan.VulkanVersion
import android.content.pm.PackageManager

data class DeviceProfile(
    val manufacturer: String,
    val model: String,
    val hardware: String,
    val abiList: List<String>,
    val isMediaTek: Boolean,
    val hasVulkanFeature: Boolean,
    val vulkanLevel: Int?
) {
    companion object {
        fun detect(context: Context): DeviceProfile {
            val manufacturer = Build.MANUFACTURER.orEmpty()
            val hardware = Build.HARDWARE.orEmpty()
            val platform = listOf(manufacturer, hardware, Build.BOARD.orEmpty())
                .joinToString(" ")
            val isMediaTek = platform.contains("mediatek", ignoreCase = true) ||
                platform.contains("mt", ignoreCase = true) &&
                Build.SOC_MODEL.orEmpty().startsWith("MT", ignoreCase = true)

            val hasVulkan = context.packageManager.hasSystemFeature(
                PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL
            )

            return DeviceProfile(
                manufacturer = manufacturer,
                model = Build.MODEL.orEmpty(),
                hardware = hardware,
                abiList = Build.SUPPORTED_ABIS.toList(),
                isMediaTek = isMediaTek,
                hasVulkanFeature = hasVulkan,
                vulkanLevel = if (hasVulkan) {
                    context.packageManager.getSystemAvailableFeatures()
                        .firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL }
                        ?.version
                } else null
            )
        }
    }
}
