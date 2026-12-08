package org.fakerecompile.mediatek.backend.validation

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

/**
 * Validates the SAF-selected executable at the time the user requests a launch.
 * URI access can be revoked by Android or the document provider, so callers must not
 * assume that a previously saved URI is still readable.
 */
class GameExecutableValidator(context: Context) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver

    fun inspect(uriValue: String): ExecutableValidation {
        if (uriValue.isBlank() || uriValue.length > MAX_URI_LENGTH) {
            return ExecutableValidation(false, reason = "Executable URI is invalid")
        }
        val uri = runCatching { Uri.parse(uriValue) }.getOrNull()
            ?: return ExecutableValidation(false, reason = "Executable URI cannot be parsed")
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            return ExecutableValidation(false, reason = "Select the executable using Android's file picker")
        }

        return try {
            val metadata = queryMetadata(uri)
            val name = metadata.first
            val size = metadata.second
            if (name.isNullOrBlank() || !name.endsWith(".exe", ignoreCase = true)) {
                return ExecutableValidation(false, name, size, "Selected document is not an .exe file")
            }
            if (size == 0L) {
                return ExecutableValidation(false, name, size, "Executable file is empty")
            }
            resolver.openFileDescriptor(uri, "r")?.use {
                ExecutableValidation(true, name, size)
            } ?: ExecutableValidation(false, name, size, "Document provider returned no readable file")
        } catch (failure: SecurityException) {
            ExecutableValidation(false, reason = "Permission to read the executable has expired")
        } catch (failure: Exception) {
            ExecutableValidation(false, reason = failure.message ?: "Executable cannot be opened")
        }
    }

    private fun queryMetadata(uri: Uri): Pair<String?, Long?> {
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                return name to size
            }
        }
        return null to null
    }

    companion object {
        private const val MAX_URI_LENGTH = 8192
    }
}

data class ExecutableValidation(
    val valid: Boolean,
    val displayName: String? = null,
    val sizeBytes: Long? = null,
    val reason: String? = null
)
