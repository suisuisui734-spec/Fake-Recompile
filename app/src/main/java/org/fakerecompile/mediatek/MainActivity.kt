package org.fakerecompile.mediatek

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val profile = DeviceProfile.detect(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 24)
        }

        content.addView(TextView(this).apply {
            text = "Fake Recompile"
            textSize = 26f
            gravity = Gravity.CENTER_VERTICAL
        })
        content.addView(TextView(this).apply {
            text = "MediaTek compatibility research prototype · v0.2.0"
            textSize = 14f
            setPadding(0, 8, 0, 24)
        })

        val lines = listOf(
            "Manufacturer: ${profile.manufacturer}",
            "Model: ${profile.model}",
            "Hardware: ${profile.hardware}",
            "MediaTek detected: ${if (profile.isMediaTek) "Yes" else "No / uncertain"}",
            "ABIs: ${profile.abiList.joinToString()}",
            "Android Vulkan feature: ${if (profile.hasVulkanFeature) "Present" else "Not reported"}",
            "Vulkan hardware level: ${profile.vulkanLevel ?: "Unknown"}",
            "",
            "Native Vulkan probe",
            VulkanNative.probe(),
            "",
            "Runtime status",
            "Proton: Not integrated",
            "Box64: Not integrated",
            "Container engine: Not implemented"
        )

        lines.forEach { line ->
            content.addView(TextView(this).apply {
                text = line
                textSize = 15f
                setPadding(0, 5, 0, 5)
            })
        }

        setContentView(ScrollView(this).apply { addView(content) })
    }
}
