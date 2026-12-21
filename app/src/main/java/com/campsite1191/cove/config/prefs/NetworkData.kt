package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.common.DataSaverBase

/**
 * The proxy the app's network stacks use.
 */
enum class ProxyType {
    HTTP,
    SOCKS5
}

/**
 * The proxy settings: the switch, what the proxy is and where.
 *
 * @property isEnabled the proxy's switch: off means a direct connection, whatever the other values are
 * @property host its server, empty when not set
 * @property port its port, 0 when not set
 * @property username its login, empty when it asks for none
 * @property password its password, empty when it has none
 */
data class ProxyConfig(
    val isEnabled: Boolean = false,
    val type: ProxyType = ProxyType.HTTP,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = ""
) {
    /**
     * Whether it can be used: on, with a server and a port
     */
    val isUsable: Boolean
        get() = isEnabled && host.isNotBlank() && port in 1..65535

    /**
     * Whether it asks for a login
     */
    val hasCredentials: Boolean
        get() = username.isNotEmpty()

    companion object {
        @JvmField
        val NONE = ProxyConfig()
    }
}

class NetworkData private constructor(context: Context) : DataSaverBase(context, true) {
    fun isConscryptEnabled(): Boolean = getBoolean(KEY_CONSCRYPT_ENABLED, false)

    fun setConscryptEnabled(enable: Boolean) {
        setBoolean(KEY_CONSCRYPT_ENABLED, enable)
    }

    /**
     * The proxy settings as saved (see [ProxyConfig]).
     */
    fun getProxyConfig(): ProxyConfig = ProxyConfig(
        isEnabled = getBoolean(KEY_PROXY_ENABLED, false),
        type = proxyTypeOf(getInt(KEY_PROXY_TYPE, 0)),
        host = getString(KEY_PROXY_HOST, "") ?: "",
        port = getInt(KEY_PROXY_PORT, 0),
        username = getString(KEY_PROXY_USERNAME, "") ?: "",
        password = getString(KEY_PROXY_PASSWORD, "") ?: ""
    )

    /**
     * Saves the proxy settings: the proxy in use is told of the change (see ProxySettings).
     */
    fun setProxyConfig(config: ProxyConfig) {
        setBoolean(KEY_PROXY_ENABLED, config.isEnabled)
        setInt(KEY_PROXY_TYPE, config.type.ordinal)
        setString(KEY_PROXY_HOST, config.host)
        setInt(KEY_PROXY_PORT, config.port)
        setString(KEY_PROXY_USERNAME, config.username)
        setString(KEY_PROXY_PASSWORD, config.password)
    }

    /**
     * A type saved by an older or unknown build is HTTP
     */
    private fun proxyTypeOf(index: Int): ProxyType =
        ProxyType.values().getOrElse(index) { ProxyType.HTTP }

    companion object {
        // The values are saved in order, by index: a key is never reused for another setting
        private const val KEY_CONSCRYPT_ENABLED = 0
        private const val KEY_PROXY_ENABLED = 1
        private const val KEY_PROXY_TYPE = 2
        private const val KEY_PROXY_HOST = 3
        private const val KEY_PROXY_PORT = 4
        private const val KEY_PROXY_USERNAME = 5
        private const val KEY_PROXY_PASSWORD = 6

        private var instance: NetworkData? = null

        @JvmStatic
        fun instance(context: Context?): NetworkData =
            instance ?: NetworkData(checkNotNull(context)).also { instance = it }
    }
}
