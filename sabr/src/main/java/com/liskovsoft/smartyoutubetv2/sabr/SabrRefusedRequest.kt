package com.liskovsoft.smartyoutubetv2.sabr

import androidx.annotation.Nullable
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import java.util.ArrayDeque

/**
 * The last requests SABR's media server refused with HTTP 401 or 403 (see DefaultSabrChunkSource#onChunkLoadError): what it asked for
 * and how old its session was, kept with the error it came as. A SabrProtocolError carries them itself (see
 * SabrProtocolError#setRequest), a response code can't: the app finds them by the error the player fails with. WVE7ZKDD #1, #2: a 403
 * on a rewind 87 s into the session, and whether the seek or a server change drew it couldn't be told.
 */
class SabrRefusedRequest private constructor(
    private val error: InvalidResponseCodeException,
    /**
     * What it asked for (see SabrManifest#describeRequest), null when not known
     */
    @Nullable @JvmField val request: String?,
    /**
     * How long before the session in use had been swapped in (see SabrManifest#getSessionAgeMs), -1 for the stream's first one
     */
    @JvmField val sessionAgeMs: Long
) {
    companion object {
        /**
         * The tracks' refusals come together (SGGRGQBK #3: the video and the audio init 403 within 3 ms): the one the player's error is
         * of isn't always the last, and the error told nothing of its request. The last few are kept.
         */
        private const val MAX_KEPT = 4
        private val sKept = ArrayDeque<SabrRefusedRequest>()

        /**
         * A load of the track failed: kept when its server refused it
         */
        @JvmName("onLoadError")
        @JvmStatic
        internal fun onLoadError(error: Throwable?, @Nullable request: String?, sessionAgeMs: Long) {
            val refusal = findRefusal(error)

            if (refusal != null) {
                synchronized(sKept) {
                    sKept.addLast(SabrRefusedRequest(refusal, request, sessionAgeMs))

                    while (sKept.size > MAX_KEPT) {
                        sKept.removeFirst()
                    }
                }
            }
        }

        /**
         * Of the refusal the error is, or came from: null when it's none, or none of the last ones kept
         */
        @Nullable
        @JvmStatic
        fun of(@Nullable error: Throwable?): SabrRefusedRequest? {
            val kept: List<SabrRefusedRequest>

            synchronized(sKept) {
                kept = ArrayList(sKept)
            }

            var cause = error
            while (cause != null) {
                for (i in kept.indices.reversed()) {
                    if (cause === kept[i].error) {
                        return kept[i]
                    }
                }

                if (cause.cause === cause) {
                    break
                }

                cause = cause.cause
            }

            return null
        }

        @Nullable
        private fun findRefusal(error: Throwable?): InvalidResponseCodeException? {
            var cause = error
            while (cause != null) {
                if (cause is InvalidResponseCodeException) {
                    val code = cause.responseCode
                    return if (code == 401 || code == 403) cause else null
                }

                if (cause.cause === cause) {
                    break
                }

                cause = cause.cause
            }

            return null
        }

        /**
         * For the tests: none kept
         */
        @JvmStatic
        fun resetForTesting() {
            synchronized(sKept) {
                sKept.clear()
            }
        }
    }
}
