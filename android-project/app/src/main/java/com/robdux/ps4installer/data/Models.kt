package com.robdux.ps4installer.data

import android.net.Uri

enum class AppLanguage(val code: String) {
    EN("en"),
    SV("sv")
}

enum class PortState {
    UNKNOWN,
    CHECKING,
    OPEN,
    CLOSED
}

data class ConnectionStatus(
    val ftpPort: PortState = PortState.UNKNOWN,
    val binLoaderPort: PortState = PortState.UNKNOWN,
    val debugPort: PortState = PortState.UNKNOWN,
    val lastCheckedHost: String? = null
)

data class SelectedFile(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long?
)

data class ApkInspectionResult(
    val engineVersion: String,
    val engineSha256: String,
    val engineBytes: Long,
    val apkSha256: String,
    val apkBytes: Long,
    val assetCount: Int,
    val token: String
) {
    val bundleRoot: String get() = "/data/robdux/clients/$token"
    val identityDiagnostic: String get() = "$engineVersion 8192 android\n"
}

data class TransferProgress(
    val phase: String,
    val detail: String = "",
    val fraction: Float? = null, // null = indeterminate
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val isActive: Boolean = false
)

enum class LogLevel {
    INFO,
    SUCCESS,
    WARN,
    ERROR
}

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String
)
