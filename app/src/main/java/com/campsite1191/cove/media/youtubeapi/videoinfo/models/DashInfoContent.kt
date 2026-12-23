package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText
import com.campsite1191.cove.util.helpers.Helpers

class DashInfoContent : DashInfoBase() {
    /**
     * Sequence-Number: 309188 (inaccurate???)
     */
    private var mLastSegmentNumStr: String? = null

    /**
     * Ingestion-Walltime-Us: 1664281048614296
     */
    private var mLastSegmentTimeUs: String? = null

    /**
     * NOTE: may be absent on some streams<br></br>
     * First-Frame-Time-Us: 1664281048614296
     */
    /**
     * Stream-Duration-Us: 16642810
     */
    private var mStreamDurationUs: String? = null

    /**
     * Target-Duration-Us: 2000000 (inaccurate???)
     */
    private var mLastSegmentNum = -1
    private var mLastSegmentTimeMs = -1L
    private var mStreamDurationMs = -1L

    /**
     * Of a field the segment doesn't have (a pattern matches only some, or an empty number), -1, as the headers' parse fails (see
     * VideoInfoServiceBase#getCumulativeDashInfo): its durations are then 0 or less, and the dash info is asked again, not synced (see
     * VideoInfo#sync). Parsed when it's read, the NumberFormatException failed the fetch, as the zero duration did (RFH1606Q #28).
     */
    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        mLastSegmentNumStr = values.firstOf("Sequence-Number: (\\d*)")
        mLastSegmentTimeUs = values.firstOf("Ingestion-Walltime-Us: (\\d*)")
        mStreamDurationUs = values.firstOf("Stream-Duration-Us: (\\d*)")

        return listOf(mLastSegmentNumStr, mLastSegmentTimeUs, mStreamDurationUs).any { it != null }
    }

    override fun getLastSegmentNum(): Int {
        if (mLastSegmentNum == -1) {
            mLastSegmentNum = Helpers.parseInt(mLastSegmentNumStr)
        }

        return mLastSegmentNum
    }

    override fun getLastSegmentTimeMs(): Long {
        if (mLastSegmentTimeMs == -1L) {
            mLastSegmentTimeMs = Helpers.parseLong(mLastSegmentTimeUs) / 1_000
        }

        return mLastSegmentTimeMs
    }

    override fun getStreamDurationMs(): Long {
        if (mStreamDurationMs == -1L) {
            mStreamDurationMs = Helpers.parseLong(mStreamDurationUs) / 1_000
        }

        return mStreamDurationMs
    }
}
