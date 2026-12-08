package org.fakerecompile.mediatek.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RuntimeManifestPathTest {
    @Test
    fun acceptsNestedRelativePath() {
        assertEquals("files/bin/wine", RuntimeManifest.validatePath("files/bin/wine"))
    }

    @Test
    fun normalizesWindowsSeparators() {
        assertEquals("files/bin/wine", RuntimeManifest.validatePath("files\\bin\\wine"))
    }

    @Test
    fun rejectsParentTraversal() {
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeManifest.validatePath("files/../../outside")
        }
    }

    @Test
    fun rejectsAbsolutePaths() {
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeManifest.validatePath("/data/local/tmp/payload")
        }
    }

    @Test
    fun rejectsDriveQualifiedPaths() {
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeManifest.validatePath("C:\\Windows\\system32")
        }
    }

    @Test
    fun rejectsEmptySegments() {
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeManifest.validatePath("files//wine")
        }
    }
}


class RuntimeManifestParsingTest {
    @Test
    fun parsesExecutablePayloadEntry() {
        val json = """{
            "schemaVersion": 1,
            "component": "BOX64",
            "version": "test-build",
            "files": [{
                "path": "bin/box64",
                "size": 4,
                "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                "executable": true
            }]
        }"""
        val manifest = RuntimeManifest.parse(json, RuntimeComponent.BOX64)
        assertEquals(true, manifest.files.single().executable)
    }

    @Test
    fun rejectsManifestForDifferentComponent() {
        val json = """{
            "schemaVersion": 1,
            "component": "PROTON",
            "version": "test-build",
            "files": [{
                "path": "proton",
                "size": 4,
                "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            }]
        }"""
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeManifest.parse(json, RuntimeComponent.BOX64)
        }
    }
}
