package com.robdux.ps4installer.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.robdux.ps4installer.RobduxConstants
import com.robdux.ps4installer.data.ApkInspectionResult
import com.robdux.ps4installer.data.AppLanguage
import com.robdux.ps4installer.data.ConnectionStatus
import com.robdux.ps4installer.data.LogEntry
import com.robdux.ps4installer.data.LogLevel
import com.robdux.ps4installer.data.PortState
import com.robdux.ps4installer.data.Ps4InstallerEngine
import com.robdux.ps4installer.data.SafFileHelper
import com.robdux.ps4installer.data.SelectedFile
import com.robdux.ps4installer.data.TransferProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class InstallerUiState(
    val language: AppLanguage = AppLanguage.EN,
    val host: String = RobduxConstants.DEFAULT_PS4_IP,
    val ftpPortText: String = RobduxConstants.DEFAULT_FTP_PORT.toString(),
    val apkFile: SelectedFile? = null,
    val pkgFile: SelectedFile? = null,
    val bridgeFile: SelectedFile? = null,
    val settingsFile: SelectedFile? = null,
    val flagNamesFile: SelectedFile? = null,
    val lastInspection: ApkInspectionResult? = null,
    val connectionStatus: ConnectionStatus = ConnectionStatus(),
    val progress: TransferProgress = TransferProgress(phase = "Idle"),
    val isBusy: Boolean = false,
    val errorDialogMessage: String? = null,
    val logs: List<LogEntry> = emptyList()
)

class InstallerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("robdux_installer_prefs", Context.MODE_PRIVATE)
    private val engine = Ps4InstallerEngine(application.applicationContext)
    private val logIdCounter = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private var activeJob: Job? = null

    private val _uiState = MutableStateFlow(
        InstallerUiState(
            language = if (prefs.getString("lang", "en") == "sv") AppLanguage.SV else AppLanguage.EN,
            host = prefs.getString("host", RobduxConstants.DEFAULT_PS4_IP)
                ?: RobduxConstants.DEFAULT_PS4_IP,
            ftpPortText = prefs.getString("ftp_port", RobduxConstants.DEFAULT_FTP_PORT.toString())
                ?: RobduxConstants.DEFAULT_FTP_PORT.toString()
        )
    )
    val uiState: StateFlow<InstallerUiState> = _uiState.asStateFlow()

    init {
        appendLog(
            LogLevel.INFO,
            "ROBDUX PS4 Installer ready. Default target: ${_uiState.value.host}:${_uiState.value.ftpPortText}"
        )
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.language == AppLanguage.EN) AppLanguage.SV else AppLanguage.EN
        prefs.edit().putString("lang", next.code).apply()
        _uiState.update { it.copy(language = next) }
    }

    fun updateHost(value: String) {
        _uiState.update { it.copy(host = value) }
        prefs.edit().putString("host", value.trim()).apply()
    }

    fun updateFtpPort(value: String) {
        val filtered = value.filter { it.isDigit() }.take(5)
        _uiState.update { it.copy(ftpPortText = filtered) }
        if (filtered.isNotEmpty()) {
            prefs.edit().putString("ftp_port", filtered).apply()
        }
    }

    fun selectApk(uri: Uri) {
        val file = SafFileHelper.queryFileInfo(getApplication(), uri, "roblox-x86_64.apk")
        _uiState.update { it.copy(apkFile = file, lastInspection = null) }
        appendLog(
            LogLevel.INFO,
            "Selected APK: ${file.displayName}" +
                (file.sizeBytes?.let { " (${SafFileHelper.formatBytes(it)})" } ?: "")
        )
    }

    fun clearApk() {
        _uiState.update { it.copy(apkFile = null, lastInspection = null) }
    }

    fun selectPkg(uri: Uri) {
        val file = SafFileHelper.queryFileInfo(getApplication(), uri, "Robdux-PS4-Runtime.pkg")
        _uiState.update { it.copy(pkgFile = file) }
        appendLog(
            LogLevel.INFO,
            "Selected Runtime PKG: ${file.displayName}" +
                (file.sizeBytes?.let { " (${SafFileHelper.formatBytes(it)})" } ?: "")
        )
    }

    fun clearPkg() {
        _uiState.update { it.copy(pkgFile = null) }
    }

    fun selectBridge(uri: Uri) {
        val file = SafFileHelper.queryFileInfo(getApplication(), uri, "robdux-bridge-v6.bin")
        _uiState.update { it.copy(bridgeFile = file) }
        appendLog(
            LogLevel.INFO,
            "Selected ABI Bridge BIN: ${file.displayName}" +
                (file.sizeBytes?.let { " (${SafFileHelper.formatBytes(it)})" } ?: "")
        )
    }

    fun clearBridge() {
        _uiState.update { it.copy(bridgeFile = null) }
    }

    fun selectSettingsOverride(uri: Uri) {
        val file = SafFileHelper.queryFileInfo(getApplication(), uri, "client-settings.json")
        _uiState.update { it.copy(settingsFile = file) }
        appendLog(LogLevel.INFO, "Selected local client-settings.json: ${file.displayName}")
    }

    fun clearSettingsOverride() {
        _uiState.update { it.copy(settingsFile = null) }
    }

    fun selectFlagNames(uri: Uri) {
        val file = SafFileHelper.queryFileInfo(getApplication(), uri, "native-flag-names.txt")
        _uiState.update { it.copy(flagNamesFile = file) }
        appendLog(LogLevel.INFO, "Selected native-flag-names.txt: ${file.displayName}")
    }

    fun clearFlagNames() {
        _uiState.update { it.copy(flagNamesFile = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorDialogMessage = null) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun exportLogsText(): String =
        _uiState.value.logs.joinToString("\n") { "[${it.timestamp}] ${it.message}" }

    fun cancelActiveOperation() {
        activeJob?.cancel()
        appendLog(LogLevel.WARN, "Cancellation requested...")
    }

    fun checkPorts() {
        val host = requireValidHost() ?: return
        val ftpPort = requireValidPort() ?: return
        runOperation("Checking PS4 ports") {
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus(
                        ftpPort = PortState.CHECKING,
                        binLoaderPort = PortState.CHECKING,
                        debugPort = PortState.CHECKING,
                        lastCheckedHost = host
                    )
                )
            }
            appendLog(
                LogLevel.INFO,
                "Probing $host (FTP $ftpPort, BinLoader ${RobduxConstants.DEFAULT_BINLOADER_PORT}, " +
                    "Bridge/Debug ${RobduxConstants.DEFAULT_DEBUG_PORT})..."
            )
            val status = engine.checkAllPorts(host, ftpPort)
            _uiState.update { it.copy(connectionStatus = status) }
            appendLog(
                if (status.ftpPort == PortState.OPEN) LogLevel.SUCCESS else LogLevel.WARN,
                "Port check $host -> FTP($ftpPort)=${status.ftpPort}, " +
                    "BinLoader(9090)=${status.binLoaderPort}, Debug(744)=${status.debugPort}"
            )
        }
    }

    fun inspectApkOnly() {
        val apk = _uiState.value.apkFile
        if (apk == null) {
            showError("Please select an official Roblox x86-64 .apk file first.")
            return
        }
        runOperation("Inspecting APK") {
            val result = engine.inspectSelectedApk(
                apkFile = apk,
                onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                log = ::appendLog
            )
            _uiState.update { it.copy(lastInspection = result) }
        }
    }

    fun testFetchFastFlags() {
        val overrideFile = _uiState.value.settingsFile
        runOperation("Fetching Roblox client settings") {
            engine.fetchLiveSettingsPreview(overrideFile, ::appendLog)
        }
    }

    fun provisionApk() {
        val host = requireValidHost() ?: return
        val ftpPort = requireValidPort() ?: return
        val apk = _uiState.value.apkFile
        if (apk == null) {
            showError("Please select an official Roblox x86-64 .apk file first.")
            return
        }
        val settingsOverride = _uiState.value.settingsFile
        val flagNames = _uiState.value.flagNamesFile

        runOperation("Provisioning Roblox APK") {
            val result = engine.provisionApkToPs4(
                host = host,
                ftpPort = ftpPort,
                apkFile = apk,
                settingsOverride = settingsOverride,
                flagNamesFile = flagNames,
                onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                log = ::appendLog
            )
            _uiState.update { it.copy(lastInspection = result) }
        }
    }

    fun uploadPkg() {
        val host = requireValidHost() ?: return
        val ftpPort = requireValidPort() ?: return
        val pkg = _uiState.value.pkgFile
        if (pkg == null) {
            showError("Please select Robdux-PS4-Runtime-*.pkg first.")
            return
        }
        runOperation("Uploading Runtime PKG") {
            engine.uploadRuntimePkg(
                host = host,
                ftpPort = ftpPort,
                pkgFile = pkg,
                onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                log = ::appendLog
            )
        }
    }

    fun loadBridge() {
        val host = requireValidHost() ?: return
        val bridge = _uiState.value.bridgeFile
        if (bridge == null) {
            showError("Please select ps4debug-ng-1.3.5-robdux-bridge-v6.bin first.")
            return
        }
        runOperation("Loading ABI Bridge (v6)") {
            engine.loadAbiBridge(
                host = host,
                bridgeFile = bridge,
                onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                log = ::appendLog
            )
            val status = engine.checkAllPorts(host, _uiState.value.ftpPortText.toIntOrNull()
                ?: RobduxConstants.DEFAULT_FTP_PORT)
            _uiState.update { it.copy(connectionStatus = status) }
        }
    }

    fun runFullSetup() {
        val host = requireValidHost() ?: return
        val ftpPort = requireValidPort() ?: return
        val state = _uiState.value
        if (state.apkFile == null && state.pkgFile == null && state.bridgeFile == null) {
            showError("Select at least one file (APK, Runtime PKG, or ABI Bridge BIN) before running Full Setup.")
            return
        }

        runOperation("Running Full Setup") {
            if (state.apkFile != null) {
                val result = engine.provisionApkToPs4(
                    host = host,
                    ftpPort = ftpPort,
                    apkFile = state.apkFile,
                    settingsOverride = state.settingsFile,
                    flagNamesFile = state.flagNamesFile,
                    onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                    log = ::appendLog
                )
                _uiState.update { it.copy(lastInspection = result) }
            }
            if (state.pkgFile != null) {
                engine.uploadRuntimePkg(
                    host = host,
                    ftpPort = ftpPort,
                    pkgFile = state.pkgFile,
                    onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                    log = ::appendLog
                )
            }
            if (state.bridgeFile != null) {
                engine.loadAbiBridge(
                    host = host,
                    bridgeFile = state.bridgeFile,
                    onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                    log = ::appendLog
                )
                val status = engine.checkAllPorts(host, ftpPort)
                _uiState.update { it.copy(connectionStatus = status) }
            }
            appendLog(LogLevel.SUCCESS, "Full setup sequence finished.")
        }
    }

    private fun runOperation(label: String, block: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        _uiState.update {
            it.copy(
                isBusy = true,
                progress = TransferProgress(phase = label, isActive = true, fraction = null)
            )
        }
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                block()
            } catch (_: CancellationException) {
                appendLog(LogLevel.WARN, "Operation cancelled: $label")
            } catch (exc: Exception) {
                val msg = exc.message ?: exc::class.java.simpleName
                appendLog(LogLevel.ERROR, "ERROR: $msg")
                _uiState.update { it.copy(errorDialogMessage = msg) }
            } finally {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = TransferProgress(phase = "Idle", isActive = false)
                    )
                }
                activeJob = null
            }
        }
    }

    private fun requireValidHost(): String? {
        val host = _uiState.value.host.trim()
        if (host.isEmpty()) {
            showError("PS4 IP address cannot be empty.")
            return null
        }
        return host
    }

    private fun requireValidPort(): Int? {
        val port = _uiState.value.ftpPortText.toIntOrNull()
        if (port == null || port !in 1..65535) {
            showError("FTP port must be a valid number between 1 and 65535.")
            return null
        }
        return port
    }

    private fun showError(message: String) {
        appendLog(LogLevel.ERROR, "ERROR: $message")
        _uiState.update { it.copy(errorDialogMessage = message) }
    }

    private fun appendLog(level: LogLevel, message: String) {
        val entry = LogEntry(
            id = logIdCounter.getAndIncrement(),
            timestamp = synchronized(timeFormat) { timeFormat.format(Date()) },
            level = level,
            message = message
        )
        _uiState.update { current ->
            val updated = (current.logs + entry).takeLast(500)
            current.copy(logs = updated)
        }
    }
}
