package com.campsite1191.cove.media.youtubeapi.videoinfo.models

abstract class DashInfoBase : DashInfo {
    companion object {
        private const val MAX_DURATION_MS = 24 * 60 * 60 * 1_000
    }

    private var segmentDurationUsValue = -1
    private var startSegmentNumValue = -1
    private var startTimeMs = -1L

    protected abstract fun getLastSegmentNum(): Int

    protected abstract fun getLastSegmentTimeMs(): Long

    protected abstract fun getStreamDurationMs(): Long

    override fun getSegmentDurationUs(): Int {
        if (segmentDurationUsValue == -1) {
            // mSegmentDurationMs = (int) (getStreamDurationMs() / getLastSegmentNum());
            segmentDurationUsValue = (getStreamDurationMs() / getLastSegmentNum().toFloat() * 1_000).toInt()
        }

        return segmentDurationUsValue
    }

    // override fun getStartTimeMs(): Long {
    //    if (mStartTimeMs == -1) {
    //        int segmentCount = getLastSegmentNum() - getStartSegmentNum();
    //        mStartTimeMs = getLastSegmentTimeMs() - ((long) segmentCount * getSegmentDurationUs() / 1_000);
    //    }
    //
    //    return mStartTimeMs;
    // }

    override fun getStartTimeMs(): Long {
        // stream ahead of time fix (in case system time incorrect)
        return System.currentTimeMillis() - Math.min(getStreamDurationMs(), MAX_DURATION_MS.toLong())
    }

    /**
     * -1 when the segment duration is 0 or less (e.g. a head of 0 segments): it's divided by, and an ArithmeticException failed the
     * fetch (RFH1606Q #28 l8WR0U2umJU). The dash info is asked again then (see VideoInfoServiceBase#getDashInfo).
     */
    override fun getStartSegmentNum(): Int {
        if (startSegmentNumValue == -1) {
            val segmentDurationUs = getSegmentDurationUs()

            if (segmentDurationUs <= 0) {
                return -1
            }

            val maxSegmentCount = (MAX_DURATION_MS * 1_000L / segmentDurationUs).toInt()
            val startSegment = getLastSegmentNum() - maxSegmentCount
            startSegmentNumValue = Math.max(startSegment, 0)
        }

        return startSegmentNumValue
    }

    /**
     * From the head the server reported, not the start segment's number × the duration: the duration is an average rounded to the
     * microsecond, so that product is seconds off on a stream with millions of segments (4.8 s at 20.7 million, which started the
     * player 4.8 s past its buffer: upstream SmartTube #6009). From the head it's off by a day of segments at most (< 0.1 s).
     */
    override fun getStartSegmentTimeUs(): Long {
        val startTimeUs = getStreamDurationMs() * 1_000L - (getLastSegmentNum() - getStartSegmentNum()).toLong() * getSegmentDurationUs()
        return Math.max(startTimeUs, 0)
    }

    override fun isSeekable(): Boolean = true
}
