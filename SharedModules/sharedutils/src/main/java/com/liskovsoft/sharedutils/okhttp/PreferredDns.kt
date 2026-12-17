package com.liskovsoft.sharedutils.okhttp

import com.liskovsoft.sharedutils.okhttp.OkHttpDNSSelector.IPvMode
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import okhttp3.Dns
import org.xbill.DNS.Resolver
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.ArrayList
import java.util.Arrays
import java.util.Collections
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * The DNS chosen in the settings (see GlobalPreferences.getPreferredDnsType, getPreferredDnsProtocol), read at each lookup: a switch
 * applies to the next connection, without a restart. A client keeps the Dns it was built with, and OkHttpManager's client is built
 * once a run (the player's are copies of it), so a DNS picked at build time stays till the app restarts.<br></br>
 * Public for its servers' addresses (see getAddresses, isIpv6Working): built by OkHttpCommons only.
 */
class PreferredDns internal constructor() : Dns {
    /**
     * Each provider's servers: two IPv4 then two IPv6 ones, asked over UDP in this order (an IPv6-only network has no route to the
     * IPv4 ones: they fail at once), and its DNS-over-HTTPS URL, its host at the same addresses
     */
    @Volatile
    private var mIpv4Dns: Dns? = null

    /**
     * By the servers asked and how (see getKey): each keeps its answers (see PublicDnsResolver), so the error fixing's switch to
     * Google's and back doesn't ask again
     */
    private val mPublicDns: ConcurrentHashMap<String, Dns> = ConcurrentHashMap()

    private class Provider(@JvmField val dohUrl: String?, vararg addresses: String) {
        @JvmField
        val addresses: List<String> = Collections.unmodifiableList(Arrays.asList(*addresses))
    }

    @Throws(UnknownHostException::class)
    override fun lookup(hostname: String): List<InetAddress> {
        return current().lookup(hostname)
    }

    /**
     * The one the settings name now
     */
    fun current(): Dns {
        val prefs: GlobalPreferences? = GlobalPreferences.sInstance
        val type = if (prefs != null) prefs.getPreferredDnsType() else GlobalPreferences.DNS_TYPE_SYSTEM

        if (type == GlobalPreferences.DNS_TYPE_IPV4) {
            // Not a filter of the system's (IPv4 only): it caused hangs and crashes (especially on Android 8 devices or Dune HD)
            val currentIpv4 = mIpv4Dns
            if (currentIpv4 != null) {
                return currentIpv4
            }
            val created = OkHttpDNSSelector(IPvMode.IPV4_FIRST)
            mIpv4Dns = created
            return created
        }

        val isDoh = prefs != null && prefs.getPreferredDnsProtocol() == GlobalPreferences.DNS_PROTOCOL_DOH
        val provider = if (prefs != null) getProvider(prefs, type, isDoh) else null

        if (provider == null) {
            return Dns.SYSTEM
        }

        val key = getKey(provider, isDoh)
        val cached = mPublicDns[key]
        if (cached != null) {
            return cached
        }

        val created: Dns? = if (isDoh) PublicDnsResolver.doh(provider.dohUrl ?: "", provider.addresses) else PublicDnsResolver.plain(provider.addresses)

        if (created == null) {
            // The custom server isn't set for this protocol (or isn't valid)
            return Dns.SYSTEM
        }

        val existing = mPublicDns.putIfAbsent(key, created)
        return existing ?: created
    }

    companion object {
        private val GOOGLE = Provider("https://dns.google/dns-query",
            "8.8.8.8", "8.8.4.4", "2001:4860:4860::8888", "2001:4860:4860::8844")
        private val CLOUDFLARE = Provider("https://cloudflare-dns.com/dns-query",
            "1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001")
        private val QUAD9 = Provider("https://dns.quad9.net/dns-query",
            "9.9.9.9", "149.112.112.112", "2620:fe::fe", "2620:fe::9")
        // The non-filtering servers: the default ones block ads, a part of the app's requests among them
        private val ADGUARD = Provider("https://unfiltered.adguard-dns.com/dns-query",
            "94.140.14.140", "94.140.14.141", "2a10:50c0::1:ff", "2a10:50c0::2:ff")

        /**
         * The servers the settings name now, as current() asks them, by their address or DNS-over-HTTPS URL, in the order asked: none
         * for the system's DNS (System, System IPv4-first, the custom server not set). New ones: no answer of the lookups' is kept in them.
         */
        @JvmStatic
        fun getServers(prefs: GlobalPreferences?): Map<String, Resolver> {
            val type = if (prefs != null) prefs.getPreferredDnsType() else GlobalPreferences.DNS_TYPE_SYSTEM
            val isDoh = prefs != null && prefs.getPreferredDnsProtocol() == GlobalPreferences.DNS_PROTOCOL_DOH
            val provider = if (prefs != null && type != GlobalPreferences.DNS_TYPE_IPV4) getProvider(prefs, type, isDoh) else null
            val result = LinkedHashMap<String, Resolver>()

            if (provider == null) {
                return result
            }

            if (!isDoh) {
                return PublicDnsResolver.plainServers(provider.addresses)
            }

            val dohUrl = provider.dohUrl
            val server = PublicDnsResolver.dohServer(dohUrl ?: "", provider.addresses)

            if (server != null && dohUrl != null) {
                result[dohUrl.trim()] = server
            }

            return result
        }

        /**
         * A public DNS's servers (see GlobalPreferences.DNS_TYPE_*) in the order they're asked over UDP: its IPv4 ones, then its IPv6 ones
         * (when asked for). Over HTTPS, where its host is. None for the system's DNS, nor for the custom one (see
         * GlobalPreferences.getCustomDnsPrimary).
         *
         * @param withIpv6 its IPv6 ones too, e.g. while IPv6 works (see isIpv6Working)
         */
        @JvmStatic
        fun getAddresses(dnsType: Int, withIpv6: Boolean): List<String> {
            val provider = getPublicProvider(dnsType)
            val result = ArrayList<String>()

            if (provider != null) {
                for (address in provider.addresses) {
                    if (withIpv6 || PublicDnsResolver.isIpv4Address(address)) {
                        result.add(address)
                    }
                }
            }

            return result
        }

        /**
         * A public DNS's DNS-over-HTTPS URL (see GlobalPreferences.DNS_TYPE_*): null for the system's DNS, and for the custom one (see
         * GlobalPreferences.getCustomDohUrl)
         */
        @JvmStatic
        fun getDohUrl(dnsType: Int): String? {
            val provider = getPublicProvider(dnsType)
            return provider?.dohUrl
        }

        /**
         * Whether IPv6 connects, as the app's lookups found it (see Ipv6CheckDns): null till they tested it, and while the test is off
         */
        @JvmStatic
        fun isIpv6Working(): Boolean? {
            return Ipv6CheckDns.getIpv6Working()
        }

        /**
         * Its servers, null for the system's DNS (e.g. the type of a newer version)
         */
        @JvmStatic
        private fun getProvider(prefs: GlobalPreferences, type: Int, isDoh: Boolean): Provider? {
            return if (type == GlobalPreferences.DNS_TYPE_CUSTOM) getCustomProvider(prefs, isDoh) else getPublicProvider(type)
        }

        @JvmStatic
        private fun getPublicProvider(type: Int): Provider? {
            return if (type == GlobalPreferences.DNS_TYPE_GOOGLE) {
                // May help with 'java.net.ProtocolException: Too many follow-up requests: 21'
                GOOGLE
            } else if (type == GlobalPreferences.DNS_TYPE_CLOUDFLARE) {
                CLOUDFLARE
            } else if (type == GlobalPreferences.DNS_TYPE_QUAD9) {
                QUAD9
            } else if (type == GlobalPreferences.DNS_TYPE_ADGUARD) {
                ADGUARD
            } else {
                null
            }
        }

        /**
         * The servers of the protocol: IPv4 addresses only for plain DNS. A DNS-over-HTTPS server's host is looked up with the system's
         * DNS (no address is given for it).
         */
        @JvmStatic
        private fun getCustomProvider(prefs: GlobalPreferences, isDoh: Boolean): Provider {
            if (isDoh) {
                val dohUrl = prefs.getCustomDohUrl()
                return Provider(dohUrl?.trim())
            }

            val addresses = ArrayList<String>()

            for (address in arrayOf(prefs.getCustomDnsPrimary(), prefs.getCustomDnsSecondary())) {
                if (address != null && PublicDnsResolver.isIpv4Address(address)) {
                    addresses.add(address.trim())
                }
            }

            return Provider(null, *addresses.toTypedArray())
        }

        @JvmStatic
        private fun getKey(provider: Provider, isDoh: Boolean): String {
            return if (isDoh) "doh " + provider.dohUrl else "plain " + provider.addresses
        }
    }
}
