package com.campsite1191.cove.util.okhttp

import com.campsite1191.cove.BuildConfig
import com.campsite1191.cove.config.prefs.ProxyType
import com.campsite1191.cove.util.okhttp.interceptors.RequestScopeInterceptor
import com.campsite1191.cove.util.proxy.ProxySettings
import com.localebro.okhttpprofiler.OkHttpProfilerInterceptor
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import okhttp3.CipherSuite
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.brotli.BrotliInterceptor
import okhttp3.logging.HttpLoggingInterceptor

internal class OkHttpCommons private constructor() {
    companion object {
        // An address that doesn't answer costs this before the next one is tried
        const val CONNECT_TIMEOUT_MS = 5_000L
        const val READ_TIMEOUT_MS = 20_000L
        const val WRITE_TIMEOUT_MS = 20_000L

        var enableProfiler = true

        // Debug builds only. Off: the profiler queues every response body (video segments too) and can run out of memory.
        var enableLogging = false

        // This is nearly equal to the cipher suites supported in Chrome 51, current as of 2016-05-25.
        // All of these suites are available on Android 7.0; earlier releases support a subset of these
        // suites. https://github.com/square/okhttp/issues/1972
        private val APPROVED_CIPHER_SUITES: Array<CipherSuite> = arrayOf(
            // TLSv1.3
            CipherSuite.TLS_AES_128_GCM_SHA256,
            CipherSuite.TLS_AES_256_GCM_SHA384,
            CipherSuite.TLS_CHACHA20_POLY1305_SHA256,
            CipherSuite.TLS_AES_128_CCM_SHA256,
            // Robolectric error (no such field). Constructing manually.
            // CipherSuite.TLS_AES_256_CCM_8_SHA256,
            CipherSuite.forJavaName("TLS_AES_256_CCM_8_SHA256"),

            CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,
            CipherSuite.TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384,
            CipherSuite.TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256,
            CipherSuite.TLS_ECDHE_RSA_WITH_CHACHA20_POLY1305_SHA256,

            // Note that the following cipher suites are all on HTTP/2's bad cipher suites list. We'll
            // continue to include them until better suites are commonly available. For example, none
            // of the better cipher suites listed above shipped with Android 4.4 or Java 7.
            CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA,
            CipherSuite.TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA,
            CipherSuite.TLS_RSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.TLS_RSA_WITH_AES_256_GCM_SHA384,
            CipherSuite.TLS_RSA_WITH_AES_128_CBC_SHA,
            CipherSuite.TLS_RSA_WITH_AES_256_CBC_SHA, // should be commented out?
            CipherSuite.TLS_RSA_WITH_3DES_EDE_CBC_SHA,

            // Change TLS fingerprint by altering default cipher list
            // From original fix
            CipherSuite.TLS_DHE_RSA_WITH_AES_128_GCM_SHA256,
            // From NewPipe Downloader
            CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_128_CBC_SHA,
            CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_256_CBC_SHA
        )

                private fun setupConnectionParams(okBuilder: OkHttpClient.Builder) {
            // Setup default timeout
            // https://stackoverflow.com/questions/39219094/sockettimeoutexception-in-retrofit
            okBuilder.connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            okBuilder.readTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            okBuilder.writeTimeout(WRITE_TIMEOUT_MS, TimeUnit.MILLISECONDS)

            // Imitate 'keepAlive' = false (yt throttle fix? Cause slow video loading?)
            // https://stackoverflow.com/questions/70873186/how-to-disable-connection-pooling-and-make-a-new-connection-for-each-request-in
            // https://stackoverflow.com/questions/63047533/connection-pool-okhttp
            // NOTE: SocketTimeoutException fix: setup connection pool with 0 (!) idle connections!
            // okBuilder.connectionPool(new ConnectionPool(0, READ_TIMEOUT_MS, TimeUnit.MILLISECONDS));
            // okBuilder.connectionPool(new ConnectionPool(10, 24, TimeUnit.HOURS)); // Video unavailable fix???
            okBuilder.connectionPool(ConnectionPool(20, 5L, TimeUnit.MINUTES)) // fix npe on pool dispose???
        }

        /**
         * Fixing SSL handshake timed out (probably provider issues in some countries)
         */
                private fun setupConnectionFix(okBuilder: OkHttpClient.Builder) {
            // Alter cipher list to create unique TLS fingerprint
            val cs = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                .cipherSuites(*APPROVED_CIPHER_SUITES)
                .build()
            okBuilder.connectionSpecs(listOf(cs, ConnectionSpec.CLEARTEXT))
        }

        fun setupBuilder(okBuilder: OkHttpClient.Builder): OkHttpClient.Builder {
            setupConnectionFix(okBuilder)
            setupConnectionParams(okBuilder)
            setupProxy(okBuilder)
            enableRequestScope(okBuilder)
            enableDecompression(okBuilder)
            debugSetup(okBuilder)

            return okBuilder
        }

        /**
         * The proxy in the settings, when it's on and has a server. None is set otherwise: the system's proxy applies, as before.
         */
                fun setupProxy(okBuilder: OkHttpClient.Builder) {
            val config = ProxySettings.config

            if (!config.isUsable) {
                return
            }

            val type = if (config.type == ProxyType.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
            // Unresolved: the proxy's name is resolved by the proxy connection, not here (e.g. on the main thread)
            okBuilder.proxy(Proxy(type, InetSocketAddress.createUnresolved(config.host, config.port)))

            // SOCKS5's login is the JDK's (see ProxyAuthenticator)
            okBuilder.proxyAuthenticator(ProxyAuthenticator())
        }

        /**
         * Disposing an Coroutines task cancels its calls (see RequestScope)
         */
        private fun enableRequestScope(builder: OkHttpClient.Builder) {
            builder.addInterceptor(RequestScopeInterceptor())
        }

        /**
         * Brotli or gzip responses are decompressed transparently
         */
        private fun enableDecompression(builder: OkHttpClient.Builder) {
            builder.addInterceptor(BrotliInterceptor)
        }

                private fun debugSetup(okBuilder: OkHttpClient.Builder) {
            if (BuildConfig.DEBUG && enableLogging) {
                // Profiler could cause OutOfMemoryError when testing.
                // Also outputs to logcat tons of info.
                // If you enable it to all requests - expect slowdowns.
                if (enableProfiler) {
                    addProfiler(okBuilder)
                }
                addLogger(okBuilder)
            }
        }

                private fun addProfiler(okBuilder: OkHttpClient.Builder) {
            okBuilder.addInterceptor(OkHttpProfilerInterceptor())
        }

                private fun addLogger(okBuilder: OkHttpClient.Builder) {
            val logging = HttpLoggingInterceptor()
            logging.level = HttpLoggingInterceptor.Level.BODY
            okBuilder.addInterceptor(logging)
        }
    }
}
