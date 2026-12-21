package com.campsite1191.cove.smartyoutubetv2.common.exoplayer

import android.net.Uri
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.HttpDataSource.InvalidContentTypeException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.TransferListener
import com.campsite1191.cove.smartyoutubetv2.sabr.ValidatedNetwork
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException

/**
 * Asks a googlevideo host that doesn't answer on the hosts the YouTube app falls back to (see GoogleVideoFallback). For the DASH
 * requests: the SABR ones move with their manifest (see SabrCdnSelector), and the redirector can't take their POSTs.
 */
class GoogleVideoFallbackDataSource private constructor(private val upstream: DataSource) : DataSource {
    private val fallback = GoogleVideoFallback()
    private var requestedUrl: String? = null
    private var isGet = false

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val url = dataSpec.uri.toString()
        isGet = dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET
        requestedUrl = fallback.resolve(url, isGet)
        val requestedUrl = requestedUrl
        val requested = if (requestedUrl == url) dataSpec else dataSpec.withUri(Uri.parse(requestedUrl))

        return try {
            val result = upstream.open(requested)
            fallback.onSuccess()
            result
        } catch (e: IOException) {
            onError(e, true)
            throw e
        }
    }

    override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
        return try {
            upstream.read(buffer, offset, readLength)
        } catch (e: IOException) {
            onError(e, false)
            throw e
        }
    }

    override fun getUri(): Uri? = upstream.getUri()

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.getResponseHeaders()

    override fun close() {
        upstream.close()
    }

    private fun onError(error: IOException, isOpen: Boolean) {
        val requestedUrl = requestedUrl
        if (requestedUrl == null || Thread.currentThread().isInterrupted || !isHostFailure(error, isOpen)) {
            return
        }

        if (!ValidatedNetwork.isAvailable()) {
            // Offline: the failure says nothing about the host, don't leave it or mark its network failed
            Log.w(TAG, "No validated network, keeping the media host")
            return
        }

        // A timeout, or the server's own failure (see isServerError): left at once
        val nextUrl = fallback.onHostFailure(
            requestedUrl,
            hasCause(error, SocketTimeoutException::class.java) || isServerError(error),
            isGet
        )

        if (nextUrl != null) {
            Log.w(
                TAG,
                String.format(
                    "Media host %s didn't answer, the next request goes to %s",
                    Uri.parse(requestedUrl).host, Uri.parse(nextUrl).host
                )
            )
        }
    }

    companion object {
        private const val TAG = "GoogleVideoFallbackDataSource"

        @JvmStatic
        fun wrap(factory: DataSource.Factory): DataSource.Factory =
            DataSource.Factory { GoogleVideoFallbackDataSource(factory.createDataSource()) }

        /**
         * No answer from the host: no connection (refused, no route, unknown host, timed out), or none in the read timeout. Or its own
         * failure to serve the request, an HTTP 5xx (see isServerError). Not another answer it gave (e.g. a 403: every host refuses the
         * same URL), nor a load cancelled (the loader interrupts its thread).
         */
        @VisibleForTesting
        @JvmStatic
        fun isHostFailure(error: IOException, isOpen: Boolean): Boolean {
            if (isServerError(error)) {
                return true
            }

            if (error !is HttpDataSourceException ||
                error is InvalidResponseCodeException ||
                error is InvalidContentTypeException
            ) {
                return false
            }

            if (hasCause(error, SocketTimeoutException::class.java)) {
                return true
            }

            return isOpen && !hasCause(error, InterruptedIOException::class.java)
        }

        /**
         * The server answered it couldn't serve the request (HTTP 5xx, e.g. 503): the node failed to get the media, and another one may
         * have it. Q8RKTFP7 #2-#4: a video's audio answered 503 after 7.8 s, the same server was asked again, the same, and it played from
         * the redirector's server once two more requests had timed out; JAWT8HYC #4: a 503 on a video segment, then three timeouts of
         * 12, 22 and 33 s on the server that gave it.
         */
        private fun isServerError(error: IOException): Boolean {
            val response = error as? InvalidResponseCodeException ?: return false

            val code = response.responseCode

            return code in 500..599
        }

        private fun hasCause(error: Throwable, type: Class<out Throwable>): Boolean {
            var cause: Throwable? = error
            while (cause != null) {
                if (type.isInstance(cause)) {
                    return true
                }
                cause = cause.cause
            }

            return false
        }
    }
}
