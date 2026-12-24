package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExp
import com.campsite1191.cove.util.helpers.DateHelper
import com.campsite1191.cove.util.helpers.Helpers

class DashInfoUrl : DashInfo {
    companion object {
        private const val MAX_DURATION_MS = 24 * 60 * 60 * 1_000
    }

    /**
     * yt:earliestMediaSequence="1769487"
     */
    @RegExp("yt\\:earliestMediaSequence=\"(.*?)\"")
    private var earliestMediaSequence: String? = null

    /**
     * startNumber="122185"
     */
    @RegExp("startNumber=\"(.*?)\"")
    private var startNumber: String? = null // usually the same as above but may be different on non-seekable streams

    /**
     * Period start="PT14185.270S"
     */
    // @RegExp("Period start=\"PT(.*?)S\"")
    private var periodStartSec: String? = null // start segment in seconds

    /**
     * minimumUpdatePeriod="PT5.000S"
     */
    @RegExp("minimumUpdatePeriod=\"PT(.*?)S\"")
    private var minimumUpdatePeriodSec: String? = null

    /**
     * yt:mpdRequestTime="2022-09-16T23:04:59.728"
     */
    @RegExp("yt\\:mpdRequestTime=\"(.*?)\"")
    private var mpdRequestTime: String? = null // use System.currentTime instead?

    /**
     * timeShiftBufferDepth="PT14400.000S"
     */
    @RegExp("timeShiftBufferDepth=\"PT(.*?)S\"")
    private var timeShiftBufferDepthSec: String? = null // not useful. always 4hrs

    /**
     * availabilityStartTime="2022-09-15T07:31:41"
     */
    @RegExp("availabilityStartTime=\"(.*?)\"")
    private var availabilityStartTime: String? = null // not useful. truncated to 4hrs.

    /**
     * yt:segmentIngestTime="2022-09-25T11:40:58.028"
     */
    // @RegExp("yt:segmentIngestTime=\"(.*?)\"")
    private var segmentIngestTime: String? = null // start of period???

    private var startTimeMs = -1L
    private var startSegmentNumValue = -1
    private var earliestMediaSequenceNumValue = -1
    private var sequenceStartNumberValue = -1
    private var mpdRequestTimeMsValue = -1L
    private var periodStartTimeMsValue = -1L
    private var availabilityStartTimeMsValue = -1L
    private var segmentIngestTimeMsValue = -1L
    private var minimumUpdatePeriodMsValue = -1
    private var timeShiftBufferDepthMsValue = -1

    override fun getSegmentDurationUs(): Int = getMinimumUpdatePeriodMs() * 1_000

    override fun getStartSegmentNum(): Int {
        calculateTimings()

        return startSegmentNumValue
    }

    override fun getStartTimeMs(): Long {
        calculateTimings()

        return startTimeMs
    }

    override fun getStartSegmentTimeUs(): Long {
        return -1 // the start segment's number × the duration
    }

    override fun isSeekable(): Boolean = getEarliestMediaSequenceNum() == getSequenceStartNumber()

    private fun getMpdRequestTimeMs(): Long {
        if (mpdRequestTimeMsValue == -1L) {
            mpdRequestTimeMsValue = DateHelper.toUnixTimeMs(mpdRequestTime)
        }

        return mpdRequestTimeMsValue
    }

    private fun getAvailabilityStartTimeMs(): Long {
        if (availabilityStartTimeMsValue == -1L) {
            availabilityStartTimeMsValue = DateHelper.toUnixTimeMs(availabilityStartTime)
        }

        return availabilityStartTimeMsValue
    }

    private fun getSegmentIngestTimeMs(): Long {
        if (segmentIngestTimeMsValue == -1L) {
            segmentIngestTimeMsValue = DateHelper.toUnixTimeMs(segmentIngestTime)
        }

        return segmentIngestTimeMsValue
    }

    private fun getPeriodStartTimeMs(): Long {
        if (periodStartTimeMsValue == -1L) {
            if (getSequenceStartNumber() == 0) { // stream length < 4hrs
                periodStartTimeMsValue = getAvailabilityStartTimeMs()
            } else if (!isSeekable()) { // non-seekable stream
                periodStartTimeMsValue = getMpdRequestTimeMs()
            } else { // stream length > 4hrs
                periodStartTimeMsValue = getMpdRequestTimeMs() - getTimeShiftBufferDepthMs()
            }
        }

        return periodStartTimeMsValue
    }

    private fun getMinimumUpdatePeriodMs(): Int {
        if (minimumUpdatePeriodMsValue == -1) {
            minimumUpdatePeriodMsValue = (Helpers.parseFloat(minimumUpdatePeriodSec) * 1_000).toInt()
        }

        return minimumUpdatePeriodMsValue
    }

    private fun getTimeShiftBufferDepthMs(): Int {
        if (timeShiftBufferDepthMsValue == -1) {
            timeShiftBufferDepthMsValue = (Helpers.parseFloat(timeShiftBufferDepthSec) * 1_000).toInt()
        }

        return timeShiftBufferDepthMsValue
    }

    private fun getEarliestMediaSequenceNum(): Int {
        if (earliestMediaSequenceNumValue == -1) {
            earliestMediaSequenceNumValue = Helpers.parseInt(earliestMediaSequence)
        }

        return earliestMediaSequenceNumValue
    }

    private fun getSequenceStartNumber(): Int {
        if (sequenceStartNumberValue == -1) {
            sequenceStartNumberValue = Helpers.parseInt(startNumber)
        }

        return sequenceStartNumberValue
    }

    private fun calculateTimings() {
        if (startTimeMs != -1L && startSegmentNumValue != -1) {
            return
        }

        startTimeMs = getPeriodStartTimeMs()
        startSegmentNumValue = getSequenceStartNumber()

        val shortDurationMs = (getMpdRequestTimeMs() - getPeriodStartTimeMs()).toInt()

        val additionalDurationMs = MAX_DURATION_MS - shortDurationMs

        if (additionalDurationMs > 0) {
            val additionalSegmentsNum = additionalDurationMs / getMinimumUpdatePeriodMs()

            val startSegmentNum = getSequenceStartNumber() - additionalSegmentsNum

            if (startSegmentNum > 0) {
                startSegmentNumValue = startSegmentNum
                // mStartTimeMs = getPeriodStartTimeMs() - (getSequenceStartNumber() * getMinimumUpdatePeriodMs());
                startTimeMs = getPeriodStartTimeMs() - additionalDurationMs
            } else {
                startSegmentNumValue = 0
                startTimeMs = getPeriodStartTimeMs() - (getSequenceStartNumber().toLong() * getMinimumUpdatePeriodMs())
            }
        }
    }
}
