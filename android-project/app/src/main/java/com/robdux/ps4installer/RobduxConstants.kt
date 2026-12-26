package com.robdux.ps4installer

object RobduxConstants {
    const val DEFAULT_PS4_IP = "192.168.1.155"
    const val DEFAULT_FTP_PORT = 2121
    const val DEFAULT_BINLOADER_PORT = 9090
    const val DEFAULT_DEBUG_PORT = 744

    const val SETTINGS_URL =
        "https://clientsettingscdn.roblox.com/v2/settings/application/AndroidApp"
    const val SETTINGS_USER_AGENT = "RobduxPS4-Installer/1.0"
    const val SETTINGS_TIMEOUT_MS = 15_000
    const val FALLBACK_SETTINGS_JSON = "{\"applicationSettings\":{}}\n"

    const val FTP_TIMEOUT_MS = 30_000
    const val PORT_CHECK_TIMEOUT_MS = 1_000
    const val BINLOADER_CONNECT_TIMEOUT_MS = 10_000
    const val BRIDGE_POLL_DEADLINE_MS = 20_000L
    const val BRIDGE_POLL_INTERVAL_MS = 250L

    const val TRANSFER_BLOCK_SIZE = 262_144 // 256 KiB, matches Python blocksize=262144

    const val REQUIRED_LIB_PATH = "lib/x86_64/libroblox.so"
    const val REQUIRED_CACERT_PATH = "assets/ssl/cacert.pem"
    const val REQUIRED_CONTENT_PREFIX = "assets/content/"
    const val ASSETS_PREFIX = "assets/"

    const val BUNDLED_FLAG_NAMES_ASSET = "native-flag-names.txt"

    /** Exact files checked with st_size > 0 by ports/orbis/runtime/client_bundle.h */
    val REQUIRED_BUNDLE_FILES = listOf(
        "libroblox.so",
        "assets.apk",
        "client-settings.json",
        "native-flag-names.txt",
        "client-cordial-identity-diagnostic",
        "assets/ssl/cacert.pem"
    )

    const val CLIENTS_ROOT = "/data/robdux/clients"
    const val ACTIVE_CLIENT_FILE = "/data/robdux-active-client"
    const val PKG_DIR = "/data/pkg"
    const val PKG_PREFIX = "000"

    /**
     * Byte-exact regex matching Python:
     * ENGINE_VERSION_RE = re.compile(rb"\x00(2\.\d{3,4}\.0\.\d{3,5})\x00")
     * Evaluated over ISO-8859-1 strings so every byte 0x00..0xFF maps 1:1.
     */
    val ENGINE_VERSION_REGEX = Regex("\\u0000(2\\.\\d{3,4}\\.0\\.\\d{3,5})\\u0000")

    const val BRIDGE_TIMEOUT_ERROR =
        "Payload sent to BinLoader (9090), but port 744 did not open. " +
            "Ensure GoldHEN (not nexHEN) is running on a supported firmware (5.05–14.05) with BinLoader ON."
}
