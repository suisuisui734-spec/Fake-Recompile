package org.fakerecompile.mediatek

object VulkanNative {
    private val libraryLoaded: Boolean = try {
        System.loadLibrary("fake_recompile_vulkan")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun probe(): String = if (libraryLoaded) {
        try {
            enumerate()
        } catch (error: LinkageError) {
            "Vulkan native probe failed: ${error.javaClass.simpleName}"
        }
    } else {
        "Vulkan native library is not packaged for this device ABI"
    }

    private external fun enumerate(): String
}
