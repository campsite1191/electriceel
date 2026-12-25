package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import okhttp3.Headers

class DashInfoHeaders(headers: Headers?) : DashInfoBase() {
    companion object {
        private const val SEQ_NUM = "X-Sequence-Num"
        private const val SEQ_NUM_ALT = "X-Head-Seqnum"
        private const val STREAM_DUR_MS = "X-Head-Time-Millis"
        private const val LAST_SEG_TIME_MS = "X-Walltime-Ms"
    }

    private val lastSegmentNumValue: Int
    private val streamDurationMsValue: Long
    private val lastSegmentTimeMsValue: Long

    init {
        if (headers == null) {
            throw IllegalStateException("Headers are null!")
        }

        val seqNum = headers.get(SEQ_NUM)
        lastSegmentNumValue = Integer.parseInt(seqNum ?: headers.get(SEQ_NUM_ALT))
        streamDurationMsValue = java.lang.Long.parseLong(headers.get(STREAM_DUR_MS))
        lastSegmentTimeMsValue = java.lang.Long.parseLong(headers.get(LAST_SEG_TIME_MS))
    }

    override val lastSegmentNum: Int get() = lastSegmentNumValue

    override val lastSegmentTimeMs: Long get() = lastSegmentTimeMsValue

    override val streamDurationMs: Long get() = streamDurationMsValue
}
