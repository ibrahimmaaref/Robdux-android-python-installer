package com.robdux.ps4installer.data

import com.robdux.ps4installer.RobduxConstants
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ClientSettingsFetcher {

    fun validateSettingsJson(data: ByteArray): Boolean {
        val text = String(data, Charsets.UTF_8)
        val parsed = JSONObject(text)
        return parsed.optJSONObject("applicationSettings") != null
    }

    /**
     * Exact native port of fetch_client_settings() from robdux_ps4_installer.py.
     */
    fun fetchClientSettings(
        overrideBytes: ByteArray?,
        log: (LogLevel, String) -> Unit
    ): ByteArray {
        if (overrideBytes != null) {
            val valid = try {
                validateSettingsJson(overrideBytes)
            } catch (_: Exception) {
                false
            }
            if (!valid) {
                throw IllegalArgumentException(
                    "Invalid client-settings.json: missing applicationSettings dict"
                )
            }
            log(LogLevel.INFO, "Using local client-settings.json (${overrideBytes.size} bytes)")
            return overrideBytes
        }

        try {
            log(LogLevel.INFO, "Fetching live public AndroidApp FastFlags from Roblox CDN...")
            val conn = (URL(RobduxConstants.SETTINGS_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = RobduxConstants.SETTINGS_TIMEOUT_MS
                readTimeout = RobduxConstants.SETTINGS_TIMEOUT_MS
                setRequestProperty("User-Agent", RobduxConstants.SETTINGS_USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            try {
                val status = conn.responseCode
                if (status !in 200..299) {
                    throw IllegalStateException("HTTP $status")
                }
                val data = conn.inputStream.use { it.readBytes() }
                if (validateSettingsJson(data)) {
                    log(LogLevel.SUCCESS, "Fetched live client-settings.json (${data.size} bytes)")
                    return data
                } else {
                    log(
                        LogLevel.WARN,
                        "Warning: live response missing applicationSettings; using minimal fallback."
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (exc: Exception) {
            log(
                LogLevel.WARN,
                "Warning: could not fetch live FastFlags (${exc.message ?: exc::class.java.simpleName}); using minimal fallback."
            )
        }
        return RobduxConstants.FALLBACK_SETTINGS_JSON.toByteArray(Charsets.UTF_8)
    }
}
