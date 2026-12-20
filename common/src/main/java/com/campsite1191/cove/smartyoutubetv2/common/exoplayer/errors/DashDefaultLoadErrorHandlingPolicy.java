package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors;

import androidx.media3.common.C;
import androidx.media3.common.ParserException;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException;
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy;
import androidx.media3.exoplayer.upstream.Loader.UnexpectedLoaderException;

import java.io.FileNotFoundException;
import java.io.IOException;

public class DashDefaultLoadErrorHandlingPolicy extends DefaultLoadErrorHandlingPolicy {
    /**
     * Copied from the parent class!
     */
    @Override
    public FallbackSelection getFallbackSelectionFor(FallbackOptions fallbackOptions, LoadErrorInfo loadErrorInfo) {
        IOException exception = loadErrorInfo.exception;

        if (exception instanceof InvalidResponseCodeException) {
            int responseCode = ((InvalidResponseCodeException) exception).responseCode;

            if (responseCode == 404 // HTTP 404 Not Found.
                    || responseCode == 410) { // HTTP 410 Gone.
                return new FallbackSelection(FALLBACK_TYPE_TRACK, DEFAULT_TRACK_BLACKLIST_MS);
            }
        }

        return super.getFallbackSelectionFor(fallbackOptions, loadErrorInfo);
    }

    /**
     * Copied from the parent class!
     */
    @Override
    public long getRetryDelayMsFor(LoadErrorInfo loadErrorInfo) {
        IOException exception = loadErrorInfo.exception;
        int errorCount = loadErrorInfo.errorCount;
        // The media server refused the request (HTTP 401 or 403): sent again, it's refused again, as SABR's is (see
        // SabrDefaultLoadErrorHandlingPolicy). The retries at 0, 1 and 2 s only held the start: a refusing DASH client cost 3.4-5 s
        // before the next one played (RFH1606Q #47, #89-#91; N888ND4C #9-#15). The host fallback doesn't take an HTTP error either
        // (see GoogleVideoFallbackDataSource#isHostFailure): ErrorFixerController picks the fix.
        if (isRefusedResponse(exception)) {
            return C.TIME_UNSET; // fatal, no retry
        }

        return exception instanceof ParserException
                || exception instanceof FileNotFoundException
                || exception instanceof UnexpectedLoaderException
                ? C.TIME_UNSET
                : Math.min((errorCount - 1) * 1000, 5000);
    }

    /**
     * HTTP 401 or 403 (see SabrDefaultLoadErrorHandlingPolicy#isRefused, the same)
     */
    private static boolean isRefusedResponse(IOException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof InvalidResponseCodeException) {
                int responseCode = ((InvalidResponseCodeException) cause).responseCode;
                return responseCode == 401 || responseCode == 403;
            }
        }

        return false;
    }
}
