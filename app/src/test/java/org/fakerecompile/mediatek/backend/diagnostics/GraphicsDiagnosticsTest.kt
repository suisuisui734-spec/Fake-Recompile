package org.fakerecompile.mediatek.backend.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphicsDiagnosticsTest {
    @Test
    fun parsesMaliDeviceAndDoesNotClaimGameCompatibility() {
        val report = GraphicsDiagnostics {
            """
            Vulkan loader: available
            Physical devices: 1

            [GPU 1]
            Name: Mali-G57 MC2
            Type: integrated
            Vendor ID: 0x13b5 Device ID: 0x7093
            API: 1.1.0
            VK_KHR_swapchain=yes
            VK_KHR_timeline_semaphore=no
            Queue 0: count=1 graphics=1 compute=1 transfer=1
            """.trimIndent()
        }.inspect()

        assertTrue(report.vulkanAvailable)
        assertEquals(1, report.devices.size)
        assertTrue(report.devices.first().isMali)
        assertTrue(report.devices.first().hasGraphicsQueue)
        assertTrue(report.devices.first().extensions.contains("VK_KHR_swapchain"))
        assertFalse(report.devices.first().extensions.contains("VK_KHR_timeline_semaphore"))
    }

    @Test
    fun reportsUnavailableWhenNativeProbeCannotCreateVulkanInstance() {
        val report = GraphicsDiagnostics {
            "Vulkan instance creation failed: VK_ERROR_INCOMPATIBLE_DRIVER"
        }.inspect()

        assertFalse(report.vulkanAvailable)
        assertTrue(report.devices.isEmpty())
        assertTrue(report.diagnostic!!.contains("INCOMPATIBLE_DRIVER"))
    }
}
