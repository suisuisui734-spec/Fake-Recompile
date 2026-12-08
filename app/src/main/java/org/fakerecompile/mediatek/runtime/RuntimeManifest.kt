package org.fakerecompile.mediatek.runtime

import org.json.JSONObject

data class RuntimeFileSpec(val path: String, val size: Long, val sha256: String, val executable: Boolean = false)
data class RuntimeManifest(val component: RuntimeComponent, val version: String, val files: List<RuntimeFileSpec>) {
    companion object {
        fun parse(json: String, expected: RuntimeComponent): RuntimeManifest {
            require(json.toByteArray(Charsets.UTF_8).size <= 262144) { "Manifest too large" }
            val root = JSONObject(json)
            require(root.getInt("schemaVersion") == 1) { "Unsupported manifest schema" }
            val component = RuntimeComponent.valueOf(root.getString("component"))
            require(component == expected) { "Manifest component mismatch" }
            val version = root.getString("version").trim()
            require(version.isNotEmpty() && version.length <= 64) { "Invalid version" }
            val array = root.getJSONArray("files")
            require(array.length() in 1..20000) { "Invalid file count" }
            val seen = HashSet<String>()
            val files = ArrayList<RuntimeFileSpec>()
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val path = validatePath(item.getString("path"))
                require(seen.add(path)) { "Duplicate manifest path: " + path }
                val size = item.getLong("size")
                require(size in 1..(1024L * 1024L * 1024L)) { "Invalid file size" }
                val hash = item.getString("sha256").lowercase()
                require(Regex("[a-f0-9]{64}").matches(hash)) { "Invalid SHA-256" }
                files.add(RuntimeFileSpec(path, size, hash, item.optBoolean("executable", false)))
            }
            return RuntimeManifest(component, version, files)
        }

        internal fun validatePath(raw: String): String {
            val normalized = raw.replace('\\', '/')
            require(normalized.isNotBlank() && normalized.length <= 240) { "Invalid path" }
            require(!normalized.startsWith('/') && !normalized.matches(Regex("^[A-Za-z]:.*"))) {
                "Absolute path rejected"
            }
            val parts = normalized.split('/')
            require(parts.none { it.isBlank() || it == "." || it == ".." }) { "Unsafe path" }
            return parts.joinToString("/")
        }
    }
}