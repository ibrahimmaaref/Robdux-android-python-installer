package com.robdux.ps4installer.data

import com.robdux.ps4installer.RobduxConstants
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

object ApkInspector {

    /**
     * Exact native port of inspect_roblox_apk() from robdux_ps4_installer.py.
     * Validates archive contents and streams lib/x86_64/libroblox.so to compute
     * SHA-256 and detect the most frequent embedded 2.XXX.0.YYYY engine version.
     */
    fun inspectApkFile(
        apkFile: File,
        precomputedApkSha256: String? = null
    ): ApkInspectionResult {
        if (!apkFile.isFile) {
            throw IllegalArgumentException("APK not found: ${apkFile.absolutePath}")
        }

        val apkBytes = apkFile.length()
        ZipFile(apkFile).use { zf ->
            val names = mutableSetOf<String>()
            var assetCount = 0
            var hasContent = false

            val entries = zf.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val name = entry.name
                names.add(name)
                if (name.startsWith(RobduxConstants.ASSETS_PREFIX) && !entry.isDirectory) {
                    assetCount++
                    if (name.startsWith(RobduxConstants.REQUIRED_CONTENT_PREFIX)) {
                        hasContent = true
                    }
                }
            }

            if (RobduxConstants.REQUIRED_LIB_PATH !in names) {
                throw IllegalArgumentException(
                    "APK does not contain lib/x86_64/libroblox.so (x86-64 Roblox APK required)"
                )
            }
            if (RobduxConstants.REQUIRED_CACERT_PATH !in names) {
                throw IllegalArgumentException("APK is missing assets/ssl/cacert.pem")
            }
            if (!hasContent) {
                throw IllegalArgumentException("APK is missing assets/content/")
            }

            val libEntry = zf.getEntry(RobduxConstants.REQUIRED_LIB_PATH)
                ?: throw IllegalArgumentException("APK does not contain lib/x86_64/libroblox.so")

            val (engineVersion, engineSha, engineBytes) = zf.getInputStream(libEntry).use { stream ->
                scanEngineLibrary(stream)
            }

            val apkSha = precomputedApkSha256 ?: computeFileSha256(apkFile)
            return ApkInspectionResult(
                engineVersion = engineVersion,
                engineSha256 = engineSha,
                engineBytes = engineBytes,
                apkSha256 = apkSha,
                apkBytes = apkBytes,
                assetCount = assetCount,
                token = makeClientToken(engineVersion)
            )
        }
    }

    fun makeClientToken(engineVersion: String): String =
        "roblox-${engineVersion.replace('.', '_')}"

    fun isSafeArchivePath(entryName: String): Boolean {
        val rel = entryName.trimStart('/')
        if (rel.isEmpty()) return false
        return rel.split('/').none { it == ".." }
    }

    data class LibraryScanResult(
        val engineVersion: String,
        val sha256: String,
        val byteCount: Long
    )

    /**
     * Streams a potentially huge libroblox.so through SHA-256 and a byte-exact
     * sliding-window version scanner without loading the entire binary into RAM.
     */
    fun scanEngineLibrary(
        input: InputStream,
        chunkSize: Int = RobduxConstants.TRANSFER_BLOCK_SIZE
    ): LibraryScanResult {
        val overlapSize = 64
        val digest = MessageDigest.getInstance("SHA-256")
        val counts = LinkedHashMap<String, Int>()
        val buffer = ByteArray(chunkSize)
        var carry = ByteArray(0)
        var totalBytes = 0L

        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            totalBytes += read

            val combined = ByteArray(carry.size + read)
            if (carry.isNotEmpty()) {
                System.arraycopy(carry, 0, combined, 0, carry.size)
            }
            System.arraycopy(buffer, 0, combined, carry.size, read)

            // Match strictly using ISO-8859-1 so every byte maps 1:1 with zero alteration
            val text = String(combined, Charsets.ISO_8859_1)
            val acceptLimit = (combined.size - overlapSize).coerceAtLeast(0)
            for (match in RobduxConstants.ENGINE_VERSION_REGEX.findAll(text)) {
                if (match.range.first < acceptLimit) {
                    val version = match.groupValues[1]
                    counts[version] = (counts[version] ?: 0) + 1
                }
            }

            carry = if (combined.size > overlapSize) {
                combined.copyOfRange(combined.size - overlapSize, combined.size)
            } else {
                combined
            }
        }

        // Flush any match sitting inside the final carry tail
        if (carry.isNotEmpty()) {
            val tailText = String(carry, Charsets.ISO_8859_1)
            for (match in RobduxConstants.ENGINE_VERSION_REGEX.findAll(tailText)) {
                val version = match.groupValues[1]
                counts[version] = (counts[version] ?: 0) + 1
            }
        }

        val engineVersion = counts.maxByOrNull { it.value }?.key
            ?: throw IllegalArgumentException(
                "Could not detect embedded Roblox engine version in libroblox.so"
            )

        return LibraryScanResult(
            engineVersion = engineVersion,
            sha256 = digest.digest().toHexLower(),
            byteCount = totalBytes
        )
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(RobduxConstants.TRANSFER_BLOCK_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHexLower()
    }
}
