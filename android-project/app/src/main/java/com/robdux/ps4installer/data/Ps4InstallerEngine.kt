package com.robdux.ps4installer.data

import android.content.Context
import com.robdux.ps4installer.RobduxConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileInputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipFile

class Ps4InstallerEngine(private val context: Context) {

    fun isPortOpen(
        host: String,
        port: Int,
        timeoutMs: Int = RobduxConstants.PORT_CHECK_TIMEOUT_MS
    ): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun checkAllPorts(host: String, ftpPort: Int): ConnectionStatus {
        // Never send an empty TCP probe to BinLoader (9090): upstream load-abi-bridge.py
        // requires the first connection to 9090 to carry the actual payload.
        return ConnectionStatus(
            ftpPort = if (isPortOpen(host, ftpPort)) PortState.OPEN else PortState.CLOSED,
            binLoaderPort = PortState.UNKNOWN,
            debugPort = if (isPortOpen(host, RobduxConstants.DEFAULT_DEBUG_PORT)) {
                PortState.OPEN
            } else {
                PortState.CLOSED
            },
            lastCheckedHost = host
        )
    }

    suspend fun inspectSelectedApk(
        apkFile: SelectedFile,
        onProgress: (TransferProgress) -> Unit,
        log: (LogLevel, String) -> Unit
    ): ApkInspectionResult {
        log(LogLevel.INFO, "Inspecting APK: ${apkFile.displayName}")
        val (cachedApk, apkSha) = SafFileHelper.copyUriToCacheWithSha256(
            context = context,
            file = apkFile,
            prefix = "inspect"
        ) { copied, total ->
            val frac = if (total > 0) (copied.toFloat() / total).coerceIn(0f, 1f) else null
            onProgress(
                TransferProgress(
                    phase = "Caching & hashing APK",
                    detail = SafFileHelper.formatBytes(copied) +
                        if (total > 0) " / ${SafFileHelper.formatBytes(total)}" else "",
                    fraction = frac,
                    bytesTransferred = copied,
                    totalBytes = total.coerceAtLeast(0L),
                    isActive = true
                )
            )
        }

        return try {
            onProgress(
                TransferProgress(
                    phase = "Validating APK & scanning libroblox.so",
                    detail = apkFile.displayName,
                    fraction = null,
                    isActive = true
                )
            )
            val result = ApkInspector.inspectApkFile(cachedApk, precomputedApkSha256 = apkSha)
            log(
                LogLevel.SUCCESS,
                "Detected Roblox engine ${result.engineVersion} " +
                    "(libroblox.so ${SafFileHelper.formatWithCommas(result.engineBytes)} bytes, " +
                    "${result.assetCount} assets, token=${result.token})"
            )
            result
        } finally {
            cachedApk.delete()
        }
    }

    private suspend fun uploadFileVerified(
        ftp: FtpClient,
        localFile: File,
        remotePath: String,
        displayName: String,
        precomputedSha256: String?,
        onProgress: (TransferProgress) -> Unit,
        log: (LogLevel, String) -> Unit
    ): String {
        val expectedSize = localFile.length()
        val expectedSha = precomputedSha256 ?: ApkInspector.computeFileSha256(localFile)
        val parent = FtpClient.parentPosixPath(remotePath)
        ftp.mkdirs(parent)

        val corCtx = currentCoroutineContext()
        val t0 = System.nanoTime()
        log(
            LogLevel.INFO,
            "Uploading $displayName (${SafFileHelper.formatWithCommas(expectedSize)} bytes) -> $remotePath ..."
        )

        FileInputStream(localFile).use { input ->
            ftp.storeStream(
                remotePath = remotePath,
                input = input,
                onBytesSent = { sent ->
                    val frac = if (expectedSize > 0) (sent.toFloat() / expectedSize).coerceIn(0f, 1f) else null
                    onProgress(
                        TransferProgress(
                            phase = "Uploading $displayName",
                            detail = "${SafFileHelper.formatBytes(sent)} / ${SafFileHelper.formatBytes(expectedSize)}",
                            fraction = frac,
                            bytesTransferred = sent,
                            totalBytes = expectedSize,
                            isActive = true
                        )
                    )
                },
                checkCancelled = { corCtx.ensureActive() }
            )
        }
        val t1 = System.nanoTime()

        val remoteSize = ftp.remoteSize(remotePath)
        if (remoteSize != expectedSize) {
            throw IllegalStateException("Size mismatch after upload: $remoteSize != $expectedSize")
        }

        log(LogLevel.INFO, "Verifying full FTP readback SHA-256...")
        val digest = MessageDigest.getInstance("SHA-256")
        var readBytes = 0L

        ftp.retrieveStream(
            remotePath = remotePath,
            onChunk = { buffer, length, total ->
                digest.update(buffer, 0, length)
                readBytes = total
                val frac = if (expectedSize > 0) (total.toFloat() / expectedSize).coerceIn(0f, 1f) else null
                onProgress(
                    TransferProgress(
                        phase = "Verifying SHA-256 readback",
                        detail = "${SafFileHelper.formatBytes(total)} / ${SafFileHelper.formatBytes(expectedSize)}",
                        fraction = frac,
                        bytesTransferred = total,
                        totalBytes = expectedSize,
                        isActive = true
                    )
                )
            },
            checkCancelled = { corCtx.ensureActive() }
        )
        val t2 = System.nanoTime()

        val gotSha = digest.digest().toHexLower()
        if (readBytes != expectedSize || gotSha != expectedSha) {
            throw IllegalStateException("SHA-256 readback mismatch: $gotSha != $expectedSha")
        }

        val uploadSec = (t1 - t0) / 1_000_000_000.0
        val readbackSec = (t2 - t1) / 1_000_000_000.0
        log(
            LogLevel.SUCCESS,
            String.format(
                Locale.US,
                "VERIFIED %s (%,d bytes, upload %.1fs, readback %.1fs, sha256=%s...)",
                remotePath,
                expectedSize,
                uploadSec,
                readbackSec,
                gotSha.take(16)
            )
        )
        return gotSha
    }

    suspend fun provisionApkToPs4(
        host: String,
        ftpPort: Int,
        apkFile: SelectedFile,
        settingsOverride: SelectedFile?,
        flagNamesFile: SelectedFile?,
        onProgress: (TransferProgress) -> Unit,
        log: (LogLevel, String) -> Unit
    ): ApkInspectionResult {
        log(LogLevel.INFO, "Inspecting APK: ${apkFile.displayName}")
        val (cachedApk, apkSha) = SafFileHelper.copyUriToCacheWithSha256(
            context = context,
            file = apkFile,
            prefix = "prov"
        ) { copied, total ->
            val frac = if (total > 0) (copied.toFloat() / total).coerceIn(0f, 1f) else null
            onProgress(
                TransferProgress(
                    phase = "Preparing APK locally",
                    detail = SafFileHelper.formatBytes(copied) +
                        if (total > 0) " / ${SafFileHelper.formatBytes(total)}" else "",
                    fraction = frac,
                    bytesTransferred = copied,
                    totalBytes = total.coerceAtLeast(0L),
                    isActive = true
                )
            )
        }

        try {
            val info = ApkInspector.inspectApkFile(cachedApk, precomputedApkSha256 = apkSha)
            log(
                LogLevel.SUCCESS,
                "Detected Roblox engine ${info.engineVersion} " +
                    "(libroblox.so ${SafFileHelper.formatWithCommas(info.engineBytes)} bytes, " +
                    "${info.assetCount} assets)"
            )

            onProgress(
                TransferProgress(
                    phase = "Fetching client settings",
                    detail = RobduxConstants.SETTINGS_URL,
                    fraction = null,
                    isActive = true
                )
            )
            val overrideBytes = settingsOverride?.let {
                SafFileHelper.readUriBytes(context, it.uri, "client-settings.json")
            }
            val settingsBytes = ClientSettingsFetcher.fetchClientSettings(overrideBytes, log)
            val flagNamesBytes = if (flagNamesFile != null) {
                log(LogLevel.INFO, "Using custom native-flag-names.txt (${flagNamesFile.displayName})")
                SafFileHelper.readUriBytes(context, flagNamesFile.uri, "native-flag-names.txt")
            } else {
                val bundled = context.assets.open(RobduxConstants.BUNDLED_FLAG_NAMES_ASSET).use { it.readBytes() }
                log(
                    LogLevel.INFO,
                    "Using bundled native-flag-names.txt (${SafFileHelper.formatWithCommas(bundled.size.toLong())} bytes)"
                )
                bundled
            }
            if (flagNamesBytes.isEmpty()) {
                throw IllegalArgumentException(
                    "native-flag-names.txt is empty; Robdux PS4 client_bundle.h requires a non-empty file."
                )
            }
            val identityBytes = info.identityDiagnostic.toByteArray(Charsets.US_ASCII)
            val bundleRoot = info.bundleRoot
            val corCtx = currentCoroutineContext()

            log(LogLevel.INFO, "Connecting to PS4 FTP $host:$ftpPort ...")
            FtpClient(host, ftpPort).use { ftp ->
                ftp.connect()
                ftp.mkdirs(bundleRoot)

                // 1. Upload assets.apk (verified via full SHA-256 readback)
                val apkRemote = "$bundleRoot/assets.apk"
                if (ftp.remoteSize(apkRemote) == info.apkBytes) {
                    log(LogLevel.INFO, "Skipping assets.apk (already present with exact size)")
                } else {
                    uploadFileVerified(
                        ftp = ftp,
                        localFile = cachedApk,
                        remotePath = apkRemote,
                        displayName = apkFile.displayName,
                        precomputedSha256 = info.apkSha256,
                        onProgress = onProgress,
                        log = log
                    )
                }

                // 2. Upload libroblox.so & extracted assets directly from ZipFile
                ZipFile(cachedApk).use { zf ->
                    val libRemote = "$bundleRoot/libroblox.so"
                    if (ftp.remoteSize(libRemote) == info.engineBytes) {
                        log(LogLevel.INFO, "Skipping libroblox.so (already present with exact size)")
                    } else {
                        log(
                            LogLevel.INFO,
                            "Uploading libroblox.so (${SafFileHelper.formatWithCommas(info.engineBytes)} bytes)..."
                        )
                        val libEntry = zf.getEntry(RobduxConstants.REQUIRED_LIB_PATH)
                            ?: throw IllegalStateException("Missing libroblox.so in APK")
                        zf.getInputStream(libEntry).use { libStream ->
                            ftp.storeStream(
                                remotePath = libRemote,
                                input = libStream,
                                onBytesSent = { sent ->
                                    val frac = if (info.engineBytes > 0) {
                                        (sent.toFloat() / info.engineBytes).coerceIn(0f, 1f)
                                    } else null
                                    onProgress(
                                        TransferProgress(
                                            phase = "Uploading libroblox.so",
                                            detail = "${SafFileHelper.formatBytes(sent)} / ${SafFileHelper.formatBytes(info.engineBytes)}",
                                            fraction = frac,
                                            bytesTransferred = sent,
                                            totalBytes = info.engineBytes,
                                            isActive = true
                                        )
                                    )
                                },
                                checkCancelled = { corCtx.ensureActive() }
                            )
                        }
                    }

                    val assetEntries = mutableListOf<java.util.zip.ZipEntry>()
                    val allEntries = zf.entries()
                    while (allEntries.hasMoreElements()) {
                        val zi = allEntries.nextElement()
                        if (zi.name.startsWith(RobduxConstants.ASSETS_PREFIX) && !zi.isDirectory) {
                            assetEntries.add(zi)
                        }
                    }

                    var uploaded = 0
                    var skipped = 0
                    val totalAssets = assetEntries.size
                    assetEntries.forEachIndexed { index, zi ->
                        corCtx.ensureActive()
                        if (!ApkInspector.isSafeArchivePath(zi.name)) {
                            throw SecurityException("Unsafe archive path: ${zi.name}")
                        }
                        val rel = zi.name.trimStart('/')
                        val remoteAsset = "$bundleRoot/$rel"
                        if (zi.size >= 0 && ftp.remoteSize(remoteAsset) == zi.size) {
                            skipped++
                        } else {
                            zf.getInputStream(zi).use { assetStream ->
                                ftp.storeStream(
                                    remotePath = remoteAsset,
                                    input = assetStream,
                                    checkCancelled = { corCtx.ensureActive() }
                                )
                            }
                            uploaded++
                        }

                        val idx = index + 1
                        if (idx % 10 == 0 || idx == totalAssets) {
                            onProgress(
                                TransferProgress(
                                    phase = "Uploading APK assets",
                                    detail = "$idx/$totalAssets (uploaded=$uploaded, skipped=$skipped)",
                                    fraction = if (totalAssets > 0) idx.toFloat() / totalAssets else 1f,
                                    bytesTransferred = idx.toLong(),
                                    totalBytes = totalAssets.toLong(),
                                    isActive = true
                                )
                            )
                        }
                        if (idx % 100 == 0 || idx == totalAssets) {
                            log(
                                LogLevel.INFO,
                                "Assets progress: $idx/$totalAssets (uploaded=$uploaded, skipped=$skipped)"
                            )
                        }
                    }
                }

                // 3. Upload metadata files required by client_bundle.h
                onProgress(
                    TransferProgress(
                        phase = "Uploading bundle metadata & activating",
                        detail = info.token,
                        fraction = null,
                        isActive = true
                    )
                )
                ftp.uploadBytes(
                    "$bundleRoot/client-settings.json",
                    settingsBytes,
                    checkCancelled = { corCtx.ensureActive() }
                )
                ftp.uploadBytes(
                    "$bundleRoot/native-flag-names.txt",
                    flagNamesBytes,
                    checkCancelled = { corCtx.ensureActive() }
                )
                ftp.uploadBytes(
                    "$bundleRoot/client-cordial-identity-diagnostic",
                    identityBytes,
                    checkCancelled = { corCtx.ensureActive() }
                )

                // Verify every file required by ports/orbis/runtime/client_bundle.h exists with size > 0
                for (requiredName in RobduxConstants.REQUIRED_BUNDLE_FILES) {
                    val rSize = ftp.remoteSize("$bundleRoot/$requiredName")
                    if (rSize == null || rSize <= 0L) {
                        throw IllegalStateException(
                            "Incomplete client bundle on PS4: $bundleRoot/$requiredName is missing or empty (size=$rSize)"
                        )
                    }
                }
                log(LogLevel.SUCCESS, "Verified all 6 required bundle files are non-empty on PS4.")

                // Activate bundle LAST so partial uploads are never selected
                ftp.uploadBytes(
                    RobduxConstants.ACTIVE_CLIENT_FILE,
                    "${info.token}\n".toByteArray(Charsets.US_ASCII),
                    checkCancelled = { corCtx.ensureActive() }
                )
            }

            log(
                LogLevel.SUCCESS,
                "DONE! Activated ${RobduxConstants.ACTIVE_CLIENT_FILE} -> ${info.token}"
            )
            return info
        } finally {
            cachedApk.delete()
        }
    }

    suspend fun uploadRuntimePkg(
        host: String,
        ftpPort: Int,
        pkgFile: SelectedFile,
        onProgress: (TransferProgress) -> Unit,
        log: (LogLevel, String) -> Unit
    ): String {
        val (cachedPkg, pkgSha) = SafFileHelper.copyUriToCacheWithSha256(
            context = context,
            file = pkgFile,
            prefix = "pkg"
        ) { copied, total ->
            val frac = if (total > 0) (copied.toFloat() / total).coerceIn(0f, 1f) else null
            onProgress(
                TransferProgress(
                    phase = "Preparing Runtime PKG",
                    detail = SafFileHelper.formatBytes(copied) +
                        if (total > 0) " / ${SafFileHelper.formatBytes(total)}" else "",
                    fraction = frac,
                    bytesTransferred = copied,
                    totalBytes = total.coerceAtLeast(0L),
                    isActive = true
                )
            )
        }

        try {
            val remotePath = "${RobduxConstants.PKG_DIR}/${RobduxConstants.PKG_PREFIX}${pkgFile.displayName}"
            log(LogLevel.INFO, "Connecting to PS4 FTP $host:$ftpPort ...")
            val sha = FtpClient(host, ftpPort).use { ftp ->
                ftp.connect()
                uploadFileVerified(
                    ftp = ftp,
                    localFile = cachedPkg,
                    remotePath = remotePath,
                    displayName = pkgFile.displayName,
                    precomputedSha256 = pkgSha,
                    onProgress = onProgress,
                    log = log
                )
            }
            log(
                LogLevel.SUCCESS,
                "Install $remotePath via GoldHEN Package Installer on your PS4."
            )
            return sha
        } finally {
            cachedPkg.delete()
        }
    }

    suspend fun loadAbiBridge(
        host: String,
        bridgeFile: SelectedFile,
        onProgress: (TransferProgress) -> Unit,
        log: (LogLevel, String) -> Unit
    ) {
        onProgress(
            TransferProgress(
                phase = "Checking port 744",
                detail = "$host:${RobduxConstants.DEFAULT_DEBUG_PORT}",
                fraction = null,
                isActive = true
            )
        )
        if (isPortOpen(host, RobduxConstants.DEFAULT_DEBUG_PORT)) {
            log(
                LogLevel.SUCCESS,
                "Port 744 is already open (bridge or ps4debug already loaded). Skipping send."
            )
            return
        }

        val data = SafFileHelper.readUriBytes(context, bridgeFile.uri, bridgeFile.displayName)
        val sha = MessageDigest.getInstance("SHA-256").digest(data).toHexLower()

        log(
            LogLevel.INFO,
            "Sending ${bridgeFile.displayName} (${SafFileHelper.formatWithCommas(data.size.toLong())} bytes, " +
                "sha256=${sha.take(16)}...) -> $host:${RobduxConstants.DEFAULT_BINLOADER_PORT}"
        )
        onProgress(
            TransferProgress(
                phase = "Sending ABI Bridge to BinLoader",
                detail = "$host:${RobduxConstants.DEFAULT_BINLOADER_PORT}",
                fraction = null,
                isActive = true
            )
        )

        Socket().use { socket ->
            socket.connect(
                InetSocketAddress(host, RobduxConstants.DEFAULT_BINLOADER_PORT),
                RobduxConstants.BINLOADER_CONNECT_TIMEOUT_MS
            )
            socket.soTimeout = RobduxConstants.BINLOADER_CONNECT_TIMEOUT_MS
            socket.getOutputStream().apply {
                write(data)
                flush()
            }
            socket.shutdownOutput()
        }

        val startMs = System.currentTimeMillis()
        val deadlineMs = startMs + RobduxConstants.BRIDGE_POLL_DEADLINE_MS
        while (System.currentTimeMillis() < deadlineMs) {
            currentCoroutineContext().ensureActive()
            if (isPortOpen(host, RobduxConstants.DEFAULT_DEBUG_PORT)) {
                log(
                    LogLevel.SUCCESS,
                    "SUCCESS! ABI Bridge (v6) is active on port 744. You can now launch Robdux PS4!"
                )
                return
            }
            val elapsed = ((System.currentTimeMillis() - startMs) / 1000.0)
            onProgress(
                TransferProgress(
                    phase = "Waiting for port 744",
                    detail = String.format(Locale.US, "%.1fs / 20.0s", elapsed),
                    fraction = ((System.currentTimeMillis() - startMs).toFloat() /
                        RobduxConstants.BRIDGE_POLL_DEADLINE_MS).coerceIn(0f, 1f),
                    isActive = true
                )
            )
            delay(RobduxConstants.BRIDGE_POLL_INTERVAL_MS)
        }

        if (!isPortOpen(host, RobduxConstants.DEFAULT_DEBUG_PORT)) {
            throw IllegalStateException(RobduxConstants.BRIDGE_TIMEOUT_ERROR)
        }

        log(
            LogLevel.SUCCESS,
            "SUCCESS! ABI Bridge (v6) is active on port 744. You can now launch Robdux PS4!"
        )
    }

    suspend fun fetchLiveSettingsPreview(
        overrideFile: SelectedFile?,
        log: (LogLevel, String) -> Unit
    ): ByteArray {
        val overrideBytes = overrideFile?.let {
            SafFileHelper.readUriBytes(context, it.uri, "client-settings.json")
        }
        return try {
            ClientSettingsFetcher.fetchClientSettings(overrideBytes, log)
        } catch (ce: CancellationException) {
            throw ce
        }
    }
}
