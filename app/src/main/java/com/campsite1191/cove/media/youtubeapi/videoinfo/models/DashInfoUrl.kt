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
    private var mEarliestMediaSequence: String? = null

    /**
     * startNumber="122185"
     */
    private var mStartNumber: String? = null // usually the same as above but may be different on non-seekable streams

    /**
     * Period start="PT14185.270S"
     */
    private var mPeriodStartSec: String? = null // start segment in seconds

    /**
     * minimumUpdatePeriod="PT5.000S"
     */
    private var mMinimumUpdatePeriodSec: String? = null

    /**
     * yt:mpdRequestTime="2022-09-16T23:04:59.728"
     */
    private var mMpdRequestTime: String? = null // use System.currentTime instead?

    /**
     * timeShiftBufferDepth="PT14400.000S"
     */
    private var mTimeShiftBufferDepthSec: String? = null // not useful. always 4hrs

    /**
     * availabilityStartTime="2022-09-15T07:31:41"
     */
    private var mAvailabilityStartTime: String? = null // not useful. truncated to 4hrs.

    /**
     * yt:segmentIngestTime="2022-09-25T11:40:58.028"
     */
    private var mSegmentIngestTime: String? = null // start of period???

    private var mStartTimeMs = -1L
    private var mStartSegmentNum = -1
    private var mEarliestMediaSequenceNum = -1
    private var mSequenceStartNumber = -1
    private var mMpdRequestTimeMs = -1L
    private var mPeriodStartTimeMs = -1L
    private var mAvailabilityStartTimeMs = -1L
    private var mSegmentIngestTimeMs = -1L
    private var mMinimumUpdatePeriodMs = -1
    private var mTimeShiftBufferDepthMs = -1

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        mEarliestMediaSequence = values.firstOf("yt\\:earliestMediaSequence=\"(.*?)\"")
        mStartNumber = values.firstOf("startNumber=\"(.*?)\"")
        mMinimumUpdatePeriodSec = values.firstOf("minimumUpdatePeriod=\"PT(.*?)S\"")
        mMpdRequestTime = values.firstOf("yt\\:mpdRequestTime=\"(.*?)\"")
        mTimeShiftBufferDepthSec = values.firstOf("timeShiftBufferDepth=\"PT(.*?)S\"")
        mAvailabilityStartTime = values.firstOf("availabilityStartTime=\"(.*?)\"")

        return listOf(
            mEarliestMediaSequence,
            mStartNumber,
            mMinimumUpdatePeriodSec,
            mMpdRequestTime,
            mTimeShiftBufferDepthSec,
            mAvailabilityStartTime
        ).any { it != null }
    }

    override fun getSegmentDurationUs(): Int {
        return getMinimumUpdatePeriodMs() * 1_000
    }

    override fun getStartSegmentNum(): Int {
        calculateTimings()

        return mStartSegmentNum
    }

    override fun getStartTimeMs(): Long {
        calculateTimings()

        return mStartTimeMs
    }

    override fun getStartSegmentTimeUs(): Long {
        return -1 // the start segment's number × the duration
    }

    override fun isSeekable(): Boolean {
        return getEarliestMediaSequenceNum() == getSequenceStartNumber()
    }

    private fun getMpdRequestTimeMs(): Long {
        if (mMpdRequestTimeMs == -1L) {
            mMpdRequestTimeMs = DateHelper.toUnixTimeMs(mMpdRequestTime)
        }

        return mMpdRequestTimeMs
    }

    private fun getAvailabilityStartTimeMs(): Long {
        if (mAvailabilityStartTimeMs == -1L) {
            mAvailabilityStartTimeMs = DateHelper.toUnixTimeMs(mAvailabilityStartTime)
        }

        return mAvailabilityStartTimeMs
    }

    private fun getSegmentIngestTimeMs(): Long {
        if (mSegmentIngestTimeMs == -1L) {
            mSegmentIngestTimeMs = DateHelper.toUnixTimeMs(mSegmentIngestTime)
        }

        return mSegmentIngestTimeMs
    }

    private fun getPeriodStartTimeMs(): Long {
        if (mPeriodStartTimeMs == -1L) {
            if (getSequenceStartNumber() == 0) { // stream length < 4hrs
                mPeriodStartTimeMs = getAvailabilityStartTimeMs()
            } else if (!isSeekable()) { // non-seekable stream
                mPeriodStartTimeMs = getMpdRequestTimeMs()
            } else { // stream length > 4hrs
                mPeriodStartTimeMs = getMpdRequestTimeMs() - getTimeShiftBufferDepthMs()
            }
        }

        return mPeriodStartTimeMs
    }

    private fun getMinimumUpdatePeriodMs(): Int {
        if (mMinimumUpdatePeriodMs == -1) {
            mMinimumUpdatePeriodMs = (Helpers.parseFloat(mMinimumUpdatePeriodSec) * 1_000).toInt()
        }

        return mMinimumUpdatePeriodMs
    }

    private fun getTimeShiftBufferDepthMs(): Int {
        if (mTimeShiftBufferDepthMs == -1) {
            mTimeShiftBufferDepthMs = (Helpers.parseFloat(mTimeShiftBufferDepthSec) * 1_000).toInt()
        }

        return mTimeShiftBufferDepthMs
    }

    private fun getEarliestMediaSequenceNum(): Int {
        if (mEarliestMediaSequenceNum == -1) {
            mEarliestMediaSequenceNum = Helpers.parseInt(mEarliestMediaSequence)
        }

        return mEarliestMediaSequenceNum
    }

    private fun getSequenceStartNumber(): Int {
        if (mSequenceStartNumber == -1) {
            mSequenceStartNumber = Helpers.parseInt(mStartNumber)
        }

        return mSequenceStartNumber
    }

    private fun calculateTimings() {
        if (mStartTimeMs != -1L && mStartSegmentNum != -1) {
            return
        }

        mStartTimeMs = getPeriodStartTimeMs()
        mStartSegmentNum = getSequenceStartNumber()

        val shortDurationMs = (getMpdRequestTimeMs() - getPeriodStartTimeMs()).toInt()

        val additionalDurationMs = MAX_DURATION_MS - shortDurationMs

        if (additionalDurationMs > 0) {
            val additionalSegmentsNum = additionalDurationMs / getMinimumUpdatePeriodMs()

            val startSegmentNum = getSequenceStartNumber() - additionalSegmentsNum

            if (startSegmentNum > 0) {
                mStartSegmentNum = startSegmentNum
                //mStartTimeMs = getPeriodStartTimeMs() - (getSequenceStartNumber() * getMinimumUpdatePeriodMs());
                mStartTimeMs = getPeriodStartTimeMs() - additionalDurationMs
            } else {
                mStartSegmentNum = 0
                mStartTimeMs = getPeriodStartTimeMs() - (getSequenceStartNumber().toLong() * getMinimumUpdatePeriodMs())
            }
        }
    }
}
