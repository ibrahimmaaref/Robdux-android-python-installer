# ROBDUX PS4 Installer (Native Android — Kotlin & Jetpack Compose)

Complete native Android port of `robdux_ps4_installer.py`. Zero Python, zero Termux, zero local web server required.

## Exact Parity with `robdux_ps4_installer.py`

| Feature | Python Source | Kotlin Native Implementation |
| --- | --- | --- |
| Default PS4 IP | `192.168.1.100` (GUI) | `192.168.1.155` (configurable & persisted) |
| Ports | FTP `2121`, BinLoader `9090`, Debug `744` | Exact same constants in `RobduxConstants.kt` |
| APK Validation | `lib/x86_64/libroblox.so`, `assets/ssl/cacert.pem`, `assets/content/` | `ApkInspector.kt` (streaming, low-memory) |
| Engine Version Regex | `\x00(2\.\d{3,4}\.0\.\d{3,5})\x00` (most frequent match) | `ApkInspector.kt` with chunk-overlap streaming scanner |
| Client Token | `roblox-{engine_version.replace('.', '_')}` | Exact same formula |
| FastFlags Endpoint | `https://clientsettingscdn.roblox.com/v2/settings/application/AndroidApp` | `ClientSettingsFetcher.kt` (`User-Agent: RobduxPS4-Installer/1.0`, 15s timeout, fallback `{"applicationSettings":{}}\n`) |
| Bundle Path | `/data/robdux/clients/<token>` | Exact same POSIX layout |
| Assets Upload | `assets.apk` (SHA-256 readback verified), `libroblox.so`, `assets/...` (path traversal guard, skip matching `SIZE`, progress every 100 files) | `Ps4InstallerEngine.kt` + pure Kotlin `FtpClient.kt` (256 KiB buffer) |
| Metadata Files | `client-settings.json`, `native-flag-names.txt`, `client-cordial-identity-diagnostic` (`<ver> 8192 android\n`) | Exact same filenames and contents |
| Bundle Activation | `/data/robdux-active-client` written **last** | Exact same ordering |
| Runtime PKG Upload | `/data/pkg/000<filename>` with full FTP readback SHA-256 verification | `Ps4InstallerEngine.uploadRuntimePkg()` |
| ABI Bridge Loader | Skip if port `744` open, send raw `.bin` to port `9090`, shutdown output, poll `744` every 250 ms for 15 s | `Ps4InstallerEngine.loadAbiBridge()` |
| Languages | English (`en`) & Svenska (`sv`) | `Strings.kt` with live toggle |

## Building the Installable APK

### Option 1: Android Studio (Recommended)
1. Extract this project folder and open it in **Android Studio Ladybug (2024.2+)** or newer.
2. Wait for Gradle Sync to finish (it will automatically install/configure Gradle 8.10.2 & SDK 35).
3. Connect an Android device (Android 8.0 / API 26+) or start an emulator.
4. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. Output APK: `app/build/outputs/apk/debug/app-debug.apk`.

### Option 2: Command Line (requires JDK 17, Android SDK 35, Gradle 8.10.2)
```bash
gradle testDebugUnitTest
gradle assembleDebug
```
Install via ADB:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Option 3: GitHub Actions (No Local Android Studio Required)
Push this folder to a GitHub repository. The included `.github/workflows/build-apk.yml` automatically runs unit tests and produces a downloadable `ROBDUX-PS4-Installer-debug-apk` artifact under the **Actions** tab.
