package org.fakerecompile.mediatek

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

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
            val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Build.SOC_MODEL.orEmpty()
            } else {
                ""
            }
            val isMediaTek = manufacturer.contains("mediatek", ignoreCase = true) ||
                hardware.startsWith("mt", ignoreCase = true) ||
                socModel.startsWith("MT", ignoreCase = true)

            val hasVulkan = context.packageManager.hasSystemFeature(
                PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL
            )
            val vulkanLevel = if (hasVulkan) {
                context.packageManager.getSystemAvailableFeatures()
                    .firstOrNull {
                        it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL
                    }?.version
            } else {
                null
            }

            return DeviceProfile(
                manufacturer = manufacturer,
                model = Build.MODEL.orEmpty(),
                hardware = hardware,
                abiList = Build.SUPPORTED_ABIS.toList(),
                isMediaTek = isMediaTek,
                hasVulkanFeature = hasVulkan,
                vulkanLevel = vulkanLevel
            )
        }
    }
}
