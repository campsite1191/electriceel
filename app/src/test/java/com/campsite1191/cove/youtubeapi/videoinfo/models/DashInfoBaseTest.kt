package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import org.junit.Test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class DashInfoBaseTest {
    /**
     * A 24/7 stream of 1 s segments (WlgeUXlOMTc, 2026-11-06): its head, X-Head-Seqnum and X-Head-Time-Millis
     */
    private val LONG_HEAD_SEGMENT = 20_725_223
    private val LONG_HEAD_TIME_MS = 20_725_352_000L

    @Test
    fun startSegmentTimeIsTheHeadsLessTheSegmentsAfterIt() {
        val info: DashInfo = Head(LONG_HEAD_SEGMENT, LONG_HEAD_TIME_MS)

        val expectedUs = LONG_HEAD_TIME_MS * 1_000 - (LONG_HEAD_SEGMENT - info.getStartSegmentNum()).toLong() * info.getSegmentDurationUs()
        assertEquals(expectedUs, info.getStartSegmentTimeUs())
    }

    @Test
    fun startSegmentTimeOfALongStreamIsCloseToItsMediaTime() {
        val info: DashInfo = Head(LONG_HEAD_SEGMENT, LONG_HEAD_TIME_MS)
        val trueDurationUs = LONG_HEAD_TIME_MS * 1_000.0 / LONG_HEAD_SEGMENT
        val mediaTimeUs = info.getStartSegmentNum() * trueDurationUs

        // A day of segments (24 h cap) past the start: the duration rounded to the microsecond is off by < 1 µs a segment
        assertTrue("from the head", Math.abs(info.getStartSegmentTimeUs() - mediaTimeUs) < 100_000)
        // What the number × the duration gave: seconds off
        val productUs = info.getStartSegmentNum().toDouble() * info.getSegmentDurationUs()
        assertTrue("number × duration", Math.abs(productUs - mediaTimeUs) > 1_000_000)
    }

    @Test
    fun startSegmentTimeOfAStreamStartedToday() {
        // 50 min of segments: the start segment is the first one
        val info: DashInfo = Head(3_000, 3_000_150L)

        assertEquals(0, info.getStartSegmentNum())
        assertTrue(info.getStartSegmentTimeUs() >= 0)
        assertTrue(info.getStartSegmentTimeUs() < 100_000)
    }

    /**
     * A head of no time (e.g. its headers didn't parse): its segment duration is 0, which the start segment's count was divided by, and
     * the ArithmeticException failed the fetch (RFH1606Q #28 l8WR0U2umJU). No start segment then.
     */
    @Test
    fun aZeroSegmentDurationHasNoStartSegment() {
        val info: DashInfo = Head(1_000, 0)

        assertEquals(0, info.getSegmentDurationUs())
        assertEquals(-1, info.getStartSegmentNum())
        info.getStartSegmentTimeUs() // doesn't throw
    }

    /**
     * A negative duration (a head number that didn't parse, -1): no start segment either, not one counted back from it
     */
    @Test
    fun aNegativeSegmentDurationHasNoStartSegment() {
        val info: DashInfo = Head(-5, 10_000)

        assertTrue(info.getSegmentDurationUs() < 0)
        assertEquals(-1, info.getStartSegmentNum())
    }

    /**
     * Synced from, it told a live stream's start that isn't one (see VideoInfo#sync): the video's stays unknown, as with no dash info
     */
    @Test
    fun aZeroSegmentDurationIsntSynced() {
        val videoInfo = VideoInfo()

        videoInfo.sync(Head(1_000, 0))

        assertEquals(0, videoInfo.getSegmentDurationUs())
        assertEquals(0, videoInfo.getStartTimeMs())
        assertEquals(0, videoInfo.getStartSegmentNum())
        assertEquals(-1L, videoInfo.getStartSegmentTimeUs())
        assertFalse(videoInfo.isStreamSeekable())
    }

    private class Head(private val headSegment: Int, private val headTimeMs: Long) : DashInfoBase() {
        override fun getLastSegmentNum(): Int = headSegment

        override fun getLastSegmentTimeMs(): Long = 0L

        override fun getStreamDurationMs(): Long = headTimeMs
    }
}
