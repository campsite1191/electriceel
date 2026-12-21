package com.campsite1191.cove.util.okhttp

import android.os.Build
import android.util.Log
import com.campsite1191.cove.BuildConfig
import com.campsite1191.cove.config.prefs.ProxyType
import com.campsite1191.cove.util.okhttp.interceptors.RateLimitInterceptor
import com.campsite1191.cove.util.okhttp.interceptors.RequestScopeInterceptor
import com.campsite1191.cove.util.okhttp.interceptors.UnzippingInterceptor
import com.campsite1191.cove.util.proxy.ProxySettings
import com.localebro.okhttpprofiler.OkHttpProfilerInterceptor
import okhttp3.CipherSuite
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.TlsVersion
import okhttp3.logging.HttpLoggingInterceptor
import java.net.InetSocketAddress
import java.net.Proxy
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Arrays
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

internal class OkHttpCommons private constructor() {
    companion object {
        private const val TAG = "OkHttpCommons"

        // An address that doesn't answer costs this before the next one is tried
        const val CONNECT_TIMEOUT_MS = 5_000L
        const val READ_TIMEOUT_MS = 20_000L
        const val WRITE_TIMEOUT_MS = 20_000L

        @JvmField
        var enableProfiler = true

        // Debug builds only. Off: the profiler queues every response body (video segments too) and can run out of memory.
        @JvmField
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
            //CipherSuite.TLS_AES_256_CCM_8_SHA256,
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

        @JvmStatic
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
            //okBuilder.connectionPool(new ConnectionPool(0, READ_TIMEOUT_MS, TimeUnit.MILLISECONDS));
            //okBuilder.connectionPool(new ConnectionPool(10, 24, TimeUnit.HOURS)); // Video unavailable fix???
            okBuilder.connectionPool(ConnectionPool(20, 5L, TimeUnit.MINUTES)) // fix npe on pool dispose???
        }

        /**
         * Fixing SSL handshake timed out (probably provider issues in some countries)
         */
        @JvmStatic
        private fun setupConnectionFix(okBuilder: OkHttpClient.Builder) {
            // Alter cipher list to create unique TLS fingerprint
            val cs = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                .cipherSuites(*APPROVED_CIPHER_SUITES)
                .build()
            okBuilder.connectionSpecs(listOf(cs, ConnectionSpec.CLEARTEXT))
        }

        /**
         * Fixing SSL handshake timed out (probably provider issues in some countries)
         */
        @JvmStatic
        private fun setupConnectionFixOrigin(okBuilder: OkHttpClient.Builder) {
            // TLS 1.2 not supported on pre Lollipop (fallback to TLS 1.0)
            // Note, TLS 1.0 doesn't have SNI support. So, fix should work.
            if (Build.VERSION.SDK_INT <= 19) {
                return
            }

            val cs = ConnectionSpec.Builder(ConnectionSpec.COMPATIBLE_TLS)
                .tlsVersions(TlsVersion.TLS_1_2)
                .cipherSuites(
                    CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,
                    CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,
                    CipherSuite.TLS_DHE_RSA_WITH_AES_128_GCM_SHA256
                )
                .build()
            okBuilder.connectionSpecs(listOf(cs))
        }

        @JvmStatic
        @Suppress("DEPRECATION", "DEPRECATION_ERROR")
        private fun enableTls12OnPreLollipop(builder: OkHttpClient.Builder): OkHttpClient.Builder {
            //if (Build.VERSION.SDK_INT >= 16 && Build.VERSION.SDK_INT < 22) {
            //    return custom builder;
            //}

            try {
                val sc = SSLContext.getInstance("TLSv1.2")
                sc.init(null, null, null)
                builder.sslSocketFactory(Tls12SocketFactory(sc.socketFactory))

                val cs = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                    .tlsVersions(TlsVersion.TLS_1_2)
                    .build()

                val specs = ArrayList<ConnectionSpec>()
                specs.add(cs)
                specs.add(ConnectionSpec.COMPATIBLE_TLS)
                specs.add(ConnectionSpec.CLEARTEXT)

                builder.connectionSpecs(specs)
            } catch (exc: Exception) {
                Log.e("OkHttpTLSCompat", "Error while setting TLS 1.2", exc)
            }

            return builder
        }

        @JvmStatic
        private fun enableTls12OnPreLollipop2(builder: OkHttpClient.Builder): OkHttpClient.Builder {
            //if (Build.VERSION.SDK_INT >= 16 && Build.VERSION.SDK_INT < 22) {
            //    return custom builder;
            //}

            try {
                val trustManagerFactory = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm())
                trustManagerFactory.init(null as KeyStore?)
                val trustManagers = trustManagerFactory.trustManagers
                if (trustManagers.size != 1 || trustManagers[0] !is X509TrustManager) {
                    throw IllegalStateException("Unexpected default trust managers:"
                            + Arrays.toString(trustManagers))
                }
                val trustManager = trustManagers[0] as X509TrustManager

                val sslContext = SSLContext.getInstance("TLSv1.2")
                sslContext.init(null, arrayOf<TrustManager>(trustManager), null)
                val sslSocketFactory = sslContext.socketFactory

                builder.sslSocketFactory(sslSocketFactory, trustManager)

                val cs = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                    .tlsVersions(TlsVersion.TLS_1_2)
                    .build()

                val specs = ArrayList<ConnectionSpec>()
                specs.add(cs)
                specs.add(ConnectionSpec.COMPATIBLE_TLS)
                specs.add(ConnectionSpec.CLEARTEXT)

                builder.connectionSpecs(specs)
            } catch (exc: Exception) {
                Log.e("OkHttpTLSCompat", "Error while setting TLS 1.2", exc)
            }

            return builder
        }

        /**
         * Fix github updates on Android 4-7<br></br>
         * Setting testMode configuration. If set as testMode, the connection will skip certification check<br></br>
         * The error: CertPathValidatorException: Trust anchor for certification path not found
         */
        @JvmStatic
        private fun configureToIgnoreCertificate(builder: OkHttpClient.Builder) {
            if (Build.VERSION.SDK_INT > 24) { // up to Android 7.0 (NOTE: 7.1 works fine)
                return
            }

            Log.w(TAG, "Ignore Ssl Certificate")
            try {
                // Create a trust manager that does not validate certificate chains
                val trustAllCerts: Array<TrustManager> = arrayOf<TrustManager>(
                    object : X509TrustManager {
                        @Throws(CertificateException::class)
                        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                        }

                        @Throws(CertificateException::class)
                        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                        }

                        override fun getAcceptedIssuers(): Array<X509Certificate> {
                            return emptyArray()
                        }
                    }
                )

                // Install the all-trusting trust manager
                //final SSLContext sslContext = SSLContext.getInstance("SSL");
                val sslContext = SSLContext.getInstance("TLSv1.2")
                sslContext.init(null, trustAllCerts, SecureRandom())
                // Create an ssl socket factory with our all-trusting manager
                val sslSocketFactory: SSLSocketFactory = Tls12SocketFactory(sslContext.socketFactory)

                // OkHttp 4 can't extract the trust manager from a wrapped factory (OkHttpClient.build() fails)
                builder.sslSocketFactory(sslSocketFactory, trustAllCerts[0] as X509TrustManager)
                //builder.hostnameVerifier((hostname, session) -> true);
            } catch (e: Exception) {
                Log.w(TAG, "Exception while configuring IgnoreSslCertificate: " + e, e)
            }
        }

        @JvmStatic
        fun setupBuilder(okBuilder: OkHttpClient.Builder): OkHttpClient.Builder {
            //if (VERSION.SDK_INT <= 19) { // add TLS 1.2 on old devices
            //    Security.insertProviderAt(Conscrypt.newProvider(), 1);
            //}

            setupConnectionFix(okBuilder)
            setupConnectionParams(okBuilder)
            setupProxy(okBuilder)
            configureToIgnoreCertificate(okBuilder)
            enableRequestScope(okBuilder)
            enableDecompression(okBuilder)
            //enableRateLimiter(okBuilder)

            //disableCache(okBuilder);
            debugSetup(okBuilder)

            return okBuilder
        }

        /**
         * The proxy in the settings, when it's on and has a server. None is set otherwise: the system's proxy applies, as before.
         */
        @JvmStatic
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

        @JvmStatic
        private fun disableCache(okBuilder: OkHttpClient.Builder) {
            // Disable cache (could help with dlfree error on Eltex)
            // Spoiler: no this won't help with dlfree error on Eltex
            okBuilder.cache(null)
        }

        /**
         * Disposing an Coroutines task cancels its calls (see RequestScope)
         */
        @JvmStatic
        private fun enableRequestScope(builder: OkHttpClient.Builder) {
            builder.addInterceptor(RequestScopeInterceptor())
        }

        /**
         * Checks that response is compressed and do uncompress if needed.
         */
        @JvmStatic
        private fun enableDecompression(builder: OkHttpClient.Builder) {
            // Add gzip/deflate/br support
            //builder.addInterceptor(BrotliInterceptor.INSTANCE);
            builder.addInterceptor(UnzippingInterceptor())
        }

        @JvmStatic
        private fun enableRateLimiter(builder: OkHttpClient.Builder) {
            builder.addInterceptor(RateLimitInterceptor())
        }

        @JvmStatic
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

        @JvmStatic
        private fun addProfiler(okBuilder: OkHttpClient.Builder) {
            okBuilder.addInterceptor(OkHttpProfilerInterceptor())
        }

        @JvmStatic
        private fun addLogger(okBuilder: OkHttpClient.Builder) {
            val logging = HttpLoggingInterceptor()
            logging.level = HttpLoggingInterceptor.Level.BODY
            okBuilder.addInterceptor(logging)
        }

    }
}
