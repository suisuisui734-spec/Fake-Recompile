package org.fakerecompile.mediatek

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.fakerecompile.mediatek.runtime.*
import java.io.ByteArrayOutputStream
import java.io.IOException

class MainActivity : Activity() {
    private val background = Color.rgb(13, 16, 23)
    private val surface = Color.rgb(24, 30, 41)
    private val surface2 = Color.rgb(34, 42, 56)
    private val blue = Color.rgb(119, 168, 255)
    private val primaryText = Color.rgb(239, 243, 250)
    private val secondary = Color.rgb(151, 163, 183)
    private lateinit var content: LinearLayout
    private lateinit var navigation: LinearLayout
    private lateinit var runtimeStatus: TextView
    private lateinit var archiveLabel: TextView
    private lateinit var manifestLabel: TextView
    private lateinit var installStatus: TextView
    private lateinit var installButton: Button
    private lateinit var probeStatus: TextView
    private lateinit var probeButton: Button
    private lateinit var componentPicker: Spinner
    private var selectedArchive: Uri? = null
    private var selectedManifest: Uri? = null
    private var selectedGame: Uri? = null
    private var page = "home"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedArchive = savedInstanceState?.getString("archive")?.let(Uri::parse)
        selectedManifest = savedInstanceState?.getString("manifest")?.let(Uri::parse)
        selectedGame = savedInstanceState?.getString("game")?.let(Uri::parse)
        window.statusBarColor = background
        window.navigationBarColor = background
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(background) }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(20)) }
        root.addView(ScrollView(this).apply { isFillViewport = true; addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        navigation = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setBackgroundColor(surface); setPadding(dp(4), dp(5), dp(4), dp(5)) }
        root.addView(navigation, LinearLayout.LayoutParams(-1, dp(62)))
        setContentView(root)
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        selectedArchive?.let { outState.putString("archive", it.toString()) }
        selectedManifest?.let { outState.putString("manifest", it.toString()) }
        selectedGame?.let { outState.putString("game", it.toString()) }
        super.onSaveInstanceState(outState)
    }

    private fun render() {
        content.removeAllViews()
        when (page) {
            "home" -> home()
            "library" -> library()
            "details" -> details()
            "containers" -> containers()
            "runtime" -> runtimes()
            "graphics" -> info("Graphics", listOf("Vulkan probe: " + VulkanNative.probe(), "DXVK installed: " + installed(RuntimeComponent.DXVK), "VKD3D installed: " + installed(RuntimeComponent.VKD3D), "Per-game graphics profiles are not implemented yet."))
            "input" -> info("Input", listOf("Touch mapping is not implemented yet.", "Controller mapping is not implemented yet."))
            "performance" -> info("Performance", listOf("Device: " + android.os.Build.MODEL, "ABI: " + android.os.Build.SUPPORTED_ABIS.firstOrNull(), "Box64 installed: " + installed(RuntimeComponent.BOX64), "Live FPS and thermal telemetry are not available yet."))
            "settings" -> settings()
        }
        renderNavigation()
    }

    private fun home() {
        heading("PC GAME", "Your PC games. On Android.", "MediaTek-focused Windows game compatibility.")
        val d = DeviceProfile.detect(this)
        panel {
            label("DEVICE STATUS", 11f, blue, true)
            label(d.manufacturer + " " + d.model, 18f, primaryText, true, 8)
            label("Hardware: " + d.hardware, 13f, secondary, false, 5)
            label("MediaTek: " + d.isMediaTek + "   •   ABI: " + d.abiList.firstOrNull(), 12f, secondary, false, 5)
            label("Vulkan feature: " + d.hasVulkanFeature, 12f, secondary, false, 5)
        }
        gap(12)
        panel {
            label("RUNTIME STATUS", 11f, blue, true)
            RuntimeComponent.entries.forEach { row(it.name, if (installed(it)) "Installed" else "Not installed", installed(it)) }
            action("Open Runtime Manager") { page = "runtime"; render() }
        }
        gap(12)
        panel {
            label("GAME LIBRARY", 11f, blue, true)
            label(if (selectedGame == null) "No game added yet." else displayName(selectedGame!!), 16f, primaryText, true, 8)
            action("Open Library") { page = "library"; render() }
        }
        label("Windows game execution is not available in this build yet.", 12f, secondary, false, 14)
    }

    private fun library() {
        heading("Game Library", "Manage Windows game executable references.")
        panel {
            label("ADD GAME", 11f, blue, true)
            label("Choose an .exe file. The file reference is saved for this session; game launching is not implemented yet.", 13f, secondary, false, 8)
            action("＋  Add executable") { choose(REQUEST_GAME, "*/*") }
        }
        gap(12)
        panel {
            label("YOUR GAMES", 11f, blue, true)
            if (selectedGame == null) label("Your library is empty.", 14f, secondary, false, 8)
            else {
                label(displayName(selectedGame!!), 16f, primaryText, true, 8)
                label("Imported · Not runnable yet", 12f, secondary, false, 4)
                action("View game details") { page = "details"; render() }
                action("Remove game") { selectedGame = null; render() }
            }
        }
    }

    private fun details() {
        heading("Game Details", "Selected executable information.")
        panel {
            label(if (selectedGame == null) "No game selected" else displayName(selectedGame!!), 18f, primaryText, true)
            label(if (selectedGame == null) "Add a game from Game Library first." else selectedGame.toString(), 11f, secondary, false, 8)
            label("Run action is intentionally unavailable until the Proton + Box64 execution backend is ready.", 13f, secondary, false, 12)
            action("Back to Library") { page = "library"; render() }
        }
    }

    private fun containers() {
        heading("Container Manager", "Isolated Windows environments for each game.")
        panel {
            label("NO CONTAINERS", 11f, blue, true)
            label("Container creation, Wine prefixes, environment variables, and per-game runtime selection are not implemented yet. No fake containers are displayed.", 14f, primaryText, false, 8)
            action("Manage runtime payloads") { page = "runtime"; render() }
        }
    }

    private fun settings() {
        heading("Settings", "Configure the PC GAME environment.")
        setting("Runtime Manager", "Box64 · Proton · DXVK · VKD3D", "runtime")
        setting("Graphics", "Vulkan and translation status", "graphics")
        setting("Input", "Touch and controller mapping", "input")
        setting("Performance", "Device and runtime diagnostics", "performance")
        setting("About", "Project architecture and build information", "about")
    }

    private fun runtimes() {
        heading("Runtime Manager", "Install runtime payloads separately from the APK.")
        panel {
            label("COMPONENT", 11f, blue, true)
            componentPicker = Spinner(this@MainActivity).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, RuntimeComponent.entries.map { it.name }).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            }
            addView(componentPicker)
            action("Choose .tar.zst payload") { choose(REQUEST_ARCHIVE, "*/*") }
            archiveLabel = label(if (selectedArchive == null) "Payload: not selected" else "Payload: selected", 12f, secondary, false, 3)
            action("Choose manifest.json") { choose(REQUEST_MANIFEST, "application/json") }
            manifestLabel = label(if (selectedManifest == null) "Manifest: not selected" else "Manifest: selected", 12f, secondary, false, 3)
            installButton = action("Install selected runtime", selectedArchive != null && selectedManifest != null) { installRuntime() }
            installStatus = label("Select a payload and matching manifest.", 12f, secondary, false, 8)
        }
        gap(12)
        panel {
            label("INSTALLED RUNTIMES", 11f, blue, true)
            runtimeStatus = label("", 13f, primaryText, false, 8)
            refreshRuntimeStatus()
        }
        gap(12)
        panel {
            label("BOX64 STARTUP DIAGNOSTIC", 11f, blue, true)
            probeStatus = label("Not tested.", 12f, secondary, false, 8)
            probeButton = action("Test Box64 --version", installed(RuntimeComponent.BOX64)) { testBox64() }
            label("This test does not prove Windows game compatibility.", 11f, secondary, false, 8)
        }
    }

    private fun info(title: String, lines: List<String>) {
        heading(title, "PC GAME configuration")
        panel { lines.forEachIndexed { i, value -> label(value, 14f, if (i == 0) text else secondary, false, if (i == 0) 0 else 10) } }
    }

    private fun heading(eyebrow: String, title: String, subtitle: String = "") {
        addLabel(eyebrow.uppercase(), 11f, blue, true)
        addLabel(title, 27f, primaryText, true, 8)
        if (subtitle.isNotEmpty()) addLabel(subtitle, 13f, secondary, false, 6)
        gap(18)
    }

    private fun setting(title: String, subtitle: String, destination: String) {
        panel {
            label(title, 16f, primaryText, true)
            label(subtitle, 12f, secondary, false, 4)
            action("Open  ›") { if (destination == "about") AlertDialog.Builder(this@MainActivity).setTitle("PC GAME").setMessage("Windows x86_64 → Proton/Wine → Box64 → DXVK/VKD3D → Vulkan. Android integration is under development.").setPositiveButton("OK", null).show() else { page = destination; render() } }
        }
        gap(8)
    }

    private fun panel(block: LinearLayout.() -> Unit) {
        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(15), dp(14), dp(15), dp(14)); setBackgroundColor(surface); block() }
        content.addView(card, LinearLayout.LayoutParams(-1, -2))
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false, top: Int = 0): TextView {
        val v = TextView(this).apply { text = value; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD }
        if (top > 0) v.setPadding(0, dp(top), 0, 0)
        return v.also { if (content.childCount >= 0) { /* returned for panel or page placement */ } }
    }

    private fun addLabel(value: String, size: Float, color: Int, bold: Boolean = false, top: Int = 0): TextView {
        val v = label(value, size, color, bold, top)
        content.addView(v)
        return v
    }

    private fun LinearLayout.label(value: String, size: Float, color: Int, bold: Boolean = false, top: Int = 0): TextView {
        val v = TextView(this@MainActivity).apply { text = value; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD }
        if (top > 0) v.setPadding(0, dp(top), 0, 0)
        addView(v)
        return v
    }

    private fun action(title: String, enabled: Boolean = true, click: () -> Unit): Button {
        val b = Button(this).apply { text = title; isAllCaps = false; isEnabled = enabled; setTextColor(this@MainActivity.primaryText); setBackgroundColor(surface2); setOnClickListener { click() } }
        content.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
        return b
    }

    private fun LinearLayout.action(title: String, enabled: Boolean = true, click: () -> Unit): Button {
        val b = Button(this@MainActivity).apply { text = title; isAllCaps = false; isEnabled = enabled; setTextColor(this@MainActivity.primaryText); setBackgroundColor(surface2); setOnClickListener { click() } }
        addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
        return b
    }

    private fun LinearLayout.row(left: String, right: String, ok: Boolean) {
        val r = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
            addView(TextView(this@MainActivity).apply { this.text = left; textSize = 13f; setTextColor(this@MainActivity.primaryText) }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(TextView(this@MainActivity).apply { this.text = right; textSize = 12f; setTextColor(if (ok) Color.rgb(112, 205, 157) else secondary) })
        }
        addView(r)
    }

    private fun renderNavigation() {
        navigation.removeAllViews()
        listOf("home" to "Home", "library" to "Library", "containers" to "Containers", "settings" to "Settings").forEach { item ->
            val v = TextView(this).apply {
                text = (if (page == item.first) "●\n" else "○\n") + item.second
                gravity = Gravity.CENTER
                textSize = 11f
                setTextColor(if (page == item.first) blue else secondary)
                setOnClickListener { page = item.first; render() }
            }
            navigation.addView(v, LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    private fun gap(value: Int) { content.addView(View(this), LinearLayout.LayoutParams(1, dp(value))) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun installed(component: RuntimeComponent) = runCatching { RuntimePaths(this).inspector().inspect(component).installed }.getOrDefault(false)
    private fun refreshRuntimeStatus() {
        runtimeStatus.text = RuntimeComponent.entries.joinToString("\n") { it.name + ": " + if (installed(it)) "Installed" else "Not installed" }
    }

    private fun choose(code: Int, mime: String) {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = mime }, code)
    }

    @Deprecated("Document picker compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        runCatching { contentResolver.takePersistableUriPermission(uri, data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        when (requestCode) {
            REQUEST_ARCHIVE -> selectedArchive = uri
            REQUEST_MANIFEST -> selectedManifest = uri
            REQUEST_GAME -> selectedGame = uri
        }
        render()
    }

    private fun displayName(uri: Uri): String = runCatching {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: "Selected game executable"

    private fun installRuntime() {
        val archive = selectedArchive ?: return
        val manifest = selectedManifest ?: return
        val component = RuntimeComponent.valueOf(componentPicker.selectedItem.toString())
        installButton.isEnabled = false
        installStatus.text = "Validating and installing..."
        Thread({
            val result = runCatching {
                val manifestText = contentResolver.openInputStream(manifest)?.use { readLimited(it) } ?: error("Cannot read manifest")
                contentResolver.openInputStream(archive)?.use { RuntimeInstaller(RuntimePaths(this@MainActivity).root).install(component, it, manifestText) } ?: error("Cannot read payload")
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                installStatus.text = result.fold({ "Installed " + it.component.name + " · " + it.version }, { "Failed: " + (it.message ?: "unknown error") })
                installButton.isEnabled = selectedArchive != null && selectedManifest != null
                refreshRuntimeStatus()
                probeButton.isEnabled = installed(RuntimeComponent.BOX64)
            }
        }, "runtime-installer").start()
    }

    private fun testBox64() {
        probeButton.isEnabled = false
        Thread({
            val result = runCatching { RuntimeExecutionProbe(RuntimePaths(this@MainActivity).root, cacheDir).checkBox64Version() }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                probeStatus.text = result.fold({ "Started=" + it.started + " exit=" + it.exitCode + " " + it.output + (it.error ?: "") }, { it.message ?: "Probe failed" })
                probeButton.isEnabled = installed(RuntimeComponent.BOX64)
            }
        }, "box64-probe").start()
    }

    private fun readLimited(input: java.io.InputStream): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            if (out.size() + n > 262144) throw IOException("Manifest exceeds size limit")
            out.write(buffer, 0, n)
        }
        return out.toByteArray().toString(Charsets.UTF_8)
    }

    companion object {
        private const val REQUEST_ARCHIVE = 1001
        private const val REQUEST_MANIFEST = 1002
        private const val REQUEST_GAME = 1003
    }
}
