package org.fakerecompile.mediatek

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.fakerecompile.mediatek.runtime.RuntimePaths

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val profile = DeviceProfile.detect(this)
        val runtimeStatuses = runCatching {
            RuntimePaths(this).inspector().inspectAll()
        }.getOrElse { emptyList() }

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
            text = "MediaTek compatibility research prototype · v0.3.0"
            textSize = 14f
            setPadding(0, 8, 0, 24)
        })

        val lines = buildList {
            add("DEVICE")
            add("Manufacturer: ${profile.manufacturer}")
            add("Model: ${profile.model}")
            add("Hardware: ${profile.hardware}")
            add("MediaTek detected: ${if (profile.isMediaTek) "Yes" else "No / uncertain"}")
            add("ABIs: ${profile.abiList.joinToString()}")
            add("Android Vulkan feature: ${if (profile.hasVulkanFeature) "Present" else "Not reported"}")
            add("Vulkan hardware level: ${profile.vulkanLevel ?: "Unknown"}")
            add("")
            add("NATIVE VULKAN")
            add(VulkanNative.probe())
            add("")
            add("RUNTIME PAYLOAD INSPECTION")
            if (runtimeStatuses.isEmpty()) {
                add("Runtime directory unavailable")
            } else {
                runtimeStatuses.forEach { status ->
                    add("${status.component.name}: ${if (status.installed) "Payload present" else "Not installed"}")
                    if (!status.installed) {
                        add("  Missing: ${status.missingFiles.joinToString()}")
                    }
                }
            }
            add("")
            add("Note: presence checks do not prove runtime compatibility or successful execution.")
        }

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
