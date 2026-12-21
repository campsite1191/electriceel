package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import okhttp3.Headers

class DashInfoHeaders(headers: Headers?) : DashInfoBase() {
    companion object {
        private const val SEQ_NUM = "X-Sequence-Num"
        private const val SEQ_NUM_ALT = "X-Head-Seqnum"
        private const val STREAM_DUR_MS = "X-Head-Time-Millis"
        private const val LAST_SEG_TIME_MS = "X-Walltime-Ms"
    }

    private val mLastSegmentNum: Int
    private val mStreamDurationMs: Long
    private val mLastSegmentTimeMs: Long

    init {
        if (headers == null) {
            throw IllegalStateException("Headers are null!")
        }

        val seqNum = headers.get(SEQ_NUM)
        mLastSegmentNum = Integer.parseInt(seqNum ?: headers.get(SEQ_NUM_ALT))
        mStreamDurationMs = java.lang.Long.parseLong(headers.get(STREAM_DUR_MS))
        mLastSegmentTimeMs = java.lang.Long.parseLong(headers.get(LAST_SEG_TIME_MS))
    }

    override fun getLastSegmentNum(): Int {
        return mLastSegmentNum
    }

    override fun getLastSegmentTimeMs(): Long {
        return mLastSegmentTimeMs
    }

    override fun getStreamDurationMs(): Long {
        return mStreamDurationMs
    }
}
