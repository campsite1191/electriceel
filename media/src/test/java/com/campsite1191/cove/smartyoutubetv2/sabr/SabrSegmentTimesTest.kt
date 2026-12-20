package com.campsite1191.cove.smartyoutubetv2.sabr

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 1K88X8R9 #1: a live seek's audio began 4.9 s past its target, and the chunks' own times, guessed when asked for, couldn't tell whether a
 * video segment was skipped. Each request's segment start, as its media header said, is taken once with its load's completion.
 */
class SabrSegmentTimesTest {
    @After
    fun tearDown() {
        SabrSegmentTimes.clearForTesting()
    }

    @Test
    fun aRequestsSegmentStartIsTakenOnce() {
        SabrSegmentTimes.put(URL + 3, 652_000)

        assertEquals(-1, SabrSegmentTimes.take(URL + 4))
        assertEquals(652_000, SabrSegmentTimes.take(URL + 3))
        assertEquals(-1, SabrSegmentTimes.take(URL + 3))
        assertEquals(-1, SabrSegmentTimes.take(null))
    }

    @Test
    fun noneKeptForAStartNotKnownOrNoRequest() {
        SabrSegmentTimes.put(URL + 3, -1)
        SabrSegmentTimes.put(null, 5_000)

        assertEquals(-1, SabrSegmentTimes.take(URL + 3))
    }

    /**
     * One not taken (its completion told to no one) doesn't pile up: the oldest go past the most
     */
    @Test
    fun theOldestAreDroppedPastTheMost() {
        for (i in 0..SabrSegmentTimes.MAX_REQUESTS) {
            SabrSegmentTimes.put(URL + i, i * 5_000L)
        }

        assertEquals(-1, SabrSegmentTimes.take(URL + 0))
        assertEquals(5_000, SabrSegmentTimes.take(URL + 1))
    }

    private companion object {
        private const val URL = "https://rr1---sn-a.googlevideo.com/videoplayback?sabr=1&rn="
    }
}
