package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors

import androidx.media3.common.C
import androidx.media3.common.ParserException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.Loader.UnexpectedLoaderException
import java.io.FileNotFoundException
import java.io.IOException

open class DashDefaultLoadErrorHandlingPolicy : DefaultLoadErrorHandlingPolicy() {
    /**
     * Copied from the parent class!
     */
    override fun getFallbackSelectionFor(
        fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
        loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
    ): LoadErrorHandlingPolicy.FallbackSelection? {
        val exception = loadErrorInfo.exception

        if (exception is InvalidResponseCodeException) {
            val responseCode = exception.responseCode

            if (responseCode == 404 // HTTP 404 Not Found.
                || responseCode == 410
            ) { // HTTP 410 Gone.
                return LoadErrorHandlingPolicy.FallbackSelection(
                    LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK,
                    TRACK_BLACKLIST_MS
                )
            }
        }

        return super.getFallbackSelectionFor(fallbackOptions, loadErrorInfo)
    }

    /**
     * Copied from the parent class!
     */
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val exception = loadErrorInfo.exception
        val errorCount = loadErrorInfo.errorCount
        // The media server refused the request (HTTP 401 or 403): sent again, it's refused again, as SABR's is (see
        // SabrDefaultLoadErrorHandlingPolicy). The retries at 0, 1 and 2 s only held the start: a refusing DASH client cost 3.4-5 s
        // before the next one played (RFH1606Q #47, #89-#91; N888ND4C #9-#15). The host fallback doesn't take an HTTP error either
        // (see GoogleVideoFallbackDataSource#isHostFailure): ErrorFixerController picks the fix.
        if (isRefusedResponse(exception)) {
            return C.TIME_UNSET // fatal, no retry
        }

        return if (exception is ParserException || exception is FileNotFoundException || exception is UnexpectedLoaderException) {
            C.TIME_UNSET
        } else {
            minOf((errorCount - 1) * 1000, 5000).toLong()
        }
    }

    private companion object {
        // The parent's DEFAULT_TRACK_BLACKLIST_MS, deprecated: this is the value it has
        const val TRACK_BLACKLIST_MS = 60_000L

        /**
         * HTTP 401 or 403 (see SabrDefaultLoadErrorHandlingPolicy#isRefused, the same)
         */
        fun isRefusedResponse(exception: IOException): Boolean {
            var cause: Throwable? = exception
            while (cause != null) {
                if (cause is InvalidResponseCodeException) {
                    val responseCode = cause.responseCode
                    return responseCode == 401 || responseCode == 403
                }
                cause = cause.cause
            }

            return false
        }
    }
}
