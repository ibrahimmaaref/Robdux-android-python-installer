package com.robdux.ps4installer.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.robdux.ps4installer.RobduxConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

object SafFileHelper {

    fun queryFileInfo(context: Context, uri: Uri, fallbackName: String): SelectedFile {
        var name: String? = null
        var size: Long? = null
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        name = cursor.getString(nameIdx)
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to defaults when provider doesn't expose metadata columns
        }

        val cleanName = (name?.substringAfterLast('/')?.substringAfterLast('\\'))
            ?.takeIf { it.isNotBlank() }
            ?: fallbackName
        return SelectedFile(uri = uri, displayName = cleanName, sizeBytes = size)
    }

    /**
     * Copies a SAF content URI into a private cache file while computing its SHA-256
     * in a single streaming pass so large APKs/PKGs never exceed Android heap memory.
     */
    suspend fun copyUriToCacheWithSha256(
        context: Context,
        file: SelectedFile,
        prefix: String,
        onProgress: (bytesCopied: Long, totalBytes: Long) -> Unit
    ): Pair<File, String> {
        val safeName = file.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val workDir = File(context.cacheDir, "robdux_work").apply { mkdirs() }
        val target = File(workDir, "${prefix}_$safeName")

        val digest = MessageDigest.getInstance("SHA-256")
        val total = file.sizeBytes ?: -1L
        var copied = 0L

        val inputStream = context.contentResolver.openInputStream(file.uri)
            ?: throw IllegalStateException("Cannot open selected file: ${file.displayName}")

        try {
            inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(RobduxConstants.TRANSFER_BLOCK_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        copied += read
                        onProgress(copied, total)
                    }
                    output.flush()
                }
            }
        } catch (ce: CancellationException) {
            target.delete()
            throw ce
        } catch (e: Exception) {
            target.delete()
            throw e
        }

        return target to digest.digest().toHexLower()
    }

    fun readUriBytes(context: Context, uri: Uri, label: String): ByteArray {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open $label")
        return inputStream.use { it.readBytes() }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(java.util.Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(java.util.Locale.US, "%.2f GB", gb)
    }

    fun formatWithCommas(value: Long): String =
        String.format(java.util.Locale.US, "%,d", value)
}

fun ByteArray.toHexLower(): String {
    val chars = CharArray(size * 2)
    val hex = "0123456789abcdef"
    for (i in indices) {
        val v = this[i].toInt() and 0xFF
        chars[i * 2] = hex[v ushr 4]
        chars[i * 2 + 1] = hex[v and 0x0F]
    }
    return String(chars)
}
