package org.fakerecompile.mediatek.runtime

import android.content.Context
import java.io.File

class RuntimePaths(context: Context) {
    val root: File = File(context.filesDir, "runtimes")

    init {
        check(root.exists() || root.mkdirs()) {
            "Unable to create runtime directory: ${root.absolutePath}"
        }
        check(root.isDirectory) {
            "Runtime path is not a directory: ${root.absolutePath}"
        }
    }

    fun inspector(): RuntimeInspector = RuntimeInspector(root)
}
