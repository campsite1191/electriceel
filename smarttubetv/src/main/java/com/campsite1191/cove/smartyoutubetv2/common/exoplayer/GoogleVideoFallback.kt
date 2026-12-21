package com.campsite1191.cove.smartyoutubetv2.common.exoplayer

import com.campsite1191.cove.smartyoutubetv2.sabr.GoogleVideoHosts

/**
 * The host a track's DASH requests go to, as the YouTube app moves them (21.44): the one given, then the fallback host
 * (r{fvip}---{mn[1]}), then the redirector, which answers with a redirect to a host that works (a GET only). One step per host
 * that doesn't answer, so all of them are tried in the loader's attempts before its error reaches the player (see
 * DashDefaultLoadErrorHandlingPolicy: an error is thrown at the 4th failure of a load in a row, the first retry is at once).<br></br>
 * A step holds for the track's next requests of the same media. A media network left is skipped for a while by every request
 * (see GoogleVideoHosts#markNetworkFailed), the SABR ones too. The redirector that doesn't answer either goes back to the given host
 * (see #onHostFailure). Not thread safe: a data source loads on one thread.
 */
class GoogleVideoFallback {
    private var mediaUrl: String? = null
    private var stepIndex = 0
    private var failures = 0

    /**
     * Back on the given host after the redirector failed too (see #onHostFailure): it's asked though its network was left
     */
    private var isBackFromRedirector = false

    /**
     * The URL to ask in place of the given one
     */
    fun resolve(url: String, isGet: Boolean): String {
        if (!GoogleVideoHosts.isSameMedia(url, mediaUrl)) {
            mediaUrl = url
            stepIndex = STEP_GIVEN
            failures = 0
            isBackFromRedirector = false
        }

        // Another track, or an earlier playback, left its network
        if (stepIndex == STEP_GIVEN && !isBackFromRedirector && GoogleVideoHosts.isNetworkFailed(url) &&
            GoogleVideoHosts.toFallbackUrl(url) != null
        ) {
            stepIndex = STEP_FALLBACK
            failures = 0
        }

        var result = if (stepIndex == STEP_REDIRECTOR && isGet) GoogleVideoHosts.toRedirectorUrl(url) else null

        if (result == null && stepIndex != STEP_GIVEN) {
            result = GoogleVideoHosts.toFallbackUrl(url)
        }

        return result ?: url
    }

    fun onSuccess() {
        failures = 0
    }

    /**
     * A request to the URL last resolved got no answer: no connection, or none in the read timeout.
     *
     * @return the URL the next request goes to, when it's another host's
     */
    fun onHostFailure(requestedUrl: String, isTimeout: Boolean, isGet: Boolean): String? {
        val mediaUrl = mediaUrl ?: return null

        failures += if (isTimeout) GIVEN_HOST_FAILURES else 1

        if (stepIndex == STEP_GIVEN && failures < GIVEN_HOST_FAILURES) {
            return null
        }

        // The last resort failed too: the given host again, not the redirector for the rest of the track. N3DNK9GZ #6: the redirector
        // resolved to localhost, its requests were refused 5 times over 46 s, and the track ran dry; the reload on the given host played
        // in 0.64 s.
        if (stepIndex == STEP_REDIRECTOR) {
            stepIndex = STEP_GIVEN
            failures = 0
            isBackFromRedirector = true

            return resolve(mediaUrl, isGet)
        }

        val nextStep = getNextStep(mediaUrl, stepIndex, isGet)

        if (nextStep == stepIndex) {
            return null
        }

        GoogleVideoHosts.markNetworkFailed(requestedUrl)
        stepIndex = nextStep
        failures = 0
        isBackFromRedirector = false

        return resolve(mediaUrl, isGet)
    }

    fun getStep(): Int = stepIndex

    companion object {
        const val STEP_GIVEN = 0
        const val STEP_FALLBACK = 1
        const val STEP_REDIRECTOR = 2

        /**
         * Failures in a row on the given host before the fallback host is asked: the retry of a quick failure (e.g. a connection
         * reset) costs nothing, a timeout counts as all of them, as it took seconds already. On the fallback host, one failure is enough.
         */
        const val GIVEN_HOST_FAILURES = 2

        private fun getNextStep(url: String, step: Int, isGet: Boolean): Int {
            val hasRedirector = isGet && GoogleVideoHosts.toRedirectorUrl(url) != null

            if (step == STEP_GIVEN && GoogleVideoHosts.toFallbackUrl(url) != null) {
                return STEP_FALLBACK
            }

            return if (step != STEP_REDIRECTOR && hasRedirector) STEP_REDIRECTOR else step
        }
    }
}
