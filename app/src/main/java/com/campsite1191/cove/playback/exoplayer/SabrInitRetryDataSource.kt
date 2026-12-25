package com.campsite1191.cove.playback.exoplayer

import com.campsite1191.cove.util.coroutines.cachedThreadPool
import android.annotation.SuppressLint
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.upstream.Loader
import com.campsite1191.cove.media.sabr.GoogleVideoHosts
import com.campsite1191.cove.media.sabr.SabrChunkSource
import com.campsite1191.cove.media.sabr.SabrNextHost
import com.campsite1191.cove.playback.exoplayer.other.CurrentLoad
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Read ahead of a first try's body, for its first bytes to have come: the init responses are 2-3 KB
 */
private const val PEEK_BYTES = 4_096

private val SABR_INIT_EXECUTOR = cachedThreadPool("SabrInitOpen", isDaemon = true)

/**
 * A SABR init request whose first try hasn't answered in a while is sent again at once on another connection, and the first one is left
 * to end on its own, closed unread. A3SA0W4B: 11 of 21 starts waited for both init chunks of a first connection that never answered
 * till it timed out (8 s, Cronet's open timeout), where the try after it answered in 2.7 s and the next connections in 0.25 s. Answered
 * is its first bytes, not its headers: on Cronet's HTTP/3 the headers came in 13 ms and the body was held 8 s (98JSRGK2 H99ONpx4W68,
 * 63PNQNKW Mw8c9XSM7Iw: "response 13 ms, then 8.0 s for 0 KB"), so the first try reads them ahead (see Attempt#run).<br></br>
 * Not a hedge (see HedgedDataSource): SABR's requests carry the stream's state, so one answer is read, never two. The second try is the
 * one the loader makes after a timeout, made sooner, and not counted as a failure of the load. Only a request's first try is cut short:
 * the second has the engine's timeouts.<br></br>
 * A first try with no headers, no connection or one stuck in TLS, is sent again on the stream's next host (see SabrNextHost), which the
 * stream's next requests go to as well: on the same host it hung as the first did (GCGHXXNM lU4CBJN8QJc and F9roB6vIFBw: server 1 dead,
 * server 2 answered in 92-137 ms). So is an init whose headers came and its body was held: the same host held the try after it too
 * (ZDE2XT95 wHkQTZDTu3A: both tries of each init on server 1 answered at the same instant, 4.05 s in; BPK85E69 phSAiVI8BNY: a body held
 * 3.6 s, the same host's second try 1.1 s), where the next host answered at once (ZDE2XT95 ENHyi5kZ_kE: server 3). On the same host
 * when the stream has no other.<br></br>
 * The first media request after a seek, or at a start, is sent again the same way when its first bytes don't come in that while: the
 * playback waits for it as a start waits for the init (Q3MW53RV #1: both loads after a seek unopened for 6.8 s and 9.6 s, the stall
 * called 21 s in). Its first bytes, not all of it: a media response's body takes long when it's large, its start doesn't (8JH4YXGS
 * fnM715jBiUg: a start's first audio and video chunks had their headers in 12-21 ms on HTTP/3, then "4.0 s for 0 KB", and the start
 * never played).<br></br>
 * A first try cut short that answered after all, before the second did, says the network is slow, not stuck: no try is cut short for a
 * while then (see #cutsOffUntilMs).
 */
class SabrInitRetryDataSource private constructor(
    private val factory: DataSource.Factory,
    private val firstTryLimitMs: Long
) : DataSource,
    SabrNextHost.Receiver {
    private val listeners = ArrayList<TransferListener>()

    /**
     * Opened for every request: replaced when a first try cut short is still opening on its thread (see #replacePrimary)
     */
    private var primary: DataSource = factory.createDataSource()

    /**
     * The one read and closed, null when none is open
     */
    private var opened: DataSource? = null

    /**
     * The first try opened, with the first bytes of its body read ahead, till they're read: null for none
     */
    private var peeked: Attempt? = null
    private var peekedOffset = 0

    /**
     * Of the stream whose requests it makes (see DefaultSabrChunkSource), null for none: a first try with no headers is sent again on
     * the same host then. Set before its loads, read on their thread.
     */
    @Volatile
    private var nextHost: SabrNextHost? = null

    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
        primary.addTransferListener(transferListener)
    }

    override fun updateNextHost(nextHost: SabrNextHost?) {
        this.nextHost = nextHost
    }

    override fun open(dataSpec: DataSpec): Long {
        val isInit = isInitRequest(dataSpec)

        if (!(isInit || isAfterSeekRequest(dataSpec)) || SystemClock.elapsedRealtime() < cutsOffUntilMs) {
            opened = primary
            return primary.open(dataSpec)
        }

        val finished = LinkedBlockingQueue<Attempt>()
        val cut = Cut()
        // Its answer is its first bytes, not its headers (see the class's)
        val first = Attempt.start(primary, dataSpec, finished, cut, true)

        // Fitted to the path: twice its answers' time when that's longer (see AdaptiveReadTimeout#getInitRetryMs)
        val firstTryMs = AdaptiveReadTimeout.getInitRetryMs(firstTryLimitMs)

        val done = try {
            finished.poll(firstTryMs, TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) {
            // The load was cancelled (e.g. a seek): the first try closes when it ends, and its answer says nothing of the network
            cut.onCancelled()
            first.cancel()
            replacePrimary()
            opened = null
            Thread.currentThread().interrupt()
            throw InterruptedIOException()
        }

        // Its answer, or its failure (e.g. a 403), in time: as the source's own open. Its source is closed by the caller either way.
        if (done != null) {
            opened = primary

            done.runtimeError?.let { throw it }

            done.error?.let { throw it }

            peeked = if (done.peeks) done else null
            peekedOffset = 0

            return done.length
        }

        // No headers, or an init's body held: on the stream's next host, else on another connection to the same one (see the class's)
        val isOpened = first.isOpened()
        val nextUrl = getNextHostUrl(dataSpec)
        val secondSpec = if (nextUrl != null) dataSpec.withUri(nextUrl.toUri()) else dataSpec
        Log.d(
            TAG,
            String.format(
                "%s not answered in %s ms (%s): sent again %s",
                if (isInit) "Init request" else "Media request after a seek",
                firstTryMs,
                if (isOpened) "headers came, no body" else "no headers",
                if (nextUrl != null) "on the next host, " + secondSpec.uri.host else "on another connection"
            )
        )

        if (nextUrl != null) {
            cut.onMoved(dataSpec.uri.toString())
        }

        first.abandon()
        replacePrimary()
        opened = primary

        val length = try {
            primary.open(secondSpec)
        } catch (e: IOException) {
            // The load cancelled meanwhile (e.g. a seek, the loader interrupts its thread): the first try's answer says nothing either,
            // and its open, still waiting, is ended as on a cancel before (see Attempt#cancel)
            if (Thread.currentThread().isInterrupted) {
                cut.onCancelled()
                first.cancel()
            }

            throw e
        } catch (e: RuntimeException) {
            if (Thread.currentThread().isInterrupted) {
                cut.onCancelled()
                first.cancel()
            }

            throw e
        }

        cut.onSecondOpened()

        return length
    }

    override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
        val opened = opened ?: throw IOException("Not opened")

        val peeked = peeked

        if (peeked == null || readLength == 0) {
            return opened.read(buffer, offset, readLength)
        }

        // What its body began with, read ahead (see Attempt#run), as the source's own read would have given it
        val peekError = peeked.peekError
        if (peekError != null || peeked.peekLength == C.RESULT_END_OF_INPUT) {
            this.peeked = null

            if (peekError != null) {
                throw peekError
            }

            return C.RESULT_END_OF_INPUT
        }

        val length = minOf(readLength, peeked.peekLength - peekedOffset)
        System.arraycopy(peeked.peekBuffer, peekedOffset, buffer, offset, length)
        peekedOffset += length

        if (peekedOffset >= peeked.peekLength) {
            this.peeked = null
        }

        return length
    }

    override fun getUri(): Uri? = opened?.getUri()

    override fun getResponseHeaders(): Map<String, List<String>> = opened?.responseHeaders ?: primary.responseHeaders

    override fun close() {
        val opened = opened
        this.opened = null
        peeked = null

        opened?.close()
    }

    /**
     * The first try still opening on its thread: the next requests go to another source than its own, which isn't safe to use from two
     * threads (it closes itself when it ends, see Attempt#abandon)
     */
    private fun replacePrimary() {
        primary = factory.createDataSource()

        for (listener in listeners) {
            primary.addTransferListener(listener)
        }
    }

    /**
     * The request's URL on the stream's next host, which the stream moved to (see SabrNextHost): null for none
     */
    private fun getNextHostUrl(dataSpec: DataSpec): String? {
        val nextHost = nextHost ?: return null

        return try {
            nextHost.moveToNextHost(dataSpec.uri.toString())
        } catch (e: RuntimeException) {
            // Sent again where it was, as before
            Log.e(TAG, String.format("No next host: %s", e.message))
            null
        }
    }

    /**
     * A first try cut short, and the second's open: when the first answers before the second, cutting it was the wrong call
     */
    private class Cut {
        private var isSecondOpened = false
        private var isCancelled = false

        /**
         * The first try's URL, when the second went to the stream's next host: the move marked its media network failed (see
         * SabrCdnSelector#maybeAdvance)
         */
        private var movedFromUrl: String? = null

        @Synchronized
        fun onMoved(firstUrl: String) {
            movedFromUrl = firstUrl
        }

        @Synchronized
        fun onSecondOpened() {
            isSecondOpened = true
        }

        @Synchronized
        fun onCancelled() {
            isCancelled = true
        }

        /**
         * On the first try's thread, once it ended, cut short or not
         */
        @Synchronized
        fun onFirstEnded(isAnswered: Boolean, isAbandoned: Boolean) {
            if (!isAnswered || !isAbandoned || isSecondOpened || isCancelled) {
                return
            }

            Log.d(
                TAG,
                String.format(
                    "A request cut short answered before the one sent again: none cut short for %s ms",
                    CUTS_OFF_MS
                )
            )
            cutsOffUntilMs = SystemClock.elapsedRealtime() + CUTS_OFF_MS

            movedFromUrl?.let {
                // Its host answers, slowly: the next playbacks of this run don't skip it for half an hour (the stream stays where it
                // moved)
                GoogleVideoHosts.clearNetworkFailed(it)
            }
        }
    }

    /**
     * A source's open on a thread of its own, told as the load's (see CurrentLoad#getCurrentLoadable: the connections and openings of a start
     * name their load by it): told to the queue when it ends
     */
    private class Attempt private constructor(
        val source: DataSource,
        /**
         * Its answer is its first bytes too, read ahead: else its headers alone
         */
        val peeks: Boolean,
        private val cut: Cut,
        private val loadable: Loader.Loadable?,
        private val loadThread: Thread?
    ) {
        private val stateLock = ReentrantLock()
        var length = 0L
        var error: IOException? = null

        /**
         * Thrown as it was, as the source's own open would
         */
        var runtimeError: RuntimeException? = null

        /**
         * The first bytes of its body, read ahead once it opened (see #run): peekLength of them, RESULT_END_OF_INPUT for none, or the
         * error the read failed with
         */
        val peekBuffer = ByteArray(PEEK_BYTES)
        var peekLength = 0
        var peekError: IOException? = null

        @Volatile
        private var isOpened = false
        private var ended = false
        private var abandoned = false

        /**
         * The pool's thread it runs on, null till it runs
         */
        private var thread: Thread? = null

        /**
         * On the load's thread: its request is the load's, found by its thread when the load is canceled (e.g. OkHttp's call, see
         * CancelableCalls)
         */
        fun run(dataSpec: DataSpec, finished: LinkedBlockingQueue<Attempt>) {
            (stateLock).withLock {
                // Cancelled before it ran: nobody waits for it
                if (abandoned) {
                    ended = true
                    return
                }

                thread = Thread.currentThread()
            }

            CurrentLoad.setCurrentLoad(loadable, loadThread)

            try {
                length = source.open(dataSpec)
                isOpened = true

                // Answered is its first bytes too: its headers may come at once and its body be held (see the class's)
                if (peeks) {
                    try {
                        peekLength = source.read(peekBuffer, 0, peekBuffer.size)
                    } catch (e: IOException) {
                        peekError = e
                    }
                }
            } catch (e: IOException) {
                error = e
            } catch (e: RuntimeException) {
                runtimeError = e
            } catch (e: Exception) {
                // Thrown though not declared: OkHttp's Kotlin declares none. Interrupted by its cancel (see #cancel) while OkHttp raced its
                // IPv4 and IPv6 connects, its FastFallbackExchangeFinder#awaitTcpConnect threw InterruptedException, which ended the
                // pool's thread and the app (9M7RCJD9 #1). An interrupted open, as Cronet's.
                if (e is InterruptedException) {
                    Thread.currentThread().interrupt()
                    error = InterruptedIOException()
                } else {
                    error = IOException(e)
                }
            } finally {
                // The pool's thread runs another's next
                CurrentLoad.setCurrentLoad(null, null)
            }

            val isAbandoned: Boolean

            (stateLock).withLock {
                ended = true
                thread = null
                isAbandoned = abandoned

                if (isAbandoned) {
                    closeQuietly()
                }
            }

            cut.onFirstEnded(error == null && runtimeError == null && peekError == null, isAbandoned)
            finished.add(this)
        }

        /**
         * Its headers came (its open returned), whatever its body did
         */
        fun isOpened(): Boolean = isOpened

        /**
         * Not read: closed now if it ended, else when it does
         */
        fun abandon() {
            stateLock.withLock {
                // Once: closed once (see #cancel, after an abandon)
                if (abandoned) {
                    return
                }

                abandoned = true

                if (ended) {
                    closeQuietly()
                }
            }
        }

        /**
         * Not read, the load cancelled (e.g. a seek): its open is interrupted too. One that waits for its connection otherwise holds its
         * request and the pool's thread till the connect timeout: Cronet's (see CronetDataSource#open), which no call cancel reaches as
         * OkHttp's does (see CancelableCalls). The pool clears a leftover interrupt before its thread runs another.
         */
        fun cancel() {
            stateLock.withLock {
                abandon()

                if (!ended && thread != null) {
                    thread?.interrupt()
                }
            }
        }

        private fun closeQuietly() {
            try {
                source.close()
            } catch (e: IOException) {
                // Not read, nothing to keep
            } catch (e: RuntimeException) {
                // Not read, nothing to keep
            }
        }

        companion object {
            fun start(
                source: DataSource,
                dataSpec: DataSpec,
                finished: LinkedBlockingQueue<Attempt>,
                cut: Cut,
                peeks: Boolean
            ): Attempt {
                val attempt =
                    Attempt(source, peeks, cut, CurrentLoad.currentLoadable, CurrentLoad.currentLoadThread)
                SABR_INIT_EXECUTOR.execute { attempt.run(dataSpec, finished) }

                return attempt
            }
        }
    }

    companion object {
        private const val TAG = "SabrInitRetryDataSource"

        /**
         * The init requests of the starts that answered took 50-500 ms, 1-1.4 s on slow networks (4S77V21F, XA3TBZEF)
         */
        private const val FIRST_TRY_MS = 2_500L

        /**
         * How long no first try is cut short once one that was cut answered before the try after it (see Cut#onFirstEnded)
         */
        private const val CUTS_OFF_MS = 10 * 60_000L

        /**
         * Elapsed realtime till which no first try is cut short, 0 for none
         */
        @Volatile
        private var cutsOffUntilMs = 0L

        fun wrap(factory: DataSource.Factory): DataSource.Factory = DataSource.Factory { SabrInitRetryDataSource(factory, FIRST_TRY_MS) }

        @VisibleForTesting
        fun create(factory: DataSource.Factory, firstTryMs: Long): DataSource = SabrInitRetryDataSource(factory, firstTryMs)

        @VisibleForTesting
        fun resetCutsOff() {
            cutsOffUntilMs = 0
        }

        /**
         * Its init requests are POSTs flagged as such (see DefaultSabrChunkSource#newInitializationChunk)
         */
        @SuppressLint("WrongConstant") // Our own flags (see SabrChunkSource)
        private fun isInitRequest(dataSpec: DataSpec): Boolean =
            dataSpec.isFlagSet(SabrChunkSource.FLAG_INITIALIZATION) && dataSpec.httpMethod == DataSpec.HTTP_METHOD_POST

        /**
         * A track's first media request after a seek: a POST flagged as such (see DefaultSabrChunkSource#newMediaChunk)
         */
        @SuppressLint("WrongConstant")
        private fun isAfterSeekRequest(dataSpec: DataSpec): Boolean = dataSpec.isFlagSet(SabrChunkSource.FLAG_AFTER_SEEK) && dataSpec.httpMethod == DataSpec.HTTP_METHOD_POST
    }
}
