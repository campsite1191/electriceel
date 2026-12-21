package com.campsite1191.cove.smartyoutubetv2.sabr.manifest

import com.campsite1191.cove.smartyoutubetv2.sabr.GoogleVideoHosts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SabrCdnSelectorTest {
    @Before
    fun setUp() {
        GoogleVideoHosts.clearFailedNetworks()
    }

    @Test
    fun startsWithOriginalUrlAndAdvancesOnceToTheFvipHost() {
        val selector = SabrCdnSelector(PRIMARY_URL)

        assertEquals(PRIMARY_URL, selector.getCurrentUrl())
        assertTrue(selector.maybeAdvance(PRIMARY_URL))
        assertEquals(FALLBACK_URL, selector.getCurrentUrl())
        assertFalse(selector.maybeAdvance(FALLBACK_URL))
        assertEquals(FALLBACK_URL, selector.getCurrentUrl())
    }

    @Test
    fun failureOfARequestWithItsOwnParametersIsMatchedByHost() {
        val selector = SabrCdnSelector(PRIMARY_URL)

        assertTrue(selector.maybeAdvance(PRIMARY_URL + "&rn=7"))
        assertEquals(FALLBACK_URL, selector.getCurrentUrl())
    }

    @Test
    fun staleFailureRemainsRetryableAfterAnotherTrackAdvances() {
        val selector = SabrCdnSelector(PRIMARY_URL)

        assertTrue(selector.maybeAdvance(PRIMARY_URL))
        assertTrue(selector.maybeAdvance(PRIMARY_URL))
        assertEquals(FALLBACK_URL, selector.getCurrentUrl())
    }

    @Test
    fun onlyTheSecondNetworkIsUsedWhateverTheirCount() {
        val primary = "https://rr1---sn-primary.googlevideo.com/videoplayback?" +
            "mn=sn-primary%2Csn-secondary%2Csn-tertiary&fvip=2&sig=signed"
        val fallback = "https://r2---sn-secondary.googlevideo.com/videoplayback?" +
            "mn=sn-primary%2Csn-secondary%2Csn-tertiary&fvip=2&sig=signed&fallback_count=1"
        val selector = SabrCdnSelector(primary)

        assertTrue(selector.maybeAdvance(primary))
        assertEquals(fallback, selector.getCurrentUrl())
        assertFalse(selector.maybeAdvance(fallback))
        assertEquals(fallback, selector.getCurrentUrl())
    }

    @Test
    fun urlWithoutFvipHasNoFallback() {
        val url = "https://rr1---sn-primary.googlevideo.com/videoplayback?" +
            "mn=sn-primary%2Csn-secondary&sig=signed"
        val selector = SabrCdnSelector(url)

        assertFalse(selector.maybeAdvance(url))
        assertEquals(url, selector.getCurrentUrl())
    }

    @Test
    fun urlWithASingleNetworkHasNoFallback() {
        val url = "https://rr1---sn-primary.googlevideo.com/videoplayback?mn=sn-primary&fvip=4"
        val selector = SabrCdnSelector(url)

        assertFalse(selector.maybeAdvance(url))
        assertEquals(url, selector.getCurrentUrl())
    }

    @Test
    fun urlAlreadyOnTheFallbackHostHasNoFallback() {
        val url = "https://r4---sn-secondary.googlevideo.com/videoplayback?" +
            "mn=sn-primary%2Csn-secondary&fvip=4"
        val selector = SabrCdnSelector(url)

        assertFalse(selector.maybeAdvance(url))
        assertEquals(url, selector.getCurrentUrl())
    }

    @Test
    fun unrelatedHostDoesNotChangeSelection() {
        val selector = SabrCdnSelector(PRIMARY_URL)

        assertFalse(selector.maybeAdvance("https://redirect.googlevideo.com/videoplayback"))
        assertEquals(PRIMARY_URL, selector.getCurrentUrl())
    }

    @Test
    fun malformedCandidateIsIgnoredDuringFailureHandling() {
        val malformedUrl = "https://rr1---sn-primary.googlevideo.com/%"
        val selector = SabrCdnSelector(malformedUrl)

        assertFalse(selector.maybeAdvance(PRIMARY_URL))
        assertEquals(malformedUrl, selector.getCurrentUrl())
    }

    @Test
    fun newSelectorSkipsRecentlyFailedNetwork() {
        val first = SabrCdnSelector(PRIMARY_URL)
        assertTrue(first.maybeAdvance(PRIMARY_URL))

        // e.g. the engine was restarted: a new manifest is built from the same player response
        val second = SabrCdnSelector(PRIMARY_URL)

        assertEquals(FALLBACK_URL, second.getCurrentUrl())
    }

    @Test
    fun newSelectorSkipsANetworkTheDashRequestsMarkedFailed() {
        GoogleVideoHosts.markNetworkFailed("https://rr5---sn-primary.googlevideo.com/videoplayback?itag=137")

        assertEquals(FALLBACK_URL, SabrCdnSelector(PRIMARY_URL).getCurrentUrl())
    }

    /**
     * AWHPECZK: the fallback host failed too, while the first stayed skipped for half an hour. Every host failed: the first again.
     */
    @Test
    fun everyNetworkFailedStartsAgainFromTheFirst() {
        val first = SabrCdnSelector(PRIMARY_URL)
        assertTrue(first.maybeAdvance(PRIMARY_URL))
        GoogleVideoHosts.markNetworkFailed(FALLBACK_URL) // e.g. by the DASH requests

        val second = SabrCdnSelector(PRIMARY_URL)

        assertEquals(PRIMARY_URL, second.getCurrentUrl())
        assertFalse(GoogleVideoHosts.isNetworkFailed(PRIMARY_URL))
    }

    @Test
    fun theLastNetworkFailingTooMakesTheNextSelectionStartFromTheFirst() {
        val first = SabrCdnSelector(PRIMARY_URL)
        assertTrue(first.maybeAdvance(PRIMARY_URL))

        assertFalse(first.maybeAdvance(FALLBACK_URL)) // nothing left: the player's error handling goes on

        assertFalse(GoogleVideoHosts.isNetworkFailed(PRIMARY_URL))
        assertFalse(GoogleVideoHosts.isNetworkFailed(FALLBACK_URL))
        assertEquals(PRIMARY_URL, SabrCdnSelector(PRIMARY_URL).getCurrentUrl())
    }

    /**
     * The first one's skip ran out while the fallback host played: the fallback failing now leaves only itself skipped
     */
    @Test
    fun theLastNetworkFailingIsSkippedWhileTheFirstWorks() {
        val first = SabrCdnSelector(PRIMARY_URL)
        assertTrue(first.maybeAdvance(PRIMARY_URL))
        GoogleVideoHosts.clearNetworkFailed(PRIMARY_URL)

        assertFalse(first.maybeAdvance(FALLBACK_URL))

        assertTrue(GoogleVideoHosts.isNetworkFailed(FALLBACK_URL))
        assertEquals(PRIMARY_URL, SabrCdnSelector(PRIMARY_URL).getCurrentUrl())
    }

    @Test
    fun failedNetworkDoesNotAffectUnrelatedUrls() {
        val first = SabrCdnSelector(PRIMARY_URL)
        assertTrue(first.maybeAdvance(PRIMARY_URL))

        val other = "https://rr3---sn-other.googlevideo.com/videoplayback?" +
            "mn=sn-other%2Csn-secondary&fvip=4&sig=signed"

        assertEquals(other, SabrCdnSelector(other).getCurrentUrl())
    }

    private companion object {
        private const val PRIMARY_URL = "https://rr1---sn-primary.googlevideo.com/videoplayback?" +
            "mn=sn-primary%2Csn-secondary&fvip=4&sig=signed"
        private const val FALLBACK_URL = "https://r4---sn-secondary.googlevideo.com/videoplayback?" +
            "mn=sn-primary%2Csn-secondary&fvip=4&sig=signed&fallback_count=1"
    }
}
