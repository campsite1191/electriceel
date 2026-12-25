package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExp
import com.campsite1191.cove.util.helpers.Helpers

class DashInfoContent : DashInfoBase() {
    /**
     * Sequence-Number: 309188 (inaccurate???)
     */
    @RegExp("Sequence-Number: (\\d*)")
    private var lastSegmentNumStr: String? = null

    /**
     * Ingestion-Walltime-Us: 1664281048614296
     */
    @RegExp("Ingestion-Walltime-Us: (\\d*)")
    private var lastSegmentTimeUs: String? = null

    // NOTE: may be absent on some streams<br></br>
    // First-Frame-Time-Us: 1664281048614296
    // @RegExp("First-Frame-Time-Us: (\\d*)")
    // private String mFirstFrameTimeUs;

    /**
     * Stream-Duration-Us: 16642810
     */
    @RegExp("Stream-Duration-Us: (\\d*)")
    private var streamDurationUs: String? = null

    /**
     * Target-Duration-Us: 2000000 (inaccurate???)
     */
    // @RegExp("Target-Duration-Us: (\\d*)")
    // private String mSegmentDurationUs;

    private var lastSegmentNumValue = -1
    private var lastSegmentTimeMsValue = -1L
    private var streamDurationMsValue = -1L

    /**
     * Of a field the segment doesn't have (a pattern matches only some, or an empty number), -1, as the headers' parse fails (see
     * VideoInfoServiceBase#getCumulativeDashInfo): its durations are then 0 or less, and the dash info is asked again, not synced (see
     * VideoInfo#sync). Parsed when it's read, the NumberFormatException failed the fetch, as the zero duration did (RFH1606Q #28).
     */
    override val lastSegmentNum: Int get() {
        if (lastSegmentNumValue == -1) {
            lastSegmentNumValue = Helpers.parseInt(lastSegmentNumStr)
        }

        return lastSegmentNumValue
    }

    override val lastSegmentTimeMs: Long get() {
        if (lastSegmentTimeMsValue == -1L) {
            lastSegmentTimeMsValue = Helpers.parseLong(lastSegmentTimeUs) / 1_000
        }

        return lastSegmentTimeMsValue
    }

    override val streamDurationMs: Long get() {
        if (streamDurationMsValue == -1L) {
            streamDurationMsValue = Helpers.parseLong(streamDurationUs) / 1_000
        }

        return streamDurationMsValue
    }
}
