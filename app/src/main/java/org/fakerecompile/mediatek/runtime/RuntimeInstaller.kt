package org.fakerecompile.mediatek.runtime

import com.github.luben.zstd.ZstdInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

class RuntimeInstaller(private val runtimeRoot: File) {
    fun install(component: RuntimeComponent, compressedTar: InputStream, manifestJson: String): RuntimeManifest {
        val manifest = RuntimeManifest.parse(manifestJson, component)
        check(runtimeRoot.exists() || runtimeRoot.mkdirs()) { "Cannot create runtime root" }
        check(runtimeRoot.isDirectory) { "Runtime root is not a directory" }
        val staging = File(runtimeRoot, "." + component.directoryName + ".staging")
        val target = File(runtimeRoot, component.directoryName)
        val backup = File(runtimeRoot, "." + component.directoryName + ".backup")
        deleteTree(staging)
        deleteTree(backup)
        check(staging.mkdir()) { "Cannot create staging directory" }
        try {
            val expected = manifest.files.associateBy { it.path }
            val extracted = HashSet<String>()
            var total = 0L
            var entryCount = 0
            ZstdInputStream(compressedTar.buffered()).use { input ->
                val header = ByteArray(512)
                var zeroBlocks = 0
                while (readHeader(input, header)) {
                    if (header.all { it == 0.toByte() }) {
                        zeroBlocks++
                        if (zeroBlocks == 2) break
                        continue
                    }
                    zeroBlocks = 0
                    entryCount++
                    require(entryCount <= MAX_ENTRIES) { "TAR contains too many entries" }
                    verifyHeaderChecksum(header)
                    val name = tarString(header, 0, 100)
                    val prefix = tarString(header, 345, 155)
                    val rawPath = if (prefix.isEmpty()) name else prefix + "/" + name
                    val size = octal(header, 124, 12)
                    val type = header[156].toInt().toChar()
                    val path = RuntimeManifest.validatePath(if (type == '5') rawPath.trimEnd('/') else rawPath)
                    require(size >= 0 && size <= MAX_FILE) { "Invalid tar entry size" }
                    when (type) {
                        '\u0000', '0' -> {
                            val spec = expected[path] ?: error("Undeclared file: " + path)
                            require(extracted.add(path)) { "Duplicate file: " + path }
                            require(size == spec.size) { "Size mismatch: " + path }
                            total = Math.addExact(total, size)
                            require(total <= MAX_TOTAL) { "Payload exceeds limit" }
                            val output = safeChild(staging, path)
                            check(output.parentFile?.let { it.exists() || it.mkdirs() } == true) {
                                "Cannot create parent directory"
                            }
                            val digest = MessageDigest.getInstance("SHA-256")
                            var remaining = size
                            output.outputStream().buffered().use { out ->
                                val buffer = ByteArray(65536)
                                while (remaining > 0) {
                                    val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                    require(count > 0) { "Truncated file: " + path }
                                    out.write(buffer, 0, count)
                                    digest.update(buffer, 0, count)
                                    remaining -= count
                                }
                            }
                            val actual = digest.digest().joinToString("") { "%02x".format(it) }
                            require(actual == spec.sha256) { "SHA-256 mismatch: " + path }
                            if (spec.executable) {
                                check(output.setExecutable(true, false)) { "Cannot mark executable: " + path }
                            }
                            skipExactly(input, (512 - size % 512) % 512)
                        }
                        '5' -> {
                            require(size == 0L) { "Invalid directory entry" }
                            val directory = safeChild(staging, path)
                            check(directory.isDirectory || directory.mkdirs()) { "Cannot create directory" }
                        }
                        else -> error("Unsupported tar entry type")
                    }
                }
                require(zeroBlocks == 2) { "TAR archive is missing its end markers" }
            }
            require(extracted.size == expected.size) { "Archive missing files: " + (expected.keys - extracted) }

            val hadPreviousRuntime = target.exists()
            if (hadPreviousRuntime) check(target.renameTo(backup)) { "Cannot back up previous runtime" }
            if (!staging.renameTo(target)) {
                if (hadPreviousRuntime && backup.exists() && !backup.renameTo(target)) {
                    throw IOException("Cannot activate runtime and cannot restore previous runtime")
                }
                error("Cannot activate runtime")
            }

            // Activation is committed. Backup cleanup must not report a failed install
            // after the new runtime has already become the active version.
            runCatching { deleteTree(backup) }
            return manifest
        } catch (failure: Throwable) {
            runCatching { deleteTree(staging) }
            if (!target.exists() && backup.exists() && !backup.renameTo(target)) {
                failure.addSuppressed(IOException("Cannot restore previous runtime from backup"))
            }
            throw failure
        }
    }

    private fun safeChild(root: File, relative: String): File {
        val base = root.canonicalFile.toPath()
        val result = File(root, relative).canonicalFile.toPath()
        require(result.startsWith(base)) { "Archive path escapes destination" }
        return result.toFile()
    }

    private fun readHeader(input: InputStream, buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val count = input.read(buffer, offset, buffer.size - offset)
            if (count < 0) {
                require(offset == 0) { "Truncated tar header" }
                return false
            }
            if (count > 0) offset += count
        }
        return true
    }

    private fun verifyHeaderChecksum(header: ByteArray) {
        val stored = octal(header, 148, 8)
        var calculated = 0L
        for (index in header.indices) {
            calculated += if (index in 148..155) 32 else header[index].toInt() and 0xff
        }
        require(stored == calculated) { "Invalid TAR header checksum" }
    }

    private fun tarString(bytes: ByteArray, offset: Int, length: Int): String {
        var end = offset
        while (end < offset + length && bytes[end] != 0.toByte()) end++
        return String(bytes, offset, end - offset, Charsets.UTF_8)
    }

    private fun octal(bytes: ByteArray, offset: Int, length: Int): Long {
        val value = tarString(bytes, offset, length).trim().trim('\u0000', ' ')
        if (value.isEmpty()) return 0L
        require(value.all { it in '0'..'7' }) { "Invalid tar size field" }
        return value.toLong(8)
    }

    private fun skipExactly(input: InputStream, count: Long) {
        var left = count
        val buffer = ByteArray(512)
        while (left > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            require(read > 0) { "Truncated tar padding" }
            left -= read
        }
    }

    private fun deleteTree(file: File) {
        if (!file.exists()) return
        if (file.isDirectory) file.listFiles()?.forEach { deleteTree(it) }
        check(file.delete()) { "Cannot remove temporary runtime file" }
    }

    companion object {
        private const val MAX_FILE = 1024L * 1024L * 1024L
        private const val MAX_TOTAL = 4L * 1024L * 1024L * 1024L
        private const val MAX_ENTRIES = 40000
    }
}