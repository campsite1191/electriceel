package com.liskovsoft.sharedutils.okhttp

import androidx.annotation.VisibleForTesting
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.xbill.DNS.EDNSOption
import org.xbill.DNS.Message
import org.xbill.DNS.Resolver
import org.xbill.DNS.TSIG
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.time.Duration
import java.util.ArrayList
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/**
 * DNS-over-HTTPS (RFC 8484) for dnsjava's lookups: the query's DNS message POSTed with OkHttp. The answer's records keep their TTL,
 * which PublicDnsResolver caches by (OkHttp's DnsOverHttps gives addresses only).<br></br>
 * Its own client, not the app's: that one trusts any certificate up to Android 7.0 (see OkHttpCommons.configureToIgnoreCertificate),
 * and its DNS is the one this resolver serves.
 */
class OkHttpDohResolver : Resolver {
    private val mClient: OkHttpClient
    private val mUrl: HttpUrl

    @Volatile
    private var mTimeoutMs = DEFAULT_TIMEOUT_MS

    /**
     * @param bootstrapAddresses where the server's host is, so it isn't looked up with the system's DNS. None: it is.
     */
    constructor(url: HttpUrl, bootstrapAddresses: List<InetAddress>) {
        mUrl = url
        mClient = getBaseClient().newBuilder()
            .dns(BootstrapDns(url.host, bootstrapAddresses))
            .build()
    }

    @VisibleForTesting
    constructor(url: HttpUrl, client: OkHttpClient) {
        mUrl = url
        mClient = client
    }

    @Throws(IOException::class)
    override fun send(query: Message): Message {
        val request = Request.Builder()
            .url(mUrl)
            .header("Accept", DNS_MESSAGE.toString())
            .post(query.toWire().toRequestBody(DNS_MESSAGE))
            .build()
        val call = mClient.newCall(request)
        call.timeout().timeout(mTimeoutMs, TimeUnit.MILLISECONDS)

        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("DNS-over-HTTPS server answered HTTP " + response.code)
            }

            val body = response.body ?: throw IOException("DNS-over-HTTPS server answered without a body")
            return Message(body.bytes())
        }
    }

    override fun sendAsync(query: Message, executor: Executor): CompletionStage<Message> {
        val result = CompletableFuture<Message>()

        executor.execute {
            try {
                result.complete(send(query))
            } catch (e: Throwable) {
                result.completeExceptionally(e)
            }
        }

        return result
    }

    override fun setTimeout(timeout: Duration) {
        mTimeoutMs = timeout.toMillis()
    }

    override fun getTimeout(): Duration {
        return Duration.ofMillis(mTimeoutMs)
    }

    override fun setPort(port: Int) {
        // The URL's
    }

    override fun setTCP(flag: Boolean) {
        // Always HTTPS
    }

    override fun setIgnoreTruncation(flag: Boolean) {
        // An HTTPS answer isn't truncated
    }

    override fun setEDNS(version: Int, payloadSize: Int, flags: Int, options: List<EDNSOption>?) {
        // Not used by the lookups
    }

    override fun setTSIGKey(key: TSIG?) {
        // Not used by the lookups
    }

    override fun toString(): String {
        return "OkHttpDohResolver [$mUrl]"
    }

    /**
     * The server's host is where it was told to be: its IPv4 addresses only while IPv6 doesn't connect (see Ipv6CheckDns), as the
     * app's lookups give. Any other host (none is asked) and a server without addresses: the system's DNS.
     */
    private class BootstrapDns(host: String, addresses: List<InetAddress>) : Dns {
        private val mHost: String = host
        private val mAddresses: List<InetAddress> = ArrayList(addresses)

        @Throws(UnknownHostException::class)
        override fun lookup(hostname: String): List<InetAddress> {
            if (mAddresses.isEmpty() || !mHost.equals(hostname, ignoreCase = true)) {
                return Dns.SYSTEM.lookup(hostname)
            }

            if (Ipv6CheckDns.isIpv6Disabled()) {
                val ipv4Addresses = ArrayList<InetAddress>()

                for (address in mAddresses) {
                    if (address is Inet4Address) {
                        ipv4Addresses.add(address)
                    }
                }

                if (ipv4Addresses.isNotEmpty()) {
                    return ipv4Addresses
                }
            }

            return ArrayList(mAddresses)
        }
    }

    companion object {
        private const val DEFAULT_TIMEOUT_MS = 5_000L
        private val DNS_MESSAGE: MediaType = "application/dns-message".toMediaType()

        @Volatile
        private var sBaseClient: OkHttpClient? = null

        /**
         * One connection pool for every server: a switch of the settings makes new resolvers
         */
        @VisibleForTesting
        @JvmStatic
        fun getBaseClient(): OkHttpClient {
            val existing = sBaseClient

            if (existing != null) {
                return existing
            }

            synchronized(OkHttpDohResolver::class.java) {
                val current = sBaseClient

                if (current != null) {
                    return current
                }

                val created = OkHttpClient.Builder()
                    .connectTimeout(DEFAULT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .readTimeout(DEFAULT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    // An answer comes from the server asked, or none does
                    .followRedirects(false)
                    .followSslRedirects(false)
                    // Through the app's proxy, as the app's own client: its login too (see OkHttpCommons#setupBuilder)
                    .proxyAuthenticator(ProxyAuthenticator.INSTANCE)
                    .build()
                sBaseClient = created

                return created
            }
        }
    }
}
