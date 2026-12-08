package org.fakerecompile.mediatek

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.fakerecompile.mediatek.runtime.RuntimeExecutionProbe
import org.fakerecompile.mediatek.runtime.RuntimeExecutionResult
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
                    if (!status.installed) add("  Missing: ${status.missingFiles.joinToString()}")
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

        val box64Installed = runtimeStatuses.any {
            it.component.name == "BOX64" && it.installed
        }
        val probeStatus = TextView(this).apply {
            textSize = 13f
            setPadding(0, 12, 0, 8)
            text = "Box64 execution check has not been run."
        }
        content.addView(probeStatus)

        val probeButton = Button(this).apply {
            text = "Test Box64 Android Execution"
            isEnabled = box64Installed
        }
        probeButton.setOnClickListener {
            probeButton.isEnabled = false
            probeStatus.text = "Running Box64 --version..."
            Thread({
                val result = runCatching {
                    RuntimeExecutionProbe(
                        RuntimePaths(this@MainActivity).root,
                        this@MainActivity.cacheDir
                    ).checkBox64Version()
                }.getOrElse { failure ->
                    RuntimeExecutionResult(
                        started = false,
                        exitCode = null,
                        output = "",
                        timedOut = false,
                        error = failure.javaClass.simpleName + ": " +
                            (failure.message ?: "diagnostic failed")
                    )
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    probeStatus.text = buildString {
                        append(if (result.started) "Process started" else "Process failed to start")
                        result.exitCode?.let { append(" · exit code: ").append(it) }
                        if (result.timedOut) append(" · timed out")
                        result.error?.let { append("\\n").append(it) }
                        if (result.output.isNotBlank()) append("\\n").append(result.output)
                        append("\\nThis tests only Box64 startup, not Windows game compatibility.")
                    }
                    probeButton.isEnabled = box64Installed
                }
            }, "box64-runtime-probe").start()
        }
        content.addView(probeButton)
        setContentView(ScrollView(this).apply { addView(content) })
    }
}
