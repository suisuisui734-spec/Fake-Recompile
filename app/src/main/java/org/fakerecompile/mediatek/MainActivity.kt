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
    private val bgColor = Color.rgb(13, 16, 23)
    private val cardColor = Color.rgb(24, 30, 41)
    private val raisedColor = Color.rgb(38, 48, 64)
    private val accentColor = Color.rgb(119, 168, 255)
    private val mainTextColor = Color.rgb(239, 243, 250)
    private val mutedTextColor = Color.rgb(151, 163, 183)

    private var selectedGame: Uri? = null
    private var selectedArchive: Uri? = null
    private var selectedManifest: Uri? = null
    private lateinit var gameName: TextView
    private lateinit var logView: TextView
    private lateinit var recompileButton: Button
    private lateinit var runtimeSummary: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedGame = savedInstanceState?.getString("game")?.let(Uri::parse)
        selectedArchive = savedInstanceState?.getString("archive")?.let(Uri::parse)
        selectedManifest = savedInstanceState?.getString("manifest")?.let(Uri::parse)
        window.statusBarColor = bgColor
        window.navigationBarColor = bgColor

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(24))
        }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        body.addView(TextView(this).apply {
            text = "FAKE RECOMPILE"
            textSize = 12f
            letterSpacing = 0.16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
        })
        body.addView(TextView(this).apply {
            text = "APK Recompile"
            textSize = 27f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(mainTextColor)
            setPadding(0, dp(5), 0, dp(3))
        })
        body.addView(TextView(this).apply {
            text = "Windows game compatibility for Android"
            textSize = 13f
            setTextColor(mutedTextColor)
        })
        addGap(body, 22)

        val gameCard = card(body)
        addSectionTitle(gameCard, "FILE GAME")
        gameName = addBodyText(gameCard, gameDisplayName(), 14f, mainTextColor, true)
        addAction(gameCard, "PILIH FILE GAME (.EXE)") { choose(REQUEST_GAME, "*/*") }

        addGap(body, 12)
        val settingsCard = card(body)
        addSectionTitle(settingsCard, "PENGATURAN")
        addSettingRow(settingsCard, "Target", "Android ARM64")
        addSettingRow(settingsCard, "Engine", "Proton (belum terpasang)")
        addSettingRow(settingsCard, "Perangkat", android.os.Build.MODEL)

        addGap(body, 16)
        recompileButton = Button(this).apply {
            text = "RECOMPILE"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            isEnabled = false
            setTextColor(mutedTextColor)
            setBackgroundColor(raisedColor)
            setOnClickListener {
                appendLog("Backend recompile belum tersedia. Tidak ada proses palsu yang dijalankan.")
            }
        }
        body.addView(recompileButton, LinearLayout.LayoutParams(-1, dp(54)))

        addGap(body, 16)
        val logCard = card(body)
        addSectionTitle(logCard, "LOG / STATUS")
        logView = addBodyText(logCard, "Menunggu file game.\nBackend recompile belum tersedia.", 12f, mutedTextColor, false)

        addGap(body, 12)
        val toolsCard = card(body)
        addSectionTitle(toolsCard, "TOOLS")
        runtimeSummary = addBodyText(toolsCard, runtimeStatusText(), 12f, mutedTextColor, false)
        addAction(toolsCard, "RUNTIME MANAGER") { showRuntimeManager() }
        addAction(toolsCard, "TENTANG APLIKASI") {
            AlertDialog.Builder(this)
                .setTitle("Fake Recompile")
                .setMessage("Antarmuka awal untuk proyek kompatibilitas game PC di Android. Fitur recompile dan menjalankan game belum tersedia.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        selectedGame?.let { outState.putString("game", it.toString()) }
        selectedArchive?.let { outState.putString("archive", it.toString()) }
        selectedManifest?.let { outState.putString("manifest", it.toString()) }
        super.onSaveInstanceState(outState)
    }

    private fun card(parent: LinearLayout): LinearLayout {
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            setBackgroundColor(cardColor)
        }
        parent.addView(view, LinearLayout.LayoutParams(-1, -2))
        return view
    }

    private fun addSectionTitle(parent: LinearLayout, value: String) {
        parent.addView(TextView(this).apply {
            text = value
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            setTextColor(accentColor)
        })
    }

    private fun addBodyText(parent: LinearLayout, value: String, size: Float, color: Int, bold: Boolean): TextView {
        val view = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(8), 0, dp(4))
        }
        parent.addView(view)
        return view
    }

    private fun addSettingRow(parent: LinearLayout, label: String, value: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(5))
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(mutedTextColor)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = value
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(mainTextColor)
        })
        parent.addView(row)
    }

    private fun addAction(parent: LinearLayout, title: String, action: () -> Unit): Button {
        val button = Button(this).apply {
            text = title
            isAllCaps = false
            textSize = 12f
            setTextColor(mainTextColor)
            setBackgroundColor(raisedColor)
            setOnClickListener { action() }
        }
        parent.addView(button, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(8) })
        return button
    }

    private fun addGap(parent: LinearLayout, height: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun gameDisplayName(): String =
        selectedGame?.let { displayName(it) } ?: "Belum ada file yang dipilih"

    private fun appendLog(message: String) {
        logView.text = (logView.text.toString() + "\n" + message).takeLast(2500)
    }

    private fun choose(requestCode: Int, mimeType: String) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mimeType
        }
        startActivityForResult(intent, requestCode)
    }

    @Deprecated("Document picker compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        when (requestCode) {
            REQUEST_GAME -> {
                selectedGame = uri
                gameName.text = gameDisplayName()
                appendLog("File dipilih: " + gameDisplayName())
                appendLog("File hanya dicatat; proses recompile belum tersedia.")
            }
            REQUEST_ARCHIVE -> {
                selectedArchive = uri
                runtimeSummary.text = runtimeStatusText()
                appendLog("Runtime payload dipilih.")
            }
            REQUEST_MANIFEST -> {
                selectedManifest = uri
                runtimeSummary.text = runtimeStatusText()
                appendLog("Manifest runtime dipilih.")
            }
        }
    }

    private fun displayName(uri: Uri): String = runCatching {
        contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: "File game terpilih"

    private fun installed(component: RuntimeComponent): Boolean =
        runCatching { RuntimePaths(this).inspector().inspect(component).installed }.getOrDefault(false)

    private fun runtimeStatusText(): String = RuntimeComponent.entries.joinToString("\n") {
        it.name + ": " + if (installed(it)) "Installed" else "Belum terpasang"
    }

    private fun showRuntimeManager() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        val componentPicker = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_item,
                RuntimeComponent.entries.map { it.name }
            ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        }
        val payloadText = TextView(this).apply {
            text = if (selectedArchive == null) "Payload belum dipilih" else displayName(selectedArchive!!)
            textSize = 12f
            setTextColor(mutedTextColor)
        }
        val manifestText = TextView(this).apply {
            text = if (selectedManifest == null) "Manifest belum dipilih" else displayName(selectedManifest!!)
            textSize = 12f
            setTextColor(mutedTextColor)
        }
        val statusText = TextView(this).apply {
            text = runtimeStatusText()
            textSize = 12f
            setTextColor(mainTextColor)
        }
        layout.addView(TextView(this).apply { text = "Komponen runtime"; setTextColor(mainTextColor) })
        layout.addView(componentPicker)
        val payloadButton = Button(this).apply {
            text = "Pilih payload .tar.zst"
            isAllCaps = false
            setOnClickListener { choose(REQUEST_ARCHIVE, "*/*") }
        }
        layout.addView(payloadButton)
        layout.addView(payloadText)
        val manifestButton = Button(this).apply {
            text = "Pilih manifest.json"
            isAllCaps = false
            setOnClickListener { choose(REQUEST_MANIFEST, "application/json") }
        }
        layout.addView(manifestButton)
        layout.addView(manifestText)
        layout.addView(statusText)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Runtime Manager")
            .setView(layout)
            .setNegativeButton("Tutup", null)
            .setPositiveButton("Install", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val archive = selectedArchive
                val manifest = selectedManifest
                if (archive == null || manifest == null) {
                    statusText.text = "Pilih payload dan manifest terlebih dahulu."
                    return@setOnClickListener
                }
                val component = RuntimeComponent.valueOf(componentPicker.selectedItem.toString())
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                statusText.text = "Memvalidasi dan memasang runtime..."
                Thread({
                    val result = runCatching {
                        val manifestJson = contentResolver.openInputStream(manifest)
                            ?.use { readLimited(it) } ?: error("Manifest tidak dapat dibaca")
                        contentResolver.openInputStream(archive)?.use {
                            RuntimeInstaller(RuntimePaths(this@MainActivity).root).install(component, it, manifestJson)
                        } ?: error("Payload tidak dapat dibaca")
                    }
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        statusText.text = result.fold(
                            { "Berhasil: ${it.component.name} · ${it.version}" },
                            { "Gagal: ${it.message ?: "kesalahan tidak diketahui"}" }
                        ) + "\n\n" + runtimeStatusText()
                        runtimeSummary.text = runtimeStatusText()
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                    }
                }, "runtime-installer").start()
            }
        }
        dialog.show()
    }

    private fun readLimited(input: java.io.InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > 262144) throw IOException("Manifest melebihi batas ukuran")
            output.write(buffer, 0, count)
        }
        return output.toByteArray().toString(Charsets.UTF_8)
    }

    companion object {
        private const val REQUEST_ARCHIVE = 1001
        private const val REQUEST_MANIFEST = 1002
        private const val REQUEST_GAME = 1003
    }
}
