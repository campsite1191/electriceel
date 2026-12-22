package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.youtubeapi.videoinfo.SabrLiveHead
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A live stream's dash info from its SABR stream's head: the same as from a format URL's headers, which say the same numbers (seen on
 * the emulator, 2026-11-15: a 5 h stream, a 23-day one, a 2 s segment one)
 */
class DashInfoSabrTest {
    /**
     * ROboUHfPUrU: X-Head-Seqnum, X-Head-Time-Millis and X-Walltime-Ms, and LiveMetadata's head_sequence_number,
     * head_sequence_time_ms and wall_time_ms
     */
    private companion object {
        const val HEAD_SEGMENT = 408_802
        const val HEAD_TIME_MS = 2_043_944_253L
        const val WALL_TIME_MS = 1_794_723_091_761L
    }

    @Test
    fun theSameAsTheHeaders() {
        val sabr: DashInfo = DashInfoSabr(SabrLiveHead(HEAD_SEGMENT, HEAD_TIME_MS, WALL_TIME_MS))
        val headers: DashInfo = Headers()

        assertEquals(headers.getSegmentDurationUs(), sabr.getSegmentDurationUs())
        assertEquals(headers.getStartSegmentNum(), sabr.getStartSegmentNum())
        assertEquals(headers.getStartSegmentTimeUs(), sabr.getStartSegmentTimeUs())
        assertEquals(4_999_839, sabr.getSegmentDurationUs())
        assertEquals(391_522, sabr.getStartSegmentNum())
    }

    /**
     * As a header that doesn't parse: the dash info is asked again (see VideoInfoServiceBase#getDashInfo)
     */
    @Test(expected = IllegalStateException::class)
    fun noHeadFails() {
        DashInfoSabr(SabrLiveHead(0, 0, WALL_TIME_MS))
    }

    private class Headers : DashInfoBase() {
        override fun getLastSegmentNum(): Int {
            return HEAD_SEGMENT
        }

        override fun getLastSegmentTimeMs(): Long {
            return WALL_TIME_MS
        }

        override fun getStreamDurationMs(): Long {
            return HEAD_TIME_MS
        }
    }
}
