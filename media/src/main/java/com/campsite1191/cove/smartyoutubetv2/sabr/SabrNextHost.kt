package com.campsite1191.cove.smartyoutubetv2.sabr


/**
 * Moves a SABR stream to its next host (see SabrManifest#maybeUseNextCdn) for a request of it that had no answer, not even its headers,
 * and that a data source sends again before the engine's timeouts (the app's SabrInitRetryDataSource). Given to the data source by the
 * chunk source whose requests it makes (see DefaultSabrChunkSource).
 */
interface SabrNextHost {
    /**
     * On the load's thread. The stream's next requests go to the host it moves to, the other track's too.
     *
     * @param unansweredUrl the URL of the request that had no answer
     * @return the request's URL on the host the stream moved to; null when it didn't move (no validated network, no other host, a URL
     * the stream doesn't know): it's sent again where it was
     */
    fun moveToNextHost(unansweredUrl: String): String?

    /**
     * A data source that sends a request with no answer again
     */
    interface Receiver {
        /**
         * @param nextHost of the stream whose requests it makes, null for none: sent again where they were
         */
        fun setNextHost(nextHost: SabrNextHost?)
    }
}
