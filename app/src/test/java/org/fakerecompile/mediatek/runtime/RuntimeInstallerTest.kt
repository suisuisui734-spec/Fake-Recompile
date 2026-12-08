package org.fakerecompile.mediatek.runtime

import com.github.luben.zstd.ZstdOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

class RuntimeInstallerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun installsVerifiedPayloadAndPreservesExecutableFlag() {
        val root = temporaryFolder.newFolder("runtime-root")
        val payload = "box64".toByteArray()
        val manifest = manifestFor("bin/box64", payload, executable = true)

        RuntimeInstaller(root).install(
            RuntimeComponent.BOX64,
            ByteArrayInputStream(compress(tarEntry("bin/box64", payload))),
            manifest
        )

        val installed = File(root, "box64/bin/box64")
        assertTrue(installed.isFile)
        assertEquals("box64", installed.readText())
        assertTrue(installed.canExecute())
    }

    @Test
    fun rejectsHashMismatchWithoutReplacingExistingRuntime() {
        val root = temporaryFolder.newFolder("runtime-root")
        val installer = RuntimeInstaller(root)
        val original = "good".toByteArray()
        installer.install(
            RuntimeComponent.BOX64,
            ByteArrayInputStream(compress(tarEntry("bin/box64", original))),
            manifestFor("bin/box64", original)
        )

        val replacement = "evil".toByteArray()
        val invalidManifest = manifestFor(
            "bin/box64",
            replacement,
            sha256Override = "0".repeat(64)
        )
        assertThrows(IllegalArgumentException::class.java) {
            installer.install(
                RuntimeComponent.BOX64,
                ByteArrayInputStream(compress(tarEntry("bin/box64", replacement))),
                invalidManifest
            )
        }

        assertEquals("good", File(root, "box64/bin/box64").readText())
    }

    @Test
    fun rejectsArchiveEntryNotDeclaredByManifest() {
        val root = temporaryFolder.newFolder("runtime-root")
        val payload = "data".toByteArray()
        val manifest = manifestFor("bin/box64", payload)

        assertThrows(IllegalStateException::class.java) {
            RuntimeInstaller(root).install(
                RuntimeComponent.BOX64,
                ByteArrayInputStream(compress(tarEntry("bin/unlisted", payload))),
                manifest
            )
        }
        assertTrue(!File(root, "box64").exists())
    }

    private fun manifestFor(
        path: String,
        payload: ByteArray,
        executable: Boolean = false,
        sha256Override: String? = null
    ): String {
        val hash = sha256Override ?: sha256(payload)
        return """{
            "schemaVersion": 1,
            "component": "BOX64",
            "version": "test",
            "files": [{
                "path": "$path",
                "size": ${payload.size},
                "sha256": "$hash",
                "executable": $executable
            }]
        }"""
    }

    private fun compress(tar: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        ZstdOutputStream(output).use { it.write(tar) }
        return output.toByteArray()
    }

    private fun tarEntry(name: String, payload: ByteArray): ByteArray {
        require(name.toByteArray(Charsets.UTF_8).size <= 100)
        val output = ByteArrayOutputStream()
        val header = ByteArray(512)
        putString(header, 0, 100, name)
        putOctal(header, 100, 8, 420)
        putOctal(header, 108, 8, 0)
        putOctal(header, 116, 8, 0)
        putOctal(header, 124, 12, payload.size.toLong())
        putOctal(header, 136, 12, 0)
        for (index in 148..155) header[index] = 32
        header[156] = '0'.code.toByte()
        putString(header, 257, 6, "ustar")
        putString(header, 263, 2, "00")
        val checksum = header.sumOf { it.toInt() and 0xff }
        val checksumText = "%06o".format(checksum) + "\u0000 "
        putString(header, 148, 8, checksumText)
        output.write(header)
        output.write(payload)
        val padding = (512 - payload.size % 512) % 512
        if (padding > 0) output.write(ByteArray(padding))
        output.write(ByteArray(1024))
        return output.toByteArray()
    }

    private fun putString(target: ByteArray, offset: Int, length: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        require(bytes.size <= length)
        bytes.copyInto(target, offset)
    }

    private fun putOctal(target: ByteArray, offset: Int, length: Int, value: Long) {
        val encoded = ("%0" + (length - 1) + "o").format(value) + "\u0000"
        putString(target, offset, length, encoded)
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
}