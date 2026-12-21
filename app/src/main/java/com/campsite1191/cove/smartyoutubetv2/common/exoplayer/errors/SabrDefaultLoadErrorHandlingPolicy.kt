package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors

import android.util.Log
import androidx.media3.common.C
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.PoTokenError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrBackoffError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrProtocolError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrReloadPlayerError
import com.campsite1191.cove.sharedutils.helpers.Helpers

class SabrDefaultLoadErrorHandlingPolicy : DashDefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long {
        val exception = loadErrorInfo.exception
        val errorCount = loadErrorInfo.errorCount
        if (Helpers.contains(exception.message, "Wait 5 sec")) {
            return 5_000
        }

        // The media server refused the request: sent again, it's refused again. Retried at up to 5 s apart, it never failed (CX17FXZW
        // #1-#4: HTTP 401 7 times a minute, the poToken's attestation pending, till the user restarted the app, and again after it).
        // ErrorFixerController picks the fix: another client, or a reload.
        if (isRefused(exception)) {
            Log.e(TAG, "${exception.message}, errorCount: $errorCount")
            return C.TIME_UNSET // fatal, no retry. Propagate to ErrorFixerController
        }

        when (val cause = exception.cause) {
            // The server asked for a fresh player response, and no new session could be swapped in (see
            // DefaultSabrChunkSource#onChunkLoadError). Retrying the same request is pointless -
            // it just hammers the server. Make the error fatal so the app reloads the video.
            is SabrReloadPlayerError -> {
                Log.e(TAG, "Player response reload requested, errorCount: $errorCount")
                return C.TIME_UNSET // fatal, no retry. Propagate to ErrorFixerController
            }
            // The server sent NextRequestPolicy.backoff_time_ms instead of media. Wait it out
            // rather than re-requesting at full speed.
            is SabrBackoffError -> {
                Log.d(TAG, "Honouring SABR backoff: ${cause.backoffMs} ms, errorCount: $errorCount")
                return C.TIME_UNSET // fatal, no retry. Propagate to ErrorFixerController
            }
            // The server won't send media past its grace period with this poToken (attestation required, or still pending). Retrying
            // with the same one is pointless.
            is PoTokenError -> {
                Log.e(TAG, "No media past the grace period, poToken: ${cause.status}, errorCount: $errorCount")
                return C.TIME_UNSET // fatal, no retry. Propagate to ErrorFixerController
            }
            // The server refused the request with a SabrError. The same request gets the same answer.
            is SabrProtocolError -> {
                Log.e(TAG, "${cause.message}, errorCount: $errorCount")
                return C.TIME_UNSET // fatal, no retry. Propagate to ErrorFixerController
            }
        }

        return super.getRetryDelayMsFor(loadErrorInfo)
    }

    companion object {
        private const val TAG = "SabrDefaultLoadErrorHandlingPolicy"

        /**
         * HTTP 401 or 403: not allowed with this request (e.g. its poToken), not a failure on the way
         */
        fun isRefused(error: Throwable?): Boolean {
            var cause: Throwable? = error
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
