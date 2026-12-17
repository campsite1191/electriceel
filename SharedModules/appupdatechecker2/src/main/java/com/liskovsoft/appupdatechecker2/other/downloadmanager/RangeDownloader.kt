package com.liskovsoft.appupdatechecker2.other.downloadmanager

import androidx.annotation.Nullable

import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * The rest of a file read over several connections at once, each reading its own byte range of the one URL (an HTTP Range request),
 * after the first connection read the start of it alone (see DownloadManager#streamToFile). Where the pace is held down per
 * connection (by the server, or by the network for each of them), the connections' paces add up. electriceel 0X2AC3EJ #22-#45
 * (India): 26 tries of a 42 MB apk on one connection, each cut at a minute with 2-40 MB read at 34-602 KB/s, 456 MB read in all and
 * thrown away.
 * <p>
 * The connections are used in stages. The first stage reads with CONNECTIONS[0] of them. When a connection fails (it can't connect,
 * breaks or stalls, or the server answers a range with anything but its bytes, e.g. a 429 for too many connections) the stage ends,
 * and the next one reads what is left over the next of CONNECTIONS: 8, then 4, then 2, then 1. What a stage wrote is kept, so a
 * stage begins where the one before got to. A failure of the last stage is the download's failure.
 * <p>
 * The file is written at each range's own place (see FileChannel#write): the part before the first range was written by the caller
 * and is left as it is.
 */
internal class RangeDownloader(
    private val mClient: OkHttpClient,
    private val mUrl: String,
    private val mHeaders: Map<String, String>,
    private val mFile: File,
    private val mTotalBytes: Long,
    private val mJudge: Judge
) {
    /**
     * Whether the download is to be cut, asked every POLL_MS while a stage reads
     */
    fun interface Judge {
        /**
         * @param writtenBytes written by this class so far, not counting what the caller wrote before it
         * @param connections  of the stage reading now
         * @return why the download is cut, null to go on
         */
        @Nullable
        fun cutReason(writtenBytes: Long, connections: Int): String?
    }

    /**
     * One range of the file, read by one connection at a time
     */
    private class Slice(start: Long, end: Long) {
        val end: Long = end
        /**
         * The next byte to read: the range is done when it reaches end
         */
        @Volatile
        var pos: Long = start
        /**
         * Of the first range of the first stage, the answer it was asked with (see #start): read by the connection that takes the range
         */
        @field:Nullable
        var opened: Response? = null

        @Nullable
        fun takeOpened(): Response? {
            val response = opened
            opened = null
            return response
        }
    }

    /**
     * Each stage that failed, and the probe that did: "4 connections: HTTP 429 (host)"
     */
    private val mTrail: MutableList<String> = ArrayList()
    private val mWritten: AtomicLong = AtomicLong()
    private var mSlices: List<Slice>? = null
    private var mChannel: FileChannel? = null
    @Volatile
    private var mAbort: Boolean = false
    private var mStageError: AtomicReference<Exception?> = AtomicReference()
    /**
     * Every request made, of all stages: the first range's is made before the first stage, and cancelling a finished one does nothing
     */
    private val mCalls: MutableList<Call> = CopyOnWriteArrayList()
    private var mQueue: ConcurrentLinkedQueue<Slice> = ConcurrentLinkedQueue()
    @field:Nullable
    private var mCutReason: String? = null
    private var mPauseBetweenStagesMs: Long = PAUSE_BETWEEN_STAGES_MS

    /**
     * Asks for the first range, to know that the server answers ranges with their bytes before the caller lets go of the connection it
     * has: one that doesn't (it sends the whole file again, or fails) leaves the download as it was.
     *
     * @param from where the rest begins: the bytes the caller wrote
     * @return whether the server did. If it didn't, nothing was changed and the reason is in #getTrail.
     */
    fun start(from: Long): Boolean {
        val rest = ArrayList<LongArray>()
        rest.add(longArrayOf(from, mTotalBytes))
        mSlices = split(rest, CONNECTIONS[0])
        val first = mSlices!![0]

        try {
            first.opened = open(first.pos, first.end - 1L)
            return true
        } catch (e: IOException) {
            mTrail.add("ranges: " + e.message)
            mSlices = null
            return false
        } catch (e: RuntimeException) {
            mTrail.add("ranges: " + e.message)
            mSlices = null
            return false
        }
    }

    /**
     * Reads the rest, after #start answered true
     *
     * @return null when the whole file is written, else why the judge cut it
     * @throws IllegalStateException when the last stage failed too (the file is left as far as it got)
     */
    @Nullable
    fun finish(): String? {
        try {
            RandomAccessFile(mFile, "rw").use { file ->
                mChannel = file.channel
                var last: Exception? = null

                for (i in CONNECTIONS.indices) {
                    val connections = CONNECTIONS[i]

                    if (i > 0) {
                        pause()
                        mSlices = split(unfinished(), connections)
                    }

                    runStage(connections)

                    // Before the judge's cut: its look can come as the last connection ends, and a file that's whole isn't cut
                    if (unfinished().isEmpty()) {
                        if (mChannel!!.size() != mTotalBytes) {
                            throw IllegalStateException("Written " + mChannel!!.size() + " bytes of " + mTotalBytes)
                        }

                        return null
                    }

                    if (mCutReason != null) {
                        return mCutReason
                    }

                    val stageError = mStageError.get()
                    last = if (stageError != null) stageError else IllegalStateException("A connection ended before its range")
                    mTrail.add(connections.toString() + (if (connections == 1) " connection: " else " connections: ") + last.message)
                }

                // Its message as it is: it names the server (see #check, #wrap)
                throw if (last is RuntimeException) last else IllegalStateException(last?.message, last)
            }
        } catch (e: IOException) {
            throw IllegalStateException(e)
        }
    }

    /**
     * For tests: the wait between a failed stage and the next
     */
    fun setPauseBetweenStagesMs(pauseMs: Long) {
        mPauseBetweenStagesMs = pauseMs
    }

    private fun pause() {
        if (mPauseBetweenStagesMs <= 0) {
            return
        }

        try {
            Thread.sleep(mPauseBetweenStagesMs)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IllegalStateException("Interrupted", e)
        }
    }

    /**
     * Of what finish wrote
     */
    fun getWritten(): Long {
        return mWritten.get()
    }

    /**
     * Each stage that failed with why, in order, and the probe if it failed (see #start): for the log
     */
    fun getTrail(): List<String> {
        return mTrail
    }

    private fun runStage(connections: Int) {
        mAbort = false
        mStageError = AtomicReference()
        mQueue = ConcurrentLinkedQueue<Slice>(mSlices!!)

        val workers = Math.min(connections, mSlices!!.size)
        val pool = Executors.newFixedThreadPool(workers) { runnable ->
            val thread = Thread(runnable, "UpdateDownload")
            thread.isDaemon = true
            thread
        }

        for (i in 0 until workers) {
            pool.execute { work() }
        }

        pool.shutdown()

        try {
            while (!pool.awaitTermination(POLL_MS, TimeUnit.MILLISECONDS)) {
                if (mCutReason == null) {
                    mCutReason = mJudge.cutReason(mWritten.get(), connections)

                    if (mCutReason != null) {
                        abort()
                    }
                }
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            mStageError.compareAndSet(null, IllegalStateException("Interrupted"))
            abort()
            pool.shutdownNow()
        }

        // The first range's answer, if no connection took it
        for (slice in mSlices!!) {
            val response = slice.takeOpened()

            if (response != null) {
                response.close()
            }
        }
    }

    private fun work() {
        while (!mAbort) {
            val slice = mQueue.poll() ?: break

            try {
                read(slice)
            } catch (e: Exception) {
                fail(e)
                return
            }
        }
    }

    private fun fail(error: Exception) {
        // The first one is the stage's: the others are the cancelled connections', or the stage's end of it
        if (mStageError.compareAndSet(null, error)) {
            abort()
        }
    }

    private fun abort() {
        mAbort = true

        for (call in mCalls) {
            call.cancel()
        }
    }

    @Throws(IOException::class)
    private fun read(slice: Slice) {
        val opened = slice.takeOpened()
        val response = opened ?: open(slice.pos, slice.end - 1L)

        try {
            val url = response.request.url
            val input = response.body!!.byteStream()
            val buffer = ByteArray(BUFFER_BYTES)

            while (slice.pos < slice.end && !mAbort) {
                val read: Int

                try {
                    read = input.read(buffer, 0, Math.min(buffer.size.toLong(), slice.end - slice.pos).toInt())
                } catch (e: IOException) {
                    throw wrap(e, url)
                }

                if (read == -1) {
                    break
                }

                write(buffer, read, slice.pos)
                slice.pos += read.toLong()
                mWritten.addAndGet(read.toLong())
            }

            if (slice.pos < slice.end && !mAbort) {
                throw wrap(EOFException("Ended " + (slice.end - slice.pos) + " bytes short"), url)
            }
        } finally {
            response.close()
        }
    }

    @Throws(IOException::class)
    private fun write(buffer: ByteArray, length: Int, positionIn: Long) {
        val bytes = ByteBuffer.wrap(buffer, 0, length)
        var position = positionIn

        while (bytes.hasRemaining()) {
            position += mChannel!!.write(bytes, position)
        }
    }

    /**
     * Asks for the bytes of a range: the answer is one to read, with its status and what range it says it has checked
     */
    @Throws(IOException::class)
    private fun open(start: Long, endInclusive: Long): Response {
        val builder = Request.Builder().url(mUrl)

        for ((key, value) in mHeaders) {
            builder.header(key, value)
        }

        // The range is of the file's own bytes, not of a compressed copy of them
        val request = builder
            .header("Range", "bytes=$start-$endInclusive")
            .header("Accept-Encoding", "identity")
            .build()
        val call = mClient.newCall(request)
        mCalls.add(call)

        if (mAbort) {
            call.cancel()
        }

        val response: Response

        try {
            response = call.execute()
        } catch (e: IOException) {
            throw wrap(e, request.url)
        }

        try {
            check(response, start, endInclusive)
        } catch (e: IOException) {
            response.close()
            throw e
        } catch (e: RuntimeException) {
            response.close()
            throw e
        }

        return response
    }

    /**
     * Whether the server answered the range with its bytes: 206 and a Content-Range of this range of the same file. The host it names
     * is the server that answered.
     */
    @Throws(IOException::class)
    private fun check(response: Response, start: Long, endInclusive: Long) {
        val host = response.request.url.host

        if (response.code == 200) {
            // It sent the whole file: it doesn't do ranges
            throw IOException("HTTP 200, no ranges ($host)")
        }

        if (response.code != 206) {
            throw IOException("HTTP " + response.code + " ($host)")
        }

        val contentRange = response.header("Content-Range")
        val matcher: Matcher? = if (contentRange != null) CONTENT_RANGE.matcher(contentRange) else null

        if (matcher == null || !matcher.matches() || java.lang.Long.parseLong(matcher.group(1)) != start
            || java.lang.Long.parseLong(matcher.group(2)) > endInclusive
            || ("*" != matcher.group(3) && java.lang.Long.parseLong(matcher.group(3)) != mTotalBytes)
        ) {
            throw IOException("Not the range asked for ($host)")
        }
    }

    /**
     * What's left of the ranges: each that isn't done, from where it got to
     */
    private fun unfinished(): List<LongArray> {
        val rest = ArrayList<LongArray>()

        for (slice in mSlices!!) {
            if (slice.pos < slice.end) {
                rest.add(longArrayOf(slice.pos, slice.end))
            }
        }

        return rest
    }

    companion object {
        /**
         * How many connections each stage reads with: the next one is used after a stage's failure
         */
        @JvmField
        val CONNECTIONS: IntArray = intArrayOf(8, 4, 2, 1)
        /**
         * No range is smaller than this (but the last of a stretch), so a short rest isn't cut into requests that are mostly overhead
         */
        const val MIN_SLICE_BYTES: Long = 1024 * 1024L
        /**
         * A stage cuts what's left into this many ranges for each of its connections, so that a connection that finishes early takes
         * another range instead of waiting for the slowest one
         */
        private const val SLICES_PER_CONNECTION = 2
        private const val BUFFER_BYTES = 16 * 1024
        /**
         * How long a stage waits after the one before it failed: the server still counts the connections that were cut as open for a
         * moment, so the next stage's would be refused as too many again, and so would the one after it (a 429 for more than three at
         * once, tried on a local server: 8, 4, 2 and 1 connections all refused when each began at once)
         */
        private const val PAUSE_BETWEEN_STAGES_MS = 1_000L
        /**
         * How often the judge is asked while a stage reads
         */
        private const val POLL_MS = 250L
        private val CONTENT_RANGE: Pattern = Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+|\\*)")

        /**
         * Whether a rest of this many bytes is worth reading over several connections: a shorter one is left to the connection that read
         * the start
         */
        @JvmStatic
        fun worthSplitting(restBytes: Long): Boolean {
            return restBytes >= 2L * MIN_SLICE_BYTES
        }

        /**
         * An error of a request, named as the other requests of the app are (see OkHttpManager#doRequest): the URL without its query, so
         * what the user is told, and a report, has the server's host
         */
        private fun wrap(error: IOException, url: HttpUrl): IllegalStateException {
            return IllegalStateException("Interrupted OkHttp request to " + url.newBuilder().query(null).fragment(null).build(), error)
        }

        /**
         * Cuts stretches of the file (start, end exclusive) into the ranges of a stage
         */
        private fun split(stretches: List<LongArray>, connections: Int): List<Slice> {
            var rest = 0L

            for (stretch in stretches) {
                rest += stretch[1] - stretch[0]
            }

            val size = Math.max(MIN_SLICE_BYTES, (rest + (connections * SLICES_PER_CONNECTION).toLong() - 1L) / (connections * SLICES_PER_CONNECTION).toLong())
            val slices = ArrayList<Slice>()

            for (stretch in stretches) {
                var start = stretch[0]
                while (start < stretch[1]) {
                    var end = Math.min(stretch[1], start + size)

                    // A tail of half a range or less goes with the range before it
                    if (stretch[1] - end < size / 2L) {
                        end = stretch[1]
                    }

                    slices.add(Slice(start, end))
                    start = end
                }
            }

            return slices
        }
    }
}
