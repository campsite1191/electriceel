package com.liskovsoft.appupdatechecker2.other.downloadmanager

import android.util.Log
import org.xbill.DNS.ARecord
import org.xbill.DNS.Lookup
import org.xbill.DNS.Resolver
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.TextParseException
import org.xbill.DNS.Type

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketException
import java.net.UnknownHostException

/**
 * Try to resolve address with Google's dns below
 * <pre>
 * IPv4:
 * 8.8.8.8
 * 8.8.4.4
 * </pre>
 * <pre>
 * IPv6:
 * 2001:4860:4860::8888
 * 2001:4860:4860::8844
 * </pre>
 */
open class GoogleResolver {
    private val resolver: Resolver

    init {
        val dns = findProperServer()
        resolver = createResolver(dns)
        resolver.setTimeout(RESOLVE_TIMEOUT_S)
    }

    private fun createResolver(dns: String): Resolver {
        try {
            return SimpleResolver(dns)
        } catch (ex: UnknownHostException) {
            Log.e(TAG, ex.message, ex)
            throw IllegalStateException(ex)
        }
    }

    open fun resolve(host: String?): List<InetAddress> {
        val hostIPs = ArrayList<InetAddress>()
        try {
            val lookup = Lookup(host, Type.A)
            lookup.setResolver(resolver)
            val records = lookup.run() ?: return hostIPs
            for (record in records) {
                hostIPs.add((record as ARecord).address)
            }
        } catch (ex: TextParseException) {
            Log.e(TAG, ex.message, ex)
            throw IllegalStateException(ex)
        }
        return hostIPs
    }

    private fun findProperServer(): String {
        return if (testIPv4()) GOOGLE_DNS_IPV4 else GOOGLE_DNS_IPV6
    }

    private fun testIPv4(): Boolean {
        try {
            val networks = NetworkInterface.getNetworkInterfaces()!!
            while (networks.hasMoreElements()) {
                val network = networks.nextElement()
                for (address in network.interfaceAddresses) {
                    if (address.address is Inet4Address) {
                        // found IPv4 address
                        // do any other validation of address you may need here
                        return true
                    }
                }
            }
            return false
        } catch (e: SocketException) {
            e.printStackTrace()
            throw IllegalStateException(e)
        }
    }

    companion object {
        private const val TAG = "GoogleResolver"
        private const val GOOGLE_DNS_IPV4 = "8.8.8.8"
        private const val GOOGLE_DNS_IPV6 = "2001:4860:4860::8888"
        private const val RESOLVE_TIMEOUT_S = 5
    }
}
