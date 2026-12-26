package com.robdux.ps4installer.ui

import com.robdux.ps4installer.data.AppLanguage

data class InstallerStrings(
    val title: String,
    val subtitle: String,
    val hostLabel: String,
    val ftpPortLabel: String,
    val apkLabel: String,
    val runtimePkgLabel: String,
    val bridgeBinLabel: String,
    val settingsLabel: String,
    val flagNamesLabel: String,
    val browse: String,
    val clear: String,
    val btnCheckPorts: String,
    val btnInspectApk: String,
    val btnFetchFlags: String,
    val btnProvision: String,
    val btnPkg: String,
    val btnBridge: String,
    val btnAll: String,
    val btnCancel: String,
    val langToggle: String,
    val logLabel: String,
    val copyLog: String,
    val clearLog: String,
    val notSelected: String,
    val optional: String,
    val advancedTitle: String
)

object Strings {
    val English = InstallerStrings(
        title = "ROBDUX PS4 Installer",
        subtitle = "Zero-copyright native Android provisioner (Cordial v0.37.0 + ABI Bridge v6)",
        hostLabel = "PS4 IP address",
        ftpPortLabel = "FTP port",
        apkLabel = "Official Roblox x86-64 APK",
        runtimePkgLabel = "Robdux Runtime PKG (optional)",
        bridgeBinLabel = "ABI Bridge v6 .bin (optional)",
        settingsLabel = "client-settings.json (optional)",
        flagNamesLabel = "native-flag-names.txt (bundled; override optional)",
        browse = "Browse...",
        clear = "Clear",
        btnCheckPorts = "Check PS4 Ports",
        btnInspectApk = "Inspect APK",
        btnFetchFlags = "Test FastFlags",
        btnProvision = "1. Provision Roblox APK -> PS4 /data",
        btnPkg = "2. Upload Runtime PKG -> /data/pkg",
        btnBridge = "3. Load ABI Bridge (v6) -> BinLoader",
        btnAll = "Run Full Setup (APK + PKG + Bridge)",
        btnCancel = "Cancel",
        langToggle = "Svenska",
        logLabel = "Status & verification log",
        copyLog = "Copy",
        clearLog = "Clear",
        notSelected = "No file selected",
        optional = "Optional override",
        advancedTitle = "Advanced metadata overrides"
    )

    val Swedish = InstallerStrings(
        title = "ROBDUX PS4 Installer",
        subtitle = "Noll-copyright Android-installation (Cordial v0.37.0 + ABI-brygga v6)",
        hostLabel = "PS4 IP-adress",
        ftpPortLabel = "FTP-port",
        apkLabel = "Officiell Roblox x86-64 APK",
        runtimePkgLabel = "Robdux Runtime-PKG (valfri)",
        bridgeBinLabel = "ABI-brygga v6 .bin (valfri)",
        settingsLabel = "client-settings.json (valfri)",
        flagNamesLabel = "native-flag-names.txt (inbyggd; valfri ersättning)",
        browse = "Bläddra...",
        clear = "Rensa",
        btnCheckPorts = "Kontrollera PS4-portar",
        btnInspectApk = "Inspektera APK",
        btnFetchFlags = "Testa FastFlags",
        btnProvision = "1. Installera Roblox APK -> PS4 /data",
        btnPkg = "2. Ladda upp Runtime-PKG -> /data/pkg",
        btnBridge = "3. Ladda ABI-brygga (v6) -> BinLoader",
        btnAll = "Kör allt (APK + PKG + Brygga)",
        btnCancel = "Avbryt",
        langToggle = "English",
        logLabel = "Status & verifieringslogg",
        copyLog = "Kopiera",
        clearLog = "Rensa",
        notSelected = "Ingen fil vald",
        optional = "Valfri fil",
        advancedTitle = "Avancerade metadatafiler"
    )

    fun forLanguage(lang: AppLanguage): InstallerStrings = when (lang) {
        AppLanguage.EN -> English
        AppLanguage.SV -> Swedish
    }
}
