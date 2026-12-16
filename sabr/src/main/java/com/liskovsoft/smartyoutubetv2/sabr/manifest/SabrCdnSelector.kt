package com.liskovsoft.smartyoutubetv2.sabr.manifest

import androidx.annotation.Nullable
import com.liskovsoft.smartyoutubetv2.sabr.GoogleVideoHosts
import java.util.ArrayList

/**
 * Selects the host of a signed SABR URL: the one given, then the fallback host the YouTube app switches to
 * (see GoogleVideoHosts#toFallbackUrl). Never the redirector: SABR requests are POSTs, which a redirect turns into GETs.
 */
internal class SabrCdnSelector(@Nullable initialUrl: String?) {
    private val candidateUrls: MutableList<String> = ArrayList()
    private var selectedIndex = 0

    init {
        if (initialUrl != null) {
            candidateUrls.add(initialUrl)

            val fallbackUrl = GoogleVideoHosts.toFallbackUrl(initialUrl)

            if (fallbackUrl != null) {
                candidateUrls.add(fallbackUrl)
            }

            skipFailedNetworks()
        }
    }

    @Synchronized
    @Nullable
    fun getCurrentUrl(): String? {
        return if (candidateUrls.isEmpty()) null else candidateUrls[selectedIndex]
    }

    /**
     * Advances after a failure on the current network. If another track already
     * advanced, a stale failure from an earlier network remains retryable.
     */
    @Synchronized
    fun maybeAdvance(@Nullable failedUrl: String?): Boolean {
        val failedIndex = findCandidateIndex(failedUrl)

        if (failedIndex < 0 || failedIndex > selectedIndex) {
            return false
        }

        if (failedIndex < selectedIndex) {
            return true
        }

        GoogleVideoHosts.markNetworkFailed(failedUrl)

        if (selectedIndex + 1 >= candidateUrls.size) {
            // The last one failed too: with every host failed, the next selection starts again from the first (see
            // skipFailedNetworks). Before, the first stayed skipped for half an hour, and the next playbacks went to the one that
            // failed last (AWHPECZK).
            forgetFailuresIfAllFailed()
            return false
        }

        selectedIndex++
        return true
    }

    private fun skipFailedNetworks() {
        // Every host failed lately (e.g. the DASH requests' marks): the first one again
        if (forgetFailuresIfAllFailed()) {
            return
        }

        // Keep the last candidate as a fallback even if it failed too.
        while (selectedIndex + 1 < candidateUrls.size
                && GoogleVideoHosts.isNetworkFailed(candidateUrls[selectedIndex])) {
            selectedIndex++
        }
    }

    /**
     * @return whether every host had failed: none is skipped then
     */
    private fun forgetFailuresIfAllFailed(): Boolean {
        for (url in candidateUrls) {
            if (!GoogleVideoHosts.isNetworkFailed(url)) {
                return false
            }
        }

        for (url in candidateUrls) {
            GoogleVideoHosts.clearNetworkFailed(url)
        }

        return true
    }

    private fun findCandidateIndex(@Nullable url: String?): Int {
        val failedHost = GoogleVideoHosts.getHost(url)

        if (failedHost == null) {
            return -1
        }

        for (i in candidateUrls.indices) {
            val candidateHost = GoogleVideoHosts.getHost(candidateUrls[i])

            if (candidateHost != null && candidateHost.equals(failedHost, ignoreCase = true)) {
                return i
            }
        }

        return -1
    }
}
