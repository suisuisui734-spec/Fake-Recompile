package org.fakerecompile.mediatek.backend.diagnostics

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import org.fakerecompile.mediatek.backend.runtime.RuntimeInventoryReport
import org.fakerecompile.mediatek.backend.runtime.RuntimeComponent

/**
 * Reports facts exposed by Android and the installed runtime inventory.
 * It does not guess Vulkan driver quality or promise game compatibility from a GPU name.
 */
class DeviceCompatibilityInspector(context: Context) {
    private val packageManager = context.applicationContext.packageManager

    fun inspect(runtime: RuntimeInventoryReport): DeviceCompatibilityReport {
        val arm64 = Build.SUPPORTED_ABIS.any { it.equals("arm64-v8a", ignoreCase = true) }
        val vulkanLevel = packageManager.hasSystemFeature(
            PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL,
            1
        )
        val vulkanVersion = packageManager.hasSystemFeature(
            PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,
            1
        )

        val blockers = mutableListOf<String>()
        if (!arm64) blockers += "Device does not expose the arm64-v8a ABI"
        if (!runtime.isInstalled(RuntimeComponent.BOX64)) blockers += "Valid Box64 ARM64 runtime is missing"
        if (!runtime.isInstalled(RuntimeComponent.PROTON)) blockers += "Valid Proton/Wine ARM64 runtime is missing"

        val warnings = mutableListOf<String>()
        if (!vulkanLevel || !vulkanVersion) {
            warnings += "Android does not report the required Vulkan hardware features"
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            blockers += "Android 8.0 or newer is required"
        }

        return DeviceCompatibilityReport(
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            androidApi = Build.VERSION.SDK_INT,
            hardwareLabel = listOf(Build.MANUFACTURER, Build.HARDWARE)
                .filter { it.isNotBlank() }
                .joinToString(" "),
            hasVulkanHardwareLevel = vulkanLevel,
            hasVulkanHardwareVersion = vulkanVersion,
            runtimeReady = runtime.canAttemptWindowsLaunch,
            canAttemptLaunch = blockers.isEmpty(),
            blockers = blockers,
            warnings = warnings
        )
    }
}

data class DeviceCompatibilityReport(
    val supportedAbis: List<String>,
    val androidApi: Int,
    val hardwareLabel: String,
    val hasVulkanHardwareLevel: Boolean,
    val hasVulkanHardwareVersion: Boolean,
    val runtimeReady: Boolean,
    val canAttemptLaunch: Boolean,
    val blockers: List<String>,
    val warnings: List<String>
)
