package com.liskovsoft.appupdatechecker2.other.downloadmanager

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import android.util.Log
import androidx.annotation.Nullable
import com.liskovsoft.sharedutils.helpers.FileHelpers
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.sharedutils.okhttp.OkHttpManager
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.Source
import okio.buffer

import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import java.util.Random

/**
 * Progress listener example:
 * <pre>{@code
 * val progressListener = ProgressListener { bytesRead, contentLength, done ->
 *     println(bytesRead)
 *     println(contentLength)
 *     println(done)
 *     println("${100 * bytesRead / contentLength}% done")
 * }
 * request.setProgressListener(progressListener)
 * }</pre>
 */
class DownloadManager(context: Context?) {
    private val mContext: Context?
    private val mClient: OkHttpClient
    private var mRequest: MyRequest? = null
    private var mRequestId: Long = 0
    private var mResponseStream: InputStream? = null
    private var mTotalLen: Int = 0
    /**
     * Of the body, read to the file: as mTotalLen, but kept when the download is cut (see #isCut)
     */
    private var mReadBytes: Long = -1
    private var mIsCut: Boolean = false
    private var mResponseCode: Int = -1
    @field:Nullable
    private var mContentType: String? = null
    /**
     * Of the server's answer to the last request: the file's size, -1 when it didn't say
     */
    private var mContentLength: Long = -1
    private var mFileUri: Uri? = null
    /**
     * Why the download was cut (see #isCut), e.g. "25 KB/s or less after 60 s", null when it wasn't
     */
    @field:Nullable
    private var mCutReason: String? = null
    private val mHeaders: MutableMap<String, String> = HashMap()

    init {
        mContext = context
        mClient = createOkHttpClient()
        mHeaders.put("User-Agent", USER_AGENT)
        mHeaders.put("Accept", ACCEPT_CONTENT)
    }

    private fun doDownload() {
        if (!isNetworkAvailable()) {
            MessageHelpers.showMessage(mContext, "Internet connection not available!")
        }

        val url = mRequest!!.mDownloadUri!!.toString()

        Log.d(TAG, String.format("Starting download %s...", url))

        val response: Response? = OkHttpManager.instance().doRequest(url, mClient, mHeaders)

        if (response == null || response.body == null) {
            throw IllegalStateException("Error: bad response")
        }

        // What answered: a failed download's report tells a 404 or a captive portal's page from the network failing
        mResponseCode = response.code
        val contentType = response.body!!.contentType()
        mContentType = if (contentType != null) contentType.toString() else response.header("Content-Type")
        mContentLength = response.body!!.contentLength()

        mResponseStream = BufferedInputStream(response.body!!.byteStream())

        val spaceCheck = mRequest!!.mSpaceCheck
        if (spaceCheck != null) {
            try {
                spaceCheck.check(mContentLength)
            } catch (e: RuntimeException) {
                // Not read: its connection let go of
                FileHelpers.closeStream(mResponseStream)
                mResponseStream = null
                throw e
            }
        }

        if (mRequest!!.mDestinationUri != null) {
            // NOTE: actual downloading is happen when reading the stream to file
            mFileUri = streamToFile(mResponseStream, getDestination())
        }
    }

    private fun doDownload2() {
        if (!isNetworkAvailable()) {
            MessageHelpers.showMessage(mContext, "Internet connection not available!")
        }

        val url = mRequest!!.mDownloadUri!!.toString()

        val request = Request.Builder()
            .url(url)
            .build()

        for (tries in NUM_TRIES downTo 1) {
            try {
                val response = mClient.newCall(request).execute()
                if (!response.isSuccessful) throw IllegalStateException("Unexpected code $response")

                // NOTE: actual downloading is going here (while reading a stream)
                mResponseStream = ByteArrayInputStream(response.body!!.bytes())
                break // no exception is thrown - job is done
            } catch (ex: SocketTimeoutException) {
                if (tries == 1) // swallow num times
                    throw IllegalStateException(ex)
            } catch (ex: UnknownHostException) {
                if (tries == 1) // swallow num times
                    throw IllegalStateException(ex)
            } catch (ex: IOException) {
                throw IllegalStateException(ex)
            } catch (ex: RuntimeException) {
                throw IllegalStateException(ex)
            }
        }

    }

    private fun createOkHttpClient(): OkHttpClient {
        val intercept = Interceptor { chain ->
            val originalResponse = chain.proceed(chain.request())
            originalResponse.newBuilder().body(ProgressResponseBody(originalResponse.body, mRequest!!.mProgressListener)).build()
        }

        val builder = OkHttpManager.instance().client.newBuilder()
            .addNetworkInterceptor(intercept)

        return builder.build()
    }

    private fun streamToFile(input: InputStream?, destination: Uri?): Uri? {
        if (destination == null) {
            return null
        }

        var fos: FileOutputStream? = null

        try {
            val downStartTimeMs = System.currentTimeMillis()

            fos = FileOutputStream(destination.path!!)

            val buffer = ByteArray(1024)
            var len1: Int
            var totalLen = 0
            var parallelTried = false
            while (true) {
                len1 = input!!.read(buffer)
                if (len1 == -1) break
                totalLen += len1
                fos.write(buffer, 0, len1)

                val elapsedMs = System.currentTimeMillis() - downStartTimeMs

                if (!parallelTried && elapsedMs > PARALLEL_AFTER_MS) {
                    parallelTried = true

                    if (readRestInParallel(input, destination, totalLen.toLong(), downStartTimeMs)) {
                        return destination
                    }
                }

                val cutReason = describeCut(elapsedMs, totalLen.toLong())

                if (cutReason != null) {
                    // Oops. Downloading is taken too much time. Cancelling...
                    mReadBytes = totalLen.toLong()
                    mIsCut = true
                    mCutReason = cutReason
                    totalLen = 0
                    break
                }
            }

            if (!mIsCut) {
                mReadBytes = totalLen.toLong()
            }

            mTotalLen = totalLen
        } catch (ex: IOException) {
            throw IllegalStateException(ex)
        } finally {
            FileHelpers.closeStream(fos)
            FileHelpers.closeStream(input)
        }

        return destination
    }

    /**
     * The rest of the file read over several connections (see RangeDownloader), from where the one connection got to. It's tried once,
     * when the download has taken PARALLEL_AFTER_MS.
     *
     * @param input     the one connection's: let go of when the server answered a range with its bytes
     * @param readBytes written to the file by the one connection
     * @return whether the download ended here: done (see #getReadBytes), or cut (see #isCut). False when it isn't tried (the server
     * didn't say the file's size, or the rest is short) or can't be (the server doesn't answer ranges): the one connection goes on.
     * @throws IllegalStateException when even one connection of the last stage failed: the file has what was read, see #getReadBytes
     */
    private fun readRestInParallel(input: InputStream?, destination: Uri, readBytes: Long, downStartTimeMs: Long): Boolean {
        if (mContentLength <= 0 || mContentLength > Integer.MAX_VALUE || !RangeDownloader.worthSplitting(mContentLength - readBytes)) {
            return false
        }

        val parallelStartMs = System.currentTimeMillis()
        // One connection to each request (HTTP/1.1; HTTP/2 would carry all of them on one) and none of the progress interceptor's
        val client = OkHttpManager.instance().client.newBuilder()
            .protocols(Collections.singletonList(Protocol.HTTP_1_1))
            .build()
        val rest = RangeDownloader(
            client,
            mRequest!!.mDownloadUri!!.toString(),
            mHeaders,
            File(destination.path!!),
            mContentLength,
            RangeDownloader.Judge { writtenBytes, connections ->
                val nowMs = System.currentTimeMillis()
                val reason = describeParallelCut(nowMs - downStartTimeMs, nowMs - parallelStartMs, writtenBytes)

                if (reason != null) reason + " on " + connections + (if (connections == 1) " connection" else " connections") else null
            }
        )

        if (!rest.start(readBytes)) {
            Log.d(TAG, String.format("The server doesn't answer ranges, going on with one connection: %s", rest.getTrail()))
            return false
        }

        Log.d(TAG, String.format("Reading the last %s bytes of %s over %s connections after %s s", mContentLength - readBytes, mContentLength, RangeDownloader.CONNECTIONS[0], (parallelStartMs - downStartTimeMs) / 1_000L))
        // The server answers ranges: the one connection isn't needed any more
        FileHelpers.closeStream(input)

        val cutReason: String? = try {
            rest.finish()
        } catch (e: RuntimeException) {
            mReadBytes = readBytes + rest.getWritten()
            Log.d(TAG, String.format("The last connection failed (%s): %s", e.message, rest.getTrail()))
            // It has holes where the ranges that weren't read go
            FileHelpers.delete(destination.path!!)
            throw e
        }

        if (!rest.getTrail().isEmpty()) {
            Log.d(TAG, String.format("Connections that failed on the way: %s", rest.getTrail()))
        }

        if (cutReason != null) {
            mReadBytes = readBytes + rest.getWritten()
            mIsCut = true
            mCutReason = cutReason
            mTotalLen = 0
        } else {
            mReadBytes = mContentLength
            mTotalLen = mContentLength.toInt()
        }

        return true
    }

    private fun getDestination(): Uri? {
        if (mRequest!!.mDestinationUri != null) {
            return mRequest!!.mDestinationUri
        }

        val cacheDir = FileHelpers.getCacheDir(mContext)

        if (cacheDir == null) {
            return null
        }

        val outputFile = File(cacheDir, "tmp_file")
        return Uri.fromFile(outputFile)
    }

    fun enqueue(request: MyRequest?): Long {
        mFileUri = null
        mTotalLen = 0
        mReadBytes = -1
        mIsCut = false
        mResponseCode = -1
        mContentType = null
        mContentLength = -1
        mCutReason = null
        mRequest = request
        mRequestId = Random().nextLong()

        doDownload()

        return mRequestId
    }

    fun remove(downloadId: Long) {
        mClient.dispatcher.cancelAll()
    }

    fun getUriForDownloadedFile(requestId: Long): Uri? {
        if (mFileUri == null) {
            mFileUri = streamToFile(mResponseStream, getDestination())
        }

        return mFileUri
    }

    /**
     * Length in bytes of the file that obtained via {@link #getUriForDownloadedFile(long)}
     * @param requestId unique request id
     * @return length of the file in bytes
     */
    fun getSizeForDownloadedFile(requestId: Long): Int {
        return mTotalLen
    }

    fun getStreamForDownloadedFile(requestId: Long): InputStream? {
        return mResponseStream
    }

    /**
     * Of the server's answer to the last request, -1 when none came
     */
    fun getResponseCode(): Int {
        return mResponseCode
    }

    /**
     * Of the server's answer to the last request, null when none came or it had none
     */
    @Nullable
    fun getContentType(): String? {
        return mContentType
    }

    /**
     * Of the body written to the file (see MyRequest#setDestinationUri), -1 when none was: the bytes written when it was cut
     */
    fun getReadBytes(): Long {
        return mReadBytes
    }

    /**
     * The download to the file was stopped, by its pace or its time (see #getCutReason): its size is 0 (see #getSizeForDownloadedFile)
     */
    fun isCut(): Boolean {
        return mIsCut
    }

    /**
     * Why the download was cut (see #isCut): what it's told with. Null when it wasn't.
     */
    @Nullable
    fun getCutReason(): String? {
        return mCutReason
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager
                = mContext!!.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetworkInfo = connectivityManager.activeNetworkInfo
        return activeNetworkInfo != null && activeNetworkInfo.isConnected
    }

    private class ProgressResponseBody(
        private val responseBody: ResponseBody?,
        private val progressListener: ProgressListener?
    ) : ResponseBody() {

        private var bufferedSource: BufferedSource? = null

        override fun contentType(): MediaType? {
            return responseBody!!.contentType()
        }

        override fun contentLength(): Long {
            return responseBody!!.contentLength()
        }

        override fun source(): BufferedSource {
            if (bufferedSource == null) {
                bufferedSource = source(responseBody!!.source()).buffer()
            }
            return bufferedSource!!
        }

        private fun source(delegate: Source): Source {
            return object : ForwardingSource(delegate) {
                var totalBytesRead = 0L

                @Throws(IOException::class)
                override fun read(sink: Buffer, byteCount: Long): Long {
                    val bytesRead = super.read(sink, byteCount)

                    val listener = progressListener
                    if (listener == null) {
                        return bytesRead
                    }

                    // read() returns the number of bytes read, or -1 if this source is exhausted.
                    totalBytesRead += if (bytesRead != -1L) bytesRead else 0
                    listener.update(totalBytesRead, responseBody!!.contentLength(), bytesRead == -1L)
                    return bytesRead
                }
            }
        }
    }

    fun interface ProgressListener {
        fun update(bytesRead: Long, contentLength: Long, done: Boolean)
    }

    /**
     * Asked before the body is read: throws to refuse it, e.g. no room for the file (see AppDownloader)
     */
    fun interface SpaceCheck {
        /**
         * @param contentLength the size the server said, -1 when it didn't
         */
        fun check(contentLength: Long)
    }

    open class MyRequest(uri: Uri?) {
        internal val mDownloadUri: Uri? = uri
        internal var mDestinationUri: Uri? = null
        internal var mProgressListener: ProgressListener? = null
        internal var mSpaceCheck: SpaceCheck? = null

        open fun setDestinationUri(uri: Uri?) {
            mDestinationUri = uri
        }

        open fun setProgressListener(listener: ProgressListener?) {
            mProgressListener = listener
        }

        open fun setSpaceCheck(check: SpaceCheck?) {
            mSpaceCheck = check
        }
    }

    companion object {
        private const val TAG = "DownloadManager"
        private const val NUM_TRIES = 10
        /**
         * The longest a download to a file may take, whatever its pace (see #isToCut)
         */
        private const val MAX_DOWN_TIME_MS = 15 * 60 * 1_000L
        /**
         * A download is first judged by its pace this long after it began, and cut when it came slower than MIN_BYTES_PER_SECOND all in
         * all (see #isToCut): one that crawls, not one that's merely slow. It was cut at a minute whatever it had read: a 40 MB APK
         * never came on a line under 5.5 Mbps, and each try began at zero again. electriceel 5TPG8ZKT #1-#3 and HEXKTBTN #1 (China, 6-10 MB
         * read at 0.8-1.3 Mbps), ZN893J9B #111 (UK, 40.4 MB at 4.9 Mbps, a megabyte short), 7QTBFA8C #7 (India, 10.9 MB at 1.4 Mbps): six
         * downloads cut on four devices, every one still reading. A request that stops reading altogether ends on its read timeout.
         */
        private const val SLOW_DOWN_CHECK_MS = 60 * 1_000L
        private const val MIN_BYTES_PER_SECOND = 25 * 1024L
        /**
         * A download still going on one connection this long after it began reads the rest over several (see RangeDownloader), if the
         * server gave the file's size and answers ranges: the connections' paces may add up where the one's didn't make it. Where it
         * can't, the pace judgment above is the one connection's, as before. The judgment of the connections' pace is theirs, after the
         * same SLOW_DOWN_CHECK_MS (see #describeParallelCut).
         */
        private const val PARALLEL_AFTER_MS = 60 * 1_000L
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.114 Safari/537.36"
        private const val ACCEPT_CONTENT = "*/*"

        /**
         * The longest a download to a file may take (see #isCut)
         */
        @JvmStatic
        fun getMaxDownloadTimeMs(): Long {
            return MAX_DOWN_TIME_MS
        }

        /**
         * Why a download that has read so much in so long is cut (see #getCutReason), null when it goes on: it crawls (see SLOW_DOWN_CHECK_MS), or took
         * MAX_DOWN_TIME_MS. One that reads at a fair pace is left to end.
         */
        @JvmStatic
        @Nullable
        fun describeCut(elapsedMs: Long, readBytes: Long): String? {
            if (elapsedMs > MAX_DOWN_TIME_MS) {
                return "not done after " + MAX_DOWN_TIME_MS / 60_000L + " min"
            }

            if (elapsedMs > SLOW_DOWN_CHECK_MS && readBytes * 1_000L / elapsedMs < MIN_BYTES_PER_SECOND) {
                return "${MIN_BYTES_PER_SECOND / 1024L} KB/s or less after ${elapsedMs / 1_000L} s"
            }

            return null
        }

        /**
         * As #describeCut, for the download that went on over several connections (see #readRestInParallel): MAX_DOWN_TIME_MS is of the
         * whole download, and the pace is the connections' together over the time they've read, judged after SLOW_DOWN_CHECK_MS of
         * their own: they weren't cut at the one connection's minute.
         *
         * @param elapsedMs      since the download began
         * @param parallelMs     since the connections began
         * @param parallelBytes  written by the connections
         */
        @JvmStatic
        @Nullable
        fun describeParallelCut(elapsedMs: Long, parallelMs: Long, parallelBytes: Long): String? {
            if (elapsedMs > MAX_DOWN_TIME_MS) {
                return "not done after " + MAX_DOWN_TIME_MS / 60_000L + " min"
            }

            return describeCut(parallelMs, parallelBytes)
        }
    }
}
