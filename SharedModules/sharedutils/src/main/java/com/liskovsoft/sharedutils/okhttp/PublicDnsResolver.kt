package com.liskovsoft.sharedutils.okhttp

import androidx.annotation.VisibleForTesting
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.xbill.DNS.AAAARecord
import org.xbill.DNS.ARecord
import org.xbill.DNS.Address
import org.xbill.DNS.Lookup
import org.xbill.DNS.Resolver
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.time.Duration
import java.util.ArrayList
import java.util.Collections
import java.util.HashMap
import java.util.LinkedHashMap
import java.util.concurrent.Callable
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletionService
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.FutureTask
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit

/**
 * Asks public DNS servers, over UDP or HTTPS (see GlobalPreferences.DNS_PROTOCOL_*), rather than the system's DNS.<br></br>
 * Gives the AAAA addresses first, then the A ones, when IPv6 answers — avoids redirect loops on some CDNs. Both are asked at once:
 * one after the other, each new connection waited for two round trips to the server (V8RCD1SA: 274-923 ms of each first connect, against
 * 99-157 ms to connect). Not AAAA while IPv6 doesn't connect (see Ipv6CheckDns): its addresses would be dropped.
 */
open class PublicDnsResolver(servers: List<Resolver>) : Dns {
    /**
     * Asked in turn, from the one that answered last, while each fails (e.g. the IPv4 ones on a network without IPv4) or hasn't
     * answered in HEDGE_MS
     */
    private val mServers: List<Resolver>

    @Volatile
    private var mAnswering = 0

    /**
     * By name and type: the addresses got, kept for their records' TTL, as the system's resolver keeps them. Each new connection of the
     * player asked the server again: 43 of 70 spent 111-436 ms on it (9E8WV5TE). An empty answer isn't kept.
     */
    private val mCache: MutableMap<String, Answer> = ConcurrentHashMap()

    /**
     * By name and type, as mCache: the query being asked, which a lookup of the same meanwhile waits for rather than ask its own. A
     * start's video and audio connections looked up one host 3 ms apart, each with its own query: 840 ms against 42 ms (93HXRTB5).
     * Left once its answer is kept.
     */
    private val mQuerying: ConcurrentMap<String, Future<Answer>> = ConcurrentHashMap()

    init {
        if (servers.isEmpty()) {
            throw IllegalArgumentException("No DNS server")
        }

        mServers = ArrayList(servers)
        val timeout = Duration.ofMillis(minOf(SERVER_TIMEOUT_MS, QUERY_TIMEOUT_MS / mServers.size))

        for (server in mServers) {
            server.setTimeout(timeout)
        }
    }

    private class Answer(
        val addresses: List<InetAddress>,
        /**
         * The least of its records', in seconds
         */
        val ttlSec: Long,
        nowMs: Long,
        /**
         * No answer came (e.g. a timeout, no route to the server, a server failure): another server may give one. An answer
         * without addresses (the name or its type doesn't exist) is the same on each.
         */
        val isFailed: Boolean
    ) {
        val expiresAtMs: Long = nowMs + minOf(ttlSec * 1_000, PublicDnsResolver.MAX_CACHE_MS)

        companion object {
            fun failed(nowMs: Long): Answer {
                return Answer(ArrayList(), -1, nowMs, true)
            }
        }
    }

    /**
     * What the query found: none when it failed, or the lookup was cancelled meanwhile (its thread interrupted, e.g. by OkHttp)
     */
    private fun getAddresses(query: Future<List<InetAddress>>): List<InetAddress> {
        try {
            return query.get()
        } catch (e: InterruptedException) {
            query.cancel(true)
            Thread.currentThread().interrupt()
            return ArrayList()
        } catch (e: ExecutionException) {
            return ArrayList()
        }
    }

    private fun getReachable(addresses: List<InetAddress>): List<InetAddress> {
        val reachable = ArrayList<InetAddress>()
        for (address in addresses) {
            try {
                if (address.isReachable(500)) {
                    reachable.add(address)
                }
            } catch (ignored: IOException) {
            }
        }
        return reachable
    }

    private fun queryWithFallback(hostname: String, type: Int): List<InetAddress> {
        val key = "$type $hostname"
        val cached = getCached(key)

        if (cached != null) {
            return ArrayList(cached.addresses)
        }

        val query = object : FutureTask<Answer>(Callable { queryServers(key, hostname, type) }) {
            protected override fun done() {
                mQuerying.remove(key, this)
            }
        }
        val existing = mQuerying.putIfAbsent(key, query)
        val querying: Future<Answer> = if (existing == null) {
            try {
                sQueries.execute(query)
            } catch (e: RuntimeException) {
                // No thread for it (e.g. out of memory): never run, it would stay in mQuerying, and a lookup that took it meanwhile would
                // wait for it forever. Cancelled, it leaves (see done) and theirs fail too.
                query.cancel(false)
                return ArrayList()
            } catch (e: OutOfMemoryError) {
                query.cancel(false)
                return ArrayList()
            }
            query
        } else {
            existing
        }

        return ArrayList(getAnswer(querying).addresses)
    }

    /**
     * The answer kept, while its TTL lasts
     */
    private fun getCached(key: String): Answer? {
        val cached = mCache[key]

        return if (cached != null && System.nanoTime() / 1_000_000 < cached.expiresAtMs) cached else null
    }

    /**
     * The query's answer: failed when the lookup was cancelled meanwhile (its thread interrupted, e.g. by OkHttp). The query goes on
     * for the other lookups waiting for it, and its answer is kept for the next.
     */
    private fun getAnswer(query: Future<Answer>): Answer {
        try {
            return query.get()
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (e: ExecutionException) {
            // Failed
        } catch (e: CancellationException) {
            // Failed
        }

        return Answer.failed(System.nanoTime() / 1_000_000)
    }

    /**
     * The servers in turn, from the one that answered last, and the first answer of any. One that fails is followed by the next at
     * once (e.g. an IPv4 one on a network without IPv4), one that hasn't answered in HEDGE_MS by the next as well, while it's still
     * waited for. The answer is kept before the lookups waiting for it are given it (see mQuerying).
     */
    @Throws(InterruptedException::class)
    private fun queryServers(key: String, hostname: String, type: Int): Answer {
        // One that ended as this one was being made has just kept its answer
        val cached = getCached(key)

        if (cached != null) {
            return cached
        }

        val nowMs = System.nanoTime() / 1_000_000
        val first = mAnswering
        val count = mServers.size
        val answers: CompletionService<Answer> = ExecutorCompletionService<Answer>(sQueries)
        val asked = HashMap<Future<Answer>, Int>()
        var answer = Answer.failed(nowMs)

        try {
            asked[answers.submit(Callable { query(hostname, type, mServers[first], nowMs) })] = first
            var waiting = 1

            while (waiting > 0) {
                val done = if (asked.size < count) answers.poll(HEDGE_MS, TimeUnit.MILLISECONDS) else answers.take()

                if (done != null) {
                    waiting--
                    val result = getAnswer(done)

                    if (!result.isFailed) {
                        val answeringServer = asked[done]
                        if (answeringServer != null) {
                            mAnswering = answeringServer
                        }
                        answer = result
                        break
                    }
                }

                // Not answered yet, or failed: the next as well
                if (asked.size < count) {
                    val index = (first + asked.size) % count
                    asked[answers.submit(Callable { query(hostname, type, mServers[index], nowMs) })] = index
                    waiting++
                }
            }
        } finally {
            // The ones still waited for
            for (query in asked.keys) {
                query.cancel(true)
            }
        }

        if (answer.addresses.isNotEmpty() && answer.ttlSec > 0) {
            mCache[key] = answer
        } else {
            mCache.remove(key)
        }

        return answer
    }

    private fun query(hostname: String, type: Int, resolver: Resolver, nowMs: Long): Answer {
        try {
            val lookup = Lookup(hostname, type)
            lookup.setResolver(resolver)

            // Qualified: the Record of okhttp3.Dns (5.5+) hides an imported one in this class
            val records = lookup.run()
            val addresses = ArrayList<InetAddress>()
            var ttlSec = -1L

            if (records != null) {
                for (record in records) {
                    if (record is ARecord && type == Type.A) {
                        addresses.add(record.address)
                        ttlSec = if (ttlSec < 0) record.ttl.toLong() else minOf(ttlSec, record.ttl.toLong())
                    } else if (record is AAAARecord && type == Type.AAAA) {
                        addresses.add(record.address)
                        ttlSec = if (ttlSec < 0) record.ttl.toLong() else minOf(ttlSec, record.ttl.toLong())
                    }
                }
            }

            // A timeout, a network error or a server failure (e.g. SERVFAIL): TRY_AGAIN. A bad query: UNRECOVERABLE.
            val result = lookup.result
            val isFailed = result == Lookup.TRY_AGAIN || result == Lookup.UNRECOVERABLE

            return Answer(addresses, ttlSec, nowMs, isFailed && addresses.isEmpty())
        } catch (ignored: Throwable) {
            // ExceptionInInitializerError
            return Answer.failed(nowMs)
        }
    }

    @VisibleForTesting
    fun getAnsweringServer(): Int {
        return mAnswering
    }

    fun interface Probe {
        fun isReachable(address: InetAddress): Boolean
    }

    companion object {
        private const val PROBE_TIMEOUT_MS = 500
        private const val SERVER_TIMEOUT_MS = 5_000L

        /**
         * The servers of a query wait no longer than this together, as Google's two did (5 s each): four that don't answer (e.g. UDP 53
         * blocked) waited 20 s before the system's DNS, each query
         */
        private const val QUERY_TIMEOUT_MS = 10_000L

        /**
         * The AAAA queries, while the lookup's thread asks for A. Daemons: none keeps the app's process up.
         */
        private val sAaaaQueries: ExecutorService = Executors.newCachedThreadPool(ThreadFactory { runnable ->
            val thread = Thread(runnable, "PublicDnsResolver AAAA")
            thread.isDaemon = true
            thread
        })

        /**
         * A server that hasn't answered in this long is followed by the next as well, and the first answer of either is taken: about ten of
         * the round trips seen. Each server was waited for till its timeout before the next was asked: three starts lost 2.5 s each to
         * one that didn't answer, then the next answered in ~40 ms, and one of them never played (Z6R2NPPX).
         */
        @VisibleForTesting
        const val HEDGE_MS = 400L

        /**
         * The queries shared by the lookups (see mQuerying), and each server's query of them. Daemons: none keeps the app's process up.
         */
        private val sQueries: ExecutorService = Executors.newCachedThreadPool(ThreadFactory { runnable ->
            val thread = Thread(runnable, "PublicDnsResolver query")
            thread.isDaemon = true
            thread
        })

        private val sLock = Any()

        @JvmField
        val DEFAULT_PROBE: Probe = Probe { address -> isReachable(address) }

        @Volatile
        private var sProbe: Probe = DEFAULT_PROBE

        // Null till probed
        @Volatile
        private var sIsIpv6Reachable: Boolean? = null

        /**
         * An answer is kept no longer than this, whatever its records' TTL
         */
        private const val MAX_CACHE_MS = 10 * 60 * 1_000L

        /**
         * Asked over UDP, in this order
         *
         * @param addresses IPv4 or IPv6 addresses: the ones that aren't are left out
         * @return null when none is
         */
        @JvmStatic
        fun plain(addresses: List<String>?): PublicDnsResolver? {
            val servers = plainServers(addresses)

            return if (servers.isEmpty()) null else PublicDnsResolver(ArrayList(servers.values))
        }

        /**
         * Each address's server, asked over UDP, by the address as it's given (trimmed), in its order: the ones that aren't addresses are
         * left out
         */
        @JvmStatic
        fun plainServers(addresses: List<String>?): Map<String, Resolver> {
            val servers = LinkedHashMap<String, Resolver>()
            val list = addresses ?: throw NullPointerException()

            for (address in list) {
                val server = parseAddress(address)

                if (server != null) {
                    servers[address.trim()] = SimpleResolver(server)
                }
            }

            return servers
        }

        /**
         * Asked over HTTPS
         *
         * @param url an https URL (see isDohUrl)
         * @param bootstrapAddresses where its host is (IPv4 or IPv6 addresses), or none to look it up with the system's DNS
         * @return null when the URL isn't one
         */
        @JvmStatic
        fun doh(url: String?, bootstrapAddresses: List<String>?): PublicDnsResolver? {
            val server = dohServer(url, bootstrapAddresses)

            return if (server != null) PublicDnsResolver(Collections.singletonList(server)) else null
        }

        /**
         * The server asked over HTTPS: null when the URL isn't one (see doh)
         */
        @JvmStatic
        fun dohServer(url: String?, bootstrapAddresses: List<String>?): Resolver? {
            val serverUrl = parseDohUrl(url)

            if (serverUrl == null) {
                return null
            }

            val bootstrap = ArrayList<InetAddress>()
            val list = bootstrapAddresses ?: throw NullPointerException()

            for (address in list) {
                val server = parseAddress(address)

                if (server != null) {
                    bootstrap.add(server)
                }
            }

            return OkHttpDohResolver(serverUrl, bootstrap)
        }

        /**
         * An IPv4 address: not a host name, nor an IPv6 address (a custom server is IPv4 only)
         */
        @JvmStatic
        fun isIpv4Address(address: String?): Boolean {
            if (address == null || address.trim().isEmpty()) {
                return false
            }

            try {
                // A literal only: never a lookup
                Address.getByAddress(address.trim(), Address.IPv4)
                return true
            } catch (e: UnknownHostException) {
                return false
            }
        }

        /**
         * An https URL, e.g. https://dns.example/dns-query
         */
        @JvmStatic
        fun isDohUrl(url: String?): Boolean {
            return parseDohUrl(url) != null
        }

        private fun parseAddress(address: String?): InetAddress? {
            if (address == null || address.trim().isEmpty()) {
                return null
            }

            try {
                // A literal only: never a lookup
                return Address.getByAddress(address.trim())
            } catch (e: UnknownHostException) {
                return null
            }
        }

        private fun parseDohUrl(url: String?): HttpUrl? {
            val result = if (url != null) url.trim().toHttpUrlOrNull() else null

            return if (result != null && result.isHttps) result else null
        }

        /**
         * IPv6 answers here: probed once an app run, with the first lookup that has IPv6 addresses (as Ipv6CheckDns tests it). A probe
         * at each lookup cost each new connection the probe's timeout where IPv6 goes nowhere: on the emulator, 0.50-0.54 s of each
         * lookup (2026-11-15), so a seek's new connections played again ~0.5 s later. A run's lookups also keep one order now, rather
         * than an order per probe.
         */
        @VisibleForTesting
        @JvmStatic
        fun isIpv6Reachable(ipv6Addresses: List<InetAddress>): Boolean {
            if (ipv6Addresses.isEmpty()) {
                return false
            }

            val isReachable = sIsIpv6Reachable

            if (isReachable != null) {
                return isReachable
            }

            // The other lookups wait for the probe, rather than probe too
            synchronized(sLock) {
                if (sIsIpv6Reachable == null) {
                    sIsIpv6Reachable = sProbe.isReachable(ipv6Addresses[0])
                }

                return sIsIpv6Reachable ?: false
            }
        }

        private fun isReachable(address: InetAddress): Boolean {
            try {
                return address.isReachable(PROBE_TIMEOUT_MS)
            } catch (e: IOException) {
                return false
            }
        }

        @VisibleForTesting
        @JvmStatic
        fun resetIpv6Probe(probe: Probe) {
            synchronized(sLock) {
                sProbe = probe
                sIsIpv6Reachable = null
            }
        }
    }

    @Throws(UnknownHostException::class)
    override fun lookup(hostname: String): List<InetAddress> {
        val result = ArrayList<InetAddress>()
        val ipv4Addresses: List<InetAddress>
        val ipv6Addresses: List<InetAddress>

        if (Ipv6CheckDns.isIpv6Disabled()) {
            ipv4Addresses = queryWithFallback(hostname, Type.A)
            // Only when there's nothing else, as before (see Ipv6CheckDns#lookup)
            ipv6Addresses = if (ipv4Addresses.isEmpty()) queryWithFallback(hostname, Type.AAAA) else ArrayList()
        } else {
            val ipv6Query: Future<List<InetAddress>> = sAaaaQueries.submit(Callable { queryWithFallback(hostname, Type.AAAA) })
            ipv4Addresses = queryWithFallback(hostname, Type.A)
            ipv6Addresses = getAddresses(ipv6Query)
        }

        // IPv6 first (an essential part)
        if (isIpv6Reachable(ipv6Addresses)) {
            result.addAll(ipv6Addresses)
            result.addAll(ipv4Addresses)
        } else {
            result.addAll(ipv4Addresses)
            result.addAll(ipv6Addresses)
        }

        // Fallback to system DNS only if nothing was resolved
        if (result.isEmpty()) {
            return Dns.SYSTEM.lookup(hostname)
        }

        return result
    }
}
