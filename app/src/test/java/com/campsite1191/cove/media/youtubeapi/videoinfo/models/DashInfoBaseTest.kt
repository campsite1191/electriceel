package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashInfoBaseTest {
    /**
     * A 24/7 stream of 1 s segments (WlgeUXlOMTc, 2026-11-06): its head, X-Head-Seqnum and X-Head-Time-Millis
     */
    private val longHeadSegment = 20_725_223
    private val longHeadTimeMs = 20_725_352_000L

    @Test
    fun startSegmentTimeIsTheHeadsLessTheSegmentsAfterIt() {
        val info: DashInfo = Head(longHeadSegment, longHeadTimeMs)

        val expectedUs = longHeadTimeMs * 1_000 - (longHeadSegment - info.startSegmentNumProp).toLong() * info.segmentDurationUsProp
        assertEquals(expectedUs, info.startSegmentTimeUs)
    }

    @Test
    fun startSegmentTimeOfALongStreamIsCloseToItsMediaTime() {
        val info: DashInfo = Head(longHeadSegment, longHeadTimeMs)
        val trueDurationUs = longHeadTimeMs * 1_000.0 / longHeadSegment
        val mediaTimeUs = info.startSegmentNumProp * trueDurationUs

        // A day of segments (24 h cap) past the start: the duration rounded to the microsecond is off by < 1 µs a segment
        assertTrue("from the head", Math.abs(info.startSegmentTimeUs - mediaTimeUs) < 100_000)
        // What the number × the duration gave: seconds off
        val productUs = info.startSegmentNumProp.toDouble() * info.segmentDurationUsProp
        assertTrue("number × duration", Math.abs(productUs - mediaTimeUs) > 1_000_000)
    }

    @Test
    fun startSegmentTimeOfAStreamStartedToday() {
        // 50 min of segments: the start segment is the first one
        val info: DashInfo = Head(3_000, 3_000_150L)

        assertEquals(0, info.startSegmentNumProp)
        assertTrue(info.startSegmentTimeUs >= 0)
        assertTrue(info.startSegmentTimeUs < 100_000)
    }

    /**
     * A head of no time (e.g. its headers didn't parse): its segment duration is 0, which the start segment's count was divided by, and
     * the ArithmeticException failed the fetch (RFH1606Q #28 l8WR0U2umJU). No start segment then.
     */
    @Test
    fun aZeroSegmentDurationHasNoStartSegment() {
        val info: DashInfo = Head(1_000, 0)

        assertEquals(0, info.segmentDurationUsProp)
        assertEquals(-1, info.startSegmentNumProp)
        info.startSegmentTimeUs // doesn't throw
    }

    /**
     * A negative duration (a head number that didn't parse, -1): no start segment either, not one counted back from it
     */
    @Test
    fun aNegativeSegmentDurationHasNoStartSegment() {
        val info: DashInfo = Head(-5, 10_000)

        assertTrue(info.segmentDurationUsProp < 0)
        assertEquals(-1, info.startSegmentNumProp)
    }

    /**
     * Synced from, it told a live stream's start that isn't one (see VideoInfo#sync): the video's stays unknown, as with no dash info
     */
    @Test
    fun aZeroSegmentDurationIsntSynced() {
        val videoInfo = VideoInfo()

        videoInfo.sync(Head(1_000, 0))

        assertEquals(0, videoInfo.segmentDurationUsProp)
        assertEquals(0, videoInfo.startTimeMsValue)
        assertEquals(0, videoInfo.startSegmentNumProp)
        assertEquals(-1L, videoInfo.startSegmentTimeUs)
        assertFalse(videoInfo.isStreamSeekable())
    }

    private class Head(private val headSegment: Int, private val headTimeMs: Long) : DashInfoBase() {
        override val lastSegmentNum: Int get() = headSegment

        override val lastSegmentTimeMs: Long get() = 0L

        override val streamDurationMs: Long get() = headTimeMs
    }
}
