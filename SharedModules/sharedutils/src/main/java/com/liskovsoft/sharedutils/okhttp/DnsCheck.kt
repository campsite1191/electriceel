package com.liskovsoft.sharedutils.okhttp

import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import org.xbill.DNS.ARecord
import org.xbill.DNS.DClass
import org.xbill.DNS.Message
import org.xbill.DNS.Name
import org.xbill.DNS.Rcode
import org.xbill.DNS.Resolver
import org.xbill.DNS.Section
import org.xbill.DNS.Type
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.InetAddress
import java.net.NoRouteToHostException
import java.net.PortUnreachableException
import java.net.SocketException
import java.time.Duration
import java.util.Arrays
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Whether the DNS chosen in the settings answers (see PreferredDns): each of its servers asked for one name, all at once, over UDP or
 * HTTPS as the app's lookups ask them, none of their answers kept. The system's DNS is asked as the app asks it, as a whole: Android
 * picks its servers (Private DNS's among them).
 */
class DnsCheck(servers: Map<String, Resolver>, private val mSystemLookup: SystemLookup) {
    private val mNames: MutableList<String?> = ArrayList(servers.keys)
    private val mServers: MutableList<Resolver> = ArrayList(servers.values)

    init {
        if (mNames.isEmpty()) {
            mNames.add(null)
        }
    }

    /**
     * It answered with an address
     */
    enum class Status {
        /**
         * It answered with an address
         */
        WORKS,

        /**
         * It answered that the name has no address, or with a filter's (0.0.0.0, 127.0.0.1): YouTube is blocked
         */
        BLOCKED,

        /**
         * No answer in time
         */
        TIMEOUT,

        /**
         * No route to it from the network, e.g. an IPv6 server on a network without IPv6
         */
        UNREACHABLE,

        /**
         * An error: the server's (e.g. SERVFAIL, REFUSED), or of DNS-over-HTTPS (e.g. TLS, an HTTP status)
         */
        FAILED
    }

    class Result(
        @JvmField val status: Status,
        /**
         * The first one that isn't a filter's, or the filter's: null for none
         */
        @JvmField val address: InetAddress?,
        /**
         * From the question to the answer, or to the error
         */
        @JvmField val timeMs: Long,
        /**
         * What failed, e.g. "SERVFAIL" or an exception's message: null for nothing
         */
        @JvmField val detail: String?
    )

    fun interface Listener {
        /**
         * On a thread of the check's own
         *
         * @param index the server's in getServers()
         */
        fun onResult(index: Int, result: Result)
    }

    fun interface SystemLookup {
        @Throws(IOException::class)
        fun lookup(hostname: String): List<InetAddress>
    }

    /**
     * Each server's address or DNS-over-HTTPS URL, in the order the lookups ask them: one null, for the system's DNS, when it's that
     */
    fun getServers(): List<String?> {
        return Collections.unmodifiableList(mNames)
    }

    /**
     * Each server asked at once: the listener is called once for each, as it answers or fails, in no order
     */
    fun start(listener: Listener) {
        if (mServers.isEmpty()) {
            sChecks.execute { listener.onResult(0, checkSystem()) }
            return
        }

        for (i in mServers.indices) {
            val index = i
            val server = mServers[i]
            sChecks.execute { listener.onResult(index, check(server)) }
        }
    }

    private fun checkSystem(): Result {
        val startNs = System.nanoTime()
        val lookup: Future<List<InetAddress>> = sChecks.submit(java.util.concurrent.Callable { mSystemLookup.lookup(HOSTNAME) })

        try {
            return ofAddresses(lookup.get(SYSTEM_TIMEOUT_MS, TimeUnit.MILLISECONDS), startNs)
        } catch (e: TimeoutException) {
            lookup.cancel(true)
            return Result(Status.TIMEOUT, null, elapsedMs(startNs), null)
        } catch (e: InterruptedException) {
            lookup.cancel(true)
            Thread.currentThread().interrupt()
            return ofError(e, startNs)
        } catch (e: ExecutionException) {
            return ofError(e.cause ?: e, startNs)
        }
    }

    companion object {
        /**
         * The name asked: the app's first lookup
         */
        const val HOSTNAME = "www.youtube.com"

        /**
         * Each server's, asked at once: the lookups give one no longer (see PublicDnsResolver)
         */
        const val SERVER_TIMEOUT_MS = 5_000L

        /**
         * The system's lookup has no timeout to set: it's waited for no longer than this
         */
        const val SYSTEM_TIMEOUT_MS = 10_000L

        /**
         * Daemons: none keeps the app's process up
         */
        private val sChecks: ExecutorService = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "DnsCheck").apply { isDaemon = true }
        }

        /**
         * Of the DNS the settings name now
         */
        @JvmStatic
        fun ofSettings(): DnsCheck {
            return DnsCheck(PreferredDns.getServers(GlobalPreferences.sInstance)) { hostname ->
                Arrays.asList(*InetAddress.getAllByName(hostname))
            }
        }

        /**
         * Of these servers, each asked over UDP: e.g. the network's, the system's DNS's. The ones that aren't addresses are left out:
         * none, the system's DNS asked as a whole.
         */
        @JvmStatic
        fun ofServers(addresses: List<String>): DnsCheck {
            return DnsCheck(PublicDnsResolver.plainServers(addresses)) { hostname ->
                Arrays.asList(*InetAddress.getAllByName(hostname))
            }
        }

        @JvmStatic
        fun check(server: Resolver): Result {
            val startNs = System.nanoTime()

            try {
                server.setTimeout(Duration.ofMillis(SERVER_TIMEOUT_MS))
                val query = Message.newQuery(
                    org.xbill.DNS.Record.newRecord(Name.fromConstantString("$HOSTNAME."), Type.A, DClass.IN)
                )
                val answer = server.send(query)
                val rcode = answer.rcode

                if (rcode == Rcode.NXDOMAIN) {
                    return Result(Status.BLOCKED, null, elapsedMs(startNs), Rcode.string(rcode))
                }

                if (rcode != Rcode.NOERROR) {
                    return Result(Status.FAILED, null, elapsedMs(startNs), Rcode.string(rcode))
                }

                val addresses = ArrayList<InetAddress>()

                // After the CNAMEs (www.youtube.com is one)
                for (record in answer.getSection(Section.ANSWER)) {
                    if (record is ARecord) {
                        addresses.add(record.address)
                    }
                }

                return ofAddresses(addresses, startNs)
            } catch (e: Throwable) {
                // An IOException, or a RuntimeException or Error of dnsjava's (see PublicDnsResolver.query)
                return ofError(e, startNs)
            }
        }

        private fun ofAddresses(addresses: List<InetAddress>, startNs: Long): Result {
            for (address in addresses) {
                if (!isFilters(address)) {
                    return Result(Status.WORKS, address, elapsedMs(startNs), null)
                }
            }

            return Result(Status.BLOCKED, addresses.firstOrNull(), elapsedMs(startNs), null)
        }

        /**
         * Where a filtering DNS sends a name it blocks
         */
        private fun isFilters(address: InetAddress): Boolean {
            return address.isAnyLocalAddress || address.isLoopbackAddress
        }

        private fun ofError(error: Throwable, startNs: Long): Result {
            val timeMs = elapsedMs(startNs)

            var e: Throwable? = error
            while (e != null) {
                val message = e.message?.toLowerCase(Locale.ROOT) ?: ""

                // SocketTimeoutException is one, and OkHttp's call timeout ("timeout"). dnsjava's own: "Timed out while trying to resolve".
                if (e is InterruptedIOException || e is TimeoutException || message.contains("timed out")) {
                    return Result(Status.TIMEOUT, null, timeMs, null)
                }

                // "Network is unreachable" (ENETUNREACH) is a SocketException only
                if (e is NoRouteToHostException || e is PortUnreachableException || e is ConnectException ||
                    (e is SocketException && message.contains("unreachable"))) {
                    return Result(Status.UNREACHABLE, null, timeMs, null)
                }

                e = e.cause
            }

            return Result(
                Status.FAILED,
                null,
                timeMs,
                if (error.message != null) error.message else error.javaClass.simpleName
            )
        }

        private fun elapsedMs(startNs: Long): Long {
            return (System.nanoTime() - startNs) / 1_000_000
        }
    }
}
