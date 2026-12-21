package com.campsite1191.cove.util.proxy

import com.campsite1191.cove.config.prefs.ProxyConfig
import com.campsite1191.cove.config.prefs.ProxyType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whether the app's proxy can be used, as the settings have it
 */
class ProxyConfigTest {
    @Test
    fun offIsNotUsable() {
        assertFalse(ProxyConfig.NONE.isUsable)
    }

    @Test
    fun onWithServerAndPortIsUsable() {
        assertTrue(ProxyConfig(isEnabled = true, host = "192.168.1.10", port = 8080).isUsable)
    }

    @Test
    fun noServerIsNotUsable() {
        assertFalse(ProxyConfig(isEnabled = true, host = " ", port = 8080).isUsable)
    }

    @Test
    fun badPortIsNotUsable() {
        assertFalse(ProxyConfig(isEnabled = true, host = "proxy", port = 0).isUsable)
        assertFalse(ProxyConfig(isEnabled = true, host = "proxy", port = 65536).isUsable)
    }

    @Test
    fun credentialsAreTheLogin() {
        assertFalse(ProxyConfig(isEnabled = true, host = "proxy", port = 1080, type = ProxyType.SOCKS5).hasCredentials)
        assertTrue(ProxyConfig(isEnabled = true, host = "proxy", port = 1080, username = "user").hasCredentials)
    }
}
