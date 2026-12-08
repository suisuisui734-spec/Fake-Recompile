package org.fakerecompile.mediatek

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import org.fakerecompile.mediatek.runtime.RuntimeComponent
import org.fakerecompile.mediatek.runtime.RuntimeExecutionProbe
import org.fakerecompile.mediatek.runtime.RuntimeExecutionResult
import org.fakerecompile.mediatek.runtime.RuntimeInstaller
import org.fakerecompile.mediatek.runtime.RuntimePaths
import java.io.ByteArrayOutputStream
import java.io.IOException

class MainActivity : Activity() {
    private var archiveUri: Uri? = null
    private var manifestUri: Uri? = null
    private lateinit var archiveStatus: TextView
    private lateinit var manifestStatus: TextView
    private lateinit var installStatus: TextView
    private lateinit var componentSpinner: Spinner
    private lateinit var installButton: Button
    private lateinit var probeButton: Button
    private lateinit var probeStatus: TextView
    private lateinit var runtimeStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        archiveUri = savedInstanceState?.getString(KEY_ARCHIVE_URI)?.let(Uri::parse)
        manifestUri = savedInstanceState?.getString(KEY_MANIFEST_URI)?.let(Uri::parse)

        val profile = DeviceProfile.detect(this)
        val root = runCatching { RuntimePaths(this) }.getOrNull()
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
            text = "MediaTek compatibility research prototype · v0.4.0"
            textSize = 14f
            setPadding(0, 8, 0, 24)
        })

        listOf(
            "DEVICE",
            "Manufacturer: ${profile.manufacturer}",
            "Model: ${profile.model}",
            "Hardware: ${profile.hardware}",
            "MediaTek detected: ${if (profile.isMediaTek) "Yes" else "No / uncertain"}",
            "ABIs: ${profile.abiList.joinToString()}",
            "Android Vulkan feature: ${if (profile.hasVulkanFeature) "Present" else "Not reported"}",
            "Vulkan hardware level: ${profile.vulkanLevel ?: "Unknown"}",
            "",
            "NATIVE VULKAN",
            VulkanNative.probe()
        ).forEach { line -> content.addView(label(line)) }

        content.addView(label("RUNTIME PAYLOAD MANAGER"))
        componentSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_item,
                RuntimeComponent.entries.map { it.name }
            ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        }
        content.addView(componentSpinner)

        archiveStatus = label("")
        manifestStatus = label("")
        content.addView(Button(this).apply {
            text = "Choose .tar.zst payload"
            setOnClickListener { chooseDocument(REQUEST_ARCHIVE) }
        })
        content.addView(archiveStatus)
        content.addView(Button(this).apply {
            text = "Choose manifest.json"
            setOnClickListener { chooseDocument(REQUEST_MANIFEST) }
        })
        content.addView(manifestStatus)

        installButton = Button(this).apply {
            text = "Install selected runtime"
            isEnabled = false
            setOnClickListener { installSelectedRuntime() }
        }
        content.addView(installButton)
        installStatus = label("Select a payload and its matching manifest.")
        content.addView(installStatus)

        runtimeStatus = label("")
        content.addView(label("INSTALLED RUNTIMES"))
        content.addView(runtimeStatus)

        probeStatus = label("Box64 execution check has not been run.")
        content.addView(probeStatus)
        probeButton = Button(this).apply {
            text = "Test Box64 Android Execution"
            isEnabled = false
            setOnClickListener { runBox64Probe() }
        }
        content.addView(probeButton)

        content.addView(label("Note: a successful Box64 startup check does not prove Windows game compatibility."))
        setContentView(ScrollView(this).apply { addView(content) })
        refreshSelectionStatus()
        refreshRuntimeStatus(root)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        archiveUri?.let { outState.putString(KEY_ARCHIVE_URI, it.toString()) }
        manifestUri?.let { outState.putString(KEY_MANIFEST_URI, it.toString()) }
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Uses the platform document picker for compatibility with the minimum Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        runCatching {
            val readPermission = data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
            if (readPermission != 0) contentResolver.takePersistableUriPermission(uri, readPermission)
        }
        when (requestCode) {
            REQUEST_ARCHIVE -> archiveUri = uri
            REQUEST_MANIFEST -> manifestUri = uri
        }
        refreshSelectionStatus()
    }

    private fun label(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 14f
        setPadding(0, 5, 0, 5)
    }

    private fun chooseDocument(requestCode: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
        }
        startActivityForResult(intent, requestCode)
    }

    private fun refreshSelectionStatus() {
        archiveStatus.text = "Payload: ${if (archiveUri == null) "not selected" else "selected"}"
        manifestStatus.text = "Manifest: ${if (manifestUri == null) "not selected" else "selected"}"
        installButton.isEnabled = archiveUri != null && manifestUri != null
    }

    private fun installSelectedRuntime() {
        val selectedArchive = archiveUri ?: return
        val selectedManifest = manifestUri ?: return
        val component = RuntimeComponent.valueOf(componentSpinner.selectedItem.toString())
        installButton.isEnabled = false
        installStatus.text = "Validating and installing ${component.name}..."
        Thread({
            val result = runCatching {
                val manifestText = contentResolver.openInputStream(selectedManifest)?.use {
                    readBoundedUtf8(it, MAX_MANIFEST_BYTES)
                } ?: throw IOException("Cannot open manifest file")
                contentResolver.openInputStream(selectedArchive)?.use { archive ->
                    RuntimeInstaller(RuntimePaths(this@MainActivity).root)
                        .install(component, archive, manifestText)
                } ?: throw IOException("Cannot open payload archive")
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.onSuccess { manifest ->
                    installStatus.text = "Installed ${manifest.component.name} · ${manifest.version}"
                    refreshRuntimeStatus(runCatching { RuntimePaths(this) }.getOrNull())
                }.onFailure { failure ->
                    installStatus.text = "Installation failed: ${failure.message ?: failure.javaClass.simpleName}"
                }
                installButton.isEnabled = archiveUri != null && manifestUri != null
            }
        }, "runtime-install-worker").start()
    }

    private fun runBox64Probe() {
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
                    error = failure.javaClass.simpleName + ": " + (failure.message ?: "diagnostic failed")
                )
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                probeStatus.text = buildString {
                    append(if (result.started) "Process started" else "Process failed to start")
                    result.exitCode?.let { append(" · exit code: ").append(it) }
                    if (result.timedOut) append(" · timed out")
                    result.error?.let { append("\n").append(it) }
                    if (result.output.isNotBlank()) append("\n").append(result.output)
                    append("\nThis checks Box64 startup only, not game compatibility.")
                }
                probeButton.isEnabled = isBox64Installed()
            }
        }, "box64-runtime-probe").start()
    }

    private fun refreshRuntimeStatus(paths: RuntimePaths?) {
        if (paths == null) {
            runtimeStatus.text = "Runtime directory unavailable"
            probeButton.isEnabled = false
            return
        }
        val statuses = runCatching { paths.inspector().inspectAll() }.getOrElse { emptyList() }
        runtimeStatus.text = statuses.joinToString("\n") { status ->
            "${status.component.name}: ${if (status.installed) "Installed" else "Not installed"}" +
                if (status.missingFiles.isEmpty()) "" else " · missing: ${status.missingFiles.joinToString()}"
        }
        probeButton.isEnabled = statuses.any { it.component == RuntimeComponent.BOX64 && it.installed }
    }

    private fun isBox64Installed(): Boolean =
        runCatching { RuntimePaths(this).inspector().inspect(RuntimeComponent.BOX64).installed }
            .getOrDefault(false)

    private fun readBoundedUtf8(input: java.io.InputStream, maximumBytes: Int): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > maximumBytes) throw IOException("Manifest exceeds size limit")
            output.write(buffer, 0, count)
        }
        return output.toByteArray().toString(Charsets.UTF_8)
    }

    companion object {
        private const val REQUEST_ARCHIVE = 1001
        private const val REQUEST_MANIFEST = 1002
        private const val KEY_ARCHIVE_URI = "selected_archive_uri"
        private const val KEY_MANIFEST_URI = "selected_manifest_uri"
        private const val MAX_MANIFEST_BYTES = 262144
    }
}
