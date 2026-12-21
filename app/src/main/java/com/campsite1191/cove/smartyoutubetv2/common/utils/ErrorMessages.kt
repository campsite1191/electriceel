package com.campsite1191.cove.smartyoutubetv2.common.utils

import android.net.Uri
import androidx.annotation.Nullable
import androidx.media3.datasource.HttpDataSource
import com.campsite1191.cove.media.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.media.googlecommon.common.helpers.NoAnswerException
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrStreamError
import java.io.IOException
import okhttp3.HttpUrl

/**
 * What the user is told of an error: why, and the host of the server it came from when it's known, e.g. "HTTP 429
 * (www.youtube.com)", "timed out (www.youtube.com)", "TLS failed (www.google.com)". Shared in a report it says which server failed;
 * seen on the screen, the user may know their network or proxy blocks it (N888ND4C: www.google.com failed TLS for days while YouTube
 * played; electriceel#157: a proxy refused YouTube's /next, and the end of each video waited for it for good, saying nothing).
 */
class ErrorMessages private constructor() {
    companion object {
        private const val NULL_RESULT_REASON = RxHelper.NULL_RESULT + ": "
        private const val MULTI_NULL_RESULT = "fromMultiNullable result is null"

        /**
         * Null for none. An error of the app's own (not a request's) is its message, as before.
         */
        @Nullable
        @JvmStatic
        fun describe(@Nullable error: Throwable?): String? {
            if (error == null) {
                return null
            }

            val message = error.message
            // A source that gave nothing, and why (see RxHelper#NULL_RESULT)
            val reason = getNullResultReason(message)

            if (reason != null) {
                return reason
            }

            // Its message is why and from where (see RetrofitHelper#takeNoAnswerReason)
            if (error is NoAnswerException) {
                return message
            }

            // The player's request, which knows its URL: googlevideo's media servers
            val player = describePlayerRequest(error)

            if (player != null) {
                return player
            }

            val connection = ConnectionErrors.describeWithHost(error)

            if (connection != null) {
                return connection
            }

            val sabrError = find(error, SabrStreamError::class.java)

            // E.g. "SABR server requested a player response reload (rr3---sn-4g5e6nzl.googlevideo.com)"
            if (sabrError != null) {
                val text = sabrError.message ?: sabrError.javaClass.simpleName
                return RetrofitHelper.withHost(text, sabrError.getHost())
            }

            val cause = error.cause

            // The network's, not one ConnectionErrors names (e.g. a ProtocolException), carried with its request's URL
            if (cause is IOException) {
                return RetrofitHelper.withHost(textOf(cause), ConnectionErrors.hostOf(error))
            }

            return message ?: error.javaClass.simpleName
        }

        /**
         * A source gave nothing (see RxHelper#NULL_RESULT), and no request of it failed: e.g. a section with nothing in it. One whose
         * request failed (an HTTP error, a refused connection) says why, and isn't empty.
         */
        @JvmStatic
        fun isEmptyResult(@Nullable error: Throwable?): Boolean {
            val message = error?.message

            return RxHelper.NULL_RESULT == message || MULTI_NULL_RESULT == message
        }

        /**
         * A source gave nothing (see RxHelper#NULL_RESULT), with or without why
         */
        @JvmStatic
        fun isNullResult(@Nullable error: Throwable?): Boolean {
            val message = error?.message

            return message != null && (message.startsWith(RxHelper.NULL_RESULT) || message.startsWith(MULTI_NULL_RESULT))
        }

        /**
         * Of a request to the URL that failed: the server's HTTP code or the connection's failure, and its host, e.g. "HTTP 404
         * (raw.githubusercontent.com)"
         *
         * @param httpCode the server's answer, -1 or 0 when none came
         */
        @JvmStatic
        fun describe(@Nullable error: Throwable?, @Nullable url: String?, httpCode: Int): String {
            val host = hostOf(url)
            val connection = ConnectionErrors.describe(error)

            if (connection != null) {
                return RetrofitHelper.withHost(connection, host)
            }

            if (httpCode >= 400) {
                return RetrofitHelper.withHost("HTTP $httpCode", host)
            }

            val described = if (error != null) textOf(error) else if (httpCode > 0) "HTTP $httpCode" else "no answer"

            return RetrofitHelper.withHost(described, host)
        }

        /**
         * A request's network failure with its URL, as OkHttpManager's (see ConnectionErrors#hostOf): what the user is told names the host,
         * e.g. "timed out (electriceel-data.cygnusx-1.org)". Not its query (keys, ids).
         */
        @JvmStatic
        fun withRequest(error: IOException, url: HttpUrl): IOException {
            return IOException("$error, request to " + url.newBuilder().query(null).fragment(null).build(), error)
        }

        /**
         * E.g. "www.youtube.com", null for none
         */
        @Nullable
        @JvmStatic
        fun hostOf(@Nullable url: String?): String? {
            if (url == null) {
                return null
            }

            return try {
                val host = Uri.parse(url).host
                if (host != null && host.isNotEmpty()) host else null
            } catch (e: RuntimeException) {
                null
            }
        }

        @Nullable
        private fun getNullResultReason(@Nullable message: String?): String? {
            if (message == null) {
                return null
            }

            val multiPrefix = "$MULTI_NULL_RESULT: "

            if (message.startsWith(NULL_RESULT_REASON)) {
                return message.substring(NULL_RESULT_REASON.length)
            }

            return if (message.startsWith(multiPrefix)) message.substring(multiPrefix.length) else null
        }

        /**
         * The player's request failed (see HttpDataSource#HttpDataSourceException): the server's HTTP code ("HTTP 403
         * (rr3---sn-4g5e6nzl.googlevideo.com)") or the connection's failure, with the host of its URL. "Response code: 403" didn't say
         * which server, and "Unable to connect to" gave the whole URL, signatures and all.
         */
        @Nullable
        private fun describePlayerRequest(error: Throwable): String? {
            val request = find(error, HttpDataSource.HttpDataSourceException::class.java) ?: return null

            val host = if (request.dataSpec != null && request.dataSpec.uri != null) request.dataSpec.uri.host else null

            if (request is HttpDataSource.InvalidResponseCodeException) {
                return RetrofitHelper.withHost("HTTP " + request.responseCode, host)
            }

            val connection = ConnectionErrors.describe(request)

            if (connection != null) {
                return RetrofitHelper.withHost(connection, host)
            }

            val cause = request.cause
            // Its own message when nothing caused it, e.g. "Invalid content type: text/html" (a captive portal's page): one with its URL
            // ("Unable to connect to") has a cause
            val text = if (cause != null) textOf(cause) else request.message ?: request.javaClass.simpleName

            return RetrofitHelper.withHost(text, host)
        }

        /**
         * E.g. "ProtocolException: unexpected end of stream": its class, then its message when it has one
         */
        private fun textOf(error: Throwable): String {
            val message = error.message

            return if (message != null) error.javaClass.simpleName + ": " + message else error.javaClass.simpleName
        }

        @Nullable
        private fun <T : Throwable> find(error: Throwable, type: Class<T>): T? {
            var cause: Throwable? = error

            while (cause != null) {
                if (type.isInstance(cause)) {
                    return type.cast(cause)
                }

                if (cause.cause === cause) {
                    break
                }

                cause = cause.cause
            }

            return null
        }
    }
}
