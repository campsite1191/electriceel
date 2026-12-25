package com.campsite1191.cove.playback.exoplayer

import com.campsite1191.cove.util.coroutines.cachedThreadPool
import android.annotation.SuppressLint
import android.net.Uri
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.upstream.Loader
import com.campsite1191.cove.playback.exoplayer.other.CurrentLoad
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The init chunks of the starts that answered took 60-450 ms, the slow server's 3 s (F0SVV9N8)
 */
private const val HEDGE_AFTER_MS = 1_500L

private val HEDGED_EXECUTOR = cachedThreadPool("HedgedOpen", isDaemon = true)

/**
 * A DASH init chunk that hasn't answered in a while is asked for again on another connection, and the first answer is read
 * (F0SVV9N8: two DASH starts waited 4 s, the read timeout, for a 3 KB init chunk the retry got in 95-298 ms). The first request isn't
 * cancelled: its answer may still come first, and the later one is closed. Only the requests flagged
 * [DataSpec.FLAG_INITIALIZATION]: small GETs a start waits for. Not SABR's: its requests carry the stream's state, and one sent
 * twice may put the stream out of step.
 */
class HedgedDataSource private constructor(
    private val factory: DataSource.Factory,
    private val hedgeAfterMs: Long
) : DataSource {
    private val listeners = ArrayList<TransferListener>()

    /**
     * Opened first, for every request: a source keeps the state of its host (see GoogleVideoFallbackDataSource)
     */
    private var primary: DataSource = factory.createDataSource()

    /**
     * The one read and closed, null when none is open
     */
    private var opened: DataSource? = null

    /**
     * Of the first request only: the one asked for again isn't counted twice (e.g. by the bandwidth meter)
     */
    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
        primary.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        if (!isHedged(dataSpec)) {
            opened = primary
            return primary.open(dataSpec)
        }

        val finished = LinkedBlockingQueue<Attempt>()
        val first = Attempt.start(primary, dataSpec, finished)
        var second: Attempt? = null
        var firstError: IOException? = null

        try {
            var done = finished.poll(hedgeAfterMs, TimeUnit.MILLISECONDS)

            if (done == null) {
                Log.d(TAG, String.format("No answer in %s ms: asking again on another connection", hedgeAfterMs))
                second = Attempt.start(factory.createDataSource(), dataSpec, finished)
            }

            var pending = if (second != null) 2 else 1

            while (pending > 0) {
                val attempt = done ?: finished.take()
                done = null
                pending--

                if (attempt.error == null) {
                    return onAnswer(attempt, first, second)
                }

                if (attempt === first) {
                    firstError = attempt.error
                }

                // A fast failure is an answer (e.g. a 403): not asked again
                if (second == null) {
                    break
                }
            }
        } catch (e: InterruptedException) {
            // The load was cancelled: they close when they end
            first.abandon()
            second?.abandon()
            replacePrimaryIfOpening(first)
            opened = null
            Thread.currentThread().interrupt()
            throw InterruptedIOException()
        }

        // Both failed: the first's error, its source closed by the caller (see DataSource#close)
        second?.abandon()
        opened = primary
        throw firstError ?: checkNotNull(second?.error)
    }

    override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
        val opened = opened ?: throw IOException("Not opened")

        return opened.read(buffer, offset, readLength)
    }

    override fun getUri(): Uri? = opened?.getUri()

    override fun getResponseHeaders(): Map<String, List<String>> = opened?.responseHeaders ?: primary.responseHeaders

    override fun close() {
        val opened = opened
        this.opened = null

        opened?.close()
    }

    private fun onAnswer(winner: Attempt, first: Attempt, second: Attempt?): Long {
        val loser = if (winner === first) second else first

        loser?.abandon()

        if (winner !== first) {
            Log.d(TAG, "The request asked again answered first")
            replacePrimaryIfOpening(first)
        }

        opened = winner.source

        return winner.length
    }

    /**
     * The first request still opening on its thread: the next requests go to another source than its own, which isn't safe to use from
     * two threads (it closes itself when it ends, see Attempt#abandon)
     */
    private fun replacePrimaryIfOpening(first: Attempt) {
        if (first.isEnded()) {
            return
        }

        primary = factory.createDataSource()

        for (listener in listeners) {
            primary.addTransferListener(listener)
        }
    }

    /**
     * A source's open on a thread of its own, told as the load's (see CurrentLoad#getCurrentLoadable: the requests in flight a stall tells of,
     * the connections and openings of a start, a canceled load's OkHttp call, are found by it): told to the queue when it ends
     */
    private class Attempt private constructor(
        val source: DataSource,
        private val loadable: Loader.Loadable?,
        private val loadThread: Thread?
    ) {
        private val stateLock = ReentrantLock()
        var length = 0L
        var error: IOException? = null
        private var ended = false
        private var abandoned = false

        /**
         * On the load's thread
         */
        fun run(dataSpec: DataSpec, finished: LinkedBlockingQueue<Attempt>) {
            CurrentLoad.setCurrentLoad(loadable, loadThread)

            try {
                length = source.open(dataSpec)
            } catch (e: IOException) {
                error = e
            } catch (e: RuntimeException) {
                error = IOException(e)
            } finally {
                // The pool's thread runs another's next
                CurrentLoad.setCurrentLoad(null, null)
            }

            (stateLock).withLock {
                ended = true

                if (abandoned) {
                    closeQuietly()
                }
            }

            finished.add(this)
        }

        fun isEnded(): Boolean = stateLock.withLock { ended }

        /**
         * Not read: closed now if it ended, else when it does
         */
        fun abandon() {
            stateLock.withLock {
                abandoned = true

                if (ended) {
                    closeQuietly()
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
            fun start(source: DataSource, dataSpec: DataSpec, finished: LinkedBlockingQueue<Attempt>): Attempt {
                val attempt = Attempt(source, CurrentLoad.currentLoadable, CurrentLoad.currentLoadThread)
                HEDGED_EXECUTOR.execute { attempt.run(dataSpec, finished) }

                return attempt
            }
        }
    }

    companion object {
        private const val TAG = "HedgedDataSource"

        fun wrap(factory: DataSource.Factory): DataSource.Factory = DataSource.Factory { HedgedDataSource(factory, HEDGE_AFTER_MS) }

        @VisibleForTesting
        fun create(factory: DataSource.Factory, hedgeAfterMs: Long): DataSource = HedgedDataSource(factory, hedgeAfterMs)

        @SuppressLint("WrongConstant") // Our own flag (see SabrChunkSource)
        private fun isHedged(dataSpec: DataSpec): Boolean =
            dataSpec.isFlagSet(com.campsite1191.cove.media.sabr.SabrChunkSource.FLAG_INITIALIZATION) &&
                dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET
    }
}
