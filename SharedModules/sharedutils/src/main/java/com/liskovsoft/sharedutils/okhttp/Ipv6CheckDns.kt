package com.liskovsoft.sharedutils.okhttp

import android.util.Log
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import okhttp3.Dns
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.UnknownHostException

/**
 * Tests IPv6 once an app run, with the first lookup that has IPv6 addresses: a connect to the first of them.
 * When it doesn't connect, the lookups give IPv4 only till the app restarts.<br></br>
 * The setting is read at each lookup (see GlobalPreferences.isIpv6TestEnabled), so switching it applies without a restart.<br></br>
 * An IPv6 address that goes nowhere (e.g. the Android emulator's, a broken router's) costs a connect timeout per address otherwise,
 * and OkHttp tries the IPv6 ones first once the IPv4 ones of a host are postponed: a call cancelled on a new connection marks its route failed.
 */
class Ipv6CheckDns(delegate: Dns) : Dns {
    private val mDelegate: Dns = delegate

    @Throws(UnknownHostException::class)
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = mDelegate.lookup(hostname)

        if (!isEnabled()) {
            return addresses
        }

        var ipv6Address: InetAddress? = null
        val ipv4Addresses = ArrayList<InetAddress>()

        for (address in addresses) {
            if (address is Inet4Address) {
                ipv4Addresses.add(address)
            } else if (ipv6Address == null && address is Inet6Address) {
                ipv6Address = address
            }
        }

        val ipv6 = ipv6Address
        // Nothing to test, or nothing else to try
        if (ipv6 == null || ipv4Addresses.isEmpty() || isIpv6Working(ipv6)) {
            return addresses
        }

        return ipv4Addresses
    }

    companion object {
        private const val TAG = "Ipv6CheckDns"
        private const val TEST_TIMEOUT_MS = 1_500
        private const val TEST_PORT = 443
        private val sLock = Any()

        // Null till tested
        @Volatile
        private var sIsIpv6Working: Boolean? = null

        /**
         * The test is on and IPv6 didn't connect: the lookups give IPv4 only
         */
        @JvmStatic
        fun isIpv6Disabled(): Boolean {
            return java.lang.Boolean.FALSE == sIsIpv6Working && isEnabled()
        }

        /**
         * What the test found: null till it ran, and while it's off (the lookups give IPv6 then)
         */
        @JvmStatic
        fun getIpv6Working(): Boolean? {
            return if (isEnabled()) sIsIpv6Working else null
        }

        private fun isEnabled(): Boolean {
            val prefs = GlobalPreferences.sInstance

            return prefs != null && prefs.isIpv6TestEnabled
        }

        private fun isIpv6Working(address: InetAddress): Boolean {
            val isWorking = sIsIpv6Working

            if (isWorking != null) {
                return isWorking
            }

            // The other lookups wait for the test, rather than try IPv6 meanwhile
            synchronized(sLock) {
                if (sIsIpv6Working == null) {
                    sIsIpv6Working = canConnect(address)
                    Log.d(TAG, if (sIsIpv6Working == true) "IPv6 works" else "IPv6 doesn't connect: IPv4 only till the app restarts")
                }

                return sIsIpv6Working!!
            }
        }

        private fun canConnect(address: InetAddress): Boolean {
            val socket = Socket()

            try {
                socket.connect(InetSocketAddress(address, TEST_PORT), TEST_TIMEOUT_MS)
                return true
            } catch (e: IOException) {
                return false
            } finally {
                try {
                    socket.close()
                } catch (e: IOException) {
                    // Nothing to do
                }
            }
        }
    }
}
