package com.campsite1191.cove.playback.exoplayer

import com.campsite1191.cove.media.sabr.GoogleVideoHosts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GoogleVideoFallbackTest {
    private lateinit var mFallback: GoogleVideoFallback

    @Before
    fun setUp() {
        GoogleVideoHosts.clearFailedNetworks()
        mFallback = GoogleVideoFallback()
    }

    @Test
    fun givenHostIsRetriedOnceAfterAQuickFailure() {
        assertEquals(GIVEN, mFallback.resolve(GIVEN, GET))
        assertNull(mFallback.onHostFailure(GIVEN, QUICK, GET))
        assertEquals(GIVEN, mFallback.resolve(GIVEN, GET))
        assertFalse(GoogleVideoHosts.isNetworkFailed(GIVEN))
    }

    @Test
    fun everyHostIsTriedInTheLoadersFourAttempts() {
        val requested = arrayOfNulls<String>(4)

        for (attempt in requested.indices) {
            requested[attempt] = mFallback.resolve(GIVEN, GET)
            mFallback.onHostFailure(requested[attempt]!!, QUICK, GET)
        }

        assertEquals(GIVEN, requested[0])
        assertEquals(GIVEN, requested[1])
        assertEquals(FALLBACK, requested[2])
        assertEquals(REDIRECTOR, requested[3])
        // N3DNK9GZ #6: the redirector resolved to localhost and was refused 5 times over 46 s. Failing too, it gives the given host back,
        // its network left or not.
        assertEquals(GIVEN, mFallback.resolve(GIVEN, GET))
        assertTrue(GoogleVideoHosts.isNetworkFailed(GIVEN))

        mFallback.onHostFailure(GIVEN, QUICK, GET)
        mFallback.onHostFailure(GIVEN, QUICK, GET)
        assertEquals(FALLBACK, mFallback.resolve(GIVEN, GET))
    }

    @Test
    fun timeoutLeavesTheGivenHostAtOnce() {
        mFallback.resolve(GIVEN, GET)

        assertEquals(FALLBACK, mFallback.onHostFailure(GIVEN, TIMEOUT, GET))
        assertEquals(FALLBACK, mFallback.resolve(GIVEN, GET))
    }

    @Test
    fun leftNetworksAreMarkedFailed() {
        mFallback.resolve(GIVEN, GET)
        mFallback.onHostFailure(GIVEN, TIMEOUT, GET)

        assertTrue(GoogleVideoHosts.isNetworkFailed(GIVEN))
        assertFalse(GoogleVideoHosts.isNetworkFailed(FALLBACK))

        mFallback.resolve(GIVEN, GET)
        assertEquals(REDIRECTOR, mFallback.onHostFailure(FALLBACK, QUICK, GET))
        assertTrue(GoogleVideoHosts.isNetworkFailed(FALLBACK))
    }

    @Test
    fun successResetsTheCount() {
        mFallback.resolve(GIVEN, GET)
        mFallback.onHostFailure(GIVEN, QUICK, GET)
        mFallback.resolve(GIVEN, GET)
        mFallback.onSuccess()
        mFallback.resolve(GIVEN, GET)

        assertNull(mFallback.onHostFailure(GIVEN, QUICK, GET))
        assertEquals(GIVEN, mFallback.resolve(GIVEN, GET))
    }

    @Test
    fun postNeverGoesToTheRedirector() {
        mFallback.resolve(GIVEN, POST)
        assertEquals(FALLBACK, mFallback.onHostFailure(GIVEN, TIMEOUT, POST))
        mFallback.resolve(GIVEN, POST)

        assertNull(mFallback.onHostFailure(FALLBACK, QUICK, POST))
        assertEquals(FALLBACK, mFallback.resolve(GIVEN, POST))
        assertEquals(GoogleVideoFallback.STEP_FALLBACK, mFallback.getStep())
    }

    @Test
    fun urlWithoutFvipGoesToTheRedirector() {
        val url = "https://rr1---sn-given.googlevideo.com/videoplayback?itag=137&sig=AB"
        mFallback.resolve(url, GET)
        mFallback.onHostFailure(url, QUICK, GET)
        mFallback.resolve(url, GET)

        assertEquals(
            "https://redirector.googlevideo.com/videoplayback?itag=137&sig=AB&cmo=pf%3D1",
            mFallback.onHostFailure(url, QUICK, GET)
        )
    }

    @Test
    fun postWithoutFvipStaysAndMarksNothing() {
        val url = "https://rr1---sn-given.googlevideo.com/videoplayback?itag=137&sig=AB"
        mFallback.resolve(url, POST)

        assertNull(mFallback.onHostFailure(url, TIMEOUT, POST))
        assertEquals(url, mFallback.resolve(url, POST))
        assertFalse(GoogleVideoHosts.isNetworkFailed(url))
    }

    @Test
    fun otherHostsAreUntouched() {
        val url = "https://example.com/video.mp4"
        mFallback.resolve(url, GET)

        assertNull(mFallback.onHostFailure(url, TIMEOUT, GET))
        assertEquals(url, mFallback.resolve(url, GET))
    }

    @Test
    fun stepHoldsForTheSameMediasNextRequests() {
        mFallback.resolve(GIVEN, GET)
        mFallback.onHostFailure(GIVEN, TIMEOUT, GET)

        assertEquals(FALLBACK.replace("&fallback_count=1", "&rn=2&fallback_count=1"), mFallback.resolve("$GIVEN&rn=2", GET))
    }

    @Test
    fun anotherMediaOfALeftNetworkStartsOnItsFallbackHost() {
        mFallback.resolve(GIVEN, GET)
        mFallback.onHostFailure(GIVEN, TIMEOUT, GET)
        mFallback.resolve(GIVEN, GET)
        mFallback.onHostFailure(FALLBACK, QUICK, GET) // on the redirector now

        val audio = GIVEN.replace("itag=137", "itag=140").replace("sig=AB", "sig=CD")

        assertEquals(FALLBACK.replace("itag=137", "itag=140").replace("sig=AB", "sig=CD"), mFallback.resolve(audio, GET))
    }

    @Test
    fun anotherTracksLeftNetworkIsSkipped() {
        GoogleVideoHosts.markNetworkFailed(GIVEN)

        assertEquals(FALLBACK, mFallback.resolve(GIVEN, GET))
    }

    @Test
    fun anotherMediaOfAnotherNetworkStartsOnItsGivenHost() {
        mFallback.resolve(GIVEN, GET)
        mFallback.onHostFailure(GIVEN, TIMEOUT, GET)

        val other = "https://rr2---sn-other.googlevideo.com/videoplayback?itag=137&mn=sn-other%2Csn-second&fvip=3&sig=EF"

        assertEquals(other, mFallback.resolve(other, GET))
    }

    private companion object {
        private const val GIVEN =
            "https://rr1---sn-given.googlevideo.com/videoplayback?itag=137&mn=sn-given%2Csn-second&fvip=3&sig=AB"
        private const val FALLBACK =
            "https://r3---sn-second.googlevideo.com/videoplayback?itag=137&mn=sn-given%2Csn-second&fvip=3&sig=AB" +
                "&fallback_count=1"
        private const val REDIRECTOR =
            "https://redirector.googlevideo.com/videoplayback?itag=137&mn=sn-given%2Csn-second&fvip=3&sig=AB" +
                "&cmo=pf%3D1"
        private const val GET = true
        private const val POST = false
        private const val QUICK = false
        private const val TIMEOUT = true
    }
}
