package com.liskovsoft.sharedutils.prefs

import android.annotation.SuppressLint
import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList

class GlobalPreferences private constructor(context: Context?) :
    SharedPreferencesBase(context, SHARED_PREFERENCES_NAME) {
    var recommendedPlaylistType: String?
        get() = getString(RECOMMENDED_PLAYLIST_TYPE, PLAYLIST_TYPE_RECOMMENDATIONS)
        set(type) {
            putString(RECOMMENDED_PLAYLIST_TYPE, type)
        }

    //public String getMediaServiceAccountData() {
    //    return getString(MEDIA_SERVICE_ACCOUNT_DATA, null);
    //}
    //
    //public void setMediaServiceAccountData(String data) {
    //    putString(MEDIA_SERVICE_ACCOUNT_DATA, data);
    //}

    fun getMediaServiceAccountData(): String? {
        return getData(MEDIA_SERVICE_ACCOUNT_DATA)
    }

    fun setMediaServiceAccountData(data: String?) {
        setData(MEDIA_SERVICE_ACCOUNT_DATA, data)
    }

    //public String getOAuth2AccountData() {
    //    return getString(OAUTH2_ACCOUNT_DATA, null);
    //}
    //
    //public void setOAuth2AccountData(String data) {
    //    putString(OAUTH2_ACCOUNT_DATA, data);
    //}

    fun getOAuth2AccountData(): String? {
        return getData(OAUTH2_ACCOUNT_DATA)
    }

    fun setOAuth2AccountData(data: String?) {
        setData(OAUTH2_ACCOUNT_DATA, data)
    }

    //public String getMediaServiceData() {
    //    return getString(MEDIA_SERVICE_DATA, null);
    //}
    //
    //public void setMediaServiceData(String data) {
    //    putString(MEDIA_SERVICE_DATA, data);
    //}

    fun getMediaServiceData(): String? {
        return getData(MEDIA_SERVICE_DATA)
    }

    fun setMediaServiceData(data: String?) {
        setData(MEDIA_SERVICE_DATA, data)
    }

    fun getPreferredLanguage(): String? {
        return getString(PREFERRED_LANGUAGE_DATA, null)
    }

    fun setPreferredLanguage(langData: String?) {
        putString(PREFERRED_LANGUAGE_DATA, langData)
    }

    fun getPreferredCountry(): String? {
        return getString(PREFERRED_COUNTRY_DATA, null)
    }

    fun setPreferredCountry(countryData: String?) {
        putString(PREFERRED_COUNTRY_DATA, countryData)
    }

    fun isChannelsServiceEnabled(): Boolean {
        return getBoolean(ENABLE_CHANNELS_SERVICE, true)
    }

    fun setChannelsServiceEnabled(enable: Boolean) {
        putBoolean(ENABLE_CHANNELS_SERVICE, enable)
    }

    fun getPreferredDnsType(): Int {
        return getInt(PREFERRED_DNS_TYPE, DNS_TYPE_SYSTEM)
    }

    fun setPreferredDnsType(dnsType: Int) {
        putInt(PREFERRED_DNS_TYPE, dnsType)
    }

    /**
     * How the public DNS servers are asked (see DNS_PROTOCOL_*). The system's DNS has its own (e.g. Android's Private DNS).
     */
    fun getPreferredDnsProtocol(): Int {
        return getInt(PREFERRED_DNS_PROTOCOL, DNS_PROTOCOL_PLAIN)
    }

    fun setPreferredDnsProtocol(protocol: Int) {
        putInt(PREFERRED_DNS_PROTOCOL, protocol)
    }

    /**
     * The first of the custom DNS servers asked over UDP: an IPv4 address, null when not set
     */
    fun getCustomDnsPrimary(): String? {
        return getString(CUSTOM_DNS_PRIMARY, null)
    }

    fun setCustomDnsPrimary(address: String?) {
        putString(CUSTOM_DNS_PRIMARY, address)
    }

    /**
     * The custom DNS server asked when the primary doesn't answer: an IPv4 address, null when not set
     */
    fun getCustomDnsSecondary(): String? {
        return getString(CUSTOM_DNS_SECONDARY, null)
    }

    fun setCustomDnsSecondary(address: String?) {
        putString(CUSTOM_DNS_SECONDARY, address)
    }

    /**
     * The custom DNS-over-HTTPS server, e.g. https://dns.example/dns-query, null when not set
     */
    fun getCustomDohUrl(): String? {
        return getString(CUSTOM_DOH_URL, null)
    }

    fun setCustomDohUrl(url: String?) {
        putString(CUSTOM_DOH_URL, url)
    }

    /**
     * The player's error fixing may switch the DNS to Google's when its lookups fail, whatever DNS is chosen
     */
    fun isDnsFixEnabled(): Boolean {
        return getBoolean(DNS_FIX_ENABLED, false)
    }

    fun setDnsFixEnabled(enable: Boolean) {
        putBoolean(DNS_FIX_ENABLED, enable)
    }

    /**
     * IPv6 is tested once an app run, and left out till the app restarts when it doesn't connect (see Ipv6CheckDns).
     * Read at each lookup, so a switch applies without a restart.
     */
    var isIpv6TestEnabled: Boolean
        get() = getBoolean(IPV6_TEST_ENABLED, false)
        set(enable) {
            putBoolean(IPV6_TEST_ENABLED, enable)
        }

    fun isContentBlockAltServerEnabled(): Boolean {
        return getBoolean(CONTENT_BLOCK_ALT_SERVER, false)
    }

    fun setContentBlockAltServerEnabled(enable: Boolean) {
        putBoolean(CONTENT_BLOCK_ALT_SERVER, enable)
    }

    fun is24HourLocaleEnabled(): Boolean {
        return getBoolean(IS_24_HOUR_LOCALE_ENABLED, true)
    }

    fun set24HourLocaleEnabled(enable: Boolean) {
        putBoolean(IS_24_HOUR_LOCALE_ENABLED, enable)
    }

    override fun getPrefsDir(): String {
        return PREFS_DIR
    }

    companion object {
        private const val PREFS_DIR = "global_prefs"
        const val DNS_TYPE_SYSTEM = 0
        const val DNS_TYPE_IPV4 = 1
        const val DNS_TYPE_GOOGLE = 2
        const val DNS_TYPE_CLOUDFLARE = 3
        const val DNS_TYPE_QUAD9 = 4
        const val DNS_TYPE_ADGUARD = 5
        /**
         * The servers set in the settings (see getCustomDnsPrimary, getCustomDnsSecondary, getCustomDohUrl)
         */
        const val DNS_TYPE_CUSTOM = 6
        /**
         * Unencrypted, over UDP
         */
        const val DNS_PROTOCOL_PLAIN = 0
        /**
         * DNS-over-HTTPS (RFC 8484)
         */
        const val DNS_PROTOCOL_DOH = 1
        const val PLAYLIST_TYPE_RECOMMENDATIONS = "playlist_type_recommendations"
        const val PLAYLIST_TYPE_SUBSCRIPTIONS = "playlist_type_subscriptions"
        const val PLAYLIST_TYPE_HISTORY = "playlist_type_history"
        @field:SuppressLint("StaticFieldLeak")
        @JvmField
        var sInstance: GlobalPreferences? = null
        private val SHARED_PREFERENCES_NAME = GlobalPreferences::class.java.name
        private const val MEDIA_SERVICE_ACCOUNT_DATA = "media_service_account_data"
        private const val OAUTH2_ACCOUNT_DATA = "oauth2_account_data"
        private const val MEDIA_SERVICE_DATA = "media_service_data"
        private const val RECOMMENDED_PLAYLIST_TYPE = "recommended_playlist_type"
        private const val PREFERRED_LANGUAGE_DATA = "preferred_language_data"
        private const val PREFERRED_COUNTRY_DATA = "preferred_country_data"
        private const val ENABLE_CHANNELS_SERVICE = "enable_channels_service"
        private const val PREFERRED_DNS_TYPE = "preferred_dns_type"
        private const val PREFERRED_DNS_PROTOCOL = "preferred_dns_protocol"
        private const val CUSTOM_DNS_PRIMARY = "custom_dns_primary"
        private const val CUSTOM_DNS_SECONDARY = "custom_dns_secondary"
        private const val CUSTOM_DOH_URL = "custom_doh_url"
        private const val DNS_FIX_ENABLED = "dns_fix_enabled"
        private const val IPV6_TEST_ENABLED = "ipv6_test_enabled"
        private const val CONTENT_BLOCK_ALT_SERVER = "content_block_alt_server"
        private const val IS_24_HOUR_LOCALE_ENABLED = "is_24_hour_locale_enabled"
        private val sCallbacks: MutableList<Runnable?> = CopyOnWriteArrayList() // fix ConcurrentModificationException

        @JvmStatic
        fun instance(context: Context?): GlobalPreferences {
            var result = sInstance
            if (result == null) {
                result = GlobalPreferences(context!!.getApplicationContext())
                sInstance = result

                for (callback in sCallbacks) {
                    Thread(callback).start() // fix network on main thread exception
                }

                // make callbacks garbage collected
                sCallbacks.clear()
            }

            return result
        }

        @JvmStatic
        fun setOnInit(callback: Runnable?) {
            // Fix lost account after reboot bug
            if (sInstance == null) {
                sCallbacks.add(callback)
            } else {
                Thread(callback).start() // fix network on main thread exception
            }
        }

        @JvmStatic
        fun isInitialized(): Boolean {
            return sInstance?.context != null
        }

        @JvmStatic
        fun context(): Context? {
            return sInstance?.context
        }
    }
}
