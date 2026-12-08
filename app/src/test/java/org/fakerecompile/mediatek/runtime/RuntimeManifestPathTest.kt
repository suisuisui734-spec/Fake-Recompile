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
