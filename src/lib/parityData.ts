export interface ParityItem {
  area: string;
  pythonSource: string;
  kotlinNative: string;
  file: string;
}

export const PARITY_ITEMS: ParityItem[] = [
  {
    area: 'Default PS4 IP & Ports',
    pythonSource: 'FTP 2121, BinLoader 9090, Debug 744 (GUI host 192.168.1.100)',
    kotlinNative: 'Default IP 192.168.1.155 (user requirement), persisted in SharedPreferences; ports 2121 / 9090 / 744',
    file: 'RobduxConstants.kt',
  },
  {
    area: 'APK Structure Validation',
    pythonSource: 'Checks lib/x86_64/libroblox.so, assets/ssl/cacert.pem, assets/content/',
    kotlinNative: 'Identical checks & error strings via ZipFile streaming over SAF cached APK',
    file: 'ApkInspector.kt',
  },
  {
    area: 'Engine Version Regex',
    pythonSource: 'rb"\\x00(2\\.\\d{3,4}\\.0\\.\\d{3,5})\\x00" (most frequent match)',
    kotlinNative: 'ISO-8859-1 byte-exact sliding-window scanner with 64-byte overlap (zero OOM)',
    file: 'ApkInspector.kt',
  },
  {
    area: 'Client Token Naming',
    pythonSource: 'f"roblox-{engine_version.replace(\'.\', \'_\')}"',
    kotlinNative: '"roblox-${engineVersion.replace(\'.\', \'_\')}"',
    file: 'ApkInspector.kt',
  },
  {
    area: 'Roblox FastFlags Fetch',
    pythonSource: 'GET clientsettingscdn.roblox.com/v2/settings/application/AndroidApp (UA RobduxPS4-Installer/1.0, 15s, fallback {"applicationSettings":{}}\\n)',
    kotlinNative: 'HttpURLConnection with identical URL, User-Agent, 15s timeout, JSON check, fallback, and local override',
    file: 'ClientSettingsFetcher.kt',
  },
  {
    area: 'FTP Transport & Verification',
    pythonSource: 'ftplib.FTP(), TYPE I, blocksize=262144, MKD cache, SIZE skip, RETR SHA-256 readback',
    kotlinNative: 'Pure Kotlin RFC-959 FTP client with PASV/EPSV (handles GoldHEN 0.0.0.0), 256 KiB buffers, cancel support, SHA-256 readback',
    file: 'FtpClient.kt',
  },
  {
    area: 'PS4 Bundle Layout & Activation',
    pythonSource: '/data/robdux/clients/<token>/{assets.apk, libroblox.so, assets/..., client-settings.json, native-flag-names.txt, client-cordial-identity-diagnostic}, then /data/robdux-active-client last',
    kotlinNative: 'Identical POSIX paths, path traversal guard (no ".."), progress every 100 assets, activates last',
    file: 'Ps4InstallerEngine.kt',
  },
  {
    area: 'Runtime PKG Upload',
    pythonSource: '/data/pkg/000<filename> with full FTP readback SHA-256 verification',
    kotlinNative: 'Exact /data/pkg/000<displayName> path with full readback SHA-256 verification',
    file: 'Ps4InstallerEngine.kt',
  },
  {
    area: 'ABI Bridge Loader',
    pythonSource: 'Check port 744; send raw .bin to port 9090; shutdown(SHUT_WR); poll 744 every 250ms up to 15s',
    kotlinNative: 'Identical socket flow, shutdownOutput(), 250ms poll loop for 15s, exact GoldHEN error message',
    file: 'Ps4InstallerEngine.kt',
  },
  {
    area: 'UI Localization & Controls',
    pythonSource: 'English & Svenska TEXTS dict, 4 action buttons (APK, PKG, Bridge, Full Setup)',
    kotlinNative: 'Material 3 Jetpack Compose UI, EN/SV toggle, port status pills, progress bar, cancel button, copyable log',
    file: 'InstallerScreen.kt',
  },
];

export const TEXTS = {
  en: {
    title: 'ROBDUX PS4 Installer',
    subtitle: 'Native Android project (Kotlin & Jetpack Compose) + live browser APK inspector',
    host: 'PS4 IP address',
    ftpPort: 'FTP port',
    apk: 'Official Roblox x86-64 APK',
    pkg: 'Robdux Runtime PKG (optional)',
    bridge: 'ABI Bridge v6 .bin (optional)',
    settings: 'client-settings.json (optional)',
    flags: 'native-flag-names.txt (optional)',
    browse: 'Browse...',
    checkPorts: 'Check PS4 Ports',
    inspectApk: 'Inspect APK',
    testFlags: 'Test FastFlags',
    btnProvision: '1. Provision Roblox APK -> PS4 /data',
    btnPkg: '2. Upload Runtime PKG -> /data/pkg',
    btnBridge: '3. Load ABI Bridge (v6) -> BinLoader',
    btnAll: 'Run Full Setup (APK + PKG + Bridge)',
    langBtn: 'Svenska',
    logLabel: 'Status & verification log',
  },
  sv: {
    title: 'ROBDUX PS4 Installer',
    subtitle: 'Nativt Android-projekt (Kotlin & Jetpack Compose) + lokal APK-inspektör',
    host: 'PS4 IP-adress',
    ftpPort: 'FTP-port',
    apk: 'Officiell Roblox x86-64 APK',
    pkg: 'Robdux Runtime-PKG (valfri)',
    bridge: 'ABI-brygga v6 .bin (valfri)',
    settings: 'client-settings.json (valfri)',
    flags: 'native-flag-names.txt (valfri)',
    browse: 'Bläddra...',
    checkPorts: 'Kontrollera PS4-portar',
    inspectApk: 'Inspektera APK',
    testFlags: 'Testa FastFlags',
    btnProvision: '1. Installera Roblox APK -> PS4 /data',
    btnPkg: '2. Ladda upp Runtime-PKG -> /data/pkg',
    btnBridge: '3. Ladda ABI-brygga (v6) -> BinLoader',
    btnAll: 'Kör allt (APK + PKG + Brygga)',
    langBtn: 'English',
    logLabel: 'Status & verifieringslogg',
  },
} as const;
