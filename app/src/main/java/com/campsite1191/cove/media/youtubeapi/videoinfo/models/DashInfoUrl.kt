package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText
import com.campsite1191.cove.util.helpers.DateHelper
import com.campsite1191.cove.util.helpers.Helpers

class DashInfoUrl : DashInfo {
    companion object {
        private const val MAX_DURATION_MS = 24 * 60 * 60 * 1_000
    }

    /**
     * yt:earliestMediaSequence="1769487"
     */
    private var earliestMediaSequence: String? = null

    /**
     * startNumber="122185"
     */
    private var startNumber: String? = null // usually the same as above but may be different on non-seekable streams

    /**
     * Period start="PT14185.270S"
     */
    private var periodStartSec: String? = null // start segment in seconds

    /**
     * minimumUpdatePeriod="PT5.000S"
     */
    private var minimumUpdatePeriodSec: String? = null

    /**
     * yt:mpdRequestTime="2022-09-16T23:04:59.728"
     */
    private var mpdRequestTime: String? = null // use System.currentTime instead?

    /**
     * timeShiftBufferDepth="PT14400.000S"
     */
    private var timeShiftBufferDepthSec: String? = null // not useful. always 4hrs

    /**
     * availabilityStartTime="2022-09-15T07:31:41"
     */
    private var availabilityStartTime: String? = null // not useful. truncated to 4hrs.

    /**
     * yt:segmentIngestTime="2022-09-25T11:40:58.028"
     */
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

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        earliestMediaSequence = values.firstOf("yt\\:earliestMediaSequence=\"(.*?)\"")
        startNumber = values.firstOf("startNumber=\"(.*?)\"")
        minimumUpdatePeriodSec = values.firstOf("minimumUpdatePeriod=\"PT(.*?)S\"")
        mpdRequestTime = values.firstOf("yt\\:mpdRequestTime=\"(.*?)\"")
        timeShiftBufferDepthSec = values.firstOf("timeShiftBufferDepth=\"PT(.*?)S\"")
        availabilityStartTime = values.firstOf("availabilityStartTime=\"(.*?)\"")

        return listOf(
            earliestMediaSequence,
            startNumber,
            minimumUpdatePeriodSec,
            mpdRequestTime,
            timeShiftBufferDepthSec,
            availabilityStartTime
        ).any { it != null }
    }

    override val segmentDurationUsProp: Int get() = minimumUpdatePeriodMs * 1_000

    override val startSegmentNumProp: Int get() {
        calculateTimings()

        return startSegmentNumValue
    }

    override val startTimeMsValue: Long get() {
        calculateTimings()

        return startTimeMs
    }

    override val startSegmentTimeUs: Long get() {
        return -1 // the start segment's number × the duration
    }

    override fun isSeekable(): Boolean = earliestMediaSequenceNum == sequenceStartNumber

    private val mpdRequestTimeMs: Long get() {
        if (mpdRequestTimeMsValue == -1L) {
            mpdRequestTimeMsValue = DateHelper.toUnixTimeMs(mpdRequestTime)
        }

        return mpdRequestTimeMsValue
    }

    private val availabilityStartTimeMs: Long get() {
        if (availabilityStartTimeMsValue == -1L) {
            availabilityStartTimeMsValue = DateHelper.toUnixTimeMs(availabilityStartTime)
        }

        return availabilityStartTimeMsValue
    }

    private val segmentIngestTimeMs: Long get() {
        if (segmentIngestTimeMsValue == -1L) {
            segmentIngestTimeMsValue = DateHelper.toUnixTimeMs(segmentIngestTime)
        }

        return segmentIngestTimeMsValue
    }

    private val periodStartTimeMs: Long get() {
        if (periodStartTimeMsValue == -1L) {
            if (sequenceStartNumber == 0) { // stream length < 4hrs
                periodStartTimeMsValue = availabilityStartTimeMs
            } else if (!isSeekable()) { // non-seekable stream
                periodStartTimeMsValue = mpdRequestTimeMs
            } else { // stream length > 4hrs
                periodStartTimeMsValue = mpdRequestTimeMs - timeShiftBufferDepthMs
            }
        }

        return periodStartTimeMsValue
    }

    private val minimumUpdatePeriodMs: Int get() {
        if (minimumUpdatePeriodMsValue == -1) {
            minimumUpdatePeriodMsValue = (Helpers.parseFloat(minimumUpdatePeriodSec) * 1_000).toInt()
        }

        return minimumUpdatePeriodMsValue
    }

    private val timeShiftBufferDepthMs: Int get() {
        if (timeShiftBufferDepthMsValue == -1) {
            timeShiftBufferDepthMsValue = (Helpers.parseFloat(timeShiftBufferDepthSec) * 1_000).toInt()
        }

        return timeShiftBufferDepthMsValue
    }

    private val earliestMediaSequenceNum: Int get() {
        if (earliestMediaSequenceNumValue == -1) {
            earliestMediaSequenceNumValue = Helpers.parseInt(earliestMediaSequence)
        }

        return earliestMediaSequenceNumValue
    }

    private val sequenceStartNumber: Int get() {
        if (sequenceStartNumberValue == -1) {
            sequenceStartNumberValue = Helpers.parseInt(startNumber)
        }

        return sequenceStartNumberValue
    }

    private fun calculateTimings() {
        if (startTimeMs != -1L && startSegmentNumValue != -1) {
            return
        }

        startTimeMs = periodStartTimeMs
        startSegmentNumValue = sequenceStartNumber

        val shortDurationMs = (mpdRequestTimeMs - periodStartTimeMs).toInt()

        val additionalDurationMs = MAX_DURATION_MS - shortDurationMs

        if (additionalDurationMs > 0) {
            val additionalSegmentsNum = additionalDurationMs / minimumUpdatePeriodMs

            val startSegmentNum = sequenceStartNumber - additionalSegmentsNum

            if (startSegmentNum > 0) {
                startSegmentNumValue = startSegmentNum
                // mStartTimeMs = getPeriodStartTimeMs() - (getSequenceStartNumber() * getMinimumUpdatePeriodMs());
                startTimeMs = periodStartTimeMs - additionalDurationMs
            } else {
                startSegmentNumValue = 0
                startTimeMs = periodStartTimeMs - (sequenceStartNumber.toLong() * minimumUpdatePeriodMs)
            }
        }
    }
}
